package eaglercraftonline.voice;

import eaglercraftonline.Room;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** What the voice screens have in common: the dark panel, a list that scrolls, what is wrong below it, and that the voice key closes them. */
public abstract class VoiceUi extends Screen {
	final Screen back;
	int left, top, wide, tall;
	/** The list: each row is a few things next to each other. */
	final List<AbstractWidget[]> rows = new ArrayList<>();
	private int listTop, rowTall, shown, scroll;
	private boolean sliding;
	private Field typing;

	VoiceUi(String title, Screen back) {
		super(Component.literal(title));
		this.back = back;
	}

	/** In the middle of the window, as big as this or as there is room for. */
	void panel(int w, int h) {
		this.wide = Math.min(w, this.width - 12);
		this.tall = Math.min(h, this.height - 44);
		this.left = (this.width - this.wide) / 2;
		this.top = (this.height - this.tall) / 2;
	}

	void clear() {
		this.clearWidgets();
		this.rows.clear();
	}

	void row(AbstractWidget... w) {
		this.rows.add(w);
		for (AbstractWidget o : w) this.addRenderableWidget(o);
	}

	/** Puts the rows into the room between from and to. */
	void list(int from, int to, int rowTall) {
		this.listTop = from;
		this.rowTall = rowTall;
		this.shown = Math.max(1, (to - from) / rowTall);
		this.place();
	}

	private int most() {
		return Math.max(0, this.rows.size() - this.shown);
	}

