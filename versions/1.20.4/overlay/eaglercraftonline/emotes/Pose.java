package eaglercraftonline.emotes;

/**
 * Where the parts of a dancing body are. In the game's own model space: 16 is one block, x goes to the player's left, y down and z to
 * the back, the neck is at 0 and the feet stand at 24. Arms and legs have two halves, so they can bend. Nothing in here makes garbage.
 */
public final class Pose {
	public static final int RIGHT_ARM = 0, LEFT_ARM = 1, RIGHT_LEG = 2, LEFT_LEG = 3;
	/**
	 * What is where in v. Turns are quaternions, x y z w. A limb: its start seen from the hips, the turns of its two halves (y along
	 * it, x the axis it bends around) and how long they are.
	 */
	static final int HIPS = 0, BODY = 3, HEAD = 7, LIMBS = 11, LIMB = 13, UPPER = 3, LOWER = 7, LONG = 11, SIZE = LIMBS + 4 * LIMB;

	final float[] v = new float[SIZE];
	/** How far the head sits under the neck, only when sneaking. */
	float headY;
	/** How far the middle of an arm is from its turning point: 1, for thin arms a half. */
	float arm = 1.0F;
	/** Thin arms hang a bit lower in the game than wide ones, and armor isn't made for them. 0 in an emote. */
	float low;
	/** How far the game has put the whole body down, only when sneaking. */
	private float down;

	private static final float[] T = new float[12], P = new float[12], A = new float[3], B = new float[3], X = new float[3], Y = new float[3], X2 = new float[3], Y2 = new float[3];

	void set(Pose p) {
		System.arraycopy(p.v, 0, this.v, 0, SIZE);
		this.headY = p.headY;
		this.arm = p.arm;
		this.low = p.low;
	}

	/** Body and head the way the game turns them: around the neck, which is down that far. */
	void trunk(float bx, float by, float bz, float down, float hx, float hy, float hz, float headY) {
		euler(bx, by, bz, this.v, BODY);
		turn(this.v, BODY, 0.0F, 12.0F, 0.0F, X);
		for (int i = 0; i < 3; ++i) this.v[HIPS + i] = X[i];
		this.v[HIPS + 1] += this.down = down;
		euler(hx, hy, hz, this.v, HEAD);
		this.headY = headY - down;
	}

	/** An arm or a leg the way the game turns it, in one piece. side and top: where the middle of its upper end is, seen from its turning point. The body comes first. */
	void straight(int k, float x, float y, float z, float ax, float ay, float az, float side, float top) {
		int o = LIMBS + k * LIMB;
		euler(ax, ay, az, this.v, o + UPPER);
		for (int i = 0; i < 4; ++i) this.v[o + LOWER + i] = this.v[o + UPPER + i];
		turn(this.v, o + UPPER, side, top, 0.0F, X);
		this.v[o] = x + X[0] - this.v[HIPS];
		this.v[o + 1] = y + X[1] - this.v[HIPS + 1];
		this.v[o + 2] = z + X[2] - this.v[HIPS + 2];
		this.v[o + LONG] = this.v[o + LONG + 1] = 6.0F;
		if (k == RIGHT_ARM) {
			this.arm = -side;
			this.low = y - 2.0F - this.down;
		}
	}

	/** The hips go w of the way to where they are when somebody stands. */
	void stand(float w) {
		this.v[HIPS] -= this.v[HIPS] * w;
		this.v[HIPS + 1] += (12.0F - this.v[HIPS + 1]) * w;
		this.v[HIPS + 2] -= this.v[HIPS + 2] * w;
	}

	/** The steps to the sides and back and forth are only w as long. */
	void near(float w) {
		this.v[HIPS] *= w;
		this.v[HIPS + 2] *= w;
	}

	/** Where the middle of a limb is, seen from its turning point. */
	float middle(int k) {
		return k == RIGHT_ARM ? -this.arm : k == LEFT_ARM ? this.arm : 0.0F;
	}

