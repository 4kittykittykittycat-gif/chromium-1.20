package eaglercraftonline.mods;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;

/** Every mod as a card: a click turns it on or off, Edit opens its settings. */
public final class ModsScreen extends Screen {
	private static final int ROW = 32, TOP = 30;
	private final Screen back;
	private final List<Widgets> cards = new ArrayList<>();
	private int scroll, most, shown;

	private static final class Widgets {
		private Card card;
		private Button edit;
		private int row;
	}

	public ModsScreen(Screen back) {
		super(new StringTextComponent("Client Mods"));
		this.back = back;
		Mods.load();
	}

	@Override
	protected void init() {
		this.cards.clear();
		int columns = this.width >= 330 ? 2 : 1, w = Math.min(190, (this.width - 24) / columns), left = (this.width - columns * w - (columns - 1) * 6) / 2;
		for (int i = 0; i < Mods.ALL.size(); ++i) {
			Mod m = Mods.ALL.get(i);
			Widgets c = new Widgets();
			c.row = i / columns;
			int x = left + i % columns * (w + 6);
			if (!m.settings.isEmpty()) c.edit = this.addButton(new Small(x + w - 66, 0, 30, 14, "Edit", b -> this.mc.displayGuiScreen(new ModScreen(this, m))));
			c.card = this.addButton(new Card(x, 0, w, ROW - 4, m));
			this.cards.add(c);
		}
		this.shown = Math.max(1, (this.height - TOP - 34) / ROW);
		this.most = Math.max(0, (Mods.ALL.size() + columns - 1) / columns - this.shown);
		this.place();
		this.addButton(new Button(this.width / 2 - 154, this.height - 27, 150, 20, "Move Things Around", b -> this.mc.displayGuiScreen(new HudScreen(this))));
		this.addButton(new Button(this.width / 2 + 4, this.height - 27, 150, 20, "Done", b -> this.onClose()));
	}

	private void place() {
		this.scroll = Math.max(0, Math.min(this.most, this.scroll));
		for (Widgets c : this.cards) {
			int r = c.row - this.scroll, y = TOP + r * ROW;
			c.card.y = y;
			c.card.visible = r >= 0 && r < this.shown;
			if (c.edit != null) {
				c.edit.y = y + 7;
				c.edit.visible = c.card.visible;
			}
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double by) {
		this.scroll -= by > 0 ? 1 : -1;
		this.place();
		return true;
	}

	@Override
	public void render(int mouseX, int mouseY, float partialTicks) {
		this.renderBackground();
		this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, 12, 0xFFFFFF);
		// the cards first, then the little buttons on them
		for (Widgets c : this.cards) if (c.card.visible) c.card.render(mouseX, mouseY, partialTicks);
		for (net.minecraft.client.gui.widget.Widget b : this.buttons) if (!(b instanceof Card)) b.render(mouseX, mouseY, partialTicks);
		if (this.most > 0) {
			int h = this.shown * ROW - 4, bar = Math.max(12, h * this.shown / (this.shown + this.most)), x = this.width / 2 + 200;
			AbstractGui.fill(x, TOP, x + 3, TOP + h, 0x80000000);
			AbstractGui.fill(x, TOP + (h - bar) * this.scroll / this.most, x + 3, TOP + (h - bar) * this.scroll / this.most + bar, 0xFFC0C0C0);
		}
	}

	@Override
	public void onClose() {
		this.mc.displayGuiScreen(this.back);
	}

	@Override
	public void removed() {
		Mods.save();
	}

	private static final class Card extends Button {
		private final Mod mod;

		private Card(int x, int y, int w, int h, Mod m) {
			super(x, y, w, h, m.name, b -> m.set(!m.isOn()));
			this.mod = m;
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			boolean on = this.mod.isOn(), over = this.isHovered();
			int x = this.x, y = this.y, r = x + this.width, b = y + this.height;
			AbstractGui.fill(x, y, r, b, over ? 0xFFFFFFFF : 0xFF000000);
			AbstractGui.fill(x + 1, y + 1, r - 1, b - 1, over ? 0xF0303030 : 0xD0202020);
			net.minecraft.client.gui.FontRenderer f = Mod.mc.fontRenderer;
			f.drawStringWithShadow(this.mod.name, x + 6, y + 5, on ? 0xFFFFFF : 0xA0A0A0);
			int room = this.width - (this.mod.settings.isEmpty() ? 42 : 76);
			f.drawStringWithShadow(fit(f, this.mod.about, room), x + 6, y + 16, 0x808080);
			// the switch
			int sx = r - 30, sy = y + 9;
			AbstractGui.fill(sx, sy, sx + 24, sy + 11, 0xFF000000);
			AbstractGui.fill(sx + 1, sy + 1, sx + 23, sy + 10, on ? 0xFF3FAE3F : 0xFF555555);
			int k = on ? sx + 13 : sx + 1;
			AbstractGui.fill(k, sy + 1, k + 10, sy + 10, 0xFFE0E0E0);
			AbstractGui.fill(k, sy + 8, k + 10, sy + 10, 0xFFA8A8A8);
		}

		private static String fit(net.minecraft.client.gui.FontRenderer f, String s, int room) {
			return f.getStringWidth(s) <= room ? s : f.trimStringToWidth(s, room - 6) + "...";
		}
	}

	static final class Small extends Button {
		Small(int x, int y, int w, int h, String s, Button.IPressable p) {
			super(x, y, w, h, s, p);
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			boolean over = this.isHovered();
			AbstractGui.fill(this.x, this.y, this.x + this.width, this.y + this.height, over ? 0xFFFFFFFF : 0xFF000000);
			AbstractGui.fill(this.x + 1, this.y + 1, this.x + this.width - 1, this.y + this.height - 1, 0xFF505050);
			this.drawCenteredString(Mod.mc.fontRenderer, this.getMessage(), this.x + this.width / 2, this.y + (this.height - 8) / 2, over ? 0xFFFFA0 : 0xFFFFFF);
		}
	}
}
