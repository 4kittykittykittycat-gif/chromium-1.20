#!/usr/bin/env python3
"""1.16.2: all edits of 1.16.3 (edits_1163.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1162.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()
base("1.16.3")

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.16.3", "1.16.2"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.16.3"', '"made_in_1.16.2"'))
finish()
