#!/usr/bin/env python3
"""1.21: all edits of 1.20.6 (edits_1206.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_121.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
SERVER = "net/minecraft/client/server/IntegratedServer"
GAME = "net/minecraft/server/network/ServerGamePacketListenerImpl"
begin()


def prepare(name, old, new):
    """Gives a place its old shape, so a statement of edits_1204.py that works on text finds it."""
    f = R / (name + ".java")
    s = f.read_text()
    if s.count(old) != 1:
        FAILED.append(f"prepare {name}: found {s.count(old)} times: {old[:120]!r}")
    f.write_text(s.replace(old, new))


# --- Minecraft: other numbers of the locals, reports have a kind now
other("net/minecraft/client/renderer/CubeMap", "		for (int v9 = 0; v9 < 4", swap(("v9", "v8")))
other(MC, "		if (v10 < 260) {\n", swap(("v10", "v9")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n", swap(("		if (this.pause != v11) {", "		this.timer.updatePauseState(this.pause);")))
other(MC, "	public static void crash(@Nullable Minecraft v0, File v1, CrashReport v2) {\n", swap(("getFriendlyReport()", "getFriendlyReport(net.minecraft.ReportType.CRASH)")))

# --- links: openUrl(URL) is openUri(URI) now
other("net/minecraft/Util", "		public void openUrl(URL vw0) {\n", swap(("openUrl(URL vw0)", "openUri(URI vw0)")))
other("net/minecraft/FileUtil", 'v4.group("name")', swap(("v4.", "v3.")))
other("net/minecraft/FileUtil", 'v4.group("count")', swap(("v4.", "v3.")))

# --- the world runs in a worker, this.minecraft is null there. Every toast has to go through the page (B-615)
other(SERVER, "return this.minecraft.gameDirectory;", swap(("this.minecraft.gameDirectory;", "this.minecraft.gameDirectory.toPath();"), ("WorldHost.directory();", "WorldHost.directory().toPath();")))
other(SERVER, "			SystemToast.onLowDiskSpace(", swap(("SystemToast.onLowDiskSpace(this.minecraft);", "this.minecraft.execute(() -> SystemToast.onLowDiskSpace(this.minecraft));")))
other(SERVER, "		SystemToast.onChunkLoadFailure(", swap(("SystemToast.onChunkLoadFailure(this.minecraft, v0);", "this.minecraft.execute(() -> SystemToast.onChunkLoadFailure(this.minecraft, v2));"), ('"unread", v0', '"unread", v2')))
other(SERVER, "		SystemToast.onChunkSaveFailure(", swap(("SystemToast.onChunkSaveFailure(this.minecraft, v0);", "this.minecraft.execute(() -> SystemToast.onChunkSaveFailure(this.minecraft, v2));"), ('"unwritten", v0', '"unwritten", v2')))

# --- a finished chunk can be saved while something around it is still being made (see edits_1204.py). The holder is a new class since 1.21
other("net/minecraft/server/level/ChunkMap", "			ChunkAccess v1 = v0.getChunkToSave()", lambda o, n: (
    "		if (v0.wasAccessibleSinceLastSave() && v0.isReadyForSaving()) {\n",
    "		if (v0.wasAccessibleSinceLastSave() && (v0.isReadyForSaving() || v0.getFullChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).orElse(null) != null)) {\n"))

# --- animated textures: the sprite of a block model says that it is used (the light of the four corners has no copy here any more)
other("com/mojang/blaze3d/vertex/VertexConsumer", "		float[] v10 = ", lambda o, n: (
    "		int[] v10 = v1.getVertices();\n", "		v1.getSprite().eoUse();\n		int[] v10 = v1.getVertices();\n"))

# --- screens
skip('edit("net/minecraft/client/gui/screens/OptionsScreen"', 'edit("net/minecraft/client/gui/screens/OnlineOptionsScreen"', 'other(SCREENS + "OptionsScreen"')  # they moved to options/
other(SCREENS + "packs/PackSelectionScreen", "			Button.builder(OPEN_PACK_FOLDER_TITLE,", swap(("openUri(this.packDir.toUri())", "openPath(this.packDir)")))
other("net/minecraft/client/Options", "		OptionInstance.UnitDouble.INSTANCE,\n		0.5,\n		v0x -> {}\n", lambda o, n: (
    "		new OptionInstance.IntRange(0, 10),\n		5,\n		v0x -> {}\n", "		new OptionInstance.IntRange(0, 10),\n		0,\n		v0x -> {}\n"))  # the blur is 0 to 10 now
prepare(SCREENS + "PauseScreen", """		ServerLinks v2 = this.minecraft.player.connection.serverLinks();
		if (v2.isEmpty()) {
			addFeedbackButtons(this, v1);
		} else {
			v1.addChild(this.openScreenButton(FEEDBACK_SUBSCREEN, () -> new PauseScreen.FeedbackSubScreen(this)));
			v1.addChild(this.openScreenButton(SERVER_LINKS, () -> new ServerLinksScreen(this, v2)));
		}
