#!/usr/bin/env python3
"""1.21.6: all edits of 1.21.7, except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1216.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()

base("1.21.7")

# --- copying between buffers came with 1.21.7 (nothing here asks for it)
ours("net/lax1dude/eaglercraft/v1_8/gpu/WebEncoder", ("	@Override\n	public void copyToBuffer(", "	public void copyToBuffer("))

# --- the version in our own screens
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.7", "1.21.6"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21.7"', '"made_in_1.21.6"'))

finish()
