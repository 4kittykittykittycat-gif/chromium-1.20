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
# --- client mods and emotes: the game draws from descriptions (render states) since 1.21.2, and everything on the screen waits for its turn by itself
MODS, EMOTES = "eaglercraftonline.mods.Mods.", "eaglercraftonline.emotes."
GUI, ENTITY = "net/minecraft/client/gui/Gui", "net/minecraft/client/renderer/entity/"
VIEWER, LAYERS, FOIL = "net/minecraft/client/renderer/GameRenderer", ENTITY + "layers/", ENTITY + "ItemRenderer"
other(GUI, "					v0.blitSprite(CROSSHAIR_SPRITE,", lambda o, n: (
    "					v0.blitSprite(RenderType::crosshair, CROSSHAIR_SPRITE, (v0.guiWidth() - 15) / 2, (v0.guiHeight() - 15) / 2, 15, 15);\n", f"""					v0.pose().pushPose();
					v0.pose().translate({MODS}CENTERED.x(), {MODS}CENTERED.y(), 0.0);
					if ({MODS}CROSSHAIR.now()) {{
						{MODS}CROSSHAIR.draw(v0, (v0.guiWidth() - 15) / 2 + 7, (v0.guiHeight() - 15) / 2 + 7);
					}} else {{
						v0.blitSprite(RenderType::crosshair, CROSSHAIR_SPRITE, (v0.guiWidth() - 15) / 2, (v0.guiHeight() - 15) / 2, 15, 15);
					}}

					v0.pose().popPose();
"""))
other(GUI, "				this.renderFood(v0, v1, v8, v7);\n", swap(("					RenderSystem.enableBlend();\n", "")))
other(GUI, "		if (!v2.isEmpty() && !(this.minecraft.screen", lambda o, n: ("		if (!v2.isEmpty() && (this.minecraft.screen == null", f"		if (!{MODS}EFFECTS.isOn() && !v2.isEmpty() && (this.minecraft.screen == null"))
other("net/minecraft/client/MouseHandler", "				this.activeButton = v5;\n", swap(("this.activeButton = v5;", "this.activeButton = v1;")))
other(VIEWER, "this.minecraft.getToasts().render(", swap(("getToasts()", "getToastManager()")))
other(VIEWER, "				this.minecraft.gui.render(v8, v0);\n", swap(("gui.render(v8, v0)", "gui.render(v10, v0)")))
other(VIEWER, "				if (!this.minecraft.options.hideGui) {\n					this.renderItemActivation", swap(("draw(v8)", "draw(v10)")))
other("net/minecraft/client/Camera", "		this.setRotation(v1.getViewYRot(v4),", lambda o, n: (
    "		} else {\n			this.setRotation(v1.getViewYRot(v4), v1.getViewXRot(v4));\n",
    f"		}} else {{\n			if (v1 == net.minecraft.client.Minecraft.getInstance().player && {MODS}FREELOOK.looking()) {{\n				this.setRotation({MODS}FREELOOK.yaw(), {MODS}FREELOOK.pitch());\n			}} else {{\n				this.setRotation(v1.getViewYRot(v4), v1.getViewXRot(v4));\n			}}\n\n"))
other("net/minecraft/client/renderer/LightTexture", "float v29 = this.minecraft", swap(("float v29", "float v17")))
other("net/minecraft/client/multiplayer/ClientLevel", "	@Override\n	public float getShade(", swap(("return super.getRainLevel(1.0F)", "return this.dimensionType().hasSkyLight() && !this.dimensionType().hasCeiling() && super.getRainLevel(1.0F)")))  # as in Level
other(VIEW, "				VertexConsumer v53 = v22.getBuffer(", lambda o, n: (
    "					VertexConsumer v12 = v1.getBuffer(RenderType.lines());\n					int v13 = v10 ?", f"					VertexConsumer v12 = v1.getBuffer({MODS}OUTLINE.line());\n					int v13 = {MODS}OUTLINE.isOn() ? {MODS}OUTLINE.argb() : v10 ?"))
