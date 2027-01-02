#!/usr/bin/env python3
"""1.21.5: all edits of 1.21.6 (edits_1216.py), except where the game is different. Those are here.

It has Mojang's new renderer, but the first form of it, which still draws with plain OpenGL calls (com/mojang/blaze3d/opengl).
Our OpenGL on WebGL2 of 1.21.4 and before does those, so our own renderer of 1.21.6 and later isn't used ("without" in version.json).

Usage: python3 -I scripts/edits_1215.py <working copy>/java
"""
import shutil, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
SCREENS = "net/minecraft/client/gui/screens/"
begin()


def prepare(name, old, new):
    """Gives a place its old shape, so a statement of edits_1204.py that works on text finds it."""
    f = R / (name + ".java")
    s = f.read_text()
    if s.count(old) != 1:
        FAILED.append(f"prepare {name}: found {s.count(old)} times: {old[:120]!r}")
    f.write_text(s.replace(old, new))


# --- the graphics card
skip('edit("com/mojang/blaze3d/systems/RenderSystem",\n     ("		DEVICE')
skip('ours("net/lax1dude/eaglercraft/v1_8/gpu/')

# --- places as they were before 1.21.6
skip('edit("net/minecraft/server/level/ServerLevel", WAIT)')  # this wait came with 1.21.6
skip('edit("net/minecraft/client/renderer/chunk/CompileTaskDynamicQueue"')  # so did the counting
other(MC, "			&& !this.singleplayerServer.isPublished();\n", swap(("if (!v11 && this.pause) {", "this.deltaTracker.updatePauseState(this.pause);")))
other("net/minecraft/server/players/PlayerList", "			this.broadcastSystemMessage(v22", swap(("			this.broadcast", "		this.broadcast"), ("v22", "v21"), ("			eaglercraftonline", "		eaglercraftonline")))

# --- screens
skip('prepare(SCREENS + "PauseScreen"')
prepare(SCREENS + "PauseScreen", """		ServerLinks v2 = this.minecraft.player.connection.serverLinks();
		if (v2.isEmpty()) {
			addFeedbackButtons(this, v1);
		} else {
			v1.addChild(this.openScreenButton(FEEDBACK_SUBSCREEN, () -> new PauseScreen.FeedbackSubScreen(this)));
			v1.addChild(this.openScreenButton(SERVER_LINKS, () -> new ServerLinksScreen(this, v2)));
		}
""", "		v1.addChild(\n			this.openLinkButton(\n				SEND_FEEDBACK\n")
other(SCREENS + "PauseScreen", "		v1.addChild(this.openScreenButton(OPTIONS,", lambda o, n: (o, """		ServerLinks v2 = this.minecraft.player.connection.serverLinks();
		if (!v2.isEmpty()) {
			v1.addChild(Button.builder(SERVER_LINKS, v0x -> this.minecraft.setScreen(new ServerLinksScreen(this, v2))).width(204).build(), 2);
		}

""" + o))
other("net/minecraft/client/Options", "			this.keyQuickActions\n", swap(("this.keyQuickActions", "this.keyAdvancements")))
other("net/minecraft/client/Options", "	public final KeyMapping[] keyMappings =", lambda o, n: (o, n.replace("\"Push to Talk\", InputConstants.UNKNOWN.getValue(),", "\"Push to Talk\", 71,")))
other("net/minecraft/client/gui/Gui", "				this.renderChat(v0, v1);\n", lambda o, n: ("			.add(this::renderChat)\n", "			.add((v0x, v1x) -> eaglercraftonline.Room.draw(v0x))\n			.add(this::renderChat)\n"))
other(SCREENS + "multiplayer/JoinMultiplayerScreen", "v0.drawCenteredString(this.font, this.title,", swap(("20, -1)", "20, 16777215)")))
other(SCREENS + "Screen", "		this.renderBlurredBackground(v0);", swap(("renderBlurredBackground(v0)", "renderBlurredBackground()")))
other(SCREENS + "TitleScreen", "		if (Minecraft.checkModStatus()", lambda o, n: (
    "			if (Minecraft.checkModStatus().shouldReportAsModified()) {\n				v7 = v7 + I18n.get(\"menu.modded\");\n			}\n",
    "\n".join("	" + line if line else line for line in n.replace("v6", "v7").replace("ARGB.color(v4, 0xB070C0)", "0xB070C0 | v6").split("\n"))))
