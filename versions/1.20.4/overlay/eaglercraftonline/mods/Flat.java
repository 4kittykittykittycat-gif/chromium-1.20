package eaglercraftonline.mods;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** The quiet look of our own menus: dark panels you can see through a little, one blue for what is on. */
public final class Flat {
	public static final int ON = 0xFF7ABEFF, WHITE = 0xFFFFFF, TEXT = 0xECEEF2, DIM = 0xA0A5B0, FAINT = 0x757A87;
	public static final int PANEL = 0xF0141519, LIGHT = 0x1AFFFFFF, LIGHTER = 0x26FFFFFF;
	/** What is drawn on right now. */
	public static GuiGraphics g;

	private Flat() {
	}

	/** Everything that r draws goes to the graphics card at once. */
	public static void together(GuiGraphics on, Runnable r) {
		g = on;
		on.drawManaged(r);
	}

	/** What comes now is in front of items and little players, until pop(). */
	public static void front(float z) {
		g.pose().translate(0.0F, 0.0F, z);
	}

	public static void fill(int x, int y, int to, int down, int argb) {
		g.fill(x, y, to, down, argb);
	}

	public static void push() {
		g.pose().pushPose();
	}

	public static void pop() {
		g.pose().popPose();
	}

	public static void move(float x, float y) {
		g.pose().translate(x, y, 0.0F);
	}

	public static void scale(float s) {
		g.pose().scale(s, s, 1.0F);
	}

	/** A box without its four corner pixels. */
	public static void box(int x, int y, int w, int h, int argb) {
		fill(x + 1, y, x + w - 1, y + 1, argb);
		fill(x, y + 1, x + w, y + h - 1, argb);
		fill(x + 1, y + h - 1, x + w - 1, y + h, argb);
	}

	/** A panel with a thin light edge, so it stands out in the Nether as well as in the snow. */
	public static void panel(int x, int y, int w, int h) {
		fill(x, y - 1, x + w, y, 0x22FFFFFF);
		fill(x, y + h, x + w, y + h + 1, 0x22FFFFFF);
		fill(x - 1, y, x, y + h, 0x22FFFFFF);
		fill(x + w, y, x + w + 1, y + h, 0x22FFFFFF);
		fill(x, y, x + w, y + h, PANEL);
	}

	/** An on/off switch, 18 by 10. slide: 0 off, 1 on, and everything between while it moves. */
	public static void toggle(int x, int y, float slide) {
		box(x, y, 18, 10, slide > 0.5F ? ON : 0x30FFFFFF);
		box(x + 1 + Math.round(slide * 8.0F), y + 1, 8, 8, slide > 0.5F ? 0xFFFFFFFF : 0xFF969BA6);
	}

	public static void text(String s, int x, int y, int rgb) {
		g.drawString(Mod.mc.font, s, x, y, rgb, false);
	}

	/** With a shadow, for what stands right on the world. */
	public static void clear(String s, int x, int y, int rgb) {
		g.drawString(Mod.mc.font, s, x, y, rgb, true);
	}

	public static int wide(String s) {
		return Mod.mc.font.width(s);
	}

	public static void middle(String s, int x, int y, int rgb) {
		text(s, x - wide(s) / 2, y, rgb);
	}

	public static void right(String s, int x, int y, int rgb) {
		text(s, x - wide(s), y, rgb);
	}

	/** What fits into this width, with dots when it is too long. */
	public static String fit(String s, int room) {
		return wide(s) <= room ? s : Mod.mc.font.plainSubstrByWidth(s, Math.max(0, room - 6)) + "...";
	}

	/** A plain button in this look. */
	public static class Push extends Button {
		public boolean chosen, strong;
		/** On the right side of it, small. */
		public String more = "";

		public Push(int x, int y, int w, int h, String s, Button.OnPress p) {
			super(x, y, w, h, Component.literal(s), p, DEFAULT_NARRATION);
		}

		public final String says() {
			return this.getMessage().getString();
		}

		/** The mouse is on it, or the Tab key went to it. A click alone doesn't keep it light. */
		public final boolean isOver() {
			return this.isHovered() || this.isFocused() && Mod.mc.getLastInputType().isKeyboard();
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			boolean over = this.isOver();
			int x = this.getX(), y = this.getY();
			if (this.strong) box(x, y, this.width, this.height, over ? 0xFF9CCEFF : ON);
			else if (this.chosen || over) box(x, y, this.width, this.height, this.chosen ? LIGHTER : LIGHT);
			int ty = y + (this.height - 8) / 2;
			if (!this.more.isEmpty()) {
				text(fit(this.says(), this.width - 22), x + 7, ty, this.chosen ? WHITE : over ? TEXT : DIM);
				right(this.more, x + this.width - 7, ty, this.chosen ? DIM : FAINT);
			} else middle(this.says(), x + this.width / 2, ty, this.strong ? 0x10121A : over ? WHITE : TEXT);
		}
	}
}