other(VIEW, "v6.getZ() - v5, 0.0F, 0.0F, 0.0F, 0.4F);", None)
other(ENTITY + "EntityRenderDispatcher", "			if (this.renderHitBoxes && !v0.isInvisible()", lambda o, n: tuple(
    x.replace("!v0.isInvisible()", "!v9.isInvisible").replace("draw(v0, v6, v7, v5)", "draw(v0, v5, v6, v4)") for x in (o, n)))
other(FOIL, "				if (hasAnimatedTexture(v0)", lambda o, n: ("		if (v8 == ItemStackRenderState.FoilType.SPECIAL) {\n", f"		if (v8 == ItemStackRenderState.FoilType.SPECIAL && !{MODS}GLINT.none(false)) {{\n"))
other(FOIL, "		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glint()", None)
other(LAYERS + "HumanoidArmorLayer", "				if (v6.hasFoil()) {\n", None)  # through ItemRenderer.getArmorFoilBuffer
PLAYER = ENTITY + "player/PlayerRenderer"
other(PLAYER, "		ItemStack v2 = v0.getItemInHand(v1);\n", lambda o, n: (
    "		ItemStack v2 = v0.getItemInHand(InteractionHand.MAIN_HAND);\n", f"		if ({MODS}OLD.blocks(v0)) {{\n			return v0.getMainArm() == v1 ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.EMPTY;\n		}}\n\n		ItemStack v2 = v0.getItemInHand(InteractionHand.MAIN_HAND);\n"))
other(LAYERS + "ItemInHandLayer", "		if (!v1.isEmpty()) {\n", None)  # the item isn't put into the description, see below
HAND = "net/minecraft/client/renderer/ItemInHandRenderer"
other(HAND, "				boolean v23 = v11 == HumanoidArm.RIGHT;\n", swap(("boolean v23 = v11 == HumanoidArm.RIGHT;\n", "boolean v20 = v11 == HumanoidArm.RIGHT;\n				int v21 = v20 ? 1 : -1;\n")))
other(HAND, "							this.applyItemArmTransform(v7, v11, v6);\n							v7.translate(v24 * -0.2785682F", swap(("v24 *", "v21 *")))
PART = "net/minecraft/client/model/geom/ModelPart"
for closed in ("		private final ModelPart.Polygon[] polygons;", "	static class Polygon {", "	static class Vertex {"):
    other(PART, closed, None)  # open already
HUMAN, SKIN = "net/minecraft/client/model/HumanoidModel", "net/minecraft/client/model/PlayerModel"
other(HUMAN, "	public boolean crouching;\n", swap(("	public boolean crouching;\n", "	public final ModelPart leftLeg;\n")))
other(HUMAN, "		v0.crouching = this.crouching;\n", swap(("		v0.crouching = this.crouching;\n", "		v0.head.copyFrom(this.head);\n")))
other(HUMAN, "	@Override\n	protected Iterable<ModelPart> headParts() {\n", None)  # Model does it
other(SKIN, "	public final eaglercraftonline.Hats.Hat eoHat;\n", None)
other(SKIN, "		this.ear.x = 0.0F;\n", None)
other(SKIN, "		super.setupAnim(v0, v1, v2, v3, v4, v5);\n", lambda o, n: ("		super.setupAnim(v0);\n", "		super.setupAnim(v0);\n		this.eoPose = v0.eoDance == null ? null : v0.eoDance.of(v0, this);\n"))
other(SKIN, "		ModelPart v2 = this.getArm(v0);\n		if (this.slim) {\n", None)
other(PLAYER, "		this.setModelProperties(v0);\n		super.render(", lambda o, n: (
    "	public PlayerRenderState createRenderState() {\n", n[n.index("	/** A dancer's arms"):] + "\n	public PlayerRenderState createRenderState() {\n"))
other(LAYERS + "CapeLayer", "v0.pushPose();\n", None)
skip('edit(LAYERS + "ElytraLayer"')  # WingsLayer now
other(LAYERS + "ParrotOnShoulderLayer", "			v0.pushPose();\n", lambda o, n: (o[1:], n.replace("\n	", "\n")[1:]))
other(LAYERS + "CustomHeadLayer", "			this.getParentModel().getHead()", lambda o, n: ("			v6.root().translateAndRotate(v0);\n			v6.getHead().translateAndRotate(v0);\n",
    f"			if (!{EMOTES}Dancer.head(v6, v0)) {{\n				v6.root().translateAndRotate(v0);\n				v6.getHead().translateAndRotate(v0);\n			}}\n\n"))
