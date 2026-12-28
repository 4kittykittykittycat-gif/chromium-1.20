#!/usr/bin/env python3
"""1.16: all edits of 1.16.1 (edits_1161.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_116.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()
base("1.16.1")

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.16.1", "1.16"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.16.1"', '"made_in_1.16"'))
finish()
