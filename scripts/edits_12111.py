#!/usr/bin/env python3
"""1.21.11: all edits of 1.21.1 (edits_1211.py), except where the game is different. Those are here.

The renderer is Mojang's new one (GpuDevice). Ours for it is overlay/eaglercraftonline/gpu, from 26.2.
Usage: python3 -I scripts/edits_12111.py <working copy>/java
"""
import ast, re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
EH = HOSTED + "EaglerHosted"
WC = HOSTED + "WorldClient"
SCREENS = "net/minecraft/client/gui/screens/"
SERVER = "net/minecraft/client/server/IntegratedServer"
GAME = "net/minecraft/server/network/ServerGamePacketListenerImpl"
MAP = "net/minecraft/server/level/ChunkMap"
CG = "net/minecraft/world/level/chunk/"
SPRITE = "net/minecraft/client/renderer/texture/SpriteContents"
LIST = SCREENS + "multiplayer/ServerSelectionList"
JOIN = SCREENS + "multiplayer/JoinMultiplayerScreen"
begin()


def prepare(name, old, new):
    """Gives a place its old shape, so an edit of an older version finds it."""
    f = R / (name + ".java")
    s = f.read_text()
    if s.count(old) != 1:
        FAILED.append(f"prepare {name}: found {s.count(old)} times: {old[:120]!r}")
    f.write_text(s.replace(old, new))


def gone(name, *starts):
    """Edits that aren't needed any more, or are written again below."""
    for start in starts:
        other(name, start, None)


# --- two classes moved. The older edits know them by their old place
MOVED = [("net/minecraft/util/Util", "net/minecraft/Util"), ("net/minecraft/util/FileUtil", "net/minecraft/FileUtil")]
for new, old in MOVED:
    (R / (new + ".java")).rename(R / (old + ".java"))

# --- threads: the game's own wrapper around them is new
for kind in ("makeExecutor(String v0)", "makeIoExecutor(String v0, boolean v1)"):
    prepare("net/minecraft/Util", "	private static TracingExecutor " + kind + " {\n", "	private static ExecutorService " + kind + " {\n")

prepare("net/minecraft/server/packs/VanillaPackResourcesBuilder", "		return new VanillaPackResources(\n			v0,\n			this.metadata,", "		return new VanillaPackResources(v0, this.metadata,")

# --- only the name of the processor is left in GLX
skip('s = (R / "com/mojang/blaze3d/platform/GLX.java")', 'a, b = s.index("		try {\\n			CentralProcessor"', 's = s[:a] + "		cpuInfo', 's = s.replace("import oshi.SystemInfo;', '(R / "com/mojang/blaze3d/platform/GLX.java")')
f = R / "com/mojang/blaze3d/platform/GLX.java"
s = f.read_text()
a = s.index("			cpuInfo = \"<unknown>\";\n")
s = s[:a] + "			cpuInfo = \"Browser\";\n" + s[s.index("		}\n\n		return cpuInfo;", a):]
f.write_text(s.replace("import oshi.SystemInfo;\n", "").replace("import oshi.hardware.CentralProcessor;\n", ""))

# --- the browser's own WebGL behind the new renderer
edit("com/mojang/blaze3d/systems/RenderSystem",
     ("		DEVICE = new GlDevice(v0, v1, v2, v3, v4);\n", "		DEVICE = new eaglercraftonline.gpu.WebDevice(v3);\n"),
     ("import com.mojang.blaze3d.opengl.GlDevice;\n", ""))
skip('edit("com/mojang/blaze3d/vertex/VertexBuffer"')  # B-806: a sorted list belongs to its land since 1.21.5
gone("com/mojang/blaze3d/platform/NativeImage", "		GlStateManager._getTexImage(")
skip('edit("com/mojang/blaze3d/platform/GlStateManager"')

# --- Minecraft: frames, crashes, opening a world
gone(MC, "		if (v9 < 260) {\n", "		this.window.updateDisplay();\n", "		eaglercraftonline.EaglercraftOnline.frame();\n", "		while (this.progressListener.get() == null) {\n",
     "			&& !this.singleplayerServer.isPublished();\n", "			&& !this.singleplayerServer.isPublished()\n", "			v0.saveDataTag(", "			this.updateScreenAndTick(v0);\n",
     "		RenderSystem.clear(16640, ON_OSX);\n")
skip('f = R / "net/minecraft/commands/ParserUtils.java"')  # JSON in commands is read by the game's own reader now
gone("net/minecraft/commands/ParserUtils", "		JsonReader v3", "getPos(v3)")

# --- the main menu
other("net/minecraft/client/renderer/CubeMap", "		for (int v8 = 0; v8 < 4", None)
other(SCREENS + "TitleScreen", "			if (Minecraft.checkModStatus().shouldReportAsModified()) {\n", lambda o, n: (
    o.replace("\t\t\t", "\t\t").replace("v7", "v6"),
    n.replace("\t\t\t", "\t\t").replace("| v6)", "| Mth.ceil(v4 * 255.0F) << 24)").replace("v7", "v6")))
other(SCREENS + "TitleScreen", "			v7 = eaglercraftonline", lambda o, n: (o.replace("\t\t\t", "\t\t").replace("v7", "v6"), n.replace("\t\t\t", "\t\t").replace("v7", "v6")))

gone("com/mojang/blaze3d/platform/Window", "		boolean v0 = GLFW.glfwGetWindowMonitor(this.window)")
edit("com/mojang/blaze3d/platform/Window",
     ("		boolean v0 = GLFW.glfwGetWindowMonitor(this.handle) != 0L;\n		if (this.fullscreen) {",
      "		if (" + EH + ".isActive()) {\n			this.fullscreen = this.actuallyFullscreen = false;\n			return;\n		}\n\n		boolean v0 = GLFW.glfwGetWindowMonitor(this.handle) != 0L;\n		if (this.fullscreen) {"))

# --- the player waits for the ground. The game waits by itself when a world opens, but not later
gone("net/minecraft/client/player/LocalPlayer", "		if (this.level().hasChunkAt(")
edit("net/minecraft/client/player/LocalPlayer",
     ("		if (this.connection.hasClientLoaded()) {\n			this.dropSpamThrottler.tick();",
      "		if (this.connection.hasClientLoaded() && (this.level().getChunkSource().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)\n			|| this.getAbilities().flying || this.isFallFlying() || this.isSpectator() || this.isPassenger())) {\n			this.dropSpamThrottler.tick();"))

