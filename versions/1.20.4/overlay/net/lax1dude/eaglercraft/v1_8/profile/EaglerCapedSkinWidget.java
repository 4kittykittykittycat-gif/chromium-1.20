package net.lax1dude.eaglercraft.v1_8.profile;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import eaglercraftonline.emotes.Dance;
import eaglercraftonline.emotes.Dancer;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** A player in a menu the way they look in game: skin with its outer layer, cape and hat, breathing a little. Hold the mouse on them and drag to turn. */
public class EaglerCapedSkinWidget extends AbstractWidget {

	private static final int FULL_BRIGHT = 15728880;

	private final PlayerModel<AbstractClientPlayer> wide, slim;
	private final Supplier<PlayerSkin> skin;
	private final Supplier<ResourceLocation> capeTexture;
	protected Spin spin = new Spin(25.0F);

	public EaglerCapedSkinWidget(int width, int height, EntityModelSet models, Supplier<PlayerSkin> skin, Supplier<ResourceLocation> capeTexture) {
		super(0, 0, width, height, CommonComponents.EMPTY);
		this.wide = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
		this.slim = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		this.wide.young = false;
		this.slim.young = false;
		this.skin = skin;
		this.capeTexture = capeTexture;
	}

	/** For capes: shows the player's back. */
	public EaglerCapedSkinWidget fromBehind() {
		this.spin = new Spin(155.0F);
		return this;
	}

	/** How much of their own height the hat needs on top. */
	protected float over() {
		return eaglercraftonline.Hats.over(eaglercraftonline.ChromiumLook.texture(this.skin.get())) / 2.0F;
	}

	/** How tall the player is, without a hat. */
	protected float tall() {
		return Math.min(this.getHeight() * 0.79F, (this.getHeight() - 12) / (1.0F + this.over()));
	}

	@Override
	protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float a) {
		float tall = this.tall();
		this.draw(g, this.getX() + this.getWidth() / 2.0F, this.getY() + this.getHeight() - (this.getHeight() - tall * (1.0F + this.over())) / 2.0F, tall);
	}

	/** x: the middle, feet: where they stand, tall: how tall the player is without a hat. */
	protected void draw(GuiGraphics g, float x, float feet, float tall) {
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(x, feet, 100.0F);
		float scale = tall / 2.0F;
		pose.scale(scale, scale, scale);
		pose.mulPose(Axis.YP.rotationDegrees(this.spin.yaw()));
		g.flush();
		Lighting.setupForEntityInInventory();
		pose.mulPoseMatrix(new Matrix4f().scaling(1.0F, 1.0F, -1.0F));
		pose.translate(0.0F, -1.5F, 0.0F);
		PlayerSkin s = this.skin.get();
		PlayerModel<AbstractClientPlayer> model = s.model() == PlayerSkin.Model.SLIM ? this.slim : this.wide;
		eaglercraftonline.Hats.show(model, s.texture());
		float t = this.stand(model);
		Dance dance = this.dance();
		model.eoPose = dance == null ? null : dance.of(model);
		model.renderToBuffer(pose, g.bufferSource().getBuffer(model.renderType(s.texture())), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
		ResourceLocation cape = this.capeTexture == null ? null : this.capeTexture.get();
		if (cape != null) {
			// same place as CapeLayer for a player who stands still
			pose.pushPose();
			Dancer.body(model, pose);
			pose.translate(0.0F, 0.0F, 0.125F);
			pose.mulPose(Axis.XP.rotationDegrees(7.0F + Mth.sin(t * 0.085F) * 1.5F));
			pose.mulPose(Axis.YP.rotationDegrees(180.0F));
			model.renderCloak(pose, g.bufferSource().getBuffer(RenderType.entitySolid(cape)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		model.eoPose = null;
		pose.popPose();
		g.flush();
		Lighting.setupFor3DItems();
	}

	/** What they do instead of standing around, or null. */
	protected Dance dance() {
		return null;
	}

	/** Standing around, like the game does it. */
	private float stand(PlayerModel<AbstractClientPlayer> model) {
		float t = (Util.getMillis() % 3600000L) / 50.0F;
		turn(model.head, Mth.sin(t * 0.045F) * 0.04F, Mth.sin(t * 0.035F) * 0.12F, 0.0F);
		float swing = Mth.sin(t * 0.067F) * 0.05F, out = Mth.cos(t * 0.09F) * 0.05F + 0.05F;
		turn(model.rightArm, swing, 0.0F, out);
		turn(model.leftArm, -swing, 0.0F, -out);
		model.hat.copyFrom(model.head);
		model.rightSleeve.copyFrom(model.rightArm);
		model.leftSleeve.copyFrom(model.leftArm);
		return t;
	}

	private static void turn(ModelPart part, float x, float y, float z) {
		part.xRot = x;
		part.yRot = y;
		part.zRot = z;
	}

	@Override
	protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
		this.spin.drag(dx, this.tall());
	}

	@Override
	public void playDownSound(SoundManager sounds) {
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}

	@Override
	public ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}
}