	private void place() {
		this.scroll = Math.max(0, Math.min(this.most(), this.scroll));
		for (int i = 0; i < this.rows.size(); ++i) for (AbstractWidget w : this.rows.get(i)) {
			w.setY(this.listTop + (i - this.scroll) * this.rowTall);
			w.visible = i >= this.scroll && i < this.scroll + this.shown;
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double by) {
		this.scroll += by > 0 ? -1 : 1;
		this.place();
		return true;
	}

	private void slide(double y) {
		this.scroll = (int) Math.round((y - this.listTop) / (this.shown * this.rowTall) * this.rows.size() - this.shown / 2.0);
		this.place();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		this.sliding = button == 0 && this.most() > 0 && x >= this.left + this.wide - 9 && x < this.left + this.wide + 4 && y >= this.listTop && y < this.listTop + this.shown * this.rowTall;
		if (!this.sliding) {
			boolean took = super.mouseClicked(x, y, button);
			if (this.typing != null) this.setFocused(this.typing); // the button that opened it would keep what is typed
			this.typing = null;
			return took;
		}
		this.slide(y);
		return true;
	}

	/** What is typed goes in there. */
	void focus(Field f) {
		this.setFocused(f);
		this.typing = f;
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		if (!this.sliding) return super.mouseDragged(x, y, button, dx, dy);
		this.slide(y);
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		this.sliding = false;
		return super.mouseReleased(x, y, button);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (this.typing() || !this.minecraft.options.keyVoice.matches(key, scan)) return super.keyPressed(key, scan, mods);
		this.minecraft.setScreen(null);
		return true;
	}

	public boolean typing() {
		return this.getFocused() instanceof EditBox e && e.canConsumeInput();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.back);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** What is on the panel besides the buttons. */
	abstract void paint(int mouseX, int mouseY);

	/** What stands below the panel, or "". */
	String message() {
		return Room.message();
	}

	void head(String title, String more) {
		int w = Flat.wide(more);
		Flat.text(Flat.fit(title, this.wide - 30 - w), this.left + 12, this.top + 12, Flat.WHITE);
		Flat.text(more, this.left + this.wide - 12 - w, this.top + 12, Flat.DIM);
	}

	static String here() {
		return Room.on ? Room.people.size() + 1 + " here" : Room.waiting ? "Connecting..." : "";
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
		Flat.g = g;
		Flat.fill(0, 0, this.width, this.height, 0x46000000);
		Flat.panel(this.left, this.top, this.wide, this.tall);
		this.paint(mouseX, mouseY);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
		super.render(g, mouseX, mouseY, partialTicks);
		if (this.most() > 0) {
			int all = this.shown * this.rowTall, bar = Math.max(8, all * this.shown / this.rows.size()), y = this.listTop + (all - bar) * this.scroll / this.most();
			Flat.fill(this.left + this.wide - 5, y, this.left + this.wide - 3, y + bar, 0x60FFFFFF);
		}
		String say = this.message();
		if (say.isEmpty()) return;
		List<FormattedText> l = this.font.getSplitter().splitLines(say, Math.min(300, this.width - 24), Style.EMPTY);
		int w = 0, y = Math.min(this.top + this.tall + 7, this.height - 6 - l.size() * 10);
		for (FormattedText s : l) w = Math.max(w, Flat.wide(s.getString()));
		Flat.box((this.width - w) / 2 - 6, y - 4, w + 12, l.size() * 10 + 6, 0xC0141519);
		for (FormattedText s : l) {
			Flat.middle(s.getString(), this.width / 2, y, Flat.TEXT);
			y += 10;
		}
	}

	// ---- the people ----

	/** The real name and the skin of somebody who is only known by his name in small letters. */
	PlayerInfo info(String mc) {
		if (this.minecraft.getConnection() != null) for (PlayerInfo i : this.minecraft.getConnection().getOnlinePlayers()) if (i.getProfile().getName() != null && i.getProfile().getName().equalsIgnoreCase(mc)) return i;
		return null;
	}

	// ---- what the panels are made of ----

	/** A button that can be seen without pointing at it. */
	static class Plain extends Flat.Push {
		Plain(int x, int y, int w, int h, String s, Button.OnPress p) {
			super(x, y, w, h, s, p);
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			if (!this.strong && !this.chosen) Flat.box(this.getX(), this.getY(), this.width, this.height, Flat.LIGHT);
			super.renderWidget(g, mouseX, mouseY, partialTicks);
		}
	}

	/** A line: its name, and on the right a switch ("1" or "0") or what is chosen. Right click or Shift goes back. */
	abstract static class Line extends Button {
		private float slide = -1.0F;
		private long last;

		Line(int x, int y, int w, String name) {
			super(x, y, w, 17, Component.literal(name), b -> {
			}, DEFAULT_NARRATION);
		}

		abstract String value();

		private String name() {
			return this.getMessage().getString();
		}

		abstract void next(boolean back);

		@Override
		public void onPress() {
			this.next(Screen.hasShiftDown());
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) {
			if (button != 1 || !this.clicked(x, y)) return super.mouseClicked(x, y, button);
			this.playDownSound(Minecraft.getInstance().getSoundManager());
			this.next(true);
			return true;
		}

		@Override
		protected MutableComponent createNarrationMessage() {
			String v = this.value();
			return Component.literal(this.name() + ": " + (v.equals("1") ? "On" : v.equals("0") ? "Off" : v));
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			String v = this.value();
			int r = this.getX() + this.width, room = this.width - 24;
			if (v.equals("1") || v.equals("0")) {
				long now = System.nanoTime();
				float to = v.equals("1") ? 1.0F : 0.0F, by = Math.min(1.0F, (now - this.last) / 90_000_000.0F);
				this.last = now;
				this.slide = this.slide < 0.0F ? to : this.slide + Math.max(-by, Math.min(by, to - this.slide));
				Flat.toggle(r - 18, this.getY() + 3, this.slide);
			} else {
				v = Flat.fit(v, this.width - Flat.wide(this.name()) - 8);
				Flat.right(v, r, this.getY() + 4, Flat.TEXT);
				room = this.width - Flat.wide(v) - 5;
			}
			Flat.text(Flat.fit(this.name(), room), this.getX(), this.getY() + 4, Flat.over(this.isHovered(), this.isFocused()) ? Flat.TEXT : Flat.DIM);
		}
	}

	/** A number: its name, its value and a line to drag on. */
	abstract static class Slide extends AbstractWidget {
		final double min, max, step;
		double value;

		Slide(int x, int y, int w, int h, String name, double min, double max, double step, double value) {
			super(x, y, w, h, Component.literal(name));
			this.min = min;
			this.max = max;
			this.step = step;
			this.value = Math.max(min, Math.min(max, value));
		}

		abstract void put();

		abstract String label();

		/** Where the line begins and ends. */
		int from() {
			return this.getX();
		}

		int to() {
			return this.getX() + this.width;
		}

		void set(double v) {
			v = Math.max(this.min, Math.min(this.max, Math.round(v / this.step) * this.step));
			if (v == this.value) return;
			this.value = v;
			this.put();
		}

		private void drag(double mouseX) {
			this.set(this.min + (mouseX - this.from()) / (this.to() - this.from()) * (this.max - this.min));
		}

		@Override
		public void onClick(double mouseX, double mouseY) {
			this.drag(mouseX);
		}

		@Override
		protected void onDrag(double mouseX, double mouseY, double dx, double dy) {
			this.drag(mouseX);
		}

		@Override
		public boolean keyPressed(int key, int scan, int mods) { // the arrow keys
			if (key != 262 && key != 263) return false;
			this.set(this.value + (key == 262 ? this.step : -this.step));
			return true;
		}

		@Override
		protected MutableComponent createNarrationMessage() {
			return Component.literal(this.getMessage().getString() + ": " + this.label());
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput o) {
			this.defaultButtonNarrationText(o);
		}

		int at(double v) {
			return this.from() + (int) Math.round((v - this.min) / (this.max - this.min) * (this.to() - this.from()));
		}

		void line(int y, int color) {
			int at = this.at(this.value);
			Flat.fill(this.from(), y, this.to(), y + 2, 0x30FFFFFF);
			Flat.fill(this.from(), y, at, y + 2, color);
			this.knob(y, at);
		}

		void knob(int y, int at) {
			Flat.box(Math.max(this.from(), Math.min(this.to() - 5, at - 2)), y - 3, 5, 8, 0xFFFFFFFF);
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			String v = this.label();
			Flat.text(Flat.fit(this.getMessage().getString(), this.width - Flat.wide(v) - 5), this.getX(), this.getY() + 4, Flat.over(this.isHovered(), this.isFocused()) ? Flat.TEXT : Flat.DIM);
			Flat.right(v, this.getX() + this.width, this.getY() + 4, Flat.TEXT);
			this.line(this.getY() + 18, Flat.ON);
		}
	}

	/** A line to write in. */
	static final class Field extends EditBox {
		Field(net.minecraft.client.gui.Font font, int x, int y, int w, String hint, int most, String text) {
			super(font, x + 6, y + 6, w - 12, 8, Component.literal(hint));
			this.setBordered(false);
			this.setMaxLength(most);
			this.setValue(text);
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) { // the box around it too
			boolean in = x >= this.getX() - 6 && x < this.getX() + this.width + 6 && y >= this.getY() - 6 && y < this.getY() + 14;
			return super.mouseClicked(in ? Math.max(this.getX(), Math.min(this.getX() + this.width - 1, x)) : x, in ? this.getY() : y, button);
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			Flat.box(this.getX() - 6, this.getY() - 6, this.width + 12, 20, this.isFocused() ? 0x707ABEFF : 0x30FFFFFF);
			Flat.box(this.getX() - 5, this.getY() - 5, this.width + 10, 18, 0xFF0E0F12);
			if (this.getValue().isEmpty() && !this.isFocused()) Flat.text(this.getMessage().getString(), this.getX(), this.getY(), Flat.FAINT);
			super.renderWidget(g, mouseX, mouseY, partialTicks);
		}
	}
}
