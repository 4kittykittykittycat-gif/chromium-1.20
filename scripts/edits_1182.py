#!/usr/bin/env python3
"""1.18.2: all edits of 1.19 (edits_119.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1182.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
SERVER = "net/minecraft/client/server/IntegratedServer"
LISTENER = "net/minecraft/server/network/ServerGamePacketListenerImpl"
LOGIN = "net/minecraft/server/network/ServerLoginPacketListenerImpl"
TEXT = ("Component.translatable(", "new TranslatableComponent(")
begin()

# --- Minecraft: it opens worlds by itself here, there are no WorldOpenFlows yet
other(MC, "		if (v9 < 260) {\n", lambda o, n: (
    o.replace("v9 < 260", "v7 < Option.FRAMERATE_LIMIT.getMaxValue()").replace("(v9)", "(v7)"), n.replace("v9", "v7")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n		if (this.pause != v10)", swap(("v10", "v8")))
other(MC, "			v1.saveDataTag(v3.registryAccess()", lambda o, n: (
    "				v9.updateGlobals();\n", "				v9.updateGlobals();\n				if (" + HOSTED + "EaglerHosted.isActive()) {\n					v9.close();\n					v8.close();\n					v5.close(); // from here the worker has the world\n					this.eoLoadWorld(v5.getLevelId(), eoNew);\n					return;\n				}\n\n"))
other(MC, "	public void doWorldLoad(", swap(("	public void doWorldLoad(", "	private void doLoadLevel(\n"), ("this.getUser().getName(), java.util.Optional.empty()", "this.getUser().getGameProfile()")))
other(MC, "		this.clearLevel();\n		this.progressListener.set(null);\n", lambda o, n: (
    "			this.clearLevel();\n			this.progressListener.set(null);\n",
    "			boolean eoNew = !java.nio.file.Files.exists(v5.getLevelPath(LevelResource.LEVEL_DATA_FILE));\n			this.clearLevel();\n			this.progressListener.set(null);\n"))
other(MC, "	public double getGpuUtilization() {\n", swap(("	public double getGpuUtilization() {", "	public void loadLevel(String v0) {")))

# --- screens
TITLE = SCREENS + "TitleScreen"
other(TITLE, 'Component.translatable("menu.quit")', lambda o, n: (o.replace(*TEXT), n))
other(TITLE, 'Component.translatable("menu.online")', lambda o, n: (o.replace(*TEXT), n))
other(TITLE, "		if (this.minecraft.options.realmsNotifications().get()", swap(("realmsNotifications().get()", "realmsNotifications")))
other(SCREENS + "PauseScreen", 'Component.translatable("menu.shareToLan")', lambda o, n: (o.replace(*TEXT), n))
other(SCREENS + "PauseScreen", "v4.active = ", swap(("v4.active", "v3.active")))
other(SCREENS + "packs/PackSelectionScreen", '				Component.translatable("pack.openFolder")', lambda o, n: (o.replace(*TEXT), n))
other(SCREENS + "worldselection/EditWorldScreen", "		this.addRenderableWidget(\n			new Button(\n", swap(('Component.translatable("selectWorld.edit.openFolder")', 'new TranslatableComponent("selectWorld.edit.openFolder")')))
other(SCREENS + "worldselection/WorldSelectionList", "			CreateWorldScreen.openFresh(", lambda o, n: (
    "			this.minecraft.setScreen(CreateWorldScreen.createFresh(null));\n",
    n.replace("CreateWorldScreen.openFresh(this.minecraft, null);", "this.minecraft.setScreen(CreateWorldScreen.createFresh(null));").replace("CreateWorldScreen.openFresh(this.minecraft, this.screen)", "this.minecraft.setScreen(CreateWorldScreen.createFresh(this.minecraft.screen))")))
other(SCREENS + "worldselection/WorldSelectionList", "	private CompletableFuture<List<LevelSummary>> loadLevels() {\n", swap(
    ("	private CompletableFuture<List<LevelSummary>> loadLevels() {\n", "	public void refreshList(Supplier<String> v0, boolean v1) {\n")))

# --- the world's server
other(SERVER, "			int v4 = Math.max(2, this.minecraft.options.renderDistance()", swap(("options.renderDistance().get()", "options.renderDistance")))
other(SERVER, "this.minecraft.options.simulationDistance()", swap(("options.simulationDistance().get()", "options.simulationDistance")))
other(SERVER, "(int)(this.minecraft.options.entityDistanceScaling()", swap(("entityDistanceScaling().get()", "entityDistanceScaling")))
other(SERVER, "this.setSingleplayerProfile(", lambda o, n: (
    "this.setSingleplayerName(v1.getUser().getName());\n		this.setDemo(v1.isDemo());", "this.setSingleplayerName(" + HOSTED + "WorldHost.owner().getName());\n		this.setUUID(" + HOSTED + "WorldHost.owner().getId());"))
other(SERVER, "		this.minecraft.delayCrashRaw(v0);\n", swap(("delayCrashRaw(v0)", "delayCrash(() -> v0)")))
other(SERVER, '		v0.setDetail("Launched Version"', None)
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v17", swap(("broadcastSystemMessage", "broadcastMessage"), ("ChatType.SYSTEM)", "ChatType.SYSTEM, Util.NIL_UUID)")))
other(LOGIN, "		if (v2 != null && v0.name()", lambda o, n: (
    "		if (this.server.usesAuthentication() && !this.connection.isMemoryConnection()) {\n", """		if (!this.connection.isMemoryConnection()) { // a realm guest
			String v1 = this.gameProfile.getName();
			Component refused = v1.equalsIgnoreCase(this.server.getSingleplayerName())
				? Component.literal("That's the host's name. Pick another name to join.")
				: eaglercraftonline.RealmGuard.refuse(this.server, v1);
			if (refused != null) {
				this.disconnect(refused);
				return;
			}

			this.gameProfile = new GameProfile(null, v1); // the hub has no accounts to check
			this.state = ServerLoginPacketListenerImpl.State.READY_TO_ACCEPT;
			return;
		}

		if (this.server.usesAuthentication() && !this.connection.isMemoryConnection()) {
"""))

# --- chat: no keys and no signatures yet, and commands are chat
other(LISTENER, "	private void handleChat(ServerboundChatPacket v0", lambda o, n: (
    "	private void handleChat(TextFilter.FilteredText v0) {\n",
    "	private void handleChat(TextFilter.FilteredText v0) {\n		// /register and /login are handled here and never logged\n		if (v0.getRaw().startsWith(\"/\") ? eaglercraftonline.RealmGuard.onCommand(this, v0.getRaw().substring(1)) : eaglercraftonline.RealmGuard.onChat(this)) {\n			return;\n		}\n\n"))
other(LISTENER, "			if (this.tryHandleChat(", None)
other(LISTENER, "	private void sendPreviewResponse(", swap(("	private void sendPreviewResponse(", "	private void handleCommand(")))
other(LISTENER, "		if (this.server.previewsChat()) {\n", None)
other(LOGIN, "			Optional<ProfilePublicKey.Data> v3", None)
other("net/minecraft/client/multiplayer/PlayerInfo", "			if (v3 != null) {\n", None)
gone("net/minecraft/util/SignatureValidator")
other("net/minecraft/client/multiplayer/ClientPacketListener", "		this.minecraft.gui.handleSystemChat(", lambda o, n: (
    "		this.minecraft.gui.handleChat(v0.getType(), v0.getMessage(), v0.getSender());\n",
    n.replace("this.minecraft.gui.handleSystemChat(v2, v0.content())", "this.minecraft.gui.handleChat(v0.getType(), v0.getMessage(), v0.getSender())").replace("v0.content()", "v0.getMessage()")))
other("net/minecraft/client/gui/chat/StandardChatListener", "			Component v3 = v2x.decorate(v1, v2);\n", lambda o, n: (
    "		if (v0 != ChatType.CHAT) {\n			this.minecraft.gui.getChat().addMessage(v1);\n		} else {\n			this.minecraft.gui.getChat().enqueueMessage(v1);\n", """		if (v0 != ChatType.CHAT) {
			this.minecraft.gui.getChat().addMessage(eaglercraftonline.ChromiumTag.chat(v1));
		} else {
			net.minecraft.client.multiplayer.ClientPacketListener v3 = this.minecraft.getConnection();
			net.minecraft.client.multiplayer.PlayerInfo v4 = v2 == null || v3 == null ? null : v3.getPlayerInfo(v2);
			this.minecraft.gui.getChat().enqueueMessage(v4 != null ? eaglercraftonline.ChromiumTag.chat(v1, v4) : eaglercraftonline.ChromiumTag.chat(v1));
"""))

# --- files
other("net/minecraft/server/packs/VanillaPackResources", "	public Collection<ResourceLocation> getResources(", lambda o, n: (
    o.replace("Predicate<ResourceLocation> v3", "int v3, Predicate<String> v4"),
    n.replace("Predicate<ResourceLocation> v3", "int v3, Predicate<String> v4").replace("list(v0, v1, v2, v3)", "list(v0, v1, v2, v5 -> v4.test(v5.getPath().substring(v5.getPath().lastIndexOf('/') + 1)))")))
other("net/minecraft/util/HttpUtil", "				v6 = (HttpURLConnection)v1", lambda o, n: (o.replace("v1.openConnection", "v10.openConnection"), n.replace("v1.toString()", "v1")))
other("net/minecraft/util/HttpUtil", "					v6.setRequestProperty(", lambda o, n: (o.replace("v12.", "v13."), n))
other("net/minecraft/util/HttpUtil", "				v7 = v6.getInputStream();", lambda o, n: (o.replace("int v13", "int v14").replace("v11 =", "v12 ="), n.replace("int v13", "int v14").replace("v11 =", "v12 =")))
other("net/minecraft/server/level/ChunkMap", ")).thenApplyAsync(v1 -> {\n			this.level.getProfiler()", None)
other("net/minecraft/world/level/chunk/storage/IOWorker", "	public boolean isOldChunkAround(", None)
other("net/minecraft/world/level/levelgen/structure/placement/ConcentricRingsStructurePlacement", "		List<ChunkPos> v5 = ", lambda o, n: (
    "		List<ChunkPos> v4 = v0.getRingPositionsFor(this);\n		return v4 == null ? false : v4.contains(new ChunkPos(v2, v3));", "		return v0.eoIsRing(this, v2, v3);"))
other("net/minecraft/world/level/chunk/ChunkGenerator", "		List<ChunkPos> v6 = ", lambda o, n: ("		List<ChunkPos> v2 = this.getRingPositionsFor(v1);\n", "		List<ChunkPos> v2 = this.eoNearest(v1, v0);\n"))

# --- client mods, emotes, voice chat
for key in ("sneak", "sprint"):
    other("net/minecraft/client/Options", f'		"key.{key}", OptionInstance.noTooltip()', None)  # see Option below
other("net/minecraft/client/Options", "this.toggleCrouch::get", swap(("this.toggleCrouch::get", "() -> this.toggleCrouch")))
other("net/minecraft/client/Options", "this.toggleSprint::get", swap(("this.toggleSprint::get", "() -> this.toggleSprint")))
other("net/minecraft/client/MouseHandler", "			double v3 = (this.minecraft", swap(("discreteMouseScroll().get()", "discreteMouseScroll")))
other("net/minecraft/client/renderer/LightTexture", "float v29 = this.minecraft", swap(("float v29 =", "float v25 ="), ("this.minecraft", "(float)this.minecraft")))
other("net/minecraft/client/renderer/entity/ItemRenderer", "				if (v0.is(ItemTags.COMPASSES)", swap(("v0.is(ItemTags.COMPASSES)", "v0.is(Items.COMPASS)")))
skip('f = R / "net/minecraft/client/Options.java"', 'f = R / "net/minecraft/client/gui/screens/PauseScreen.java"', 'f = R / (CG + ".java")', 'for name in ("net/minecraft/util/DirectoryLock"')

other("net/minecraft/client/Minecraft", '				InputStream v9 = this.getClientPackSource().getVanillaPack().getResource(PackType.CLIENT_RESOURCES, new ResourceLocation("icons/', None)  # only writes a line into the log
other("net/minecraft/client/gui/screens/OnlineOptionsScreen", "new OptionInstance[]{", swap(("OptionInstance[]", "Option[]"), ("v1.realmsNotifications()", "Option.REALMS_NOTIFICATIONS"), ("v1.allowServerListing()", "Option.ALLOW_SERVER_LISTING")))
gone("net/minecraft/client/multiplayer/ProfileKeyPairManager")
other("net/minecraft/world/level/chunk/PalettedContainer", "v2x -> v2x.pack(", lambda o, n: ("v2x -> v2x.write(v0, v2));", "v2x -> ((PalettedContainer<T>)v2x).write(v0, v2));"))
skip('edit("net/minecraft/world/level/block/state/BlockBehaviour", ("		public Vec3 getOffset(')
CHUNKS = "net/minecraft/client/renderer/chunk/ChunkRenderDispatcher"
other(CHUNKS, "		public boolean resortTransparency(", swap(
    ("				this.updateGlobalBlockEntities(far);\n", "				this.updateGlobalBlockEntities(new java.util.HashSet<>(far));\n"),
    ("					c.hasBlocks.add(eaglercraftonline.Terrain.layer(i));\n				}\n			}\n\n			this.eoDone(c, all, far);", "					c.hasBlocks.add(eaglercraftonline.Terrain.layer(i));\n					c.hasLayer.add(eaglercraftonline.Terrain.layer(i));\n					c.isCompletelyEmpty = false;\n				}\n			}\n\n			this.eoDone(c, all, far);"),
    ("			ChunkRenderDispatcher.RenderChunk.RebuildTask.CompileResults r = task.compile((float)from.x, (float)from.y, (float)from.z, pack);\n			ChunkRenderDispatcher.CompiledChunk c = new ChunkRenderDispatcher.CompiledChunk();\n			c.visibilitySet = r.visibilitySet;\n",
     "			ChunkRenderDispatcher.CompiledChunk c = new ChunkRenderDispatcher.CompiledChunk();\n			Set<BlockEntity> eoFar = task.compile((float)from.x, (float)from.y, (float)from.z, c, pack);\n"),
    ("				BufferBuilder.RenderedBuffer b = r.renderedLayers.get(eaglercraftonline.Terrain.layer(i));\n				if (b != null) {\n					java.nio.ByteBuffer v = b.vertexBuffer();\n",
     "				if (c.hasLayer.contains(eaglercraftonline.Terrain.layer(i))) {\n					var b = pack.builder(eaglercraftonline.Terrain.layer(i)).popNextBuffer();\n					java.nio.ByteBuffer v = b.getSecond();\n					v.limit(v.position() + b.getFirst().vertexBufferSize());\n"),
    ("					c.hasBlocks.add(eaglercraftonline.Terrain.layer(i));\n					b.release();\n", ""),
    ("			this.eoDone(c, r.blockEntities, r.globalBlockEntities);\n", "			this.eoDone(c, List.of(), new java.util.ArrayList<>(eoFar));\n")))
other("net/minecraft/client/renderer/texture/SimpleTexture", "					vw4 = NativeImage.read(vw3);", lambda o, n: ("					NativeImage vw3 = NativeImage.read(vw2.getInputStream());\n", "					NativeImage vw3 = NativeImage.read(vw2.getInputStream());\n					if (vw1.getPath().equals(\"textures/entity/alex.png\")) {\n						net.lax1dude.eaglercraft.v1_8.profile.CustomSkin.wide(vw3);\n					}\n"))
skip('edit("net/minecraft/world/level/levelgen/Beardifier"')  # the structure pieces are kept in another way here
base("1.19")
edit("net/minecraft/client/Option",  # Minecraft's two options and the mods are one switch
     ("(v0, v1, v2) -> v0.toggleCrouch = v2\n", "(v0, v1, v2) -> {\n			v0.toggleCrouch = v2;\n			eaglercraftonline.mods.Mods.option(eaglercraftonline.mods.Mods.SNEAK, v2);\n		}\n"),
     ("(v0, v1, v2) -> v0.toggleSprint = v2\n", "(v0, v1, v2) -> {\n			v0.toggleSprint = v2;\n			eaglercraftonline.mods.Mods.option(eaglercraftonline.mods.Mods.SPRINT, v2);\n		}\n"))
ours("eaglercraftonline/Terrain", ("options.biomeBlendRadius().get()", "options.biomeBlendRadius"))
ours("eaglercraftonline/mods/Mods", ("o.toggleCrouch().get()", "o.toggleCrouch"), ("o.toggleCrouch().set(SNEAK.isOn())", "o.toggleCrouch = SNEAK.isOn()"), ("o.toggleSprint().set(SPRINT.isOn())", "o.toggleSprint = SPRINT.isOn()"))
ours("eaglercraftonline/mods/game/Glint", ("mc.getResourceManager().open(from)", "mc.getResourceManager().getResource(from).getInputStream()"))
ours("eaglercraftonline/emotes/Dancer", ("if (!r.visible || r.skipDraw) return;", "if (!r.visible) return;"))
ours("eaglercraftonline/mods/game/ToggleSneak", ("toggleCrouch().set(this.isOn())", "toggleCrouch = this.isOn()"))
ours("eaglercraftonline/mods/game/ToggleSprint", ("toggleSprint().set(this.isOn())", "toggleSprint = this.isOn()"))
ours("eaglercraftonline/TerrainTables", ("s.eoMoves()", "s.getBlock().getOffsetType() != net.minecraft.world.level.block.state.BlockBehaviour.OffsetType.NONE"),
     ("import net.minecraft.util.RandomSource;\n", ""), ("RandomSource r = RandomSource.create(42L);", "java.util.Random r = new java.util.Random(42L);"))
ours("eaglercraftonline/Hats",  # parts can't be made bigger here: over a helmet it's a hat of its own, with bigger blocks
     ("			part.xScale = part.yScale = part.zScale = helmet ? 1.14F : 1.0F;\n			ModelPart now = made.get(id);\n", "			float k = helmet ? 1.14F : 1.0F;\n			String as = helmet ? id + \"^\" : id;\n			ModelPart now = made.get(as);\n"),
     ("made.put(id, now = make(blocks));", "made.put(as, now = make(blocks, k));"), ("if (!id.equals(worn) ||", "if (!as.equals(worn) ||"), ("				worn = id;\n", "				worn = as;\n"),
     ("ModelPart make(float[][] blocks) {", "ModelPart make(float[][] blocks, float k) {"),
     ("new CubeDeformation(b[5])", "new CubeDeformation(b[2] * (k - 1.0F) / 2.0F + b[5], b[3] * (k - 1.0F) / 2.0F + b[5], b[4] * (k - 1.0F) / 2.0F + b[5])"),
     ("PartPose.offsetAndRotation(b[6], b[7], b[8],", "PartPose.offsetAndRotation(b[6] * k, b[7] * k, b[8] * k,"))

# --- B-910, second part: the check for walls looks one block further than the player and waits for the land there too
edit("net/minecraft/server/network/ServerGamePacketListenerImpl",
     ("double r = who.getBbWidth() / 2.0 + 0.01;", "double r = who.getBbWidth() / 2.0 + 1.01;"))

# --- texts: since 1.19 they are made like this. Our own files and edits do it that way too.
edit("net/minecraft/network/chat/Component",
     ("public interface Component extends Message, FormattedText {\n", """public interface Component extends Message, FormattedText {
	static MutableComponent literal(String v0) {
		return new TextComponent(v0);
	}

	static MutableComponent translatable(String v0, Object... v1) {
		return new TranslatableComponent(v0, v1);
	}

	static MutableComponent empty() {
		return new TextComponent("");
	}

"""))

# --- first settings for a weak school laptop, as in 26.2. What a player changes is kept.
edit("net/minecraft/client/Options",
     ("		this.renderDistance = v0.is64Bit() ? 12 : 8;", "		this.renderDistance = 6;"), ("		this.simulationDistance = v0.is64Bit() ? 12 : 8;", "		this.simulationDistance = 5;"),
     ("public int framerateLimit = 120;", "public int framerateLimit = 260;"), ("public CloudStatus renderClouds = CloudStatus.FANCY;", "public CloudStatus renderClouds = CloudStatus.FAST;"),
     ("public GraphicsStatus graphicsMode = GraphicsStatus.FANCY;", "public GraphicsStatus graphicsMode = GraphicsStatus.FAST;"))

# --- pause menu: no links to Mojang's pages, the rows below move up
f = R / (SCREENS + "PauseScreen.java")
s = f.read_text()
a, b = s.index("		String v2 = SharedConstants.getCurrentVersion().isStable() ?"), s.rindex("		this.addRenderableWidget(\n", 0, s.index('new TranslatableComponent("menu.options")'))
f.write_text(pause_rows(s, (a, b)))

# --- TeaVM fails on a folder that is already there
for name in ("net/minecraft/util/DirectoryLock", "net/minecraft/world/level/chunk/storage/RegionFileStorage", "net/minecraft/world/level/storage/LevelStorageSource", "net/minecraft/world/level/levelgen/structure/templatesystem/StructureManager",
             SCREENS + "worldselection/EditWorldScreen", SCREENS + "worldselection/CreateWorldScreen"):
    f = R / (name + ".java")
    s, n = re.subn(r"\bFiles\.createDirectories\((?:Files\.exists\((\w+)\) \? \1\.toRealPath\(\) : )?([\w.]+)\);", r"net.minecraft.FileUtil.createDirectoriesSafe(\2);", f.read_text())
    if not n:
        sys.exit(name + ": makes no folders")
    f.write_text(s)

# --- strongholds: the same as in 1.19.2, see there. Only what they are made from has other names.
src = (ROOT / "scripts/edits_1192.py").read_text()
made = src[src.index('s = s[:a] + """') + 13:src.index('""" + s[b:]\nfor a, b in (("Map<ConcentricRings')].lstrip('"')
for a, b in (("(Holder<StructureSet> v0, RandomState v1, ConcentricRingsStructurePlacement v2) {\n		return new ChunkGenerator.EoRings(this, v1, v2);", "(Holder<StructureSet> v0, ConcentricRingsStructurePlacement v2) {\n		return new ChunkGenerator.EoRings(this, v0, v2);"),
             ("		private final RandomState state;\n", ""), ("		private final HolderSet<Biome> biomes;", "		private final Set<Holder<Biome>> biomes;"), ("RandomSource random = RandomSource.create();", "Random random = new Random();"),
             ("EoRings(ChunkGenerator v0, RandomState v1, ", "EoRings(ChunkGenerator v0, Holder<StructureSet> v1, "), ("			this.state = v1;\n", ""),
             ("this.biomes = v2.preferredBiomes();", "this.biomes = v1.value().structures().stream().flatMap(v0xx -> v0xx.structure().value().biomes().stream()).collect(Collectors.toSet());"),
             ("setSeed(v0 instanceof FlatLevelSource ? 0L : v1.legacyLevelSeed())", "setSeed(v0.ringPlacementSeed)"), ("this.state.sampler()", "this.generator.climateSampler()"),
             ("eoIsRing(ConcentricRingsStructurePlacement v0, RandomState v1, ", "eoIsRing(ConcentricRingsStructurePlacement v0, "), ("eoNearest(ConcentricRingsStructurePlacement v0, RandomState v1, ", "eoNearest(ConcentricRingsStructurePlacement v0, ")):
    if made.count(a) != 1:
        sys.exit("strongholds: " + a)
    made = made.replace(a, b)
made = made.replace("this.ensureStructuresGenerated(v1);", "this.ensureStructuresGenerated();")
f = R / "net/minecraft/world/level/chunk/ChunkGenerator.java"
s = f.read_text()
a, b = s.index("	private CompletableFuture<List<ChunkPos>> generateRingPositions("), s.index("	protected abstract Codec<? extends ChunkGenerator> codec();")
s = s[:a] + made + s[b:]
for a, b in (("Map<ConcentricRingsStructurePlacement, CompletableFuture<List<ChunkPos>>> ringPositions", "Map<ConcentricRingsStructurePlacement, ChunkGenerator.EoRings> ringPositions"),
             ("		CompletableFuture<List<ChunkPos>> v1 = this.ringPositions.get(v0);\n		return v1 != null ? v1.join() : null;", "		ChunkGenerator.EoRings v1 = this.ringPositions.get(v0);\n		return v1 != null ? v1.all() : null;")):
    if s.count(a) != 1:
        sys.exit("ChunkGenerator: " + a)
    s = s.replace(a, b)
f.write_text(s)

# --- the rules for old worlds: all of them ready at the start took 70 s and all of the page's memory. Newer versions make
# only the one that is needed, when it is needed. The same happens here when nobody runs these tasks.
edit("net/minecraft/util/datafix/DataFixers",
     ("		return v0.build(Util.bootstrapExecutor());\n", "		return v0.build(task -> {\n		});\n"))

# --- shader files as text: our LWJGL doesn't have the method that is used here
edit("com/mojang/blaze3d/platform/TextureUtil",
     ("			return MemoryUtil.memASCII(v1, v2);\n", "			byte[] v3 = new byte[v2];\n			v1.get(v3);\n			return new String(v3, java.nio.charset.StandardCharsets.US_ASCII);\n"))

# --- decompiler: generics
edit("net/minecraft/world/level/chunk/ChunkGenerator",
     ("flatMap(v0x -> ((ConfiguredStructureFeature)v0x.value()).biomes().stream())", "flatMap(v0x -> ((ConfiguredStructureFeature<?, ?>)v0x.value()).biomes().stream())"))

# --- small differences for our own files
edit(SCREENS + "Screen", ("	public void tick() {\n", "	protected void rebuildWidgets() {\n		this.clearWidgets();\n		this.setFocused(null);\n		this.init();\n	}\n\n	public void tick() {\n"))
edit(SCREENS + "worldselection/SelectWorldScreen", ("import net.minecraft.network.chat.CommonComponents;\n", "import net.minecraft.network.chat.CommonComponents;\nimport net.minecraft.network.chat.Component;\n"))
edit("net/minecraft/world/level/storage/LevelStorageSource", ("takeOut(this.levelDirectory.path(), ", "takeOut(this.levelPath, "))
for f in OURS.rglob("*.java"):
    s = t = f.read_text()
    s = s.replace("UUIDUtil.createOfflinePlayerUUID(", "net.minecraft.world.entity.player.Player.createPlayerUUID(").replace("import net.minecraft.core.UUIDUtil;\n", "")
    s = s.replace("c.getContents() instanceof TranslatableContents t", "c instanceof TranslatableComponent t").replace("import net.minecraft.network.chat.contents.TranslatableContents;", "import net.minecraft.network.chat.TranslatableComponent;")
    s = re.sub(r"\.sendSystemMessage\((.*)\);\n", r".sendMessage(\1, net.minecraft.Util.NIL_UUID);\n", s)
    s = s.replace("CommonComponents.EMPTY", "Component.empty()").replace("options.renderDistance().get()", "options.renderDistance").replace("options.simulationDistance().get()", "options.simulationDistance").replace("options.entityDistanceScaling().get().floatValue()", "options.entityDistanceScaling")
    if s != t:
        f.write_text(s)
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerCapedSkinWidget", ("import net.minecraft.network.chat.CommonComponents;", "import net.minecraft.network.chat.Component;"))
ours("eaglercraftonline/RealmHost", ('mc.player.command("realm " + cmd);', 'mc.player.chat("/realm " + cmd);'))
ours("eaglercraftonline/LandAhead", ("SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)", "SectionPos.blockToSectionCoord(net.minecraft.util.Mth.floor(x)), SectionPos.blockToSectionCoord(net.minecraft.util.Mth.floor(z))"))
ours("net/minecraft/server/packs/AssetMapPack", ("ResourceLocation.tryBuild(namespace, key.substring(base.length()))", 'ResourceLocation.tryParse(namespace + ":" + key.substring(base.length()))'))
AUTH = "com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService"
ours(AUTH, ("	@Nullable\n	public ServicesKeyInfo getServicesKey() {\n		return null;\n	}\n\n", ""),
     ("\n		@Override\n		public String getSecurePropertyValue(Property property) {\n			return property.getValue();\n		}\n", ""))
f = OURS / "net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost.java"
s = f.read_text()
a, b = s.index("		WorldLoader.InitConfig config = "), s.index("	private static void join() {")
s = s[:a] + """		WorldStem stem = WorldStem.load(new WorldStem.InitConfig(packs, Commands.CommandSelection.INTEGRATED, 2, safeMode), WorldStem.DataPackConfigSupplier.loadFromWorld(access),
			WorldStem.WorldDataSupplier.loadFromWorld(access), Util.backgroundExecutor(), Runnable::run).get();
		stem.updateGlobals();
		YggdrasilAuthenticationService auth = new YggdrasilAuthenticationService(Proxy.NO_PROXY);
		com.mojang.authlib.minecraft.MinecraftSessionService sessions = auth.createMinecraftSessionService();
		com.mojang.authlib.GameProfileRepository names = auth.createProfileRepository();
		GameProfileCache cache = new GameProfileCache(names, new java.io.File(directory(), MinecraftServer.USERID_CACHE_FILE.getName()));
		GameProfileCache.setUsesAuthentication(false);
		server = MinecraftServer.spin(thread -> {
			IntegratedServer s = new IntegratedServer(thread, null, access, packs, stem, sessions, names, cache, Progress::new);
			cache.setExecutor(s);
			SkullBlockEntity.setup(cache, sessions, s);
			return s;
		});
	}

""" + s[b:]
s = s.replace("import net.minecraft.server.Services;\n", "").replace("import net.minecraft.server.WorldLoader;\n", "")
f.write_text(s)

# --- our own files, where they say which version this is
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.19", "1.18.2"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.19"', '"made_in_1.18.2"'))

# --- "[Server] maz_35 is cool" comes without its sender here. The game's own message says who it was, before anybody it is about.
ours("eaglercraftonline/ChromiumTag",
     ('t.getKey().equals("chat.type.admin") && t.getArgs()', '(t.getKey().equals("chat.type.admin") || t.getKey().equals("chat.type.announcement") || t.getKey().equals("chat.type.emote")) && t.getArgs()'))

# --- the data packs are put to use on this thread, like in the page and in the versions after this one. On the pool's own threads
# a world with functions in a data pack never opened.
f = OURS / "net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost.java"
s = f.read_text()
for a, b in (("WorldStem.load(new WorldStem.InitConfig(", "onThisThread(here -> WorldStem.load(new WorldStem.InitConfig("),
             ("Util.backgroundExecutor(), Runnable::run).get();", "Util.backgroundExecutor(), here)).get();"),
             ("	private static void start(Path saves, String level, boolean safeMode)", """	private static <T> java.util.concurrent.CompletableFuture<T> onThisThread(java.util.function.Function<java.util.concurrent.Executor, java.util.concurrent.CompletableFuture<T>> work) throws InterruptedException {
		java.util.concurrent.LinkedBlockingQueue<Runnable> tasks = new java.util.concurrent.LinkedBlockingQueue<>();
		java.util.concurrent.CompletableFuture<T> all = work.apply(tasks::add);
		while (!all.isDone()) {
			Runnable next = tasks.poll(100L, java.util.concurrent.TimeUnit.MILLISECONDS);
			if (next != null) {
				next.run();
			}
		}
		return all;
	}

	private static void start(Path saves, String level, boolean safeMode)""")):
    if s.count(a) != 1:
        sys.exit("WorldHost: " + a)
    s = s.replace(a, b)
f.write_text(s)

finish()
