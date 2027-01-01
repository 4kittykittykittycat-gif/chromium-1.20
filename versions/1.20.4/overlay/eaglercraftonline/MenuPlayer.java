package eaglercraftonline;

import net.lax1dude.eaglercraft.v1_8.profile.EaglerCapedSkinWidget;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.lax1dude.eaglercraft.v1_8.profile.Spin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** You in the main menu, in everything you wear: standing next to the buttons, on the same line, as tall as they are together, with your name above. Hold the mouse on yourself and drag to turn. */
public final class MenuPlayer extends EaglerCapedSkinWidget {
	private static final Spin SPIN = new Spin(-24.0F); // a bit towards the buttons. Stays the way it was left when you come back to the menu
	private static final float TALL = 104.0F, GAP = 12.0F;

	private static MenuPlayer shown; // for the tests
	private final int right, bottom, screen;
	private float tall, middle;

	/**
	 * right: where the buttons end, bottom: the line they stand on. Always the same place and size next to the buttons, whatever
	 * the window looks like. Only when there is no room it gets smaller, and in a very narrow window there are only the buttons.
	 */
	public MenuPlayer(int right, int bottom, int screen) {
		super(1, 1, Minecraft.getInstance().getEntityModels(), () -> ChromiumLook.preview(EaglerProfile.getPlayerSkin()), ChromiumLook::myCape);
		this.spin = SPIN;
		this.right = right;
		this.bottom = bottom;
		this.screen = screen;
		shown = this;
		ServerPings.warmUp();
		this.place();
	}

	private static Component name() {
		String name = EaglerProfile.getName();
		return ChromiumTag.name(name, Component.literal(name));
	}

	private void place() {
		float over = this.over(), t = Math.min(Math.min(TALL, (this.screen - this.right - GAP - 8.0F) / 0.6F), (this.bottom - 100.0F) / (1.0F + over) + 24.0F);
		this.tall = t < 60.0F ? 0.0F : t;
		float half = Math.max(this.tall * 0.3F, Minecraft.getInstance().font.width(name()) / 2.0F + 3.0F);
		this.middle = this.right + GAP + half;
		if (this.middle + half > this.screen - 4.0F) this.middle = Math.max(this.right + GAP + this.tall * 0.3F, this.screen - 4.0F - half);
		int w = (int) (this.tall * 0.6F), h = (int) (this.tall * (1.0F + over)) + 4;
		this.setWidth(w);
		this.height = this.tall == 0.0F ? 0 : h;
		this.setX((int) (this.middle - w / 2.0F));
		this.setY(this.bottom + 2 - h);
	}

	@Override
	protected eaglercraftonline.emotes.Dance dance() {
		return eaglercraftonline.emotes.Emotes.menu();
	}

	@Override
	protected float tall() {
		return Math.max(60.0F, this.tall);
	}

	@Override
	protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float a) {
		this.place();
		if (this.tall == 0.0F) return;
		// a soft shadow on the ground
		int x = Math.round(this.middle), h = Math.max(2, Math.round(this.tall * 0.05F));
		for (int ring = 0; ring < 6; ++ring) {
			double r = 1.0 - ring * 0.13;
			for (int y = -h; y < h; ++y) {
				double d = (y + 0.5) / (h * r);
				int half = d * d >= 1.0 ? 0 : (int) Math.round(Math.sqrt(1.0 - d * d) * this.tall * 0.3 * r);
				if (half > 0) g.fill(x - half, this.bottom + y, x + half, this.bottom + y + 1, 0x1C000000);
			}
		}
		this.draw(g, this.middle, this.bottom, this.tall);
		Font font = Minecraft.getInstance().font;
		Component name = name();
		int wide = font.width(name);
		if (wide + 14 > this.screen - this.right) return;
		int nx = Math.round(this.middle - wide / 2.0F), ny = Math.round(this.bottom - this.tall * (1.0F + this.over())) - 15;
		g.fill(nx - 3, ny - 2, nx + wide + 3, ny + 10, 0x60000000);
		g.drawString(font, name, nx, ny, 0xFFFFFFFF);
	}

	/** x, feet, tall, how much the hat needs on top, yaw, skin, cape. */
	public static String view() {
		if (shown == null) return "null";
		MenuPlayer m = shown;
		var skin = ChromiumLook.texture(ChromiumLook.preview(EaglerProfile.getPlayerSkin()));
		return "{\"x\":" + m.middle + ",\"feet\":" + m.bottom + ",\"tall\":" + m.tall + ",\"over\":" + m.over() + ",\"yaw\":" + SPIN.yaw() + ",\"skin\":\"" + skin
				+ "\",\"cape\":\"" + ChromiumLook.myCape() + "\",\"hat\":\"" + ChromiumLook.hat(skin) + "\"}";
	}
}
