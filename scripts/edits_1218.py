#!/usr/bin/env python3
"""1.21.8: all edits of 1.21.1 (edits_1211.py), except where the game is different. Those are here.

This is the first one here with Mojang's new renderer (GpuDevice, since 1.21.5). Ours for WebGL2 is overlay/net/lax1dude/eaglercraft/v1_8/gpu.

Usage: python3 -I scripts/edits_1218.py <working copy>/java
"""
import ast, re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
begin()


def prepare(name, old, new):
    """Gives a place its old shape, so a statement of edits_1204.py that works on text finds it."""
    f = R / (name + ".java")
    s = f.read_text()
    if s.count(old) != 1:
        FAILED.append(f"prepare {name}: found {s.count(old)} times: {old[:120]!r}")
    f.write_text(s.replace(old, new))


other("net/minecraft/client/renderer/CubeMap", "		for (int v8 = 0; v8 < 4", None)
other("net/minecraft/util/thread/BlockableEventLoop", "	protected void doRunTask(R v0) {\n", swap(("		try {\n", '		try (Zone v1 = TracyClient.beginZone("Task", SharedConstants.IS_RUNNING_IN_IDE)) {\n')))

# --- threads: an executor has a wrapper for Mojang's profiler now
for kind in ("makeExecutor(String v0)", "makeIoExecutor(String v0, boolean v1)"):
    other("net/minecraft/Util", f"	private static ExecutorService {kind} {{\n", swap(
        ("private static ExecutorService make", "private static TracingExecutor make"), ("GreenExecutor(v0, 4);", "GreenExecutor(v0, 4));"), ("return new net.lax", "return new TracingExecutor(new net.lax")))
other("net/minecraft/server/packs/VanillaPackResourcesBuilder", "		return new VanillaPackResources(v0, this.metadata,", swap(
    ("return new VanillaPackResources(v0, this.metadata,", "return new VanillaPackResources(\n			v0,\n			this.metadata,")))

# --- things that ask the computer about itself
prepare("com/mojang/blaze3d/platform/GLX", """			try {
				CentralProcessor v0 = new SystemInfo().getHardware().getProcessor();
				cpuInfo = String.format(Locale.ROOT, "%dx %s", v0.getLogicalProcessorCount(), v0.getProcessorIdentifier().getName()).replaceAll("\\\\s+", " ");
			} catch (Throwable var1) {
			}
""", "		try {\n			CentralProcessor\n		GlDebug.enableDebugCallback(\n")

# --- JSON in commands: the game has its own reader for it now
skip('f = R / "net/minecraft/commands/ParserUtils.java"', 'edit("net/minecraft/commands/ParserUtils"')

