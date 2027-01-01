package eaglercraftonline.mods;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

/** All mods in one place: groups on the left, the mods of a group in the middle, always in the same order, the settings on the right. */
public final class ModsScreen extends FlatScreen {
	private static String group = Mods.GROUPS[0];
	private static final java.util.Map<String, Mod> CHOSEN = new java.util.HashMap<>();
	private final Screen back;
	private final List<Row> rows = new ArrayList<>();
	private final List<AbstractWidget> options = new ArrayList<>();
	private int left, top, wide, tall, rail, side, rowTall, scroll, most, optionScroll, optionTop, optionEnd;
	private Mod mod;

	public ModsScreen(Screen back) {
		super("Mods");
		this.back = back;
		Mods.load();
	}

	/** Opens with this mod's settings. */
	ModsScreen(Screen back, Mod m) {
		this(back);
		group = m.group;
		CHOSEN.put(m.group, m);
	}

	@Override
	protected void init() {
		this.wide = Math.min(460, this.width - 12);
		this.tall = Math.min(296, this.height - 12);
		this.left = (this.width - this.wide) / 2;
		this.top = (this.height - this.tall) / 2;
		this.rail = this.wide >= 440 ? 92 : 74;
		this.side = this.wide >= 440 ? 168 : Math.max(112, this.wide * 34 / 100);
		this.fill();
	}

