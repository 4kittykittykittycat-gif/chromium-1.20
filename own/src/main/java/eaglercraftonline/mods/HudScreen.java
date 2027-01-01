package eaglercraftonline.mods;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.StringTextComponent;

/**
 * Everything on the screen can be dragged to where it should be. It sticks to the edges, the middle and to the others, the corners
 * make it bigger or smaller, a right click opens its settings. The world stays free: one small bar is all there is of this screen.
 */
public final class HudScreen extends Screen {
	private static final int NEAR = 4;
	private final Screen back;
	private HudMod held, chosen;
	private boolean sizing;
	private double atX, atY, sizeWas, farWas;
	private int cornerX, cornerY, lineX = -1, lineY = -1;
	private Flat.Push done, reset;

	HudScreen(Screen back) {
		super(new StringTextComponent("Move HUD"));
		this.back = back;
	}

	@Override
	protected void init() {
		int w = Math.min(230, this.width - 12), x = (this.width - w) / 2;
		this.reset = this.addButton(new Flat.Push(x + w - 90, 9, 44, 18, "Reset", b -> {
			for (Mod m : Mods.ALL) if (m instanceof HudMod && (this.chosen == null || this.chosen == m)) {
				((HudMod) m).home();
				((HudMod) m).size.reset();
			}
		}));
		this.done = this.addButton(new Flat.Push(x + w - 45, 9, 42, 18, "Done", b -> this.onClose()));
		this.done.strong = true;
	}

	private HudMod under(double x, double y) {
		for (int i = Mods.ALL.size() - 1; i >= 0; --i) {
			Mod m = Mods.ALL.get(i);
			if (!(m instanceof HudMod) || !m.isOn()) continue;
			int[] b = ((HudMod) m).box(this.width, this.height, true);
			if (x >= b[0] - 4 && x < b[0] + b[2] + 4 && y >= b[1] - 4 && y < b[1] + b[3] + 4) return (HudMod) m;
		}
		return null;
	}

	/** Which corner of the chosen one this is: 0 none, 1 left top, 2 right top, 3 left bottom, 4 right bottom. */
	private int corner(double x, double y) {
		if (this.chosen == null || !this.chosen.isOn()) return 0;
		int[] b = this.chosen.box(this.width, this.height, true);
		for (int c = 0; c < 4; ++c) {
			int cx = c % 2 == 0 ? b[0] - 3 : b[0] + b[2] + 2, cy = c < 2 ? b[1] - 3 : b[1] + b[3] + 2;
			if (Math.abs(x - cx) <= 4 && Math.abs(y - cy) <= 4) return c + 1;
		}
		return 0;
	}

	private static void frame(int x, int y, int w, int h, int c) {
		AbstractGui.fill(x - 3, y - 3, x + w + 3, y - 2, c);
		AbstractGui.fill(x - 3, y + h + 2, x + w + 3, y + h + 3, c);
		AbstractGui.fill(x - 3, y - 2, x - 2, y + h + 2, c);
		AbstractGui.fill(x + w + 2, y - 2, x + w + 3, y + h + 2, c);
	}

	@Override
	public void render(int mouseX, int mouseY, float partialTicks) {
		if (this.mc.world == null) this.renderBackground();
		else fill(0, 0, this.width, this.height, 0x28000000);
		HudMod over = this.held != null ? this.held : this.under(mouseX, mouseY);
		boolean any = false;
		for (Mod m : Mods.ALL) {
			if (!(m instanceof HudMod) || !m.isOn()) continue;
			any = true;
			int[] b = ((HudMod) m).box(this.width, this.height, true);
			((HudMod) m).render(this.width, this.height, true);
			GlStateManager.disableDepthTest();
			if (m != this.chosen) frame(b[0], b[1], b[2], b[3], m == over ? 0xC0FFFFFF : 0x50FFFFFF);
			else {
				frame(b[0], b[1], b[2], b[3], Flat.ON);
				for (int c = 0; c < 4; ++c) {
					int cx = c % 2 == 0 ? b[0] - 5 : b[0] + b[2], cy = c < 2 ? b[1] - 5 : b[1] + b[3];
					fill(cx, cy, cx + 5, cy + 5, 0xFFFFFFFF);
				}
			}
		}
		if (this.held != null) { // nothing else while something moves
			if (this.lineX >= 0) fill(this.lineX, 0, this.lineX + 1, this.height, 0xA07ABEFF);
			if (this.lineY >= 0) fill(0, this.lineY, this.width, this.lineY + 1, 0xA07ABEFF);
			if (this.sizing) {
				int[] b = this.held.box(this.width, this.height, true);
				String s = Math.round(this.held.size.value * 100.0) + "%";
				int ty = b[1] > 20 ? b[1] - 16 : b[1] + b[3] + 7;
				this.font.drawStringWithShadow(s, Math.max(2, Math.min(this.width - 26, b[0] + b[2] / 2 - Flat.wide(s) / 2)), ty, Flat.WHITE);
			}
			return;
		}
		int w = Math.min(230, this.width - 12), x = (this.width - w) / 2;
		Flat.panel(x, 6, w, 24);
		String say = this.chosen != null && this.chosen.isOn() ? this.chosen.name + "  " + Math.round(this.chosen.size.value * 100.0) + "%" : any ? "Move HUD" : "Nothing is on yet";
		Flat.text(Flat.fit(say, w - 104), x + 9, 14, Flat.WHITE);
		if (any && this.chosen == null && this.width > 340) {
			String help = "Drag to move, corners to resize, right click for settings";
			this.font.drawStringWithShadow(help, (this.width - Flat.wide(help)) / 2, 37, 0xD0D4DC);
		}
		super.render(mouseX, mouseY, partialTicks);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (super.mouseClicked(x, y, button)) return true;
		int c = button == 0 ? this.corner(x, y) : 0;
		HudMod m = c > 0 ? this.chosen : this.under(x, y);
		if (button == 1 && m != null) {
			this.mc.displayGuiScreen(new ModsScreen(this.back, m));
			return true;
		}
		if (button != 0) return false;
		this.chosen = m;
		if (m == null) return false;
		int[] b = m.box(this.width, this.height, true);
		this.held = m;
		this.sizing = c > 0;
		this.lineX = this.lineY = -1;
		this.atX = x - b[0];
		this.atY = y - b[1];
		if (this.sizing) { // the corner on the other side stays where it is
			this.cornerX = c % 2 == 1 ? b[0] + b[2] : b[0];
			this.cornerY = c <= 2 ? b[1] + b[3] : b[1];
			this.sizeWas = m.size.value;
			this.farWas = Math.max(4.0, Math.hypot(x - this.cornerX, y - this.cornerY));
		}
		return true;
	}

