#!/usr/bin/env python3
"""1.15.2: all edits of 1.16 (edits_116.py), except where the game is different. Those are here.
Screens draw without a PoseStack, buttons have plain text, texts have no fonts, and worlds are opened in another way.

Usage: python3 -I scripts/edits_1152.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
SERVER = "net/minecraft/client/server/IntegratedServer"
MSERVER = "net/minecraft/server/MinecraftServer"
SPRITE = "net/minecraft/client/renderer/texture/TextureAtlasSprite"
IO = "net/minecraft/world/level/chunk/storage/IOWorker"
GENERATOR = "net/minecraft/world/level/chunk/ChunkGenerator"
STORAGE = "net/minecraft/world/level/storage/LevelStorageSource"
ACTIVE = "		if (" + HOSTED + "EaglerHosted.isActive()) {\n"


def before(name, *pairs):
    """Gives a file the words it has in 1.16, so that the edits below find their places."""
    f = R / (name + ".java")
    s = f.read_text()
    for a, b in pairs:
        if a not in s:
            sys.exit(f"{name}: not there: {a[:120]!r}")
        s = s.replace(a, b)
    f.write_text(s)


begin()

# --- startup and the main loop
other("net/minecraft/Util", "	private static ExecutorService makeExecutor(String v0) {\n", lambda o, n: (
    "	private static ExecutorService makeBackgroundExecutor() {\n", n.replace("makeExecutor(String v0)", "makeBackgroundExecutor()").replace("GreenExecutor(v0, 4)", 'GreenExecutor("Main", 4)')))
other("net/minecraft/Util", "	private static ExecutorService makeIoExecutor() {\n", None)  # there is one pool only
other(MC, "		if (v6 < Option.FRAMERATE_LIMIT.getMaxValue()) {\n", swap(("v6", "v5")))
MENU = "							this.selfTest();\n						}\n					}),\n"
other(MC, "						this.selfTest();\n", lambda o, n: (MENU, MENU.replace("					}),\n", "\n						net.lax1dude.eaglercraft.v1_8.internal.PlatformBootSignal.menuReady();\n					}),\n")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n", lambda o, n: (o.replace("v7", "v6"), n.replace("v7", "v6")))
other(MC, "			&& !this.singleplayerServer.isPublished()\n", lambda o, n: (o.replace("v7", "v6"), n.replace("v7", "v6")))
other(MC, "		} catch (Throwable var6) {\n", lambda o, n: (o.replace("var6", "var5").replace("CrashReport v6 =", "CrashReport v4 ="), n.replace("var6", "var5").replace("CrashReport v6 =", "CrashReport v4 =")))
other(MC, "		} catch (ReportedException var5) {\n", lambda o, n: (o.replace("var5", "var4"), n.replace("var5", "var4")))

# --- opening a world: the page makes its first file, everything else is done by the world's own thread
other(MC, "				v9.serverResources().updateGlobals();\n", None)
other(MC, "			this.clearLevel();\n			this.progressListener.set(null);\n", lambda o, n: (
    "		this.clearLevel();\n		LevelStorage v3 = this.levelSource.selectLevel(v0, null);\n		LevelData v4 = v3.prepareLevel();\n",
    "		this.clearLevel();\n		LevelStorage v3 = this.levelSource.selectLevel(v0, null);\n		LevelData v4 = v3.prepareLevel();\n		boolean eoNew = v4 == null;\n"))
other(MC, "	private void doLoadLevel(\n", lambda o, n: (
    "	public void selectLevel(String v0, String v1, @Nullable LevelSettings v2) {\n", n[:n.index("	private void doLoadLevel(\n")] + "	public void selectLevel(String v0, String v1, @Nullable LevelSettings v2) {\n"))
other(MC, "	public void loadLevel(String v0) {\n", swap(("	public void loadLevel(String v0) {", "	public void selectLevel(String v0, String v1, @Nullable LevelSettings v2) {")))
other(MC, "			crash(this.delayedCrash.get());\n", None)

# --- the world's server
other(SERVER, "(int)(this.minecraft.options.entityDistanceScaling", None)
other(SERVER, "return this.minecraft.options.syncWrites;", None)
other(SERVER, "v1.getProxy(), v1.getFixerUpper()", lambda o, n: (
    'super(new File(v0.gameDirectory, "saves"), v0.getProxy(), v0.getFixerUpper(),', "super(new File(" + HOSTED + 'WorldHost.directory(), "saves"), java.net.Proxy.NO_PROXY, net.minecraft.util.datafix.DataFixers.getDataFixer(),'))
other(SERVER, "this.setSingleplayerName(v1.getUser().getName());\n", lambda o, n: (
    "this.setSingleplayerName(v0.getUser().getName());", "this.setSingleplayerName(" + HOSTED + "WorldHost.owner().getName());\n		this.setUUID(" + HOSTED + "WorldHost.owner().getId());"))
other("net/minecraft/server/players/PlayerList", "		this.broadcastMessage(v17.withStyle(", lambda o, n: (o.replace("v17", "v14").replace(", ChatType.SYSTEM, Util.NIL_UUID", ""), n.replace("v17", "v14").replace(", ChatType.SYSTEM, Util.NIL_UUID", "")))
other(MSERVER, "CompletableFuture<Void> v1 = CompletableFuture.<ImmutableList", None)

# --- saving: IOWorker is a class of our own here (overlay), with the same words as in 1.16
gone(IO, "net/minecraft/world/level/storage/PrimaryLevelData", "net/minecraft/client/sounds/LoopingAudioStream", SCREENS + "packs/PackSelectionScreen", SCREENS + "packs/PackSelectionModel", SCREENS + "packs/TransferableSelectionList",
     "net/minecraft/server/packs/VanillaPackResources")
(R / (IO + ".java")).unlink()
skip('for name in ("net/minecraft/util/DirectoryLock"')
other(STORAGE, "			Path vw1 = LevelStorageSource.this.getBackupPath();\n", None)
other(STORAGE, "takeOut(this.levelDirectory.path(), ", None)

# --- chat, names, tab list
other("net/minecraft/client/gui/Gui", "			if (!this.minecraft.options.keyPlayerList.isDown()", swap(("v24", "v22")))
other("net/minecraft/client/multiplayer/ClientPacketListener", "		this.minecraft.gui.handleChat(v0.getType(), v0.getMessage(), v0.getSender());\n", lambda o, n: (
    o.replace(", v0.getSender()", ""), n.replace(", v0.getSender()", "")))
other("net/minecraft/client/gui/chat/StandardChatListener", "		if (v0 != ChatType.CHAT) {\n", lambda o, n: (
    "		this.minecraft.gui.getChat().addMessage(v1);\n", "		this.minecraft.gui.getChat().addMessage(eaglercraftonline.ChromiumTag.chat(v1));\n"))
other("net/minecraft/client/renderer/entity/EntityRenderer", "			this.renderNameTag(v0, v0.getDisplayName()", lambda o, n: (
    o.replace("v0.getDisplayName()", "v0.getDisplayName().getColoredString()"), n.replace("maybe", "maybe")))

# --- files, texts and settings
other("net/minecraft/locale/Language", "	public static void loadFromJson(", None)
other("net/minecraft/client/Options", "new TypeToken<List<String>>() {}", None)
other("net/minecraft/server/players/GameProfileCache", "	private static final TypeToken<List<", None)
other("net/minecraft/client/sounds/SoundManager", "new TypeToken<Map<String, SoundEventRegistration>>() {}", None)
other("net/minecraft/client/Options", "public GraphicsStatus graphicsMode = ", lambda o, n: ("public boolean fancyGraphics = true;", "public boolean fancyGraphics = false;"))
other("net/minecraft/network/chat/Component", "public interface Component extends Message, FormattedText {\n", lambda o, n: (
    "public interface Component extends Message, Iterable<Component> {\n", n.replace("public interface Component extends Message, FormattedText {\n", "public interface Component extends Message, Iterable<Component> {\n").replace("static MutableComponent", "static Component")))
other("net/minecraft/util/datafix/DataFixers", "		return v0.build(Util.bootstrapExecutor());\n", None)  # see below
skip('f = R / "net/minecraft/client/gui/screens/worldselection/WorldGenSettingsComponent.java"', 'f = R / "net/minecraft/server/packs/FilePackResources.java"')

# strongholds are found in a class of their own here, see below
skip('f = R / (GENERATOR + ".java")', 'f = R / (TALK + ".java")', 'f = R / (SCREENS + "PauseScreen.java")')
for start in (", this.generator.climateSampler()", "SectionPos.sectionToBlockCoord(v15, 8), 0", "v0.getGenerationSettings()", "112, this.biomes::contains"):
    other(GENERATOR, start, None)
other(SCREENS + "OptionsScreen", "		if (!v3.equals(v1)) {\n", None)
# --- screens
TITLE = SCREENS + "TitleScreen"
other("net/minecraft/client/multiplayer/ClientPacketListener", "		if (!v0.forgetOldData()) {\n", None)  # 1.15 has no such packets
other("net/minecraft/server/level/ServerChunkCache", "			v2.getFullChunkFuture().getNow(", None)  # 1.15 counts all mobs
other(TITLE, 'new TranslatableComponent("menu.quit")', swap(('new TranslatableComponent("menu.quit")', 'I18n.get("menu.quit")')))
other(TITLE, 'new TranslatableComponent("menu.online")', lambda o, n: ('I18n.get("menu.online"), v0x -> this.realmsButtonClicked())', 'Component.literal("Realms"), v0x -> eaglercraftonline.Screens.realms(this))'))
other(TITLE, "this.minecraft.options.skipMultiplayerWarning ?", lambda o, n: ("			if (this.minecraft.options.skipMultiplayerWarning) {\n", "			if (true) {\n"))
other(TITLE, "			if (this.minecraft.isProbablyModded()) {\n", lambda o, n: (o.replace("v11", "v10"), n.replace("v11", "v10").replace("v0.drawCenteredString(this.font", "this.drawCenteredString(this.font").replace("| v9", "| v8")))
other(TITLE, "			v0.drawCenteredString(this.font, \"Current Account", None)
other(SCREENS + "PauseScreen", 'new TranslatableComponent("menu.shareToLan")', lambda o, n: ('I18n.get("menu.shareToLan"), v0x -> this.minecraft.setScreen(new ShareToLanScreen(this))', 'Component.literal("Realms"), v0x -> this.minecraft.setScreen(new eaglercraftonline.RealmHostScreen(this))'))
LIST = SCREENS + "multiplayer/ServerSelectionList"
other(LIST, "				if (vw1 > 0) {\n", swap(("				if (vw1 > 0) {", "				if (vw0 > 0) {")))
other(LIST, "				if (vw1 < this.screen.getServers().size() - 1) {\n", swap(("				if (vw1 < this", "				if (vw0 < this")))
other(SCREENS + "multiplayer/JoinMultiplayerScreen", "drawCenteredString(v0, this.font, this.title", None)
OPEN = '		this.addRenderableWidget(new Button(this.width / 2 - 100, this.height / 4 + 48 + 5, 200, 20, I18n.get("selectWorld.edit.openFolder"), v0x -> {\n'
other(SCREENS + "worldselection/EditWorldScreen", "		this.addRenderableWidget(\n", lambda o, n: (OPEN, ACTIVE + """			String eo = this.levelId;
			LevelStorageSource eoSource = this.minecraft.getLevelSource();
			this.addRenderableWidget(new Button(this.width / 2 - 100, this.height / 4 + 48 + 5, 200, 20, "Export World", v0x -> this.minecraft.setScreen(new eaglercraftonline.WorkScreen("Exporting World",
				v1x -> eaglercraftonline.WorldFiles.takeOut(eoSource.getBaseDir().resolve(eo), eo, eo, v1x), () -> this.minecraft.setScreen(this)))));
			this.renameButton = this.addRenderableWidget(new Button(this.width / 2 - 100, this.height / 4 + 144 + 5, 98, 20, I18n.get("selectWorld.edit.save"), v0x -> this.onRename()));
			this.addRenderableWidget(new Button(this.width / 2 + 2, this.height / 4 + 144 + 5, 98, 20, I18n.get("gui.cancel"), v0x -> this.callback.accept(false)));
			LevelData eoData = eoSource.getDataTagFor(eo);
			this.nameEdit = new EditBox(this.font, this.width / 2 - 100, 53, 200, 20, I18n.get("selectWorld.enterName"));
			this.nameEdit.setValue(eoData == null ? "" : eoData.getLevelName());
			this.nameEdit.setResponder(v0x -> this.renameButton.active = !v0x.trim().isEmpty());
			this.children.add(this.nameEdit);
			v0.active = eoSource.getFile(eo, "icon.png").isFile();
			this.setInitialFocus(this.nameEdit);
			return;
		}