# --- Realms: who joins
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v20.withStyle(", swap(("v20.withStyle", "v16.withStyle")))
other("net/minecraft/server/network/ServerLoginPacketListenerImpl", "		if (v1 != null && this.requestedUsername", swap(("v1.getName()", "v1.name()")))

# --- the world's side
gone(SERVER, "			int v4 = Math.max(2, this.minecraft.options.renderDistance()", "Minecraft.getInstance().getConnection() != null")
edit(SERVER,
     ("this.minecraft.options.renderDistance().get()", HOSTED + "WorldHost.renderDistance()"),
     ("		return this.minecraft.getDebugOverlay().getTickTimeLogger();\n", "		return new net.minecraft.util.debugchart.LocalSampleLogger(4); // nobody looks at it here\n"),
     ("		return this.minecraft.options.useNativeTransport();\n", "		return false;\n"),
     ("			this.latestTicksGizmos = this.gizmoCollector.drainGizmos();\n", "			this.gizmoCollector.drainGizmos(); // drawings for developers, only the page could show them\n"))

# --- names over heads are put into a "render state" first
gone("net/minecraft/client/renderer/entity/EntityRenderer", "			this.renderNameTag(v0, v0.getDisplayName()")
gone("net/minecraft/client/renderer/entity/EntityRenderDispatcher", "		this.shouldRenderShadow = v0;\n")
edit("net/minecraft/client/renderer/entity/EntityRenderer",
     ("				v1.nameTag = this.getNameTag(v0);\n", "				v1.nameTag = this.getNameTag(v0);\n				if (v0 instanceof net.minecraft.world.entity.player.Player p && v1.nameTag != null) {\n					v1.nameTag = eaglercraftonline.ChromiumTag.name(p.getGameProfile().name(), v1.nameTag);\n				}\n"))
edit(SCREENS + "inventory/InventoryScreen",
     ("		EntityRenderState v3 = v2.createRenderState(v0, 1.0F);\n", "		eaglercraftonline.ChromiumTag.picture = true;\n		EntityRenderState v3 = v2.createRenderState(v0, 1.0F);\n		eaglercraftonline.ChromiumTag.picture = false;\n"))

# --- the pause menu gets its shape of 1.21 back for the older edits, see the end
prepare(SCREENS + "PauseScreen", """		Optional<? extends Holder<Dialog>> v2 = this.getCustomAdditions();
		if (v2.isEmpty()) {
			addFeedbackButtons(this, v1);
		} else {
			this.addFeedbackSubscreenAndCustomDialogButtons(this.minecraft, (Holder<Dialog>)v2.get(), v1);
		}
""", """		ServerLinks v2 = this.minecraft.player.connection.serverLinks();
		if (v2.isEmpty()) {
			addFeedbackButtons(this, v1);
		} else {
			v1.addChild(this.openScreenButton(FEEDBACK_SUBSCREEN, () -> new PauseScreen.FeedbackSubScreen(this)));
			v1.addChild(this.openScreenButton(SERVER_LINKS, () -> new ServerLinksScreen(this, v2)));
		}
""")

# --- connections
other("net/minecraft/network/Connection", "	public static ChannelFuture connect(", swap(("InetSocketAddress v0, boolean v1, final", "InetSocketAddress v0, EventLoopGroupHolder v1, final")))
other("net/minecraft/client/multiplayer/ServerStatusPinger", "	void pingLegacyServer(", swap(("final ServerData v2) {", "final ServerData v2, EventLoopGroupHolder v3) {")))

# --- animated textures: the game draws them into the big texture itself now, one by one. Only those that something shows (B-021)
gone("net/minecraft/client/renderer/texture/TextureAtlasSprite", "				v0.tickAndUpload(")
gone(SPRITE, "				if (vw3 != vw4) {", "			} else if (this.interpolationData != null) {")
gone("com/mojang/blaze3d/vertex/VertexConsumer", "		int[] v10 = v1.getVertices();\n")
skip('s = (R / "net/minecraft/client/renderer/block/LiquidBlockRenderer.java")', "m = re.search(r\"\\n\\t\\tTextureAtlasSprite", "s = s[:m.end()] + f", '(R / "net/minecraft/client/renderer/block/LiquidBlockRenderer.java")')
edit(SPRITE,
     ("		private boolean isDirty = true;\n", "		private boolean isDirty = true;\n		/** Its place in the big texture knows whether anything in this world shows it. */\n		@javax.annotation.Nullable\n		public TextureAtlasSprite eoPlace;\n		private boolean eoStarted;\n"),
     ("			this.isDirty = false;\n			SpriteContents.FrameInfo", "			this.isDirty = false;\n			this.eoStarted = true;\n			SpriteContents.FrameInfo"),
     ("			return this.animationInfo.interpolateFrames || this.isDirty;\n", "			return (this.animationInfo.interpolateFrames || this.isDirty) && (!this.eoStarted || this.eoPlace == null || this.eoPlace.eoUsed());\n"))
edit("net/minecraft/client/renderer/texture/TextureAtlas", ("					if (v11 != null) {\n", "					if (v11 != null) {\n						v11.eoPlace = v10;\n"))
edit("com/mojang/blaze3d/vertex/VertexConsumer",
     ("		Vector3fc v9 = v1.direction().getUnitVec3f();\n", "		v1.sprite().eoUse();\n		Vector3fc v9 = v1.direction().getUnitVec3f();\n"))
edit("net/minecraft/client/renderer/block/LiquidBlockRenderer",
     ("		TextureAtlasSprite v7 = v5 ? this.lavaFlowing : this.waterFlowing;\n", "		TextureAtlasSprite v7 = v5 ? this.lavaFlowing : this.waterFlowing;\n		v6.eoUse();\n		v7.eoUse();\n"))

# --- skins
gone("net/minecraft/client/resources/SkinManager", "	public Supplier<PlayerSkin> lookupInsecure(", "	public PlayerSkin getInsecureSkin(")
edit("net/minecraft/client/resources/SkinManager",
     ("	public Supplier<PlayerSkin> createLookup(GameProfile v0, boolean v1) {\n", "	private static boolean eoIsMe(GameProfile v0) {\n		return " + EH + ".isActive() && net.minecraft.client.Minecraft.getInstance().isLocalPlayer(v0.id());\n	}\n\n"
      "	public Supplier<PlayerSkin> createLookup(GameProfile v0, boolean v1) {\n		if (eoIsMe(v0)) {\n			return net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile::getPlayerSkin;\n		}\n\n"),
     ("	public CompletableFuture<Optional<PlayerSkin>> get(GameProfile v0) {\n", "	public CompletableFuture<Optional<PlayerSkin>> get(GameProfile v0) {\n		if (eoIsMe(v0)) {\n			return CompletableFuture.completedFuture(Optional.of(net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile.getPlayerSkin()));\n		}\n\n"))
gone("net/minecraft/client/multiplayer/PlayerInfo", "		Minecraft v1 = Minecraft.getInstance();\n		SkinManager v2")
edit("net/minecraft/client/multiplayer/PlayerInfo",
     ("		boolean v2 = !v1.isLocalPlayer(v0.id());\n", "		boolean v2 = !" + EH + ".isActive() && !v1.isLocalPlayer(v0.id()); // signatures can't be checked here\n"))
skip('edit("net/minecraft/client/renderer/texture/HttpTexture"')
f = R / "net/minecraft/client/renderer/texture/SkinTextureDownloader.java"
s = f.read_text()
a, b = s.index("			HttpURLConnection v3 = null;\n"), s.index("	private CompletableFuture<ClientAsset.Texture> registerTextureInManager(")
s = s[:a] + """			byte[] v3 = """ + HOSTED + """WispTcp.texture(v1);
			if (v3 == null) {
				throw new IOException("No answer for " + v1);
			}

			try {
				FileUtil.createDirectoriesSafe(v0.getParent());
				Files.write(v0, v3);
			} catch (IOException v4) {
				LOGGER.warn("Could not keep a skin for later: {}", v4.toString());
			}

			return NativeImage.read(v3);
		}
	}

""" + s[b:]
f.write_text(s.replace("import java.net.HttpURLConnection;\n", "").replace("import java.net.URI;\n", ""))

other(SCREENS + "worldselection/SelectWorldScreen", "		this.updateButtonStatus(null);",
      lambda o, n: (o, re.sub(r"\bv([012])\b", r"eo\1", n)))
# --- the server list: rows place themselves now
gone(LIST, "		this.clearEntries();\n", "	public class OnlineServerEntry extends ServerSelectionList.Entry {", "				if (vw1 > 0) {\n", "				if (vw1 < this.screen.getServers().size() - 1) {\n", "				int vw4 = vw3.children()",
     "			ServerSelectionList.Entry vw2 = this.screen", "				int vw5 = this.screen", "				if (vw3 < 16.0 &&")
edit(LIST,
     ("""		List<ServerSelectionList.Entry> v1 = new ArrayList<>(this.onlineServers);
		v1.add(this.lanHeader);
""", """		List<ServerSelectionList.Entry> v1 = new ArrayList<>();
		this.eoLoadTop();
		if (!this.eoTop.isEmpty()) { // Top Servers come from us, above your own
			v1.add(new ServerSelectionList.EoHeader("Top servers", 0xFFFFC54A, "Picked by Eaglercraft Online", false));
			v1.addAll(this.eoTop);
			v1.add(new ServerSelectionList.EoHeader("Your servers", 0xFFE6E6E6, null, this.onlineServers.isEmpty()));
		}

		v1.addAll(this.onlineServers);
"""),
     ("	public class OnlineServerEntry extends ServerSelectionList.Entry implements SelectableEntry {\n", """	static final class EoHeader extends ServerSelectionList.Entry {
		private final String text;
		private final int color;
		@Nullable
		private final String note;
		private final boolean empty;

		EoHeader(String text, int color, @Nullable String note, boolean empty) {
			this.text = text;
			this.color = color;
			this.note = note;
			this.empty = empty;
		}

		@Override
		public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float partial) {
			net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
			int x = this.getContentX() + 2, right = this.getContentRight() - 4, y = this.empty ? this.getContentY() + 4 : this.getContentY() + this.getContentHeight() - 14;
			g.drawString(font, this.text, x, y, this.color);
			int end = right;
			if (this.note != null) {
				end = right - font.width(this.note);
				g.drawString(font, this.note, end, y, 0xFF7F7F86);
				end -= 6;
			}

			int start = x + font.width(this.text) + 6;
			if (end > start) {
				g.fill(start, y + 4, end, y + 5, 0x40FFFFFF);
			}

			if (this.empty) {
				g.drawString(font, "Servers you add show up here.", x, y + 13, 0xFF8A8A92);
			}
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
			return false;
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.text);
		}

		@Override
		boolean matches(ServerSelectionList.Entry e) {
			return e instanceof ServerSelectionList.EoHeader h && h.text.equals(this.text);
		}

		@Override
		public void join() {
		}
	}

	public class OnlineServerEntry extends ServerSelectionList.Entry implements SelectableEntry {
		/** A Top Server: not the player's own, so it can't be edited, moved or deleted. */
		public final boolean pinned;

"""),
     ("				if (vw7 > 0) {\n", "				if (this.eoPlace() > 0) {\n"),
     ("				if (vw7 < this.screen.getServers().size() - 1) {\n", "				if (!this.pinned && this.eoPlace() < this.screen.getServers().size() - 1) {\n"),
     ("					int vw2 = vw1.children().indexOf(this);\n", "					int vw2 = this.eoPlace();\n"),
     ("			this.screen.serverSelectionList.swap(vw0, vw1);\n", "			this.screen.serverSelectionList.eoSwap(vw0, vw1);\n"),
     ("				int vw4 = this.screen.serverSelectionList.children().indexOf(this);\n", "				int vw4 = this.eoPlace();\n"),
     ("				} else if (vw4 < this.screen.getServers().size() - 1 && this.mouse", "				} else if (!this.pinned && vw4 < this.screen.getServers().size() - 1 && this.mouse"),
     ("	private void refreshEntries() {\n", """	/** Two of the player's own servers change places. */
	void eoSwap(int a, int b) {
		java.util.Collections.swap(this.onlineServers, a, b);
		this.refreshEntries();
	}

	private void refreshEntries() {
"""))
gone(JOIN, "				this.lanServerDetector = ", "		v5.arrangeElements();\n", "v0.drawCenteredString(this.font, this.title,")
edit(JOIN,
     ("			this.lanServerDetector = new LanServerDetection.LanServerDetector(this.lanServerList);\n			this.lanServerDetector.start();\n",
      "			if (!" + EH + ".isActive()) {\n				this.lanServerDetector = new LanServerDetection.LanServerDetector(this.lanServerList);\n				this.lanServerDetector.start();\n			}\n"),
     ("		this.repositionElements();\n		this.onSelectedChange();\n", "		this.addRenderableWidget(new eaglercraftonline.RegionsScreen.Chip(this));\n		this.repositionElements();\n		this.onSelectedChange();\n"),
     ("		this.layout.addTitleHeader(this.title, this.font);\n", "		// next to the Regions chip, not under it (B-204)\n		this.layout.addToHeader(new net.minecraft.client.gui.components.StringWidget(this.title, this.font), v0 -> v0.paddingLeft(Math.max(0, 2 * 152 + this.font.width(this.title) - this.width)));\n"))

# --- no worlds yet: Cancel goes to the list, where a world can be imported
other(SCREENS + "worldselection/WorldSelectionList", "			CreateWorldScreen.openFresh(this.minecraft, null);\n", lambda o, n: (
    "						CreateWorldScreen.openFresh(this.minecraft, () -> this.minecraft.setScreen(null));\n",
    "						if (!eoAsked) {\n							eoAsked = true;\n							net.minecraft.client.gui.screens.Screen v1 = this.minecraft.screen;\n							this.minecraft.execute(() -> CreateWorldScreen.openFresh(this.minecraft, () -> this.minecraft.setScreen(v1)));\n						}\n\n"))

# --- worlds: strongholds, saving
other(CG + "ChunkGeneratorStructureState", "						},\n						Util.backgroundExecutor()\n", swap(("Util.backgroundExecutor()", 'Util.backgroundExecutor().forName("structureRings")')))
gone(MAP, "			this.visibleChunkMap.values().forEach(this::saveChunkIfNeeded);\n", "|| this.toDrop.size() > 2000)")
edit(MAP,
     ("			for (ChunkHolder v4 : this.visibleChunkMap.values()) {\n", "			// what the players are building first: a browser can be closed before all of it is written\n			List<ChunkHolder> eoAll = new ArrayList<>(this.visibleChunkMap.values());\n			eoAll.sort(java.util.Comparator.comparingInt(this::eoFromPlayers));\n\n			for (ChunkHolder v4 : eoAll) {\n"))

# --- first settings: the game has presets now and sets everything by the chosen one at every start. "Fast" is ours for a weak laptop
skip("again('f = R / \"net/minecraft/client/Options.java\"'", "again('f = R / \"net/minecraft/server/network/ServerGamePacketListenerImpl.java\"'")
gone("net/minecraft/client/Options", "		new OptionInstance.IntRange(0, 10),\n		5,\n")
edit("net/minecraft/client/Options",
     ("		GraphicsPreset.FANCY,\n		this::applyGraphicsPreset\n", "		GraphicsPreset.FAST,\n		this::applyGraphicsPreset\n"),
     ("		new OptionInstance.IntRange(0, 10),\n		5,\n", "		new OptionInstance.IntRange(0, 10),\n		0,\n"),
     ("		Codec.intRange(10, 260),\n		120,", "		Codec.intRange(10, 260),\n		260,"),
     ("		Codec.doubleRange(0.0, 2.0),\n		0.75,\n", "		Codec.doubleRange(0.0, 2.0),\n		0.0,\n"))
f = R / "net/minecraft/client/GraphicsPreset.java"
s = f.read_text()
a, b = s.index("			case FAST:"), s.index("			case FANCY:")
fast = s[a:b]
for old, new in (("renderDistance(), 8)", "renderDistance(), 6)"), ("simulationDistance(), 6)", "simulationDistance(), 5)"), ("Blurriness(), 2)", "Blurriness(), 0)")):
    if fast.count(old) != 1:
        FAILED.append("GraphicsPreset: " + old)
    fast = fast.replace(old, new)
f.write_text(s[:a] + fast + s[b:].replace("Blurriness(), 5)", "Blurriness(), 0)"))

other(SCREENS + "Screen", "		this.renderBlurredBackground(v3);\n", lambda o, n: (
    "			this.renderBlurredBackground(v0);\n			this.renderMenuBackground(v0);\n",
    "			if (this.minecraft.level != null && this.minecraft.options.getMenuBackgroundBlurriness() < 1) {\n				this.renderTransparentBackground(v0);\n			} else {\n				this.renderBlurredBackground(v0);\n				this.renderMenuBackground(v0);\n			}\n"))

other("net/minecraft/util/thread/BlockableEventLoop", "	protected void doRunTask(R v0) {\n", swap(("		try {\n", '		try (Zone v1 = TracyClient.beginZone("Task", SharedConstants.IS_RUNNING_IN_IDE)) {\n')))

skip('edit("net/minecraft/client/model/PlayerModel"', 'edit("net/minecraft/client/renderer/entity/player/PlayerRenderer"')
other("net/minecraft/client/renderer/entity/EntityRenderer", "Vec3 v7 = v0.getAttachments()", lambda o, n: ("v1.nameTagAttachment = v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getYRot(v2));", "v1.nameTagAttachment = eaglercraftonline.ChromiumLook.lift(v0, v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getYRot(v2)));"))
# --- chunks in Rust (Terrain, TerrainTables): a section has a SectionMesh now, TerrainMesh says what the thread found out about it
DISPATCH = "net/minecraft/client/renderer/chunk/SectionRenderDispatcher"
other(DISPATCH, "		private final Map<RenderType, VertexBuffer> buffers", lambda o, n: ("		public final int index;\n", "		public final int index;\n		/** Its number for the chunk thread, -1: the game builds chunks itself. */\n		public final int eoSlot = eaglercraftonline.Terrain.slot(this);\n"))
other(DISPATCH, "			this.origin.set(vw0, vw1, vw2);\n", lambda o, n: ("			this.renderOrigin.set(vw1, vw2, vw3);\n", "			this.renderOrigin.set(vw1, vw2, vw3);\n			eaglercraftonline.Terrain.moved(this.eoSlot, vw1, vw2, vw3);\n"))
other(DISPATCH, "			this.buffers.values().forEach(VertexBuffer::close);\n", None)  # ViewArea, below
other(DISPATCH, "		public boolean resortTransparency(", lambda o, n: ("		public void resortTransparency(SectionRenderDispatcher vw0) {\n", """		/** The thread has built this section: what can be seen through it, and which layers have something in them. */
		public void eoDone(long sides, int layers, java.util.List<net.minecraft.world.level.block.entity.BlockEntity> all) {
			this.setSectionMesh(new eaglercraftonline.TerrainMesh(sides, layers, all, SectionRenderDispatcher.this.cameraPosition, this.sectionNode));
		}

		/** A section with models that only the game can build (from mods). */
		public void eoBuildHere() {
			this.cancelTasks();
			SectionPos at = SectionPos.of(this.sectionNode);
			SectionCompiler.Results r = SectionRenderDispatcher.this.sectionCompiler.compile(at, new RenderRegionCache().createRegion(SectionRenderDispatcher.this.level, this.sectionNode), this.createVertexSorting(at), SectionRenderDispatcher.this.fixedBuffers);
			int[] size = new int[6];
			byte[] data = new byte[0];
			int layers = 0;
			for (int i = 0; i < 5; i++) {
				ChunkSectionLayer l = eaglercraftonline.Terrain.layer(i);
				MeshData b = l == null ? null : r.renderedLayers.get(l);
				if (b != null) {
					java.nio.ByteBuffer v = b.vertexBuffer();
					size[i] = v.remaining();
					int to = data.length;
					data = java.util.Arrays.copyOf(data, to + size[i]);
					v.get(data, to, size[i]);
					layers |= 1 << i;
				}
			}

			r.release();
			long sides = 0L;
			for (int i = 0; i < 36; i++) {
				if (r.visibilitySet.visibilityBetween(Direction.from3DDataValue(i / 6), Direction.from3DDataValue(i % 6))) {
					sides |= 1L << i;
				}
			}

			eaglercraftonline.Terrain.own(this.eoSlot, size, data);
			this.eoDone(sides, layers, r.blockEntities);
		}

		public void resortTransparency(SectionRenderDispatcher vw0) {
			if (this.getSectionMesh() instanceof eaglercraftonline.TerrainMesh eo) {
				if (eaglercraftonline.Terrain.resort(this.eoSlot)) {
					eo.sortedFrom(SectionRenderDispatcher.this.cameraPosition, this.sectionNode);
				}

				return;
			}

"""))
other(DISPATCH, "		return this.toBatchCount == 0 &&", lambda o, n: ("		return this.compileQueue.size() == 0 && this.toUpload.isEmpty();\n", "		return this.compileQueue.size() == 0 && this.toUpload.isEmpty() && eaglercraftonline.Terrain.idle();\n"))
VIEW = "net/minecraft/client/renderer/LevelRenderer"
other(VIEW, "			this.graphicsChanged();\n			this.level.clearTintCaches();\n", swap(("			this.graphicsChanged();\n", "")))
other(VIEW, "		this.minecraft.getProfiler().push(\"populate_sections", lambda o, n: ("		v1.push(\"populateSectionsToCompile\");\n", """		if (eaglercraftonline.Terrain.frame(this.visibleSections, v0.position())) {
			this.sectionRenderDispatcher.uploadAllPendingUploads();
			this.scheduleTranslucentSectionResort(v0.position());
			return;
		}

		v1.push("populateSectionsToCompile");
"""))
# all places of the regions go to the card at once, before drawing begins
other(VIEW, "		while (v15 ? v16.hasNext()", lambda o, n: ("	private ChunkSectionsToRender prepareChunkRenders(Matrix4fc v0, double v1, double v2, double v3) {\n",
      "	private ChunkSectionsToRender prepareChunkRenders(Matrix4fc v0, double v1, double v2, double v3) {\n		if (eaglercraftonline.Terrain.ready()) {\n			GpuTextureView eo = this.minecraft.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView();\n			return new ChunkSectionsToRender(eo, new EnumMap<>(ChunkSectionLayer.class), 0, eaglercraftonline.Terrain.places(v0, v1, v2, v3, eo.getWidth(0), eo.getHeight(0)));\n		}\n\n"))
# the thread builds another way there too: models are made of parts now
skip('edit("net/minecraft/client/resources/model/WeightedBakedModel"', 'edit("net/minecraft/client/resources/model/MultiPartBakedModel"')

# --- voice chat. G is the game's own key for quick actions since 1.21.6, so push to talk begins without one
other("net/minecraft/client/Options", "			this.keyAdvancements\n", lambda o, n: ("				this.keyQuickActions,\n", "				this.keyQuickActions,\n				this.keyVoice,\n				this.keyTalk,\n"))
skip('edit("net/minecraft/client/KeyMapping"')  # a key can belong to two controls since 1.21.9
other("net/minecraft/world/level/chunk/PalettedContainer", "v2x -> v2x.pack(v0, v2));", swap(("v2x -> v2x.pack(v0, v2)", "v1x -> v1x.pack(v1)"), ("v2x -> ((PalettedContainerRO<T>)v2x).pack(v0, v2)", "v1x -> ((PalettedContainerRO<T>)v1x).pack(v1)")))
other("net/minecraft/client/gui/Gui", "			.add(this::renderChat)\n", lambda o, n: ("				this.renderChat(v0, v1);\n", "				eaglercraftonline.Room.draw(v0);\n				this.renderChat(v0, v1);\n"))
# --- client mods and emotes. Most of it is as in 1.21.4 and 1.21.8, so that is taken from there
STATEMENTS = {v: [ast.get_source_segment(script(v).read_text(), n) for n in ast.parse(script(v).read_text()).body] for v in ("1.21.4", "1.21.8")}


def like(version, first, last, *but):
    """Runs the statements of another version's script from one to another, but not those that begin like this."""
    all = STATEMENTS[version]
    a = [i for i, s in enumerate(all) if s.startswith(first)]
    b = [i for i, s in enumerate(all) if s.startswith(last)]
    if len(a) != 1 or len(b) != 1 or b[0] < a[0]:
        sys.exit(f"not once in {version}'s edits any more: {first!r} {last!r}")
    for s in all[a[0]:b[0] + 1]:
        if not s.startswith(but):
            exec(compile(s, version, "exec"), globals())


def like_1214(first, last, *but):
    like("1.21.4", first, last, "other(SKIN,", "other(PLAYER,", *but)  # those two are written anew


# these have another name or place now. The older edits know them by the old one
SEATS = [("net/minecraft/client/model/player/PlayerModel", "net/minecraft/client/model/PlayerModel"),
         ("net/minecraft/client/renderer/entity/player/AvatarRenderer", "net/minecraft/client/renderer/entity/player/PlayerRenderer"),
         ("net/minecraft/client/renderer/entity/state/AvatarRenderState", "net/minecraft/client/renderer/entity/state/PlayerRenderState")]
for new, old in SEATS:
    (R / (new + ".java")).rename(R / (old + ".java"))
like("1.21.8", 'like_1214("MODS, EMOTES ="', 'skip(\'edit("net/minecraft/client/gui/GuiGraphics"\')', "other(SHARD", "other(DRAWS", "other(MOUSE")
OPTIONS, LIVING = "net/minecraft/client/Options", ENTITY + "LivingEntityRenderer"
MISC = lambda o, n: tuple(x.replace('"key.categories.misc"', "KeyMapping.Category.MISC").replace("ArrayUtils.addAll(", "Stream.of(").replace('"Push to Talk", 71,', '"Push to Talk", InputConstants.UNKNOWN.getValue(),') for x in (o, n))
other(OPTIONS, "	public final KeyMapping[] keyMappings =", MISC)
other(OPTIONS, '	public final KeyMapping keyMods = new KeyMapping("Client Mods"', MISC)
other(OPTIONS, '	public final KeyMapping keyFreelook = new KeyMapping("Freelook"', MISC)
LIST_OF_KEYS = lambda o, n: tuple("".join("	" + l.rstrip(",") + ",\n" for l in x.split("\n") if l.startswith("			this.")) for x in (o, n))
for last in ("keyTalk\n		}),", "keyMods\n", "keyFreelook\n"):
    other(OPTIONS, f"			this.{last}", LIST_OF_KEYS)
for key in ("sneak", "sprint"):
    other(OPTIONS, f'		"key.{key}", ', swap(("MOVEMENT_TOGGLE : MOVEMENT_HOLD", "KEY_TOGGLE : KEY_HOLD")))
CLICK = "			MouseButtonInfo v5 = this.simulateRightClick(v1, v4);\n			if (v4) {\n"
other(MOUSE, "				this.activeButton = v5;\n", swap(("click(v5)", "click(v5.button())")))
other(MOUSE, "			int v5 = v1;\n			if (v4) {\n", lambda o, n: (CLICK, CLICK.replace("			if (v4) {\n", "") + n.split("\n", 1)[1].replace("click(v5)", "click(v5.button())")))
TURN = "this.minecraft.options.invertMouseX().get() ? -v6 : v6, this.minecraft.options.invertMouseY().get() ? -v7 : v7"
other(MOUSE, "			this.minecraft.player.turn(v6, v7 * v12);\n", lambda o, n: (f"			this.minecraft.player.turn({TURN});\n",
    f"			if ({MODS}FREELOOK.looking()) {{\n				{MODS}FREELOOK.turn({TURN});\n			}} else {{\n				this.minecraft.player.turn({TURN});\n			}}\n"))
other("net/minecraft/client/renderer/LightTexture", "float v29 = this.minecraft", swap(("float v29", "float v19")))
LEVEL = "net/minecraft/client/multiplayer/ClientLevel"
other(LEVEL, "		boolean v2 = this.effects()", lambda o, n: ("		DimensionType.CardinalLightType v2 = this.dimensionType().cardinalLightType();\n		if (!v1) {", f"		DimensionType.CardinalLightType v2 = this.dimensionType().cardinalLightType();\n		if (!v1 || {MODS}NO_SHADING.isOn()) {{"))
# the sky's time goes into the attributes (below), the rain as before
other(LEVEL, "	@Override\n	public float getShade(", lambda o, n: (o, "	@Override\n" + n[n.index("	public float getRainLevel("):].replace("return super.getRainLevel(1.0F)", "return this.canHaveWeather() && super.getRainLevel(1.0F)")))
other(VIEW, "				VertexConsumer v53 = v22.getBuffer(", lambda o, n: (
    "				int v8 = v4.highContrast() ? -11010079 : ARGB.black(102);\n				this.renderHitOutline(v1, v7, v5.x, v5.y, v5.z, v4, v8, this.minecraft.getWindow().getAppropriateLineWidth());\n",
    f"				int v8 = {MODS}OUTLINE.isOn() ? {MODS}OUTLINE.argb() : v4.highContrast() ? -11010079 : ARGB.black(102);\n				this.renderHitOutline(v1, v7, v5.x, v5.y, v5.z, v4, v8, {MODS}OUTLINE.isOn() ? {MODS}OUTLINE.wide() : this.minecraft.getWindow().getAppropriateLineWidth());\n"))
other(DRAWS := ENTITY + "EntityRenderDispatcher", "			if (this.renderHitBoxes && !v0.isInvisible()", None)  # all lines for developers are drawn in one place now, see below
skip('edit("net/minecraft/client/renderer/RenderStateShard"')  # RenderType.draw, below
other(FOIL, "		return v2 ? VertexMultiConsumer.create(v0.getBuffer(RenderType.armorEntityGlint()", None)
other(FOIL, "		if (v3) {\n			return Minecraft.useShaderTransparency()", swap(("return Minecraft.useShaderTransparency()", "return useTransparentGlint(v1)")))
other(HAND, "			float v3 = v0.getAttackStrengthScale(1.0F);\n", swap(("getAttackStrengthScale", "getItemSwapScale")))
other(HAND, "							this.applyItemArmTransform(v7, v11, v6);\n							v7.translate(v24 * -0.2785682F", lambda o, n: (
    "							v7.translate(v21 * -0.2785682F,", n.replace("							this.applyItemArmTransform(v7, v11, v6);\n", "", 1).replace("v24", "v21")))
other("net/minecraft/client/player/AbstractClientPlayer", "public abstract class", swap(("extends Player {", "extends Player implements ClientAvatarEntity {")))
other(HUMAN, "		v0.crouching = this.crouching;\n", None)  # every model puts itself up when it is drawn
other(HUMAN, "		this.getArm(v0).translateAndRotate(v1);\n", lambda o, n: ("		this.getArm(v1).translateAndRotate(v2);\n", n.replace("v1", "v2").replace("v0", "v1")))
other(LAYERS + "CustomHeadLayer", "			this.getParentModel().getHead()", lambda o, n: ("			v6.root().translateAndRotate(v0);\n			v6.translateToHead(v0);\n",
    f"			if (!{EMOTES}Dancer.head(v6, v0)) {{\n				v6.root().translateAndRotate(v0);\n				v6.translateToHead(v0);\n			}}\n\n"))
skip('edit("net/minecraft/world/level/levelgen/Beardifier"')  # Mojang does it here
base("1.21.1")
like_1214('edit("net/minecraft/client/model/Model"', 'ours("eaglercraftonline/emotes/Dancer",', "edit(SKIN,", "edit(PLAYER,", "edit(LAYERS", 'ours("eaglercraftonline/mods/Flat"', 'ours("eaglercraftonline/emotes/Shape"')
# a model is put up twice: for what is on the body when the game says what to draw, and again when it is drawn
edit(SKIN, ("		super.setupAnim(v0);\n", "		super.setupAnim(v0);\n		this.eoPose = v0.eoDance == null ? null : v0.eoDance.of(v0, this);\n"),
     ("		this.root().translateAndRotate(v2);\n		ModelPart v3 = this.getArm(v1);\n", f"		if (this.eoPose != null) {{\n			{EMOTES}Dancer.hand(this, v1, v2);\n			return;\n		}}\n\n		this.root().translateAndRotate(v2);\n		ModelPart v3 = this.getArm(v1);\n"))
edit(PLAYER, ("		v1.skin = v0.getSkin();\n", f"""		v1.skin = v0.getSkin();
		v1.eoDance = v0 instanceof net.minecraft.client.player.AbstractClientPlayer eo ? eo.eoDance : null;
		v1.eoFree = v1.eoDance != null && {EMOTES}Emotes.free(v0);
		if ({MODS}OLD.hides(v0, v0.getOffhandItem())) {{
			(v0.getMainArm() == HumanoidArm.RIGHT ? v1.leftHandItemState : v1.rightHandItemState).clear();
		}}

"""),
     ("	private static HumanoidModel.ArmPose getArmPose(Avatar v0, HumanoidArm v1) {\n", f"	private static HumanoidModel.ArmPose getArmPose(Avatar v0, HumanoidArm v1) {{\n		if ({MODS}OLD.blocks(v0)) {{\n			return v0.getMainArm() == v1 ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.EMPTY;\n		}}\n\n"),
     ("	public AvatarRenderState createRenderState() {\n", """	/** A dancer's arms and steps go further than the player's box. */
	@Override
	public boolean shouldRender(AvatarlikeEntity v0, net.minecraft.client.renderer.culling.Frustum v1, double v2, double v3, double v4) {
		return super.shouldRender(v0, v1, v2, v3, v4) || v0 instanceof net.minecraft.client.player.AbstractClientPlayer v5 && v5.eoDance != null && v0.shouldRender(v2, v3, v4) && v1.isVisible(v0.getBoundingBox().inflate(1.4, 0.7, 1.4));
	}

	public AvatarRenderState createRenderState() {
"""))
# the cape and the ears are models of their own on the body and on the head
edit("net/minecraft/client/model/player/PlayerCapeModel", ("		super.setupAnim(v0);\n", "		super.setupAnim(v0);\n		if (this.eoPose != null) {\n			this.eoPose = null;\n			this.body.resetPose();\n		}\n\n"))
edit("net/minecraft/client/model/player/PlayerEarsModel", ("	public static LayerDefinition createEarsLayer() {\n", """	@Override
	public void setupAnim(net.minecraft.client.renderer.entity.state.AvatarRenderState v0) {
		super.setupAnim(v0);
		if (this.eoPose != null) {
			this.eoPose = null;
			this.head.resetPose();
		}
	}

	public static LayerDefinition createEarsLayer() {
"""))
edit(LAYERS + "CapeLayer", ("					v0.pushPose();\n", f"					v0.pushPose();\n					{EMOTES}Dancer.body(this.getParentModel(), v0);\n"))
edit(LAYERS + "WingsLayer", ("			v0.pushPose();\n", f"			v0.pushPose();\n			{EMOTES}Dancer.body(this.getParentModel(), v0);\n"))
edit(LAYERS + "Deadmau5EarsLayer", ("			v1.submitModel(this.model, v3, v0, RenderTypes.entitySolid(v3.skin.body().texturePath()), v2, v6, v3.outlineColor, null);\n",
     f"			v0.pushPose();\n			{EMOTES}Dancer.head(this.getParentModel(), v0);\n			v1.submitModel(this.model, v3, v0, RenderTypes.entitySolid(v3.skin.body().texturePath()), v2, v6, v3.outlineColor, null);\n			v0.popPose();\n"))
like("1.21.8", 'ours("eaglercraftonline/mods/Flat"', 'ours("eaglercraftonline/emotes/Dance"', 'ours("eaglercraftonline/mods/game/Glint"', 'rename("eaglercraftonline/mods/game/Glint"')
edit("net/minecraft/client/gui/GuiGraphics", ("	final GuiRenderState guiRenderState;\n", "	public final GuiRenderState guiRenderState;\n"))
edit(VIEWER, ("				new GuiSkinRenderer(v4),\n", f"				new GuiSkinRenderer(v4),\n				{EMOTES}Picture.painter(v4),\n"))
edit(TOTEM, ("			this.itemActivationTicks--;\n", f"			this.itemActivationTicks = Math.max(0, this.itemActivationTicks - {MODS}TOTEM_POP.step());\n"),
     ("			float v4 = (v3 + v1) / 40.0F;\n", f"			float v4 = Math.min(1.0F, (v3 + v1 * {MODS}TOTEM_POP.step()) / 40.0F);\n"),
     ("			float v12 = 0.8F;\n			v0.scale(0.8F, 0.8F, 0.8F);\n", f"			float v12 = Math.max(0.001F, 0.8F * {MODS}TOTEM_POP.size());\n			v0.scale(v12, v12, v12);\n"))
edit(FOIL, ("	public static List<RenderType> getFoilRenderTypes(RenderType v0, boolean v1, boolean v2) {\n		if (v2) {\n", f"	public static List<RenderType> getFoilRenderTypes(RenderType v0, boolean v1, boolean v2) {{\n		if (v2 && !{MODS}GLINT.none(false)) {{\n"))
edit(LAYERS + "EquipmentLayerRenderer", ("					if (v13) {\n", f"					if (v13 && !{MODS}GLINT.none(true)) {{\n"))
TYPE = "net/minecraft/client/renderer/rendertype/RenderType"
edit(TYPE, ("	protected final String name;\n", "	protected final String name;\n	/** The shine on enchanted things. 1: on items, 2: on armor, 0: something else. */\n	private final int eoGlint;\n"),
     ("		this.name = v0;\n", '		this.name = v0;\n		this.eoGlint = !v0.contains("glint") ? 0 : v0.startsWith("armor") ? 2 : 1;\n'),
     ("new Vector4f(1.0F, 1.0F, 1.0F, 1.0F)", "this.eoGlint == 0 ? new Vector4f(1.0F, 1.0F, 1.0F, 1.0F) : eaglercraftonline.mods.game.Glint.color(this.eoGlint == 2)"),
     ("v16.getValue().textureView()", "this.eoGlint == 0 ? v16.getValue().textureView() : eaglercraftonline.mods.game.Glint.picture(this.eoGlint == 2, v16.getValue().textureView())"))
# the sky's own time
edit("net/minecraft/world/attribute/EnvironmentAttributeSystem", ("		LongSupplier v4 = v1::getDayTime;\n", f"		LongSupplier v4 = !v1.isClientSide() ? v1::getDayTime : () -> {{\n			long eo = {MODS}SKY.time();\n			return eo < 0L ? v1.getDayTime() : eo;\n		}};\n"))
# hitboxes: the game collects all such lines and draws them, each as thick as it says
edit(VIEW, ("		this.debugRenderer.emitGizmos(", f"		{MODS}HITBOXES.draw(v1.getGameTimeDeltaPartialTick(false));\n		{MODS}ELYTRA_HITBOX.draw(v1.getGameTimeDeltaPartialTick(false));\n		this.debugRenderer.emitGizmos("))
edit("net/minecraft/client/renderer/debug/EntityHitboxDebugRenderer", ("				if (!v6.isInvisible()\n", f"				if (!v6.isInvisible()\n					&& !{MODS}HITBOXES.shows(v6) && !{MODS}ELYTRA_HITBOX.shows(v6)\n"))

(OURS / "net/minecraft/client/renderer/ThickLines.java").unlink()  # a line says itself how thick it is
rename("eaglercraftonline/emotes/Dance", ("PlayerRenderState", "AvatarRenderState"))
rename("eaglercraftonline/emotes/Dancer", ("net.minecraft.client.model.PlayerModel", "net.minecraft.client.model.player.PlayerModel"), (".pos().x", ".x()"), (".pos().y", ".y()"), (".pos().z", ".z()"))
ours("eaglercraftonline/emotes/Dancer", # armor has no boxes where it has nothing to show
     ("		if (!r.visible || r.skipDraw) return;\n", "		if (!r.visible || r.skipDraw || r.cubes.isEmpty()) return;\n"),
     ("		ModelPart.Cube box = r.cubes.get(0);\n		p.straight(k,", "		if (r.cubes.isEmpty()) {\n			p.straight(k, r.x, r.y, r.z, r.xRot, r.yRot, r.zRot, k == Pose.RIGHT_ARM ? -1.0F : k == Pose.LEFT_ARM ? 1.0F : 0.0F, k <= Pose.LEFT_ARM ? -2.0F : 0.0F);\n			return;\n		}\n		ModelPart.Cube box = r.cubes.get(0);\n		p.straight(k,"))
# one key can do several things now, and the game marks that only where somebody has changed one of them
ours("eaglercraftonline/AirParticles", ("return l.getNoiseBiome(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2).value().getAmbientParticle().isPresent();",
     "var a = net.minecraft.world.attribute.EnvironmentAttributes.AMBIENT_PARTICLES;\n		return l.getNoiseBiome(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2).value().getAttributes().contains(a) || l.dimensionType().attributes().contains(a);"))
ours("eaglercraftonline/ServerPings", ("		p.pingServer(d, () -> {\n		}, () -> {\n		});\n", "		p.pingServer(d, () -> {\n		}, () -> {\n		}, net.minecraft.server.network.EventLoopGroupHolder.remote(false));\n"))
ours("eaglercraftonline/mods/Setting", ("if (k != me && k.same(me)) return true;", "if (k != me && k.same(me) && !(k.isDefault() && me.isDefault())) return true;"))
ours("eaglercraftonline/mods/game/Outline", ("	public RenderType line() {\n		return this.isOn() ? ThickLines.of(this.wide.value) : RenderType.lines();\n	}\n", "	public float wide() {\n		return (float) this.wide.value * Math.max(1.0F, mc.getWindow().getWidth() / 1920.0F);\n	}\n"),
     ("import net.minecraft.client.renderer.RenderType;\nimport net.minecraft.client.renderer.ThickLines;\n", ""))
f = OURS / "eaglercraftonline/mods/game/Glint.java"
s = f.read_text()
a, b = s.index("	/** The game is about to draw a glint,"), s.index("	private static DynamicTexture gray(")
s = s[:a] + """	/** What the shine is multiplied with. Asked before the drawing begins: a new picture can't be made any more while it goes on. */
	public static Vector4f color(boolean worn) {
		Glint g = Mods.GLINT;
		if (!g.isOn()) return WHITE;
		int i = worn ? 1 : 0;
		if (g.gray[i] == null) g.gray[i] = gray(worn ? ItemRenderer.ENCHANTED_GLINT_ARMOR : ItemRenderer.ENCHANTED_GLINT_ITEM);
		float s = 1.0F / Math.max(0.01F, mc.options.glintStrength().get().floatValue()); // the mod's own strength counts, not that option
		return OWN.set(g.part(16) * s, g.part(8) * s, g.part(0) * s, 1.0F);
	}

	/** The picture of it: without its purple while this is on. */
	public static GpuTextureView picture(boolean worn, GpuTextureView normal) {
		DynamicTexture t = Mods.GLINT.isOn() ? Mods.GLINT.gray[worn ? 1 : 0] : null;
		return t == null ? normal : t.getTextureView();
	}

""" + s[b:]
for old, new in (("	private float alpha;\n", "	private static final Vector4f WHITE = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), OWN = new Vector4f();\n"), ("	private boolean busy;\n", ""), ("new DynamicTexture(p)", 'new DynamicTexture(() -> "gray glint", p)'), ("		t.setFilter(true, false);\n", ""),
                 ("import com.mojang.blaze3d.systems.RenderSystem;\n", "import com.mojang.blaze3d.textures.GpuTextureView;\n"), ("import eaglercraftonline.mods.Mod;\n", "import eaglercraftonline.mods.Mod;\nimport eaglercraftonline.mods.Mods;\n"),
                 ("import net.minecraft.resources.ResourceLocation;\n", "import net.minecraft.resources.ResourceLocation;\nimport org.joml.Vector4f;\n")):
    if s.count(old) != 1:
        FAILED.append("Glint: " + old)
    s = s.replace(old, new)
f.write_text(s)
f = OURS / "eaglercraftonline/mods/game/Hitboxes.java"
s = f.read_text()
a = s.index("	/** Draws it if it is on for this one.")
s = s[:a] + """	/** Is it on for this one? */
	public boolean shows(Entity e) {
		if (!this.isOn() || e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson() || e.isInvisible()) return false;
		return this.elytra ? e instanceof Player l && l.isFallFlying() : e instanceof Player || !this.players.on && e instanceof LivingEntity;
	}

	/** The game draws all of these lines with the world. */
	public void draw(float partialTicks) {
		if (!this.isOn() || mc.level == null) return;
		float w = (float) this.wide.value * Math.max(1.0F, mc.getWindow().getWidth() / 1920.0F);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!this.shows(e)) continue;
			Vec3 at = e.getPosition(partialTicks);
			AABB box = e.getBoundingBox().move(at.subtract(e.position()));
			Gizmos.cuboid(box, GizmoStyle.stroke(0xFF000000 | (this.near.on && mc.crosshairPickEntity == e ? 0xFF4040 : this.color.rgb()), w));
			double eye = at.y + e.getEyeHeight();
			if (this.eyes.on && e instanceof LivingEntity) Gizmos.cuboid(new AABB(box.minX, eye - 0.01, box.minZ, box.maxX, eye + 0.01, box.maxZ), GizmoStyle.stroke(0xFFFF4D4D, w));
			if (this.facing.on) {
				Vec3 from = new Vec3(at.x, eye, at.z);
				Gizmos.line(from, from.add(e.getViewVector(partialTicks).scale(2.0)), 0xFF7ABEFF, w);
			}
		}
	}
}
"""
for old, new in (("import com.mojang.blaze3d.vertex.PoseStack;\nimport com.mojang.blaze3d.vertex.VertexConsumer;\n", ""), ("import net.minecraft.client.renderer.ShapeRenderer;\nimport net.minecraft.client.renderer.MultiBufferSource;\nimport net.minecraft.client.renderer.ThickLines;\n", "import net.minecraft.gizmos.GizmoStyle;\nimport net.minecraft.gizmos.Gizmos;\n"),
                 ("import net.minecraft.world.phys.Vec3;\n", "import net.minecraft.world.phys.AABB;\nimport net.minecraft.world.phys.Vec3;\n")):
    if s.count(old) != 1:
        FAILED.append("Hitboxes: " + old)
    s = s.replace(old, new)
f.write_text(s)
for new, old in SEATS:
    (R / (old + ".java")).rename(R / (new + ".java"))
edit("net/minecraft/client/renderer/ViewArea", ("			v0.reset();\n", "			v0.reset();\n			eaglercraftonline.Terrain.release(v0);\n"))
edit("net/minecraft/client/renderer/chunk/ChunkSectionsToRender", ("""			for (ChunkSectionLayer v10 : v5) {
""", """			for (ChunkSectionLayer v10 : v5) {
				if (eaglercraftonline.Terrain.ready()) {
					v9.setPipeline(v7 ? RenderPipelines.WIREFRAME : v10.pipeline());
					v9.bindTexture("Sampler0", this.textureView, v1);
					eaglercraftonline.Terrain.draw(v9, v10, this.chunkSectionInfos);
					continue;
				}

"""))
edit("net/minecraft/client/resources/model/WeightedVariants", ("	private final WeightedList<BlockStateModel> list;\n", "	private final WeightedList<BlockStateModel> list;\n\n	public WeightedList<BlockStateModel> eoList() {\n		return this.list;\n	}\n\n"))
edit("net/minecraft/client/renderer/block/model/SingleVariant", ("	private final BlockModelPart model;\n", "	private final BlockModelPart model;\n\n	public BlockModelPart eoPart() {\n		return this.model;\n	}\n\n"))
edit("net/minecraft/client/renderer/block/model/multipart/MultiPartModel", ("	@Override\n	public void collectParts(", "	public List<BlockStateModel> eoParts() {\n		return this.shared.selectModels(this.blockState);\n	}\n\n	@Override\n	public void collectParts("))
def body(name, start, text):
    """One of our own functions, from its first line to its end, is written anew."""
    f = OURS / (name + ".java")
    s = f.read_text()
    a = s.index(start)
    f.write_text(s[:a] + text + s[s.index("\n	}\n", a) + 4:])


T = "eaglercraftonline/TerrainTables"
body(T, "	private int model(BakedModel m, BlockState s) {", """	private int model(BlockStateModel m, BlockState s) {
		int known = this.models.getInt(m);
		if (known >= 0) return known;
		List<List<int[]>> parts = new ArrayList<>();
		boolean multi = m instanceof MultiPartModel;
		if (multi) {
			for (BlockStateModel p : ((MultiPartModel) m).eoParts()) if (!variants(p, parts)) return -1;
		} else if (!variants(m, parts)) {
			return -1;
		}
		u8(4);
		u8(multi ? 1 : 0);
		u8(parts.size());
		for (List<int[]> p : parts) {
			u16(p.size());
			for (int[] v : p) {
				u32(v[0]);
				u32(v[1]);
			}
		}
		this.models.put(m, this.modelCount);
		return this.modelCount++;
	}
""")
body(T, "	private boolean variants(BakedModel m,", """	private boolean variants(BlockStateModel m, List<List<int[]>> parts) {
		List<int[]> out = new ArrayList<>();
		if (m instanceof WeightedVariants w) {
			for (var v : w.eoList().unwrap()) {
				if (!(v.value() instanceof SingleVariant one)) return false;
				out.add(new int[] { v.weight(), shape(one.eoPart()) });
			}
		} else if (m instanceof SingleVariant one) {
			out.add(new int[] { 1, shape(one.eoPart()) });
		} else {
			return false;
		}
		parts.add(out);
		return true;
	}
""")
ours(T, ("	private int shape(BakedModel m, BlockState s) {", "	private int shape(BlockModelPart m) {"), ("		RandomSource r = RandomSource.create(42L);\n", ""), ("m.getQuads(s, i < 6 ? Direction.from3DDataValue(i) : null, r)", "m.getQuads(i < 6 ? Direction.from3DDataValue(i) : null)"),
     ("				int[] v = q.getVertices();\n				for (int c = 0; c < 4; ++c) for (int j = 0; j < 6; ++j) u32(v[c * 8 + j]); // position, color, place in the texture\n", "				for (int c = 0; c < 4; ++c) { // position, color, place in the texture\n					org.joml.Vector3fc p = q.position(c);\n					f32(p.x());\n					f32(p.y());\n					f32(p.z());\n					u32(-1);\n					f32(net.minecraft.client.model.geom.builders.UVPair.unpackU(q.packedUV(c)));\n					f32(net.minecraft.client.model.geom.builders.UVPair.unpackV(q.packedUV(c)));\n				}\n"), ("q.getDirection()", "q.direction()"), ("q.isShade()", "q.shade()"), ("q.getTintIndex()", "q.tintIndex()"),
     ("(level.dimensionType().hasSkyLight() ? 4 : 0)", "(level.dimensionType().hasSkyLight() ? 4 : 0) | 8"),
     ("import net.minecraft.client.resources.model.MultiPartBakedModel;\nimport net.minecraft.client.resources.model.SimpleBakedModel;\nimport net.minecraft.client.resources.model.WeightedBakedModel;\n",
      "import net.minecraft.client.renderer.block.model.BlockModelPart;\nimport net.minecraft.client.renderer.block.model.BlockStateModel;\nimport net.minecraft.client.renderer.block.model.SingleVariant;\nimport net.minecraft.client.renderer.block.model.multipart.MultiPartModel;\nimport net.minecraft.client.resources.model.WeightedVariants;\n"),
     ("import net.minecraft.client.resources.model.BakedModel;\n", ""))
rename(T, ("getParticleIcon()", "particleIcon()"), ("Reference2IntOpenHashMap<BakedModel>", "Reference2IntOpenHashMap<Object>"), ("s.isSolidRender(none, SPOT)", "s.isSolidRender()"), ("s.getLightBlock(none, SPOT)", "s.getLightBlock()"), ("s.getFaceOcclusionShape(none, SPOT, d)", "s.getFaceOcclusionShape(d)"),
       ("s.getOffset(none, p)", "s.getOffset(p)"), ("getMinBuildHeight()", "getMinY()"))
ours(T, ("		all.add(e);\n		if (r.shouldRenderOffScreen(e)) far.add(e);\n", "		if (!r.shouldRenderOffScreen()) all.add(e); // the world keeps a list of the others\n"))
rename(T, ("ModelBakery.WATER_FLOW.sprite()", "Minecraft.getInstance().getAtlasManager().get(ModelBakery.WATER_FLOW)"), ("ModelBakery.WATER_OVERLAY.sprite()", "Minecraft.getInstance().getAtlasManager().get(ModelBakery.WATER_OVERLAY)"),
       ("ModelBakery.LAVA_FLOW.sprite()", "Minecraft.getInstance().getAtlasManager().get(ModelBakery.LAVA_FLOW)"), ("BlockEntityRenderer<E> r", "BlockEntityRenderer<E, ?> r"))
ours(T, ("		f32(s.uvShrinkRatio());\n", "		f32(0.0F); // water's picture isn't drawn smaller any more\n"))
T = "eaglercraftonline/Terrain"
rename(T, ("getMainCamera().getPosition()", "getMainCamera().position()"))
body(T, "	/** Draws one layer. The game has set up its shader", """	@JSBody(params = { "layer" }, script = "__eoTerrain.from(layer);")
	private static native void from(int layer);

	@JSBody(params = { "x", "y", "z" }, script = "return __eoTerrain.step(x, y, z);")
	private static native boolean step(double x, double y, double z);

	@JSBody(params = { "i" }, script = "return i === 0 ? __eoTerrain.dx : i === 1 ? __eoTerrain.dy : __eoTerrain.dz;")
	private static native double where(int i);

	@JSBody(params = {}, script = "__eoTerrain.stroke();")
	private static native void stroke();

	/** The thread builds chunks, and frame() has told the page what is in view. */
	public static boolean ready() {
		return state > 0;
	}

	private static final int[] first = new int[6];

	/** Where the regions are, for all layers: all of it goes to the graphics card at once, before drawing begins. */
	public static com.mojang.blaze3d.buffers.GpuBufferSlice[] places(org.joml.Matrix4fc view, double x, double y, double z, int width, int height) {
		List<net.minecraft.client.renderer.DynamicUniforms.ChunkSectionInfo> all = new ArrayList<>();
		for (int i = 0; i < 5; ++i) {
			first[i] = all.size();
			from(i);
			while (step(0.0, 0.0, 0.0)) { // blocks count from the world's middle, the shader takes the camera away
				all.add(new net.minecraft.client.renderer.DynamicUniforms.ChunkSectionInfo(view, (int) where(0), (int) where(1), (int) where(2), 1.0F, width, height));
			}
		}
		first[5] = all.size();
		return com.mojang.blaze3d.systems.RenderSystem.getDynamicUniforms().writeChunkSections(all.toArray(new net.minecraft.client.renderer.DynamicUniforms.ChunkSectionInfo[0]));
	}

	/** Draws one layer. The game has set up its shader, textures and blending. */
	public static void draw(com.mojang.blaze3d.systems.RenderPass pass, ChunkSectionLayer t, com.mojang.blaze3d.buffers.GpuBufferSlice[] places) {
		int layer = layer(t), at = first[layer];
		if (at == first[layer + 1]) return;
		from(layer);
		((eaglercraftonline.gpu.WebPass) pass).lend("ChunkSection", places, at, first[layer + 1], () -> {
			if (step(0.0, 0.0, 0.0)) stroke();
		});
	}
""")
body(T, "	public static int layer(RenderType t) {", """	public static int layer(ChunkSectionLayer t) {
		return t == ChunkSectionLayer.SOLID ? 0 : t == ChunkSectionLayer.CUTOUT ? 2 : t == ChunkSectionLayer.TRANSLUCENT ? 3 : 4;
	}
""")
body(T, "	public static RenderType layer(int i) {", """	public static ChunkSectionLayer layer(int i) {
		return i == 0 ? ChunkSectionLayer.SOLID : i == 1 ? null : i == 2 ? ChunkSectionLayer.CUTOUT : i == 3 ? ChunkSectionLayer.TRANSLUCENT : ChunkSectionLayer.TRIPWIRE;
	}
""")
ours(T, ("import net.minecraft.client.renderer.RenderType;\n", "import net.minecraft.client.renderer.chunk.ChunkSectionLayer;\n"), ("	public static boolean resort(int slot) {", "	/** False: nothing is there to be put in order, or its place is not known yet. */\n	public static boolean resort(int slot) {"),
     ("s.eoDone(ALL, 0, List.of(), List.of());", "s.eoDone(ALL, 0, List.of());"), ("result.get(4), all, far);", "result.get(4), all);"),
     ("	@JSBody(params = { \"layer\", \"x\", \"y\", \"z\" }, script = \"__eoTerrain.draw(layer, x, y, z);\")\n	private static native void draw(int layer, double x, double y, double z);\n\n", ""))
rename(T, ("getMinSection()", "getMinSectionY()"), ("level.getMaxSection()", "(level.getMaxSectionY() + 1)"), ("s.getOrigin()", "s.getRenderOrigin()"),
       ("if (!s.hasAllNeighbors() || !level.getLightEngine().lightOnInSection(SectionPos.of(s.getRenderOrigin()))) continue;", "if (s.getSectionMesh() == net.minecraft.client.renderer.chunk.CompiledSectionMesh.UNCOMPILED && !s.hasAllNeighbors()) continue;"))


# --- B-1006: 1.21.11 gives the font file ready to read, 1.21.10 and older don't. Flipping it twice leaves nothing
edit("net/minecraft/client/gui/font/providers/TrueTypeGlyphProviderDefinition", ("			v2.flip();\n", "			if (v2.position() > 0) {\n				v2.flip();\n			}\n"))

# ================ after the older edits

edit("net/minecraft/Util",
     ("	private static ExecutorService makeExecutor(String v0) {\n		if (" + EH + ".isActive()) {\n			return new " + HOSTED + 'GreenExecutor(v0, 4);\n',
      "	private static TracingExecutor makeExecutor(String v0) {\n		if (" + EH + ".isActive()) {\n			return new TracingExecutor(new " + HOSTED + 'GreenExecutor(v0, 4));\n'),
     ("	private static ExecutorService makeIoExecutor(String v0, boolean v1) {\n		if (" + EH + ".isActive()) {\n			return new " + HOSTED + 'GreenExecutor(v0, 4);\n',
      "	private static TracingExecutor makeIoExecutor(String v0, boolean v1) {\n		if (" + EH + ".isActive()) {\n			return new TracingExecutor(new " + HOSTED + 'GreenExecutor(v0, 4));\n'))
for new, old in MOVED:
    (R / (old + ".java")).rename(R / (new + ".java"))

edit("net/minecraft/client/renderer/texture/TextureAtlasSprite",
     ("	public void eoUse() {\n", "	public boolean eoUsed() {\n		return this.eoWorld == " + EH + ".world;\n	}\n\n	public void eoUse() {\n"))

edit(MC,
     ("			this.window.updateDisplay(this.tracyFrameCapture);\n", "			this.window.updateDisplay(this.tracyFrameCapture);\n			" + WC + ".pump();\n			eaglercraftonline.EaglercraftOnline.frame();\n"),
     ("			if (v12 < 260) {\n				RenderSystem.limitDisplayFPS(v12);\n			}\n", "			" + EH + ".fpsLimit = v12 < 260 ? v12 : 0;\n"),
     ("			&& !this.singleplayerServer.isPublished();\n		if (!v14 && this.pause) {", "			&& !eaglercraftonline.RealmHost.isHosting(); // a menu must not freeze the guests\n		if (!v14 && this.pause) {"),
     ("		return !this.isLocalServer || this.singleplayerServer != null && this.singleplayerServer.isPublished();", "		return !this.isLocalServer || eaglercraftonline.RealmHost.isHosting();"),
     ("""			v0.saveDataTag(v2.registries().compositeAccess(), v2.worldData());
			LevelLoadListener v8""", "			v0.saveDataTag(v2.registries().compositeAccess(), v2.worldData());\n			if (" + EH + """.isActive()) {
				v2.close();
				v0.close(); // from here the worker has the world
				this.eoLoadWorld(v0.getLevelId(), v3, v5, v6, v4);
				return;
			}

			LevelLoadListener v8"""),
     ("			this.setScreenAndShow(v0);\n			this.isLocalServer = false;\n", "			" + WC + ".finish(() -> {\n				this.runTick(false);\n				this.handleDelayedCrash();\n			});\n			this.setScreenAndShow(v0);\n			this.isLocalServer = false;\n"))

# --- the older edits wrote how a world opens for the old loading screen
f = R / (MC + ".java")
s = f.read_text()
a, b = s.index("	private void eoLoadWorld("), s.index("	public void doWorldLoad(")
s = s[:a] + """	private void eoLoadWorld(String level, boolean isNew, LevelLoadTracker tracker, LevelLoadingScreen wait, Instant began) {
		if (isNew) {
			WH.markNew(this.levelSource.getBaseDir().resolve(level));
		}

		WC.start(level, tracker);
		this.isLocalServer = true;
		this.updateReportEnvironment(ReportEnvironment.local());
		while (!WC.ready() || this.overlay != null) {
			wait.tick();
			if (this.overlay != null) {
				this.overlay.tick();
			}

			this.runTick(false);
			this.runAllTasks();
			this.handleDelayedCrash();
			String crash = WC.takeCrash();
			if (crash != null) {
				WC.finish(() -> {
				});
				this.isLocalServer = false;
				this.setScreen(new eaglercraftonline.WorldCrashedScreen(crash));
				return;
			}
		}

		Duration took = Duration.between(began, Instant.now());
		Connection c = WC.connect();
		c.initiateServerboundPlayConnection("local", 0, new ClientHandshakePacketListenerImpl(c, this, null, null, isNew, took, text -> {}, tracker, null));
		c.send(new ServerboundHelloPacket(this.getUser().getName(), this.getUser().getProfileId()));
		this.pendingConnection = c;
	}

""".replace("WC.", WC + ".").replace("WH.", HOSTED + "WorldHost.") + s[b:]
f.write_text(s)

# --- what a server or a data pack adds to the pause menu keeps its button. Mojang's own pages don't
edit(SCREENS + "PauseScreen", ("""		ServerLinks v2 = this.minecraft.player.connection.serverLinks();
		if (!v2.isEmpty()) {
			v1.addChild(Button.builder(SERVER_LINKS, v0x -> this.minecraft.setScreen(new ServerLinksScreen(this, v2))).width(204).build(), 2);
		}
""", """		Optional<? extends Holder<Dialog>> v2 = this.getCustomAdditions();
		if (v2.isPresent()) {
			Holder<Dialog> v3 = (Holder<Dialog>)v2.get();
			v1.addChild(Button.builder(v3.value().common().computeExternalTitle(), v2x -> this.minecraft.player.connection.showDialog(v3, this)).width(204).build(), 2);
		}
"""))

# --- our Realms: Secure Mode
f = R / (GAME + ".java")
s = f.read_text()
SAME = "		PacketUtils.ensureRunningOnSameThread(v0, this, this.player.level());\n"
WAIT = "		if (eaglercraftonline.RealmGuard.blocked(this.player)) {\n			return; // Secure Mode: log in first\n		}\n\n"
FREE = ("handleAcceptTeleportPacket", "handleClientInformation", "handleChatSessionUpdate", "handleChunkBatchReceived", "handleClientCommand", "handleMovePlayer", "handleAcceptPlayerLoad", "handleClientTickEnd", "handlePlayerInput")
parts = s.split(SAME)
if len(parts) < 40:
    FAILED.append(f"Secure Mode: only {len(parts) - 1} kinds of messages")
out = parts[0]
for part in parts[1:]:
    method = out[out.rindex("	public void "):]
    out += SAME + ("		if (eaglercraftonline.RealmGuard.holdStill(this)) {\n			return; // Secure Mode: stay put until logged in\n		}\n\n" if "handleMovePlayer(" in method
                   else "" if any(m + "(" in method for m in FREE) else WAIT) + part
s = out
SIGNED = "				this.performSignedChatCommand(v0, v1.get());\n"
CHAT = "			this.tryHandleChat(v0.message(), false, () -> {\n"
for old, new in (
        ("	public void handleEditBook(ServerboundEditBookPacket v0) {\n", WAIT),
        ("	public void handleSignUpdate(ServerboundSignUpdatePacket v0) {\n", WAIT),
        ("	public void tick() {\n", "		eaglercraftonline.RealmGuard.tick(this);\n"),
        ("	public void onDisconnect(DisconnectionDetails v0) {\n", "		eaglercraftonline.RealmGuard.left(this.player);\n"),
        (CHAT, "				if (eaglercraftonline.RealmGuard.onChat(this)) {\n					return;\n				}\n\n")):
    if s.count(old) != 1:
        FAILED.append("Secure Mode: " + old)
    s = s.replace(old, old + new)
if s.count(SIGNED) != 1:
    FAILED.append("Secure Mode: " + SIGNED)
s = s.replace(SIGNED, "				// /register and /login are handled here and never logged\n				if (eaglercraftonline.RealmGuard.onCommand(this, v0.command())) {\n					return;\n				}\n\n" + SIGNED)
f.write_text(s)

# ================ our own files

def everywhere(*changes):
    """The same new words in all our own files."""
    whole = {p.relative_to(ROOT / "versions/1.21.11/overlay") for p in (ROOT / "versions/1.21.11/overlay").rglob("*.java")}
    for f in OURS.rglob("*.java"):
        if f.relative_to(OURS) not in whole:
            s = f.read_text()
            for old, new in changes:
                s = re.sub(old, new, s)
            f.write_text(s)


HOW = "net.minecraft.client.input."
everywhere(
    (r"\bResourceLocation\b", "Identifier"),
    (r"import net\.minecraft\.(Util|FileUtil);", r"import net.minecraft.util.\1;"), (r"\bnet\.minecraft\.Util\.", "net.minecraft.util.Util."),
    (r"net\.minecraft\.client\.resources\.PlayerSkin", "net.minecraft.world.entity.player.PlayerSkin"),
    (r"\bPlayerSkin\.Model\b", "net.minecraft.world.entity.player.PlayerModelType"),
    (r"(getGameProfile\(\)|getProfile\(\)|\bsender)\.getName\(\)", r"\1.name()"), (r"(getGameProfile\(\)|getProfile\(\))\.getId\(\)", r"\1.id()"),
    (r"getCurrentVersion\(\)\.getName\(\)", "getCurrentVersion().name()"),
    (r"public void onPress\(\)", f"public void onPress({HOW}InputWithModifiers how)"),
    (r"public boolean keyPressed\(int key, int (scancode|scan), int (mods|modifiers)\) \{", f"public boolean keyPressed({HOW}KeyEvent event) {{\n			int key = event.key();"),
    (r"super\.keyPressed\(key, (scancode|scan), (mods|modifiers)\)", "super.keyPressed(event)"),
    # a color without its first two digits is see-through now, and nothing shows
    (r"(draw(?:Centered)?String\([^\n]*, )0x([0-9A-Fa-f]{6})\)", r"\g<1>0xFF\2)"))

# --- voice chat: clicks and keys come as events, and buttons draw what is in them
for f in sorted((OURS / "eaglercraftonline/voice").glob("*.java")):
    s = f.read_text()
    for old, now in (
            ("public boolean mouseClicked(double x, double y, int button) {", f"public boolean mouseClicked({HOW}MouseButtonEvent event, boolean twice) {{\n			double x = event.x(), y = event.y();\n			int button = event.button();"),
            ("super.mouseClicked(x, y, button)", "super.mouseClicked(event, twice)"),
            ("super.mouseClicked(in ? Math.max(this.getX(), Math.min(this.getX() + this.width - 1, x)) : x, in ? this.getY() : y, button)",
             f"super.mouseClicked(in ? new {HOW}MouseButtonEvent(Math.max(this.getX(), Math.min(this.getX() + this.width - 1, x)), this.getY(), event.buttonInfo()) : event, twice)"),
            ("public boolean mouseDragged(double x, double y, int button, double dx, double dy) {", f"public boolean mouseDragged({HOW}MouseButtonEvent event, double dx, double dy) {{"),
            ("super.mouseDragged(x, y, button, dx, dy);\n		this.slide(y);", "super.mouseDragged(event, dx, dy);\n		this.slide(event.y());"),
            ("public boolean mouseReleased(double x, double y, int button) {", f"public boolean mouseReleased({HOW}MouseButtonEvent event) {{"), ("super.mouseReleased(x, y, button)", "super.mouseReleased(event)"),
            ("public void onClick(double mouseX, double mouseY) {\n			this.drag(mouseX);", f"public void onClick({HOW}MouseButtonEvent event, boolean twice) {{\n			this.drag(event.x());"),
            ("protected void onDrag(double mouseX, double mouseY, double dx, double dy) {\n			this.drag(mouseX);", f"protected void onDrag({HOW}MouseButtonEvent event, double dx, double dy) {{\n			this.drag(event.x());"),
            ("Screen.hasShiftDown()", "how.hasShiftDown()"), (".matches(key, scan)", ".matches(event)"), ("InputConstants.getKey(key, scan)", "InputConstants.getKey(event)")):
        s = s.replace(old, now)
    s = re.sub(r"(class \w+ extends (?:Button|Plain|Flat\.Push) \{(?:(?!\n\t(?:\w+ )*class ).)*?)protected void renderWidget\(", r"\1protected void renderContents(", s, flags=re.S)
    f.write_text(s.replace("super.renderWidget(g, mouseX, mouseY, partialTicks);\n		}\n	}\n\n	/** A line:", "super.renderContents(g, mouseX, mouseY, partialTicks);\n		}\n	}\n\n	/** A line:"))
ours("eaglercraftonline/voice/VoiceButton", ("	public void renderString(GuiGraphics g, net.minecraft.client.gui.Font font, int color) {\n", "	protected void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {\n		this.renderDefaultSprite(g);\n"))
ours("eaglercraftonline/voice/Flat",
     ("		RenderSystem.enableBlend();\n		g.setColor(1.0F, 1.0F, 1.0F, alpha);\n		g.blit(ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16, Math.round(alpha * 255.0F) << 24 | 0xFFFFFF);\n"),
     ("import com.mojang.blaze3d.systems.RenderSystem;\n", ""),
     ("		float c = bright ? 1.0F : 0.45F;\n		g.setColor(c, c, c, 1.0F);\n		if (i == null) PlayerFaceRenderer.draw(g, DefaultPlayerSkin.getDefaultTexture(), x, y, 16);\n		else PlayerFaceRenderer.draw(g, i.getSkin(), x, y, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		PlayerFaceRenderer.draw(g, i == null ? DefaultPlayerSkin.getDefaultSkin() : i.getSkin(), x, y, 16, bright ? -1 : 0xFF737373);\n"))
ours("eaglercraftonline/Room", ("eye.getYRot()", "eye.yRot()"), ("eye.getXRot()", "eye.xRot()"), ("mc.getWindow().getWindow()", "mc.getWindow()"))
# --- the same for client mods and emotes
E = HOW + "MouseButtonEvent event"
for f in sorted((OURS / "eaglercraftonline").rglob("*.java")):
    if f.parent.name not in ("mods", "emotes") or (ROOT / "versions/1.21.11/overlay" / f.relative_to(OURS)).exists():
        continue
    s = f.read_text()
    s = re.sub(r"public boolean mouseClicked\(double (\w+), double (\w+), int button\) \{", rf"public boolean mouseClicked({E}, boolean twice) {{\n\t\tdouble \1 = event.x(), \2 = event.y();\n\t\tint button = event.button();", s)
    s = re.sub(r"public boolean mouseReleased\(double (\w+), double (\w+), int button\) \{", rf"public boolean mouseReleased({E}) {{\n\t\tdouble \1 = event.x(), \2 = event.y();\n\t\tint button = event.button();", s)
    s = re.sub(r"public boolean mouseDragged\(double (\w+), double (\w+), int button, double dx, double dy\) \{", rf"public boolean mouseDragged({E}, double dx, double dy) {{\n\t\tdouble \1 = event.x(), \2 = event.y();\n\t\tint button = event.button();", s)
    s = re.sub(r"super\.mouseClicked\(\w+, \w+, button\)", "super.mouseClicked(event, twice)", s)
    s = re.sub(r"super\.mouseReleased\(\w+, \w+, button\)", "super.mouseReleased(event)", s)
    s = re.sub(r"super\.mouseDragged\(\w+, \w+, button, dx, dy\)", "super.mouseDragged(event, dx, dy)", s)
    s = s.replace("public void onClick(double mouseX, double mouseY) {\n", f"public void onClick({E}, boolean twice) {{\n			double mouseX = event.x();\n")
    s = s.replace("protected void onDrag(double mouseX, double mouseY, double dx, double dy) {\n			this.to(mouseX);", f"protected void onDrag({E}, double dx, double dy) {{\n			this.to(event.x());")
    s = s.replace("public boolean keyReleased(int key, int scan, int mods) {", f"public boolean keyReleased({HOW}KeyEvent event) {{").replace("super.keyReleased(key, scan, mods)", "super.keyReleased(event)")
    s = s.replace(".matches(key, scan)", ".matches(event)").replace("InputConstants.getKey(key, scan)", "InputConstants.getKey(event)")
    s = s.replace("this.s.next(Screen.hasShiftDown())", "this.s.next(how.hasShiftDown())").replace("Screen.hasShiftDown()", "Mod.mc.hasShiftDown()")
    # buttons draw what is in them. Slide is no button
    s = re.sub(r"public void renderWidget\((?=GuiGraphics g, int mouseX, int mouseY, float partialTicks\) \{\n(?!\t\t\tString v =))", "protected void renderContents(", s).replace("super.renderWidget(", "super.renderContents(")
    f.write_text(s)
ours("eaglercraftonline/emotes/EmoteWheel", ("keyEmotes.matchesMouse(button)", f"keyEmotes.matchesMouse(new {HOW}MouseButtonEvent(0.0, 0.0, new {HOW}MouseButtonInfo(button, 0)))"))
ours("eaglercraftonline/mods/ModsScreen", ("this.font.wordWrapHeight(m.about, w)", "this.font.wordWrapHeight(Component.literal(m.about), w)"))
ours("eaglercraftonline/mods/hud/Coordinates", ("k.location()", "k.identifier()"))
f = R / (SCREENS + "TitleScreen.java")
f.write_text(f.read_text().replace("public boolean keyPressed(int key, int scan, int modifiers) {", f"public boolean keyPressed({HOW}KeyEvent event) {{").replace(".matches(key, scan)", ".matches(event)").replace("super.keyPressed(key, scan, modifiers)", "super.keyPressed(event)"))
f = OURS / "eaglercraftonline/RegionsScreen.java"
f.write_text(f.read_text().replace("protected void renderWidget(", "protected void renderContents("))
ours("eaglercraftonline/AccountsScreen",
     ("		g.pose().pushPose();\n		g.pose().translate(cx, y, 0.0F);\n		g.pose().scale(scale, scale, 1.0F);\n", "		g.pose().pushMatrix();\n		g.pose().translate(cx, y);\n		g.pose().scale(scale, scale);\n"),
     ("		g.pose().popPose();\n", "		g.pose().popMatrix();\n"))
ours("eaglercraftonline/EaglercraftOnlineAccounts", ("start.getClientId(), start.getType())", "start.getClientId())"))
ours("eaglercraftonline/RealmsScreen",
     ("img.setPixelRGBA(", "img.setPixelABGR("), ("new DynamicTexture(img)", 'new DynamicTexture(() -> "realm picture", img)'),
     ("		public void render(GuiGraphics g, int index, int top, int left, int rowWidth, int rowHeight, int mx, int my, boolean hovered, float pt) {\n",
      "		public void renderContent(GuiGraphics g, int mx, int my, boolean hovered, float pt) {\n			int top = this.getContentY(), left = this.getContentX(), rowWidth = this.getContentWidth();\n"),
     ("g.blit(this.iconTex, left, top, 0.0F, 0.0F, 32, 32, 32, 32);", "g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, this.iconTex, left, top, 0.0F, 0.0F, 32, 32, 32, 32);"),
     ("		public boolean mouseClicked(double mouseX, double mouseY, int button) {\n", f"		public boolean mouseClicked({HOW}MouseButtonEvent event, boolean twice) {{\n"))
ours("com/mojang/realmsclient/client/FileUpload",
     ("public class FileUpload {", "public class FileUpload implements AutoCloseable {"),
     ("	public void upload(Consumer<UploadResult> done) {\n		done.accept(new UploadResult.Builder().withErrorMessage(\"Not available\").build());\n	}\n",
      "	public java.util.concurrent.CompletableFuture<UploadResult> startUpload() {\n		return java.util.concurrent.CompletableFuture.completedFuture(new UploadResult(-1, \"Not available\"));\n	}\n\n	@Override\n	public void close() {\n	}\n"),
     ("import java.util.function.Consumer;\n", ""))
ours("com/mojang/realmsclient/client/FileDownload",
     ("	public long contentLength(String url) {\n		return 0L;\n", "	public static java.util.OptionalLong contentLength(String url) {\n		return java.util.OptionalLong.empty();\n"))
ours("eaglercraftonline/RealmHostScreen",
     ("		g.pose().pushPose();\n		g.pose().translate((float) cx, (float) y, 0.0F);\n		g.pose().scale(scale, scale, 1.0F);\n", "		g.pose().pushMatrix();\n		g.pose().translate((float) cx, (float) y);\n		g.pose().scale(scale, scale);\n"),
     ("		g.pose().popPose();\n", "		g.pose().popMatrix();\n"))
ours("eaglercraftonline/ChromiumTag",
     ("Style.EMPTY.withFont(FONT)", "Style.EMPTY.withFont(LOGO_FONT)"),
     ("	private static final Style LOGO = ", "	private static final net.minecraft.network.chat.FontDescription LOGO_FONT = new net.minecraft.network.chat.FontDescription.Resource(FONT);\n	private static final Style LOGO = "),
     ("""		if (click != null && (click.getAction() == ClickEvent.Action.SUGGEST_COMMAND || click.getAction() == ClickEvent.Action.RUN_COMMAND)) {
			String[] w = click.getValue().trim().split(" ");
""", """		String command = click instanceof ClickEvent.SuggestCommand c ? c.command() : click instanceof ClickEvent.RunCommand c ? c.command() : null;
		if (command != null) {
			String[] w = command.trim().split(" ");
"""),
     ("hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ENTITY)", "hover instanceof HoverEvent.ShowEntity s ? s.entity() : null"),
     ("e.id == null ? null : mc.getConnection().getPlayerInfo(e.id)", "e.uuid == null ? null : mc.getConnection().getPlayerInfo(e.uuid)"))
ours("eaglercraftonline/WorldCrashedScreen",
     ("		this.text.renderCentered(g, this.width / 2, 60);\n", "		this.text.visitLines(net.minecraft.client.gui.TextAlignment.CENTER, this.width / 2, 60, 9, g.textRenderer());\n"))
ours("eaglercraftonline/EaglercraftOnline", ("mc.getToasts()", "mc.getToastManager()"))
ours("eaglercraftonline/RealmGuard",
     ("		static final SavedData.Factory<Accounts> FACTORY = new SavedData.Factory<>(Accounts::new, Accounts::load, null);\n",
      "		static final net.minecraft.world.level.saveddata.SavedDataType<Accounts> TYPE = new net.minecraft.world.level.saveddata.SavedDataType<>(\n			\"eaglercraftonline_realm_accounts\", Accounts::new, CompoundTag.CODEC.xmap(Accounts::load, Accounts::save), net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE);\n"),
     ("static Accounts load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {", "static Accounts load(CompoundTag tag) {"),
     ("		@Override\n		public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {\n", "		CompoundTag save() {\n			CompoundTag tag = new CompoundTag();\n"),
     ('tag.getCompound("accounts")', 'tag.getCompoundOrEmpty("accounts")'), ("accounts.getAllKeys()", "accounts.keySet()"), ("accounts.getString(name)", 'accounts.getStringOr(name, "")'),
     ('tag.getList("banned", Tag.TAG_STRING)', 'tag.getListOrEmpty("banned")'), ("banned.getString(i)", 'banned.getStringOr(i, "")'),
     ('computeIfAbsent(Accounts.FACTORY, "eaglercraftonline_realm_accounts")', "computeIfAbsent(Accounts.TYPE)"))

P = "net/lax1dude/eaglercraft/v1_8/profile/"
for name in ("CustomSkin", "CustomCape"):
    ours(P + name, ("img.setPixelRGBA(", "img.setPixelABGR("), ("new DynamicTexture(img)", "new DynamicTexture(loc::toString, img)"))
ours(P + "EaglerProfile",
     ("new PlayerSkin(texture, null, cape, null, model.getPlayerModelType(), false)", "PlayerSkin.insecure(asset(texture), asset(cape), null, model.getPlayerModelType())"),
     ("	public static PlayerSkin getPlayerSkin() {\n", "	public static PlayerSkin getPlayerSkin() {\n"),
     ("	public static String getName() {\n", "	/** A texture the game has already, in the wrapping that skins have now. */\n	public static net.minecraft.core.ClientAsset.Texture asset(Identifier texture) {\n		return texture == null ? null : new net.minecraft.core.ClientAsset.ResourceTexture(texture, texture);\n	}\n\n	public static String getName() {\n"))
f = OURS / (P + "EaglerProfile.java")
s = f.read_text()
s = re.sub(r'\? profile\.getInt\(("\w+")\) : (\w+)\)', r"? profile.getIntOr(\1, \2) : \2)", s)
s = re.sub(r'\.getBoolean\(("\w+")\)', r".getBooleanOr(\1, false)", s)
s = re.sub(r'\.getString\(("\w+")\)', r'.getStringOr(\1, "")', s)
s = re.sub(r'\.getList\(("\w+"), 10\)', r".getListOrEmpty(\1)", s)
s = re.sub(r"\.getCompound\(i\)", ".getCompoundOrEmpty(i)", s)
s = re.sub(r'\.getByteArray\("data"\)', '.getByteArray("data").orElse(new byte[0])', s)
f.write_text(s.replace('skin.getByte("model")', 'skin.getByteOr("model", (byte) 0)'))
f = OURS / (P + "EaglerProfileScreen.java")
f.write_text(f.read_text().replace(", this.font).alignLeft());", ", this.font));"))
ours(P + "EaglerProfileScreen",
     ("new PlayerSkin(texture, null, null, null, model, false)", "PlayerSkin.insecure(EaglerProfile.asset(texture), null, null, model)"))
for name, field in (("EaglerProfileScreen", "skinDropdown"), ("EaglerCapeScreen", "capeDropdown")):
    ours(P + name,
         ("	public boolean mouseClicked(double mouseX, double mouseY, int button) {\n", f"	public boolean mouseClicked({HOW}MouseButtonEvent event, boolean twice) {{\n"),
         (field + ".mouseClicked(mouseX, mouseY, button)", field + ".mouseClicked(event, twice)"), ("if(button == 0) {", "if(event.button() == 0) {"),
         ("super.mouseClicked(mouseX, mouseY, button)", "super.mouseClicked(event, twice)"))
ours(P + "EaglerDropdownWidget",
     ("			graphics.pose().pushPose();\n			graphics.pose().translate(0.0F, 0.0F, 400.0F);\n", "			graphics.nextStratum();\n"), ("			graphics.pose().popPose();\n", ""),
     ("	public boolean mouseClicked(double mouseX, double mouseY, int button) {\n", f"	public boolean mouseClicked({HOW}MouseButtonEvent event, boolean twice) {{\n"),
     ("		if(button != 0) {\n", "		if(event.button() != 0) {\n"), ("		int mx = (int) mouseX;\n		int my = (int) mouseY;\n", "		int mx = (int) event.x();\n		int my = (int) event.y();\n"),
     ("	protected void onDrag(double mouseX, double mouseY, double dx, double dy) {\n", f"	protected void onDrag({HOW}MouseButtonEvent event, double dx, double dy) {{\n"), ("dragScrollbar((int) mouseY);", "dragScrollbar((int) event.y());"),
     ("	public void onRelease(double mouseX, double mouseY) {\n", f"	public void onRelease({HOW}MouseButtonEvent event) {{\n"))

ours("com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService",
     ("	public MinecraftSessionService createMinecraftSessionService() {\n", "	public static YggdrasilAuthenticationService createOffline(Proxy proxy) {\n		return new YggdrasilAuthenticationService(proxy);\n	}\n\n	public MinecraftSessionService createMinecraftSessionService() {\n"),
     ("""		return (names, callback) -> {
			// what a server without account checks does: the same made-up id for the same name every time
			for (String name : names) {
				callback.onProfileLookupSucceeded(new GameProfile(offlineId(name), name));
			}
		};
""", """		// what a server without account checks does: the same made-up id for the same name every time
		return new GameProfileRepository() {
			@Override
			public void findProfilesByNames(String[] names, com.mojang.authlib.ProfileLookupCallback callback) {
				for (String name : names) {
					callback.onProfileLookupSucceeded(name, offlineId(name));
				}
			}

			@Override
			public java.util.Optional<com.mojang.authlib.yggdrasil.response.NameAndId> findProfileByName(String name) {
				return java.util.Optional.of(new com.mojang.authlib.yggdrasil.response.NameAndId(offlineId(name), name));
			}
		};
"""),
     ("profile.getProperties()", "profile.properties()"))
ours("net/minecraft/server/packs/AssetMapPack",
     ("net.minecraft.server.packs.metadata.MetadataSectionSerializer", "net.minecraft.server.packs.metadata.MetadataSectionType"), ("getMetadataSection(MetadataSectionSerializer<T> serializer)", "getMetadataSection(MetadataSectionType<T> serializer)"),
     ("getMetadataFromStream(serializer, in)", "getMetadataFromStream(serializer, in, this.location())"))
ours("net/minecraft/network/syncher/EntityDataLayout", ("protocol 767", "protocol 774"))
ours("net/minecraft/client/main/WebMain",
     ("import com.mojang.blaze3d.vertex.BufferUploader;\n", ""), ("		BufferUploader.reset();\n", ""),
     ("			Bootstrap.bootStrap();\n", "			Bootstrap.bootStrap();\n			net.minecraft.client.ClientBootstrap.bootstrap();\n"),
     (", Optional.empty(), Optional.empty(), User.Type.LEGACY)", ", Optional.empty(), Optional.empty())"),
     ("new GameConfig.UserData(user, new PropertyMap(), new PropertyMap(), Proxy.NO_PROXY)", "new GameConfig.UserData(user, Proxy.NO_PROXY)"),
     ('.name(), "release", false, false)', '.name(), "release", false, false, false, false, false)'),
     ("new GameConfig.QuickPlayData(null, null, null, null)", "new GameConfig.QuickPlayData(null, new GameConfig.QuickPlayDisabled())"),
     ("			RenderSystem.beginInitialization();\n", ""), ("			RenderSystem.finishInitialization();\n", ""))
ours("net/minecraft/client/gui/components/TestView",
     ("				for (int i = 0; i < l.children().size(); i++) {\n					int top = l.getRowTop(i);\n					if (top + l.itemHeight < l.getY() || top > l.getBottom()) {\n						continue;\n					}\n					Object e = l.children().get(i);\n",
      "				for (AbstractSelectionList.Entry<?> e : l.children()) {\n					int top = e.getY();\n					if (top + e.getHeight() < l.getY() || top > l.getBottom()) {\n						continue;\n					}\n"),
     ("l.getRowWidth(), l.itemHeight, true)", "l.getRowWidth(), e.getHeight(), true)"),
     ("dimension().location()", "dimension().identifier()"), ("mc.player.getInventory().selected)", "mc.player.getInventory().getSelectedSlot())"),
     ("isControlledByLocalInstance()", "isLocalInstanceAuthoritative()"), ("mc.player.input.up + mc.player", "mc.player.input.keyPresses.forward() + mc.player"),
     ("net.minecraft.world.entity.vehicle.Boat boat", "net.minecraft.world.entity.vehicle.boat.AbstractBoat boat"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.1", "1.21.11"))

ours("net/minecraft/client/sounds/SoundEngineExecutor",
     ("	public void flush() {\n		this.shutdown = true;\n		this.dropAllTasks();\n		this.shutdown = false;\n	}\n",
      "	public void shutDown() {\n		this.shutdown = true;\n		this.dropAllTasks();\n	}\n\n	public void startUp() {\n		this.shutdown = false;\n	}\n"),
     ("	protected Runnable wrapRunnable(", "	public Runnable wrapRunnable("))

# the numbers of the entity values: scripts/dev/entity_layout.py 1.21.11
f = OURS / "net/minecraft/network/syncher/EntityDataLayout.java"
s = f.read_text()
a, b = s.index("		COUNTS.put("), s.rindex("		COUNTS.put(")
f.write_text(s[:a] + (ROOT / "versions/1.21.11/entity_layout.txt").read_text() + s[s.index("\n", b) + 1:])

# --- the world in its own thread: how far it is goes to the game's new loading screen
H = "net/lax1dude/eaglercraft/v1_8/minecraft/"
ours(H + "WorldHost",
     ('"made_in_1.21.1"', '"made_in_1.21.11"'),
     ("import net.minecraft.server.level.progress.ChunkProgressListener;\n", "import net.minecraft.resources.ResourceKey;\nimport net.minecraft.server.level.progress.ChunkLoadStatusView;\nimport net.minecraft.server.level.progress.LevelLoadListener;\nimport net.minecraft.world.level.Level;\n"),
     ("import net.minecraft.server.players.GameProfileCache;\n", ""), ("import net.minecraft.world.level.block.entity.SkullBlockEntity;\n", ""),
     ("Commands.CommandSelection.INTEGRATED, 2)", "Commands.CommandSelection.INTEGRATED, net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER)"),
     ("context.datapackDimensions().registryOrThrow(", "context.datapackDimensions().lookupOrThrow("),
     ("		GameProfileCache.setUsesAuthentication(false);\n", ""),
     ("""			IntegratedServer s = new IntegratedServer(thread, null, access, packs, stem, services, Progress::new);
			services.profileCache().setExecutor(s);
			SkullBlockEntity.setup(services, s);
			return s;
""", """			IntegratedServer s = new IntegratedServer(thread, null, access, packs, stem, services, progress);
			progress.land = s.createChunkLoadStatusView(RADIUS);
			return s;
"""),
     ("		server = MinecraftServer.spin(", "		progress = new Progress();\n		say(\"progress\\t\" + RADIUS);\n		server = MinecraftServer.spin("),
     ("			long now = System.currentTimeMillis();\n			if (now - lastAlive > 2000L", "			if (progress != null) {\n				progress.look();\n			}\n			long now = System.currentTimeMillis();\n			if (now - lastAlive > 2000L"))
f = OURS / (H + "WorldHost.java")
s = f.read_text()
a = s.index("	/** Tells the page how far the first chunks are, for the loading screen. */")
f.write_text(s[:a] + """	/** Chunks to each side in the picture of the loading screen, as in Minecraft.doWorldLoad. */
	private static final int RADIUS = 5 + net.minecraft.server.level.ChunkLevel.RADIUS_AROUND_FULL_CHUNK + 1;
	private static Progress progress;

	/** Tells the page how far the first chunks are, for the loading screen. */
	private static final class Progress implements LevelLoadListener {
		private ChunkLoadStatusView land;
		private final int[] said = new int[(RADIUS * 2 + 1) * (RADIUS * 2 + 1)];
		private long looked;
		private volatile boolean done;

		@Override
		public void start(LevelLoadListener.Stage stage, int all) {
			say("begin\\t" + stage + "\\t" + all);
		}

		@Override
		public void update(LevelLoadListener.Stage stage, int ready, int all) {
			say("step\\t" + stage + "\\t" + ready + "\\t" + all);
		}

		@Override
		public void finish(LevelLoadListener.Stage stage) {
			say("end\\t" + stage);
			if (stage == LevelLoadListener.Stage.LOAD_PLAYER_CHUNKS) {
				this.done = true;
			}
		}

		@Override
		public void updateFocus(ResourceKey<Level> dimension, ChunkPos p) {
			if (this.land != null) {
				this.land.moveTo(dimension, p);
			}
		}

		/** A few times a second: which chunks got further. */
		void look() {
			long now = System.currentTimeMillis();
			if (this.done || this.land == null || now - this.looked < 200L) {
				return;
			}
			this.looked = now;
			StringBuilder news = new StringBuilder("chunks");
			int side = RADIUS * 2 + 1;
			for (int i = 0; i < this.said.length; i++) {
				ChunkStatus status = this.land.get(i % side, i / side);
				int n = status == null ? 0 : BuiltInRegistries.CHUNK_STATUS.getId(status) + 1;
				if (n != this.said[i]) {
					this.said[i] = n;
					news.append('\\t').append(i).append('\\t').append(n);
				}
			}
			if (news.length() > 6) {
				say(news.toString());
			}
		}
	}
}
""")
ours(H + "WorldClient",
     ("import net.minecraft.server.level.progress.StoringChunkProgressListener;\n", "import net.minecraft.client.multiplayer.LevelLoadTracker;\nimport net.minecraft.resources.ResourceKey;\nimport net.minecraft.server.level.progress.ChunkLoadStatusView;\nimport net.minecraft.server.level.progress.LevelLoadListener;\nimport net.minecraft.world.level.Level;\nimport net.minecraft.world.level.chunk.status.ChunkStatus;\n"),
     ("	private static StoringChunkProgressListener progress;\n", "	private static LevelLoadTracker progress;\n	private static Land land;\n"),
     ("""	@Nullable
	public static StoringChunkProgressListener progress() {
		return progress;
	}
""", """	/** The land around the player while it's being made, as the world tells it. */
	private record Land(int radius, ChunkStatus[] all) implements ChunkLoadStatusView {
		@Override
		public void moveTo(ResourceKey<Level> dimension, ChunkPos p) {
		}

		@Nullable
		@Override
		public ChunkStatus get(int x, int z) {
			return this.all[z * (this.radius * 2 + 1) + x];
		}
	}
"""),
     ("	public static void start(String levelId) {\n", "	public static void start(String levelId, LevelLoadTracker tracker) {\n"),
     ("		stopped = false;\n		progress = null;\n", "		stopped = false;\n		progress = tracker;\n		land = null;\n"),
     ("mc.disconnect(screen);", "mc.disconnect(screen, false);"), ("mc.tell(", "mc.schedule("),
     ("getToasts()", "getToastManager()"),
     ("		ready = false;\n		link = null;\n		progress = null;\n	}\n", "		ready = false;\n		link = null;\n		progress = null;\n		land = null;\n	}\n"))
f = OURS / (H + "WorldClient.java")
s = f.read_text()
a, b = s.index('			case "progress" ->'), s.index('			case "ready" ->')
f.write_text(s[:a] + """			case "progress" -> {
				int radius = Integer.parseInt(a[1]);
				land = new Land(radius, new ChunkStatus[(radius * 2 + 1) * (radius * 2 + 1)]);
				progress.setServerChunkStatusView(land);
			}
			case "begin" -> progress.start(LevelLoadListener.Stage.valueOf(a[1]), Integer.parseInt(a[2]));
			case "step" -> progress.update(LevelLoadListener.Stage.valueOf(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
			case "end" -> progress.finish(LevelLoadListener.Stage.valueOf(a[1]));
			case "chunks" -> {
				for (int i = 1; land != null && i + 1 < a.length; i += 2) {
					int status = Integer.parseInt(a[i + 1]);
					land.all[Integer.parseInt(a[i])] = status == 0 ? null : BuiltInRegistries.CHUNK_STATUS.byId(status - 1);
				}
			}
""" + s[b:])

# --- small things in files that we compile again
def words(name, *changes):
    f = R / (name + ".java")
    s = f.read_text()
    for a, b in changes:
        if a not in s:
            FAILED.append(f"words {name}: {a!r} isn't there")
        s = s.replace(a, b)
    f.write_text(s)


words("net/minecraft/world/entity/Entity", ("import org.jetbrains.annotations.Contract;\n", ""), ('	@Contract("_,!null->!null;_,_->_")\n', ""),
      ("this.level().isClientSide && this.isControlledByLocalInstance()", "this.level().isClientSide() && this.isLocalInstanceAuthoritative()"))
words(MC, ("getLocalGameProfile().getId()", "getLocalGameProfile().id()"))
words(SERVER, ("WorldHost.owner().getId()", "WorldHost.owner().id()"))
words("net/minecraft/server/level/ServerChunkCache", ("dimension().location()", "dimension().identifier()"))
words("net/minecraft/client/gui/components/ChatComponent", ("(ChatScreen.ChatConstructor<Screen>)v1", "(ChatScreen.ChatConstructor<? extends ChatScreen>)v1"))
words("net/minecraft/util/Util", ("for (K v3 : (Enum[])v0.getEnumConstants())", "for (K v3 : v0.getEnumConstants())"))

# checksums of items in container clicks (since 1.21.5): Guava's own plain Java instead of a method handle (from chat G)
edit("net/minecraft/util/HashOps", ("new HashOps(Hashing.crc32c())", "new HashOps(com.google.common.hash.PlainCrc32c.INSTANCE)"), ("import com.google.common.hash.Hashing;\n", ""),
     ("Comparator.comparing(Pair::getFirst, HASH_COMPARATOR)", "Comparator.<Pair<HashCode, HashCode>, HashCode>comparing(Pair::getFirst, HASH_COMPARATOR)"))

# --- before a player joins, the world gets 7 x 7 chunks ready. 5 x 5 is enough to stand on and look around, as in 26.2 (B-1002)
f = R / "net/minecraft/server/network/config/PrepareSpawnTask.java"
s = f.read_text()
if len(re.findall(r", 3\)", s)) != 3:
    FAILED.append(f"PrepareSpawnTask: {len(re.findall(r', 3[)]', s))} places instead of 3")
f.write_text(re.sub(r", 3\)", ", 2)", s))

# --- the outline around a block: its new line width began at byte 19, and WebGL only takes decimals at a multiple of 4 (B-1003)
f = R / "com/mojang/blaze3d/vertex/DefaultVertexFormat.java"
s, n = re.subn(r'(\.add\("Normal", [\w.]+\))(\s*)(\.add\("LineWidth", [\w.]+\))(\s*\.padding\(\d\))?', r"\1\2.padding(1)\2\3", f.read_text())
if n != 1:
    FAILED.append(f"DefaultVertexFormat: {n} formats with a line width after a direction")
f.write_text(s)

# --- a sign's editor that is open already isn't opened again (B-075): closing the first one would send its empty text, and then the world takes no other
edit("net/minecraft/client/gui/screens/inventory/AbstractSignEditScreen",
     ("	@Override\n	public void removed() {\n",
      "	public boolean eoEdits(net.minecraft.core.BlockPos v0, boolean v1) {\n		return this.sign.getBlockPos().equals(v0) && this.isFrontText == v1;\n	}\n\n	@Override\n	public void removed() {\n"))
edit("net/minecraft/client/multiplayer/ClientPacketListener",
     ("		if (this.level.getBlockEntity(v1) instanceof SignBlockEntity v2) {\n			this.minecraft.player.openTextEdit(v2, v0.isFrontText());\n",
      "		if (this.minecraft.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen eoSign && eoSign.eoEdits(v1, v0.isFrontText())) {\n			return;\n		}\n		if (this.level.getBlockEntity(v1) instanceof SignBlockEntity v2) {\n			this.minecraft.player.openTextEdit(v2, v0.isFrontText());\n"))

# --- a server's own text with our logo in it: fonts have a wrapper since 1.21.9, and comparing the bare name never fits (B-1005)
f = OURS / "eaglercraftonline/ChromiumTag.java"
s = f.read_text()
if s.count("FONT.equals(style.getFont())") != 2:
    FAILED.append("ChromiumTag: fake logos")
f.write_text(s.replace("FONT.equals(style.getFont())", "LOGO_FONT.equals(style.getFont())"))

# --- a world that takes long to open says every minute which chunks aren't ready and what they wait for (B-1007)
def into(name, pattern, new, times=1):
    f = R / (name + ".java")
    s, n = re.subn(pattern, lambda m: m[0] + new, f.read_text())
    if n != times:
        FAILED.append(f"{name}: found {n} times: {pattern[:100]!r}")
    f.write_text(s)


LV = "net/minecraft/server/level/"
into(LV + "GenerationChunkHolder", r"public abstract class GenerationChunkHolder[^{]*\{\n", """	/** Null when nothing is open. One sign for each step: - not asked for, ? waits, + done, x given up. */
	@Nullable
	public String eoStuck() {
		StringBuilder steps = new StringBuilder();
		for (int i = 0; i < this.futures.length(); i++) {
			CompletableFuture<ChunkResult<ChunkAccess>> f = this.futures.get(i);
			steps.append(f == null ? '-' : !f.isDone() ? '?' : f.isCompletedExceptionally() ? '!' : f.join().isSuccess() ? '+' : 'x');
		}
		ChunkGenerationTask t = this.task.get();
		if (t == null && steps.indexOf("?") < 0) {
			return null;
		}
		return this.pos + " level " + this.getTicketLevel() + " queue " + this.getQueueLevel() + " allowed " + this.highestAllowedStatus + " started " + this.startedWork.get() + " on disk " + this.getPersistedStatus() + " " + steps + " " + (t == null ? "no task" : t.eoState());
	}

""")
into(LV + "ChunkGenerationTask", r"public class ChunkGenerationTask[^{]*\{\n", """	private int eoRuns;

	public String eoState() {
		int open = 0;
		for (CompletableFuture<ChunkResult<ChunkAccess>> f : this.scheduledLayer) {
			open += f.isDone() ? 0 : 1;
		}
		return "task for " + this.targetStatus + " at " + this.scheduledStatus + " waits for " + open + " of " + this.scheduledLayer.size() + ", ran " + this.eoRuns + " times" + (this.markedForCancellation ? ", given up" : "") + (this.needsGeneration ? ", generates" : "");
	}

""")
into(LV + "ChunkGenerationTask", r"runUntilWait\(\) \{\n", "		this.eoRuns++;\n")
into(MAP, r"public class ChunkMap[^{]*\{\n", """	{
		net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.onStuck(this::eoStuck);
	}

	public void eoStuck() {
		StringBuilder b = new StringBuilder();
		int open = 0;
		for (ChunkHolder v0 : this.updatingChunkMap.values()) {
			String s = v0.eoStuck();
			if (s != null && open++ < 60) {
				b.append("\\n").append(s);
			}
		}
		LOGGER.warn("{}: {} of {} chunks aren't ready. Making land {}. Light {}. Not started {}{}", this.level.dimension().identifier(), open, this.updatingChunkMap.size(), (this.worldgenTaskDispatcher.hasWork() ? "has work" : "has no work"), (this.lightTaskDispatcher.hasWork() ? "has work" : "has no work"), this.pendingGenerationTasks.size(), b);
	}

""".replace("identifier()", "identifier()" if (R / "net/minecraft/resources/Identifier.java").exists() else "location()"))  # 1.21.10 and older call it location
# the world stands still or runs in circles: where, and which chunks are open
ours("net/lax1dude/eaglercraft/v1_8/minecraft/GreenExecutor", ("""	private static Object lastWork;
""", """	private static Object lastWork;
	private static int workThen, saidStuck;
	private static long lastProgress;
	private static final List<Runnable> stuck = new ArrayList<>();

	/** Says more when the world stands still. One for each dimension. */
	public static void onStuck(Runnable report) {
		if (stuck.size() > 2) {
			stuck.remove(0);
		}
		stuck.add(report);
	}

	/** At most six times, and only when nearly nothing was done in 15 seconds. */
	private static void lookForStandstill(long now) {
		if (stuck.isEmpty()) {
			return; // not a world
		}
		if (lastProgress == 0L || Math.abs(workDone - workThen) > 40) {
			lastProgress = now;
			workThen = workDone;
		} else if (now - lastProgress > 15000L && saidStuck < 6) {
			saidStuck++;
			lastProgress = now;
			LOGGER.warn("The world stands still. The last piece of work: {}, busy {}", lastWork, busy, new Throwable("it is here"));
			for (Runnable r : new ArrayList<>(stuck)) {
				r.run();
			}
		}
	}
"""), ("""		if (now - lastTurn < 25L) {
			return;
		}
""", """		if (now - lastTurn < 25L) {
			return;
		}
		lookForStandstill(now);
"""), ("""		lastTurn = lastRest = EagRuntime.steadyTimeMillis();
		workDone = 0;
""", """		lastTurn = lastRest = EagRuntime.steadyTimeMillis();
		lookForStandstill(lastTurn);
"""))
into("net/minecraft/server/network/config/PrepareSpawnTask", r"public class PrepareSpawnTask[^{]*\{\n", "	private int eoWaited;\n")
into("net/minecraft/server/network/config/PrepareSpawnTask", r"if \(!this\.chunkLoadFuture\.isDone\(\)\) \{\n", """					if (++PrepareSpawnTask.this.eoWaited % 1200 == 0) {
						this.spawnLevel.getChunkSource().chunkMap.eoStuck();
					}

""")

# --- "@Nullable Outer.Inner" only means the same with the older annotation
for f in R.rglob("*.java"):
    old = R.parent.parent / "game/java" / f.relative_to(R)
    s = f.read_text()
    if "import org.jspecify.annotations.Nullable;" in s and old.exists() and s != old.read_text():
        f.write_text(re.sub(r"import org\.jspecify\.annotations\.Nullable;", "import javax.annotation.Nullable;", s))

# --- hats: players are drawn from a description of them
edit("net/minecraft/client/model/player/PlayerModel",
     ("	private final boolean slim;\n", "	private final boolean slim;\n	public final eaglercraftonline.Hats.Hat eoHat;\n"),
     ("		this.slim = v1;\n", "		this.slim = v1;\n		this.eoHat = eaglercraftonline.Hats.on(this.head);\n"),
     ("		this.hat.visible = v0.showHat;\n", "		this.hat.visible = v0.showHat;\n		eaglercraftonline.Hats.show(this, v0.skin.body().texturePath(), v0);\n"))
rename("eaglercraftonline/Hats", ("PlayerModel<?>", "PlayerModel"), ("net.minecraft.client.model.PlayerModel", "net.minecraft.client.model.player.PlayerModel"),
     ("LivingEntity who) {\n		ItemStack head = who.getItemBySlot(EquipmentSlot.HEAD);\n		model.eoHat.wear(head.isEmpty() || head.getItem() instanceof ArmorItem ? ChromiumLook.hat(skin) : \"\", !head.isEmpty());",
      "AvatarRenderState who) {\n		model.eoHat.wear(who.headItem.isEmpty() && who.wornHeadType == null ? ChromiumLook.hat(skin) : \"\", !who.headEquipment.isEmpty());"),
     ("import net.minecraft.world.entity.EquipmentSlot;\nimport net.minecraft.world.entity.LivingEntity;\nimport net.minecraft.world.item.ArmorItem;\nimport net.minecraft.world.item.ItemStack;\n", "import net.minecraft.client.renderer.entity.state.AvatarRenderState;\n"))
ours("eaglercraftonline/ChromiumLook",
     ("		return s.texture();", "		return s.body().texturePath();"), ("		return s.capeTexture();", "		return s.cape() == null ? null : s.cape().texturePath();"),
     ("new PlayerSkin(skin != null ? skin : given.texture(), null, cape != null ? cape : given.capeTexture(), cape != null ? null : given.elytraTexture(),",
      "new PlayerSkin(skin != null ? EaglerProfile.asset(skin) : given.body(), cape != null ? EaglerProfile.asset(cape) : given.cape(), cape != null ? null : given.elytra(),"),
     ("player.getName()", "player.name()"), ("player.getId()", "player.id()"), ("mc.getConnection().getLocalGameProfile().getId()", "mc.getConnection().getLocalGameProfile().id()"))

finish()