other(LAYERS + "Deadmau5EarsLayer", "				v0.pushPose();\n", None)
other(LAYERS + "StuckInBodyLayer", "				v13.translateAndRotate(v0);\n", swap(("v13.", "v9.")))
other(LAYERS + "StuckInBodyLayer", "				v0.translate(v18, v19, v20);\n", lambda o, n: (
    "				v0.translate(Mth.lerp(v11, v10.minX, v10.maxX)", f"				if (this.getParentModel().eoPose != null) {{\n					{EMOTES}Dancer.part(this.getParentModel(), v9, Mth.lerp(v12, v10.minY, v10.maxY), v0);\n				}} else {{\n					v9.translateAndRotate(v0);\n				}}\n\n				v0.translate(Mth.lerp(v11, v10.minX, v10.maxX)"))
base("1.21")

edit("net/minecraft/client/gui/GuiGraphics", ("	private final MultiBufferSource.BufferSource bufferSource;\n", "	public final MultiBufferSource.BufferSource bufferSource;\n"))
edit("net/minecraft/client/model/Model", ("		this.root().render(v0, v1, v2, v3, v4);\n", f"		if (this instanceof HumanoidModel<?> eo && eo.eoPose != null) {{\n			{EMOTES}Dancer.draw(eo, v0, v1, v2, v3, v4);\n		}} else {{\n			this.root().render(v0, v1, v2, v3, v4);\n		}}\n"))
edit(SKIN, ("		this.root().translateAndRotate(v1);\n		ModelPart v2 = this.getArm(v0);\n", f"		if (this.eoPose != null) {{\n			{EMOTES}Dancer.hand(this, v0, v1);\n			return;\n		}}\n\n		this.root().translateAndRotate(v1);\n		ModelPart v2 = this.getArm(v0);\n"))
edit(ENTITY + "state/PlayerRenderState", ("	public float capeFlap;\n", f"	/** The emote this player dances, nearly always null, and if he has nothing else to do. */\n	public {EMOTES}Dance eoDance;\n	public boolean eoFree;\n	public float capeFlap;\n"))
edit(PLAYER, ("		v1.skin = v0.getSkin();\n", f"""		v1.skin = v0.getSkin();
		v1.eoDance = v0.eoDance;
		v1.eoFree = v0.eoDance != null && {EMOTES}Emotes.free(v0);
		if ({MODS}OLD.hides(v0, v0.getOffhandItem())) {{
			(v0.getMainArm() == HumanoidArm.RIGHT ? v1.leftHandItem : v1.rightHandItem).clear();
		}}

"""))
# the cape and the ears are models of their own on the body and on the head
edit(LAYERS + "CapeLayer", ("					v0.pushPose();\n", f"					v0.pushPose();\n					{EMOTES}Dancer.body(this.getParentModel(), v0);\n"),
     ("					this.model.setupAnim(v3);\n", "					this.model.setupAnim(v3);\n					if (this.getParentModel().eoPose != null) {\n						this.model.eoPose = null;\n						this.model.body.resetPose();\n					}\n\n"))
edit(LAYERS + "Deadmau5EarsLayer", ("			this.model.renderToBuffer(v0, v6, v2, v7);\n", f"			v0.pushPose();\n			if ({EMOTES}Dancer.head(this.getParentModel(), v0)) {{\n				this.model.eoPose = null;\n				this.model.head.resetPose();\n			}}\n\n			this.model.renderToBuffer(v0, v6, v2, v7);\n			v0.popPose();\n"))
edit(LAYERS + "WingsLayer", ("			v0.pushPose();\n", f"			v0.pushPose();\n			{EMOTES}Dancer.body(this.getParentModel(), v0);\n"))

