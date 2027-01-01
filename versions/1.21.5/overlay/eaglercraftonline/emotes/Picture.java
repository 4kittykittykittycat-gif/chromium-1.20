package eaglercraftonline.emotes;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import eaglercraftonline.ChromiumLook;
import eaglercraftonline.Hats;
import eaglercraftonline.mods.Flat;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.model.PlayerCapeModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Little pictures of you doing emotes, many of them at once: they go to the graphics card together. */
final class Picture {
	private static final int BRIGHT = 15728880;
	private static PlayerModel wide, slim, model;
	private static PlayerCapeModel<PlayerRenderState> cloak;
	private static ResourceLocation skin, cape;
	/** He and his hat together are this much higher than he is. */
	private static float high = 1.0F;

	private Picture() {
	}

	/** The way you look right now. */
	static void begin() {
		Minecraft mc = Minecraft.getInstance();
		if (wide == null) {
			EntityModelSet m = mc.getEntityModels();
			wide = new PlayerModel(m.bakeLayer(ModelLayers.PLAYER), false);
			slim = new PlayerModel(m.bakeLayer(ModelLayers.PLAYER_SLIM), true);
			cloak = new PlayerCapeModel<>(m.bakeLayer(ModelLayers.PLAYER_CAPE));
			cloak.setupAnim(new PlayerRenderState()); // as on somebody who stands still
		}
		PlayerSkin s = ChromiumLook.preview(EaglerProfile.getPlayerSkin());
		model = s.model() == PlayerSkin.Model.SLIM ? slim : wide;
		skin = s.texture();
		cape = ChromiumLook.myCape();
		high = 1.0F + Hats.over(skin) / 2.0F;
		Hats.show(model, skin);
		Options on = mc.options;
		model.hat.visible = on.isModelPartEnabled(PlayerModelPart.HAT);
		model.jacket.visible = on.isModelPartEnabled(PlayerModelPart.JACKET);
		model.rightSleeve.visible = on.isModelPartEnabled(PlayerModelPart.RIGHT_SLEEVE);
		model.leftSleeve.visible = on.isModelPartEnabled(PlayerModelPart.LEFT_SLEEVE);
		model.rightPants.visible = on.isModelPartEnabled(PlayerModelPart.RIGHT_PANTS_LEG);
		model.leftPants.visible = on.isModelPartEnabled(PlayerModelPart.LEFT_PANTS_LEG);
		Flat.g.flush();
		Lighting.setupForEntityInInventory();
	}

	static void end() {
		Flat.g.flush();
		Lighting.setupFor3DItems();
	}

	static float high() {
		return high;
	}

	/** x: the middle, feet: where he stands, tall: without the hat. pitch: from how far above you see him. light: with less than 1 he is dark. */
	static void draw(float x, float feet, float tall, float yaw, float pitch, Pose pose, float light) {
		if (light < 1.0F) {
			Flat.g.flush();
			RenderSystem.setShaderColor(light, light, light, 1.0F);
		}
		PoseStack p = Flat.g.pose();
		p.pushPose();
		float s = tall / 2.0F;
		p.translate(x, feet - 1.5F * s, 100.0F);
		p.scale(s, s, s);
		p.mulPose(Axis.XP.rotationDegrees(-pitch));
		p.mulPose(Axis.YP.rotationDegrees(yaw));
		p.last().pose().scale(1.0F, 1.0F, -1.0F);
		model.eoPose = pose;
		if (cape != null) {
			p.pushPose();
			Dancer.body(model, p);
			cloak.renderToBuffer(p, Flat.g.bufferSource.getBuffer(RenderType.entitySolid(cape)), BRIGHT, OverlayTexture.NO_OVERLAY);
			p.popPose();
		}
		model.renderToBuffer(p, Flat.g.bufferSource.getBuffer(model.renderType(skin)), BRIGHT, OverlayTexture.NO_OVERLAY);
		model.eoPose = null;
		p.popPose();
		if (light < 1.0F) {
			Flat.g.flush();
			RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}
}
