#!/usr/bin/env python3
"""1.16.5: all edits of 1.17 (edits_117.py), except where the game is different. Those are here.
It is the first version without shaders of its own: see FixedFunction.java for the old OpenGL.

Usage: python3 -I scripts/edits_1165.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
SCREENS = "net/minecraft/client/gui/screens/"
SPRITE = "net/minecraft/client/renderer/texture/TextureAtlasSprite"


def before(name, *pairs):
    """Other words for the same thing: gives a file the names it has in 1.17, so that the edits below find their places."""
    f = R / (name + ".java")
    s = f.read_text()
    for a, b in pairs:
        if a not in s:
            sys.exit(f"{name}: not there: {a[:120]!r}")
        s = s.replace(a, b)
    f.write_text(s)


ADD = ("this.addButton(", "this.addRenderableWidget(")
begin()

before("com/mojang/blaze3d/platform/InputConstants", ("glfwRawMouseMotionSupported;", "GLFW_RAW_MOUSE_MOTION_SUPPORTED;"), ("glfwRawMouseMotionSupported =", "GLFW_RAW_MOUSE_MOTION_SUPPORTED ="), ("return glfwRawMouseMotionSupported", "return GLFW_RAW_MOUSE_MOTION_SUPPORTED"))
before("com/mojang/blaze3d/platform/GLX", ("		try {\n			Processor[]", "		try {\n			CentralProcessor[]"), ("import oshi.hardware.Processor;", "import oshi.hardware.CentralProcessor;"))
before("com/mojang/blaze3d/platform/TextureUtil", ("		if (v0 instanceof FileInputStream) {\n			FileInputStream v1 = (FileInputStream)v0;\n", "		if (v0 instanceof FileInputStream v1) {\n"))
before(SCREENS + "multiplayer/JoinMultiplayerScreen", ADD)
before(SCREENS + "worldselection/EditWorldScreen", ADD)
before(SCREENS + "PauseScreen", ADD)
before(SCREENS + "multiplayer/ServerSelectionList", ("this.onlineServers.forEach(this::addEntry);", "this.onlineServers.forEach(v1 -> this.addEntry(v1));"))

other("net/minecraft/client/renderer/CubeMap", "		for (int v9 = 0; v9 < 4", swap(("v9", "v7")))
other("net/minecraft/Util", ".orElseThrow(", None)
other(MC, "		if (v7 < Option.FRAMERATE_LIMIT.getMaxValue()) {\n", swap(("v7", "v6")))
MENU = "						this.selfTest();\n					}\n				}),\n"
other(MC, "						this.selfTest();\n", lambda o, n: (MENU, MENU.replace("				}),\n", "\n					net.lax1dude.eaglercraft.v1_8.internal.PlatformBootSignal.menuReady();\n				}),\n")))
other(MC, "this.<CompletableFuture<Void>>submit(this::reloadResourcePacks)", None)
other(MC, "			&& !this.singleplayerServer.isPublished();\n", swap(("this.pause != v8", "this.pause != v7")))
skip('cut("net/minecraft/SystemReport"', 'cut("net/minecraft/util/profiling/metrics/profiling/ServerMetricsSamplersProvider"', 'for name in ("com/mojang/blaze3d/preprocessor/GlslPreprocessor"')
other(SCREENS + "TitleScreen", "		if (this.minecraft.options.realmsNotifications", lambda o, n: (
    "		if (this.minecraft.options.realmsNotifications && !this.realmsNotificationsInitialized) {\n			RealmsBridge v2 = new RealmsBridge();\n			this.realmsNotificationsScreen = v2.getNotificationScreen(this);\n			this.realmsNotificationsInitialized = true;\n		}\n\n", ""))
other("net/minecraft/client/player/LocalPlayer", "		if (this.level.hasChunkAt(", swap(("this.getBlockX(), this.getBlockZ()", "new BlockPos(this.getX(), 0.0, this.getZ())")))
other("net/minecraft/server/network/ServerGamePacketListenerImpl", "	private void handleChat(TextFilter", swap(("handleChat(TextFilter.FilteredText v0)", "handleChat(String v0)"), ("v0.getRaw()", "v0")))
other("net/minecraft/client/server/IntegratedServer", "	public boolean publishServer(", swap(("@Nullable GameType", "GameType")))
other("net/minecraft/client/gui/Gui", "			if (!this.minecraft.options.keyPlayerList.isDown()", swap(("v25", "v24")))
gone("net/minecraft/client/multiplayer/resolver/ServerNameResolver", "net/minecraft/client/multiplayer/resolver/ServerAddress", "net/minecraft/util/ThreadingDetector")
other("net/minecraft/network/Connection", "		final Connection v2 = new Connection(PacketFlow.CLIENTBOUND);\n", lambda o, n: (
    "	public static Connection connectToServer(InetAddress v0, int v1, boolean v2) {\n", """	/** 1.17 has this. Through the player's Wisp region. */
	public static Connection connectToServer(java.net.InetSocketAddress v0, boolean v1) {
		final Connection v2 = new Connection(PacketFlow.CLIENTBOUND);
		""" + HOSTED + """WispTcp.connect(v0, pipeline -> {
			Connection.configureSerialization(pipeline, PacketFlow.CLIENTBOUND);
			pipeline.addLast("packet_handler", v2);
		}).syncUninterruptibly();
		return v2;
	}

	public static Connection connectToServer(InetAddress v0, int v1, boolean v2) {
"""))
other("net/minecraft/client/multiplayer/ServerStatusPinger", "	void pingLegacyServer(", swap(("	void pingLegacyServer(final InetSocketAddress v0, final ServerData v1)", "	private void pingLegacyServer(final ServerData v0)")))
other("net/minecraft/server/level/ServerLevel", ".sorted(Comparator.comparing(Entry::getIntValue)", None)
other(SPRITE, "				if (vw1 != vw2) {\n", lambda o, n: (
    "			if (v0 != v2 && v2 >= 0 && v2 < this.getFrameCount()) {\n", "			if (v0 != v2 && v2 >= 0 && v2 < this.getFrameCount() && this.eoSeen()) {\n"))
other(SPRITE, "			} else if (this.interpolationData != null) {", lambda o, n: ("		} else if (this.interpolationData != null) {", "		} else if (this.interpolationData != null && this.eoSeen()) {"))
other(SPRITE, "		int getFrameX(int vw0) {\n", lambda o, n: (
    "	public void cycleFrames() {\n", "	private boolean eoSeen() {\n		return this.eoWorld == " + HOSTED + "EaglerHosted.world;\n	}\n\n	public void cycleFrames() {\n"))
other("com/mojang/blaze3d/vertex/VertexConsumer", "		float[] v9 = ", lambda o, n: ("		int[] v9 = v1.getVertices();\n		Vec3i v10 = v1.getDirection().getNormal();\n		Vector3f v11 =", "		v1.eoUse();\n		int[] v9 = v1.getVertices();\n		Vec3i v10 = v1.getDirection().getNormal();\n		Vector3f v11 ="))
other("net/minecraft/world/level/chunk/storage/IOWorker", '				LOGGER.error("Failed to close storage"', swap(("var2", "var3")))
other(SCREENS + "packs/PackSelectionScreen", '				new TranslatableComponent("pack.openFolder")', lambda o, n: (
    '				new TranslatableComponent("pack.openFolder"),\n				v0 -> Util.getPlatform().openFile(this.packDir),\n				(v0, v1, v2, v3) -> this.renderTooltip(v1, DIRECTORY_BUTTON_TOOLTIP, v2, v3)\n',
    '				Component.literal("Import Pack"),\n				v0 -> this.minecraft.setScreen(new eaglercraftonline.ImportPackScreen(this, this.packDir.toPath()))\n'))
other("com/mojang/blaze3d/vertex/VertexFormat", "				return (vw0 & 0xFF00)", None)
other("com/mojang/blaze3d/systems/RenderSystem", "		private VertexFormat.IndexType type", None)
other("net/minecraft/server/MinecraftServer", "GraphicsEnvironment.isHeadless()", None)
other("net/minecraft/server/network/ServerConnectionListener", "	final List<Connection> connections", swap(("	final List<Connection> connections", "	private final List<Connection> connections")))
# the land ahead (B-910): older words
LISTENER = "net/minecraft/server/network/ServerGamePacketListenerImpl"
other(LISTENER, "					float v6 = Mth.wrapDegrees(v0.getXRot(this.player.getXRot()));\n					if (this.player.isPassenger()) {", lambda o, n: (
    "					if (this.player.isPassenger()) {\n						this.player.absMoveTo(this.player.getX(), this.player.getY(), this.player.getZ(), v0.getYRot(this.player.yRot),",
    """					if (!this.player.isPassenger() && !this.eoLandReady(this.player, v0.getX(this.player.getX()), v0.getZ(this.player.getZ()))) {
						this.player.yRot = v0.getYRot(this.player.yRot);
						this.player.xRot = v0.getXRot(this.player.xRot);
						if (!Double.isNaN(v0.getX(Double.NaN))) { // it says a place too; the camera stays free
							this.teleport(this.player.getX(), this.player.getY(), this.player.getZ(), this.player.yRot, this.player.xRot,
								java.util.EnumSet.of(ClientboundPlayerPositionPacket.RelativeArgument.Y_ROT, ClientboundPlayerPositionPacket.RelativeArgument.X_ROT));
						}
						return;
					}

					if (this.player.isPassenger()) {
						this.player.absMoveTo(this.player.getX(), this.player.getY(), this.player.getZ(), v0.getYRot(this.player.yRot),"""))
other(LISTENER, "	private static boolean containsInvalidValues(", lambda o, n: (
    o + "ServerboundMovePlayerPacket v0) {\n", n.replace("Mth.", "net.minecraft.util.Mth.") + "ServerboundMovePlayerPacket v0) {\n"))
other("net/minecraft/client/model/PlayerModel", "		this.slim = v1;", None)
skip('edit("net/minecraft/client/model/geom/LayerDefinitions"')
LR = "net/minecraft/client/renderer/LevelRenderer"
other(LR, "		this.level = v0;\n		if (v0 != null) {\n			this.renderChunks.ensure", lambda o, n: (o.replace("this.renderChunks.ensureCapacity(", "this.allChanged();\n"), n.replace("this.renderChunks.ensureCapacity(", "this.allChanged();\n")))
other(LR, "			this.graphicsChanged();\n			this.level.clearTintCaches();", lambda o, n: ("			this.level.clearTintCaches();\n", "			this.level.clearTintCaches();\n			eaglercraftonline.Terrain.everything();\n"))
# no shader of its own for the chunks here: see draw() in Terrain
other(LR, "		while (v11 ? v12.hasNext() : v12.hasPrevious()) {", lambda o, n: (
    "		while (v10 ? v11.hasNext() : v11.hasPrevious()) {\n", "		boolean eoDrawn = eaglercraftonline.Terrain.draw(v0, v1, this.format, v2, v3, v4);\n		while (!eoDrawn && (v10 ? v11.hasNext() : v11.hasPrevious())) {\n"))
other(LR, "	static class RenderChunkInfo {", lambda o, n: (
    "	class RenderChunkInfo {\n		private final ChunkRenderDispatcher.RenderChunk chunk;\n", "	public class RenderChunkInfo {\n		public final ChunkRenderDispatcher.RenderChunk chunk;\n"))
other("net/minecraft/client/resources/model/WeightedBakedModel", "	private final List<WeightedEntry", lambda o, n: (
    "	private final List<WeightedBakedModel.WeightedModel> list;\n", """	private final List<WeightedBakedModel.WeightedModel> list;

	public int eoCount() {
		return this.list.size();
	}

	public BakedModel eoModel(int i) {
		return this.list.get(i).model;
	}

	public int eoWeight(int i) {
		return this.list.get(i).eoWeight();
	}

"""))
other("net/minecraft/client/renderer/texture/SimpleTexture", "					NativeImage vw3 = NativeImage.read(", lambda o, n: (o[1:], n.replace("\n	", "\n")[1:]))
other("net/minecraft/client/renderer/chunk/ChunkRenderDispatcher", "		public boolean resortTransparency(", swap(("b.getFirst().vertexBufferSize()", "b.getFirst().vertexCount() * b.getFirst().format().getVertexSize()")))
other("net/minecraft/client/model/geom/ModelPart", "	public void setPos(float v0, float v1, float v2) {", None)
other("ours eaglercraftonline/MenuPlayer", "	private static Component name() {", lambda o, n: (o, "	/** The shapes of players are made by hand here, they are always there. */\n	public static boolean ready() {\n		return true;\n	}\n\n" + o))
# --- client mods, emotes, voice chat
MODS = "eaglercraftonline.mods.Mods."
GUI = "net/minecraft/client/gui/Gui"
ICONS = "				this.minecraft.getTextureManager().bind(GUI_ICONS_LOCATION);\n"
other(GUI, "			v0.pushPose();\n			v0.translate(0.0, this.screenHeight - 48", lambda o, n: tuple(
    x + "			RenderSystem.enableBlend();\n			RenderSystem.defaultBlendFunc();\n			RenderSystem.disableAlphaTest();\n			RenderSystem.pushMatrix();\n			RenderSystem.translatef(0.0F, this.screenHeight - 48, 0.0F);\n"
    for x in ("", "			eaglercraftonline.Room.draw(v0);\n")))
other(GUI, "			this.renderHearts(v0, v1, v8,", lambda o, n: ("			LivingEntity v29 = this.getPlayerVehicleWithHealth();\n",
    f"			if ({MODS}APPLE_SKIN.isOn()) {{\n				{MODS}APPLE_SKIN.health(v0, v1, v8, v10, v14);\n{ICONS}			}}\n\n			LivingEntity v29 = this.getPlayerVehicleWithHealth();\n"))
other(GUI, "				v16 -= 10;\n", swap(("					RenderSystem.enableBlend();\n", "	" + ICONS)))
other(GUI, "					this.blit(v0, (this.screenWidth - 15) / 2,", swap(("RenderSystem.setShaderTexture(0, GUI_ICONS_LOCATION);", "this.minecraft.getTextureManager().bind(GUI_ICONS_LOCATION);")))
other("net/minecraft/client/multiplayer/MultiPlayerGameMode", "		this.ensureHasSentCarriedItem();\n		this.connection.send(ServerboundInteractPacket", swap(("ServerboundInteractPacket.createAttackPacket(", "new ServerboundInteractPacket(v1, v0.isShiftKeyDown()));\n		if (this.localPlayerMode != GameType.SPECTATOR) {\n			v0.attack(")))
other("net/minecraft/client/MouseHandler", "				this.minecraft.player.turn(v7,", swap(("v7, v8 * v13", "v6, v7 * v10")))
other("net/minecraft/client/renderer/GameRenderer", "0.85714287F);", lambda o, n: ("				v3 = v3 * 60.0 / 70.0;\n			}\n\n			return v3;\n", f"				v3 = v3 * 60.0 / 70.0;\n			}}\n\n			return v3 * {MODS}ZOOM.factor();\n"))
for name, much in (("glint_texturing", "8.0F"), ("entity_glint_texturing", "0.16F")):
    other("net/minecraft/client/renderer/RenderStateShard", f'		"{name}"', lambda o, n, name=name, much=much: (
        f'		"{name}", () -> setupGlintTexturing({much}), () -> {{\n', f'		"{name}", () -> {{\n			setupGlintTexturing({much});\n			{MODS}GLINT.begin();\n		}}, () -> {{\n			{MODS}GLINT.end();\n'))
other("net/minecraft/client/renderer/entity/ItemRenderer", "				if (v0.is(Items.COMPASS)", swap(("v0.is(Items.COMPASS)", "v0.getItem() == Items.COMPASS")))
HAND = "net/minecraft/client/renderer/ItemInHandRenderer"
other(HAND, "		if (!v0.isScoping()) {\n", lambda o, n: ("		boolean v10 = v3 == InteractionHand.MAIN_HAND;\n", f"		if (v3 == InteractionHand.OFF_HAND && {MODS}OLD.hides(v0, v5)) {{\n			return;\n		}}\n\n		boolean v10 = v3 == InteractionHand.MAIN_HAND;\n"))
for start in ("				boolean v23 = v11 == HumanoidArm.RIGHT;\n", "							this.applyEatTransform(", "							this.applyItemArmTransform(v7, v11, v6);\n							v7.translate(v24 * -0.2785682F"):
    other(HAND, start, lambda o, n: tuple(x[1:].replace("\n	", "\n") for x in (o, n)))
other("net/minecraft/client/Options", '		this.lastMpIp = v0.process("lastServer"', lambda o, n: ('					if ("lastServer".equals(v3)) {\n', """					if ("emoteSlices".equals(v3)) {
						this.emoteSlices = v4;
					}

					if ("emotesMet".equals(v3)) {
						this.emotesMet = v4;
					}

					if ("emoteFirstPerson".equals(v3)) {
						this.emoteFirstPerson = "true".equals(v4);
					}

					if ("lastServer".equals(v3)) {
"""))
other("net/minecraft/client/renderer/GameRenderer", "				if (!this.minecraft.options.hideGui || this.minecraft.screen != null) {\n", lambda o, n: tuple(
    x.replace("					this.renderItemActivationAnimation(", "					RenderSystem.defaultAlphaFunc();\n").replace("EmoteWheel.draw(v8)", "EmoteWheel.draw(v6)") for x in (o, n)))
other("net/minecraft/client/model/geom/ModelPart", "	private final List<ModelPart.Cube> cubes;", lambda o, n: ("	private final ObjectList<ModelPart.Cube> cubes =", "	public final ObjectList<ModelPart.Cube> cubes ="))
for how, mod in (("toggleCrouch", "SNEAK"), ("toggleSprint", "SPRINT")):
    other("net/minecraft/client/Option", f"(v0, v1, v2) -> v0.{how} = v2", lambda o, n, how=how, mod=mod: (
        f"(v0, v1) -> v0.{how} = !v0.{how},\n", f"(v0, v1) -> {{\n			v0.{how} = !v0.{how};\n			{MODS}option({MODS}{mod}, v0.{how});\n		}},\n"))
other("net/minecraft/world/level/lighting/SkyLightEngine", "			if (v3.getValue() >= 15) {", lambda o, n: (o.replace("\n\t", "\n\t\t").replace("\t\t\tif (v3", "\t\t\t\tif (v3", 1), n.replace("\n\t", "\n\t\t").replace("\t\t\tint thick", "\t\t\t\tint thick", 1)))
other("net/minecraft/client/model/PlayerModel", "		this.ear.x = 0.0F;\n", swap(("this.ear.setRotation(0.0F, 0.0F, 0.0F);", "this.ear.xRot = this.ear.yRot = this.ear.zRot = 0.0F;")))
base("1.17")
edit("net/minecraft/client/Options", ('			v0.println("lastServer:" + this.lastMpIp);\n', '			v0.println("lastServer:" + this.lastMpIp);\n			v0.println("emoteSlices:" + this.emoteSlices);\n			v0.println("emotesMet:" + this.emotesMet);\n			v0.println("emoteFirstPerson:" + this.emoteFirstPerson);\n'))
edit(SCREENS + "Screen", ("	protected <T extends GuiEventListener> T addWidget(T v0) {\n", "	protected void removeWidget(GuiEventListener v0) {\n		this.buttons.remove(v0);\n		this.children.remove(v0);\n	}\n\n	protected <T extends GuiEventListener> T addWidget(T v0) {\n"))
rename("eaglercraftonline/mods/game/OldAnimations", ("e.getUseItem().is(Items.SHIELD)", "e.getUseItem().getItem() == Items.SHIELD"), ("s.is(Items.SHIELD)", "s.getItem() == Items.SHIELD"))
ours("eaglercraftonline/emotes/Picture",
     ("import net.minecraft.client.model.geom.EntityModelSet;\nimport net.minecraft.client.model.geom.ModelLayers;\n", ""), ("			EntityModelSet m = mc.getEntityModels();\n", ""),
     ("m.bakeLayer(ModelLayers.PLAYER), false", "0.0F, false"), ("m.bakeLayer(ModelLayers.PLAYER_SLIM), true", "0.0F, true"),
     ("		Lighting.setupForEntityInInventory();\n", """		// the light from the front, as in 1.17
		com.mojang.math.Matrix4f straight = new com.mojang.math.Matrix4f();
		straight.setIdentity();
		Vector3f one = new Vector3f(0.2F, -1.0F, -1.0F), two = new Vector3f(-0.2F, -1.0F, 0.0F);
		one.normalize();
		two.normalize();
		RenderSystem.setupLevelDiffuseLighting(one, two, straight);
"""),
     ("		if (light < 1.0F) {\n			Flat.g.flush();\n			RenderSystem.setShaderColor(light, light, light, 1.0F);\n		}\n", ""),
     ("		if (light < 1.0F) {\n			Flat.g.flush();\n			RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);\n		}\n", ""),
     ("OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);", "OverlayTexture.NO_OVERLAY, light, light, light, 1.0F);"))
rename("eaglercraftonline/emotes/Picture", ("on.isModelPartEnabled(", "on.getModelParts().contains("))
ours("net/minecraft/client/renderer/ThickLines", ("DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES,", "DefaultVertexFormat.POSITION_COLOR, 1,"), ("				.setShaderState(RENDERTYPE_LINES_SHADER)\n", ""), ("import com.mojang.blaze3d.vertex.VertexFormat;\n", ""))
ours("net/minecraft/client/renderer/GuiBoxes", ("VertexFormat.Mode.QUADS,", "7,"), ("			.setShaderState(POSITION_COLOR_SHADER)\n", ""), ("import com.mojang.blaze3d.vertex.VertexFormat;\n", ""))
rename("eaglercraftonline/mods/game/Hitboxes", (".normal(p.last().normal(), x, y, z)", ""))
ours("eaglercraftonline/mods/game/Glint",
     ("		RenderSystem.setShaderTexture(0, this.gray[i].getId());\n		RenderSystem.setShaderColor(this.part(16), this.part(8), this.part(0), 1.0F);\n", "		RenderSystem.bindTexture(this.gray[i].getId());\n		RenderSystem.color4f(this.part(16), this.part(8), this.part(0), 1.0F);\n"),
     ("RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);", "RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);"))
edit("net/minecraft/util/WeighedRandom", ("		protected final int weight;\n", "		protected final int weight;\n\n		public int eoWeight() {\n			return this.weight;\n		}\n\n"))
ours("eaglercraftonline/TerrainTables", ("		@Override\n		public int getHeight() {\n			return 384;\n		}\n\n		@Override\n		public int getMinBuildHeight() {\n			return -64;\n		}\n", ""))
ours("eaglercraftonline/MenuPlayer", ("Minecraft.getInstance().getEntityModels(), ", ""))
rename("eaglercraftonline/Terrain", ("level.getMinSection()", "0"), ("level.getMaxSection()", "16"), ("level.getSectionsCount()", "16"))
ours("eaglercraftonline/TerrainTables", ("Minecraft.getInstance().getBlockEntityRenderDispatcher()", "net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher.instance"))
ours("eaglercraftonline/TerrainTables", ("for (var v : w.eoVariants()) {", "for (int v = 0; v < w.eoCount(); ++v) {"), ("v.getData() instanceof SimpleBakedModel", "w.eoModel(v) instanceof SimpleBakedModel"),
     ("v.getWeight().asInt(), shape(v.getData(), s)", "w.eoWeight(v), shape(w.eoModel(v), s)"))
ours("eaglercraftonline/Terrain", ("__eoTerrain && g && __eoTerrain.start(g)", "__eoTerrain && g && (__eoTerrain.fixed = true) && __eoTerrain.start(g)"),
     ('	@JSBody(params = { "layer", "x", "y", "z" }, script = "__eoTerrain.draw(layer, x, y, z);")\n	private static native void draw(int layer, double x, double y, double z);\n',
      """	@JSBody(params = { "layer" }, script = "__eoTerrain.from(layer);")
	private static native void from(int layer);

	@JSBody(params = { "x", "y", "z" }, script = "return __eoTerrain.step(x, y, z);")
	private static native boolean step(double x, double y, double z);

	@JSBody(params = { "i" }, script = "return i === 0 ? __eoTerrain.dx : i === 1 ? __eoTerrain.dy : __eoTerrain.dz;")
	private static native double where(int i);

	@JSBody(params = {}, script = "__eoTerrain.stroke();")
	private static native void stroke();
"""),
     ("	/** Draws one layer. The game has set up its shader, textures and blending. */\n	public static boolean draw(RenderType t, double x, double y, double z) {\n		if (state <= 0) return false;\n		draw(layer(t), x, y, z);\n		return true;\n	}\n",
      """	/** Draws one layer. The game has set up its textures and blending; where a region is goes into the old matrix. */
	public static boolean draw(RenderType t, com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexFormat format, double x, double y, double z) {
		if (state <= 0) return false;
		format.setupBufferState(0L);
		from(layer(t));
		while (step(x, y, z)) {
			pose.pushPose();
			pose.translate(where(0), where(1), where(2));
			com.mojang.blaze3d.systems.RenderSystem.pushMatrix();
			com.mojang.blaze3d.systems.RenderSystem.loadIdentity();
			com.mojang.blaze3d.systems.RenderSystem.multMatrix(pose.last().pose());
			org.lwjgl.opengl.GL11.glDrawArrays(-1, 0, 0); // sets up the shader, see FixedFunction.lend
			stroke();
			com.mojang.blaze3d.systems.RenderSystem.popMatrix();
			pose.popPose();
		}
		return true;
	}
"""))

# looking for mobs around the player reaches 2 blocks further, and until 1.16.5 it waits for the land there (B-910)
edit(LISTENER, ("double r = who.getBbWidth() / 2.0 + 1.01;", "double r = who.getBbWidth() / 2.0 + 3.01;"))

edit(SPRITE, ("RenderSystem.recordRenderCall(() -> v0x.uploadInterpolatedFrame());", "RenderSystem.recordRenderCall(() -> this.interpolationData.uploadInterpolatedFrame());"))  # decompiler
edit("net/minecraft/client/renderer/block/model/BakedQuad", ("	public int[] getVertices() {\n", "	public void eoUse() {\n		this.sprite.eoUse();\n	}\n\n	public int[] getVertices() {\n"))

# --- the old OpenGL
edit("com/mojang/blaze3d/platform/GlStateManager",
     ("MATRIX_BUFFER = GLX.make(MemoryUtil.memAllocFloat(16), v0 -> DebugMemoryUntracker.untrack(MemoryUtil.memAddress(v0)));", "MATRIX_BUFFER = MemoryTracker.createFloatBuffer(16);"),
     ("	private static final GlStateManager.StencilState STENCIL = new GlStateManager.StencilState();\n", "	private static final GlStateManager.StencilState STENCIL = new GlStateManager.StencilState();\n\n	static {\n		GL11.glLineWidth(1.0F); // starts FixedFunction, before the first state is set\n	}\n\n"))

# TeaVM's FloatBuffer.put(FloatBuffer) reads from the place it should write to (B-1201). And colors must not go through decimal numbers:
# white is no valid one and came out blue. So whole quads are moved as whole numbers.
edit("com/mojang/blaze3d/vertex/BufferBuilder",
     ("		FloatBuffer v10 = MemoryTracker.createFloatBuffer(this.format.getIntegerSize() * 4);\n", ""),
     ("				this.limitToVertex(v3, v12);\n				((Buffer)v10).clear();\n				v10.put(v3);\n", "				int[] v10 = this.eoQuad(v12);\n"),
     ("					this.limitToVertex(v3, v14);\n					FloatBuffer v15 = v3.slice();\n					this.limitToVertex(v3, v13);\n					v3.put(v15);\n", "					this.eoQuad(v13, this.eoQuad(v14));\n"),
     ("				this.limitToVertex(v3, v11);\n				((Buffer)v10).flip();\n				v3.put(v10);\n", "				this.eoQuad(v11, v10);\n"),
     ("	public void sortQuads(float v0, float v1, float v2) {\n", """	private int[] eoQuad(int quad) {
		int[] out = new int[this.format.getVertexSize()];

		for (int i = 0; i < out.length; i++) {
			out[i] = this.buffer.getInt(this.totalRenderedBytes + (quad * out.length + i) * 4);
		}

		return out;
	}

	private void eoQuad(int quad, int[] from) {
		for (int i = 0; i < from.length; i++) {
			this.buffer.putInt(this.totalRenderedBytes + (quad * from.length + i) * 4, from[i]);
		}
	}

	public void sortQuads(float v0, float v1, float v2) {
"""))
edit("com/mojang/blaze3d/vertex/BufferUploader",
     ("			v2.setupBufferState(MemoryUtil.memAddress(v0));\n			GlStateManager._drawArrays(v1, 0, v3);\n", "			" + HOSTED + "EaglerHosted.vertices = v0;\n			v2.setupBufferState(0L);\n			GlStateManager._drawArrays(v1, 0, v3);\n"),
     ("import org.lwjgl.system.MemoryUtil;\n", ""))

# --- small differences for our own files: what 1.17 has and they use
edit(SCREENS + "Screen",
     ("	protected final List<AbstractWidget> buttons = Lists.newArrayList();\n", "	protected final List<AbstractWidget> buttons = Lists.newArrayList();\n	private final List<net.minecraft.client.gui.components.AbstractSelectionList<?>> eoLists = Lists.newArrayList();\n"),
     ("		for (int v4 = 0; v4 < this.buttons.size(); v4++) {\n", "		for (net.minecraft.client.gui.components.AbstractSelectionList<?> v5 : this.eoLists) {\n			v5.render(v0, v1, v2, v3);\n		}\n\n		for (int v4 = 0; v4 < this.buttons.size(); v4++) {\n"),
     ("		this.buttons.clear();\n		this.children.clear();\n		this.setFocused(null);\n", "		this.clearWidgets();\n		this.setFocused(null);\n"),
     ("	@Override\n	protected void rebuildWidgets() {\n", "	protected void rebuildWidgets() {\n"),
     ("	protected <T extends AbstractWidget> T addButton(T v0) {\n", """	/** 1.17 has these. */
	protected <T extends AbstractWidget> T addRenderableWidget(T v0) {
		return this.addButton(v0);
	}

	protected <T extends net.minecraft.client.gui.components.AbstractSelectionList<?>> T addRenderableWidget(T v0) {
		this.eoLists.add(v0);
		return this.addWidget(v0);
	}

	protected void clearWidgets() {
		this.buttons.clear();
		this.children.clear();
		this.eoLists.clear();
	}

	protected <T extends AbstractWidget> T addButton(T v0) {
"""))
edit("net/minecraft/client/gui/components/AbstractWidget",
     ("	public boolean isHovered() {\n", "	public boolean isActive() {\n		return this.visible && this.active;\n	}\n\n	public void updateNarration(net.minecraft.client.gui.narration.NarrationElementOutput v0) {\n	}\n\n	protected void defaultButtonNarrationText(net.minecraft.client.gui.narration.NarrationElementOutput v0) {\n	}\n\n	public boolean isHovered() {\n"))
# what a line of a list says, for the screen reader. Our own lists and the tests read it
edit("net/minecraft/client/gui/components/ObjectSelectionList",
     ("extends AbstractSelectionList.Entry<E> {\n", "extends AbstractSelectionList.Entry<E> {\n		public net.minecraft.network.chat.Component getNarration() {\n			return net.minecraft.network.chat.TextComponent.EMPTY;\n		}\n\n"))
SAYS = "\n{t}	@Override\n{t}	public net.minecraft.network.chat.Component getNarration() {{\n{t}		return new net.minecraft.network.chat.TranslatableComponent(\"narrator.select\", {what});\n{t}	}}\n"
for name, entry, what in ((SCREENS + "worldselection/WorldSelectionList", "	public final class WorldListEntry extends ObjectSelectionList.Entry<WorldSelectionList.WorldListEntry> implements AutoCloseable {\n", "this.summary.getLevelName() + \", \" + this.summary.getWorldVersionName().getString()"),
                          (SCREENS + "multiplayer/ServerSelectionList", "	public class OnlineServerEntry extends ServerSelectionList.Entry {\n", "this.serverData.name"),
                          (SCREENS + "packs/TransferableSelectionList", "	public static class PackEntry extends ObjectSelectionList.Entry<TransferableSelectionList.PackEntry> {\n", "this.pack.getTitle()"),
                          (SCREENS + "LanguageSelectScreen", "		public class Entry extends ObjectSelectionList.Entry<LanguageSelectScreen.LanguageSelectionList.Entry> {\n", "this.language.toString()"),
                          (SCREENS + "PresetFlatWorldScreen", "		public class Entry extends ObjectSelectionList.Entry<PresetFlatWorldScreen.PresetsList.Entry> {\n", "\"\"")):
    edit(name, (entry, entry + SAYS.format(t=entry[:len(entry) - len(entry.lstrip("\t"))], what=what)[1:]))
edit("net/minecraft/network/chat/Style",
     ("	public Style withColor(@Nullable ChatFormatting v0) {\n", "	public Style withColor(int v0) {\n		return this.withColor(TextColor.fromRgb(v0));\n	}\n\n	public Style withStrikethrough(Boolean v0) {\n		return new Style(this.color, this.bold, this.italic, this.underlined, v0, this.obfuscated, this.clickEvent, this.hoverEvent, this.insertion, this.font);\n	}\n\n	public Style withObfuscated(Boolean v0) {\n		return new Style(this.color, this.bold, this.italic, this.underlined, this.strikethrough, v0, this.clickEvent, this.hoverEvent, this.insertion, this.font);\n	}\n\n	public Style withColor(@Nullable ChatFormatting v0) {\n"))
edit("net/minecraft/SharedConstants", ("	public static GameVersion getCurrentVersion() {\n", "	/** 1.17 has this. Here the version is read at the first question. */\n	public static void tryDetectVersion() {\n		getCurrentVersion();\n	}\n\n	public static GameVersion getCurrentVersion() {\n"))
edit("net/minecraft/network/protocol/PacketFlow",
     ("	CLIENTBOUND;\n", "	CLIENTBOUND;\n\n	public PacketFlow getOpposite() {\n		return this == CLIENTBOUND ? SERVERBOUND : CLIENTBOUND;\n	}\n"))
edit("net/minecraft/world/entity/Entity",
     ("	public BlockPos blockPosition() {\n", """	public float getYRot() {
		return this.yRot;
	}

	public float getXRot() {
		return this.xRot;
	}

	public boolean isRemoved() {
		return this.removed;
	}

	public int getBlockX() {
		return Mth.floor(this.getX());
	}

	public int getBlockZ() {
		return Mth.floor(this.getZ());
	}

	public net.minecraft.world.level.ChunkPos chunkPosition() {
		return new net.minecraft.world.level.ChunkPos(this.blockPosition());
	}

	public BlockPos blockPosition() {
"""))
edit("net/minecraft/world/entity/player/Player",
     ("	public final Abilities abilities = new Abilities();\n", "	public final Abilities abilities = new Abilities();\n\n	public Abilities getAbilities() {\n		return this.abilities;\n	}\n\n	public Inventory getInventory() {\n		return this.inventory;\n	}\n"))
edit("net/minecraft/client/renderer/LevelRenderer", ("	protected int countRenderedChunks() {\n", "	public int countRenderedChunks() {\n"))
edit(SCREENS + "TitleScreen", ("import net.minecraft.network.chat.TranslatableComponent;\n", "import net.minecraft.network.chat.Component;\nimport net.minecraft.network.chat.TranslatableComponent;\n"))
edit(SCREENS + "PauseScreen", ("import net.minecraft.network.chat.TranslatableComponent;\n", "import net.minecraft.network.chat.Component;\nimport net.minecraft.network.chat.TranslatableComponent;\n"))

# --- decompiler: generics
edit("net/minecraft/client/renderer/entity/EntityRenderDispatcher", ("			return v2 != null ? v2 : this.defaultPlayerRenderer;\n", "			return (EntityRenderer<? super T>)(EntityRenderer<?>)(v2 != null ? v2 : this.defaultPlayerRenderer);\n"))
edit("net/minecraft/server/level/ServerLevel",
     ("		ClassInstanceMultiMap[] var2 = ", "		ClassInstanceMultiMap<Entity>[] var2 = "),
     (".sorted(Comparator.comparing(it.unimi.dsi.fastutil.objects.Object2IntMap.Entry::getIntValue).reversed())", ".sorted(Comparator.<it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<ResourceLocation>>comparingInt(it.unimi.dsi.fastutil.objects.Object2IntMap.Entry::getIntValue).reversed())"))
# closing the world waits for land that is still being made. Says in the log for what, and gives up when nothing has moved for a minute (B-1215)
edit("net/minecraft/server/level/ChunkMap",
     ("						this.mainThreadExecutor.managedBlock(v1x::isDone);\n", "						if (!this.eoReadyToSave(v0x, v1x)) {\n							return v0x.getFullChunk();\n						}\n"),
     ("	protected void saveAllChunks(boolean v0) {\n", """	private boolean eoGaveUp;

	private boolean eoReadyToSave(ChunkHolder v0, CompletableFuture<ChunkAccess> v1) {
		long[] eoAt = { System.currentTimeMillis(), System.currentTimeMillis() };
		int[] eoSeen = { net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.ended };
		boolean[] eoStuck = { false };
		this.mainThreadExecutor.managedBlock(() -> {
			if (v1.isDone()) {
				return true;
			}

			long eoNow = System.currentTimeMillis();
			if (net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.ended != eoSeen[0]) {
				eoSeen[0] = net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.ended;
				eoAt[0] = eoNow;
			}

			eoStuck[0] = eoNow - eoAt[0] > (this.eoGaveUp ? 2000L : 60000L);
			if (eoStuck[0] || eoNow - eoAt[1] > 15000L) {
				eoAt[1] = eoNow;
				LOGGER.warn("Closing: {} chunk {}, {}; {}", eoStuck[0] ? "nothing moves any more, not waiting for" : "still waiting for", v0.getPos(), v0.eoSay(), net.lax1dude.eaglercraft.v1_8.minecraft.GreenExecutor.times());
			}

			return eoStuck[0];
		});
		if (eoStuck[0]) {
			this.eoGaveUp = true;
			return false;
		}

		return true;
	}

	protected void saveAllChunks(boolean v0) {
"""))
edit("net/minecraft/server/level/ChunkHolder", ("	public CompletableFuture<ChunkAccess> getChunkToSave() {\n", """	/** For the log: what this chunk has (+), what it waits for (?), what was given up (x), from the first step to the last. */
	public String eoSay() {
		StringBuilder s = new StringBuilder("level " + this.ticketLevel + ", steps ");
		for (int i = 0; i < this.futures.length(); i++) {
			CompletableFuture<?> f = this.futures.get(i);
			s.append(f == null ? '-' : !f.isDone() ? '?' : ((Either<?, ?>)f.join()).left().isPresent() ? '+' : 'x');
		}
		return s + ", full " + this.fullChunkFuture.isDone() + ", ticking " + this.tickingChunkFuture.isDone() + ", entities " + this.entityTickingChunkFuture.isDone();
	}

	public CompletableFuture<ChunkAccess> getChunkToSave() {
"""))
edit("net/minecraft/server/level/ChunkMap", ("					ClassInstanceMultiMap[] var6 = ", "					ClassInstanceMultiMap<Entity>[] var6 = "))

edit("net/minecraft/world/level/chunk/ChunkGenerator",
     ("SectionPos.sectionToBlockCoord(v15, 8), 0, SectionPos.sectionToBlockCoord(v16, 8)", "(v15 << 4) + 8, 0, (v16 << 4) + 8"))

edit("net/minecraft/world/level/chunk/PalettedContainer", ("			String v0 = Thread.getAllStackTraces()\n				.keySet()\n				.stream()\n", "			String v0 = java.util.stream.Stream.of(Thread.currentThread()) // a browser can't list the others\n"))

# --- servers
edit("net/minecraft/client/multiplayer/ServerAddress", ("			String[] v1 = v0.split(\":\");\n", "			v0 = " + HOSTED + "WispTcp.address(v0);\n			String[] v1 = v0.split(\":\");\n"),
     ("			if (v6 == 25565) {\n", "			if (v6 == 25565 && !" + HOSTED + "EaglerHosted.isActive()) { // WispTcp.find does it later, this one may be the thread that draws\n"))
edit(SCREENS + "ConnectScreen",
     ("					vw0 = InetAddress.getByName(v0);\n					ConnectScreen.this.connection = Connection.connectToServer(vw0, v1, ConnectScreen.this.minecraft.options.useNativeTransport());\n",
      "					ConnectScreen.this.connection = Connection.connectToServer(" + HOSTED + "WispTcp.find(v0, v1), false);\n"))
edit(SCREENS + "ConnectScreen",
     ("	private void connect(final String v0, final int v1) {\n", """	/** 1.17 has this. */
	public static void startConnecting(Screen v0, Minecraft v1, ServerAddress v2, ServerData v3) {
		ConnectScreen v4 = new ConnectScreen(v0, v1, v2.getHost(), v2.getPort());
		v1.setCurrentServer(v3);
		v1.setScreen(v4);
	}

	private void connect(final String v0, final int v1) {
"""))
edit("net/minecraft/client/multiplayer/ServerStatusPinger",
     ("Connection.connectToServer(InetAddress.getByName(v2.getHost()), v2.getPort(), false)", "Connection.connectToServer(" + HOSTED + "WispTcp.find(v2.getHost(), v2.getPort()), false)"))

ours("eaglercraftonline/RealmsScreen", ("import net.minecraft.client.multiplayer.resolver.ServerAddress;", "import net.minecraft.client.multiplayer.ServerAddress;"))
ours("net/minecraft/client/gui/GuiGraphics",
     ("		GuiComponent.drawString(this.pose, font, text, x, y, color);\n		return x + font.width(text);\n	}\n\n	public int drawString(Font font, String text, int x, int y, int color, boolean shadow)", "		font.drawShadow(this.pose, text, x, y, color);\n		return x + font.width(text);\n	}\n\n	public int drawString(Font font, String text, int x, int y, int color, boolean shadow)"),
     ("		RenderSystem.setShader(GameRenderer::getPositionTexShader);\n		RenderSystem.setShaderTexture(0, texture);\n		RenderSystem.setShaderColor(red, green, blue, alpha);\n", "		Minecraft.getInstance().getTextureManager().bind(texture);\n		RenderSystem.color4f(red, green, blue, alpha);\n"),
     ("RenderSystem.setShaderColor(r, g, b, a);", "RenderSystem.color4f(r, g, b, a);"),
     ("			managed = before;\n", "			managed = before;\n			if (!before) { // what the game draws next is used to this\n				RenderSystem.enableBlend();\n				RenderSystem.defaultBlendFunc();\n				RenderSystem.enableAlphaTest();\n				RenderSystem.enableDepthTest();\n				RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);\n			}\n"),
     ("		RenderSystem.getModelViewStack().pushPose();\n		RenderSystem.getModelViewStack().mulPoseMatrix(this.pose.last().pose());\n		RenderSystem.applyModelViewMatrix();\n", "		RenderSystem.pushMatrix();\n		RenderSystem.multMatrix(this.pose.last().pose());\n"),
     ("		RenderSystem.getModelViewStack().popPose();\n		RenderSystem.applyModelViewMatrix();\n", "		RenderSystem.popMatrix();\n"),
     ("import net.minecraft.client.renderer.GameRenderer;\n", ""))
GUARD = "eaglercraftonline/RealmGuard"
TITLES = "net.minecraft.network.protocol.game.ClientboundSetTitlesPacket"
ours(GUARD,
     *[(f"import net.minecraft.network.protocol.game.{c};\n", "") for c in ("ClientboundClearTitlesPacket", "ClientboundSetSubtitleTextPacket", "ClientboundSetTitleTextPacket", "ClientboundSetTitlesAnimationPacket")],
     ("		public Accounts() {\n		}\n\n		static Accounts load(CompoundTag tag) {\n			Accounts a = new Accounts();\n", "		public Accounts() {\n			super(\"eaglercraftonline_realm_accounts\");\n		}\n\n		@Override\n		public void load(CompoundTag tag) {\n			Accounts a = this;\n"),
     ("a.banned.add(banned.getString(i));\n			return a;\n", "a.banned.add(banned.getString(i));\n"),
     ("Tag.TAG_STRING", "8"), ("computeIfAbsent(Accounts::load, Accounts::new, ", "computeIfAbsent(Accounts::new, "),
     ("new ClientboundSetTitlesAnimationPacket(", "new " + TITLES + "("), ("new ClientboundSetSubtitleTextPacket(", "new " + TITLES + "(" + TITLES + ".Type.SUBTITLE, "),
     ("new ClientboundSetTitleTextPacket(", "new " + TITLES + "(" + TITLES + ".Type.TITLE, "), ("new ClientboundClearTitlesPacket(true)", "new " + TITLES + "(" + TITLES + ".Type.RESET, null)"))
DOLL = "net/lax1dude/eaglercraft/v1_8/profile/EaglerCapedSkinWidget"
ours(DOLL,
     ("import net.minecraft.client.model.geom.EntityModelSet;\nimport net.minecraft.client.model.geom.ModelLayers;\n", ""), ("int height, EntityModelSet models, ", "int height, "),
     ("models.bakeLayer(ModelLayers.PLAYER), false", "0.0F, false"), ("models.bakeLayer(ModelLayers.PLAYER_SLIM), true", "0.0F, true"),
     ("Lighting.setupForEntityInInventory();", "Lighting.setupFor3DItems();"), ("pose.mulPoseMatrix(", "pose.last().pose().multiply("))
# the light from the front, as in 1.17: with the light for blocks the face is nearly black
ours(DOLL, ("		g.flush();\n		Lighting.setupFor3DItems();\n		pose.last()", "		g.flush();\n		com.mojang.math.Matrix4f straight = new com.mojang.math.Matrix4f();\n		straight.setIdentity();\n		com.mojang.math.Vector3f one = new com.mojang.math.Vector3f(0.2F, -1.0F, -1.0F), two = new com.mojang.math.Vector3f(-0.2F, -1.0F, 0.0F);\n		one.normalize();\n		two.normalize();\n		com.mojang.blaze3d.systems.RenderSystem.setupLevelDiffuseLighting(one, two, straight);\n		pose.last()"))
f = OURS / "net/lax1dude/eaglercraft/v1_8/profile"
for name in ("EaglerProfileScreen", "EaglerCapeScreen"):
    s = (f / (name + ".java")).read_text()
    if "this.minecraft.getEntityModels()," not in s:
        sys.exit(name + ": the doll")
    (f / (name + ".java")).write_text(re.sub(r"this\.minecraft\.getEntityModels\(\),\s*", "", s))
ours("net/minecraft/client/main/WebMain", ("SharedConstants.tryDetectVersion();", "SharedConstants.getCurrentVersion();"), ("		BufferUploader.reset();\n", ""))
f = OURS / "com/mojang/realmsclient/util/RealmsTextureManager.java"
f.write_text(f.read_text().replace("RenderSystem.setShaderTexture(0, ", "net.minecraft.client.Minecraft.getInstance().getTextureManager().bind("))
ours("net/minecraft/client/gui/components/TestView", ("c.getMenu().getCarried()", "mc.player.inventory.getCarried()"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",
     ("new PackRepository(net.minecraft.server.packs.PackType.SERVER_DATA, new ServerPacksSource(),", "new PackRepository(new ServerPacksSource(),"),
     ("ServerResources.loadResources(packs.openAllSelected(), registries, ", "ServerResources.loadResources(packs.openAllSelected(), "),
     ("RegistryReadOps.createAndLoad(", "RegistryReadOps.create("), ("			cache.setExecutor(s);\n", ""),
     ('			say("spawn\\t" + p.x + "\\t" + p.z);\n', '			say("begin");\n			say("spawn\\t" + p.x + "\\t" + p.z);\n'),
     ("		@Override\n		public void start() {\n			say(\"begin\");\n		}\n\n", ""))
f = OURS / "net/lax1dude/eaglercraft/v1_8/minecraft/WispTcp.java"
s = f.read_text()
a = s.index("		return Optional.of(new ResolvedServerAddress() {\n")
s = s[:a] + "		return address;\n" + s[s.index("\n	}\n", s.index("asInetSocketAddress()")) + 1:]
for a, b in (("	public static Optional<ResolvedServerAddress> resolve(ServerAddress asked) {\n		String host = asked.getHost();\n		int port = asked.getPort();\n", "	public static InetSocketAddress find(String host, int port) throws java.net.UnknownHostException {\n"),
             ("import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;\nimport net.minecraft.client.multiplayer.resolver.ServerAddress;\n", "")):
    if s.count(a) != 1:
        sys.exit("WispTcp: " + a)
    s = s.replace(a, b)
f.write_text(s)

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.17", "1.16.5"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.17"', '"made_in_1.16.5"'))
# --- hats: shapes are built by hand here (Hats in versions/1.16.5/overlay)
edit("net/minecraft/client/model/PlayerModel",
     ("	public PlayerModel(float v0, boolean v1) {\n		super(RenderType::entityTranslucent, v0, 0.0F, 64, 64);\n",
      "	public PlayerModel(float v0, boolean v1) {\n		super(RenderType::entityTranslucent, v0, 0.0F, 64, 64);\n		this.eoHat = eaglercraftonline.Hats.on(this.head);\n"))

finish()