	/** This body somewhere between two others (not itself), 0 is a and 1 is b. Every part is moved together with the body it is on, so nothing comes off on the way. */
	void between(Pose a, Pose b, float w) {
		for (int i = HIPS; i < HIPS + 3; ++i) this.v[i] = a.v[i] + (b.v[i] - a.v[i]) * w;
		slerp(a.v, BODY, b.v, BODY, w, this.v, BODY);
		undo(a.v, BODY, a.v, HEAD, T, 0);
		undo(b.v, BODY, b.v, HEAD, T, 4);
		slerp(T, 0, T, 4, w, T, 8);
		times(this.v, BODY, T, 8, this.v, HEAD);
		this.headY = a.headY + (b.headY - a.headY) * w;
		this.arm = a.arm;
		this.low = a.low + (b.low - a.low) * w;
		for (int k = 0; k < 4; ++k) this.limb(a, b, k, w);
	}

	/** One limb somewhere between the same limb of two others. The body it is on has to be right already. a or b can be this one. */
	void limb(Pose a, Pose b, int k, float w) {
		int o = LIMBS + k * LIMB;
		a.holder(k, 0);
		b.holder(k, 4);
		this.holder(k, 8);
		back(P, 0, a.v, o, A);
		back(P, 4, b.v, o, B);
		turn(P, 8, A[0] + (B[0] - A[0]) * w, A[1] + (B[1] - A[1]) * w, A[2] + (B[2] - A[2]) * w, X);
		for (int h = UPPER; h <= LOWER; h += LOWER - UPPER) {
			undo(P, 0, a.v, o + h, T, 0);
			undo(P, 4, b.v, o + h, T, 4);
			slerp(T, 0, T, 4, w, T, 8);
			times(P, 8, T, 8, this.v, o + h);
		}
		for (int i = LONG; i < LONG + 2; ++i) this.v[o + i] = a.v[o + i] + (b.v[o + i] - a.v[o + i]) * w;
		for (int i = 0; i < 3; ++i) this.v[o + i] = X[i];
	}

	/** What a limb hangs on: arms on the body, legs only turn around with it and don't lean. */
	private void holder(int k, int to) {
		float x = this.v[BODY], y = this.v[BODY + 1], z = this.v[BODY + 2], w = this.v[BODY + 3];
		if (k >= RIGHT_LEG) {
			float l = (float) Math.sqrt(y * y + w * w);
			x = z = 0.0F;
			y = l < 1.0E-4F ? 0.0F : y / l;
			w = l < 1.0E-4F ? 1.0F : w / l;
		}
		P[to] = x;
		P[to + 1] = y;
		P[to + 2] = z;
		P[to + 3] = w;
	}

	/** Arms that are 3 wide sit half a pixel closer to the body. */
	void thinArms() {
		this.arm = 0.5F;
		for (int k = RIGHT_ARM; k <= LEFT_ARM; ++k) {
			turn(this.v, BODY, k == RIGHT_ARM ? 0.5F : -0.5F, 0.0F, 0.0F, X);
			for (int i = 0; i < 3; ++i) this.v[LIMBS + k * LIMB + i] += X[i];
		}
	}

	/** Where a limb starts, bends and ends. */
	void points(int k, float[] out) {
		int o = LIMBS + k * LIMB;
		for (int i = 0; i < 3; ++i) out[i] = this.v[HIPS + i] + this.v[o + i];
		turn(this.v, o + UPPER, 0.0F, this.v[o + LONG], 0.0F, Y);
		for (int i = 0; i < 3; ++i) out[3 + i] = out[i] + Y[i];
		turn(this.v, o + LOWER, 0.0F, this.v[o + LONG + 1], 0.0F, Y);
		for (int i = 0; i < 3; ++i) out[6 + i] = out[3 + i] + Y[i];
	}

