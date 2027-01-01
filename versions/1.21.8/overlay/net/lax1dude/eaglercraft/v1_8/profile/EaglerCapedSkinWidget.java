package net.lax1dude.eaglercraft.v1_8.profile;

import java.util.function.Supplier;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The player on Edit Profile, with cape. Looks at the mouse until it is turned by hand. Since 1.21.6 screens only say what to draw,
 * so this describes a player who stands still, and the game draws it like the one in the inventory.
 */
public class EaglerCapedSkinWidget extends AbstractWidget {

	private final Supplier<PlayerSkin> skin;
	private final Supplier<ResourceLocation> capeTexture;
	private float rotationX = -5.0F;
	private float rotationY = 30.0F;
	private boolean dragged;
	private float side;

	public EaglerCapedSkinWidget(int width, int height, EntityModelSet models, Supplier<PlayerSkin> skin, Supplier<ResourceLocation> capeTexture) {
		super(0, 0, width, height, CommonComponents.EMPTY);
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
		ResourceLocation cape = this.capeTexture == null ? null : this.capeTexture.get();
		PlayerRenderState player = new PlayerRenderState();
		player.entityType = EntityType.PLAYER;
		player.skin = new PlayerSkin(s.texture(), s.textureUrl(), cape, null, s.model(), s.secure());
		player.boundingBoxWidth = 0.6F;
		player.boundingBoxHeight = 1.8F;
		player.eyeHeight = 1.62F;
		player.bodyRot = 180.0F + this.rotationY;
		Quaternionf turn = new Quaternionf().rotateZ((float) Math.PI).rotateX(this.rotationX * (float) (Math.PI / 180.0));
		g.submitEntityRenderState(player, 0.97F * this.getHeight() / (eaglercraftonline.ChromiumLook.hasHat(s) ? 2.55F : 2.125F), new Vector3f(0.0F, 0.9625F, 0.0F), turn, null, this.getX(), this.getY(), this.getRight(), this.getBottom());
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