rename("eaglercraftonline/emotes/Dancer", ("vertices[0].pos.y", "vertices()[0].pos().y"), ("q.vertices;", "q.vertices();"), ("].pos.y", "].pos().y"), ("v.pos.", "v.pos()."), ("(v.u + other.u)", "(v.u() + other.u())"), ("(v.v + other.v)", "(v.v() + other.v())"))
ours("eaglercraftonline/emotes/Emotes", ("	static boolean free(LivingEntity e) {", "	public static boolean free(LivingEntity e) {"))
ours("eaglercraftonline/mods/Setting", ("			Mod.mc.options.setKey(this.key(), to);\n", "			this.key().setKey(to);\n			Mod.mc.options.save();\n"))
ours("eaglercraftonline/mods/hud/ShieldStatus", ("getCooldownPercent(Items.SHIELD, 0.0F)", "getCooldownPercent(Items.SHIELD.getDefaultInstance(), 0.0F)"))
ours("eaglercraftonline/mods/ModsScreen", ("!this.clicked(x, y)", "!this.isMouseOver(x, y)"))
ours("eaglercraftonline/mods/zoom".replace("zoom", "game/Zoom"), ("	public double factor() {", "	public float factor() {\n		return (float) this.now();\n	}\n\n	private double now() {"))
ours("eaglercraftonline/mods/Game",  # what food does besides feeding is a part of its own
     ("		for (FoodProperties.PossibleEffect e : food(s).effects())\n			if (e.effect().is(MobEffects.REGENERATION)) h += e.effect().getDuration() / Math.max(1, 50 >> e.effect().getAmplifier());\n",
      """		var c = s.get(net.minecraft.core.component.DataComponents.CONSUMABLE);
		if (c != null) for (var all : c.onConsumeEffects())
			if (all instanceof net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect a) for (MobEffectInstance e : a.effects())
				if (e.is(MobEffects.REGENERATION)) h += e.getDuration() / Math.max(1, 50 >> e.getAmplifier());
"""))
ours("eaglercraftonline/mods/Flat", ("		on.drawManaged(r);\n", "		r.run(); // that is how everything is drawn now\n"))
ours("eaglercraftonline/mods/Game",
     ("		Flat.g.flush();\n		Flat.g.setColor(1.0F, 1.0F, 1.0F, much);\n", "		tint = Math.round(much * 255.0F) << 24 | 0xFFFFFF;\n"),
     ("	private static void picture(", "	private static int tint = -1;\n\n	private static void picture("),
     ("		Flat.g.flush(); // pictures are drawn at once, and everything before has to be there first\n		RenderSystem.enableBlend();\n		RenderSystem.defaultBlendFunc();\n		Flat.g.blitSprite(p, x, y, 9, 9);\n",
      "		Flat.g.blitSprite(RenderType::guiTextured, p, x, y, 9, 9, tint);\n"),
     ("		Flat.g.flush();\n		RenderSystem.enableBlend();\n		RenderSystem.defaultBlendFunc();\n		Flat.g.blit(x, y, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get(e.getEffect()));\n",
      "		Flat.g.blitSprite(RenderType::guiTextured, Minecraft.getInstance().getMobEffectTextures().get(e.getEffect()), x, y, 18, 18);\n"),
     ("import com.mojang.blaze3d.systems.RenderSystem;\n", ""), ("import net.minecraft.client.Minecraft;\n", "import net.minecraft.client.Minecraft;\nimport net.minecraft.client.renderer.RenderType;\n"))
ours("eaglercraftonline/mods/game/Outline", ("	/** One part of its color, 0 to 1. part: 16 red, 8 green, 0 blue. */\n	public float part(int part) {\n		return this.isOn() ? (this.color.rgb() >> part & 255) / 255.0F : 0.0F;\n	}\n\n	public float alpha() {\n		return this.isOn() ? 0.9F : 0.4F;\n	}\n",
     "	public int argb() {\n		return 0xE6000000 | this.color.rgb();\n	}\n"))
