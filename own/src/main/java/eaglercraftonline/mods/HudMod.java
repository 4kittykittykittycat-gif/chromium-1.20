package eaglercraftonline.mods;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.gui.AbstractGui;

/** A mod that shows something on the screen. It can be dragged anywhere, and keeps its distance to the nearest edges when the window changes. */
public abstract class HudMod extends Mod {
	/** Where it is, as part of the free room: 0 left or top, 1 right or bottom. */
	public double x, y;
	private final double firstX, firstY;
	public final Setting.Amount size = this.add(new Setting.Amount("size", "Size", 0.5, 2.0, 0.1, 1.0, "x"));
	public final Setting.Toggle back = this.add(new Setting.Toggle("back", "Dark Background", false));

	protected HudMod(String id, String name, String about, boolean first, double x, double y) {
		super(id, name, about, first);
		this.x = this.firstX = x;
		this.y = this.firstY = y;
	}

	final void home() {
		this.x = this.firstX;
		this.y = this.firstY;
	}

	/** Its size without scaling. example: the player is moving things around, so show something even if there is nothing to say. */
	public abstract int width(boolean example);

	public abstract int height(boolean example);

	/** Draws it at 0, 0. */
	protected abstract void draw(boolean example);

	/** Left, top, width and height on a screen of this size. */
	final int[] box(int w, int h, boolean example) {
		int mw = 0, mh = 0;
		try {
			mw = (int) Math.ceil(this.width(example) * this.size.value);
			mh = (int) Math.ceil(this.height(example) * this.size.value);
		} catch (RuntimeException e) {
			this.broke(e);
		}
		return new int[] { 2 + (int) Math.round(this.x * Math.max(0, w - 4 - mw)), 2 + (int) Math.round(this.y * Math.max(0, h - 4 - mh)), mw, mh };
	}

	private boolean broken;

	/** Something in a mod went wrong. That must never end the game: it says so once, and the mod shows nothing for now. */
	final void broke(RuntimeException e) {
		if (this.broken) return;
		this.broken = true;
		org.apache.logging.log4j.LogManager.getLogger("Mods").error("The mod " + this.id + " has a problem", e);
	}

	final void render(int w, int h, boolean example) {
		GlStateManager.pushMatrix();
		try {
			this.paint(w, h, example);
		} catch (RuntimeException e) {
			this.broke(e);
		}
		GlStateManager.popMatrix();
	}

	/** Its example at 0, 0, for the Mods menu. */
	final void show() {
		if (this.broken) return;
		try {
			this.draw(true);
		} catch (RuntimeException e) {
			this.broke(e);
		}
	}

	private void paint(int w, int h, boolean example) {
		if (this.width(example) <= 0) return;
		int[] b = this.box(w, h, example);
		GlStateManager.translatef(b[0], b[1], 0.0F);
		GlStateManager.scalef((float) this.size.value, (float) this.size.value, 1.0F);
		if (this.back.on) AbstractGui.fill(-2, -2, this.width(example) + 2, this.height(example) + 1, 0x80000000);
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
		this.draw(example);
	}

	protected static void text(String s, int x, int y, int rgb) {
		mc.fontRenderer.drawStringWithShadow(s, x, y, rgb);
	}

	protected static int wide(String s) {
		return mc.fontRenderer.getStringWidth(s);
	}

	/** The simple ones: a few lines of text. */
	public abstract static class Lines extends HudMod {
		public final Setting.Color color = this.add(new Setting.Color("color", "Color", 0));

		protected Lines(String id, String name, String about, boolean first, double x, double y) {
			super(id, name, about, first, x, y);
		}

		/** What to show now. Empty: nothing. */
		protected abstract String[] lines(boolean example);

		private String[] now = {};
		private int wide;
		private long asked;

		private String[] get(boolean example) {
			long t = System.nanoTime();
			if (t - this.asked > 40_000_000L || this.now.length == 0) { // 25 times a second is enough for numbers
				this.asked = t;
				try {
					this.now = this.lines(example);
				} catch (RuntimeException e) {
					this.now = new String[0];
					this.broke(e);
				}
				this.wide = 0;
				for (String s : this.now) this.wide = Math.max(this.wide, wide(s));
			}
			return this.now;
		}

		@Override
		public int width(boolean example) {
			this.get(example);
			return this.wide;
		}

		@Override
		public int height(boolean example) {
			return this.get(example).length * 10 - 1;
		}

		@Override
		protected void draw(boolean example) {
			String[] l = this.get(example);
			boolean right = this.x > 0.66;
			for (int i = 0; i < l.length; ++i) text(l[i], right ? this.wide - wide(l[i]) : 0, i * 10, this.color.rgb());
		}
	}
}
