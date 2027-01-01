package eaglercraftonline.emotes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.StringTextComponent;

/**
 * The emote wheel. Hold its key, go to an emote and let go, or press the key shortly and click. In the world it is no screen: you
 * keep walking and looking the same way, only the mouse moves on the wheel. Over the main menu it is one.
 */
public final class EmoteWheel {
	private static final Wheel WHEEL = new Wheel();
	/** Shorter than this is a press, longer is holding it, in seconds. */
	private static final float PRESS = 0.35F;
	private static final float REACH = 120.0F;
	private static boolean open, stays, moved;
	private static float shown, held, px, py;

	private EmoteWheel() {
	}

	/** In the world. */
	public static boolean isOpen() {
		return open;
	}

	private static void start() {
		stays = moved = false;
		shown = held = px = py = 0.0F;
		WHEEL.page = 0;
		WHEEL.over = Wheel.MIDDLE;
		Emotes.ask(true);
	}

	/** Every frame. */
	static void frame(Minecraft mc, float d) {
		KeyBinding key = mc.gameSettings.keyBindEmotes;
		if (open || mc.currentScreen instanceof Over) {
			shown = Math.min(1.0F, shown + d / 0.12F);
			if ((int) (held * 3.0F) != (int) ((held += d) * 3.0F)) Emotes.ask(true);
		}
		if (mc.currentScreen != null || mc.world == null || mc.player == null || mc.loadingGui != null) {
			open = false;
			return;
		}
		boolean pressed = false;
		while (key.isPressed()) pressed = true;
		if (!open) {
			if (!pressed || mc.player.isSpectator()) return;
			open = true;
			start();
		} else if (stays ? pressed : !key.isKeyDown()) {
			if (stays) pick(true);
			else released();
		}
	}

	/** The key went up: after a short press the wheel stays, for clicking. */
	private static void released() {
		if (held < PRESS && !moved) stays = true;
		else pick(true);
	}

	/** Does what is under the mouse. last: the key went up, so the wheel goes away whatever that is, only on an arrow it turns the page and stays. */
	private static void pick(boolean last) {
		int at = WHEEL.over, slice = WHEEL.slice();
		if (at == Wheel.BACK || at == Wheel.NEXT) {
			WHEEL.turn(at == Wheel.NEXT ? 1 : -1);
			stays = true;
			return;
		}
		String id = slice < 0 ? "" : Slices.in(slice);
		if (slice >= 0 && id.isEmpty() && !last) return;
		boolean stop = at == Wheel.MIDDLE && Emotes.plays();
		close();
		if (!id.isEmpty()) Emotes.play(id);
		else if (stop) Emotes.stop();
	}

	private static void close() {
		open = false;
		Screen s = Minecraft.getInstance().currentScreen;
		if (s instanceof Over) s.onClose();
	}

	// ---- the mouse in the world ----

	/** The mouse moved this far, in the window's pixels. true: it is on the wheel, you don't turn. */
	public static boolean move(double dx, double dy) {
		if (!open) return false;
		double scale = Minecraft.getInstance().mainWindow.getGuiScaleFactor() * WHEEL.size;
		px += (float) (dx / scale);
		py += (float) (dy / scale);
		float r = (float) Math.sqrt(px * px + py * py);
		if (r > REACH) {
			px *= REACH / r;
			py *= REACH / r;
		}
		moved |= r > 12.0F;
		WHEEL.over = WHEEL.at(WHEEL.x + px * WHEEL.size, WHEEL.y + py * WHEEL.size, true);
		return true;
	}

	/** A mouse button goes down. true: it was for the wheel. Going up is always the game's, so nothing stays pressed. */
	public static boolean click(int button) {
		if (!open || Minecraft.getInstance().gameSettings.keyBindEmotes.matchesMouseKey(button)) return false;
		if (button == 0) pick(false);
		else if (button == 1) close();
		return true;
	}

	public static boolean scroll(double by) {
		if (!open) return false;
		if (by != 0.0) WHEEL.turn(by > 0.0 ? -1 : 1);
		return true;
	}

	// ---- the picture ----

	/** Over the world, instead of everything else that is on the screen there. */
	public static void draw() {
		Minecraft mc = Minecraft.getInstance();
		draw(mc.mainWindow.getScaledWidth(), mc.mainWindow.getScaledHeight());
		if (WHEEL.over == Wheel.MIDDLE && Emotes.plays()) return; // there is a word in the middle
		Shape.begin();
		Shape.dot(WHEEL.x + px * WHEEL.size, WHEEL.y + py * WHEEL.size, 2.9F, Shape.fade(0xB0000000, shown));
		Shape.dot(WHEEL.x + px * WHEEL.size, WHEEL.y + py * WHEEL.size, 2.1F, Shape.fade(0xFFFFFFFF, shown));
		Shape.end();
	}

