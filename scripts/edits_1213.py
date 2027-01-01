#!/usr/bin/env python3
"""1.21.3: all edits of 1.21.4 (edits_1214.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1213.py <working copy>/java
"""
import ast, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
begin()

# --- the player waits until the ground is there. 1.21.4 has a wait of its own around this
other("net/minecraft/client/player/LocalPlayer", "		if (this.hasClientLoaded()) {\n", lambda o, n: (
    "		this.dropSpamThrottler.tick();\n		super.tick();\n",
    "		if (!this.level().getChunkSource().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)\n"
    "			&& !this.getAbilities().flying && !this.isFallFlying() && !this.isSpectator() && !this.isPassenger()) {\n			return;\n		}\n\n"
    "		this.dropSpamThrottler.tick();\n		super.tick();\n"))
skip('edit("net/minecraft/client/renderer/texture/SkinTextureDownloader"')

# --- client mods and emotes: items are still drawn like in 1.21, and a pose comes from the description
ENTITY = "net/minecraft/client/renderer/entity/"
HAND = "net/minecraft/client/renderer/ItemInHandRenderer"
other(ENTITY + "ItemRenderer", "		if (v8 == ItemStackRenderState.FoilType.SPECIAL) {\n", lambda o, n: ("			if (hasAnimatedTexture(v0) && v0.hasFoil()) {\n", "			if (hasAnimatedTexture(v0) && v0.hasFoil() && !eaglercraftonline.mods.Mods.GLINT.none(false)) {\n"))
other(ENTITY + "player/PlayerRenderer", "		ItemStack v2 = v0.getItemInHand(InteractionHand.MAIN_HAND);\n", lambda o, n: (
    "		HumanoidModel.ArmPose v2 = getArmPose(v0, v0.mainHandState, InteractionHand.MAIN_HAND);\n",
    "		if (v0.eoBlocks) {\n			return v0.mainArm == v1 ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.EMPTY;\n		}\n\n		HumanoidModel.ArmPose v2 = getArmPose(v0, v0.mainHandState, InteractionHand.MAIN_HAND);\n"))
other(ENTITY + "player/PlayerRenderer", "		v1.skin = v0.getSkin();\n", swap(("			(v0.getMainArm() == HumanoidArm.RIGHT ? v1.leftHandItem : v1.rightHandItem).clear();\n",
    "			if (v0.getMainArm() == HumanoidArm.RIGHT) {\n				v1.leftHandItem = ItemStack.EMPTY;\n			} else {\n				v1.rightHandItem = ItemStack.EMPTY;\n			}\n"),
    ("		v1.eoDance = v0.eoDance;\n", "		v1.eoBlocks = eaglercraftonline.mods.Mods.OLD.blocks(v0);\n		v1.eoDance = v0.eoDance;\n")))
other(ENTITY + "state/PlayerRenderState", "	public float capeFlap;\n", swap(("	public boolean eoFree;\n", "	public boolean eoFree;\n	/** With a sword, like in 1.8 (the mod Old Animations). */\n	public boolean eoBlocks;\n")))
other(HAND, "				boolean v20 = v11 == HumanoidArm.RIGHT;\n", swap(("boolean v20 = v11 == HumanoidArm.RIGHT;\n				int v21 = v20 ? 1 : -1;\n", "boolean v23 = v11 == HumanoidArm.RIGHT;\n")))
other(HAND, "							this.applyItemArmTransform(v7, v11, v6);\n							v7.translate(v21 * -0.2785682F", swap(("v21 *", "v24 *")))
other(ENTITY + "layers/CustomHeadLayer", "			v6.root().translateAndRotate(v0);\n", swap(("v6.", "v9."), ("head(v6,", "head(v9,")))
base("1.21.4")
rename("eaglercraftonline/Hats", ("who.headItem.isEmpty() && who.wornHeadType == null ?", "who.headItem.isEmpty() || who.headItem.getItem() instanceof net.minecraft.world.item.ArmorItem ?"), ("!who.headEquipment.isEmpty()", "!who.headItem.isEmpty()"))

# --- skins of others: still the class of 1.20.4, so its edit is taken from there
text = script("1.20.4").read_text()
for node in ast.parse(text).body:
    t = ast.get_source_segment(text, node)
    if t.startswith('edit("net/minecraft/client/renderer/texture/HttpTexture"'):
        exec(t)

ours("net/minecraft/client/main/WebMain", ("			net.minecraft.client.ClientBootstrap.bootstrap(); // B-802: without it every item is purple and black\n", ""))
# these two are still like 1.21
ours("com/mojang/blaze3d/font/TrueTypeGlyphProvider", ("this.width, this.height, true);", "this.width, this.height, false, true);"))
ours("net/minecraft/server/packs/AssetMapPack", ("import net.minecraft.server.packs.metadata.MetadataSectionType;", "import net.minecraft.server.packs.metadata.MetadataSectionSerializer;"), ("getMetadataSection(MetadataSectionType<T> serializer)", "getMetadataSection(MetadataSectionSerializer<T> serializer)"))
ours("net/minecraft/network/syncher/EntityDataLayout", ('monster.creaking.Creaking", 4);', 'monster.creaking.Creaking", 2);'), ("protocol 769", "protocol 768"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.21.4", "1.21.3"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.21.4"', '"made_in_1.21.3"'))

finish()
