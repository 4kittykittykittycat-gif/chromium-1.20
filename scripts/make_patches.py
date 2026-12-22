#!/usr/bin/env python3
"""Turn edits in a working copy into one patch per file.

Usage: python3 -I scripts/make_patches.py <version> <decompiled dir> <edited dir>
"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
version, a, b = sys.argv[1], Path(sys.argv[2]).resolve() / "java", Path(sys.argv[3]).resolve() / "java"
out = ROOT / "versions" / version / "patches"
shutil.rmtree(out, ignore_errors=True)
out.mkdir(parents=True)
n = 0
for f in sorted(b.rglob("*.java")):
    rel = f.relative_to(b)
    o = a / rel
    if not o.exists():
        sys.exit(f"{rel} is new: put it in overlay/")
    if o.read_bytes() == f.read_bytes():
        continue
    d = subprocess.run(["diff", "-U1", "--label", f"a/{rel}", "--label", f"b/{rel}", str(o), str(f)], capture_output=True, text=True).stdout
    t = out / (str(rel) + ".patch")
    t.parent.mkdir(parents=True, exist_ok=True)
    t.write_text(d)
    n += 1
# our own files of the version this one is built on, with small changes
sys.path.insert(0, str(ROOT / "scripts"))
from layers import info, our_files
base, mine = info(version).get("base"), b.parent / "overlay"
if base:
    out = ROOT / "versions" / version / "overlay-patches"
    shutil.rmtree(out, ignore_errors=True)
    with tempfile.TemporaryDirectory() as tmp:
        our_files(base, tmp)
        for f in sorted(mine.rglob("*.java")):
            rel = f.relative_to(mine)
            o = Path(tmp) / rel
            if o.read_bytes() != f.read_bytes():
                t = out / (str(rel) + ".patch")
                t.parent.mkdir(parents=True, exist_ok=True)
                t.write_text(subprocess.run(["diff", "-U1", "--label", f"a/{rel}", "--label", f"b/{rel}", str(o), str(f)], capture_output=True, text=True).stdout)
                n += 1
print(n, "patches")