	/**
	 * The corners of a limb that is twice as wide and deep as said, longer by grow at both ends, off its middle by side and up by up: three
	 * rings of four, at the start, at the joint and at the end, each in the order front right, front left, back left, back right. The ring
	 * at the joint lies on the half of the angle, there both halves meet without a gap.
	 */
	void rings(int k, float wide, float deep, float grow, float side, float up, float[] out) {
		int o = LIMBS + k * LIMB;
		turn(this.v, o + UPPER, 1.0F, 0.0F, 0.0F, X);
		turn(this.v, o + UPPER, 0.0F, 1.0F, 0.0F, Y);
		turn(this.v, o + LOWER, 1.0F, 0.0F, 0.0F, X2);
		turn(this.v, o + LOWER, 0.0F, 1.0F, 0.0F, Y2);
		float ax = this.v[HIPS] + this.v[o], ay = this.v[HIPS + 1] + this.v[o + 1], az = this.v[HIPS + 2] + this.v[o + 2], a = this.v[o + LONG], b = this.v[o + LONG + 1];
		float jx = ax + Y[0] * a, jy = ay + Y[1] * a, jz = az + Y[2] * a;
		ring(out, 0, ax - Y[0] * (grow + up), ay - Y[1] * (grow + up), az - Y[2] * (grow + up), X, Y, wide, deep, side);
		b += grow - up;
		ring(out, 24, jx + Y2[0] * b, jy + Y2[1] * b, jz + Y2[2] * b, X2, Y2, wide, deep, side);
		// the half of the angle: every edge goes on until it meets that plane, there the edges of the other half meet it too
		float hx = Y[0] + Y2[0], hy = Y[1] + Y2[1], hz = Y[2] + Y2[2], l = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
		if (l < 0.1F) { // folded up completely
			ring(out, 12, jx, jy, jz, X, Y, wide, deep, side);
			return;
		}
		hx /= l;
		hy /= l;
		hz /= l;
		jx -= hx * up;
		jy -= hy * up;
		jz -= hz * up;
		float c = l * 0.5F, sharp = c < 0.69F ? 1.45F * c : 1.0F; // a very sharp elbow would stick out far, so it is cut a little
		float bx = Y[1] * Y2[2] - Y[2] * Y2[1], by = Y[2] * Y2[0] - Y[0] * Y2[2], bz = Y[0] * Y2[1] - Y[1] * Y2[0], bl = bx * bx + by * by + bz * bz;
		float ux = (X[0] * hx + X[1] * hy + X[2] * hz) / c, lx = (X2[0] * hx + X2[1] * hy + X2[2] * hz) / c;
		float uz = ((X[1] * Y[2] - X[2] * Y[1]) * hx + (X[2] * Y[0] - X[0] * Y[2]) * hy + (X[0] * Y[1] - X[1] * Y[0]) * hz) / c, lz = ((X2[1] * Y2[2] - X2[2] * Y2[1]) * hx + (X2[2] * Y2[0] - X2[0] * Y2[2]) * hy + (X2[0] * Y2[1] - X2[1] * Y2[0]) * hz) / c;
		for (int i = 0; i < 3; ++i) {
			int p = (i + 1) % 3, q = (i + 2) % 3;
			A[i] = (X[i] - Y[i] * ux + X2[i] - Y2[i] * lx) * 0.5F;
			B[i] = (X[p] * Y[q] - X[q] * Y[p] - Y[i] * uz + X2[p] * Y2[q] - X2[q] * Y2[p] - Y2[i] * lz) * 0.5F;
		}
		if (sharp < 1.0F && bl > 1.0E-4F) {
			float da = (A[0] * bx + A[1] * by + A[2] * bz) / bl * (1.0F - sharp), db = (B[0] * bx + B[1] * by + B[2] * bz) / bl * (1.0F - sharp);
			A[0] = A[0] * sharp + bx * da;
			A[1] = A[1] * sharp + by * da;
			A[2] = A[2] * sharp + bz * da;
			B[0] = B[0] * sharp + bx * db;
			B[1] = B[1] * sharp + by * db;
			B[2] = B[2] * sharp + bz * db;
		}
		for (int i = 0, at = 12; i < 4; ++i) {
			float s = (i == 1 || i == 2 ? wide : -wide) + side, t = i >= 2 ? deep : -deep;
			out[at++] = jx + A[0] * s + B[0] * t;
			out[at++] = jy + A[1] * s + B[1] * t;
			out[at++] = jz + A[2] * s + B[2] * t;
		}
	}