	private static double part(double at, double room) {
		return Math.max(0.0, Math.min(1.0, at / Math.max(1.0, room)));
	}

	/** Moves it, and lets it stick to the edges, the middle and the sides of the others. */
	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		HudMod m = this.held;
		if (m == null) return super.mouseDragged(x, y, button, dx, dy);
		if (this.sizing) {
			m.size.put(this.sizeWas * Math.hypot(x - this.cornerX, y - this.cornerY) / this.farWas);
			int[] b = m.box(this.width, this.height, true);
			int l = x < this.cornerX ? this.cornerX - b[2] : this.cornerX, t = y < this.cornerY ? this.cornerY - b[3] : this.cornerY;
			m.x = part(l - 2, this.width - 4 - b[2]);
			m.y = part(t - 2, this.height - 4 - b[3]);
			return true;
		}
		int[] b = m.box(this.width, this.height, true);
		double l = x - this.atX, t = y - this.atY;
		this.lineX = this.lineY = -1;
		if (!Screen.hasShiftDown()) { // Shift: no sticking
			double bestX = NEAR, bestY = NEAR, toX = l, toY = t;
			int[][] to = this.sides(m);
			for (int s : to[0]) for (int k = 0; k < 3; ++k) {
				double off = k * b[2] / 2.0, d = Math.abs(l + off - s);
				if (d < bestX && (s != this.width / 2 || k == 1)) {
					bestX = d;
					toX = s - off;
					this.lineX = s;
				}
			}
			for (int s : to[1]) for (int k = 0; k < 3; ++k) {
				double off = k * b[3] / 2.0, d = Math.abs(t + off - s);
				if (d < bestY && (s != this.height / 2 || k == 1)) {
					bestY = d;
					toY = s - off;
					this.lineY = s;
				}
			}
			l = toX;
			t = toY;
		}
		m.x = part(l - 2, this.width - 4 - b[2]);
		m.y = part(t - 2, this.height - 4 - b[3]);
		return true;
	}

	/** Where it can stick: x and y of the edges, the middle and the sides of the other ones. */
	private int[][] sides(HudMod me) {
		int n = 0;
		int[] xs = new int[Mods.ALL.size() * 2 + 3], ys = new int[xs.length];
		xs[0] = 2;
		ys[0] = 2;
		xs[1] = this.width / 2;
		ys[1] = this.height / 2;
		xs[2] = this.width - 2;
		ys[2] = this.height - 2;
		n = 3;
		for (Mod o : Mods.ALL) {
			if (o == me || !(o instanceof HudMod) || !o.isOn()) continue;
			int[] b = ((HudMod) o).box(this.width, this.height, true);
			xs[n] = b[0];
			ys[n++] = b[1];
			xs[n] = b[0] + b[2];
			ys[n++] = b[1] + b[3];
		}
		return new int[][] { java.util.Arrays.copyOf(xs, n), java.util.Arrays.copyOf(ys, n) };
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		if (this.held == null) return super.mouseReleased(x, y, button);
		this.held = null;
		this.sizing = false;
		this.lineX = this.lineY = -1;
		return true;
	}

	/** The arrow keys move the chosen one by a single step. */
	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (this.chosen != null && key >= 262 && key <= 265) {
			int[] b = this.chosen.box(this.width, this.height, true);
			this.chosen.x = part(b[0] - 2 + (key == 262 ? 1 : key == 263 ? -1 : 0), this.width - 4 - b[2]);
			this.chosen.y = part(b[1] - 2 + (key == 264 ? 1 : key == 265 ? -1 : 0), this.height - 4 - b[3]);
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public void onClose() {
		this.mc.displayGuiScreen(this.back);
	}

	@Override
	public void removed() {
		Mods.save();
	}
}