skip('edit(SCREENS + "inventory/InventoryScreen"')  # drawn at once, as before: the edit of 1.20.4 is enough
skip('ours("eaglercraftonline/AccountsScreen", *FLAT', 'ours("eaglercraftonline/RealmHostScreen", *FLAT', 'ours(P + "EaglerDropdownWidget", ("			graphics.pose().pushPose();')

# --- chunks in Rust: sections still are what they were in 1.21.4, and a uniform says where a region is
DISPATCH = "net/minecraft/client/renderer/chunk/SectionRenderDispatcher"
other(DISPATCH, "		public void resortTransparency(SectionRenderDispatcher vw0) {", lambda o, n: (o, """		/** The thread has built this section: what can be seen through it, and which layers have something in them. */
		public void eoDone(long sides, int layers, List<BlockEntity> all, List<BlockEntity> far) {
			SectionRenderDispatcher.CompiledSection c = new SectionRenderDispatcher.CompiledSection();
			if (sides == (1L << 36) - 1) {
				c.visibilitySet.setAll(true);
			} else {
				for (int i = 0; i < 36; i++) {
					if ((sides >> i & 1L) != 0L) {
						c.visibilitySet.set(Direction.from3DDataValue(i / 6), Direction.from3DDataValue(i % 6), true);
					}
				}
			}

			for (int i = 0; i < 5; i++) {
				if ((layers >> i & 1) != 0) {
					c.hasBlocks.add(eaglercraftonline.Terrain.layer(i));
				}
			}

			this.eoDone(c, all, far);
		}

		private void eoDone(SectionRenderDispatcher.CompiledSection c, List<BlockEntity> all, List<BlockEntity> far) {
			c.renderableBlockEntities.addAll(all);
			if (!far.isEmpty() || !this.globalBlockEntities.isEmpty()) {
				this.updateGlobalBlockEntities(far);
			}

			this.pointOfView.set(SectionRenderDispatcher.TranslucencyPointOfView.of(SectionRenderDispatcher.this.camera, this.sectionNode));
			this.setCompiled(c);
		}

		/** A section with models that only the game can build (from mods). */
		public void eoBuildHere() {
			this.cancelTasks();
			SectionPos at = SectionPos.of(this.sectionNode);
			RenderChunkRegion region = new RenderRegionCache().createRegion(SectionRenderDispatcher.this.level, at);
			if (region == null) {
				this.eoDone((1L << 36) - 1, 0, List.of(), List.of());
				return;
			}

			SectionCompiler.Results r = SectionRenderDispatcher.this.sectionCompiler.compile(at, region, this.createVertexSorting(at), SectionRenderDispatcher.this.fixedBuffers);
			SectionRenderDispatcher.CompiledSection c = new SectionRenderDispatcher.CompiledSection();
			c.visibilitySet = r.visibilitySet;
			int[] size = new int[6];
			byte[] data = new byte[0];
			for (int i = 0; i < 5; i++) {
				MeshData b = r.renderedLayers.get(eaglercraftonline.Terrain.layer(i));
				if (b != null) {
					java.nio.ByteBuffer v = b.vertexBuffer();
					size[i] = v.remaining();
					int to = data.length;
					data = java.util.Arrays.copyOf(data, to + size[i]);
					v.get(data, to, size[i]);
					c.hasBlocks.add(eaglercraftonline.Terrain.layer(i));
				}
			}

			r.release();
			eaglercraftonline.Terrain.own(this.eoSlot, size, data);
			this.eoDone(c, r.blockEntities, r.globalBlockEntities);
		}

		public void resortTransparency(SectionRenderDispatcher vw0) {
			if (this.eoSlot >= 0 && eaglercraftonline.Terrain.ready()) {
				if (eaglercraftonline.Terrain.resort(this.eoSlot)) {
					this.pointOfView.set(SectionRenderDispatcher.TranslucencyPointOfView.of(SectionRenderDispatcher.this.camera, this.sectionNode));
				}

				return;
			}

"""))
other(DISPATCH, "		return this.compileQueue.size() == 0 &&", swap(("this.compileQueue.size() == 0", "this.toBatchCount == 0")))
other("net/minecraft/client/renderer/LevelRenderer", "	private ChunkSectionsToRender prepareChunkRenders(", lambda o, n: ("		while (v7 ? v8.hasNext() : v8.hasPrevious()) {\n", "		while (!eaglercraftonline.Terrain.ready() && (v7 ? v8.hasNext() : v8.hasPrevious())) {\n"))
skip('edit("net/minecraft/client/renderer/chunk/ChunkSectionsToRender"', 'ours(T, ("		all.add(e);', 'body(T, "	/** Draws one layer.', 'body(T, "	public static int layer(', 'body(T, "	public static RenderType layer(', 'ours(T, ("import net.minecraft.client.renderer.RenderType;')

