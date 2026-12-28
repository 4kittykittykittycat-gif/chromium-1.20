#!/usr/bin/env python3
"""1.19.1: all edits of 1.19.2 (edits_1192.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1191.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
begin()

other("net/minecraft/client/multiplayer/ProfileKeyPairManager", 'LOGGER.error("Failed to retrieve profile', swap(("var3", "var4")))
other(MC, "			v1.saveDataTag(v3.registryAccess()", swap(("Services v5", "Services v4")))
other(MC, "		CompletableFuture<Optional<ProfilePublicKey.Data>> v4 = ", lambda o, n: (
    "		this.clearLevel();\n		this.progressListener.set(null);\n", n[:n.index("		CompletableFuture<")] + "		this.clearLevel();\n		this.progressListener.set(null);\n"))
other("net/minecraft/server/network/ServerLoginPacketListenerImpl", "		if (v0 == null) {\n			if (v3) {\n", lambda o, n: (
    "			if (v0 == null) {\n				if (v3) {\n", "			if (v2 == null) {\n				return null;\n			} else if (v0 == null) {\n				if (v3) {\n"))
base("1.19.2")
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.19.2", "1.19.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.19.2"', '"made_in_1.19.1"'))
finish()
