#!/usr/bin/env python3
"""Download the game from Mojang, remap it with Mojang's own names, decompile it.

Usage: python3 -I scripts/prepare_game.py <version> <cache dir> <output dir>

Nothing this script produces may be committed: it is Mojang's code. See README.md.
"""
import hashlib, json, os, shutil, subprocess, sys, urllib.request, zipfile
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
    data = urllib.request.urlopen(url, timeout=120).read()
    if sha1 and hashlib.sha1(data).hexdigest() != sha1:
        sys.exit(f"checksum mismatch: {url}")
    tmp = dest.with_suffix(dest.suffix + ".tmp")
    tmp.write_bytes(data)
    tmp.replace(dest)
    return dest


def java(*args):
    print("java", *[str(a) for a in args][:6], flush=True)
    subprocess.run(["java", *map(str, args)], check=True)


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
    src = cache / "decompiled"
    if not (src / ".done").exists():
        shutil.rmtree(src, ignore_errors=True)
        src.mkdir(parents=True)
        eargs = [f"-e={l}" for l in libs]
        java("-Xmx" + os.environ.get("DECOMPILE_HEAP", "5g"), "-jar", tools["vineflower.jar"],
             "--include-runtime=current", "--indent-string=\t", "--log-level=warn",
             "--ternary-constant-simplification=true", *eargs, mapped, "--folder", src)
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
