package net.lax1dude.eaglercraft.v1_8.profile;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerCapeModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/** The player in Edit Profile, with the cape. Follows the mouse until it's dragged. */
public class EaglerCapedSkinWidget extends AbstractWidget {

	/** The game draws a player for a menu into a picture of its own first (GuiSkinRenderer). This one takes a cape along. */
	public static final class CapedModel extends PlayerModel {
		private final PlayerCapeModel cape;
		@Nullable
		Identifier texture;

		CapedModel(ModelPart body, boolean slim, ModelPart cape) {
			super(body, slim);
			this.cape = new PlayerCapeModel(cape);
			this.cape.setupAnim(new AvatarRenderState());
		}

		public void drawCape(PoseStack pose, MultiBufferSource buffers) {
			if (this.texture != null) {
				this.cape.renderToBuffer(pose, buffers.getBuffer(RenderTypes.entitySolid(this.texture)), 15728880, OverlayTexture.NO_OVERLAY);
			}
		}
	}

	private final CapedModel wide, slim;
	private final Supplier<PlayerSkin> skin;
	private final Supplier<Identifier> capeTexture;
	private float rotationX = -5.0F;
	private float rotationY = 30.0F;
	private boolean dragged;
	private float side;

	public EaglerCapedSkinWidget(int width, int height, EntityModelSet models, Supplier<PlayerSkin> skin, Supplier<Identifier> capeTexture) {
		super(0, 0, width, height, CommonComponents.EMPTY);
		this.wide = new CapedModel(models.bakeLayer(ModelLayers.PLAYER), false, models.bakeLayer(ModelLayers.PLAYER_CAPE));
		this.slim = new CapedModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true, models.bakeLayer(ModelLayers.PLAYER_CAPE));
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
		PlayerSkin s = this.skin.get();
		CapedModel model = s.model() == PlayerModelType.SLIM ? this.slim : this.wide;
		model.texture = this.capeTexture == null ? null : this.capeTexture.get();
		eaglercraftonline.SantaHat.show(model.hat, s.body().texturePath());
		g.submitSkinRenderState(model, s.body().texturePath(), 0.97F * this.getHeight() / (eaglercraftonline.ChromiumLook.hasHat(s) ? 2.55F : 2.125F), this.rotationX, this.rotationY, -1.0625F,
			this.getX(), this.getY(), this.getRight(), this.getBottom());
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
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
