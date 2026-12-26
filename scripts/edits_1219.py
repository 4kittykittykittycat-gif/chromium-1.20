#!/usr/bin/env python3
"""1.21.9: all edits of 1.21.10 (edits_12110.py). The two versions are nearly the same.

Usage: python3 -I scripts/edits_1219.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()
base("1.21.10")

ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21.10"', '"made_in_1.21.9"'))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.10", "1.21.9"))

finish()