# --- client mods and emotes: the screen is drawn as in 1.21.4, the world as in 1.21.6
GUI, VIEWER = "net/minecraft/client/gui/Gui", "net/minecraft/client/renderer/GameRenderer"
MODS, WHEEL = "eaglercraftonline.mods.Mods.", "eaglercraftonline.emotes.EmoteWheel."
other(GUI, "					v0.blitSprite(RenderPipelines.CROSSHAIR,", lambda o, n: tuple(x.replace("RenderPipelines.CROSSHAIR", "RenderType::crosshair").replace("pushMatrix()", "pushPose()").replace("popMatrix()", "popPose()")
      .replace(f"translate((float){MODS}CENTERED.x(), (float){MODS}CENTERED.y())", f"translate({MODS}CENTERED.x(), {MODS}CENTERED.y(), 0.0)") for x in (o, n)))
other(GUI, "				this.renderEffects(v0, v1);\n", lambda o, n: ("			.add(this::renderEffects)\n", f"			.add(this::renderEffects)\n			.add((v0x, v1x) -> {MODS}draw(v0x, v0x.guiWidth(), v0x.guiHeight()))\n"))
other(SCREENS + "PauseScreen", "		this.disconnectButton = v1.addChild(\n", lambda o, n: ("		Component v3 = this.minecraft.isLocalServer() ? RETURN_TO_MENU", n[:-len(o)] + "		Component v3 = this.minecraft.isLocalServer() ? RETURN_TO_MENU"))
other("net/minecraft/client/renderer/entity/ItemRenderer", "		if (v3) {\n			return useTransparentGlint(v1)", swap(("return useTransparentGlint(v1)", "return Minecraft.useShaderTransparency()")))
other(VIEWER, "				this.minecraft.gui.render(v8, v0);\n", swap(("gui.render(v8, v0)", "gui.render(v11, v0)"), ("draw(v8)", "draw(v11)")))
skip('edit("net/minecraft/client/gui/GuiGraphics", ("	private final GuiRenderState', 'edit(VIEWER, ("				new GuiSkinRenderer', 'edit(TOTEM,', 'edit("net/minecraft/client/renderer/RenderType", ("					new Vector4f',
     'ours("eaglercraftonline/mods/Flat", ("		on.drawManaged(r);', 'ours("eaglercraftonline/mods/ModsScreen", ("Flat.g.drawString', 'ours("eaglercraftonline/mods/FlatScreen", ("			Flat.g.flush', 'rename("eaglercraftonline/mods/Game", ("RenderType::guiTextured"', 'ours("eaglercraftonline/mods/game/Glint"')
base("1.21.6")
edit("net/minecraft/client/renderer/CubeMap", ("			for (int v14 = 0; v14 < 4; v14++) {\n", "			for (int v14 = 0; v14 < 1; v14++) {\n"))  # as in 1.21.4: once is enough
edit("net/minecraft/client/gui/GuiGraphics", ("	private final MultiBufferSource.BufferSource bufferSource;\n", "	public final MultiBufferSource.BufferSource bufferSource;\n"))
edit(VIEWER, ("				this.itemActivationTicks--;\n", f"				this.itemActivationTicks = Math.max(0, this.itemActivationTicks - {MODS}TOTEM_POP.step());\n"),
     ("			float v3 = (v2 + v1) / 40.0F;\n", f"			float v3 = Math.min(1.0F, (v2 + v1 * {MODS}TOTEM_POP.step()) / 40.0F);\n"),
     ("			float v11 = 50.0F + 175.0F * Mth.sin(v7);\n", f"			float v11 = (50.0F + 175.0F * Mth.sin(v7)) * {MODS}TOTEM_POP.size();\n"))
ours("eaglercraftonline/mods/Flat", ("		on.drawManaged(r);\n", "		r.run(); // that is how everything is drawn now\n"))
ours("eaglercraftonline/mods/game/Glint",
     ("RenderSystem.getShaderTexture(0) == mc.getTextureManager().getTexture(ItemRenderer.ENCHANTED_GLINT_ARMOR).getId()", "RenderSystem.getShaderTexture(0) != mc.getTextureManager().getTexture(ItemRenderer.ENCHANTED_GLINT_ITEM).getTexture()"),
     ("this.gray[i].getId()", "this.gray[i].getTexture()"), ("new DynamicTexture(p)", "new DynamicTexture(() -> \"gray glint\", p)"))
