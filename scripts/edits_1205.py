#!/usr/bin/env python3
"""1.20.5: all edits of 1.20.6 (edits_1206.py). Mojang's code differs in 12 files, and none of our changes notices.

Usage: python3 -I scripts/edits_1205.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()
base("1.20.6")

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20.6", "1.20.5"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.20.6"', '"made_in_1.20.5"'))

finish()
