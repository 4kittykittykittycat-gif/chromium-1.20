#!/usr/bin/env python3
"""1.15.1: all edits of 1.15.2 (edits_1152.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1151.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

TITLE = "net/minecraft/client/gui/screens/TitleScreen"
SERVER = "net/minecraft/client/server/IntegratedServer"
begin()

other("net/minecraft/server/MinecraftServer", "	protected void doRunTask(TickTask v0) {", lambda o, n: (
    "	protected TickTask wrapRunnable(Runnable v0) {\n", "	@Override\n	public void doRunTask(TickTask v0) {\n		super.doRunTask(v0);\n	}\n\n	protected TickTask wrapRunnable(Runnable v0) {\n"))
other(TITLE, "			if (this.minecraft.options.skipMultiplayerWarning) {\n", None)  # no warning yet
LINE = "			this.drawString(this.font, v10, 2, this.height - 10, 16777215 | v8);\n"
other(TITLE, "			if (this.minecraft.isProbablyModded()) {\n", lambda o, n: (LINE, n + "\n" + LINE))
other(SERVER, "return Minecraft.class.getSigners() == null", None)
other("net/minecraft/server/level/ServerChunkCache", '			v4.incrementCounter("getChunkCacheMiss");\n', lambda o, n: tuple(
    x.replace('			v4.incrementCounter("getChunkCacheMiss");\n', "").replace("v8", "v7") for x in (o, n)))
other("net/minecraft/server/level/ServerChunkCache", "			this.mainThreadProcessor.managedBlock(v8::isDone);\n			long eoWaited", lambda o, n: tuple(x.replace("v8", "v7") for x in (o, n)))
base("1.15.2")

edit("com/mojang/blaze3d/platform/NativeImage",
     ('			ByteBuffer v2 = v1.UTF8(v0.replaceAll("\\n", ""), false);\n			ByteBuffer v3 = Base64.getDecoder().decode(v2);\n',
      '			ByteBuffer v3 = ByteBuffer.wrap(Base64.getDecoder().decode(v0.replaceAll("\\n", "")));\n'))

for name in ("net/minecraft/client/Minecraft", SERVER):
    f = R / (name + ".java")
    s = f.read_text()
    if s.count("Minecraft.class.getSigners() == null") != 1:
        sys.exit(name + ": signers")
    f.write_text(s.replace("Minecraft.class.getSigners() == null", "false"))

ours("net/minecraft/client/main/WebMain", ("			CrashReport.preload();\n", ""))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.15.2", "1.15.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.15.2"', '"made_in_1.15.1"'))
finish()
