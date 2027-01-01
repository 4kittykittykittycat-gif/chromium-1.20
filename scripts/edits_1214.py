#!/usr/bin/env python3
"""1.21.4: all edits of 1.21 (edits_121.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1214.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
begin()

# --- threads: the pools are wrapped for a profiler now
for kind in ("makeExecutor(String v0)", "makeIoExecutor(String v0, boolean v1)"):
    other("net/minecraft/Util", "	private static ExecutorService " + kind, swap(
        ("private static ExecutorService make", "private static TracingExecutor make"), ("return new " + HOSTED + "GreenExecutor(v0, 4);", "return new TracingExecutor(new " + HOSTED + "GreenExecutor(v0, 4));")))
other("net/minecraft/world/level/chunk/ChunkGeneratorStructureState", "						},\n						Util.backgroundExecutor()\n", swap(("Util.backgroundExecutor()", 'Util.backgroundExecutor().forName("structureRings")')))

other("net/minecraft/util/thread/BlockableEventLoop", "	protected void doRunTask(R v0) {\n", swap(("		try {\n", '		try (Zone v1 = TracyClient.beginZone("Task", SharedConstants.IS_RUNNING_IN_IDE)) {\n')))

GL = "				GlStateManager._glBindBuffer(34963, this.indexBufferId);\n				RenderSystem.glBufferData(34963, v0.byteBuffer(), this.usage.id);\n"
other("com/mojang/blaze3d/vertex/VertexBuffer", "				RenderSystem.assertOnRenderThread();\n				GlStateManager._glBindBuffer(34963", swap(("break label40;", "break label46;"),
    (GL, "				if (this.indexBuffer != null) {\n					this.indexBuffer.close();\n				}\n\n				this.indexBuffer = new GpuBuffer(BufferType.INDICES, this.usage, v0.byteBuffer());\n")))

# --- Minecraft
other(MC, "		this.window.updateDisplay();\n", swap(("this.window.updateDisplay();", "this.window.updateDisplay(this.tracyFrameCapture);")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n", swap(("this.timer.", "this.deltaTracker.")))
other(MC, "		RenderSystem.clear(16640, ON_OSX);\n", swap(("RenderSystem.clear(16640, ON_OSX);", "RenderSystem.clear(16640);")))

# --- the player waits until the ground is there. The game has a wait of its own now, but only for the first chunk
other("net/minecraft/client/player/LocalPlayer", "		if (this.level().hasChunkAt(", lambda o, n: (
    "		if (this.hasClientLoaded()) {\n			this.dropSpamThrottler.tick();\n",
    "		if (this.hasClientLoaded()\n			&& (this.level().getChunkSource().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)\n"
    "				|| this.getAbilities().flying || this.isFallFlying() || this.isSpectator() || this.isPassenger())) {\n			this.dropSpamThrottler.tick();\n"))
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v20", swap(("v20", "v21")))

# --- the tag over heads: names are collected before anything is drawn
other("net/minecraft/client/renderer/entity/EntityRenderer", "			this.renderNameTag(v0, v0.getDisplayName()", lambda o, n: (
    "	protected Component getNameTag(T v0) {\n		return v0.getDisplayName();\n",
    "	protected Component getNameTag(T v0) {\n		Component name = v0.getDisplayName();\n"
    "		return v0 instanceof net.minecraft.world.entity.player.Player p ? eaglercraftonline.ChromiumTag.name(p.getGameProfile().getName(), name) : name;\n"))

# --- skins of others come through the tunnel. HttpTexture is SkinTextureDownloader now
skip('edit("net/minecraft/client/renderer/texture/HttpTexture"')

# --- saving
other("net/minecraft/server/level/ChunkMap", "			this.visibleChunkMap.values().forEach(this::saveChunkIfNeeded);\n", lambda o, n: (
    "			for (ChunkHolder v4 : this.visibleChunkMap.values()) {\n				this.saveChunkIfNeeded(v4, v3);\n",
    "			// what the players are building first: a browser can be closed before all of it is written\n			List<ChunkHolder> eoAll = new java.util.ArrayList<>(this.visibleChunkMap.values());\n"
    "			eoAll.sort(java.util.Comparator.comparingInt(this::eoFromPlayers));\n			for (ChunkHolder v4 : eoAll) {\n				this.saveChunkIfNeeded(v4, v3);\n"))
other("net/minecraft/server/level/ChunkMap", "|| this.toDrop.size() > 2000)", None)  # they are all unloaded at once now

other("net/minecraft/client/gui/screens/Screen", "		this.renderBlurredBackground(v3);\n", swap(("this.renderBlurredBackground(v3);", "this.renderBlurredBackground();")))

CHUNKS = "net/minecraft/client/renderer/chunk/SectionRenderDispatcher"
other(CHUNKS, "			this.origin.set(vw0, vw1, vw2);\n", swap(("vw0, vw1, vw2", "vw1, vw2, vw3")))
other(CHUNKS, "		public boolean resortTransparency(", swap(("public boolean resortTransparency(RenderType vw0, SectionRenderDispatcher vw1) {", "public void resortTransparency(SectionRenderDispatcher vw0) {"), ("			this.initialCompilationCancelCount.set(0);\n", ""), ("				return eaglercraftonline.Terrain.resort(this.eoSlot);\n", "				eaglercraftonline.Terrain.resort(this.eoSlot);\n				return;\n")))
VIEW = "net/minecraft/client/renderer/LevelRenderer"
other(VIEW, "			this.graphicsChanged();\n", swap(("			this.graphicsChanged();\n", "")))
other(VIEW, '		this.minecraft.getProfiler().push("populate_sections_to_compile");\n', swap(("this.minecraft.getProfiler().push", "v1.push")))
other(VIEW, "		while (v15 ? ", lambda o, n: ("			while (v7 ? v8.hasNext() : v8.hasPrevious()) {\n", "			boolean eoDrawn = eaglercraftonline.Terrain.draw(v0, v1, v2, v3);\n			while (!eoDrawn && (v7 ? v8.hasNext() : v8.hasPrevious())) {\n"))
MODEL = "net/minecraft/client/resources/model/"
other(MODEL + "WeightedBakedModel", "	private final List<", lambda o, n: ("	private final SimpleWeightedRandomList<BakedModel> list;\n", "	private final SimpleWeightedRandomList<BakedModel> list;\n\n	public java.util.List<net.minecraft.util.random.WeightedEntry.Wrapper<BakedModel>> eoVariants() {\n		return this.list.unwrap();\n	}\n\n"))
other(MODEL + "MultiPartBakedModel", "	private final List<", lambda o, n: ("	private final List<MultiPartBakedModel.Selector> selectors;\n", "	private final List<MultiPartBakedModel.Selector> selectors;\n\n	public List<MultiPartBakedModel.Selector> eoSelectors() {\n		return this.selectors;\n	}\n\n"))
other("net/minecraft/client/renderer/entity/player/PlayerRenderer", "	private void setModelProperties(AbstractClientPlayer v0) {", None)
other("net/minecraft/client/renderer/entity/EntityRenderer", "Vec3 v7 = v0.getAttachments()", lambda o, n: ("v1.nameTagAttachment = v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getYRot(v2));", "v1.nameTagAttachment = eaglercraftonline.ChromiumLook.lift(v0, v0.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, v0.getYRot(v2)));"))
base("1.21")

edit("net/minecraft/client/renderer/texture/SkinTextureDownloader",
     ("			HttpURLConnection v3 = null;\n", """			if (net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.isActive()) {
				byte[] png = net.lax1dude.eaglercraft.v1_8.minecraft.WispTcp.texture(v1);
				if (png == null) {
					throw new IOException("No answer for this skin");
				}

				try {
					FileUtil.createDirectoriesSafe(v0.getParent());
					Files.write(v0, png);
				} catch (IOException var8) {
					LOGGER.warn("Could not keep a skin for later: {}", var8.toString());
				}

				return NativeImage.read(png);
			}

			HttpURLConnection v3 = null;
