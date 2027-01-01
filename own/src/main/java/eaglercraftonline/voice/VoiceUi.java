package eaglercraftonline.voice;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.Room;
import eaglercraftonline.mods.Flat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.network.play.NetworkPlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.text.StringTextComponent;

/** What the voice screens have in common: the dark panel, a list that scrolls, what is wrong below it, and that the voice key closes them. */
public abstract class VoiceUi extends Screen {
	final Screen back;
	int left, top, wide, tall;
	/** The list: each row is a few things next to each other. */
	final List<Widget[]> rows = new ArrayList<>();
	private int listTop, rowTall, shown, scroll;
	private boolean sliding;
	private Field typing;

	VoiceUi(String title, Screen back) {
		super(new StringTextComponent(title));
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
		this.buttons.clear();
		this.children.clear();
		this.rows.clear();
	}

	void row(Widget... w) {
		this.rows.add(w);
		for (Widget o : w) this.addButton(o);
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
		for (int i = 0; i < this.rows.size(); ++i) for (Widget w : this.rows.get(i)) {
			w.y = this.listTop + (i - this.scroll) * this.rowTall;
			w.visible = i >= this.scroll && i < this.scroll + this.shown;
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double by) {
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
			if (this.typing != null) this.func_212928_a(this.typing); // the button that opened it would keep what is typed
			this.typing = null;
			return took;
		}
		this.slide(y);
		return true;
	}

	/** What is typed goes in there. */
	void focus(Field f) {
		f.setFocused2(true);
		this.func_212928_a(f);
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
		if (TextFieldWidget.isTyping() || !this.mc.gameSettings.keyBindVoice.matchesKey(key, scan)) return super.keyPressed(key, scan, mods);
		this.mc.displayGuiScreen(null);
		return true;
	}

