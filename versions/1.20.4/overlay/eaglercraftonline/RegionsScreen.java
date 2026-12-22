package eaglercraftonline;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Multiplayer > Regions: the Wisp server that Java servers are joined through (NAE by default), as in 1.14.4. */
public class RegionsScreen extends Screen {
	static final int CARD_W = 260, CARD_H = 37;
	private final Screen parent;
	private List<String[]> regions;
	private int refreshTicks;

	public RegionsScreen(Screen parent) {
		super(Component.literal("Regions"));
		this.parent = parent;
	}

	static String norm(String u) {
		String s = u == null ? "" : u.trim().toLowerCase();
		while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
		return s;
	}

	static boolean isCurrent(String url) {
		return norm(url).equals(norm(EaglercraftOnlineNet.currentWisp()));
	}

	/** Name of the region in use, or "Custom Wisp". */
	public static String currentName() {
		for (String[] r : EaglercraftOnlineNet.regions()) if (isCurrent(r[2])) return r[1];
		return "Custom Wisp";
	}

	/** Small US flag, 14x8. */
	public static void drawFlag(GuiGraphics g, int x, int y) {
		for (int i = 0; i < 8; ++i) g.fill(x, y + i, x + 14, y + i + 1, (i & 1) == 0 ? 0xFFD03030 : 0xFFFFFFFF);
		g.fill(x, y, x + 6, y + 4, 0xFF3C3B6E);
	}

	/** Small globe, 10x10. */
	public static void drawGlobe(GuiGraphics g, int x, int y) {
		g.fill(x + 2, y, x + 8, y + 10, 0xFF3D8BE0);
		g.fill(x, y + 2, x + 10, y + 8, 0xFF3D8BE0);
		g.fill(x + 1, y + 1, x + 9, y + 9, 0xFF3D8BE0);
		g.fill(x + 2, y + 2, x + 5, y + 5, 0xFF4CC36A);
		g.fill(x + 5, y + 5, x + 8, y + 8, 0xFF4CC36A);
	}

	private static int cardY(int i) {
		return 56 + i * (CARD_H + 7);
	}

