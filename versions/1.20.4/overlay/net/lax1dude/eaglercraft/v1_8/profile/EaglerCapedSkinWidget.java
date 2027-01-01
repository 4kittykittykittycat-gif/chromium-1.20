package net.lax1dude.eaglercraft.v1_8.profile;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Supplier;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** The player on Edit Profile, with cape. Looks at the mouse until it is turned by hand. */
public class EaglerCapedSkinWidget extends AbstractWidget {

	private static final int FULL_BRIGHT = 15728880;

	private final PlayerModel<AbstractClientPlayer> wide, slim;
	private final Supplier<PlayerSkin> skin;
	private final Supplier<ResourceLocation> capeTexture;
	private float rotationX = -5.0F;
	private float rotationY = 30.0F;
	private boolean dragged;
	private float side;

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
		this.side = 180.0F;
		return this;
	}

	@Override
	protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float a) {
		if (!this.dragged) {
			this.rotationY = this.side + Mth.clamp((mouseX - (this.getX() + this.getWidth() / 2.0F)) * -0.4F, -70.0F, 70.0F);
			this.rotationX = Mth.clamp((mouseY - (this.getY() + this.getHeight() / 4.0F)) * -0.15F, -25.0F, 25.0F);
		}
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.translate(this.getX() + this.getWidth() / 2.0F, (float) (this.getY() + this.getHeight()), 100.0F);
		float scale = 0.97F * this.getHeight() / (eaglercraftonline.ChromiumLook.hasHat(this.skin.get()) ? 2.55F : 2.125F);
		pose.scale(scale, scale, scale);
		pose.translate(0.0F, -0.0625F, 0.0F);
		pose.last().pose().rotateAround(Axis.XP.rotationDegrees(this.rotationX), 0.0F, -1.0625F, 0.0F);
		pose.mulPose(Axis.YP.rotationDegrees(this.rotationY));
		g.flush();
		Lighting.setupForEntityInInventory();
		pose.mulPoseMatrix(new Matrix4f().scaling(1.0F, 1.0F, -1.0F));
		pose.translate(0.0F, -1.5F, 0.0F);
		PlayerSkin s = this.skin.get();
		PlayerModel<AbstractClientPlayer> model = s.model() == PlayerSkin.Model.SLIM ? this.slim : this.wide;
		eaglercraftonline.SantaHat.show(model.hat, s.texture());
		model.renderToBuffer(pose, g.bufferSource().getBuffer(model.renderType(s.texture())), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
		ResourceLocation cape = this.capeTexture == null ? null : this.capeTexture.get();
		if (cape != null) {
			// same place as CapeLayer for a player who stands still
			pose.pushPose();
			pose.translate(0.0F, 0.0F, 0.125F);
			pose.mulPose(Axis.XP.rotationDegrees(6.0F));
			pose.mulPose(Axis.YP.rotationDegrees(180.0F));
			model.renderCloak(pose, g.bufferSource().getBuffer(RenderType.entitySolid(cape)), FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		pose.popPose();
		g.flush();
		Lighting.setupFor3DItems();
	}

	@Override
	protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
		this.dragged = true;
		this.rotationX = Mth.clamp(this.rotationX - (float) dy * 2.5F, -50.0F, 50.0F);
		this.rotationY += (float) dx * 2.5F;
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
