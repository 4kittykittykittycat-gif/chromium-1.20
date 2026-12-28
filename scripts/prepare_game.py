#!/usr/bin/env python3
"""Download the game from Mojang, remap it with Mojang's own names, decompile it.

Usage: python3 -I scripts/prepare_game.py <version> <cache dir> <output dir>

Nothing this script produces may be committed: it is Mojang's code. See README.md.
"""
import hashlib, json, os, re, shutil, struct, subprocess, sys, time, urllib.error, urllib.request, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TOOLS = {
    "art.jar": "https://maven.neoforged.net/releases/net/neoforged/AutoRenamingTool/2.0.18/AutoRenamingTool-2.0.18-all.jar",
    "vineflower.jar": "https://repo1.maven.org/maven2/org/vineflower/vineflower/1.11.1/vineflower-1.11.1.jar",
}
# Real Mojang packages. Everything else in the jar is assets or data.
KEEP = ("net/minecraft/", "com/mojang/")


def fetch(url, dest, sha1=None):
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists() and (not sha1 or hashlib.sha1(dest.read_bytes()).hexdigest() == sha1):
        return dest
    print("download", url, flush=True)
    for wait in (5, 15, 45, 90, 150, None):
        try:
            data = urllib.request.urlopen(url, timeout=120).read()
            break
        except urllib.error.HTTPError as e:  # Maven Central answers "too many requests" when many builds start at once
            if e.code != 429 and e.code < 500 or wait is None:
                raise
            print("again in", wait, "s:", e.code, flush=True)
            time.sleep(wait)
    if sha1 and hashlib.sha1(data).hexdigest() != sha1:
        sys.exit(f"checksum mismatch: {url}")
    tmp = dest.with_suffix(dest.suffix + ".tmp")
    tmp.write_bytes(data)
    tmp.replace(dest)
    return dest


def rename_locals(name, data):
    """Mojang names every local $$0, $$1.. so a method in an inner class hides the outer method's
    variables and the decompiled code means something else. Give each nesting depth its own letters."""
    depth = name.rsplit("/", 1)[-1].count("$")
    prefix = ("v" + "w" * depth).encode()
    count, = struct.unpack_from(">H", data, 8)
    out, p, i = [data[:10]], 10, 1
    while i < count:
        tag = data[p]
        if tag == 1:
            n, = struct.unpack_from(">H", data, p + 1)
            text, end = data[p + 3:p + 3 + n], p + 3 + n
            m = re.fullmatch(rb"\$\$(\d+)", text)
            if m:
                text = prefix + m[1]
            out.append(b"\x01" + struct.pack(">H", len(text)) + text)
        else:
            end = p + {3: 5, 4: 5, 5: 9, 6: 9, 7: 3, 8: 3, 9: 5, 10: 5, 11: 5, 12: 5, 15: 4, 16: 3, 17: 5, 18: 5, 19: 3, 20: 3}[tag]
            out.append(data[p:end])
        p = end
        i += 2 if tag in (5, 6) else 1
    return b"".join(out) + data[p:]


def java(*args):
    print("java", *[str(a) for a in args][:6], flush=True)
    subprocess.run(["java", *map(str, args)], check=True)