	@Override
	public void onClose() {
		this.mc.displayGuiScreen(this.back);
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
	public void render(int mouseX, int mouseY, float partialTicks) {
		if (this.mc.world == null) this.renderBackground();
		else fill(0, 0, this.width, this.height, 0x46000000);
		Flat.panel(this.left, this.top, this.wide, this.tall);
		this.paint(mouseX, mouseY);
		super.render(mouseX, mouseY, partialTicks);
		if (this.most() > 0) {
			int all = this.shown * this.rowTall, bar = Math.max(8, all * this.shown / this.rows.size()), y = this.listTop + (all - bar) * this.scroll / this.most();
			fill(this.left + this.wide - 5, y, this.left + this.wide - 3, y + bar, 0x60FFFFFF);
		}
		String say = this.message();
		if (say.isEmpty()) return;
		List<String> l = this.font.listFormattedStringToWidth(say, Math.min(300, this.width - 24));
		int w = 0, y = Math.min(this.top + this.tall + 7, this.height - 6 - l.size() * 10);
		for (String s : l) w = Math.max(w, Flat.wide(s));
		Flat.box((this.width - w) / 2 - 6, y - 4, w + 12, l.size() * 10 + 6, 0xC0141519);
		for (String s : l) {
			Flat.middle(s, this.width / 2, y, Flat.TEXT);
			y += 10;
		}
	}

	// ---- the people ----

	/** The real name and the skin of somebody who is only known by his name in small letters. */
	NetworkPlayerInfo info(String mc) {
		if (this.mc.getConnection() != null) for (NetworkPlayerInfo i : this.mc.getConnection().getPlayerInfoMap()) if (i.getGameProfile().getName() != null && i.getGameProfile().getName().equalsIgnoreCase(mc)) return i;
		return null;
	}

	/** A head, 16 by 16. */
	static void face(NetworkPlayerInfo i, int x, int y, boolean bright) {
		Minecraft.getInstance().getTextureManager().bindTexture(i == null ? DefaultPlayerSkin.getDefaultSkinLegacy() : i.getLocationSkin());
		float c = bright ? 1.0F : 0.45F;
		GlStateManager.color4f(c, c, c, 1.0F);
		GlStateManager.enableBlend();
		AbstractGui.blit(x, y, 16, 16, 8.0F, 8.0F, 8, 8, 64, 64);
		AbstractGui.blit(x, y, 16, 16, 40.0F, 8.0F, 8, 8, 64, 64);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
	}

	// ---- what the panels are made of ----

	/** A very light box. The game doesn't draw anything fainter than a tenth, unless it is told to. */
	static void glass(int x, int y, int w, int h, int argb) {
		GlStateManager.alphaFunc(516, 0.01F);
		Flat.box(x, y, w, h, argb);
		GlStateManager.alphaFunc(516, 0.1F);
	}

	/** A button that can be seen without pointing at it. */
	static class Plain extends Flat.Push {
		Plain(int x, int y, int w, int h, String s, Button.IPressable p) {
			super(x, y, w, h, s, p);
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			if (!this.strong && !this.chosen) Flat.box(this.x, this.y, this.width, this.height, Flat.LIGHT);
			super.renderButton(mouseX, mouseY, partialTicks);
		}
	}

	/** A line: its name, and on the right a switch ("1" or "0") or what is chosen. Right click or Shift goes back. */
	abstract static class Line extends Button {
		private float slide = -1.0F;
		private long last;

		Line(int x, int y, int w, String name) {
			super(x, y, w, 17, name, b -> {
			});
		}

		abstract String value();

		abstract void next(boolean back);

		@Override
		public void onPress() {
			this.next(Screen.hasShiftDown());
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) {
			if (button != 1 || !this.clicked(x, y)) return super.mouseClicked(x, y, button);
			this.playDownSound(Minecraft.getInstance().getSoundHandler());
			this.next(true);
			return true;
		}

		@Override
		protected String getNarrationMessage() {
			String v = this.value();
			return this.getMessage() + ": " + (v.equals("1") ? "On" : v.equals("0") ? "Off" : v);
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			String v = this.value();
			int r = this.x + this.width, room = this.width - 24;
			if (v.equals("1") || v.equals("0")) {
				long now = System.nanoTime();
				float to = v.equals("1") ? 1.0F : 0.0F, by = Math.min(1.0F, (now - this.last) / 90_000_000.0F);
				this.last = now;
				this.slide = this.slide < 0.0F ? to : this.slide + Math.max(-by, Math.min(by, to - this.slide));
				Flat.toggle(r - 18, this.y + 3, this.slide);
			} else {
				v = Flat.fit(v, this.width - Flat.wide(this.getMessage()) - 8);
				Flat.right(v, r, this.y + 4, Flat.TEXT);
				room = this.width - Flat.wide(v) - 5;
			}
			Flat.text(Flat.fit(this.getMessage(), room), this.x, this.y + 4, this.isHovered() ? Flat.TEXT : Flat.DIM);
		}
	}

	/** A number: its name, its value and a line to drag on. */
	abstract static class Slide extends Widget {
		final double min, max, step;
		double value;

		Slide(int x, int y, int w, int h, String name, double min, double max, double step, double value) {
			super(x, y, w, h, name);
			this.min = min;
			this.max = max;
			this.step = step;
			this.value = Math.max(min, Math.min(max, value));
		}

		abstract void put();

		abstract String label();

		/** Where the line begins and ends. */
		int from() {
			return this.x;
		}

		int to() {
			return this.x + this.width;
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
		protected String getNarrationMessage() {
			return this.getMessage() + ": " + this.label();
		}

		int at(double v) {
			return this.from() + (int) Math.round((v - this.min) / (this.max - this.min) * (this.to() - this.from()));
		}

		void line(int y, int color) {
			int at = this.at(this.value);
			AbstractGui.fill(this.from(), y, this.to(), y + 2, 0x30FFFFFF);
			AbstractGui.fill(this.from(), y, at, y + 2, color);
			this.knob(y, at);
		}

		void knob(int y, int at) {
			Flat.box(Math.max(this.from(), Math.min(this.to() - 5, at - 2)), y - 3, 5, 8, 0xFFFFFFFF);
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			String v = this.label();
			Flat.text(Flat.fit(this.getMessage(), this.width - Flat.wide(v) - 5), this.x, this.y + 4, this.isHovered() ? Flat.TEXT : Flat.DIM);
			Flat.right(v, this.x + this.width, this.y + 4, Flat.TEXT);
			this.line(this.y + 18, Flat.ON);
		}
	}

	/** A line to write in. */
	static final class Field extends TextFieldWidget {
		Field(net.minecraft.client.gui.FontRenderer font, int x, int y, int w, String hint, int most, String text) {
			super(font, x + 6, y + 6, w - 12, 8, hint);
			this.setEnableBackgroundDrawing(false);
			this.setMaxStringLength(most);
			this.setText(text);
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) { // the box around it too
			boolean in = x >= this.x - 6 && x < this.x + this.width + 6 && y >= this.y - 6 && y < this.y + 14;
			return super.mouseClicked(in ? Math.max(this.x, Math.min(this.x + this.width - 1, x)) : x, in ? this.y : y, button);
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			Flat.box(this.x - 6, this.y - 6, this.width + 12, 20, this.isFocused() ? 0x707ABEFF : 0x30FFFFFF);
			Flat.box(this.x - 5, this.y - 5, this.width + 10, 18, 0xFF0E0F12);
			if (this.getText().isEmpty() && !this.isFocused()) Flat.text(this.getMessage(), this.x, this.y, Flat.FAINT);
			super.renderButton(mouseX, mouseY, partialTicks);
		}
	}
}
