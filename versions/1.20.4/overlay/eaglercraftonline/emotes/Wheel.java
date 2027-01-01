package eaglercraftonline.emotes;

import eaglercraftonline.mods.Flat;

/**
 * The picture of the wheel: eight slices around an empty middle, a little you in each who shows what is in it. In the world, over the
 * main menu and where emotes are put on it.
 */
final class Wheel {
	/** What can be under the mouse. 0 to 7 are the slices, from the top on clockwise. */
	static final int NOTHING = -1, MIDDLE = 8, BACK = 9, NEXT = 10;
	private static final float IN = 46.0F, OUT = 136.0F, TURN = (float) (Math.PI / 4.0), YAW = -8.5F, PITCH = 4.0F;
	static final int BLUE = 0xFF7ABEFF;
	private static final Pose POSE = new Pose();

	/** The middle of it on the screen, and how big it is: 1 is its full size. */
	float x, y, size = 1.0F;
	int page, over = NOTHING;
	/** One that is being carried somewhere else, it isn't drawn in its place. */
	int lifted = NOTHING;
	private final float[] warm = new float[8];
	private double last;

	/** What is at this place on the screen. far: a slice goes on as far as the mouse can go. */
	int at(double mx, double my, boolean far) {
		double dx = (mx - this.x) / this.size, dy = (my - this.y) / this.size, r = Math.sqrt(dx * dx + dy * dy);
		if (r > OUT + 4.0 && !far) return NOTHING;
		if (r >= IN) return (int) Math.floor((Math.atan2(dy, dx) + Math.PI / 2.0) / TURN + 0.5 + 8.0) % 8;
		if (Math.abs(dy) < 14.0 && Math.abs(dx) > 20.0) return dx < 0.0 ? BACK : NEXT;
		return MIDDLE;
	}

	/** The slice under the mouse, counted over all pages, or -1. */
	int slice() {
		return this.over >= 0 && this.over < 8 ? this.page * 8 + this.over : -1;
	}

	void turn(int by) {
		this.page = (this.page + by + Slices.PAGES) % Slices.PAGES;
	}

	/** shown: how much of it is there already, while it opens. word: what stands in the middle. */
	void draw(float shown, String word, int color) {
		double now = Emotes.now;
		float d = (float) Math.max(0.0, Math.min(0.1, now - this.last)), s = this.size * (0.9F + 0.1F * shown);
		this.last = now;
		Shape.begin();
		for (int i = 0; i < 8; ++i) {
			boolean full = !Slices.in(this.page * 8 + i).isEmpty() && this.page * 8 + i != this.lifted;
			this.warm[i] = Math.max(0.0F, Math.min(1.0F, this.warm[i] + (i == this.over ? d : -d) / 0.08F));
			float w = Dance.soft(this.warm[i]), out = (OUT + 5.0F * w) * s, a = (i - 2.5F) * TURN, m = a + TURN * 0.5F, e = a + TURN, go = 1.3F / OUT, gi = 1.3F / IN;
			Shape.clear();
			this.corner(IN * s, a + gi);
			this.corner(out * 0.96F, a + go);
			this.corner(out, m - 0.16F);
			this.corner(out, m + 0.16F);
			this.corner(out * 0.96F, e - go);
			this.corner(IN * s, e - gi);
			Shape.close();
			Shape.fill(Shape.fade(Shape.mix(full ? 0xB2181A20 : 0x8C181A20, full ? 0x6E7ABEFF : 0x8C3A3E4A, w), shown));
			Shape.line(0.5F + 0.33F * w, Shape.fade(Shape.mix(full ? 0x3CFFFFFF : 0x28FFFFFF, full ? BLUE : 0x78FFFFFF, w), shown));
		}
		Me.dress();
		for (int i = 0; i < 8; ++i) {
			if (this.page * 8 + i == this.lifted) continue;
			String id = Slices.in(this.page * 8 + i);
			if (id.isEmpty()) continue;
			float m = (i - 2) * TURN, r = 92.0F * s;
			Me.draw(Clip.of(id), this.x + r * (float) Math.cos(m), this.y + r * (float) Math.sin(m), (62.0F + 8.0F * Dance.soft(this.warm[i])) * s, now, 1.0F);
		}
		Me.done();
		int cx = Math.round(this.x), cy = Math.round(this.y), a = Math.max(8, Math.round(255.0F * shown));
		// the smaller it is the closer the two arrows come, they always have room for a word between them
		int side = Math.round(Math.max(24.0F, 30.0F * this.size));
		Flat.clear("<", cx - side - 2, cy - 4, this.over == BACK ? a << 24 | 0xFFFFFF : a * 2 / 3 << 24 | 0xFFFFFF);
		Flat.clear(">", cx + side - 2, cy - 4, this.over == NEXT ? a << 24 | 0xFFFFFF : a * 2 / 3 << 24 | 0xFFFFFF);
		if (!word.isEmpty()) Flat.clear(word, cx - Flat.wide(word) / 2, cy - 4, a << 24 | color);
		if (this.size > 0.5F) {
			String p = this.page + 1 + " / " + Slices.PAGES;
			Flat.text(p, cx - Flat.wide(p) / 2, cy + 12, a / 2 << 24 | 0xFFFFFF);
		}
	}

	private void corner(float r, float a) {
		Shape.corner(this.x + r * (float) Math.cos(a), this.y + r * (float) Math.sin(a));
	}

	/** You, the way you look right now, doing an emote in a picture. */
	static final class Me {
		private Me() {
		}

		/** Once before some of them are drawn. */
		static void dress() {
			Picture.begin();
		}

		/** And once after them. */
		static void done() {
			Picture.end();
		}

		/** x, y: the middle of him, tall: how tall he is when he stands, with his hat. light: 1, less for one that isn't yours. */
		static void draw(Clip c, float x, float y, float tall, double time, float light) {
			Dance.round(c, time, POSE);
			Picture.draw(x, y + tall * 0.5F, tall / Picture.high(), YAW, PITCH, POSE, light);
		}
	}
}