	@Override
	protected void init() {
		this.regions = EaglercraftOnlineNet.regions();
		int cx = this.width / 2;
		for (int i = 0; i < this.regions.size(); ++i) this.addRenderableWidget(new Card(this, i, cx - CARD_W / 2, cardY(i)));
		this.addRenderableWidget(Button.builder(Component.literal("Custom Wisp..."), b -> this.minecraft.setScreen(new CustomWispScreen(this)))
				.bounds(cx - 154, this.height - 52, 150, 20).build());
		// LAN relays come with the server worker. Until then the button is there but off.
		this.addRenderableWidget(Button.builder(Component.literal("LAN Relays..."), b -> {
		}).bounds(cx + 4, this.height - 52, 150, 20).build()).active = false;
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(cx - 100, this.height - 28, 200, 20).build());
	}

	@Override
	public void tick() {
		if (++this.refreshTicks % 40 == 0) this.regions = EaglercraftOnlineNet.regions();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float pt) {
		super.render(g, mx, my, pt);
		int tw = this.font.width(this.title) + 14, x = this.width / 2 - tw / 2;
		drawGlobe(g, x, 14);
		g.drawString(this.font, this.title, x + 14, 15, 0xFFFFFFFF);
		String hint = "Java servers connect through this region. Pick the one closest to you.";
		if (this.font.width(hint) > this.width - 8) {
			g.drawCenteredString(this.font, "Java servers connect through this region.", this.width / 2, 29, 0xFFA0A0A0);
			g.drawCenteredString(this.font, "Pick the one closest to you.", this.width / 2, 40, 0xFFA0A0A0);
		} else {
			g.drawCenteredString(this.font, hint, this.width / 2, 31, 0xFFA0A0A0);
		}
	}

	private static final class Card extends AbstractButton {
		private final RegionsScreen screen;
		private final int index;

		Card(RegionsScreen screen, int index, int x, int y) {
			super(x, y, CARD_W, CARD_H, Component.literal(screen.regions.get(index)[1]));
			this.screen = screen;
			this.index = index;
		}

		@Override
		public void onPress() {
			EaglercraftOnlineNet.setWisp(this.screen.regions.get(this.index)[2]);
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
			String[] r = this.screen.regions.get(this.index);
			Font font = Minecraft.getInstance().font;
			int x = this.getX(), y = this.getY();
			boolean sel = isCurrent(r[2]);
			g.fill(x, y, x + CARD_W, y + CARD_H, sel ? 0xFF3CCB7F : this.isHoveredOrFocused() ? 0xFFC8C8D8 : 0xFF8A8A9A);
			g.fill(x + 1, y + 1, x + CARD_W - 1, y + CARD_H - 1, 0xC0302838);
			if (!sel) g.fill(x, y, x + 2, y + CARD_H, 0xFF7B4DFF);
			drawFlag(g, x + 11, y + 9);
			g.drawString(font, r[1], x + 33, y + 8, 0xFFFFFFFF);
			g.drawString(font, "United States  \u00b7  Wisp", x + 33, y + 22, 0xFF9A9AAA);
			String players = ("-".equals(r[3]) ? "\u2013" : r[3]) + " players today";
			int pw = font.width(players);
			g.drawString(font, players, x + CARD_W - 10 - pw, y + 22, 0xFF9A9AAA);
			g.fill(x + CARD_W - 18 - pw, y + 24, x + CARD_W - 14 - pw, y + 28, 0xFF8A8AAA);
			if (sel) g.drawString(font, "Selected", x + CARD_W - 10 - font.width("Selected"), y + 8, 0xFF3CCB7F);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}
	}

	/** The Regions button in the top left corner of Multiplayer. */
	public static final class Chip extends AbstractButton {
		private final Screen parent;

		public Chip(Screen parent) {
			super(4, 3, 142, 28, Component.literal("Regions"));
			this.parent = parent;
		}

		@Override
		public void onPress() {
			Minecraft.getInstance().setScreen(new RegionsScreen(this.parent));
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
			Font font = Minecraft.getInstance().font;
			g.fill(4, 3, 146, 31, this.isHoveredOrFocused() ? 0xFFC8C8D8 : 0xFF6A6A7A);
			g.fill(5, 4, 145, 30, 0xFF202028);
			g.fill(4, 3, 6, 31, 0xFF7B4DFF);
			drawGlobe(g, 11, 12);
			g.drawString(font, "Regions", 27, 6, 0xFFA0A0A0);
			drawFlag(g, 27, 18);
			g.drawString(font, currentName(), 44, 18, 0xFFFFFFFF);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}
	}

	/** Custom Wisp... : any wss:// Wisp server. */
	public static class CustomWispScreen extends Screen {
		private final Screen parent;
		private EditBox field;
		private String error = "";

		public CustomWispScreen(Screen parent) {
			super(Component.literal("Custom Wisp"));
			this.parent = parent;
		}

		private static boolean isCustom() {
			for (String[] r : EaglercraftOnlineNet.regions()) if (isCurrent(r[2])) return false;
			return true;
		}

		@Override
		protected void init() {
			int cx = this.width / 2, cy = this.height / 2;
			this.field = this.addRenderableWidget(new EditBox(this.font, cx - 150, cy - 20, 300, 20, Component.literal("Wisp URL")));
			this.field.setMaxLength(256);
			this.field.setValue(isCustom() ? EaglercraftOnlineNet.currentWisp() : "wss://");
			this.addRenderableWidget(Button.builder(Component.literal("Use"), b -> this.save()).bounds(cx - 154, cy + 20, 150, 20).build());
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(cx + 4, cy + 20, 150, 20).build());
		}

		@Override
		protected void setInitialFocus() {
			this.setInitialFocus(this.field);
		}

		private void save() {
			String u = this.field.getValue().trim(), lc = u.toLowerCase();
			if (!(lc.startsWith("wss://") || lc.startsWith("ws://")) || u.length() < 8) {
				this.error = "A Wisp server starts with wss://";
				return;
			}
			EaglercraftOnlineNet.setWisp(u);
			this.minecraft.setScreen(this.parent);
		}

		@Override
		public boolean keyPressed(int key, int scancode, int mods) {
			if (key == 257 || key == 335) {
				this.save();
				return true;
			}
			return super.keyPressed(key, scancode, mods);
		}

		@Override
		public void onClose() {
			this.minecraft.setScreen(this.parent);
		}

		@Override
		public void render(GuiGraphics g, int mx, int my, float pt) {
			super.render(g, mx, my, pt);
			int cx = this.width / 2, cy = this.height / 2;
			g.drawCenteredString(this.font, this.title, cx, cy - 60, 0xFFFFFFFF);
			g.drawCenteredString(this.font, "Java servers will connect through this Wisp server.", cx, cy - 44, 0xFFA0A0A0);
			if (!this.error.isEmpty()) g.drawCenteredString(this.font, this.error, cx, cy + 6, 0xFFFF5555);
		}
	}
}
