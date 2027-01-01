package eaglercraftonline.emotes;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** One emote's motion: about 30 poses a second out of EmoteData, and every moment in between on a smooth curve through them. */
public final class Clip {
	private static List<Clip> all;

	public final String id, name;
	/** How long it goes on, in seconds. */
	public final float length;
	/** Poses a second. */
	final float pace;
	final int poses;
	/** The last pose goes on into the first one. */
	final boolean round;
	/** All poses, one more in front and three behind: nobody has to look where it ends. */
	private final float[] data;

	private Clip(String id, String name, int poses, float pace, float length, boolean round, float[] data) {
		this.id = id;
		this.name = name;
		this.poses = poses;
		this.pace = pace;
		this.length = length;
		this.round = round;
		this.data = data;
	}

	/** Every emote there is, unpacked the first time somebody asks. */
	public static List<Clip> all() {
		if (all == null) all = read(EmoteData.BASE64);
		return all;
	}

	/** null: this version of the game doesn't know it. */
	public static Clip of(String id) {
		for (Clip c : all()) if (c.id.equals(id)) return c;
		return null;
	}

	/** The pose t seconds after the start. */
	void at(float t, Pose p) {
		float x = Math.max(0.0F, t) * this.pace;
		if (this.round) x %= this.poses;
		else x = Math.min(x, this.poses - 1);
		int i = (int) x, a = i * Pose.SIZE, b = a + Pose.SIZE, c = b + Pose.SIZE, d = c + Pose.SIZE;
		float f = x - i, f2 = f * f, f3 = f2 * f;
		float wa = -0.5F * f3 + f2 - 0.5F * f, wb = 1.5F * f3 - 2.5F * f2 + 1.0F, wc = -1.5F * f3 + 2.0F * f2 + 0.5F * f, wd = 0.5F * f3 - 0.5F * f2;
		float[] v = p.v, from = this.data;
		for (int j = 0; j < Pose.SIZE; ++j) v[j] = from[a + j] * wa + from[b + j] * wb + from[c + j] * wc + from[d + j] * wd;
		Pose.one(v, Pose.BODY);
		Pose.one(v, Pose.HEAD);
		for (int k = 0; k < 4; ++k) {
			Pose.one(v, Pose.LIMBS + k * Pose.LIMB + Pose.UPPER);
			Pose.one(v, Pose.LIMBS + k * Pose.LIMB + Pose.LOWER);
		}
		p.headY = 0.0F;
	}

	// ---- EmoteData, written by tools/bake.mjs ----

	private static int at;

	private static int u8(byte[] b) {
		return b[at++] & 255;
	}

	private static int u16(byte[] b) {
		return u8(b) | u8(b) << 8;
	}

	private static String text(byte[] b) {
		char[] c = new char[u8(b)];
		for (int i = 0; i < c.length; ++i) c[i] = (char) u8(b);
		return new String(c);
	}

	/** A quaternion in 48 bits: which part is the biggest (that one is left out) and the other three. */
	private static void turn(byte[] b, float[] v, int to) {
		long n = 0L;
		for (int i = 0; i < 6; ++i) n |= (long) u8(b) << i * 8;
		int most = (int) (n >> 45) & 3;
		float sum = 0.0F;
		for (int i = 3, s = 0; i >= 0; --i) {
			if (i == most) continue;
			float x = ((int) (n >> s) & 32767) * (1.4142135F / 32767.0F) - 0.70710677F;
			s += 15;
			v[to + i] = x;
			sum += x * x;
		}
		v[to + most] = (float) Math.sqrt(Math.max(0.0F, 1.0F - sum));
	}

	static List<Clip> read(String[] text) {
		byte[] b = new byte[0];
		int n = 0;
		for (String s : text) {
			byte[] part = Base64.getDecoder().decode(s);
			if (b.length == 0) b = new byte[part.length * text.length];
			System.arraycopy(part, 0, b, n, part.length);
			n += part.length;
		}
		at = 0;
		if (u8(b) != 'E' || u8(b) != 'M' || u8(b) != 1) throw new IllegalStateException("not the emotes this version can read");
		List<Clip> l = new ArrayList<>();
		for (int left = u8(b); left > 0; --left) {
			String id = text(b), name = text(b);
			int poses = u16(b), ms = u16(b), rounds = u8(b);
			boolean round = u8(b) == 1;
			float[] v = new float[(poses + 4) * Pose.SIZE];
			for (int p = 1; p <= poses; ++p) {
				int o = p * Pose.SIZE;
				for (int i = 0; i < 3; ++i) v[o + i] = (short) u16(b) / 512.0F;
				turn(b, v, o + Pose.BODY);
				turn(b, v, o + Pose.HEAD);
				for (int k = 0; k < 4; ++k) {
					int q = o + Pose.LIMBS + k * Pose.LIMB;
					for (int i = 0; i < 3; ++i) v[q + i] = (short) u16(b) / 1024.0F;
					turn(b, v, q + Pose.UPPER);
					turn(b, v, q + Pose.LOWER);
					v[q + Pose.LONG] = 4.0F + u8(b) / 32.0F;
					v[q + Pose.LONG + 1] = 4.0F + u8(b) / 32.0F;
				}
			}
			copy(v, round ? poses : 1, 0);
			for (int i = 1; i <= 3; ++i) copy(v, round ? i : poses, poses + i);
			for (int p = 1; p < poses + 4; ++p) near(v, p);
			l.add(new Clip(id, name, poses, poses * 1000.0F / ms, ms * rounds / 1000.0F, round, v));
		}
		return l;
	}

	private static void copy(float[] v, int from, int to) {
		System.arraycopy(v, from * Pose.SIZE, v, to * Pose.SIZE, Pose.SIZE);
	}

	/** A quaternion and its opposite are the same turn: takes the one that is nearer to the pose before, or the way in between would go all around. */
	private static void near(float[] v, int p) {
		int o = p * Pose.SIZE;
		near(v, o + Pose.BODY, o + Pose.BODY - Pose.SIZE);
		near(v, o + Pose.HEAD, o + Pose.HEAD - Pose.SIZE);
		for (int k = 0; k < 4; ++k) {
			int q = o + Pose.LIMBS + k * Pose.LIMB;
			near(v, q + Pose.UPPER, q + Pose.UPPER - Pose.SIZE);
			near(v, q + Pose.LOWER, q + Pose.LOWER - Pose.SIZE);
		}
	}

	private static void near(float[] v, int a, int before) {
		if (v[a] * v[before] + v[a + 1] * v[before + 1] + v[a + 2] * v[before + 2] + v[a + 3] * v[before + 3] >= 0.0F) return;
		for (int i = a; i < a + 4; ++i) v[i] = -v[i];
	}
}