	private static void ring(float[] out, int at, float px, float py, float pz, float[] x, float[] y, float wide, float deep, float side) {
		float zx = x[1] * y[2] - x[2] * y[1], zy = x[2] * y[0] - x[0] * y[2], zz = x[0] * y[1] - x[1] * y[0];
		for (int i = 0; i < 4; ++i) {
			float a = (i == 1 || i == 2 ? wide : -wide) + side, b = i >= 2 ? deep : -deep;
			out[at++] = px + x[0] * a + zx * b;
			out[at++] = py + x[1] * a + zy * b;
			out[at++] = pz + x[2] * a + zz * b;
		}
	}

	// ---- as matrices, for everything that is put on the body (column by column, in blocks) ----

	/** From where a straight body has something to where this one has it. */
	void bodyMatrix(float[] m) {
		matrix(this.v, BODY, m);
		for (int i = 0; i < 3; ++i) m[12 + i] = (this.v[HIPS + i] - m[4 + i] * 12.0F) * 0.0625F;
	}

	void headMatrix(float[] m) {
		turn(this.v, BODY, 0.0F, -12.0F, 0.0F, X);
		matrix(this.v, HEAD, m);
		for (int i = 0; i < 3; ++i) m[12 + i] = (this.v[HIPS + i] + X[i]) * 0.0625F;
		m[13] += this.headY * 0.0625F;
	}

	/** For something on a limb, as it was on a straight one, seen from the limb's turning point: on its upper half or the lower one. side: where the middle of the limb was for it. */
	void limbMatrix(int k, boolean low, float side, float[] m) {
		int o = LIMBS + k * LIMB;
		float top = k <= LEFT_ARM ? 2.0F : 0.0F; // an arm starts above the shoulder's turning point
		this.points(k, RINGS);
		matrix(this.v, o + (low ? LOWER : UPPER), m);
		// the far end of each half stays the far end, whatever its length
		int p = low ? 6 : 3;
		float y = low ? 12.0F - top : 6.0F - top;
		for (int i = 0; i < 3; ++i) m[12 + i] = (RINGS[p + i] - m[4 + i] * y - m[i] * side) * 0.0625F;
	}

	private static final float[] RINGS = new float[36];

	private static void matrix(float[] q, int i, float[] m) {
		float x = q[i], y = q[i + 1], z = q[i + 2], w = q[i + 3];
		m[0] = 1.0F - 2.0F * (y * y + z * z);
		m[1] = 2.0F * (x * y + w * z);
		m[2] = 2.0F * (x * z - w * y);
		m[4] = 2.0F * (x * y - w * z);
		m[5] = 1.0F - 2.0F * (x * x + z * z);
		m[6] = 2.0F * (y * z + w * x);
		m[8] = 2.0F * (x * z + w * y);
		m[9] = 2.0F * (y * z - w * x);
		m[10] = 1.0F - 2.0F * (x * x + y * y);
		m[3] = m[7] = m[11] = 0.0F;
		m[15] = 1.0F;
	}

	// ---- turns ----

	/** The way the game turns its model parts: around x first, then y, then z. */
	static void euler(float x, float y, float z, float[] q, int i) {
		float sx = (float) Math.sin(x * 0.5F), cx = (float) Math.cos(x * 0.5F), sy = (float) Math.sin(y * 0.5F), cy = (float) Math.cos(y * 0.5F), sz = (float) Math.sin(z * 0.5F), cz = (float) Math.cos(z * 0.5F);
		q[i] = sx * cy * cz - cx * sy * sz;
		q[i + 1] = cx * sy * cz + sx * cy * sz;
		q[i + 2] = cx * cy * sz - sx * sy * cz;
		q[i + 3] = cx * cy * cz + sx * sy * sz;
	}

