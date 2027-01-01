#!/usr/bin/env python3
"""1.20.6: all edits of 1.20.4 (edits_1204.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1206.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
BASE = (ROOT / "scripts/edits_1204.py").read_text()


def again(start, stop, *changes):
    """Runs a piece of the base's script with other words in it, so a later fix there still arrives here."""
    a = BASE.index(start)
    text = BASE[a:BASE.index(stop, a) + len(stop)]
    for old, new in changes:
        if old not in text:
            FAILED.append(f"again: not in the base any more: {old[:120]!r}")
        text = text.replace(old, new)
    exec(text, {"R": R, "HOSTED": HOSTED, "sys": sys, "re": re, "edit": edit})


begin()

# --- packs know where they come from (PackLocationInfo). The server and the player compare that when joining.
other("net/minecraft/server/packs/VanillaPackResourcesBuilder", "		return new VanillaPackResources(this.metadata,", swap(
    ("return new VanillaPackResources(this.metadata,", "return new VanillaPackResources(v0, this.metadata,"),
    ("new AssetMapPack(this.metadata,", "new AssetMapPack(v0, this.metadata,"), (', "", "vanilla")', ', "")')))
other("net/minecraft/server/packs/repository/BuiltInPackSource", "		this.vanillaPack.listRawPaths(this.packType,", swap(
    ("				PackResources pack = new net.minecraft.server.packs.AssetMapPack(null, java.util.Set.of(\"minecraft\"), files, folder + name + \"/\", name);\n", ""),
    ("fixedResources(pack)", "net.minecraft.server.packs.AssetMapPack.inside(files, folder + name + \"/\")")))

# --- screens
other(SCREENS + "TitleScreen", 'Component.translatable("menu.online")', swap(("this.realmsButtonClicked()", "this.minecraft.setScreen(new RealmsMainScreen(this))")))
other(SCREENS + "multiplayer/ServerSelectionList", "		protected OnlineServerEntry(", lambda o, n: (
    o.replace("JoinMultiplayerScreen vw1, ServerData vw2", "final JoinMultiplayerScreen vw1, final ServerData vw2"), n))
other(SCREENS + "worldselection/SelectWorldScreen", "		this.updateButtonStatus(null);", swap(("\n		this.setInitialFocus(this.searchBox);", "\n	}\n")))
other(SCREENS + "packs/PackSelectionScreen", "		v0.drawCenteredString(this.font, DRAG_AND_DROP", lambda o, n: ("		v0.addChild(new StringWidget(DRAG_AND_DROP, this.font));\n", ""))
other(SCREENS + "packs/PackSelectionScreen", "			Button.builder(Component.translatable(\"pack.openFolder\")", lambda o, n: (
    "			Button.builder(OPEN_PACK_FOLDER_TITLE, v0x -> Util.getPlatform().openUri(this.packDir.toUri())).tooltip(Tooltip.create(DIRECTORY_BUTTON_TOOLTIP)).build()\n",
    "			Button.builder(Component.literal(\"Import Pack\"), v0x -> this.minecraft.setScreen(new eaglercraftonline.ImportPackScreen(this, this.packDir))).build()\n"))
other(SCREENS + "OptionsScreen", "		v1.addChild(this.openScreenButton(TELEMETRY", lambda o, n: (
    "		Button v4 = v3.addChild(this.openScreenButton(TELEMETRY, () -> new TelemetryInfoScreen(this, this.options)));\n		if (!this.minecraft.allowsTelemetry()) {\n"
    "			v4.active = false;\n			v4.setTooltip(TELEMETRY_DISABLED_TOOLTIP);\n		}\n\n", ""))

other(SCREENS + "worldselection/EditWorldScreen", "		this.layout.addChild(Button.builder(FOLDER_BUTTON,", swap(("this.layout.addChild(v6);\n			this.setInitialFocus(v5);", "this.layout.addChild(v5);")))

# --- connections: whether it stays in this computer is a word of its own now, and a server can send players on to another one
other("net/minecraft/network/Connection", "	public static ChannelFuture connect(", swap(("PacketFlow.CLIENTBOUND, v2.bandwidthDebugMonitor", "PacketFlow.CLIENTBOUND, false, v2.bandwidthDebugMonitor")))
other(MC, "	public void doWorldLoad(", swap(("new GenericDirtMessageScreen(", "new GenericMessageScreen("), ("isNew, took, text -> {}));", "isNew, took, text -> {}, null));")))

