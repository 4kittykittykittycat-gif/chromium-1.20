#!/usr/bin/env python3
"""Copy the decompiled game into game/src/main and apply versions/<v>/patches/**.patch to it.

Usage: python3 -I scripts/apply_patches.py <version> <decompiled dir>
A patch that does not apply stops the build. Files listed in replaced.txt are dropped, because
our own version of them is in versions/<v>/overlay.
"""
import shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
version, src = sys.argv[1], Path(sys.argv[2]).resolve()
vdir, dst = ROOT / "versions" / version, ROOT / "game" / "src" / "main"
shutil.rmtree(dst, ignore_errors=True)
shutil.copytree(src, dst)
overlay = vdir / "overlay"
for f in sorted(overlay.rglob("*.java")) if overlay.exists() else []:
    t = dst / "java" / f.relative_to(overlay)
    if t.exists():
        t.unlink()
        print("replaced", f.relative_to(overlay))
bad = 0
for p in sorted((vdir / "patches").rglob("*.patch")):
    r = subprocess.run(["patch", "-p1", "--no-backup-if-mismatch", "-F2", "-s", "-d", str(dst / "java"), "-i", str(p)],
                       capture_output=True, text=True)
    if r.returncode:
        bad += 1
        print("FAILED", p.relative_to(vdir), r.stdout[-600:], r.stderr[-300:])
print("patches done,", bad, "failed")
sys.exit(1 if bad else 0)
