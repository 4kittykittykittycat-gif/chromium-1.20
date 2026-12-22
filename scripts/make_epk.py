#!/usr/bin/env python3
"""Pack a folder into the asset file the page loads (EPK 2.0), then read it back to check it.

Usage: python3 -I scripts/make_epk.py <folder> <output.epk>
"""
import gzip, struct, sys, zlib
from pathlib import Path

src, out = Path(sys.argv[1]), Path(sys.argv[2])
END = b":::YEE:>"


def text8(b):
    if len(b) > 255:
        sys.exit("name too long: " + b.decode())
    return bytes([len(b)]) + b


files = sorted((f.relative_to(src).as_posix(), f) for f in src.rglob("*") if f.is_file())
body = [b"HEAD" + text8(b"file-type") + struct.pack(">I", 13) + b"epk/resources" + b">"]
for name, f in files:
    d = f.read_bytes()
    body.append(b"FILE" + text8(name.encode()) + struct.pack(">II", len(d) + 5, zlib.crc32(d)) + d + b":>")
body.append(b"END$")
head = b"EAGPKG$$" + text8(b"ver2.0") + text8(out.name.encode()) + struct.pack(">H", 0) + struct.pack(">Q", 0)
data = head + struct.pack(">I", len(files) + 1) + b"G" + gzip.compress(b"".join(body), 6, mtime=0) + END
out.parent.mkdir(parents=True, exist_ok=True)
out.write_bytes(data)

# read back the way the game does
assert data[:8] == b"EAGPKG$$" and data[-8:] == END
p = 8
p += 1 + data[p]
p += 1 + data[p]
p += 2 + struct.unpack_from(">H", data, p)[0] + 8
count, = struct.unpack_from(">I", data, p)
z = gzip.decompress(data[p + 5:-8])
q = n = 0
while z[q:q + 4] != b"END$":
    kind = z[q:q + 4]
    k = z[q + 4]
    name = z[q + 5:q + 5 + k].decode()
    q += 5 + k
    size, = struct.unpack_from(">I", z, q)
    q += 4
    if kind == b"FILE":
        crc, = struct.unpack_from(">I", z, q)
        d = z[q + 4:q + size - 1]
        assert zlib.crc32(d) == crc and z[q + size - 1:q + size + 1] == b":>", name
        assert name == files[n - 1][0]
    q += size + 1
    n += 1
assert n == count == len(files) + 1
print(f"{out.name}: {len(files)} files, {len(z) / 1e6:.1f} MB, packed {len(data) / 1e6:.1f} MB, checked")