def number_locals(name, data):
    """Up to 1.17.1 the locals in Mojang's jar all have the same unreadable name. From 1.18 on they are $$0, $$1.. in the order of
    the method's own table (checked on 1.18: true for all 34388 methods). Give the older ones the same names, so edits fit."""
    if b"lvt_" not in data and "\u2603".encode() not in data:
        return data
    count, = struct.unpack_from(">H", data, 8)
    pool, p, i = {}, 10, 1
    while i < count:
        tag = data[p]
        if tag == 1:
            n, = struct.unpack_from(">H", data, p + 1)
            pool[i] = data[p + 3:p + 3 + n]
            p += 3 + n
        else:
            p += {3: 5, 4: 5, 5: 9, 6: 9, 7: 3, 8: 3, 9: 5, 10: 5, 11: 5, 12: 5, 15: 4, 16: 3, 17: 5, 18: 5, 19: 3, 20: 3}[tag]
        i += 2 if tag in (5, 6) else 1
    end, out, high = p, bytearray(data), 0
    prefix = "v" + "w" * name.rsplit("/", 1)[-1].count("$")
    u2 = lambda at: struct.unpack_from(">H", data, at)[0]
    unnamed = lambda s: re.fullmatch(rb"lvt_\d+_\d+_", s) or s == "\u2603".encode()
    p += 6
    p += 2 + 2 * u2(p)
    for _ in "fields", "methods":
        p, n = p + 2, u2(p)
        for _ in range(n):
            p, attrs = p + 8, u2(p + 6)
            for _ in range(attrs):
                kind, q = pool[u2(p)], p + 6
                p = q + struct.unpack_from(">I", data, p + 2)[0]
                if kind != b"Code":
                    continue
                q += 8 + struct.unpack_from(">I", data, q + 4)[0]
                q += 2 + 8 * u2(q)
                q, subs = q + 2, u2(q)
                tables = {}
                for _ in range(subs):
                    tables[pool[u2(q)]] = q + 6
                    q += 6 + struct.unpack_from(">I", data, q + 2)[0]
                names = {}  # (start, slot) -> number
                at = tables.get(b"LocalVariableTable")
                for x in range(u2(at) if at else 0):
                    e = at + 2 + 10 * x
                    if unnamed(pool[u2(e + 4)]):
                        names[u2(e), u2(e + 8)] = len(names)
                for at in tables.get(b"LocalVariableTable"), tables.get(b"LocalVariableTypeTable"):
                    for x in range(u2(at) if at else 0):
                        e = at + 2 + 10 * x
                        k = names.get((u2(e), u2(e + 8)))
                        if k is not None and unnamed(pool[u2(e + 4)]):
                            struct.pack_into(">H", out, e + 4, count + k)
                            high = max(high, k + 1)
    if count + high > 65535:
        sys.exit(f"{name}: too many names")
    struct.pack_into(">H", out, 8, count + high)
    more = b"".join(b"\x01" + struct.pack(">H", len(s)) + s for s in ((prefix + str(k)).encode() for k in range(high)))
    return bytes(out[:end]) + more + bytes(out[end:])


def main():
    version, cache, out = sys.argv[1], Path(sys.argv[2]).resolve(), Path(sys.argv[3]).resolve()
    cfg = json.loads((ROOT / "versions" / version / "version.json").read_text())
    dl = cache / "dl"
    meta = json.loads(fetch(cfg["manifest"], dl / f"{version}.json", cfg["manifestSha1"]).read_text())
    d = meta["downloads"]
    client = fetch(d["client"]["url"], dl / "client.jar", d["client"]["sha1"])
    maps = fetch(d["client_mappings"]["url"], dl / "client.txt", d["client_mappings"]["sha1"])
    libs = []
    for lib in meta["libraries"]:
        if "natives" in lib["name"] or "artifact" not in lib["downloads"]:
            continue
        a = lib["downloads"]["artifact"]
        libs.append(fetch(a["url"], dl / "libs" / Path(a["path"]).name, a["sha1"]))
    tools = {n: fetch(u, dl / n) for n, u in TOOLS.items()}

    slim = cache / "client-classes.jar"
    if not slim.exists():
        with zipfile.ZipFile(client) as zi, zipfile.ZipFile(slim, "w", zipfile.ZIP_DEFLATED) as zo:
            for i in zi.infolist():
                if i.filename.endswith(".class"):
                    zo.writestr(i.filename, zi.read(i))
    mapped = cache / "client-mapped.jar"
    if not mapped.exists():
        largs = [x for l in libs for x in ("--lib", l)]
        java("-Xmx3g", "-jar", tools["art.jar"], "--input", slim, "--output", mapped, "--map", maps, "--reverse",
             "--ann-fix", "--record-fix", "--ids-fix", "--src-fix", *largs)
    named = cache / "client-named.jar"
    if not named.exists():
        with zipfile.ZipFile(mapped) as zi, zipfile.ZipFile(named, "w", zipfile.ZIP_DEFLATED) as zo:
            for i in zi.infolist():
                if i.filename.endswith(".class"):
                    zo.writestr(i.filename, rename_locals(i.filename[:-6], number_locals(i.filename[:-6], zi.read(i))))
    src = cache / "decompiled"
    if not (src / ".done").exists():
        shutil.rmtree(src, ignore_errors=True)
        src.mkdir(parents=True)
        eargs = [f"-e={l}" for l in libs]
        java("-Xmx" + os.environ.get("DECOMPILE_HEAP", "5g"), "-jar", tools["vineflower.jar"],
             "--include-runtime=current", "--indent-string=\t", "--log-level=warn",
             *eargs, named, "--folder", src)
        (src / ".done").touch()
    shutil.rmtree(out, ignore_errors=True)
    n = 0
    for f in src.rglob("*.java"):
        rel = f.relative_to(src).as_posix()
        if rel.startswith(KEEP) and "package-info" not in rel:
            t = out / "java" / rel
            t.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(f, t)
            n += 1
    with zipfile.ZipFile(client) as z:
        for i in z.namelist():
            if i.startswith(("assets/", "data/")) or i in ("version.json", "pack.png"):
                z.extract(i, out / "resources")
    print(f"{n} source files in {out}")


main()