(OURS / "eaglercraftonline/emotes/Dancers.java").unlink()

edit("net/minecraft/client/renderer/LevelRenderer", ("			v22.drawMultipleIndexed(v10, v20, v21);\n", "			if (eaglercraftonline.Terrain.ready()) {\n				eaglercraftonline.Terrain.draw(v22, v0, v1, v2, v3);\n			} else {\n				v22.drawMultipleIndexed(v10, v20, v21);\n			}\n"))
ours("eaglercraftonline/Terrain", ("net.minecraft.client.renderer.chunk.CompiledSectionMesh.UNCOMPILED", "net.minecraft.client.renderer.chunk.SectionRenderDispatcher.CompiledSection.UNCOMPILED"), ("s.getSectionMesh() ==", "s.getCompiled() =="),
     ("	public static boolean draw(RenderType t, double x, double y, double z) {\n		if (state <= 0) return false;\n		draw(layer(t), x, y, z);\n		return true;\n	}\n",
      """	public static void draw(com.mojang.blaze3d.systems.RenderPass pass, RenderType t, double x, double y, double z) {
		((com.mojang.blaze3d.opengl.GlRenderPass) pass).eoLend(() -> draw(layer(t), x, y, z));
	}

	/** The thread builds chunks, and frame() has told the page what is in view. */
	public static boolean ready() {
		return state > 0;
	}
"""))

# water that was sorted for land that is rebuilt already (B-806). Too long a list would even stop the game here
edit("net/minecraft/client/renderer/chunk/SectionRenderDispatcher", ("							if (vw3 != null && !SectionRenderDispatcher.this.closed) {\n								if (vw3.indexBuffer == null) {\n",
    "							if (vw3 != null && !SectionRenderDispatcher.this.closed && vw0.byteBuffer().remaining() == vw3.getIndexCount() * vw3.getIndexType().bytes) {\n								if (vw3.indexBuffer == null) {\n"))

# only what WebGL has: no other ways to do the same thing, no names for a debugger
GL = "com/mojang/blaze3d/opengl/"
# somebody else draws in a pass (eaglercraftonline.Terrain): all is set up as for a draw call, with the format of what the pipeline wants
edit(GL + "GlRenderPass", ("	@Override\n	public void drawMultipleIndexed(", "	public void eoLend(Runnable stroke) {\n		this.encoder.eoLend(this, stroke);\n	}\n\n	@Override\n	public void drawMultipleIndexed("))
edit(GL + "GlCommandEncoder", ("	private boolean trySetup(GlRenderPass v0) {\n", "	void eoLend(GlRenderPass v0, Runnable v1) {\n		if (this.trySetup(v0)) {\n			v1.run();\n			org.lwjgl.opengl.GL30.glBindVertexArray(0);\n		}\n	}\n\n	private boolean trySetup(GlRenderPass v0) {\n"))
edit(GL + "GlDebugLabel", ("return new GlDebugLabel.Core();", "return new GlDebugLabel.Empty();"), ("return new GlDebugLabel.Ext();", "return new GlDebugLabel.Empty();"))
edit(GL + "VertexArrayCache", ("return new VertexArrayCache.Separate(v1);", "return new VertexArrayCache.Emulated(v1);"))
edit(GL + "DirectStateAccess", ("return new DirectStateAccess.Core();", "return new DirectStateAccess.Emulated();"))
# Mojang keeps one vertex array per format and describes every buffer to the card again before each draw, for every piece of land in every frame.
# As in 1.21.4: every buffer has its own, bound with one call
edit(GL + "VertexArrayCache", ("""		public void bindVertexArray(VertexFormat vw0, GlBuffer vw1) {
			VertexArrayCache.VertexArray vw2 = this.cache.get(vw0);
			if (vw2 == null) {
				int vw3 = GlStateManager._glGenVertexArrays();
				GlStateManager._glBindVertexArray(vw3);
				GlStateManager._glBindBuffer(34962, vw1.handle);
				setupCombinedAttributes(vw0, true);
				VertexArrayCache.VertexArray vw4 = new VertexArrayCache.VertexArray(vw3, vw0, vw1);
				this.debugLabels.applyLabel(vw4);
				this.cache.put(vw0, vw4);
""", """		public void bindVertexArray(VertexFormat vw0, GlBuffer vw1) {
			if (vw1.eoArray != 0 && vw1.eoFormat == vw0) {
				GlStateManager._glBindVertexArray(vw1.eoArray);
				return;
			}

			vw1.eoDropArray();
			VertexArrayCache.VertexArray vw2 = null;
			if (vw2 == null) {
				int vw3 = GlStateManager._glGenVertexArrays();
				GlStateManager._glBindVertexArray(vw3);
				GlStateManager._glBindBuffer(34962, vw1.handle);
				setupCombinedAttributes(vw0, true);
				VertexArrayCache.VertexArray vw4 = new VertexArrayCache.VertexArray(vw3, vw0, vw1);
				this.debugLabels.applyLabel(vw4);
				vw1.eoArray = vw3;
				vw1.eoFormat = vw0;
"""))
edit(GL + "GlBuffer", ("	public static class ReadView", """	int eoArray;
	com.mojang.blaze3d.vertex.VertexFormat eoFormat;

	void eoDropArray() {
		if (this.eoArray != 0) {
			GlStateManager._glBindVertexArray(0);
			org.lwjgl.opengl.GL30.glDeleteVertexArrays(this.eoArray);
			this.eoArray = 0;
			this.eoFormat = null;
		}
	}

	/** New content in new memory. Writing over the old one makes the page wait until the card has drawn everything that uses it. */
	public void eoReplace(ByteBuffer v0) {
		GlStateManager._glBindBuffer(GlConst.toGl(this.type()), this.handle);
		GlStateManager._glBufferData(GlConst.toGl(this.type()), v0, GlConst.toGl(this.usage()));
		this.initialized = true;
	}

	public static class ReadView"""), ("			this.closed = true;\n", "			this.closed = true;\n			this.eoDropArray();\n"))
