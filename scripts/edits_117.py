#!/usr/bin/env python3
"""1.17: all edits of 1.17.1 (edits_1171.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_117.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SERVER = "net/minecraft/server/MinecraftServer"
IO = "net/minecraft/world/level/chunk/storage/IOWorker"
VIEW = "net/minecraft/client/renderer/GameRenderer"
begin()

# the cut of the server icon in edits_1193.py looks for this line
f = R / (SERVER + ".java")
s = f.read_text()
a = '		File v1 = this.getFile("server-icon.png");\n'
if s.count(a) != 1:
    sys.exit("MinecraftServer: server icon")
f.write_text(s.replace(a, '		Optional<File> v1 = Optional.of(this.getFile("server-icon.png"));\n'))

other(VIEW, "				if (v1 != null && !v1.isStopped()) {\n", None)  # see below
other(IO, '				LOGGER.warn("Failed to synchronize chunks", (Throwable)var2x);\n', swap(("Failed to synchronize chunks", "Failed to synchronized chunks"), ("var2x", "var2")))
other(SERVER, '			LOGGER.info("ThreadedAnvilChunkStorage: All dimensions are saved");\n', lambda o, n: (
    "this.getPlayerList().getSingleplayerData());\n		return v3;\n", "this.getPlayerList().getSingleplayerData());\n		net.minecraft.world.level.chunk.storage.IOWorker.eoKeepAll();\n		return v3;\n"))
other("net/minecraft/server/packs/VanillaPackResources", "ROOT_DIR_BY_TYPE = ", lambda o, n: (
    "JAR_FILESYSTEM_BY_TYPE = Util.make(Maps.newHashMap(), v0 -> {", "JAR_FILESYSTEM_BY_TYPE = " + HOSTED + "EaglerHosted.isActive() ? Maps.newHashMap() : Util.<Map<PackType, FileSystem>>make(Maps.newHashMap(), v0 -> {"))
other("net/minecraft/client/multiplayer/ClientPacketListener", "v0.getEntityIds().forEach(", None)
base("1.17.1")

edit(IO, ("	public CompletableFuture<Void> synchronize() {\n", "	/** 1.17.1 has this. */\n	public CompletableFuture<Void> synchronize(boolean v0) {\n		return this.synchronize();\n	}\n\n	public CompletableFuture<Void> synchronize() {\n"))
# --- a browser has little "direct" memory. Vertices are copied into the graphics card's memory anyway
edit("com/mojang/blaze3d/platform/MemoryTracker", ("ByteBuffer.allocateDirect(v0)", "ByteBuffer.allocate(v0)"))
# --- the picture of a world for the list: the page takes it, the world itself is in another thread
edit(VIEW,
     ("					if (!this.minecraft.getSingleplayerServer().hasWorldScreenshot()) {\n", "					if (" + HOSTED + "WorldClient.active() && !java.nio.file.Files.isRegularFile(" + HOSTED + "WorldClient.icon())) {\n"),
     ("			&& this.minecraft.levelRenderer.hasRenderedAllChunks()\n			&& !this.minecraft.getSingleplayerServer().hasWorldScreenshot()) {", "			&& this.minecraft.levelRenderer.hasRenderedAllChunks()) {"),
     ("v5.writeToFile(this.minecraft.getSingleplayerServer().getWorldScreenshotFile());", "v5.writeToFile(" + HOSTED + "WorldClient.icon());"))

edit("net/minecraft/client/gui/screens/worldselection/EditWorldScreen", ("this.levelAccess.getIconFile().filter(v0x -> Files.isRegularFile(v0x)).isPresent()", "this.levelAccess.getIconFile().isFile()"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ("			SkullBlockEntity.setMainThreadExecutor(s);\n", ""))

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.17.1", "1.17"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.17.1"', '"made_in_1.17"'))
finish()
