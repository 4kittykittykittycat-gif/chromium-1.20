#!/usr/bin/env python3
"""1.21.1: all edits of 1.21 (edits_121.py). Mojang's code differs in 17 files, and none of our changes notices.

Usage: python3 -I scripts/edits_1211.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()
base("1.21")

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21", "1.21.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21"', '"made_in_1.21.1"'))

finish()