rename("eaglercraftonline/mods/game/Hitboxes", ("LevelRenderer", "ShapeRenderer"))
rename("eaglercraftonline/mods/game/Glint", ("getPixelRGBA(", "getPixel("), ("setPixelRGBA(", "setPixel("))
ours("eaglercraftonline/emotes/Shape", ("Flat.g.bufferSource()", "Flat.g.bufferSource"))
ours("eaglercraftonline/emotes/Dance",
     ("of(LivingEntity who, HumanoidModel<?> m, float walks) {\n		if (who.isInvisible()) {", "of(PlayerRenderState who, HumanoidModel<?> m) {\n		if (who.isInvisible) {"),
     ("Emotes.free(who) && m.swimAmount <= 0.0F && !m.riding && !m.young;", "who.eoFree && who.swimAmount <= 0.0F && !who.isBaby;"),
     ("		HumanoidArm main = who.getMainArm(), side = who.swingingArm == InteractionHand.OFF_HAND ? main.getOpposite() : main;\n", ""),
     ("free, walks, m.attackTime > 0.0F, side == HumanoidArm.LEFT", "free, who.walkAnimationSpeed, who.attackTime > 0.0F, who.attackArm == HumanoidArm.LEFT"), ("who.isUsingItem()", "who.isUsingItem"),
     (" walks: how much the legs are needed to walk, 0 to 1.", ""),
     ("import net.minecraft.world.InteractionHand;\n", ""), ("import net.minecraft.world.entity.LivingEntity;\n", ""), ("import net.minecraft.client.model.HumanoidModel;\n", "import net.minecraft.client.model.HumanoidModel;\nimport net.minecraft.client.renderer.entity.state.PlayerRenderState;\n"))
ours("eaglercraftonline/emotes/Dancer",  # hat, sleeves and jacket are parts of head, arms and body now
     ("PlayerModel<?> skin = m instanceof PlayerModel<?> s ? s : null;", "PlayerModel skin = m instanceof PlayerModel s ? s : null;"), ("		if (skin == null) box(m.hat);\n", ""),
     ("			// the outer layer last: you can see through parts of it\n			at.headMatrix(M);\n			box(m.hat);\n", ""),
     ("skin.leftPants);\n			at.bodyMatrix(M);\n			box(skin.jacket);\n", "skin.leftPants);\n"), ("part(PlayerModel<?> m,", "part(PlayerModel m,"))
ours("eaglercraftonline/emotes/Picture",
     ("	private static PlayerModel<AbstractClientPlayer> wide, slim, model;\n", "	private static PlayerModel wide, slim, model;\n	private static PlayerCapeModel<PlayerRenderState> cloak;\n"),
     ("wide = new PlayerModel<>(", "wide = new PlayerModel("), ("slim = new PlayerModel<>(", "slim = new PlayerModel("),
     ("			wide.young = slim.young = false;\n", "			cloak = new PlayerCapeModel<>(m.bakeLayer(ModelLayers.PLAYER_CAPE));\n			cloak.setupAnim(new PlayerRenderState()); // as on somebody who stands still\n"),
     ("			p.translate(0.0F, 0.0F, 0.125F);\n			p.mulPose(Axis.XP.rotationDegrees(7.0F));\n			p.mulPose(Axis.YP.rotationDegrees(180.0F));\n			model.renderCloak(p, Flat.g.bufferSource()", "			cloak.renderToBuffer(p, Flat.g.bufferSource"),
     ("model.renderToBuffer(p, Flat.g.bufferSource()", "model.renderToBuffer(p, Flat.g.bufferSource"),
     ("import net.minecraft.client.player.AbstractClientPlayer;\n", ""), ("import net.minecraft.client.renderer.RenderType;\n", "import net.minecraft.client.renderer.RenderType;\nimport net.minecraft.client.renderer.entity.state.PlayerRenderState;\n"),
     ("import net.minecraft.client.model.PlayerModel;\n", "import net.minecraft.client.model.PlayerCapeModel;\nimport net.minecraft.client.model.PlayerModel;\n"))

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
			Dancer.body(model, pose);
			pose.translate(0.0F, 0.0F, 0.125F);
			pose.mulPose(Axis.XP.rotationDegrees(7.0F + Mth.sin(t * 0.085F) * 1.5F));
			pose.mulPose(Axis.YP.rotationDegrees(180.0F));
			model.renderCloak(pose, g.bufferSource().getBuffer(RenderType.entitySolid(cape)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			pose.popPose();
""", "			pose.pushPose();\n			Dancer.body(model, pose);\n			g.drawSpecial(b -> this.cape.renderToBuffer(pose, b.getBuffer(RenderType.entitySolid(capeTex)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY));\n			pose.popPose();\n"),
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