	/** As long as 1 again. */
	static void one(float[] q, int i) {
		float l = q[i] * q[i] + q[i + 1] * q[i + 1] + q[i + 2] * q[i + 2] + q[i + 3] * q[i + 3];
		l = l < 1.0E-8F ? 0.0F : 1.0F / (float) Math.sqrt(l);
		q[i] *= l;
		q[i + 1] *= l;
		q[i + 2] *= l;
		q[i + 3] = l == 0.0F ? 1.0F : q[i + 3] * l;
	}

	static void turn(float[] q, int i, float x, float y, float z, float[] out) {
		float a = q[i], b = q[i + 1], c = q[i + 2], w = q[i + 3];
		float tx = 2.0F * (b * z - c * y), ty = 2.0F * (c * x - a * z), tz = 2.0F * (a * y - b * x);
		out[0] = x + w * tx + b * tz - c * ty;
		out[1] = y + w * ty + c * tx - a * tz;
		out[2] = z + w * tz + a * ty - b * tx;
	}

	/** The other way around. */
	private static void back(float[] q, int i, float[] p, int o, float[] out) {
		float a = -q[i], b = -q[i + 1], c = -q[i + 2], w = q[i + 3], x = p[o], y = p[o + 1], z = p[o + 2];
		float tx = 2.0F * (b * z - c * y), ty = 2.0F * (c * x - a * z), tz = 2.0F * (a * y - b * x);
		out[0] = x + w * tx + b * tz - c * ty;
		out[1] = y + w * ty + c * tx - a * tz;
		out[2] = z + w * tz + a * ty - b * tx;
	}

	/** First b, then a. */
	private static void times(float[] a, int i, float[] b, int j, float[] out, int k) {
		product(a[i], a[i + 1], a[i + 2], a[i + 3], b[j], b[j + 1], b[j + 2], b[j + 3], out, k);
	}

	/** b as a sees it. */
	private static void undo(float[] a, int i, float[] b, int j, float[] out, int k) {
		product(-a[i], -a[i + 1], -a[i + 2], a[i + 3], b[j], b[j + 1], b[j + 2], b[j + 3], out, k);
	}

	private static void product(float ax, float ay, float az, float aw, float bx, float by, float bz, float bw, float[] out, int k) {
		out[k] = aw * bx + ax * bw + ay * bz - az * by;
		out[k + 1] = aw * by - ax * bz + ay * bw + az * bx;
		out[k + 2] = aw * bz + ax * by - ay * bx + az * bw;
		out[k + 3] = aw * bw - ax * bx - ay * by - az * bz;
	}

	/** The shortest way from one turn to another, w of it done. */
	static void slerp(float[] a, int i, float[] b, int j, float w, float[] out, int k) {
		float d = a[i] * b[j] + a[i + 1] * b[j + 1] + a[i + 2] * b[j + 2] + a[i + 3] * b[j + 3], s = 1.0F;
		if (d < 0.0F) {
			d = -d;
			s = -1.0F;
		}
		float fa = 1.0F - w, fb = w;
		if (d < 0.9995F) {
			float t = (float) Math.acos(d), n = 1.0F / (float) Math.sin(t);
			fa = (float) Math.sin(t * fa) * n;
			fb = (float) Math.sin(t * fb) * n;
		}
		fb *= s;
		float x = a[i] * fa + b[j] * fb, y = a[i + 1] * fa + b[j + 1] * fb, z = a[i + 2] * fa + b[j + 2] * fb, q = a[i + 3] * fa + b[j + 3] * fb;
		out[k] = x;
		out[k + 1] = y;
		out[k + 2] = z;
		out[k + 3] = q;
		one(out, k);
	}
}