	private void fill() {
		this.clearWidgets();
		this.rows.clear();
		int y = this.top + (this.tall > 230 ? 46 : 34), step = this.tall > 230 ? 24 : 20;
		for (String g : Mods.GROUPS) {
			Flat.Push p = this.addRenderableWidget(new Flat.Push(this.left + 6, y, this.rail - 12, 20, g, b -> {
				if (group.equals(g)) return;
				group = g;
				this.scroll = 0;
				this.fill();
			}));
			p.chosen = g.equals(group);
			p.more = Integer.toString(Mods.in(g).size());
			y += step;
		}
		Flat.Push move = this.addRenderableWidget(new Flat.Push(this.left + 6, this.top + this.tall - 48, this.rail - 12, 20, "Move HUD", b -> this.minecraft.setScreen(new HudScreen(this))) {
			@Override
			public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
				Flat.box(this.getX(), this.getY(), this.width, this.height, Flat.LIGHT);
				super.renderWidget(g, mouseX, mouseY, partialTicks);
			}
		});
		this.addRenderableWidget(new Flat.Push(move.getX(), move.getY() - 23, move.getWidth(), 20, "Emotes", b -> this.minecraft.setScreen(new eaglercraftonline.emotes.EmotesScreen(this))));
		this.addRenderableWidget(new Flat.Push(move.getX(), move.getY() + 23, move.getWidth(), 20, "Done", b -> this.onClose()));
		List<Mod> l = Mods.in(group);
		this.mod = CHOSEN.get(group);
		if (this.mod == null) this.mod = l.get(0);
		int w = this.wide - this.rail - this.side - 16, room = this.tall - 16;
		this.rowTall = Math.max(16, Math.min(20, room / l.size()));
		int shown = Math.min(l.size(), room / this.rowTall);
		this.most = l.size() - shown;
		for (int i = 0; i < l.size(); ++i) this.rows.add(this.addRenderableWidget(new Row(this.left + this.rail + 8, 0, w, this.rowTall, l.get(i))));
		this.place();
		this.choose(this.mod);
	}

	private void place() {
		this.scroll = Math.max(0, Math.min(this.most, this.scroll));
		int shown = this.rows.size() - this.most;
		for (int i = 0; i < this.rows.size(); ++i) {
			Row r = this.rows.get(i);
			r.setY(this.top + 8 + (i - this.scroll) * this.rowTall);
			r.visible = i >= this.scroll && i < this.scroll + shown;
		}
	}

	private int sideLeft() {
		return this.left + this.wide - this.side + 12;
	}

	private int sideWide() {
		return this.side - 24;
	}

	/** Shows a mod's settings on the right. */
	private void choose(Mod m) {
		if (this.mod != m) this.optionScroll = 0;
		this.mod = m;
		CHOSEN.put(group, m);
		for (AbstractWidget o : this.options) {
			if (this.getFocused() == o) this.setFocused(null);
			this.removeWidget(o);
		}
		this.options.clear();
		int x = this.sideLeft(), w = this.sideWide(), pre = this.previewTall();
		this.optionTop = this.top + 30 + (pre > 0 ? pre + 8 : this.font.wordWrapHeight(m.about, w) + 8);
		this.optionEnd = this.top + this.tall - 26;
		int y = this.optionTop, n = 0;
		for (Setting s : m.settings) {
			if (n++ < this.optionScroll) continue;
			int h = s instanceof Setting.Amount ? 27 : 18;
			if (y + h > this.optionEnd) break;
			this.options.add(s instanceof Setting.Amount ? new Slide(x, y, w, (Setting.Amount) s) : new Option(x, y, w, s));
			y += h;
		}
		if (!m.settings.isEmpty() || m instanceof HudMod) this.options.add(new Flat.Push(x - 6, this.top + this.tall - 24, Math.min(w, 44), 18, "Reset", b -> {
			for (Setting s : m.settings) s.reset();
			if (m instanceof HudMod) ((HudMod) m).home();
			this.choose(m);
		}));
		for (AbstractWidget o : this.options) this.addRenderableWidget(o);
	}

	/** How much room the picture of a mod takes. */
	private int previewTall() {
		if (this.tall < 200) return 0;
		if (this.mod instanceof HudMod) return Math.min(64, Math.max(30, Math.round(((HudMod) this.mod).height(true) * this.previewScale()) + 16));
		return this.mod.previewTall();
	}

	private float previewScale() {
		HudMod h = (HudMod) this.mod;
		float a = (this.sideWide() - 8) / (float) Math.max(1, h.width(true)), b = 52.0F / Math.max(1, h.height(true));
		return Math.min(1.5F, Math.min(a, b));
	}

	@Override
	protected void wheel(double x, double y, int by) {
		int d = -by;
		if (x >= this.sideLeft() - 12) {
			int o = Math.max(0, Math.min(this.mod.settings.size() - 1, this.optionScroll + d));
			if (d > 0 && !this.hidden()) return;
			this.optionScroll = o;
			this.choose(this.mod);
		} else {
			this.scroll += d;
			this.place();
		}
	}

	/** There are settings further down. */
	private boolean hidden() {
		int shown = 0;
		for (AbstractWidget o : this.options) if (o instanceof Option || o instanceof Slide) ++shown;
		return this.optionScroll + shown < this.mod.settings.size();
	}

	@Override
	protected void paint(int mouseX, int mouseY) {
		this.behind(0x46000000);
		Flat.panel(this.left, this.top, this.wide, this.tall);
		Flat.fill(this.left, this.top, this.left + this.rail, this.top + this.tall, 0x3C000000);
		Flat.fill(this.left + this.wide - this.side, this.top, this.left + this.wide, this.top + this.tall, 0x26000000);
		Flat.push();
		Flat.move(this.left + 13, this.top + (this.tall > 230 ? 14 : 10));
		if (this.tall > 230) Flat.scale(2.0F);
		Flat.text("Mods", 0, 0, Flat.WHITE);
		Flat.pop();
		int x = this.sideLeft(), w = this.sideWide();
		Flat.text(Flat.fit(this.mod.name, w - 22), x, this.top + 13, Flat.WHITE);
		if (!this.mod.isAlways()) Flat.toggle(x + w - 18, this.top + 12, this.mod.isOn() ? 1.0F : 0.0F);
		int pre = this.previewTall();
		if (pre > 0) {
			Flat.box(x - 4, this.top + 28, w + 8, pre, 0x5A000000);
			Flat.push();
			if (this.mod instanceof HudMod) {
				HudMod h = (HudMod) this.mod;
				float s = this.previewScale();
				Flat.move(x + (w - h.width(true) * s) / 2.0F, this.top + 28 + (pre - h.height(true) * s) / 2.0F);
				Flat.scale(s);
				h.show();
			} else {
				Flat.move(x, this.top + 28);
				this.mod.preview(w, pre);
			}
			Flat.pop();
		} else {
			int y = this.top + 29;
			for (FormattedCharSequence l : this.font.split(Component.literal(this.mod.about), w)) {
				Flat.g.drawString(this.font, l, x, y, Flat.DIM, false);
				y += 9;
			}
		}
		if (this.hidden()) Flat.middle("...", x + w / 2, this.optionEnd - 4, Flat.DIM);
		this.widgets();
		if (this.most > 0) {
			int bx = this.left + this.wide - this.side - 5, h = this.tall - 16, bar = h * (this.rows.size() - this.most) / this.rows.size();
			Flat.fill(bx, this.top + 8 + (h - bar) * this.scroll / this.most, bx + 2, this.top + 8 + (h - bar) * this.scroll / this.most + bar, 0x60FFFFFF);
		}
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (asking != null) { // a mouse button can be the key too
			asking.put(InputConstants.Type.MOUSE.getOrCreate(button));
			asking = null;
			return true;
		}
		int sx = this.sideLeft() + this.sideWide() - 18;
		if (button == 0 && x >= sx - 2 && x < sx + 20 && y >= this.top + 10 && y < this.top + 24) {
			this.mod.set(!this.mod.isOn());
			click();
			return true;
		}
		return super.mouseClicked(x, y, button);
	}

	private static void click() {
		Mod.mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	/** The key somebody is about to change. */
	private static Setting.Key asking;

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (asking == null) return super.keyPressed(key, scan, mods);
		asking.put(key == 256 ? InputConstants.UNKNOWN : InputConstants.getKey(key, scan));
		asking = null;
		return true;
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.back);
	}

	@Override
	public void removed() {
		asking = null;
		Mods.save();
	}

	/** One mod. A click on its switch turns it on or off, a click on its name shows the settings. */
	private final class Row extends Flat.Push {
		private final Mod m;
		private float slide;
		private long last;

		private Row(int x, int y, int w, int h, Mod m) {
			super(x, y, w, h, m.name, b -> {
			});
			this.m = m;
			this.slide = m.isOn() ? 1.0F : 0.0F;
		}

		@Override
		public void onClick(double mouseX, double mouseY) {
			if (mouseX >= this.getX() + this.width - 32) this.m.set(!this.m.isOn());
			ModsScreen.this.choose(this.m);
		}

		@Override
		public void onPress() { // Enter or Space
			this.m.set(!this.m.isOn());
			ModsScreen.this.choose(this.m);
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			long now = System.nanoTime();
			float by = Math.min(1.0F, (now - this.last) / 90_000_000.0F), to = this.m.isOn() ? 1.0F : 0.0F;
			this.last = now;
			this.slide += Math.max(-by, Math.min(by, to - this.slide));
			boolean chosen = ModsScreen.this.mod == this.m, over = this.isOver();
			if (chosen || over) Flat.box(this.getX(), this.getY(), this.width, this.height, chosen ? 0x20FFFFFF : 0x10FFFFFF);
			Flat.text(Flat.fit(this.m.name, this.width - 42), this.getX() + 8, this.getY() + (this.height - 8) / 2, chosen ? Flat.WHITE : this.m.isOn() ? Flat.TEXT : Flat.DIM);
			if (!this.m.isAlways()) Flat.toggle(this.getX() + this.width - 25, this.getY() + (this.height - 10) / 2, this.slide);
		}
	}

	/** A switch, a color or one of a few, as one line. Right click or Shift goes back. */
	private static final class Option extends Flat.Push {
		private final Setting s;

		private Option(int x, int y, int w, Setting s) {
			super(x, y, w, 17, s.label(), b -> {
			});
			this.s = s;
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) {
			if (button != 1 || !this.active || !this.visible || !this.clicked(x, y)) return super.mouseClicked(x, y, button);
			click();
			this.s.next(true);
			this.setMessage(Component.literal(this.s.label()));
			return true;
		}

		@Override
		public void onPress() {
			if (this.s instanceof Setting.Key) asking = (Setting.Key) this.s;
			this.s.next(Screen.hasShiftDown());
			this.setMessage(Component.literal(this.s.label()));
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			if (this.s instanceof Setting.Key) this.setMessage(Component.literal(this.s.label()));
			int c = this.isOver() ? Flat.TEXT : Flat.DIM, r = this.getX() + this.width, room = this.width - 24;
			if (this.s instanceof Setting.Toggle) Flat.toggle(r - 18, this.getY() + 3, ((Setting.Toggle) this.s).on ? 1.0F : 0.0F);
			else if (this.s instanceof Setting.Color) {
				Flat.box(r - 18, this.getY() + 3, 18, 10, 0x60FFFFFF);
				Flat.fill(r - 17, this.getY() + 4, r - 1, this.getY() + 12, 0xFF000000 | ((Setting.Color) this.s).rgb());
			} else {
				String v = asking == this.s ? "> ... <" : this.s.label().substring(this.s.name.length() + 2);
				Flat.right(v, r, this.getY() + 4, asking == this.s ? 0x7ABEFF : this.s instanceof Setting.Key && ((Setting.Key) this.s).clashes() ? 0xFF6A6A : Flat.TEXT);
				room = this.width - Flat.wide(v) - 5;
			}
			Flat.text(Flat.fit(this.s.name, room), this.getX(), this.getY() + 4, c);
		}
	}

	/** A number: its name, its value and a line to drag on. */
	private static final class Slide extends AbstractWidget {
		private final Setting.Amount s;

		private Slide(int x, int y, int w, Setting.Amount s) {
			super(x, y, w, 25, Component.literal(s.label()));
			this.s = s;
		}

		private void to(double mouseX) {
			this.s.put(this.s.min + Math.max(0.0, Math.min(1.0, (mouseX - this.getX()) / this.width)) * (this.s.max - this.s.min));
			this.setMessage(Component.literal(this.s.label()));
		}

		@Override
		public void onClick(double mouseX, double mouseY) {
			this.to(mouseX);
		}

		@Override
		protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
			this.to(mouseX);
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			String v = this.s.label().substring(this.s.name.length() + 2);
			Flat.text(Flat.fit(this.s.name, this.width - Flat.wide(v) - 5), this.getX(), this.getY() + 4, this.isHovered() ? Flat.TEXT : Flat.DIM);
			Flat.right(v, this.getX() + this.width, this.getY() + 4, Flat.TEXT);
			int at = (int) Math.round((this.s.value - this.s.min) / (this.s.max - this.s.min) * this.width), ly = this.getY() + 18;
			Flat.fill(this.getX(), ly, this.getX() + this.width, ly + 2, 0x30FFFFFF);
			Flat.fill(this.getX(), ly, this.getX() + at, ly + 2, Flat.ON);
			Flat.box(Math.max(this.getX(), Math.min(this.getX() + this.width - 5, this.getX() + at - 2)), ly - 3, 5, 8, 0xFFFFFFFF);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput n) {
			this.defaultButtonNarrationText(n);
		}
	}
}