	private static void draw(int w, int h) {
		Minecraft mc = Minecraft.getInstance();
		AbstractGui.fill(0, 0, w, h, Shape.fade(0x6E000000, shown));
		WHEEL.x = w / 2.0F;
		WHEEL.y = h / 2.0F - (h > 300 ? 4.0F : 7.0F);
		WHEEL.size = Math.min(1.0F, Math.min((h - 46) / 282.0F, (w - 12) / 290.0F));
		int slice = WHEEL.slice();
		String id = slice < 0 ? "" : Slices.in(slice), word = "", below = "";
		int color = 0xFFFFFF;
		if (!id.isEmpty()) {
			word = Clip.of(id).name;
			below = (stays ? "Click to play" : "Release " + mc.gameSettings.keyBindEmotes.getLocalizedName() + " to play");
		} else if (slice >= 0) {
			word = "Empty";
			color = 0xA0A5B0;
			below = "Put an emote here: Mods, then Emotes";
		} else if (WHEEL.over == Wheel.MIDDLE && Emotes.plays()) {
			word = "Stop";
			color = 0xFF8C8C;
			below = stays ? "Click to stop" : "Release " + mc.gameSettings.keyBindEmotes.getLocalizedName() + " to stop";
		}
		WHEEL.draw(shown, word, color);
		int a = Math.max(8, Math.round(210.0F * shown));
		if (!below.isEmpty()) mc.fontRenderer.drawStringWithShadow(below, w / 2 - mc.fontRenderer.getStringWidth(below) / 2, h - (h > 300 ? 22 : 13), a << 24 | 0xFFFFFF);
	}

	// ---- over the main menu ----

	/** The wheel with the panorama behind it. The you in the menu does what you pick. */
	public static void openOver(Screen menu) {
		start();
		Minecraft.getInstance().displayGuiScreen(new Over(menu));
	}

	private static final class Over extends Screen {
		private final Screen menu;
		private boolean down = true, seen;
		private int mx, my;

		private Over(Screen menu) {
			super(new StringTextComponent("Emotes"));
			this.menu = menu;
		}

		@Override
		public void render(int mouseX, int mouseY, float partialTicks) {
			if (this.seen && (Math.abs(mouseX - this.mx) > 3 || Math.abs(mouseY - this.my) > 3)) moved = true;
			if (!this.seen) {
				this.mx = mouseX;
				this.my = mouseY;
				this.seen = true;
			}
			MainMenuScreen.eoBehind(this.width, this.height, partialTicks);
			WHEEL.over = WHEEL.at(mouseX, mouseY, true);
			EmoteWheel.draw(this.width, this.height);
		}

		@Override
		public boolean keyPressed(int key, int scan, int mods) {
			if (this.mc.gameSettings.keyBindEmotes.matchesKey(key, scan)) {
				if (!this.down) { // pressed again
					this.down = true;
					pick(true);
				}
				return true;
			}
			if (key == 262 || key == 263) { // right, left
				WHEEL.turn(key == 262 ? 1 : -1);
				return true;
			}
			if (isCloseKey(key, scan)) {
				this.onClose();
				return true;
			}
			return super.keyPressed(key, scan, mods);
		}

		@Override
		public boolean keyReleased(int key, int scan, int mods) {
			if (!this.mc.gameSettings.keyBindEmotes.matchesKey(key, scan)) return super.keyReleased(key, scan, mods);
			this.down = false;
			if (!stays) released();
			return true;
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) {
			if (button == 0) pick(false);
			else if (button == 1) this.onClose();
			return true;
		}

		@Override
		public boolean mouseScrolled(double x, double y, double by) {
			WHEEL.turn(by > 0.0 ? -1 : 1);
			return true;
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}

		@Override
		public void onClose() {
			this.mc.displayGuiScreen(this.menu);
		}
	}

	static String json() {
		boolean over = Minecraft.getInstance().currentScreen instanceof Over;
		return "{\"open\":" + (open || over) + ",\"stays\":" + stays + ",\"page\":" + WHEEL.page + ",\"over\":" + WHEEL.over + ",\"x\":" + WHEEL.x + ",\"y\":" + WHEEL.y + ",\"size\":" + WHEEL.size + ",\"px\":" + px + ",\"py\":" + py + "}";
	}
}