# --- the player in this browser is never asked if they are still there. Mojang does that by name now, ours is by the way they came in.
other("net/minecraft/server/network/ServerCommonPacketListenerImpl", "		if (v0 - this.keepAliveTime >= 15000L) {", swap(("if (v0 - this.keepAliveTime", "if (!this.isSingleplayerOwner() && v0 - this.keepAliveTime")))
other("net/minecraft/server/level/ServerChunkCache", "			v4.incrementCounter(\"getChunkCacheMiss\");", swap(("CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>", "CompletableFuture<ChunkResult<ChunkAccess>>")))
other("net/minecraft/server/level/ChunkMap", "			ChunkAccess v1 = v0.getChunkToSave()", swap(("v0.getFullChunk()", "v0.getFullChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).orElse(null)")))
other("net/minecraft/server/level/ChunkMap", ")).thenApplyAsync(v1 -> {", None)
other("net/minecraft/server/level/ChunkMap", "v1.<Either>thenApplyAsync(", None)

# --- the rest
other(MC, "	private static boolean checkIs64Bit() {", None)  # the warning is gone
other(MC, "			this.updateScreenAndTick(v0);\n", swap(("if (v2 != null)", "if (v3 != null)")))
other("net/minecraft/client/server/IntegratedServer", "		this.minecraft.getDebugOverlay()", None)
other("net/minecraft/client/renderer/entity/EntityRenderer", "			this.renderNameTag(v0, v0.getDisplayName()", swap(("v3, v4, v5);", "v3, v4, v5, v2);")))
other("com/mojang/blaze3d/vertex/VertexConsumer", "		float[] v9 = ", swap(("float[] v9", "float[] v10")))
other("net/minecraft/world/level/chunk/storage/IOWorker", "	protected IOWorker(", swap(("IOWorker(Path v0, boolean v1, String v2)", "IOWorker(RegionStorageInfo v0, Path v1, boolean v2)")))
other("net/minecraft/world/level/storage/PrimaryLevelData", "CompoundTag.CODEC.parse", lambda o, n: (
    'v0.get("Player").flatMap(CompoundTag.CODEC::parse).result().orElse(null)', 'v0.get("Player").flatMap(CompoundTag.CODEC::parse).result().filter(v6 -> !v6.isEmpty()).orElse(null)'))

# --- statements of edits_1204.py that change a file as text
skip('f = R / "net/minecraft/network/syncher/SynchedEntityData.java"',
     'f = R / "net/minecraft/server/network/ServerGamePacketListenerImpl.java"',
     'f = R / "net/minecraft/client/Options.java"',
     'for name in ("net/minecraft/server/MinecraftServer", "net/minecraft/server/level/ServerLevel")')  # the game rule spawnChunkRadius does this now, and is 2

other("net/minecraft/client/gui/Gui", "			this.chat.render(",  # the sign of the voice chat: a layer of its own here
      lambda o, n: ("			.add(this::renderChat)\n", "			.add((v0x, v1x) -> eaglercraftonline.Room.draw(v0x))\n			.add(this::renderChat)\n"))
other("net/minecraft/client/gui/Gui", "			if (!this.minecraft.options.keyPlayerList.isDown()\n",  # the tag's tab list for one player, in a method of its own now
      lambda o, n: ("		if (!this.minecraft.options.keyPlayerList.isDown()\n			|| this.minecraft.isLocalServer() && this.minecraft.player.connection.getListedOnlinePlayers().size() <= 1 && v3 == null) {\n",
                    "		if (!this.minecraft.options.keyPlayerList.isDown()) {\n"))