# --- Minecraft
other(MC, "		if (v9 < 260) {\n", swap(("v9", "v10")))
other(MC, "		this.window.updateDisplay();\n", swap(("this.window.updateDisplay();", "this.window.updateDisplay(this.tracyFrameCapture);")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n", swap(("this.timer.updatePauseState(this.pause);", "if (!v11 && this.pause) {")))
other(MC, "		RenderSystem.clear(16640, ON_OSX);\n", None)  # only the game's own target is wiped now, never the page (B-208)

# --- the player waits for the ground
other("net/minecraft/client/player/LocalPlayer", "		if (this.level().hasChunkAt(", lambda o, n: (
    "		if (this.hasClientLoaded()) {\n			this.dropSpamThrottler.tick();\n			super.tick();",
    "		if (this.hasClientLoaded()\n			&& (this.level().getChunkSource().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)\n"
    "				|| this.getAbilities().flying || this.isFallFlying() || this.isSpectator() || this.isPassenger())) {\n			this.dropSpamThrottler.tick();\n			super.tick();"))

# --- our Realms, the tag
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v20", swap(("		this.broadcast", "			this.broadcast"), ("v20", "v22"), ("		eaglercraftonline", "			eaglercraftonline")))
other("net/minecraft/client/renderer/entity/EntityRenderer", "			this.renderNameTag(v0, v0.getDisplayName()", lambda o, n: (  # drawn from a copy of what it needs since 1.21.2
    "			v1.nameTag = this.getNameTag(v0);\n",
    "			v1.nameTag = this.getNameTag(v0);\n			if (v1.nameTag != null && v0 instanceof net.minecraft.world.entity.player.Player p) {\n"
    "				v1.nameTag = eaglercraftonline.ChromiumTag.name(p.getGameProfile().getName(), v1.nameTag);\n			}\n"))

# --- pause menu: a server's own links and dialogs stay
skip('prepare(SCREENS + "PauseScreen"')
prepare(SCREENS + "PauseScreen", """		if (v2.isEmpty()) {
			addFeedbackButtons(this, v1);
		} else {
			this.addFeedbackSubscreenAndCustomDialogButtons(this.minecraft, (Holder<Dialog>)v2.get(), v1);
		}
""", "		v1.addChild(\n			this.openLinkButton(\n				SEND_FEEDBACK\n")
other(SCREENS + "PauseScreen", "		v1.addChild(this.openScreenButton(OPTIONS,", lambda o, n: (o, """		if (v2.isPresent()) {
			Holder<Dialog> v3 = (Holder<Dialog>)v2.get();
			v1.addChild(Button.builder(v3.value().common().computeExternalTitle(), v1x -> this.minecraft.player.connection.showDialog(v3, this)).width(204).build(), 2);
		}

""" + o))

# --- screens
other(SCREENS + "TitleScreen", "			if (Minecraft.checkModStatus()", lambda o, n: (
    "		if (Minecraft.checkModStatus().shouldReportAsModified()) {\n			v6 = v6 + I18n.get(\"menu.modded\");\n		}\n",
    """		v6 = eaglercraftonline.EaglercraftOnlineBuild.versionLine();
		if (this.font.width(v6) + this.font.width(COPYRIGHT_TEXT) + 10 > this.width) { // a small window: both lines have to fit next to each other
			v6 = v6.replace("Minecraft ", "");
		}

		v0.drawCenteredString(this.font, "Current Account: " + this.minecraft.getUser().getName(), this.width / 2, this.height / 4 + 48 + 72 + 12 + 24, ARGB.color(v4, 0xB070C0));
"""))
other(SCREENS + "TitleScreen", "			v7 = eaglercraftonline", None)
other(SCREENS + "multiplayer/JoinMultiplayerScreen", "v0.drawCenteredString(this.font, this.title,", swap(("16777215", "-1")))
other(SCREENS + "Screen", "		this.renderBlurredBackground(v3);", swap(("renderBlurredBackground(v3)", "renderBlurredBackground(v0)")))

# --- the graphics card: pictures are read back in another way now, and the workaround for old drivers is gone
other("com/mojang/blaze3d/platform/NativeImage", "		GlStateManager._getTexImage(", None)
skip('edit("com/mojang/blaze3d/platform/GlStateManager"')

# --- animated textures
other("net/minecraft/client/renderer/texture/TextureAtlasSprite", "				v0.tickAndUpload(", swap(("TextureAtlasSprite.this.y);", "TextureAtlasSprite.this.y, vw0);")))
other("net/minecraft/client/renderer/texture/SpriteContents", "				if (vw3 != vw4) {", swap(("vw3 != vw4", "vw4 != vw5")))
other("com/mojang/blaze3d/vertex/VertexConsumer", "		int[] v10 = v1.getVertices();\n", swap(("getVertices()", "vertices()"), ("getSprite()", "sprite()")))

# --- skins of others are loaded somewhere else, see below
skip('edit("net/minecraft/client/renderer/texture/HttpTexture"')

# --- the world
other("net/minecraft/world/level/chunk/ChunkGeneratorStructureState", "						},\n						Util.backgroundExecutor()\n", swap(("Util.backgroundExecutor()\n", "Util.backgroundExecutor().forName(\"structureRings\")\n")))
other("net/minecraft/server/level/ChunkMap", "			this.visibleChunkMap.values().forEach(", lambda o, n: (
    "			for (ChunkHolder v4 : this.visibleChunkMap.values()) {\n				this.saveChunkIfNeeded(v4, v3);\n",
    "			// what the players are building first: a browser can be closed before all of it is written\n			java.util.List<ChunkHolder> eoAll = new java.util.ArrayList<>(this.visibleChunkMap.values());\n"
    "			eoAll.sort(java.util.Comparator.comparingInt(this::eoFromPlayers));\n\n			for (ChunkHolder v4 : eoAll) {\n				this.saveChunkIfNeeded(v4, v3);\n"))
other("net/minecraft/server/level/ChunkMap", "|| this.toDrop.size() > 2000)", None)  # chunks to unload don't pile up any more

# whoever joins waits for the land and the mobs around them. The game only works on land while its tick isn't late, and here nothing else says
# that it must: in Java a joining player is a task, here the packet is read by the world itself. A late world waited forever (B-902)
WAIT = ("		this.server.managedBlock(() -> {\n			this.entityManager.processPendingLoads();\n",
        "		this.server.managedBlock(() -> {\n			this.chunkSource.pollTask();\n			this.entityManager.processPendingLoads();\n")

other("net/minecraft/world/entity/Entity", "	public void move(MoverType v0, Vec3 v1) {", swap(("isControlledByLocalInstance()", "isLocalInstanceAuthoritative()")))

skip('edit("com/mojang/blaze3d/vertex/VertexBuffer"')  # land and its sorted water belong together since 1.21.5 (B-806)

other("net/minecraft/client/renderer/entity/player/PlayerRenderer", "	private void setModelProperties(AbstractClientPlayer v0) {", None)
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
				MeshData b = r.renderedLayers.get(eaglercraftonline.Terrain.layer(i));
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
other(VIEW, "		this.minecraft.getProfiler().push(\"populate_sections", lambda o, n: ("		v1.push(\"populate_sections_to_compile\");\n", """		if (eaglercraftonline.Terrain.frame(this.visibleSections, v0.getPosition())) {
			this.sectionRenderDispatcher.uploadAllPendingUploads();
			this.scheduleTranslucentSectionResort(v0.getPosition());
			return;
		}

		v1.push("populate_sections_to_compile");
"""))
# all places of the regions go to the card at once, before drawing begins
other(VIEW, "		while (v15 ? v16.hasNext()", lambda o, n: ("	private ChunkSectionsToRender prepareChunkRenders(Matrix4fc v0, double v1, double v2, double v3) {\n",
      "	private ChunkSectionsToRender prepareChunkRenders(Matrix4fc v0, double v1, double v2, double v3) {\n		if (eaglercraftonline.Terrain.ready()) {\n			return new ChunkSectionsToRender(new EnumMap<>(ChunkSectionLayer.class), 0, eaglercraftonline.Terrain.places(v0, v1, v2, v3));\n		}\n\n"))
# the thread builds another way there too: models are made of parts now
skip('edit("net/minecraft/client/resources/model/WeightedBakedModel"', 'edit("net/minecraft/client/resources/model/MultiPartBakedModel"')

# --- voice chat. G is the game's own key for quick actions since 1.21.6, so push to talk begins without one
other("net/minecraft/client/Options", "			this.keyAdvancements\n", swap(("this.keyAdvancements", "this.keyQuickActions")))
other("net/minecraft/client/Options", "	public final KeyMapping[] keyMappings =", lambda o, n: (o, n.replace("\"Push to Talk\", 71,", "\"Push to Talk\", InputConstants.UNKNOWN.getValue(),")))
other("net/minecraft/client/gui/Gui", "			.add(this::renderChat)\n", lambda o, n: ("				this.renderChat(v0, v1);\n", "				eaglercraftonline.Room.draw(v0);\n				this.renderChat(v0, v1);\n"))
# --- client mods and emotes. Players are drawn from descriptions as in 1.21.4, so that is taken from there
TEXT = script("1.21.4").read_text()
STATEMENTS = [ast.get_source_segment(TEXT, n) for n in ast.parse(TEXT).body]


def like_1214(first, last, *but):
    """Runs the statements of edits_1214.py from one to another, but not those that begin like this."""
    a = [i for i, s in enumerate(STATEMENTS) if s.startswith(first)]
    b = [i for i, s in enumerate(STATEMENTS) if s.startswith(last)]
    if len(a) != 1 or len(b) != 1 or b[0] < a[0]:
        sys.exit(f"not once in edits_1214.py any more: {first!r} {last!r}")
    for s in STATEMENTS[a[0]:b[0] + 1]:
        if not s.startswith(but):
            exec(compile(s, "edits_1214.py", "exec"), globals())


like_1214("MODS, EMOTES =", 'other(LAYERS + "StuckInBodyLayer", "				v0.translate(')
other(GUI, "					v0.blitSprite(CROSSHAIR_SPRITE,", lambda o, n: (
    "					v0.blitSprite(RenderPipelines.CROSSHAIR, CROSSHAIR_SPRITE, (v0.guiWidth() - 15) / 2, (v0.guiHeight() - 15) / 2, 15, 15);\n", f"""					v0.pose().pushMatrix();
					v0.pose().translate((float){MODS}CENTERED.x(), (float){MODS}CENTERED.y());
					if ({MODS}CROSSHAIR.now()) {{
						{MODS}CROSSHAIR.draw(v0, (v0.guiWidth() - 15) / 2 + 7, (v0.guiHeight() - 15) / 2 + 7);
					}} else {{
						v0.blitSprite(RenderPipelines.CROSSHAIR, CROSSHAIR_SPRITE, (v0.guiWidth() - 15) / 2, (v0.guiHeight() - 15) / 2, 15, 15);
					}}

					v0.pose().popMatrix();
"""))
other(GUI, "			.add(this::renderEffects)\n", lambda o, n: ("				this.renderEffects(v0, v1);\n", f"				this.renderEffects(v0, v1);\n				{MODS}draw(v0, v0.guiWidth(), v0.guiHeight());\n"))
MOUSE, TOTEM = "net/minecraft/client/MouseHandler", "net/minecraft/client/renderer/ScreenEffectRenderer"
other(MOUSE, "				this.activeButton = v5;\n", swap(("this.activeButton = v5;", "this.activeButton = v1;"), ("click(v5)", "click(v6)")))
other(MOUSE, "			int v5 = v1;\n			if (v4) {\n", swap(("int v5 = v1", "int v6 = v1"), ("			if (v4) {", "			if (v5) {"), ("if (v4 && ", "if (v5 && "), ("click(v5)", "click(v6)")))
other(SCREENS + "PauseScreen", "		Component v3 = this.minecraft.isLocalServer()", lambda o, n: ("		this.disconnectButton = v1.addChild(\n", n[:n.index("		Component v3 =")] + "		this.disconnectButton = v1.addChild(\n"))
# the totem flies in another class, in the world's own space
other(VIEWER, "this.itemActivationTicks--;\n", None)
other(VIEWER, "			float v3 = (v2 + v1) / 40.0F;\n", None)
other(VIEWER, "			float v11 = 50.0F + 175.0F * Mth.sin(v7);\n", None)
other(VIEWER, "				this.minecraft.gui.render(v8, v0);\n", lambda o, n: (o, f"				if ({EMOTES}EmoteWheel.isOpen()) {{\n					{EMOTES}EmoteWheel.draw(v8);\n				}} else {{\n					this.minecraft.gui.render(v8, v0);\n				}}\n\n"))
other(VIEWER, "				if (!this.minecraft.options.hideGui) {\n					this.renderItemActivation", None)
DRAWS = ENTITY + "EntityRenderDispatcher"
other(DRAWS, "			if (this.renderHitBoxes && !v0.isInvisible()", lambda o, n: ("			if (v0.hitboxesRenderState != null) {\n",
    f"			boolean boxed = v0.eoOf != null && this.shouldRenderShadow && ({MODS}HITBOXES.draw(v0.eoOf, v4, v5, v0.eoTick) || {MODS}ELYTRA_HITBOX.draw(v0.eoOf, v4, v5, v0.eoTick));\n			if (!boxed && v0.hitboxesRenderState != null) {{\n"))
other(FOIL, "		if (v3) {\n			return Minecraft.useShaderTransparency()", swap(("return Minecraft.useShaderTransparency()", "return useTransparentGlint(v1)")))
SHARD = "net/minecraft/client/renderer/RenderStateShard"
def shines(big):
    return lambda o, n: (o.replace("() -> RenderSystem.resetTextureMatrix()", "RenderSystem::resetTextureMatrix").replace(*big), n.replace(*big))


other(SHARD, '		"glint_texturing", ', shines(("8.0F", "8.0F")))
other(SHARD, '		"entity_glint_texturing", ', shines(("0.16F", "0.5F")))
other("net/minecraft/client/player/LocalPlayer", "v6 && this.minecraft.options.keySprint", lambda o, n: ("if (this.input.keyPresses.sprint()) {", f"if (this.input.keyPresses.sprint() || {MODS}SPRINT.isOn()) {{"))
other(SCREENS + "TitleScreen", "	@Override\n	public boolean keyPressed(int key,", swap(("		v0.flush();\n", "")))
skip('edit("net/minecraft/client/gui/GuiGraphics"')
base("1.21.1")
like_1214('edit("net/minecraft/client/model/Model"', 'ours("eaglercraftonline/emotes/Dancer",',
     'ours("eaglercraftonline/mods/Flat"', 'ours("eaglercraftonline/emotes/Shape"')
edit("net/minecraft/client/gui/GuiGraphics", ("	private final GuiRenderState guiRenderState;\n", "	public final GuiRenderState guiRenderState;\n"))
edit(VIEWER, ("				new GuiSkinRenderer(v3),\n", f"				new GuiSkinRenderer(v3),\n				{EMOTES}Picture.painter(v3),\n"))
edit(TOTEM, ("			this.itemActivationTicks--;\n", f"			this.itemActivationTicks = Math.max(0, this.itemActivationTicks - {MODS}TOTEM_POP.step());\n"),
     ("			float v3 = (v2 + v1) / 40.0F;\n", f"			float v3 = Math.min(1.0F, (v2 + v1 * {MODS}TOTEM_POP.step()) / 40.0F);\n"),
     ("			float v11 = 0.8F;\n			v0.scale(0.8F, 0.8F, 0.8F);\n", f"			float v11 = Math.max(0.001F, 0.8F * {MODS}TOTEM_POP.size());\n			v0.scale(v11, v11, v11);\n"))
edit(ENTITY + "state/EntityRenderState", ("	public EntityType<?> entityType;\n", "	public EntityType<?> entityType;\n	/** Whose description this is, only while a mod shows hitboxes, and how far between two ticks. */\n	public net.minecraft.world.entity.Entity eoOf;\n	public float eoTick;\n"))
edit(DRAWS, ("			v9 = v8.createRenderState(v0, v4);\n", f"			v9 = v8.createRenderState(v0, v4);\n			v9.eoOf = {MODS}HITBOXES.isOn() || {MODS}ELYTRA_HITBOX.isOn() ? v0 : null;\n			v9.eoTick = v4;\n"))
edit(SHARD, ('		"armor_entity_glint_texturing", () -> setupGlintTexturing(0.16F), RenderSystem::resetTextureMatrix\n',
     f'		"armor_entity_glint_texturing", () -> {{\n			setupGlintTexturing(0.16F);\n			{MODS}GLINT.begin();\n		}}, () -> {{\n			{MODS}GLINT.end();\n			RenderSystem.resetTextureMatrix();\n		}}\n'))
edit("net/minecraft/client/renderer/RenderType", ("					new Vector4f(1.0F, 1.0F, 1.0F, 1.0F),\n					RenderSystem.getModelOffset(),", "					eaglercraftonline.mods.game.Glint.color(),\n					RenderSystem.getModelOffset(),"))

ours("eaglercraftonline/mods/Flat", ("		on.drawManaged(r);\n", "		r.run(); // that is how everything is drawn now\n"), ("		g.pose().translate(0.0F, 0.0F, z);\n", "		g.nextStratum();\n"),
     ("g.pose().pushPose();", "g.pose().pushMatrix();"), ("g.pose().popPose();", "g.pose().popMatrix();"), ("g.pose().translate(x, y, 0.0F);", "g.pose().translate(x, y);"), ("g.pose().scale(s, s, 1.0F);", "g.pose().scale(s, s);"),
     # a text without alpha in its color isn't drawn at all
     ("	public static void text(String s, int x, int y, int rgb) {\n		g.drawString(Mod.mc.font, s, x, y, rgb, false);", "	public static int solid(int rgb) {\n		return rgb >>> 24 == 0 ? rgb | 0xFF000000 : rgb;\n	}\n\n	public static void text(String s, int x, int y, int rgb) {\n		g.drawString(Mod.mc.font, s, x, y, solid(rgb), false);"),
     ("		g.drawString(Mod.mc.font, s, x, y, rgb, true);", "		g.drawString(Mod.mc.font, s, x, y, solid(rgb), true);"))
ours("eaglercraftonline/mods/ModsScreen", ("Flat.g.drawString(this.font, l, x, y, Flat.DIM, false);", "Flat.g.drawString(this.font, l, x, y, Flat.solid(Flat.DIM), false);"))
ours("eaglercraftonline/mods/FlatScreen", ("			Flat.g.flush();\n", ""), ("	@Override\n	public boolean isPauseScreen() {", "	/** behind() does it. */\n	@Override\n	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {\n	}\n\n	@Override\n	public boolean isPauseScreen() {"))
rename("eaglercraftonline/mods/Game", ("RenderType::guiTextured", "RenderPipelines.GUI_TEXTURED"), ("import net.minecraft.client.renderer.RenderType;", "import net.minecraft.client.renderer.RenderPipelines;"),
       ("Minecraft.getInstance().getMobEffectTextures().get(e.getEffect())", "net.minecraft.client.gui.Gui.getMobEffectSprite(e.getEffect())"))
ours("eaglercraftonline/mods/game/Glint",
     ("RenderSystem.getShaderTexture(0) == mc.getTextureManager().getTexture(ItemRenderer.ENCHANTED_GLINT_ENTITY).getId()", "RenderSystem.getShaderTexture(0) != mc.getTextureManager().getTexture(ItemRenderer.ENCHANTED_GLINT_ITEM).getTextureView()"),
     ("this.gray[i].getId()", "this.gray[i].getTextureView()"),
     ("		RenderSystem.setShaderColor(this.part(16), this.part(8), this.part(0), 1.0F);\n		this.alpha = RenderSystem.getShaderGlintAlpha();\n		RenderSystem.setShaderGlintAlpha(1.0F);\n",
      "		float s = 1.0F / Math.max(0.01F, mc.options.glintStrength().get().floatValue()); // the mod's own strength counts, not that option\n		now = OWN.set(this.part(16) * s, this.part(8) * s, this.part(0) * s, 1.0F);\n"),
     ("		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);\n		RenderSystem.setShaderGlintAlpha(this.alpha);\n", "		now = WHITE;\n"),
     ("	private float alpha;\n", "	private static final Vector4f WHITE = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F), OWN = new Vector4f();\n	private static Vector4f now = WHITE;\n"),
     ("	/** Nothing to draw at all. */", "	/** What everything that is drawn now is multiplied with. */\n	public static Vector4f color() {\n		return now;\n	}\n\n	/** Nothing to draw at all. */"),
     ("new DynamicTexture(p)", "new DynamicTexture(() -> \"gray glint\", p)"), ("import net.minecraft.resources.ResourceLocation;\n", "import net.minecraft.resources.ResourceLocation;\nimport org.joml.Vector4f;\n"))
rename("eaglercraftonline/mods/game/OldAnimations", ("e.getMainHandItem().getItem() instanceof SwordItem", "e.getMainHandItem().is(ItemTags.SWORDS)"), ("import net.minecraft.world.item.SwordItem;\n", ""), ("import net.minecraft.world.InteractionHand;\n", "import net.minecraft.tags.ItemTags;\nimport net.minecraft.world.InteractionHand;\n"))
ours("eaglercraftonline/mods/hud/Armor", ("getInventory().armor.get(i)", "getInventory().getItem(36 + i)"))
ours("eaglercraftonline/mods/hud/TotemCounter", ("getInventory().items) if", "getInventory().getNonEquipmentItems()) if"), ("		for (ItemStack s : mc.player.getInventory().offhand) if (s.getItem() == Items.TOTEM_OF_UNDYING) n += s.getCount();\n", "		if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) n += mc.player.getOffhandItem().getCount();\n"))
rename("eaglercraftonline/mods/hud/Inventory", ("getInventory().items.get(i)", "getInventory().getItem(i)"))
rename("eaglercraftonline/mods/Game", ("		Flat.g.flush();\n", ""), ("MobEffects.MOVEMENT_SPEED", "MobEffects.SPEED"), ("MobEffects.DAMAGE_BOOST", "MobEffects.STRENGTH"))
rename("eaglercraftonline/mods/game/Glint", ("ItemRenderer.ENCHANTED_GLINT_ENTITY", "ItemRenderer.ENCHANTED_GLINT_ARMOR"))
ours("eaglercraftonline/emotes/Dance", ("		if (who.isInvisible) {", "		if (this == Emotes.menu) return this.of(m);\n		if (who.isInvisible) {"))
edit("net/minecraft/client/renderer/ViewArea", ("			v0.reset();\n", "			v0.reset();\n			eaglercraftonline.Terrain.release(v0);\n"))
edit("net/minecraft/client/renderer/chunk/ChunkSectionsToRender", ("""			for (ChunkSectionLayer v9 : v4) {
""", """			for (ChunkSectionLayer v9 : v4) {
				if (eaglercraftonline.Terrain.ready()) {
					v8.setPipeline(v6 ? RenderPipelines.WIREFRAME : v9.pipeline());
					v8.bindSampler("Sampler0", v9.textureView());
					eaglercraftonline.Terrain.draw(v8, v9, this.dynamicTransforms);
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
ours(T, ("BiomeColors.WATER_COLOR_RESOLVER, BiomeColors.GRASS_COLOR_RESOLVER }", "BiomeColors.WATER_COLOR_RESOLVER, BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER }"))  # leaf litter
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
     ("q.getVertices()", "q.vertices()"), ("q.getDirection()", "q.direction()"), ("q.isShade()", "q.shade()"), ("q.getTintIndex()", "q.tintIndex()"),
     ("(level.dimensionType().hasSkyLight() ? 4 : 0)", "(level.dimensionType().hasSkyLight() ? 4 : 0) | 8"),
     ("import net.minecraft.client.resources.model.MultiPartBakedModel;\nimport net.minecraft.client.resources.model.SimpleBakedModel;\nimport net.minecraft.client.resources.model.WeightedBakedModel;\n",
      "import net.minecraft.client.renderer.block.model.BlockModelPart;\nimport net.minecraft.client.renderer.block.model.BlockStateModel;\nimport net.minecraft.client.renderer.block.model.SingleVariant;\nimport net.minecraft.client.renderer.block.model.multipart.MultiPartModel;\nimport net.minecraft.client.resources.model.WeightedVariants;\n"),
     ("import net.minecraft.client.resources.model.BakedModel;\n", ""))
rename(T, ("getParticleIcon()", "particleIcon()"), ("Reference2IntOpenHashMap<BakedModel>", "Reference2IntOpenHashMap<Object>"), ("s.isSolidRender(none, SPOT)", "s.isSolidRender()"), ("s.getLightBlock(none, SPOT)", "s.getLightBlock()"), ("s.getFaceOcclusionShape(none, SPOT, d)", "s.getFaceOcclusionShape(d)"),
       ("s.getOffset(none, p)", "s.getOffset(p)"), ("getMinBuildHeight()", "getMinY()"))
ours(T, ("		all.add(e);\n		if (r.shouldRenderOffScreen(e)) far.add(e);\n", "		if (!r.shouldRenderOffScreen()) all.add(e); // the world keeps a list of the others\n"))
T = "eaglercraftonline/Terrain"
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
	public static com.mojang.blaze3d.buffers.GpuBufferSlice[] places(org.joml.Matrix4fc view, double x, double y, double z) {
		List<net.minecraft.client.renderer.DynamicUniforms.Transform> all = new ArrayList<>();
		org.joml.Vector4f color = new org.joml.Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
		org.joml.Matrix4f texture = new org.joml.Matrix4f();
		for (int i = 0; i < 5; ++i) {
			first[i] = all.size();
			from(i);
			while (step(x, y, z)) {
				all.add(new net.minecraft.client.renderer.DynamicUniforms.Transform(view, color, new org.joml.Vector3f((float) where(0), (float) where(1), (float) where(2)), texture, 1.0F));
			}
		}
		first[5] = all.size();
		return com.mojang.blaze3d.systems.RenderSystem.getDynamicUniforms().writeTransforms(all.toArray(new net.minecraft.client.renderer.DynamicUniforms.Transform[0]));
	}

	/** Draws one layer. The game has set up its shader, textures and blending. */
	public static void draw(com.mojang.blaze3d.systems.RenderPass pass, ChunkSectionLayer t, com.mojang.blaze3d.buffers.GpuBufferSlice[] places) {
		int layer = layer(t), at = first[layer];
		if (at == first[layer + 1]) return;
		from(layer);
		((net.lax1dude.eaglercraft.v1_8.gpu.WebPass) pass).lend("DynamicTransforms", places, at, first[layer + 1], () -> {
			if (step(0.0, 0.0, 0.0)) stroke();
		});
	}
""")
body(T, "	public static int layer(RenderType t) {", """	public static int layer(ChunkSectionLayer t) {
		return t == ChunkSectionLayer.SOLID ? 0 : t == ChunkSectionLayer.CUTOUT_MIPPED ? 1 : t == ChunkSectionLayer.CUTOUT ? 2 : t == ChunkSectionLayer.TRANSLUCENT ? 3 : 4;
	}
""")
body(T, "	public static RenderType layer(int i) {", """	public static ChunkSectionLayer layer(int i) {
		return i == 0 ? ChunkSectionLayer.SOLID : i == 1 ? ChunkSectionLayer.CUTOUT_MIPPED : i == 2 ? ChunkSectionLayer.CUTOUT : i == 3 ? ChunkSectionLayer.TRANSLUCENT : ChunkSectionLayer.TRIPWIRE;
	}
""")
ours(T, ("import net.minecraft.client.renderer.RenderType;\n", "import net.minecraft.client.renderer.chunk.ChunkSectionLayer;\n"), ("	public static boolean resort(int slot) {", "	/** False: nothing is there to be put in order, or its place is not known yet. */\n	public static boolean resort(int slot) {"),
     ("s.eoDone(ALL, 0, List.of(), List.of());", "s.eoDone(ALL, 0, List.of());"), ("result.get(4), all, far);", "result.get(4), all);"),
     ("	@JSBody(params = { \"layer\", \"x\", \"y\", \"z\" }, script = \"__eoTerrain.draw(layer, x, y, z);\")\n	private static native void draw(int layer, double x, double y, double z);\n\n", ""))
rename(T, ("getMinSection()", "getMinSectionY()"), ("level.getMaxSection()", "(level.getMaxSectionY() + 1)"), ("s.getOrigin()", "s.getRenderOrigin()"),
       ("if (!s.hasAllNeighbors() || !level.getLightEngine().lightOnInSection(SectionPos.of(s.getRenderOrigin()))) continue;", "if (s.getSectionMesh() == net.minecraft.client.renderer.chunk.CompiledSectionMesh.UNCOMPILED && !s.hasAllNeighbors()) continue;"))

edit("net/minecraft/server/level/ServerLevel", WAIT)
# Mojang counts jobs that were called off as if they still had to be done, so "everything is drawn" is never true again
edit("net/minecraft/client/renderer/chunk/CompileTaskDynamicQueue", ("			if (v7.isCancelled.get()) {\n				v5.remove();\n", "			if (v7.isCancelled.get()) {\n				v5.remove();\n				this.size--;\n"))
# the world's own way to rest. It takes the time until its next tick, and a late world gets a negative one: then it comes back at once and nobody
# else gets a turn. Whoever joins waits like that for mobs that the others have to load, so a late world waited forever (B-902)
edit("net/minecraft/server/MinecraftServer", ('		LockSupport.parkNanos("waiting for tasks", v2);\n', """		if (v2 > 100000L) {
			LockSupport.parkNanos("waiting for tasks", v2);
			net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.rested();
		} else {
			net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.waitForTasks(() -> this.getPendingTasksCount() > 0);
		}
"""))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/GreenExecutor", ("	/** Called between two pieces of work:", "	public static void rested() {\n		lastTurn = lastRest = EagRuntime.steadyTimeMillis();\n		workDone = 0;\n	}\n\n	/** Called between two pieces of work:"))

prepare("com/mojang/blaze3d/platform/GLX", "		GlDebug.enableDebugCallback(\n", "")

# --- Mojang's new renderer on WebGL2
edit("com/mojang/blaze3d/systems/RenderSystem",
     ("		DEVICE = new GlDevice(v0, v1, v2, v3, v4);\n", "		DEVICE = new net.lax1dude.eaglercraft.v1_8.gpu.WebDevice(v3);\n"),
     ("import com.mojang.blaze3d.opengl.GlDevice;\n", ""))

# --- skins of other players, through the tunnel
edit("net/minecraft/client/renderer/texture/SkinTextureDownloader",
     ("			HttpURLConnection v3 = null;\n", """			if (net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.isActive()) {
				byte[] png = net.lax1dude.eaglercraft.v1_8.minecraft.WispTcp.texture(v1);
				if (png == null) {
					throw new IOException("This skin can't be loaded here");
				}

				try {
					FileUtil.createDirectoriesSafe(v0.getParent());
					Files.write(v0, png);
				} catch (IOException var14) {
					LOGGER.warn("Could not keep a skin for later: {}", var14.toString());
				}

				return NativeImage.read(png);
			}

			HttpURLConnection v3 = null;
"""))

# --- the player's own name is over their head in F5, but not in the picture of the inventory. That picture is only drawn later now.
edit(SCREENS + "inventory/InventoryScreen",
     ("		v12.hitboxesRenderState = null;\n", "		v12.hitboxesRenderState = null;\n		if (v9 == Minecraft.getInstance().player) {\n			v12.nameTag = null;\n		}\n\n"))

# --- decompiler: generics, and a note for programmers whose library isn't here
# checksums of items in container clicks (since 1.21.5): Guava's own plain Java instead of a method handle
edit("net/minecraft/util/HashOps", ("new HashOps(Hashing.crc32c())", "new HashOps(com.google.common.hash.PlainCrc32c.INSTANCE)"), ("import com.google.common.hash.Hashing;\n", ""),
     ("Comparator.comparing(Pair::getFirst, HASH_COMPARATOR)", "Comparator.<Pair<HashCode, HashCode>, HashCode>comparing(Pair::getFirst, HASH_COMPARATOR)"))
edit("net/minecraft/Util", ("(Enum[])v0.getEnumConstants()", "v0.getEnumConstants()"))
edit("net/minecraft/world/entity/Entity", ("import org.jetbrains.annotations.Contract;\n", ""), ('	@Contract("_,!null->!null;_,_->_")\n', ""))

# --- our own files
P = "net/lax1dude/eaglercraft/v1_8/profile/"
GAME = "net/lax1dude/eaglercraft/v1_8/minecraft/"
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.1", "1.21.8"))
ours(GAME + "WorldHost", ('"made_in_1.21.1"', '"made_in_1.21.8"'), ("context.datapackDimensions().registryOrThrow(", "context.datapackDimensions().lookupOrThrow("))

# a text without alpha in its color isn't drawn at all since 1.21.6
for name in ("ImportWorldScreen", "ImportPackScreen", "WorkScreen", "WorldCrashedScreen"):
    f = OURS / "eaglercraftonline" / (name + ".java")
    s, n = re.subn(r", 0x([0-9A-F]{6})\);", r", 0xFF\1);", f.read_text())
    if not n:
        FAILED.append(name + ": no colors")
    f.write_text(s)

# screens are drawn flat now: no depth, a later layer is on top
FLAT = ("g.pose().pushPose();", "g.pose().pushMatrix();"), ("g.pose().scale(scale, scale, 1.0F);", "g.pose().scale(scale, scale);"), ("g.pose().popPose();", "g.pose().popMatrix();")
ours("eaglercraftonline/AccountsScreen", *FLAT, ("g.pose().translate(cx, y, 0.0F);", "g.pose().translate(cx, y);"))
ours("eaglercraftonline/RealmHostScreen", *FLAT, ("g.pose().translate((float) cx, (float) y, 0.0F);", "g.pose().translate((float) cx, (float) y);"))
ours(P + "EaglerDropdownWidget", ("			graphics.pose().pushPose();\n			graphics.pose().translate(0.0F, 0.0F, 400.0F);\n", "			graphics.nextStratum();\n"), ("			graphics.pose().popPose();\n", ""))

# versions, texts that do something, notes
ours("eaglercraftonline/EaglercraftOnlineBuild", ("getCurrentVersion().getName()", "getCurrentVersion().name()"))
ours("eaglercraftonline/RealmHost", ("getCurrentVersion().getName()", "getCurrentVersion().name()"))
ours("eaglercraftonline/EaglercraftOnline", ("mc.getToasts()", "mc.getToastManager()"))
ours(GAME + "WorldClient", ("Minecraft.getInstance().getToasts()", "Minecraft.getInstance().getToastManager()"), ("			mc.tell(() -> {", "			mc.schedule(() -> {"), ("mc.disconnect(screen);", "mc.disconnect(screen, false);"))
ours("eaglercraftonline/ChromiumTag",
     ("		if (click != null && (click.getAction() == ClickEvent.Action.SUGGEST_COMMAND || click.getAction() == ClickEvent.Action.RUN_COMMAND)) {\n			String[] w = click.getValue().trim().split(\" \");\n",
      "		String does = click instanceof ClickEvent.SuggestCommand a ? a.command() : click instanceof ClickEvent.RunCommand b ? b.command() : null;\n		if (does != null) {\n			String[] w = does.trim().split(\" \");\n"),
     ("hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ENTITY);", "hover instanceof HoverEvent.ShowEntity h ? h.entity() : null;"),
     ("e.id == null ? null : mc.getConnection().getPlayerInfo(e.id);", "e.uuid == null ? null : mc.getConnection().getPlayerInfo(e.uuid);"))

# pictures
for name in (P + "CustomSkin", P + "CustomCape", "eaglercraftonline/RealmsScreen"):
    ours(name, ("img.setPixelRGBA(", "img.setPixelABGR("), ("new DynamicTexture(img)", "new DynamicTexture(loc::toString, img)"))
ours("eaglercraftonline/RealmsScreen", ("g.blit(this.iconTex,", "g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, this.iconTex,"))

# saved data: every value may be missing, and says so
ours(P + "EaglerProfile",
     *[(f'(profile.contains("{k}") ? profile.getInt("{k}") : {d})', f'profile.getIntOr("{k}", {d})') for k, d in (("presetSkin", 0), ("customSkin", 0), ("presetCape", "presetCapeId"), ("customCape", "customCapeId"))],
     ('profile.getBoolean("hideDefaultUsernameWarning26")', 'profile.getBooleanOr("hideDefaultUsernameWarning26", false)'), ('profile.getString("username")', 'profile.getStringOr("username", "")'),
     *[(f'profile.getList("{k}", 10)', f'profile.getListOrEmpty("{k}")') for k in ("skins", "capes")],
     *[(f"{k}sList.getCompound(i)", f"{k}sList.getCompoundOrEmpty(i)") for k in ("skin", "cape")],
     *[(f'{k}.getString("name")', f'{k}.getStringOr("name", "")') for k in ("skin", "cape")],
     *[(f'{k}.getByteArray("data")', f'{k}.getByteArray("data").orElse(null)') for k in ("skin", "cape")],
     ('skin.getByte("model")', 'skin.getByteOr("model", (byte) 0)'))
ours("eaglercraftonline/RealmGuard",
     ("		static final SavedData.Factory<Accounts> FACTORY = new SavedData.Factory<>(Accounts::new, Accounts::load, null);\n",
      "		/** The kind only says which converter reads files of older versions: one that keeps everything as it is. */\n"
      "		static final net.minecraft.world.level.saveddata.SavedDataType<Accounts> TYPE = new net.minecraft.world.level.saveddata.SavedDataType<>(\"eaglercraftonline_realm_accounts\", Accounts::new,\n"
      "			CompoundTag.CODEC.xmap(Accounts::load, Accounts::save), net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE);\n"),
     ("load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries)", "load(CompoundTag tag)"),
     ('tag.getCompound("accounts")', 'tag.getCompoundOrEmpty("accounts")'), ("accounts.getAllKeys()", "accounts.keySet()"), ("accounts.getString(name)", 'accounts.getStringOr(name, "")'),
     ('tag.getList("banned", Tag.TAG_STRING)', 'tag.getListOrEmpty("banned")'), ("a.banned.add(banned.getString(i))", 'a.banned.add(banned.getStringOr(i, ""))'),
     ("		@Override\n		public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {\n", "		CompoundTag save() {\n			CompoundTag tag = new CompoundTag();\n"),
     ('computeIfAbsent(Accounts.FACTORY, "eaglercraftonline_realm_accounts")', "computeIfAbsent(Accounts.TYPE)"), ("import net.minecraft.nbt.Tag;\n", ""))

# the rest
ours("com/mojang/realmsclient/client/FileUpload",
     ("	public void upload(Consumer<UploadResult> done) {\n		done.accept(new UploadResult.Builder().withErrorMessage(\"Not available\").build());", "	public UploadResult upload() {\n		return new UploadResult.Builder().withErrorMessage(\"Not available\").build();"),
     ("import java.util.function.Consumer;\n", ""))
ours("net/minecraft/server/packs/AssetMapPack", ("metadata.MetadataSectionSerializer;", "metadata.MetadataSectionType;"), ("getMetadataSection(MetadataSectionSerializer<T>", "getMetadataSection(MetadataSectionType<T>"))
ours("com/mojang/blaze3d/platform/MacosUtil", ("public class MacosUtil {\n", "public class MacosUtil {\n	public static final boolean IS_MACOS = false;\n\n"))
ours("net/minecraft/client/sounds/SoundEngineExecutor", ("protected Runnable wrapRunnable(", "public Runnable wrapRunnable("))
ours("net/minecraft/client/gui/components/TestView",
     ("mc.player.getInventory().selected", "mc.player.getInventory().getSelectedSlot()"), ("v.isControlledByLocalInstance()", "v.isLocalInstanceAuthoritative()"),
     ("mc.player.input.up + mc.player.input.getMoveVector().y", "mc.player.input.keyPresses.forward() + mc.player.input.getMoveVector().y"), ("vehicle.Boat boat", "vehicle.AbstractBoat boat"))
ours("com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService",
     ("		return (names, callback) -> {\n			// what a server without account checks does: the same made-up id for the same name every time\n			for (String name : names) {\n				callback.onProfileLookupSucceeded(new GameProfile(offlineId(name), name));\n			}\n		};\n",
      """		return new GameProfileRepository() {
			// what a server without account checks does: the same made-up id for the same name every time
			@Override
			public void findProfilesByNames(String[] names, com.mojang.authlib.ProfileLookupCallback callback) {
				for (String name : names) {
					callback.onProfileLookupSucceeded(new GameProfile(offlineId(name), name));
				}
			}

			@Override
			public java.util.Optional<GameProfile> findProfileByName(String name) {
				return java.util.Optional.of(new GameProfile(offlineId(name), name));
			}
		};
"""))
ours("net/minecraft/client/main/WebMain",
     ("import com.mojang.blaze3d.vertex.BufferUploader;\n", ""), ("		BufferUploader.reset();\n", ""), ("			RenderSystem.beginInitialization();\n", ""), ("			RenderSystem.finishInitialization();\n", ""),
     ("			Bootstrap.bootStrap();\n", "			Bootstrap.bootStrap();\n			net.minecraft.client.ClientBootstrap.bootstrap();\n"),
     ('getCurrentVersion().getName(), "release", false, false)', 'getCurrentVersion().name(), "release", false, false, false, false)'),
     ("new GameConfig.QuickPlayData(null, null, null, null)", "new GameConfig.QuickPlayData(null, GameConfig.QuickPlayVariant.DISABLED)"))
ours("com/mojang/blaze3d/font/TrueTypeGlyphProvider",
     ("		public void upload(int x, int y) {\n", "		public void upload(int x, int y, com.mojang.blaze3d.textures.GpuTexture sheet) {\n"),
     ("			NativeImage picture = new NativeImage(NativeImage.Format.LUMINANCE, this.width, this.height, false);\n			picture.eoDrawLetter(p.font, this.glyph, p.scale, p.shiftX, p.shiftY);\n			picture.upload(0, x, y, 0, 0, this.width, this.height, false, true);\n",
      "			try (NativeImage picture = new NativeImage(NativeImage.Format.LUMINANCE, this.width, this.height, false)) {\n				picture.eoDrawLetter(p.font, this.glyph, p.scale, p.shiftX, p.shiftY);\n"
      "				com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(sheet, picture, 0, 0, x, y, this.width, this.height, 0, 0);\n			}\n"))

# --- hats: players are drawn from a description of them
edit("net/minecraft/client/model/PlayerModel",
     ("		this.hat.visible = v0.showHat;\n", "		this.hat.visible = v0.showHat;\n		eaglercraftonline.Hats.show(this, v0.skin.texture(), v0);\n"))
rename("eaglercraftonline/Hats", ("PlayerModel<?>", "PlayerModel"),
     ("LivingEntity who) {\n		ItemStack head = who.getItemBySlot(EquipmentSlot.HEAD);\n		model.eoHat.wear(head.isEmpty() || head.getItem() instanceof ArmorItem ? ChromiumLook.hat(skin) : \"\", !head.isEmpty());",
      "PlayerRenderState who) {\n		model.eoHat.wear(who.headItem.isEmpty() && who.wornHeadType == null ? ChromiumLook.hat(skin) : \"\", !who.headEquipment.isEmpty());"),
     ("import net.minecraft.world.entity.EquipmentSlot;\nimport net.minecraft.world.entity.LivingEntity;\nimport net.minecraft.world.item.ArmorItem;\nimport net.minecraft.world.item.ItemStack;\n", "import net.minecraft.client.renderer.entity.state.PlayerRenderState;\n"))
ours("eaglercraftonline/voice/Flat",
     ("		RenderSystem.enableBlend();\n		g.setColor(1.0F, 1.0F, 1.0F, alpha);\n		g.blit(ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16, Math.round(alpha * 255.0F) << 24 | 0xFFFFFF);\n"),
     ("import com.mojang.blaze3d.systems.RenderSystem;\n", ""),
     ("		float c = bright ? 1.0F : 0.45F;\n		g.setColor(c, c, c, 1.0F);\n		if (i == null) PlayerFaceRenderer.draw(g, DefaultPlayerSkin.getDefaultTexture(), x, y, 16);\n		else PlayerFaceRenderer.draw(g, i.getSkin(), x, y, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		PlayerFaceRenderer.draw(g, i == null ? DefaultPlayerSkin.getDefaultSkin() : i.getSkin(), x, y, 16, bright ? -1 : 0xFF737373);\n"))
finish()