""", "		v1.addChild(\n			this.openLinkButton(\n				SEND_FEEDBACK\n")

# --- a connection ends with details now
prepare(GAME, "	public void onDisconnect(DisconnectionDetails v0) {\n", "	public void onDisconnect(Component v0) {\n")

other("net/minecraft/client/renderer/chunk/SectionRenderDispatcher", "		public boolean resortTransparency(", swap(
    ("			Vec3 from = SectionRenderDispatcher.this.getCameraPosition();\n", ""),
    ("SectionRenderDispatcher.RenderSection.RebuildTask.CompileResults r = task.compile((float)from.x, (float)from.y, (float)from.z, pack);", "SectionCompiler.Results r = SectionRenderDispatcher.this.sectionCompiler.compile(SectionPos.of(this.origin), task.region, this.createVertexSorting(), pack);"),
    ("BufferBuilder.RenderedBuffer b = ", "com.mojang.blaze3d.vertex.MeshData b = "), ("					b.release();\n", "					b.close();\n")))
# --- client mods: other numbers of the locals, and fewer kinds of glint
MODS = "eaglercraftonline.mods.Mods."
VIEWER = "net/minecraft/client/renderer/GameRenderer"
other(SCREENS + "PauseScreen", "		Component v2 = this.minecraft.isLocalServer() ? RETURN_TO_MENU", swap(("Component v2 =", "Component v3 =")))
other(VIEWER, "			float v4 = (v3 + v2) / 40.0F;\n", swap(("float v4 =", "float v3 ="), ("(v3 + v2", "(v2 + v1")))
other(VIEWER, "			float v12 = 50.0F + 175.0F * Mth.sin(v8);\n", swap(("float v12 =", "float v11 ="), ("Mth.sin(v8)", "Mth.sin(v7)")))
other(VIEWER, "				this.minecraft.gui.render(v10, v3);\n", swap(("gui.render(v10, v3)", "gui.render(v8, v0)")))
other(VIEWER, "				if (!this.minecraft.options.hideGui) {\n					this.renderItemActivation", swap(("draw(v10)", "draw(v8)")) )
other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v54 = v23.getBuffer(", swap(("v54 = v23.", "v53 = v22.")))
FOIL = "net/minecraft/client/renderer/entity/ItemRenderer"
other(FOIL, "		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.armorGlint()", lambda o, n: ("		return v2 ? VertexMultiConsumer.create(v0.getBuffer(RenderType.armorEntityGlint()", f"		return v2 && !{MODS}GLINT.none(true) ? VertexMultiConsumer.create(v0.getBuffer(RenderType.armorEntityGlint()"))
other(FOIL, "		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glintDirect()", swap(("RenderType.glintDirect()", "RenderType.glint()")))
other("net/minecraft/client/renderer/ItemInHandRenderer", "							this.applyEatTransform(v7, v1, v11, v5);", swap(("applyEatTransform(v7, v1, v11, v5)", "applyEatTransform(v7, v1, v11, v5, v0)")))
other("net/minecraft/client/model/HumanoidModel", "	@Override\n	protected Iterable<ModelPart> headParts() {\n", swap(("float v4, float v5, float v6, float v7) {", "int v4) {"), ("v3, v4, v5, v6, v7);", "v3, v4);")))
base("1.20.6")

prepare(GAME, "	public void onDisconnect(Component v0) {\n", "	public void onDisconnect(DisconnectionDetails v0) {\n")
# no buttons to Mojang's pages, but a server's own links stay (new in 1.21)
edit(SCREENS + "PauseScreen", ("		v1.addChild(this.openScreenButton(OPTIONS,", """		ServerLinks v2 = this.minecraft.player.connection.serverLinks();
		if (!v2.isEmpty()) {
			v1.addChild(Button.builder(SERVER_LINKS, v0x -> this.minecraft.setScreen(new ServerLinksScreen(this, v2))).width(204).build(), 2);
		}

		v1.addChild(this.openScreenButton(OPTIONS,"""))
edit(SCREENS + "options/OptionsScreen", ("""		Button v4 = v3.addChild(this.openScreenButton(TELEMETRY, () -> new TelemetryInfoScreen(this, this.options)));
		if (!this.minecraft.allowsTelemetry()) {
			v4.active = false;
			v4.setTooltip(TELEMETRY_DISABLED_TOOLTIP);
		}

""", ""))
edit(SCREENS + "options/OnlineOptionsScreen", ("		v2.add(v0.realmsNotifications());\n", ""))

# --- B-805: the player's file is written when they leave and by the save that runs at that moment. Two at once lose one of them
edit("net/minecraft/Util", ("	public static boolean safeReplaceOrMoveFile(", "	public static synchronized boolean safeReplaceOrMoveFile("))

# --- "Your world is saved": only when the save that was asked for is done, not an automatic one that was already running (B-1004, from chat H)
edit("net/minecraft/world/level/chunk/storage/IOWorker",
     ("		CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).thenRun(" + HOSTED + "WorldHost::kept);\n",
      "		int number = " + HOSTED + "WorldHost.keep();\n		CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).thenRun(() -> " + HOSTED + "WorldHost.kept(number));\n"))

# --- B-806: water, ice and glass are sorted again when the player moves. Such a list can arrive after its land was rebuilt: it is for the old
# land then. Java draws nonsense for a moment, WebGL refuses to draw it at all and the water is gone. The new land brought its own list
edit("com/mojang/blaze3d/vertex/VertexBuffer", ("""				RenderSystem.assertOnRenderThread();
				GlStateManager._glBindBuffer(34963, this.indexBufferId);
				RenderSystem.glBufferData(34963, v0.byteBuffer(), this.usage.id);
				this.sequentialIndices = null;
""", """				RenderSystem.assertOnRenderThread();
				if (this.indexType == null || v0.byteBuffer().remaining() != this.indexCount * this.indexType.bytes) {
					break label40;
				}

				GlStateManager._glBindBuffer(34963, this.indexBufferId);
				RenderSystem.glBufferData(34963, v0.byteBuffer(), this.usage.id);
				this.sequentialIndices = null;
"""))

# --- B-804: the world only let the others work when it had nothing to do itself. When its work waits for one of them, and
# it keeps asking, nobody else gets a turn: no messages, no land, until the next save. Now they get one every 25 ms.
LOOP = "net/minecraft/util/thread/BlockableEventLoop"
edit(LOOP, ("""			while (!v0.getAsBoolean()) {
				if (!this.pollTask()) {
					this.waitForTasks();
				}
""", """			net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.breathe();
			while (!v0.getAsBoolean()) {
				if (!this.pollTask()) {
					this.waitForTasks();
				} else {
					net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.breathe();
				}
"""), ("""	protected void doRunTask(R v0) {
		try {
""", """	protected void doRunTask(R v0) {
		net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.working(v0);
		try {
"""))
edit("net/minecraft/server/level/ServerChunkCache", ("""			return false;
		} else {
			this.clearCache();
			return true;
""", """			return false;
		} else {
			net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.working(v0 ? "tickets" : "map of chunks");
			this.clearCache();
			return true;
"""))

# --- our own files
ours("eaglercraftonline/RealmsScreen", ('new ResourceLocation("eaglercraftonline", ', 'ResourceLocation.fromNamespaceAndPath("eaglercraftonline", '))
ours("eaglercraftonline/ChromiumTag", ('new ResourceLocation("chromium_logo")', 'ResourceLocation.withDefaultNamespace("chromium_logo")'))
ours("eaglercraftonline/voice/Flat", ('new ResourceLocation("textures', 'ResourceLocation.withDefaultNamespace("textures'))
ours("net/lax1dude/eaglercraft/v1_8/profile/CustomSkin", ("new ResourceLocation(", "ResourceLocation.parse("))
ours("net/lax1dude/eaglercraft/v1_8/profile/CustomCape", ("new ResourceLocation(", "ResourceLocation.parse("))
ours("net/lax1dude/eaglercraft/v1_8/profile/DefaultSkins", ("new ResourceLocation(", "ResourceLocation.withDefaultNamespace("))
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerCapedSkinWidget", ("OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);", "OverlayTexture.NO_OVERLAY);"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ("report.getFriendlyReport()", "report.getFriendlyReport(net.minecraft.ReportType.CRASH)"), ('"made_in_1.20.6"', '"made_in_1.21"'))
ours("net/minecraft/client/main/WebMain", ("		RenderSystem.initGameThread(false);\n", ""))
ours("net/minecraft/network/syncher/EntityDataLayout", ("protocol 766", "protocol 767"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20.6", "1.21"))

ours("net/lax1dude/eaglercraft/v1_8/minecraft/GreenExecutor", ("""	/** Somebody waits for a task of ours""", """	private static long lastTurn, lastRest, saidBusy;
	private static int workDone;
	private static Object lastWork;

	/** For the log: what a thread that never rests is doing. */
	public static void working(Object what) {
		workDone++;
		lastWork = what;
	}

	/** Called between two pieces of work: the others get a turn at least every 25 ms, however much there is to do (B-804). */
	public static void breathe() {
		long now = EagRuntime.steadyTimeMillis();
		if (now - lastTurn < 25L) {
			return;
		}
		if (lastRest != 0L && now - lastRest > 3000L && now - saidBusy > 10000L) {
			saidBusy = now;
			LOGGER.info("No rest for {} ms, {} pieces of work, the last one: {} {}, busy {}", now - lastRest, workDone,
				lastWork == null ? "" : lastWork.getClass().getName(), lastWork, busy);
		}
		turn();
		round++;
		turns++;
		lastTurn = EagRuntime.steadyTimeMillis();
	}

	/** Somebody waits for a task of ours"""), ("""	public static void waitForTasks(BooleanSupplier news) {
""", """	public static void waitForTasks(BooleanSupplier news) {
		lastTurn = lastRest = EagRuntime.steadyTimeMillis();
		workDone = 0;
"""))

ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",
     ("	/** Everything up to the last save is in the browser's storage now. */\n	public static void kept() {\n",
      "	private static int saves, wanted;\n\n	/** A save begins. Its number comes back with kept(). */\n	public static int keep() {\n		return ++saves;\n	}\n\n"
      "	/** Everything up to this save is in the browser's storage now. */\n	public static void kept(int number) {\n"),
     ("		if (askedToSave) {\n", "		if (askedToSave && number >= wanted) {\n"),
     ("						askedToSave = true;\n", "						wanted = saves + 1; // one that runs already doesn't have the last blocks\n						askedToSave = true;\n"))

# a color is one number, and points are put together in other words
ours("eaglercraftonline/emotes/Shape", ("b.vertex(at, X[i] + OX[i] * out, Y[i] + OY[i] * out, 0.0F).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, a).endVertex();", "b.addVertex(at, X[i] + OX[i] * out, Y[i] + OY[i] * out, 0.0F).setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, a);"))
rename("eaglercraftonline/mods/game/Hitboxes", ("v.vertex(", "v.addVertex("), (".color(", ".setColor("), (".normal(p.last(), x, y, z).endVertex();", ".setNormal(p.last(), x, y, z);"))
ours("eaglercraftonline/emotes/Dancer",
     ("	private static int light, overlay;\n	private static float red, green, blue, alpha;\n", "	private static int light, overlay, color;\n"),
     ("int lit, int over, float r, float g, float b, float a) {", "int lit, int over, int argb) {"),
     ("		red = r;\n		green = g;\n		blue = b;\n		alpha = a;\n", "		color = argb;\n"),
     ("r.render(pose, to, light, overlay, red, green, blue, alpha);", "r.render(pose, to, light, overlay, color);"),
     ("to.vertex(P.x, P.y, P.z, red, green, blue, alpha, U[i]", "to.addVertex(P.x, P.y, P.z, color, U[i]"))
ours("eaglercraftonline/emotes/Picture", ("OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);", "OverlayTexture.NO_OVERLAY);"))
rename("eaglercraftonline/mods/Game", ("new ResourceLocation(", "ResourceLocation.withDefaultNamespace("))

finish()
