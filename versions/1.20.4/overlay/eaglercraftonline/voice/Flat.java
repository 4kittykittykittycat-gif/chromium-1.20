package eaglercraftonline.voice;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The quiet look of our own menus: dark panels you can see through a little, one blue for what is on. All drawing of the voice chat is in here. */
public final class Flat {
	public static final int ON = 0xFF7ABEFF, WHITE = 0xFFFFFF, TEXT = 0xECEEF2, DIM = 0xA0A5B0, FAINT = 0x757A87;
	public static final int PANEL = 0xF0141519, LIGHT = 0x1AFFFFFF, LIGHTER = 0x26FFFFFF;
	/** The big icons, 16 by 16. The crossed one comes right after the other. */
	public static final int MIC = 0, MUTED = 1, SPEAKER = 2, SOUND_OFF = 3, SLIDERS = 4;
	private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/chromium_voice.png");
	/** Where everything is drawn right now. */
	static GuiGraphics g;

	private Flat() {
	}

	static void fill(int x0, int y0, int x1, int y1, int argb) {
		g.fill(x0, y0, x1, y1, argb);
	}

	/** A box without its four corner pixels. */
	static void box(int x, int y, int w, int h, int argb) {
		fill(x + 1, y, x + w - 1, y + 1, argb);
		fill(x, y + 1, x + w, y + h - 1, argb);
		fill(x + 1, y + h - 1, x + w - 1, y + h, argb);
	}

	/** A panel with a thin light edge, so it stands out in the Nether as well as in the snow. */
	static void panel(int x, int y, int w, int h) {
		fill(x, y - 1, x + w, y, 0x22FFFFFF);
		fill(x, y + h, x + w, y + h + 1, 0x22FFFFFF);
		fill(x - 1, y, x, y + h, 0x22FFFFFF);
		fill(x + w, y, x + w + 1, y + h, 0x22FFFFFF);
		fill(x, y, x + w, y + h, PANEL);
	}

	/** An on/off switch, 18 by 10. slide: 0 off, 1 on, and everything between while it moves. */
	static void toggle(int x, int y, float slide) {
		box(x, y, 18, 10, slide > 0.5F ? ON : 0x30FFFFFF);
		box(x + 1 + Math.round(slide * 8.0F), y + 1, 8, 8, slide > 0.5F ? 0xFFFFFFFF : 0xFF969BA6);
	}

	static void text(String s, int x, int y, int rgb) {
		g.drawString(Minecraft.getInstance().font, s, x, y, 0xFF000000 | rgb, false);
	}

	static void text(Component s, int x, int y, int rgb) {
		g.drawString(Minecraft.getInstance().font, s, x, y, 0xFF000000 | rgb, false);
	}

	/** In lines of this width. */
	static void lines(String s, int x, int y, int w, int rgb) {
		g.drawWordWrap(Minecraft.getInstance().font, Component.literal(s), x, y, w, 0xFF000000 | rgb);
	}

	static int wide(String s) {
		return Minecraft.getInstance().font.width(s);
	}

	static int wide(Component s) {
		return Minecraft.getInstance().font.width(s);
	}

	static void middle(String s, int x, int y, int rgb) {
		text(s, x - wide(s) / 2, y, rgb);
	}

	static void right(String s, int x, int y, int rgb) {
		text(s, x - wide(s), y, rgb);
	}

	/** What fits into this width, with dots when it is too long. */
	static String fit(String s, int room) {
		return wide(s) <= room ? s : Minecraft.getInstance().font.plainSubstrByWidth(s, Math.max(0, room - 6)) + "...";
	}

	public static void icon(GuiGraphics g, int icon, int x, int y, float alpha) {
		RenderSystem.enableBlend();
		g.setColor(1.0F, 1.0F, 1.0F, alpha);
		g.blit(ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, 128, 16);
		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
	}

	static void icon(int icon, int x, int y) {
		icon(g, icon, x, y, 1.0F);
	}

	/** A head, 16 by 16. */
	static void face(PlayerInfo i, int x, int y, boolean bright) {
		float c = bright ? 1.0F : 0.45F;
		g.setColor(c, c, c, 1.0F);
		if (i == null) PlayerFaceRenderer.draw(g, DefaultPlayerSkin.getDefaultTexture(), x, y, 16);
		else PlayerFaceRenderer.draw(g, i.getSkin(), x, y, 16);
		g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** A plain button in this look. */
	static class Push extends Button {
		boolean chosen, strong;

		Push(int x, int y, int w, int h, String s, Button.OnPress p) {
			super(x, y, w, h, Component.literal(s), p, DEFAULT_NARRATION);
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			boolean over = over(this.isHovered(), this.isFocused());
			if (this.strong) box(this.getX(), this.getY(), this.width, this.height, over ? 0xFF9CCEFF : ON);
			else if (this.chosen || over) box(this.getX(), this.getY(), this.width, this.height, this.chosen ? LIGHTER : LIGHT);
			middle(this.getMessage().getString(), this.getX() + this.width / 2, this.getY() + (this.height - 8) / 2, this.strong ? 0x10121A : over ? WHITE : TEXT);
		}
	}

	/** What the mouse is on, or the keyboard. What was clicked doesn't stay bright. */
	static boolean over(boolean hovered, boolean focused) {
		return hovered || focused && Minecraft.getInstance().getLastInputType().isKeyboard();
	}
}
