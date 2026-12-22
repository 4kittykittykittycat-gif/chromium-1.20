#!/usr/bin/env python3
"""Which edits of a finished version fit another one? Lists the ones that don't. The first step of a new version.

Usage: try_edits.py <base version> <new version>     (after setup.sh <new version>)
"""
import os, shutil, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
sys.path.insert(0, str(ROOT / "scripts"))
base, new = sys.argv[1:3]
work = Path(os.environ.get("PORT_DIR", ROOT.parent / "port")) / new
shutil.rmtree(work / "try", ignore_errors=True)
shutil.copytree(work / "game" / "java", work / "try" / "java")
sys.argv = ["try", str(work / "try" / "java")]
import layers

layers.LENIENT = True
layers.begin()
layers.base(base)
print(layers.fits, "edits fit,", len(layers.FAILED), "don't:")
print("\n".join("- " + f for f in layers.FAILED))
