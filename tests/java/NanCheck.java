public class NanCheck {
	static float f(int a, int b) { return (float) a / b; }
	static double d(int a, int b) { return (double) a / b; }
	static int ifs(float x, float y) {
		int r = 0;
		if (x > y) { r |= 1; } if (x < y) { r |= 2; } if (x >= y) { r |= 4; } if (x <= y) { r |= 8; } if (x == y) { r |= 16; } if (x != y) { r |= 32; }
		if (!(x > y)) { r |= 64; } if (!(x < y)) { r |= 128; } if (!(x >= y)) { r |= 256; } if (!(x <= y)) { r |= 512; }
		if (x > y) { r |= 1024; } else { r |= 2048; } if (x < y) { r |= 4096; } else { r |= 8192; }
		r += x > y && x < 5 ? 16384 : 0; r += x < y || x >= 5 ? 32768 : 0; boolean b = x <= y; r += b ? 65536 : 0; while (x > y) { r += 131072; x--; if (r > 10000000) break; }
		return r;
	}
	static int ifd(double x, double y) {
		int r = 0;
		if (x > y) { r |= 1; } if (x < y) { r |= 2; } if (x >= y) { r |= 4; } if (x <= y) { r |= 8; } if (x == y) { r |= 16; } if (x != y) { r |= 32; }
		if (!(x > y)) { r |= 64; } if (!(x < y)) { r |= 128; } if (!(x >= y)) { r |= 256; } if (!(x <= y)) { r |= 512; }
		if (x > y) { r |= 1024; } else { r |= 2048; } if (x < y) { r |= 4096; } else { r |= 8192; }
		r += x > y && x < 5 ? 16384 : 0; r += x < y || x >= 5 ? 32768 : 0; boolean b = x <= y; r += b ? 65536 : 0;
		return r;
	}
	static int boat(float v) { if (v > 0.0F) { return 1; } else { return 2; } }
	static String pick(float v) { return v < 0 ? "less" : v > 0 ? "more" : v == 0 ? "zero" : "nan"; }
	public static void main(String[] a) {
		int[][] n = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {3, 2}, {-3, 2}, {14, 2}};
		StringBuilder s = new StringBuilder();
		for (int[] p : n) for (int[] q : n) s.append(ifs(f(p[0], p[1]), f(q[0], q[1]))).append(' ').append(ifd(d(p[0], p[1]), d(q[0], q[1]))).append(' ');
		for (int[] p : n) s.append(boat(f(p[0], p[1]))).append(pick(f(p[0], p[1]))).append(Math.max(f(p[0], p[1]), 1f) > 0).append(Float.compare(f(p[0], p[1]), 1f)).append(' ');
		System.out.println(s);
	}
}
