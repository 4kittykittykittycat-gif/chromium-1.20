package net.lax1dude.eaglercraft.v1_8.profile;

import eaglercraftonline.emotes.Dance;
import java.util.function.Supplier;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A player in a menu the way they look in game: skin with its outer layer, cape and hat, breathing a little. Hold the mouse on them
 * and drag to turn. Since 1.21.6 screens only say what to draw, so this describes the player, and the game draws them like the one
 * in the inventory.
 */
public class EaglerCapedSkinWidget extends AbstractWidget {

	private final Supplier<PlayerSkin> skin;
	private final Supplier<Identifier> capeTexture;
	private final AvatarRenderState player = new AvatarRenderState();
	private final Quaternionf upright = new Quaternionf().rotateZ((float) Math.PI);
	protected Spin spin = new Spin(25.0F);

	public EaglerCapedSkinWidget(int width, int height, EntityModelSet models, Supplier<PlayerSkin> skin, Supplier<Identifier> capeTexture) {
		super(0, 0, width, height, CommonComponents.EMPTY);
		this.skin = skin;
		this.capeTexture = capeTexture;
		this.player.entityType = EntityType.PLAYER;
		this.player.boundingBoxWidth = 0.6F;
		this.player.boundingBoxHeight = 1.8F;
		this.player.eyeHeight = 1.62F;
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

	/** What they do instead of standing around, or null. */
	protected Dance dance() {
		return null;
	}

	/** x: the middle, feet: where they stand, tall: how tall the player is without a hat. */
	protected void draw(GuiGraphics g, float x, float feet, float tall) {
		PlayerSkin s = this.skin.get();
		Identifier cape = this.capeTexture == null ? null : this.capeTexture.get();
		PlayerSkin now = this.player.skin;
		if (now.body() != s.body() || (now.cape() == null ? null : now.cape().texturePath()) != cape || now.model() != s.model()) {
			this.player.skin = PlayerSkin.insecure(s.body(), EaglerProfile.asset(cape), null, s.model());
		}
		// standing around, like the game does it: arms by themselves, head and cape from here
		float t = (Util.getMillis() % 3600000L) / 50.0F;
		this.player.ageInTicks = t;
		this.player.xRot = Mth.sin(t * 0.045F) * 2.3F;
		this.player.yRot = Mth.sin(t * 0.035F) * 6.9F;
		this.player.capeFlap = 1.0F + Mth.sin(t * 0.085F) * 1.5F;
		this.player.bodyRot = 180.0F + this.spin.yaw();
		this.player.eoDance = this.dance();
		// the game makes players a bit smaller than their model (15/16), and it only draws inside of this box, around its middle
		float scale = tall / 1.875F;
		float wide = this.player.eoDance == null ? 0.6F : 0.9F, more = this.player.eoDance == null ? 0.0F : tall * 0.25F; // arms and steps need room
		int x0 = Math.round(x - tall * wide), x1 = Math.round(x + tall * wide);
		int y0 = Math.round(feet - tall * (1.0F + this.over()) - more) - 6, y1 = Math.round(feet + tall * 0.1F) + 2;
		g.submitEntityRenderState(this.player, scale, new Vector3f((x - (x0 + x1) / 2.0F) / scale, (feet - (y0 + y1) / 2.0F) / scale, 0.0F), this.upright, null, x0, y0, x1, y1);
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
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
