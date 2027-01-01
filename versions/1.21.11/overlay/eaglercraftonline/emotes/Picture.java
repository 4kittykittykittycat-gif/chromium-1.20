package eaglercraftonline.emotes;

import eaglercraftonline.ChromiumLook;
import eaglercraftonline.Hats;
import eaglercraftonline.mods.Flat;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.model.player.PlayerCapeModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Little pictures of you doing emotes, many of them at once (Dancers). */
public final class Picture {
	private static final Dancers[] ALL = { new Dancers(0), new Dancers(1), new Dancers(2), new Dancers(3) };
	private static double frame;
	private static int next;
	private static Dancers now;
	private static PlayerModel wide, slim;
	static PlayerCapeModel cloak;
	/** He and his hat together are this much higher than he is. */
	private static float high = 1.0F;

	private Picture() {
	}

	/** For the game's list of those who draw pictures on a screen. */
	public static PictureInPictureRenderer<?> painter(MultiBufferSource.BufferSource b) {
		return new Dancers.Painter(b, ALL.length);
	}

	/** The way you look right now. */
	static void begin() {
		Minecraft mc = Minecraft.getInstance();
		if (wide == null) {
			EntityModelSet m = mc.getEntityModels();
			wide = new PlayerModel(m.bakeLayer(ModelLayers.PLAYER), false);
			slim = new PlayerModel(m.bakeLayer(ModelLayers.PLAYER_SLIM), true);
			cloak = new PlayerCapeModel(m.bakeLayer(ModelLayers.PLAYER_CAPE));
			cloak.setupAnim(new AvatarRenderState()); // as on somebody who stands still
		}
		if (frame != Emotes.now) next = 0;
		frame = Emotes.now;
		now = ALL[Math.min(next++, ALL.length - 1)];
		now.clear();
		PlayerSkin s = ChromiumLook.preview(EaglerProfile.getPlayerSkin());
		PlayerModel model = s.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM ? slim : wide;
		now.model = model;
		now.skin = s.body().texturePath();
		now.cape = ChromiumLook.myCape();
		high = 1.0F + Hats.over(now.skin) / 2.0F;
		Hats.show(model, now.skin);
		Options on = mc.options;
		model.hat.visible = on.isModelPartEnabled(PlayerModelPart.HAT);
		model.jacket.visible = on.isModelPartEnabled(PlayerModelPart.JACKET);
		model.rightSleeve.visible = on.isModelPartEnabled(PlayerModelPart.RIGHT_SLEEVE);
		model.leftSleeve.visible = on.isModelPartEnabled(PlayerModelPart.LEFT_SLEEVE);
		model.rightPants.visible = on.isModelPartEnabled(PlayerModelPart.RIGHT_PANTS_LEG);
		model.leftPants.visible = on.isModelPartEnabled(PlayerModelPart.LEFT_PANTS_LEG);
	}

	static void end() {
		if (!now.isEmpty()) Flat.g.guiRenderState.submitPicturesInPictureState(now);
	}

	static float high() {
		return high;
	}

	/** x: the middle, feet: where he stands, tall: without the hat. pitch: from how far above you see him. light: with less than 1 he is dark. */
	static void draw(float x, float feet, float tall, float yaw, float pitch, Pose pose, float light) {
		now.add(x, feet, tall, high, yaw, pitch, pose, light);
	}
}
