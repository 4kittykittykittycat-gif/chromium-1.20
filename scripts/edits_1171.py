#!/usr/bin/env python3
"""1.17.1: all edits of 1.18 (edits_118.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1171.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
SERVER = "net/minecraft/client/server/IntegratedServer"
IO = "net/minecraft/world/level/chunk/storage/IOWorker"
CHUNKS = "net/minecraft/server/level/ChunkMap"
GENERATOR = "net/minecraft/world/level/chunk/ChunkGenerator"
begin()

# --- screens
other(SCREENS + "TitleScreen", "			if (Minecraft.checkModStatus().shouldReportAsModified()) {\n				v11", swap(
    ("Minecraft.checkModStatus().shouldReportAsModified()", "this.minecraft.isProbablyModded()"), ("this.font.width(COPYRIGHT_TEXT)", "this.copyrightWidth")))
gone(SCREENS + "OnlineOptionsScreen")
other("net/minecraft/client/gui/components/AbstractWidget", "	public boolean isHoveredOrFocused() {\n", lambda o, n: (
    "	public boolean isHovered() {\n", "	/** 1.18 has this. isHovered() says the same here. */\n	public boolean isHoveredOrFocused() {\n		return this.isHovered();\n	}\n\n	public boolean isHovered() {\n"))
other("net/minecraft/client/Options", "		this.simulationDistance = ", None)
other("com/mojang/blaze3d/platform/GlStateManager", "ON_LINUX = ", None)

# --- the world's server: there is one distance only
other(SERVER, "			int v4 = Math.max(2, this.minecraft.options.renderDistance", lambda o, n: (
    "			int v3 = Math.max(2, this.minecraft.options.renderDistance + -1);\n", "			int v3 = Math.max(2, " + HOSTED + "WorldHost.renderDistance() + -1);\n"))
other(SERVER, "this.minecraft.options.simulationDistance", None)
other(SERVER, "		this.minecraft.delayCrash(() -> v0);\n", swap(("delayCrash(() -> v0)", "delayCrash(v0)")))
other(SERVER, "return Minecraft.checkModStatus()", lambda o, n: (
    'return Minecraft.class.getSigners() == null ? Optional.of("Very likely; Jar signature invalidated") : Optional.empty();', "return Optional.empty();"))

# --- saving
other(IO, "	protected IOWorker(Path v0", swap(("IOWorker(Path v0", "IOWorker(File v0")))
other("net/minecraft/server/MinecraftServer", "			var4 = this.saveAllChunks(v0, v1, v2);\n", lambda o, n: (
    "			LOGGER.info(\"ThreadedAnvilChunkStorage: All dimensions are saved\");\n		}\n\n		return v3;\n",
    "			LOGGER.info(\"ThreadedAnvilChunkStorage: All dimensions are saved\");\n		}\n\n		net.minecraft.world.level.chunk.storage.IOWorker.eoKeepAll();\n		return v3;\n"))
other("net/minecraft/server/MinecraftServer", "this.tickCount % 6000 == 0", lambda o, n: (
    "		if (this.tickCount % 6000 == 0) {\n			LOGGER.debug(\"Autosave started\");\n", "		if (" + n + ") {\n			LOGGER.debug(\"Autosave started\");\n"))
other(CHUNKS, "			ChunkAccess v1 = v0.getChunkToSave().getNow(null);\n", None)  # both are one place here
other(CHUNKS, "			this.visibleChunkMap.values().forEach(this::saveChunkIfNeeded);", lambda o, n: (
    """			this.visibleChunkMap.values().stream().filter(ChunkHolder::wasAccessibleSinceLastSave).forEach(v0x -> {
				ChunkAccess v1x = v0x.getChunkToSave().getNow(null);
""", """			// what the players are building first: a browser can be closed before all of it is written
			java.util.List<ChunkHolder> eoAll = new java.util.ArrayList<>(this.visibleChunkMap.values());
			eoAll.sort(java.util.Comparator.comparingInt(this::eoFromPlayers));
			eoAll.stream().filter(ChunkHolder::wasAccessibleSinceLastSave).forEach(v0x -> {
				ChunkAccess v1x = v0x.getChunkToSave().getNow(null);
				if (v1x == null) { // something around it is still being made. A finished chunk can be saved at any time
					v1x = v0x.getFullChunk();
					if (v1x == null || v1x.isUnsaved()) {
						""" + HOSTED + """WorldHost.busyChunk(v1x != null);
					}
				}

"""))
other(CHUNKS, "this.unloadQueue.size() - 2000)", lambda o, n: ("this.unloadQueue.size() > 2000)", "this.unloadQueue.size() > 200)"))

# --- strongholds: 1.18 has this question in a method of its own, and the edits there look for it
f = R / (GENERATOR + ".java")
s = f.read_text()
for a, b in (("if (v2.getGenerationSettings().isValidStart(StructureFeature.STRONGHOLD)) {", "if (validStrongholdBiome(v2)) {"),
             ("	protected abstract Codec<? extends ChunkGenerator> codec();\n", "	private static boolean validStrongholdBiome(Biome v0) {\n		return v0.getGenerationSettings().isValidStart(StructureFeature.STRONGHOLD);\n	}\n\n	protected abstract Codec<? extends ChunkGenerator> codec();\n")):
    if s.count(a) != 1:
        sys.exit("ChunkGenerator: " + a)
    s = s.replace(a, b)
f.write_text(s)

# the same as in 1.18.2, without RegionFileStorage: that one makes its folder in another way here
skip('for name in ("net/minecraft/util/DirectoryLock"')
# finishing a chunk waited in the queue for its neighbour, which stood behind it: the world stopped for ever (B-1205, the same as B-912).
# Like in 1.18.2 it comes after the queue. 1.17.1 has nothing to start there yet
other("net/minecraft/server/level/ChunkMap", "v2.thenApplyAsync(v0x -> v0x.flatMap(v0xx -> {\n", lambda o, n: (
    o.replace("			this.level.startTickingChunk(v1x);\n", ""), n.replace("				this.level.startTickingChunk(v0xx);\n", "")))
# --- chunks in Rust: the list of what to build is made in setupRender here, and the blocks of a section lie open
LR = "net/minecraft/client/renderer/LevelRenderer"
other(LR, "		this.level = v0;\n		if (v0 != null) {\n			this.allChanged", lambda o, n: (
    "		this.level = v0;\n		if (v0 != null) {\n			this.renderChunks.ensureCapacity(", "		this.level = v0;\n		eaglercraftonline.Terrain.world(v0);\n		if (v0 != null) {\n			this.renderChunks.ensureCapacity("))
other(LR, '		this.minecraft.getProfiler().push("populate_', lambda o, n: (
    '		this.minecraft.getProfiler().popPush("rebuildNear");\n',
    '		if (eaglercraftonline.Terrain.frame(this.renderChunks, v5)) {\n			this.minecraft.getProfiler().pop();\n			return;\n		}\n\n		this.minecraft.getProfiler().popPush("rebuildNear");\n'))
other("net/minecraft/client/renderer/chunk/ChunkRenderDispatcher", "		public boolean resortTransparency(", swap(
    ("			ChunkRenderDispatcher.this.renderer.addRecentlyCompiledChunk(this);\n", "			ChunkRenderDispatcher.this.renderer.needsUpdate();\n"),
    ("this.createCompileTask(new RenderRegionCache())", "this.createCompileTask()")))
other("net/minecraft/world/level/chunk/PalettedContainer", "v2x -> v2x.", None)
other("net/minecraft/world/level/chunk/PalettedContainer", "	private volatile PalettedContainer.Data<T> data;", lambda o, n: (
    "	private Palette<T> palette;\n", "	private Palette<T> palette;\n\n	public BitStorage eoStorage() {\n		return this.storage;\n	}\n\n	public Palette<T> eoPalette() {\n		return this.palette;\n	}\n\n"))

other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v54 = v21.getBuffer(", swap(("v54 = v21.", "v62 = v29.")))
other("net/minecraft/client/Options", "			this.keyTalk\n		}),", swap(("		}),", "		},")))
other("net/minecraft/client/gui/Gui", "		if (!v1.isEmpty() && !(this.minecraft.screen instanceof", lambda o, n: ("		if (!v1.isEmpty()) {\n			RenderSystem.enableBlend();\n			int v2 = 0;\n", "		if (!eaglercraftonline.mods.Mods.EFFECTS.isOn() && !v1.isEmpty()) {\n			RenderSystem.enableBlend();\n			int v2 = 0;\n"))
skip('edit("net/minecraft/util/SimpleBitStorage"')
skip('edit("net/minecraft/util/ZeroBitStorage"')
base("1.18")

# every block that is read or written went through two checks that can't fail here (the arrays check themselves)
edit("net/minecraft/util/BitStorage",
     *[(a + "		Validate.inclusiveBetween(0L, (long)(this.size - 1), (long)v0);\n" + b, a) for a, b in (
         ("	public int getAndSet(int v0, int v1) {\n", "		Validate.inclusiveBetween(0L, this.mask, (long)v1);\n"), ("	public void set(int v0, int v1) {\n", "		Validate.inclusiveBetween(0L, this.mask, (long)v1);\n"),
         ("	public int get(int v0) {\n", ""))])
ours("eaglercraftonline/TerrainTables", ("		s.getStates().eoStorage().unpack(raw);\n", "		net.minecraft.util.BitStorage store = s.getStates().eoStorage();\n		for (int i = 0; i < 4096; ++i) raw[i] = store.get(i);\n"))
rename("eaglercraftonline/Terrain", ("!s.hasOnlyAir()", "!s.isEmpty()"), ("c.getSections()[j].hasOnlyAir()", "LevelChunkSection.isEmpty(c.getSections()[j])"),
       (" || !level.getChunk(s.getOrigin().getX() >> 4, s.getOrigin().getZ() >> 4).isClientLightReady()", ""))

for name in ("net/minecraft/util/DirectoryLock", "net/minecraft/world/level/storage/LevelStorageSource", "net/minecraft/world/level/levelgen/structure/templatesystem/StructureManager",
             SCREENS + "worldselection/EditWorldScreen", SCREENS + "worldselection/CreateWorldScreen"):
    f = R / (name + ".java")
    s, n = re.subn(r"\bFiles\.createDirectories\((?:Files\.exists\((\w+)\) \? \1\.toRealPath\(\) : )?([\w.]+)\);", r"net.minecraft.FileUtil.createDirectoriesSafe(\2);", f.read_text())
    if not n:
        sys.exit(name + ": makes no folders")
    f.write_text(s)

edit(GENERATOR, (", this.generator.climateSampler()", ""))
edit("net/minecraft/util/ThreadingDetector", ("		String v2 = Thread.getAllStackTraces()\n			.keySet()\n			.stream()\n", "		String v2 = java.util.stream.Stream.of(Thread.currentThread()) // a browser can't list the others\n"))
# --- mobs come in a chunk as soon as it ticks, but were only counted when it was full, one step later. On a slow moment that step took seconds, nobody
# counted, and thousands of endermen filled the End (B-1208). A chunk that ticks counts now
edit("net/minecraft/server/level/ServerChunkCache",
     ("			v2.getFullChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).left().ifPresent(v1);\n", """			java.util.Optional<LevelChunk> eoChunk = v2.getFullChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).left();
			(eoChunk.isPresent() ? eoChunk : v2.getTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).left()).ifPresent(v1);
"""))

# --- a world that is too slow for 20 ticks a second never had time left, so it never let the thread work that brings the player's keys and clicks and
# takes the answers away: up to 90 s without an answer (B-1211). Now it does once per tick
edit("net/minecraft/server/MinecraftServer",
     ("	protected void waitUntilNextTick() {\n", "	protected void waitUntilNextTick() {\n		" + HOSTED + "GreenExecutor.letOthers();\n"))

# --- in Java an error in a packet that waited for the game's thread is written down and the game goes on. Here most packets are handled at once, and the
# same error cut the connection to the player's own world (B-1207). Now both do the same; an error before that point still ends the connection, like in Java
edit("net/minecraft/network/protocol/PacketUtils",
     ("			throw RunningOnDifferentThreadException.RUNNING_ON_DIFFERENT_THREAD;\n		}\n", "			throw RunningOnDifferentThreadException.RUNNING_ON_DIFFERENT_THREAD;\n		}\n\n		eoReached = v0;\n"),
     ("public class PacketUtils {\n", "public class PacketUtils {\n	/** The packet that is being handled on the thread it belongs to. */\n	public static Packet<?> eoReached;\n"))
edit("net/minecraft/network/Connection",
     ("		v0.handle((T)v1);\n", """		try {
			v0.handle((T)v1);
		} catch (RunningOnDifferentThreadException e) {
			throw e;
		} catch (RuntimeException e) {
			if (net.minecraft.network.protocol.PacketUtils.eoReached != v0) {
				throw e;
			}

			LOGGER.error("Failed to handle packet {}", v0.getClass().getSimpleName(), e);
		} finally {
			net.minecraft.network.protocol.PacketUtils.eoReached = null;
		}
"""))

# --- old Minecraft collects facts about the computer every 5 minutes (sending them was already taken out by Mojang). The world's thread has no
# game window to ask, so every world crashed after 5 minutes (B-1202)
edit("net/minecraft/world/Snooper", ("	public void prepare() {\n", "	public void prepare() {\n		if (true) {\n			return;\n		}\n\n"),
     ("	public void start() {\n", "	public void start() {\n		if (true) {\n			return;\n		}\n\n"))
edit(MC, ("			crash(this.delayedCrash.get());\n", "			crash(this.delayedCrash);\n"))
edit("net/minecraft/server/MinecraftServer", ('GraphicsEnvironment.isHeadless() ? "headless" : "supported"', '"headless"'))
edit("net/minecraft/client/multiplayer/ClientPacketListener", ("v0.getEntityIds().forEach(v0x -> ", "v0.getEntityIds().forEach((int v0x) -> "))  # decompiler: which forEach
edit("net/minecraft/server/network/ServerConnectionListener",
     ("	final List<Connection> connections = Collections.synchronizedList(Lists.newArrayList());\n", "	final List<Connection> connections = Collections.synchronizedList(Lists.newArrayList());\n\n	/** 1.18 has this. */\n	public List<Connection> getConnections() {\n		return this.connections;\n	}\n"))

# --- our own files
f = OURS / "net/lax1dude/eaglercraft/v1_8/minecraft/WorldClient.java"
s = f.read_text()
if s.count("mc.options.simulationDistance") != 1:
    sys.exit("WorldClient: simulation distance")
f.write_text(s.replace("mc.options.simulationDistance", "mc.options.renderDistance"))
AUTH = "com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService"
ours(AUTH, ("import com.mojang.authlib.minecraft.UserApiService;\n", "import com.mojang.authlib.minecraft.OfflineSocialInteractions;\nimport com.mojang.authlib.minecraft.SocialInteractionsService;\n"),
     ("	public UserApiService createUserApiService(String accessToken) throws AuthenticationException {\n		return UserApiService.OFFLINE;", "	public SocialInteractionsService createSocialInteractionsService(String accessToken) throws AuthenticationException {\n		return new OfflineSocialInteractions();"),
     ("JsonParser.parseString(json)", "new JsonParser().parse(json)"))
ours("eaglercraftonline/EaglercraftOnlineAccounts", ("start.getAccessToken(), start.getXuid(), start.getClientId(), start.getType())", 'start.getAccessToken(), "legacy")'))
ours("net/minecraft/client/main/WebMain", ('"0", Optional.empty(), Optional.empty(), User.Type.LEGACY)', '"0", "legacy")'))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",
     ("server.saveEverything(true, false, false);", "server.getPlayerList().saveAll();\n						server.saveAllChunks(true, false, false);"),
     ("			SkullBlockEntity.setup(cache, sessions, s);\n", "			SkullBlockEntity.setProfileCache(cache);\n			SkullBlockEntity.setSessionService(sessions);\n			SkullBlockEntity.setMainThreadExecutor(s);\n"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.18", "1.17.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.18"', '"made_in_1.17.1"'))
finish()