""" + OPEN))
other(SCREENS + "worldselection/WorldSelectionList", "			this.minecraft.setScreen(new CreateWorldScreen(null));", None)  # an empty list stays open here
other(SCREENS + "worldselection/EditWorldScreen", "this.levelAccess.getIconFile()", None)
other(SCREENS + "worldselection/SelectWorldScreen", "import net.minecraft.network.chat.CommonComponents;\n", lambda o, n: ("import net.minecraft.client.resources.language.I18n;\n", "import net.minecraft.client.resources.language.I18n;\nimport net.minecraft.network.chat.Component;\n"))
other("net/minecraft/client/gui/components/AbstractWidget", "	public int getHeight() {\n", lambda o, n: ("	public int getWidth() {\n", n[:n.index("	public int getHeight() {\n")] + "	public int getHeight() {\n		return this.height;\n	}\n\n	public int getWidth() {\n"))
other(SCREENS + "Screen", "	public void render(PoseStack v0, int v1, int v2, float v3) {\n", None)
other(SCREENS + "Screen", "		for (int v4 = 0; v4 < this.buttons.size(); v4++) {\n", None)
other(SCREENS + "Screen", "	@Override\n	protected void rebuildWidgets() {\n", None)
STYLE = "net/minecraft/network/chat/Style"
other(STYLE, "	public Style withColor(@Nullable ChatFormatting", None)
other(STYLE, "	public Style withStrikethrough(Boolean v0) {\n", None)
other("net/minecraft/world/entity/Entity", "	public BlockPos blockPosition() {\n", lambda o, n: ("	public BlockPos getCommandSenderBlockPosition() {\n", n.replace("	public BlockPos blockPosition() {\n", "	public BlockPos blockPosition() {\n		return new BlockPos(this);\n	}\n\n	public BlockPos getCommandSenderBlockPosition() {\n")))
other("net/minecraft/client/multiplayer/ServerStatusPinger", "Connection.connectToServer(InetAddress", swap(("v2.getHost()", "v1.getHost()"), ("v2.getPort()", "v1.getPort()")))
# --- client mods, emotes, voice chat
MODS = "eaglercraftonline.mods.Mods."
GUI = "net/minecraft/client/gui/Gui"
other(GUI, "					this.blit(v0, (this.screenWidth - 15) / 2,", lambda o, n: tuple(x.replace("blit(v0, ", "blit(") for x in (o, n.replace("v0.pushPose();", "RenderSystem.pushMatrix();").replace("v0.popPose();", "RenderSystem.popMatrix();")
    .replace("v0.translate(" + MODS + "CENTERED.x(), " + MODS + "CENTERED.y(), 0.0);", "RenderSystem.translated(" + MODS + "CENTERED.x(), " + MODS + "CENTERED.y(), 0.0);"))))
other(GUI, "		if (!v1.isEmpty()) {\n", lambda o, n: tuple(x.replace("v1.", "v0.").replace("int v2 = 0;", "int v1 = 0;") for x in (o, n)))
other(GUI, "		this.renderEffects(v0);\n", swap(("this.renderEffects(v0);", "this.renderEffects();")))
TIP = "v0.getTooltipLines(\n			this.minecraft.player, this.minecraft.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL\n		)"
other(SCREENS + "Screen", "		return v0.getTooltipLines(", lambda o, n: (f"		List<Component> v1 = {TIP};\n", f"		List<Component> v1 = {MODS}tooltip(v0, {TIP});\n"))
other("net/minecraft/client/multiplayer/MultiPlayerGameMode", "		this.ensureHasSentCarriedItem();\n", swap(("ServerboundInteractPacket(v1, v0.isShiftKeyDown())", "ServerboundInteractPacket(v1)")))
other("net/minecraft/client/multiplayer/ClientLevel", "		if (!v10.isCollisionShapeFullBlock(this, v6)) {\n", None)  # no particles in the air yet
other("net/minecraft/client/multiplayer/ClientLevel", "		boolean v2 = this.effects().constantAmbientLight();\n", None)  # the shades are baked into the models here: FaceBakery
other("net/minecraft/client/multiplayer/ClientLevel", "	@Override\n	public float getShade(", swap(("	@Override\n	public float getShade(", "	public float getSkyDarken(float v0) {\n"), ("this.dimensionType().timeOfDay(v1)", "this.dimension.getTimeOfDay(v1, v0)")))
other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v62 = v29.getBuffer(", swap(("v62 = v29.", "v60 = v29.")))
ITEMS = "net/minecraft/client/renderer/entity/ItemRenderer"
other(ITEMS, "				if (v0.getItem() == Items.COMPASS", None)
other(ITEMS, "		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.armorGlint()", None)
other(ITEMS, "		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glintDirect()", None)
other(ITEMS, "		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glint() :", swap(("GLINT.none(false)", "GLINT.none(!v2)")))
other("net/minecraft/client/renderer/entity/player/PlayerRenderer", "		ItemStack v2 = v0.getItemInHand(v1);\n", lambda o, n: ("		HumanoidModel.ArmPose v4 = HumanoidModel.ArmPose.EMPTY;\n", n[:n.index("		ItemStack v2")].replace("v1 ==", "v3 ==") + "		HumanoidModel.ArmPose v4 = HumanoidModel.ArmPose.EMPTY;\n"))
other(SCREENS + "Screen", "	protected <T extends GuiEventListener> T addWidget(T v0) {\n", swap(("	protected <T extends GuiEventListener> T addWidget(T v0) {\n", "	protected <T extends AbstractWidget> T addButton(T v0) {\n")))
base("1.16")
edit("net/minecraft/client/renderer/block/model/FaceBakery", ("	private int getShadeValue(Direction v0) {\n", "	private int getShadeValue(Direction v0) {\n		if (eaglercraftonline.mods.Mods.option(eaglercraftonline.mods.Mods.NO_SHADING)) {\n			return -1;\n		}\n\n"))
ours("eaglercraftonline/AirParticles", ("return l.getNoiseBiome(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2).getAmbientParticle().isPresent();", "return false;"))
ours("eaglercraftonline/mods/Mods", ("	/** One that Minecraft's own options switch too. */\n", "	/** Is it on? This one can be asked before anything else is there. */\n	public static boolean option(Mod m) {\n		load();\n		return m.isOn();\n	}\n\n	/** One that Minecraft's own options switch too. */\n"))
ours("eaglercraftonline/mods/game/NoShading", ("if (mc.level != null && mc.levelRenderer != null) mc.levelRenderer.allChanged(); // the sides' brightness is part of the chunks", "if (mc.screen instanceof eaglercraftonline.mods.ModsScreen) mc.execute(() -> mc.reloadResourcePacks()); // the sides' brightness is part of the block models"))
for name in ("net/minecraft/client/gui/Gui", "net/minecraft/client/renderer/GameRenderer"):
    f = R / (name + ".java")
    s = re.sub(r"GuiGraphics\.of\(v\d+\)", "GuiGraphics.SCREEN", f.read_text())
    f.write_text(re.sub(r"(APPLE_SKIN\.(?:health|food)\([\w.]+), v1,", r"\1, v0,", s))
# the chunk thread: shades are in the colors of a model's pieces, and worlds have a dimension instead of a type
ours("eaglercraftonline/TerrainTables",
     ("(level.dimensionType().hasSkyLight() ? 4 : 0));\n		for (Direction d : SIDES) f32(level.getShade(d, true));\n		f32(level.getShade(Direction.UP, false));\n",
      "(level.dimension.isHasSkyLight() ? 4 : 0) | 128);\n		for (int i = 0; i < 7; ++i) f32(1.0F);\n"),
     ("s.getBlock() instanceof HalfTransparentBlock || s.getBlock() instanceof LeavesBlock", "s.getBlock() == Blocks.GLASS || s.getBlock() instanceof net.minecraft.world.level.block.StainedGlassBlock"),
     ("s.emissiveRendering(none, SPOT)", "s.emissiveRendering()"), ("net.minecraft.world.level.block.state.BlockBehaviour.OffsetType", "net.minecraft.world.level.block.Block.OffsetType"),
     ("		@Override\n		public float getShade(Direction d, boolean shade) {\n			return 1.0F;\n		}\n\n", ""), (" | (q.isShade() ? 8 : 0)", ""))
rename("eaglercraftonline/Terrain", ("level.dimensionType().hasSkyLight()", "level.dimension.isHasSkyLight()"))
ours("eaglercraftonline/Terrain", ("i == 3 ? RenderType.translucent() : RenderType.tripwire();", "RenderType.translucent();"))

# --- the rest of opening a world
edit(MC,
     ("			v2 = new LevelSettings(v4);\n		}\n", "			v2 = new LevelSettings(v4);\n		}\n\n" + ACTIVE + """			if (eoNew) {
				v4.setDifficulty(this.options.difficulty);
				v3.saveLevelData(v4);
				if (v2.hasStartingBonusItems()) {
					""" + HOSTED + """WorldHost.markBonus(this.levelSource.getBaseDir().resolve(v0));
				}
			}

			this.eoLoadWorld(v0, eoNew); // from here the worker has the world
			return;
		}