edit("com/mojang/blaze3d/vertex/VertexFormat", *[(f"v2.writeToBuffer(this.immediateDraw{k}Buffer, v0, 0);", f"((com.mojang.blaze3d.opengl.GlBuffer)this.immediateDraw{k}Buffer).eoReplace(v0);") for k in ("Vertex", "Index")])
# looks for values in a shader that nobody declared. It takes their number for their place, which is only true on real graphics cards
edit(GL + "GlProgram", ("		int v8 = GlStateManager.glGetProgrami(this.programId, 35718);\n", "		int v8 = 0;\n"),
     ('import org.jetbrains.annotations.VisibleForTesting;\n', ""), ('	@VisibleForTesting\n', ""))

shutil.rmtree(OURS / "net/lax1dude/eaglercraft/v1_8/gpu")

# --- our own files, where 1.21.6 changed what they use. The skin preview is the one of 1.21.4 (overlay): models are still drawn at once
for name in ("EaglercraftOnlineBuild", "RealmHost"):
    ours("eaglercraftonline/" + name, ("getCurrentVersion().name()", "getCurrentVersion().getName()"))
ours("eaglercraftonline/RealmsScreen", ("net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,", "net.minecraft.client.renderer.RenderType::guiTextured,"))
ours("net/minecraft/client/main/WebMain", ("getCurrentVersion().name()", "getCurrentVersion().getName()"),
     ("new GameConfig.QuickPlayData(null, GameConfig.QuickPlayVariant.DISABLED)", "new GameConfig.QuickPlayData(null, null, null, null)"))
ours("com/mojang/blaze3d/font/TrueTypeGlyphProvider", ("writeToTexture(sheet, picture, 0, 0, x, y,", "writeToTexture(sheet, picture, 0, x, y,"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.6", "1.21.5"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21.6"', '"made_in_1.21.5"'))
ours("net/minecraft/network/syncher/EntityDataLayout", ('		COUNTS.put("net.minecraft.world.entity.decoration.HangingEntity", 1);\n', ""))  # came with 1.21.6

# there are no Realms of Mojang here, so there is nothing to ask and nothing to complain about
edit("com/mojang/realmsclient/client/RealmsClient", ("	private Set<String> fetchFeatureFlags() {\n", "	private Set<String> fetchFeatureFlags() {\n		if (true) {\n			return Set.of();\n		}\n\n"))

ours("eaglercraftonline/voice/Flat", ("net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,", "net.minecraft.client.renderer.RenderType::guiTextured,"))
finish()
