package eaglercraftonline;

import net.lax1dude.eaglercraft.v1_8.profile.EaglerCapedSkinWidget;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.lax1dude.eaglercraft.v1_8.profile.Spin;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** You in the main menu, in everything you wear, floating next to the buttons. Hold the mouse on yourself and drag to turn. */
public final class MenuPlayer extends EaglerCapedSkinWidget {
	private static final Spin SPIN = new Spin(28.0F); // stays the way it was left when you come back to the menu

	private static MenuPlayer shown; // for the tests
	private final int left, middle, screen;
	private float tall;

	/** left: where the buttons start, top and bottom: of all the buttons together. Everything follows from the size of the window. */
	public MenuPlayer(int left, int top, int bottom, int screen) {
		super(1, 1, Minecraft.getInstance().getEntityModels(), () -> ChromiumLook.preview(EaglerProfile.getPlayerSkin()), ChromiumLook::myCape);
		this.spin = SPIN;
		this.left = left;
		this.middle = (top + bottom) / 2;
		this.screen = screen;
		shown = this;
		this.place();
	}

	/** As tall as there is room next to the buttons (half as wide as tall), and never more than half of the window. */
	private float place() {
		float over = this.over(), t = Math.min(Math.min(this.left * 1.35F, this.screen * 0.5F), (this.screen - 44.0F) / (1.0F + over));
		this.tall = t < 44.0F ? 0.0F : t; // a very narrow window only has room for the buttons
		float feet = Math.min(this.screen - 18.0F, this.middle + this.tall * (1.0F + over) / 2.0F);
		feet = Math.max(feet, 12.0F + this.tall * (1.0F + over));
		int w = (int) (this.tall * 0.72F), h = (int) (this.tall * (1.0F + over)) + 8;
		this.setWidth(w);
		this.height = this.tall == 0.0F ? 0 : h;
		this.setX((this.left - w) / 2);
		this.setY((int) feet + 4 - h);
		return feet;
	}

	@Override
	protected float tall() {
		return Math.max(44.0F, this.tall);
	}

	@Override
	protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float a) {
		float feet = this.place();
		if (this.tall == 0.0F) return;
		float t = (Util.getMillis() % 3600000L) / 1000.0F;
		this.draw(g, this.left * 0.5F, feet + Mth.sin(t * 1.4F) * this.tall * 0.018F, this.tall);
	}

	/** x, feet, tall, how much the hat needs on top, yaw, skin, cape. */
	public static String view() {
		if (shown == null) return "";
		MenuPlayer m = shown;
		var skin = ChromiumLook.texture(ChromiumLook.preview(EaglerProfile.getPlayerSkin()));
		return "{\"x\":" + m.left * 0.5F + ",\"feet\":" + m.place() + ",\"tall\":" + m.tall + ",\"over\":" + m.over() + ",\"yaw\":" + SPIN.yaw() + ",\"skin\":\"" + skin
				+ "\",\"cape\":\"" + ChromiumLook.myCape() + "\",\"hat\":\"" + ChromiumLook.hat(skin) + "\"}";
	}
}