"""),
     ("			crash(this.delayedCrash.get());\n", "			crash(this.delayedCrash);\n"))
edit(SERVER,
     ("this.setDemo(v0.isDemo());", ""), ("			this.setDifficulty(this.minecraft.options.difficulty, true);\n", "			this.setDifficulty(Difficulty.NORMAL, true);\n"),
     ("		return this.minecraft.level.getLevelData().getDifficulty();\n", "		return this.getLevel(DimensionType.OVERWORLD).getLevelData().getDifficulty();\n"))
edit(MSERVER, ("if (v27 && !GraphicsEnvironment.isHeadless()) {", "if (false) {"),
     ("	public void forkAndRun() {\n", "	/** 1.16 has these. */\n	public ServerLevel overworld() {\n		return this.getLevel(DimensionType.OVERWORLD);\n	}\n\n	public void forkAndRun() {\n"))
edit("net/minecraft/world/level/chunk/storage/RegionFileStorage",
     ("	@Override\n	public void close() throws IOException {\n", "	/** Everything that changed goes to the browser's storage. */\n	void eoFlush() throws IOException {\n		for (RegionFile v0 : this.regionCache.values()) {\n			v0.eoFlush();\n		}\n	}\n\n	@Override\n	public void close() throws IOException {\n"))
edit("net/minecraft/world/level/chunk/storage/RegionFile", ("	@Override\n	public void close() throws IOException {\n", "	void eoFlush() throws IOException {\n		this.file.force(true);\n	}\n\n	@Override\n	public void close() throws IOException {\n"))
edit("net/minecraft/util/datafix/DataFixers", ("		return v0.build(Util.backgroundExecutor());\n", "		return v0.build(task -> {\n		});\n"))
f = R / "net/minecraft/server/level/ServerChunkCache.java"
f.write_text(f.read_text().replace("this.level.dimension().location()", "this.level.dimension.getType()"))

# --- the game's own files come from the page's asset map
PACK = "net/minecraft/server/packs/VanillaPack"
edit(PACK,
     ("JAR_FILESYSTEM_BY_TYPE = Util.make(Maps.newHashMap(), v0 -> {", "JAR_FILESYSTEM_BY_TYPE = " + HOSTED + "EaglerHosted.isActive() ? Maps.newHashMap() : Util.<Map<PackType, FileSystem>>make(Maps.newHashMap(), v0 -> {"),
     ("	public Collection<ResourceLocation> getResources(PackType v0, String v1, String v2, int v3, Predicate<String> v4) {\n", "	public Collection<ResourceLocation> getResources(PackType v0, String v1, String v2, int v3, Predicate<String> v4) {\n" + ACTIVE + "			return Sets.newHashSet(AssetMapPack.list(v0, v1, v2, v5 -> v4.test(v5.getPath().substring(v5.getPath().lastIndexOf('/') + 1))));\n		}\n\n"),
     ("	protected InputStream getResourceAsStream(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n", "	protected InputStream getResourceAsStream(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n" + ACTIVE + "			return AssetMapPack.open(v2);\n		}\n\n"),
     ('		return VanillaPack.class.getResourceAsStream("/" + v0);', "		return " + HOSTED + 'EaglerHosted.isActive() ? AssetMapPack.open(v0) : VanillaPack.class.getResourceAsStream("/" + v0);'),
     ("	public boolean hasResource(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n", "	public boolean hasResource(PackType v0, ResourceLocation v1) {\n		String v2 = createPath(v0, v1);\n" + ACTIVE + "			return AssetMapPack.has(v2);\n		}\n\n"))
f = R / "net/minecraft/server/packs/FileResourcePack.java"
s = f.read_text()
for a, b in (("import java.util.zip.ZipEntry;\nimport java.util.zip.ZipFile;\n", "import eaglercraftonline.PackZip;\nimport eaglercraftonline.ZipReader;\n"), ("return v1.getInputStream(v2);", "return v1.open(v2);"),
             ("new ZipFile(", "new PackZip("), ("ZipEntry", "ZipReader.Entry"), ("Enumeration<? extends ZipReader.Entry>", "Enumeration<ZipReader.Entry>")):
    if a not in s:
        sys.exit("FileResourcePack: " + a)
    s = s.replace(a, b)
f.write_text(re.sub(r"\bZipFile\b", "PackZip", s))

# --- texts and buttons: ours say Component, the ones of 1.15 want plain text
edit("net/minecraft/network/chat/TextComponent", ("public class TextComponent extends BaseComponent {\n", "public class TextComponent extends BaseComponent {\n	/** Ours, always a new one: a text can be changed here. */\n	public static Component eoEmpty() {\n		return new TextComponent(\"\");\n	}\n\n"))
edit(STYLE, ("	public Style setColor(ChatFormatting v0) {\n", """	/** 1.16 has these, and any color. Here it is the nearest of the 16. They change the style itself. */
	public Style withColor(int v0) {
		ChatFormatting v1 = ChatFormatting.WHITE;
		int v2 = Integer.MAX_VALUE;

		for (ChatFormatting v3 : ChatFormatting.values()) {
			if (v3.isColor()) {
				int v4 = v3.getColor(), v5 = (v4 >> 16 & 255) - (v0 >> 16 & 255), v6 = (v4 >> 8 & 255) - (v0 >> 8 & 255), v7 = (v4 & 255) - (v0 & 255);
				if (v5 * v5 + v6 * v6 + v7 * v7 < v2) {
					v2 = v5 * v5 + v6 * v6 + v7 * v7;
					v1 = v3;
				}
			}
		}

		return this.setColor(v1);
	}

	public Style setColor(ChatFormatting v0) {
"""))
edit("net/minecraft/client/gui/Font", ("	public int width(String v0) {\n", """	public int width(net.minecraft.network.chat.Component v0) {
		return this.width(v0.getColoredString());
	}

	public String plainSubstrByWidth(String v0, int v1) {
		return this.substrByWidth(v0, v1);
	}

	public List<String> split(net.minecraft.network.chat.Component v0, int v1) {
		return this.split(v0.getColoredString(), v1);
	}

	public int width(String v0) {
"""))
CHAT = "net.minecraft.network.chat.Component"
edit("net/minecraft/client/gui/components/AbstractWidget",
     ("	public AbstractWidget(int v0, int v1, int v2, int v3, String v4) {\n", "	public AbstractWidget(int v0, int v1, int v2, int v3, " + CHAT + " v4) {\n		this(v0, v1, v2, v3, v4.getColoredString());\n	}\n\n	public void setMessage(" + CHAT + " v0) {\n		this.setMessage(v0.getColoredString());\n	}\n\n	public AbstractWidget(int v0, int v1, int v2, int v3, String v4) {\n"))
edit("net/minecraft/client/gui/components/EditBox", ("	public EditBox(Font v0, int v1, int v2, int v3, int v4, String v5) {\n", "	public EditBox(Font v0, int v1, int v2, int v3, int v4, " + CHAT + " v5) {\n		this(v0, v1, v2, v3, v4, v5.getColoredString());\n	}\n\n	public EditBox(Font v0, int v1, int v2, int v3, int v4, String v5) {\n"))
edit("net/minecraft/client/gui/components/Button", ("	public Button(int v0, int v1, int v2, int v3, String v4, Button.OnPress v5) {\n", "	public Button(int v0, int v1, int v2, int v3, " + CHAT + " v4, Button.OnPress v5) {\n		this(v0, v1, v2, v3, v4.getColoredString(), v5);\n	}\n\n	public Button(int v0, int v1, int v2, int v3, String v4, Button.OnPress v5) {\n"))
edit(SCREENS + "Screen",
     ("	public void render(int v0, int v1, float v2) {\n", "	public void render(int v0, int v1, float v2) {\n		if (this instanceof eaglercraftonline.OwnScreen) {\n			this.renderBackground();\n		}\n\n		for (net.minecraft.client.gui.components.AbstractSelectionList<?> v4 : this.eoLists) {\n			v4.render(v0, v1, v2);\n		}\n\n"),
     ("	protected <T extends AbstractWidget> T addRenderableWidget(T v0) {\n", "	protected <T extends GuiEventListener> T addWidget(T v0) {\n		this.children.add(v0);\n		return v0;\n	}\n\n	protected <T extends AbstractWidget> T addRenderableWidget(T v0) {\n"))
f = R / (SCREENS + "Screen.java")
f.write_text(f.read_text().replace("	@Override\n	protected void rebuildWidgets()", "	protected void rebuildWidgets()"))
f = R / "net/minecraft/client/gui/components/ObjectSelectionList.java"
f.write_text(f.read_text().replace("return net.minecraft.network.chat.TextComponent.EMPTY;", "return net.minecraft.network.chat.TextComponent.eoEmpty();"))
for name in (LIST, "net/minecraft/client/gui/components/Button", "net/minecraft/client/renderer/entity/EntityRenderer"):
    f = R / (name + ".java")
    s = f.read_text()
    i = s.index("\n\n") + 2
    for c in (CHAT, "javax.annotation.Nullable"):
        if f"import {c};" not in s:
            s = s[:i] + f"import {c};\n" + s[i:]
    f.write_text(s)
text = script("1.20.4").read_text()
a = text.index("	private static String plainFormats(")
edit("net/minecraft/locale/Language", ("	public static Language getInstance() {\n", text[a:text.index("\n	}\n", a) + 3].replace("\\\\", "\\").replace("private static", "public static") + "\n	public static Language getInstance() {\n"))

edit("net/minecraft/client/resources/language/Locale",
     ('UNSUPPORTED_FORMAT_PATTERN.matcher(GsonHelper.convertToString(v3.getValue(), v3.getKey())).replaceAll("%$1s")', "net.minecraft.locale.Language.plainFormats(GsonHelper.convertToString(v3.getValue(), v3.getKey()))"))

# the tag's pictures are characters of a font of their own. Texts can't say which font they want here, so the normal one gets them too
edit("net/minecraft/client/gui/font/FontManager",
     ("			vw1.endTick();\n			return vw3;\n", "			List<GlyphProvider> eoLogos = vw3.remove(new ResourceLocation(\"chromium_logo\")), eoNormal = vw3.get(Minecraft.DEFAULT_FONT);\n			if (eoLogos != null && eoNormal != null) {\n				eoNormal.addAll(1, eoLogos.subList(1, eoLogos.size()));\n			}\n\n			vw1.endTick();\n			return vw3;\n"))

# no links to Mojang in the pause menu, like 1.18.2 (edits_1182.py)
f = R / (SCREENS + "PauseScreen.java")
t = f.read_text()
i, j = t.index("		String v2 = SharedConstants.getCurrentVersion().isStable() ?"), t.rindex("		this.addRenderableWidget(\n", 0, t.index('I18n.get("menu.options")'))
f.write_text(pause_rows(t, (i, j)))

# one world in one tab: the game does it itself since 1.16 (WorldLock)
edit("net/minecraft/world/level/storage/LevelSummary", ("	private final String levelId;\n", "	public boolean eoLocked;\n	private final String levelId;\n"))
edit("net/minecraft/world/level/storage/LevelStorageSource",
     ("						v0.add(new LevelSummary(v4, v3, v6, 0L, v5));\n", """						boolean eoLocked = eaglercraftonline.WorldLock.isTaken(this.baseDir, v3);
						LevelSummary eoSummary = new LevelSummary(v4, v3, eoLocked ? v6 + " (open in another tab)" : v6, 0L, v5);
						eoSummary.eoLocked = eoLocked;
						v0.add(eoSummary);
"""))
edit(SCREENS + "worldselection/SelectWorldScreen",
     ("	public void updateButtonStatus(boolean v0) {\n", "	public void updateButtonStatus(boolean v0) {\n		v0 = v0 && !(this.list != null && this.list.getSelectedOpt().filter(WorldSelectionList.WorldListEntry::eoLocked).isPresent());\n"))
edit(SCREENS + "worldselection/WorldSelectionList",
     ("		public void joinWorld() {\n", "		public boolean eoLocked() {\n			return this.summary.eoLocked;\n		}\n\n		public void joinWorld() {\n			if (this.summary.eoLocked) {\n				return;\n			}\n\n"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",
     ("	private static void start(Path saves, String level, boolean safeMode) throws Exception {\n", "	private static void start(Path saves, String level, boolean safeMode) throws Exception {\n		eaglercraftonline.WorldLock.take(saves, level);\n"),
     ('					say("stopped");\n				}\n			}\n			long now', '					eaglercraftonline.WorldLock.give();\n					say("stopped");\n				}\n			}\n			long now'),
     ('							say("stopped");\n						}\n					} else if (m.channel.startsWith("g"))', '							eaglercraftonline.WorldLock.give();\n							say("stopped");\n						}\n					} else if (m.channel.startsWith("g"))'))

# the other list of players: operators, bans, allowed ones
edit("net/minecraft/server/players/StoredUserList",
     ("Collection<StoredUserEntry<K>> v1 = GsonHelper.fromJson(this.gson, v0, USERLIST_ENTRY_TYPE);", "Collection<StoredUserEntry<K>> v1 = (Collection) net.lax1dude.eaglercraft.v1_8.minecraft.Types.list(this.gson, v0, StoredUserEntry.class);"))

# TeaVM's distinct() forgets what it had when a concat goes on to its second half. The fonts were turned around twice, and every letter was a box
edit("net/minecraft/client/gui/font/FontManager",
     ("			Stream.concat(FontManager.this.fonts.keySet().stream(), vw0.keySet().stream())\n				.distinct()\n", "			Sets.union(new java.util.HashSet<>(FontManager.this.fonts.keySet()), vw0.keySet())\n"),
     ("import com.google.common.collect.Maps;\n", "import com.google.common.collect.Maps;\nimport com.google.common.collect.Sets;\n"))

# --- our own files
for f in OURS.rglob("*.java"):
    s = t = f.read_text()
    if f.name in ("GuiGraphics.java", "MultiLineLabel.java", "CommonComponents.java", "IOWorker.java"):
        continue
    s = re.sub(r"\b(render|renderButton)\((?:com\.mojang\.blaze3d\.vertex\.)?PoseStack \w+, int", r"\1(int", s)
    s = s.replace("new GuiGraphics(poses)", "new GuiGraphics(new com.mojang.blaze3d.vertex.PoseStack())")
    s = re.sub(r"super\.render\((?:g\.pose\(\)|poses|pose), ", "super.render(", s)
    s = s.replace("import net.minecraft.network.chat.MutableComponent;\n", "" if "import net.minecraft.network.chat.Component;" in s else "import net.minecraft.network.chat.Component;\n")
    s = re.sub(r"\bMutableComponent\b", "Component", s)
    s = s.replace(", net.minecraft.Util.NIL_UUID)", ")").replace("Style.EMPTY", "new Style()").replace(".isOnGround()", ".onGround")
    if "/eaglercraftonline/" in str(f):
        s = s.replace(".getMessage().getString()", ".getMessage()").replace(".getTranslatedKeyMessage().getString()", ".getTranslatedKeyMessage()")
        s = re.sub(r"\bsuper\.renderButton\(g\.pose\(\), ", "super.renderButton(", s).replace("r.render(Flat.g.pose(), ", "r.render(")
        s = re.sub(r"\brenderBackground\(com\.mojang\.blaze3d\.vertex\.PoseStack \w+\)", "renderBackground()", s)
        s = re.sub(r"protected Component createNarrationMessage\(\) \{(.*?)return Component\.literal\(([^\n]*)\);\n", r"protected String getNarrationMessage() {\1return \2;\n", s, flags=re.S)
    if s != t:
        f.write_text(s)
ours("eaglercraftonline/voice/VoiceScreen", ("protected Component createNarrationMessage() {\n			return this.on == null ? super.createNarrationMessage() : Component.literal(this.getMessage() + \": \" + (this.on.getAsBoolean() ? \"On\" : \"Off\"));", "protected String getNarrationMessage() {\n			return this.on == null ? super.getNarrationMessage() : this.getMessage() + \": \" + (this.on.getAsBoolean() ? \"On\" : \"Off\");"))
ours("eaglercraftonline/voice/VoiceUi", ("		List<FormattedText> l = this.font.getSplitter().splitLines(say, Math.min(300, this.width - 24), new Style());\n", "		List<String> l = this.font.split(say, Math.min(300, this.width - 24));\n"),
     ("for (FormattedText s : l) w = Math.max(w, Flat.wide(s.getString()));", "for (String s : l) w = Math.max(w, Flat.wide(s));"), ("		for (FormattedText s : l) {\n			Flat.middle(s.getString(), ", "		for (String s : l) {\n			Flat.middle(s, "), ("import net.minecraft.network.chat.FormattedText;\n", ""))
ours("eaglercraftonline/mods/ModsScreen", ("for (FormattedText l : this.font.split(", "for (String l : this.font.split("), ("import net.minecraft.network.chat.FormattedText;\n", ""))
ours("eaglercraftonline/mods/Game", ("import com.mojang.datafixers.util.Pair;", "import org.apache.commons.lang3.tuple.Pair;"))
rename("eaglercraftonline/mods/Game", ("e.getFirst()", "e.getLeft()"))
ours("net/minecraft/client/renderer/ThickLines", ("				.setOutputState(ITEM_ENTITY_TARGET)\n", ""), ("VIEW_OFFSET_Z_LAYERING", "PROJECTION_LAYERING"))
(OURS / "eaglercraftonline/voice/VoiceButton.java").write_text("""package eaglercraftonline.voice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;

/** The microphone on the pause screen, for everybody who doesn't know the key. */
public final class VoiceButton extends Button {
	private final Screen back;

	public VoiceButton(Screen back, int x, int y) {
		super(x, y, 20, 20, "Voice Chat", b -> Minecraft.getInstance().setScreen(new VoiceScreen(back)));
		this.back = back;
	}

	@Override
	public void renderButton(int mouseX, int mouseY, float partialTicks) {
		String name = this.getMessage();
		this.setMessage(""); // the button itself without its words
		super.renderButton(mouseX, mouseY, partialTicks);
		this.setMessage(name);
		Flat.icon(GuiGraphics.SCREEN, Flat.MIC, this.x + 2, this.y + 2, 1.0F);
		if (this.isHovered()) this.back.renderTooltip(name, mouseX, mouseY);
	}
}
""")
ours("net/minecraft/client/main/WebMain", ('"release", false, false)', '"release")'))
ours("net/minecraft/client/gui/components/PlainTextButton", ("		Component text = this.isHoveredOrFocused() ? this.getMessage().copy().withStyle(ChatFormatting.UNDERLINE) : this.getMessage();\n		drawString(pose, this.font, text, this.x, this.y, 0xFFFFFF);\n", "		this.drawString(this.font, (this.isHoveredOrFocused() ? ChatFormatting.UNDERLINE.toString() : \"\") + this.getMessage(), this.x, this.y, 0xFFFFFF);\n"))
ours("net/minecraft/client/gui/components/StringWidget", ("drawString(pose, this.font, ", "this.drawString(this.font, "))
ours("net/minecraft/client/gui/components/TestView", ("w.getMessage().getString()", "net.minecraft.ChatFormatting.stripFormatting(w.getMessage())"), ("mc.level.dimension().location().getPath()", "net.minecraft.world.level.dimension.DimensionType.getName(mc.level.dimension.getType()).getPath()"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldClient", ("mc.options.entityDistanceScaling", "1.0F"), ("SystemToastIds.WORLD_ACCESS_FAILURE", "SystemToastIds.PACK_LOAD_FAILURE"), ("SystemToast.add(", "SystemToast.addOrUpdate("))
f = OURS / "eaglercraftonline/ChromiumTag.java"
s = f.read_text()
for a, b in ((".withFont(FONT).withColor(0xFFFFFF).withItalic(false).withBold(false)\n			.withUnderlined(false).withStrikethrough(false).withObfuscated(false)", ".setColor(net.minecraft.ChatFormatting.WHITE).setItalic(false).setBold(false)\n			.setUnderlined(false).setStrikethrough(false).setObfuscated(false)"),
             ("if (FONT.equals(style.getFont())) {\n				for", "{ // there is one font only, so these are always the logo\n				for"), ("if (FONT.equals(style.getFont())) {\n				StringBuilder", "{\n				StringBuilder"),
             ("	private static final ResourceLocation FONT = new ResourceLocation(\"chromium_logo\");\n", "")):
    if s.count(a) != 1:
        sys.exit("ChromiumTag: " + a)
    s = s.replace(a, b)
# the parts of a text and their styles, as visit() gives them since 1.16
s = re.sub(r"\bc\.visit\(\(style, s\) -> \{", "visit(c, (style, s) -> {", s).replace("return Optional.empty();\n			}, new Style());", "}); ".rstrip() + "").replace("			return Optional.empty();\n		}, new Style());", "		});").replace("				return Optional.empty();\n			}, new Style());", "			});")
a, b = s.index("		HoverEvent.EntityTooltipInfo e = "), s.index("		return null;\n	}\n\n	private static boolean isMessage(")
s = s[:a] + """		if (hover != null && hover.getAction() == HoverEvent.Action.SHOW_ENTITY) {
			try { // {name:'{"text":"Bob"}',type:"minecraft:player",id:"..."}
				net.minecraft.nbt.CompoundTag e = net.minecraft.nbt.TagParser.parseTag(hover.getValue().getString());
				if (e.getString("type").endsWith("player")) {
					Minecraft mc = Minecraft.getInstance();
					PlayerInfo p = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(java.util.UUID.fromString(e.getString("id")));
					if (p != null) return p.getProfile().getName();
					Component name = Component.Serializer.fromJson(e.getString("name"));
					String n = name == null ? "" : new Line(name).text.trim();
					if (isName(n)) return n;
				}
			} catch (Exception x) {
				// not in the form the game itself writes
			}
		}
""" + s[b:]
i = s.index("	/** The text of a line without color codes")
s = s[:i] + """	private static void visit(Component c, java.util.function.BiConsumer<Style, String> to) {
		c.stream().forEach(p -> to.accept(p.getStyle(), p.getContents()));
	}

""" + s[i:]
f.write_text(s)
f = OURS / "net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost.java"
s = f.read_text()
a, b = s.index("		LevelStorageSource.LevelStorageAccess access = "), s.index("	private static void join() {")
s = s[:a] + """		net.minecraft.world.level.storage.LevelData data = source.getDataTagFor(level);
		if (data == null) {
			throw new IllegalStateException("Failed to load world");
		}

		net.minecraft.world.level.LevelSettings settings = new net.minecraft.world.level.LevelSettings(data);
		if (Files.deleteIfExists(saves.resolve(level).resolve(BONUS))) {
			settings.enableStartingBonusItems();
		}

		YggdrasilAuthenticationService auth = new YggdrasilAuthenticationService(Proxy.NO_PROXY);
		com.mojang.authlib.minecraft.MinecraftSessionService sessions = auth.createMinecraftSessionService();
		com.mojang.authlib.GameProfileRepository names = auth.createProfileRepository();
		GameProfileCache cache = new GameProfileCache(names, new java.io.File(directory(), MinecraftServer.USERID_CACHE_FILE.getName()));
		GameProfileCache.setUsesAuthentication(false);
		SkullBlockEntity.setProfileCache(cache);
		SkullBlockEntity.setSessionService(sessions);
		server = new IntegratedServer(null, level, data.getLevelName(), settings, auth, sessions, names, cache, Progress::new);
		server.forkAndRun();
	}

	private static final String BONUS = "eaglercraft_bonus_chest";

	/** The page made this world and the player wants a bonus chest. The world's first file has no place for that. */
	public static void markBonus(Path world) {
		try {
			Files.write(world.resolve(BONUS), new byte[] { 1 });
		} catch (java.io.IOException e) {
			LOGGER.warn("No bonus chest: {}", e.toString());
		}
	}

""" + s[b:]
f.write_text(s.replace("import com.mojang.serialization.Dynamic;\n", ""))

f = R / "net/minecraft/client/renderer/entity/EntityRenderer.java"
s, n = re.subn(r"(\.getName\(\), name\)) : name, v3", r"\1.getColoredString() : name.getColoredString(), v3", f.read_text())
if n != 1:
    sys.exit("EntityRenderer: the name")
f.write_text(s)
f = R / (LIST + ".java")
f.write_text(f.read_text().replace("render(com.mojang.blaze3d.vertex.PoseStack poses, int", "render(int").replace("new GuiGraphics(poses)", "new GuiGraphics(new com.mojang.blaze3d.vertex.PoseStack())"))
edit("net/minecraft/client/gui/components/AbstractButton", ("	public AbstractButton(int v0, int v1, int v2, int v3, String v4) {\n", "	public AbstractButton(int v0, int v1, int v2, int v3, " + CHAT + " v4) {\n		this(v0, v1, v2, v3, v4.getColoredString());\n	}\n\n	public AbstractButton(int v0, int v1, int v2, int v3, String v4) {\n"))
ours("net/minecraft/client/gui/components/FocusableTextWidget", ("this.lines.renderCentered(pose, ", "this.lines.renderCentered(new com.mojang.blaze3d.vertex.PoseStack(), "))
f = OURS / "eaglercraftonline/EaglercraftOnline.java"
f.write_text(f.read_text().replace('Component.literal("Continue"))', '"Continue")').replace("SystemToast.multiline(mc, ", "new SystemToast(").replace("SystemToastIds.WORLD_ACCESS_FAILURE", "SystemToastIds.PACK_LOAD_FAILURE"))
for name in ("EaglerProfileScreen", "EaglerImportExportScreen", "EaglerCapeScreen"):
    f = OURS / ("net/lax1dude/eaglercraft/v1_8/profile/" + name + ".java")
    s, n = re.subn(r"renderBackground\((?:com\.mojang\.blaze3d\.vertex\.)?PoseStack \w+\)", "renderBackground()", f.read_text())
    f.write_text(re.sub(r"super\.renderBackground\(\w+\)", "super.renderBackground()", s))

# --- TeaVM fails on a folder that is already there
for name in (STORAGE, "net/minecraft/world/level/levelgen/structure/templatesystem/StructureManager", SCREENS + "worldselection/EditWorldScreen"):
    f = R / (name + ".java")
    s, n = re.subn(r"\bFiles\.createDirectories\((?:Files\.exists\((\w+)\) \? \1\.toRealPath\(\) : )?([\w.]+)\);", r"net.minecraft.FileUtil.createDirectoriesSafe(\2);", f.read_text())
    if not n:
        sys.exit(name + ": makes no folders")
    f.write_text(s)

# --- importing resource packs
entry = "	public static class ResourcePackEntry extends ObjectSelectionList.Entry<ResourcePackList.ResourcePackEntry> {\n"
edit(SCREENS + "resourcepacks/lists/ResourcePackList", (entry, entry + """		@Override
		public Component getNarration() {
			return new TranslatableComponent("narrator.select", this.resourcePack.getTitle());
		}

"""))
edit(SCREENS + "resourcepacks/ResourcePackSelectScreen",
     ('				I18n.get("resourcePack.openFolder"),\n				v0x -> Util.getPlatform().openFile(this.minecraft.getResourcePackDirectory())\n', '				"Import Pack",\n				v0x -> this.minecraft.setScreen(new eaglercraftonline.ImportPackScreen(this, this.minecraft.getResourcePackDirectory().toPath()))\n'))

# --- strongholds: only the rings that are needed are made, as in 1.16 and later (see edits_1192.py). All 128 at once stop a new world for long
HOLD = "net/minecraft/world/level/levelgen/feature/StrongholdFeature"
src = script("1.19.2").read_text()
made = src[src.index("	/** The strongholds of a world, made ring by ring. */"):src.index("	/** Is there one exactly in this chunk? */")]
for a, b in (("ChunkGenerator generator;", "ChunkGenerator<?> generator;"), ("		private final RandomState state;\n", ""), ("		private final HolderSet<Biome> biomes;", "		private final List<Biome> biomes = Lists.newArrayList();"), ("RandomSource random = RandomSource.create();", "Random random = new Random();"),
             ("EoRings(ChunkGenerator v0, RandomState v1, ConcentricRingsStructurePlacement v2) {", "EoRings(ChunkGenerator<?> v0, StrongholdFeature v2) {"), ("			this.state = v1;\n", ""),
             ("			this.biomes = v2.preferredBiomes();\n", "			for (Biome v3 : Registry.BIOME) {\n				if (v3 != null && v0.isBiomeValidStartForStructure(v3, v2)) {\n					this.biomes.add(v3);\n				}\n			}\n\n"),
             ("v2.distance()", "v0.getSettings().getStrongholdsDistance()"), ("v2.count()", "v0.getSettings().getStrongholdsCount()"), ("v2.spread()", "v0.getSettings().getStrongholdsSpread()"),
             ("setSeed(v0 instanceof FlatLevelSource ? 0L : v1.legacyLevelSeed())", "setSeed(v0.getSeed())"), ("Pair<BlockPos, Holder<Biome>> v17 = this.generator.biomeSource\n", "BlockPos v17 = this.generator.getBiomeSource()\n"),
             ("SectionPos.sectionToBlockCoord(v15, 8), 0, SectionPos.sectionToBlockCoord(v16, 8), 112, this.biomes::contains, this.random, this.state.sampler()", "(v15 << 4) + 8, this.generator.getSeaLevel(), (v16 << 4) + 8, 112, this.biomes, this.random"),
             ("SectionPos.blockToSectionCoord(v17.getFirst().getX())", "v17.getX() >> 4"), ("SectionPos.blockToSectionCoord(v17.getFirst().getZ())", "v17.getZ() >> 4"), ("done = new ArrayList<>();", "done = Lists.newArrayList();")):
    if made.count(a) != 1:
        sys.exit("strongholds: " + a)
    made = made.replace(a, b)
f = R / (HOLD + ".java")
s = f.read_text()
a = s.index("	private void generatePositions(")
s = s[:a] + made + """	private EoRings eoRings;

	private synchronized EoRings eoRings(ChunkGenerator<?> v0) {
		if (this.eoRings == null || this.currentSeed != v0.getSeed() || this.eoRings.generator != v0) {
			this.currentSeed = v0.getSeed();
			this.eoRings = new EoRings(v0, this);
		}

		return this.eoRings;
	}

""" + s[s.index("	public static class StrongholdStart"):]
a, b = s.index("		if (this.currentSeed != v1.getSeed()) {\n"), s.index("	private void reset() {")
s = s[:a] + "		return this.eoRings(v1).isOne(v3, v4);\n	}\n\n" + s[b:]
a, b = s.index("			if (this.currentSeed != v0.getSeed()) {\n"), s.index("	private void reset() {")
a, c = s.index("			if (this.currentSeed != v0.getSeed()) {\n"), s.index("			BlockPos v5 = null;")
s = s[:a] + s[c:]
for a, b in (("for (ChunkPos v8 : this.strongholdPos) {", "for (ChunkPos v8 : this.eoRings(v1).near(v2.getX() / 16.0, v2.getZ() / 16.0)) {"), ("			((StrongholdFeature)this.getFeature()).discoveredStarts.add(this);\n", "")):
    if s.count(a) != 1:
        sys.exit("StrongholdFeature: " + a)
    s = s.replace(a, b)
a, b = s.index("	private void reset() {"), s.index("	@Override\n	public StructureFeature.StructureStartFactory")
s = s[:a] + s[b:]
f.write_text(re.sub(r"	private (?:boolean isSpotSelected|ChunkPos\[\] strongholdPos|final List<StructureStart> discoveredStarts)[^\n]*\n", "", s))

ours("com/mojang/realmsclient/client/FileDownload", ("LevelStorageSource storage)", "net.minecraft.realms.RealmsAnvilLevelStorageSource storage)"))
ours("com/mojang/realmsclient/client/FileUpload", ("UploadInfo info, User user, String version,", "UploadInfo info, String session, String user, String version,"))

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.16", "1.15.2"))
for name in ("net/lax1dude/eaglercraft/v1_8/profile/EaglerCapedSkinWidget", "eaglercraftonline/emotes/Picture"):
    ours(name,  # 1.15 has its two lights inside. Turned over they come from the front
     ("straight.setIdentity();\n", "straight.setIdentity();\n		straight.multiply(com.mojang.math.Matrix4f.createScaleMatrix(1.0F, -1.0F, 1.0F));\n"), ("setupLevelDiffuseLighting(one, two, straight)", "setupLevelDiffuseLighting(straight)"))
ours("eaglercraftonline/ServerPings", ("		p.pingServer(d, () -> {\n		});\n", "		p.pingServer(d);\n"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.16"', '"made_in_1.15.2"'))
finish()
