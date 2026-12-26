#!/usr/bin/env python3
"""1.21.2: all edits of 1.21.3 (edits_1213.py). Mojang's code differs in 7 files, and none of our changes notices.

Usage: python3 -I scripts/edits_1212.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()
base("1.21.3")

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.3", "1.21.2"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21.3"', '"made_in_1.21.2"'))

finish()