"""))
# decompiler: generics
edit("net/minecraft/Util", ("for (K v3 : (Enum[])v0.getEnumConstants()) {", "for (K v3 : v0.getEnumConstants()) {"))

# --- our own files
P = "net/lax1dude/eaglercraft/v1_8/"
ours("com/mojang/blaze3d/platform/MacosUtil", ("public class MacosUtil {\n", "public class MacosUtil {\n	public static final boolean IS_MACOS = false;\n\n"))
ours("com/mojang/blaze3d/font/TrueTypeGlyphProvider", ("this.width, this.height, false, true);", "this.width, this.height, true);"))
ours("net/minecraft/server/packs/AssetMapPack", ("import net.minecraft.server.packs.metadata.MetadataSectionSerializer;", "import net.minecraft.server.packs.metadata.MetadataSectionType;"), ("getMetadataSection(MetadataSectionSerializer<T> serializer)", "getMetadataSection(MetadataSectionType<T> serializer)"))
ours("net/minecraft/client/sounds/SoundEngineExecutor", ("	protected Runnable wrapRunnable(", "	public Runnable wrapRunnable("))
ours("net/minecraft/client/main/WebMain", ('"release", false, false)', '"release", false, false, false)'),
     ("			Bootstrap.bootStrap();\n", "			Bootstrap.bootStrap();\n			net.minecraft.client.ClientBootstrap.bootstrap(); // B-802: without it every item is purple and black\n"))
ours("net/minecraft/client/gui/components/TestView", ("mc.player.input.up +", "mc.player.input.keyPresses.forward() +"), ("net.minecraft.world.entity.vehicle.Boat boat", "net.minecraft.world.entity.vehicle.AbstractBoat boat"))
ours(P + "minecraft/WorldClient", ("mc.tell(() -> {", "mc.schedule(() -> {"), ("getToasts()", "getToastManager()"))
ours(P + "minecraft/WorldHost", ("registryOrThrow(Registries.LEVEL_STEM)", "lookupOrThrow(Registries.LEVEL_STEM)"), ('"made_in_1.21"', '"made_in_1.21.4"'))
ours("eaglercraftonline/voice/Flat",
     ("		RenderSystem.enableBlend();\n		g.setColor(1.0F, 1.0F, 1.0F, alpha);\n		g.blit(ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		g.blit(net.minecraft.client.renderer.RenderType::guiTextured, ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16, Math.round(alpha * 255.0F) << 24 | 0xFFFFFF);\n"),
     ("import com.mojang.blaze3d.systems.RenderSystem;\n", ""),
     ("		float c = bright ? 1.0F : 0.45F;\n		g.setColor(c, c, c, 1.0F);\n		if (i == null) PlayerFaceRenderer.draw(g, DefaultPlayerSkin.getDefaultTexture(), x, y, 16);\n		else PlayerFaceRenderer.draw(g, i.getSkin(), x, y, 16);\n		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);\n",
      "		PlayerFaceRenderer.draw(g, i == null ? DefaultPlayerSkin.getDefaultSkin() : i.getSkin(), x, y, 16, bright ? -1 : 0xFF737373);\n"))
ours("eaglercraftonline/EaglercraftOnline", ("mc.getToasts()", "mc.getToastManager()"))
ours("com/mojang/realmsclient/client/FileUpload", ("	public void upload(Consumer<UploadResult> done) {\n		done.accept(new UploadResult.Builder().withErrorMessage(\"Not available\").build());", "	public UploadResult upload() {\n		return new UploadResult.Builder().withErrorMessage(\"Not available\").build();"),
     ("import java.util.function.Consumer;\n", ""))
# pictures are filled as ARGB now, not ABGR
ours("eaglercraftonline/RealmsScreen", ("img.setPixelRGBA(i & 31, i >> 5, 0xFF000000 | (px[o + 2] & 0xFF) << 16 | (px[o + 1] & 0xFF) << 8 | px[o] & 0xFF); // stored as ABGR", "img.setPixel(i & 31, i >> 5, 0xFF000000 | (px[o] & 0xFF) << 16 | (px[o + 1] & 0xFF) << 8 | px[o + 2] & 0xFF);"),
     ("g.blit(this.iconTex, left, top, 0.0F, 0.0F, 32, 32, 32, 32);", "g.blit(net.minecraft.client.renderer.RenderType::guiTextured, this.iconTex, left, top, 0.0F, 0.0F, 32, 32, 32, 32);"))
for name, t in (("CustomSkin", "texture"), ("CustomCape", "texture2")):
    ours(P + "profile/" + name, ("img.setPixelRGBA(x, y, (", "img.setPixel(x, y, net.minecraft.util.ARGB.fromABGR(("), (f"((int) {t}[j + 3] & 0xFF));", f"((int) {t}[j + 3] & 0xFF)));"))
# players are drawn from a description of them (PlayerRenderState), and capes are a model of their own
ours(P + "profile/EaglerCapedSkinWidget",
     ("	private final PlayerModel<AbstractClientPlayer> wide, slim;\n", "	private final PlayerModel wide, slim;\n	private final PlayerCapeModel<PlayerRenderState> cape;\n"),
     ("new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false)", "new PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false)"),
     ("new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true)", "new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true)"),
     ("		this.wide.young = false;\n		this.slim.young = false;\n", "		this.cape = new PlayerCapeModel<>(models.bakeLayer(ModelLayers.PLAYER_CAPE));\n		this.cape.setupAnim(new PlayerRenderState()); // a player who stands still\n"),
     ("		PlayerModel<AbstractClientPlayer> model =", "		PlayerModel model ="),
     ("		model.renderToBuffer(pose, g.bufferSource().getBuffer(model.renderType(s.texture())), FULL_BRIGHT, OverlayTexture.NO_OVERLAY);", "		g.drawSpecial(b -> model.renderToBuffer(pose, b.getBuffer(model.renderType(s.texture())), FULL_BRIGHT, OverlayTexture.NO_OVERLAY));"),
     ("		ResourceLocation cape = this.capeTexture", "		ResourceLocation capeTex = this.capeTexture"), ("		if (cape != null) {\n", "		if (capeTex != null) {\n"),
     ("""			// same place as CapeLayer for a player who stands still
			pose.pushPose();
			pose.translate(0.0F, 0.0F, 0.125F);
			pose.mulPose(Axis.XP.rotationDegrees(7.0F + Mth.sin(t * 0.085F) * 1.5F));
			pose.mulPose(Axis.YP.rotationDegrees(180.0F));
			model.renderCloak(pose, g.bufferSource().getBuffer(RenderType.entitySolid(cape)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			pose.popPose();
""", "			g.drawSpecial(b -> this.cape.renderToBuffer(pose, b.getBuffer(RenderType.entitySolid(capeTex)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY));\n"),
     ("import net.minecraft.client.player.AbstractClientPlayer;\n", "import net.minecraft.client.renderer.entity.state.PlayerRenderState;\n"),
     ("		model.hat.copyFrom(model.head);\n		model.rightSleeve.copyFrom(model.rightArm);\n		model.leftSleeve.copyFrom(model.leftArm);\n", ""),
     ("float stand(PlayerModel<AbstractClientPlayer> model)", "float stand(PlayerModel model)"),
     ("import net.minecraft.client.model.PlayerModel;\n", "import net.minecraft.client.model.PlayerCapeModel;\nimport net.minecraft.client.model.PlayerModel;\n"))
T = '		COUNTS.put("net.minecraft.world.entity.'
ours("net/minecraft/network/syncher/EntityDataLayout",  # scripts/dev/entity_layout.py 1.21.4
     ("	static {\n", "	static {\n" + T + 'animal.Salmon", 1);\n' + T + 'monster.creaking.Creaking", 4);\n'),
     (T + 'projectile.AbstractArrow", 2);', T + 'projectile.AbstractArrow", 3);'),
     (T + 'vehicle.Boat", 4);', T + 'vehicle.AbstractBoat", 3);'), ("protocol 767", "protocol 769"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21", "1.21.4"))

# --- the Santa hat: the hat is a part of the head now, and players are drawn from a description of them
edit("net/minecraft/client/model/PlayerModel",
     ("		this.hat.visible = v0.showHat;\n", "		this.hat.visible = v0.showHat;\n		eaglercraftonline.Hats.show(this, v0.skin.texture(), v0);\n"))
rename("eaglercraftonline/Terrain", ("getMinSection()", "getMinSectionY()"), ("level.getMaxSection()", "(level.getMaxSectionY() + 1)"),
       ("if (!s.hasAllNeighbors() || !level.getLightEngine().lightOnInSection(SectionPos.of(s.getOrigin()))) continue;", "if (!s.hasAllNeighbors()) continue;"))
rename("eaglercraftonline/TerrainTables", ("s.isSolidRender(none, SPOT)", "s.isSolidRender()"), ("s.getLightBlock(none, SPOT)", "s.getLightBlock()"), ("s.getFaceOcclusionShape(none, SPOT, d)", "s.getFaceOcclusionShape(d)"),
       ("s.getOffset(none, p)", "s.getOffset(p)"), ("getMinBuildHeight()", "getMinY()"), ("Pair<Predicate<BlockState>, BakedModel> p :", "MultiPartBakedModel.Selector p :"), ("p.getLeft().test(s)", "p.condition().test(s)"), ("p.getRight()", "p.model()"))
rename("eaglercraftonline/Hats", ("PlayerModel<?>", "PlayerModel"),
     ("LivingEntity who) {\n		ItemStack head = who.getItemBySlot(EquipmentSlot.HEAD);\n		model.eoHat.wear(head.isEmpty() || head.getItem() instanceof ArmorItem ? ChromiumLook.hat(skin) : \"\", !head.isEmpty());",
      "PlayerRenderState who) {\n		model.eoHat.wear(who.headItem.isEmpty() && who.wornHeadType == null ? ChromiumLook.hat(skin) : \"\", !who.headEquipment.isEmpty());"),
     ("import net.minecraft.world.entity.EquipmentSlot;\nimport net.minecraft.world.entity.LivingEntity;\nimport net.minecraft.world.item.ArmorItem;\nimport net.minecraft.world.item.ItemStack;\n", "import net.minecraft.client.renderer.entity.state.PlayerRenderState;\n"))

finish()
