"""Lists the chunks of a world around the spawn: status and what is in them. Usage: chunks.py <world folder> [radius]"""
import gzip, struct, sys, zlib
from pathlib import Path


def nbt(b):
    p = [0]

    def take(f, n):
        v = struct.unpack_from(">" + f, b, p[0])
        p[0] += n
        return v[0]

    def text():
        n = take("H", 2)
        p[0] += n
        return b[p[0] - n:p[0]].decode("utf-8", "replace")

    def value(t):
        if t in (1, 2, 3, 4, 5, 6):
            return take("bhiqfd"[t - 1], (1, 2, 4, 8, 4, 8)[t - 1])
        if t == 8:
            return text()
        if t == 9:
            k, n = take("b", 1), take("i", 4)
            return [value(k) for _ in range(n)]
        if t == 10:
            d = {}
            while k := take("b", 1):
                name = text()
                d[name] = value(k)
            return d
        n, size = take("i", 4), {7: 1, 11: 4, 12: 8}[t]
        p[0] += n * size
        return f"<{n}>"

    take("b", 1)
    text()
    return value(10)


world, radius = Path(sys.argv[1]), int(sys.argv[2]) if len(sys.argv) > 2 else 5
for kind in ("region", "poi", "entities"):
    print("==", kind)
    for z in range(-radius, radius + 1):
        for x in range(-radius, radius + 1):
            f = world / kind / f"r.{x >> 5}.{z >> 5}.mca"
            if not f.exists():
                continue
            b = f.read_bytes()
            i = ((x & 31) + (z & 31) * 32) * 4
            o = int.from_bytes(b[i:i + 3], "big") * 4096
            if not o:
                if kind == "region":
                    print(x, z, "-")
                continue
            n, how = struct.unpack_from(">ib", b, o)
            raw = b[o + 5:o + 4 + n]
            c = nbt({1: gzip.decompress, 2: zlib.decompress, 3: bytes}[how](raw))
            if kind == "region":
                s = c.get("structures", {})
                print(x, z, c.get("Status"), "light", c.get("isLightOn"), "sections", len(c.get("sections", [])), "blocks with data", sorted({e.get("id", "?") for e in c.get("block_entities", [])}), "ticks", len(c.get("block_ticks", [])), len(c.get("fluid_ticks", [])),
                      "starts", {k: (v.get("id"), [q.get("id") for q in v.get("Children", [])][:9]) for k, v in s.get("starts", {}).items()}, "refs", s.get("References"), "other", sorted(set(c) - {"Status", "isLightOn", "sections", "block_entities", "block_ticks", "fluid_ticks", "structures", "DataVersion", "xPos", "yPos", "zPos", "LastUpdate", "InhabitedTime", "Heightmaps", "PostProcessing"}))
            else:
                print(x, z, str(c)[:300])

