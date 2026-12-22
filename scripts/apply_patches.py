#!/usr/bin/env python3
"""Make the game module: Mojang's compiled classes, minus the ones we change, plus our changed sources.

Usage: python3 -I scripts/apply_patches.py <version> <cache dir> <decompiled dir>

Only files with a patch or an overlay version are compiled again. Everything else stays exactly as
Mojang compiled it, so decompiler mistakes can't change the game. Results are never committed.
"""
import shutil, subprocess, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
version, cache, src = sys.argv[1], Path(sys.argv[2]).resolve(), Path(sys.argv[3]).resolve() / "java"
vdir, game = ROOT / "versions" / version, ROOT / "game"
dst = game / "src" / "main" / "java"
shutil.rmtree(game / "src", ignore_errors=True)
dst.mkdir(parents=True)
overlay, patches = vdir / "overlay", vdir / "patches"
changed, bad = set(), 0
for f in overlay.rglob("*.java"):
    changed.add(f.relative_to(overlay).as_posix()[:-5])
for p in sorted(patches.rglob("*.patch")):
    rel = p.relative_to(patches).as_posix()[:-6]
    if rel[:-5] in changed:
        sys.exit(f"{rel} is in overlay/ and patches/")
    changed.add(rel[:-5])
    t = dst / rel
    t.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src / rel, t)
    r = subprocess.run(["patch", "-p1", "--no-backup-if-mismatch", "-F2", "-s", "-d", str(dst), "-i", str(p)], capture_output=True, text=True)
    if r.returncode:
        bad += 1
        print("FAILED", rel, r.stdout[-600:], r.stderr[-300:])
# classes the platform modules replace for the whole program
changed.update(x.strip() for x in (vdir / "replaced.txt").read_text().splitlines() if x.strip() and x[0] != "#")
libs = game / "libs"
libs.mkdir(exist_ok=True)
kept = dropped = 0
with zipfile.ZipFile(cache / "client-mapped.jar") as zi, zipfile.ZipFile(libs / "client-base.jar", "w", zipfile.ZIP_DEFLATED, compresslevel=1) as zo:
    for i in zi.infolist():
        if i.filename.endswith(".class") and i.filename.startswith(("net/minecraft/", "com/mojang/")):
            if i.filename[:-6].split("$")[0] in changed:
                dropped += 1
            else:
                zo.writestr(zipfile.ZipInfo(i.filename), zi.read(i))
                kept += 1
print(f"{kept} classes kept, {dropped} replaced by {len(changed)} files, {bad} patches failed")
sys.exit(1 if bad else 0)
