#!/usr/bin/env python3
"""1.21.7: all edits of 1.21.8, except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1217.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()

base("1.21.8")

# --- the version in our own screens
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.8", "1.21.7"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21.8"', '"made_in_1.21.7"'))

finish()
