#!/usr/bin/env python3
"""1.18: all edits of 1.18.1 (edits_1181.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_118.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

begin()

other("net/minecraft/Util", "	static {\n		System.setProperty(", None)
base("1.18.1")

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.18.1", "1.18"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.18.1"', '"made_in_1.18"'))

# --- Realms: this exception also wants an error number here
edit("com/mojang/realmsclient/client/RealmsClient",
     ('new RealmsServiceException(503, "Not part of this game")', 'new RealmsServiceException(503, "Not part of this game", -1, "")'))
finish()