other("net/minecraft/client/renderer/entity/EntityRenderer", "v0.getNameTagOffsetY();", lambda o, n: ("Vec3 v7 = v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getViewYRot(v5));", "Vec3 v7 = eaglercraftonline.ChromiumLook.lift(v0, v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getViewYRot(v5)));"))
other("net/minecraft/client/renderer/LevelRenderer", "		while (v15 ? v16.hasNext() : v16.hasPrevious()) {\n", swap(("Terrain.draw(v0, v2, v3, v4)", "Terrain.draw(v0, v1, v2, v3)")))
other("net/minecraft/client/gui/screens/TitleScreen", "		if (!this.minecraft.is64Bit()) {\n", lambda o, n: ("		if (this.realmsNotificationsScreen == null) {\n			this.realmsNotificationsScreen = new RealmsNotificationsScreen();\n", n[:n.index("		if (!this")] + "		if (this.realmsNotificationsScreen == null) {\n			this.realmsNotificationsScreen = new RealmsNotificationsScreen();\n"))
# --- client mods and emotes: what is on the screen is drawn in layers here
GUI = "net/minecraft/client/gui/Gui"
MODS = "eaglercraftonline.mods.Mods."
WHEEL = "eaglercraftonline.emotes.EmoteWheel."
other(GUI, "					v0.blitSprite(CROSSHAIR_SPRITE,", swap(("this.screenWidth", "v0.guiWidth()"), ("this.screenHeight", "v0.guiHeight()")))
other(GUI, "			this.renderHearts(v0, v1,", swap(("(v0, v1, v8, v10, v14, v18, v11, v2, v5, v12, v3)", "(v0, v1, v6, v8, v12, v14, v9, v2, v5, v10, v3)"), ("health(v0, v1, v8, v10, v14)", "health(v0, v1, v6, v8, v12)")))
other(GUI, "				v16 -= 10;\n", lambda o, n: ("				this.renderFood(v0, v1, v8, v7);\n", "				this.renderFood(v0, v1, v8, v7);\n" + n[:n.index("				v16 -=")].replace("food(v0, v1, v9, v10)", "food(v0, v1, v7, v8)")))
other(GUI, "		if (!v1.isEmpty() && !(this.minecraft.screen instanceof EffectRenderingInventoryScreen", swap(("!v1.isEmpty()", "!v2.isEmpty()")))
other(GUI, "		this.renderEffects(v0);\n", lambda o, n: ("			.add(this::renderEffects)\n", f"			.add(this::renderEffects)\n			.add((v0x, v1x) -> {MODS}draw(v0x, v0x.guiWidth(), v0x.guiHeight()))\n"))
TIP = "v1.getTooltipLines(\n			Item.TooltipContext.of(v0.level), v0.player, v0.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL\n		)"
other(SCREENS + "Screen", "		return v1.getTooltipLines(v0.player,", lambda o, n: (f"		return {TIP};\n", f"		return {MODS}tooltip(v1, {TIP});\n"))
other("net/minecraft/client/player/LocalPlayer", "v5 && this.minecraft.options.keySprint", swap(("v5 &&", "v6 &&")))
other("net/minecraft/client/MouseHandler", "				this.minecraft.player.turn(", lambda o, n: tuple(x.replace("\n	", "\n")[1:].replace("v7, v8 * v13", "v6, v7 * v12") for x in (o, n)))
other("net/minecraft/client/MouseHandler", "		this.lastMouseEventTime = v0;\n", lambda o, n: ("			if (this.isMouseGrabbed() && this.minecraft.player != null) {\n", f"			if (!{WHEEL}move(this.accumulatedDX, this.accumulatedDY) && this.isMouseGrabbed() && this.minecraft.player != null) {{\n"))
other(MC, "		this.mouseHandler.turnPlayer();\n", swap(("turnPlayer()", "handleAccumulatedMovement()")))
other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v53 = v22.getBuffer(", swap(("v53 = v22.", "v54 = v23.")))
other("net/minecraft/client/renderer/GameRenderer", "				if (!this.minecraft.options.hideGui || this.minecraft.screen != null) {\n					this.renderItem", lambda o, n: (
    "				if (!this.minecraft.options.hideGui) {\n					this.renderItemActivationAnimation(", f"				if ({WHEEL}isOpen()) {{\n					{WHEEL}draw(v10);\n				}} else if (!this.minecraft.options.hideGui) {{\n					this.renderItemActivationAnimation("))
other(SCREENS + "TitleScreen", "	@Override\n	public boolean keyPressed(int key,", swap(("		v0.flush();\n		this.panorama.render(this.minecraft.getDeltaFrameTime(), 1.0F);\n		RenderSystem.enableBlend();\n		v0.blit(PANORAMA_OVERLAY, 0, 0, v1, v2, 0.0F, 0.0F, 16, 128, 16, 128);\n",
      "		v0.flush();\n		this.renderPanorama(v0, 0.0F);\n")))
base("1.20.4")

edit("net/minecraft/client/renderer/GameRenderer", ("				this.minecraft.gui.render(v10, v3);\n", f"				if (!{WHEEL}isOpen()) {{\n					this.minecraft.gui.render(v10, v3);\n				}}\n\n"))

# --- entity values: the same fixed table, but now the game also asks how many there are
edit("net/minecraft/network/syncher/SynchedEntityData",
     ("ID_REGISTRY.define(v0)", "EntityDataLayout.next(v0)"),
     ("SynchedEntityData.ID_REGISTRY.getCount(vw0.getClass())", "EntityDataLayout.count(vw0.getClass())"))

# --- first settings
again('f = R / "net/minecraft/client/Options.java"', "f.write_text(s)\n",
      ("			v2 ? 12 : 8,\\n			v0x -> Minecraft", "			12,\\n			v0x -> Minecraft"), ("			v2 ? 12 : 8,\\n			v0x -> {}", "			12,\\n			v0x -> {}"))

# the blur behind every menu is new since 1.20.5. It is heavy for a weak laptop: off at first, under Accessibility it can be turned on
edit("net/minecraft/client/Options", ("		OptionInstance.UnitDouble.INSTANCE,\n		0.5,\n		v0x -> {}\n	);\n	private final OptionInstance<Double> textBackgroundOpacity", "		OptionInstance.UnitDouble.INSTANCE,\n		0.0,\n		v0x -> {}\n	);\n	private final OptionInstance<Double> textBackgroundOpacity"))

# without the blur, menus in a world are hard to read on a bright sky: the dark background of 1.20.4 then
edit(SCREENS + "Screen", ("		this.renderBlurredBackground(v3);\n		this.renderMenuBackground(v0);\n", "		if (this.minecraft.level != null && this.minecraft.options.getMenuBackgroundBlurriness() < 0.1) {\n			this.renderTransparentBackground(v0);\n			return;\n		}\n\n		this.renderBlurredBackground(v3);\n		this.renderMenuBackground(v0);\n"))

# --- our Realms: Secure Mode. Chat and commands arrive in other methods, and commands with a signature in one of their own.
again('f = R / "net/minecraft/server/network/ServerGamePacketListenerImpl.java"', "f.write_text(s)\n",
      ('''        ("			if (v1.isPresent()) {\\n				this.server.submit(() -> {\\n					PlayerChatMessage v2;\\n", None),
        ("				this.server.submit(() -> {\\n					this.performChatCommand(v0, v1.get());\\n", None)):''',
       '''        ("			this.tryHandleChat(v0.message(), () -> {\\n				PlayerChatMessage v2;\\n", None),
        ("				this.performSignedChatCommand(v0, v1.get());\\n", None),
        ("			this.performUnsignedChatCommand(v0.command());\\n", None)):'''),
      ("				this.server.submit(() -> {\\n					PlayerChatMessage v2;\\n", "			this.tryHandleChat(v0.message(), () -> {\\n				PlayerChatMessage v2;\\n"),
      ("				this.server.submit(() -> {\\n					if (eaglercraftonline.RealmGuard.onChat(this))", "			this.tryHandleChat(v0.message(), () -> {\\n					if (eaglercraftonline.RealmGuard.onChat(this))"),
      ("				this.server.submit(() -> {\\n					this.performChatCommand(v0, v1.get());\\n", "				this.performSignedChatCommand(v0, v1.get());\\n"),
      ("				this.server.submit(() -> {\\n					// /register", "					// /register"),
      ("					this.performChatCommand(v0, v1.get());\\n\")", "				this.performSignedChatCommand(v0, v1.get());\\n\")"))
edit("net/minecraft/server/network/ServerGamePacketListenerImpl",
     ("			this.performUnsignedChatCommand(v0.command());\n", "			// /register and /login are handled here and never logged\n			if (eaglercraftonline.RealmGuard.onCommand(this, v0.command())) {\n				return;\n			}\n\n			this.performUnsignedChatCommand(v0.command());\n"))

# --- the world runs in a worker: there is no debug screen to write the time of every tick to
edit("net/minecraft/client/server/IntegratedServer",
     ("	public boolean isTickTimeLoggingEnabled() {\n		return true;", "	public boolean isTickTimeLoggingEnabled() {\n		return this.minecraft != null;"))

# a window as small as 320x240: the version and the copyright line don't fit next to each other, so "Minecraft" goes
edit(SCREENS + "TitleScreen", ("			v7 = eaglercraftonline.EaglercraftOnlineBuild.versionLine();\n", "			v7 = eaglercraftonline.EaglercraftOnlineBuild.versionLine();\n			if (this.font.width(v7) + this.font.width(COPYRIGHT_TEXT) + 8 > this.width) {\n				v7 = v7.substring(v7.indexOf(' ') + 1);\n			}\n\n"))

# --- JSON in commands: other names in the method around it
edit("net/minecraft/commands/ParserUtils",
     ("		JsonReader v3 = new JsonReader(new java.io.StringReader(v1.getRemaining()));", "		String text = v1.getRemaining();\n		int length = jsonLength(text);\n		JsonReader v3 = new JsonReader(new java.io.StringReader(text.substring(0, length)));"),
     ("getPos(v3)", "length"))

# --- decompiler: generics
edit("net/minecraft/server/network/ServerGamePacketListenerImpl", ("this.filterableFromOutgoing(v0x).map(Component::literal)", "this.filterableFromOutgoing(v0x).<Component>map(Component::literal)"))

# --- fonts in .ttf files: the game draws them with FreeType, a native library. Ours is overlay/com/mojang/blaze3d/font/TrueTypeGlyphProvider.java
f = R / "net/minecraft/client/gui/font/providers/TrueTypeGlyphProviderDefinition.java"
s = f.read_text()
a, b = s.index("		FT_Face v1 = null;\n		ByteBuffer v2 = null;"), s.index("	public record Shift(")
s = s[:a] + """		ByteBuffer v2 = null;
		try (InputStream v3 = v0.open(this.location.withPrefix("font/"))) {
			v2 = TextureUtil.readResource(v3);
			v2.flip();
			return new TrueTypeGlyphProvider(v2, this.size, this.oversample, this.shift.x, this.shift.y, this.skip); // takes a copy
		} finally {
			MemoryUtil.memFree(v2);
		}
	}

""" + s[b:]
f.write_text(s)
f = R / "com/mojang/blaze3d/platform/NativeImage.java"
s = f.read_text()
a = s.index("	public boolean copyFromFont(FT_Face v0, int v1) {")
b = s.index("\n	}\n\n", a) + len("\n	}\n\n")
s = s[:a] + """	/** A letter of a .ttf font. The picture has the letter's size. */
	public void eoDrawLetter(org.lwjgl.stb.STBTTFontinfo font, int glyph, float scale, float shiftX, float shiftY) {
		this.checkAllocated();
		org.lwjgl.stb.STBTruetype.nstbtt_MakeGlyphBitmapSubpixel(font.address(), this.pixels, this.width, this.height, this.width, scale, scale, shiftX, shiftY, glyph);
	}

""" + s[b:]
s = "\n".join(l for l in s.split("\n") if not l.startswith("import org.lwjgl.util.freetype.") and l != "import net.minecraft.client.gui.font.providers.FreeTypeUtil;")
f.write_text(s)
edit(MC, ("			FreeTypeUtil.destroy();\n", ""), ("import net.minecraft.client.gui.font.providers.FreeTypeUtil;\n", ""))

# --- world files packed with LZ4 (servers can choose that): read by our own class, the library needs a real computer
edit("net/minecraft/world/level/chunk/storage/RegionFileVersion",
     ("new LZ4BlockInputStream(v0)", "new eaglercraftonline.Lz4Reader(v0)"),
     ("v0 -> new BufferedOutputStream(new LZ4BlockOutputStream(v0))", "v0 -> {\n			throw new java.io.IOException(\"Worlds are never written with LZ4 here\");\n		}"),
     ("import net.jpountz.lz4.LZ4BlockInputStream;\nimport net.jpountz.lz4.LZ4BlockOutputStream;\n", ""))

# --- our own files of 1.20.4 (versions/1.20.4/overlay), where they touch something that is different here
ours("eaglercraftonline/ServerPings", ("		p.pingServer(d, () -> {\n		});\n", "		p.pingServer(d, () -> {\n		}, () -> {\n		});\n"))
ours("net/minecraft/server/packs/AssetMapPack",
     ("	private final String id;\n", ""), ("		this.id = id;\n", ""),
     ("	public AssetMapPack(BuiltInMetadata metadata, Set<String> namespaces, Map<String, byte[]> files, String root, String id) {\n		super(metadata,",
      "	public AssetMapPack(PackLocationInfo location, BuiltInMetadata metadata, Set<String> namespaces, Map<String, byte[]> files, String root) {\n		super(location, metadata,"),
     ("	/** Names of the packs below a folder,", """	/** A pack inside the game, opened with the place the game gives it. */
	public static Pack.ResourcesSupplier inside(Map<String, byte[]> files, String root) {
		return new Pack.ResourcesSupplier() {
			@Override
			public PackResources openPrimary(PackLocationInfo location) {
				return new AssetMapPack(location, null, Set.of("minecraft"), files, root);
			}

			@Override
			public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
				return this.openPrimary(location);
			}
		};
	}

	/** Names of the packs below a folder,"""),
     ("\n	@Override\n	public String packId() {\n		return this.id;\n	}\n", ""),
     ("import net.minecraft.server.packs.resources.IoSupplier;\n", "import net.minecraft.server.packs.repository.Pack;\nimport net.minecraft.server.packs.resources.IoSupplier;\n"))
T = '		COUNTS.put("net.minecraft.world.entity.'
ours("net/minecraft/network/syncher/EntityDataLayout",  # scripts/dev/entity_layout.py 1.20.6
     (T + 'AreaEffectCloud", 4);', T + 'AreaEffectCloud", 3);'),
     (T + 'animal.Wolf", 3);\n', T + 'animal.Wolf", 4);\n' + T + 'animal.armadillo.Armadillo", 1);\n'),
     (T + 'animal.horse.Llama", 3);', T + 'animal.horse.Llama", 2);'),
     ("	static {\n", "	static {\n" + T + 'OminousItemSpawner", 1);\n' + T + 'monster.Bogged", 1);\n'),
     ("protocol 765", "protocol 766"),
     ("	static synchronized int next(", """	/** How many values an entity of this class has, with those of its parents. */
	static int count(Class<?> type) {
		int all = 0;
		for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
			all += COUNTS.getOrDefault(c.getName(), 0);
		}
		return all;
	}

	static synchronized int next("""))
FLOW = "Connection.configureSerialization(pipeline, PacketFlow."
for name, way in (("eaglercraftonline/RealmPeers", "SERVERBOUND"), ("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", "SERVERBOUND"), ("net/lax1dude/eaglercraft/v1_8/minecraft/WorldClient", "CLIENTBOUND")):
    ours(name, (FLOW + way + ", null)", FLOW + way + ", false, null)"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WebLink", ("		Connection.setInitialProtocolAttributes(link);\n", ""), ("import net.minecraft.network.Connection;\n", ""))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldClient", ("new StoringChunkProgressListener(", "StoringChunkProgressListener.createFromGameruleRadius("))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ("import net.minecraft.world.level.chunk.ChunkStatus;", "import net.minecraft.world.level.chunk.status.ChunkStatus;"))
ours("eaglercraftonline/RealmsScreen", ("ServerAddress.parseString(addr), data, false);", "ServerAddress.parseString(addr), data, false, null);"))
ours("eaglercraftonline/RealmGuard",
     ("static Accounts load(CompoundTag tag) {", "static Accounts load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {"),
     ("public CompoundTag save(CompoundTag tag) {", "public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {"))
for name in ("EaglerProfileScreen", "EaglerImportExportScreen", "EaglerCapeScreen"):
    ours("net/lax1dude/eaglercraft/v1_8/profile/" + name, ("this.renderDirtBackground(graphics);", "super.renderBackground(graphics, mouseX, mouseY, a); // the panorama: this version has no dirt screens"))
ours("eaglercraftonline/mods/FlatScreen", ("			this.renderDirtBackground(Flat.g);\n", "			this.renderPanorama(Flat.g, this.partial);\n			this.renderMenuBackground(Flat.g);\n"))
rename("eaglercraftonline/mods/game/Hitboxes", (".normal(p.last().normal(), ", ".normal(p.last(), "))
ours("eaglercraftonline/mods/Game",  # food is a part of the item, and an effect comes in a holder
     ("e.getEffect().getDisplayName()", "e.getEffect().value().getDisplayName()"),
     ("return s.isEdible() && s.getItem().getFoodProperties() != null;", "return food(s) != null;"),
     ("	public static boolean eatable(ItemStack s) {\n", "	private static FoodProperties food(ItemStack s) {\n		return s.get(net.minecraft.core.component.DataComponents.FOOD);\n	}\n\n	public static boolean eatable(ItemStack s) {\n"),
     ("s.getItem().getFoodProperties().canAlwaysEat()", "food(s).canAlwaysEat()"), ("s.getItem().getFoodProperties().getNutrition()", "food(s).nutrition()"),
     ("		FoodProperties f = s.getItem().getFoodProperties();\n		return f.getNutrition() * f.getSaturationModifier() * 2.0F;\n", "		return food(s).saturation();\n"),
     ("for (Pair<MobEffectInstance, Float> e : s.getItem().getFoodProperties().getEffects())\n			if (e.getFirst().getEffect() == MobEffects.REGENERATION) h += e.getFirst().getDuration() / Math.max(1, 50 >> e.getFirst().getAmplifier());",
      "for (FoodProperties.PossibleEffect e : food(s).effects())\n			if (e.effect().is(MobEffects.REGENERATION)) h += e.effect().getDuration() / Math.max(1, 50 >> e.effect().getAmplifier());"),
     ("import com.mojang.datafixers.util.Pair;\n", ""))
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerCapedSkinWidget", ("pose.mulPoseMatrix(", "pose.mulPose("))
# coming back to a screen no longer builds it again, so new packs have to be looked for
edit(SCREENS + "packs/PackSelectionScreen", ("	private void reload() {\n", "	public void reload() {\n"))
ours("eaglercraftonline/ImportPackScreen", ("		this.minecraft.setScreen(this.packs);\n", "		this.minecraft.setScreen(this.packs);\n		if (this.packs instanceof net.minecraft.client.gui.screens.packs.PackSelectionScreen list) {\n			list.reload();\n		}\n"))
ours("com/mojang/realmsclient/client/FileUpload", ("User user, String version, UploadStatus status", "User user, String version, String worldVersion, UploadStatus status"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20.4", "1.20.6"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.20.4"', '"made_in_1.20.6"'))

# B-615: a chunk that can't be read or written, or a full disk: new notes on the screen since 1.20.5. The world has no screen, the page shows them
edit("net/minecraft/client/server/IntegratedServer",
     ("			SystemToast.onLowDiskSpace(this.minecraft);", '			net.lax1dude.eaglercraft.v1_8.minecraft.WorldHost.note("lowspace", ChunkPos.ZERO);'),
     ("		SystemToast.onChunkLoadFailure(this.minecraft, v0);", '		net.lax1dude.eaglercraft.v1_8.minecraft.WorldHost.note("unread", v0);'),
     ("		SystemToast.onChunkSaveFailure(this.minecraft, v0);", '		net.lax1dude.eaglercraft.v1_8.minecraft.WorldHost.note("unwritten", v0);'))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",
     ("	public static void crashed(CrashReport report) {", """	/** A note for the player: "lowspace", "unread" or "unwritten". */
	public static void note(String kind, ChunkPos p) {
		say(kind + "\t" + p.x + "\t" + p.z);
	}

	public static void crashed(CrashReport report) {"""))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldClient",
     ("			case \"kept\" -> saves++;", """			case "kept" -> saves++;
			case "lowspace" -> SystemToast.onLowDiskSpace(Minecraft.getInstance());
			case "unread" -> SystemToast.onChunkLoadFailure(Minecraft.getInstance(), new ChunkPos(Integer.parseInt(a[1]), Integer.parseInt(a[2])));
			case "unwritten" -> SystemToast.onChunkSaveFailure(Minecraft.getInstance(), new ChunkPos(Integer.parseInt(a[1]), Integer.parseInt(a[2])));"""))

ours("eaglercraftonline/Terrain", ("import net.minecraft.world.level.chunk.ChunkStatus;\n", ""), ("import net.minecraft.world.level.chunk.LevelChunkSection;\n", "import net.minecraft.world.level.chunk.LevelChunkSection;\nimport net.minecraft.world.level.chunk.status.ChunkStatus;\n"))
ours("eaglercraftonline/TerrainTables", ("!(v.getData() instanceof", "!(v.data() instanceof"), ("shape(v.getData(), s)", "shape(v.data(), s)"))

finish()
