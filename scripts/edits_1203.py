#!/usr/bin/env python3
"""1.20.3: all edits of 1.20.4 fit. Only the version number in our own texts is different.

Usage: python3 -I scripts/edits_1203.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()
base("1.20.4")
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20.4", "1.20.3"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.20.4"', '"made_in_1.20.3"'))
finish()
