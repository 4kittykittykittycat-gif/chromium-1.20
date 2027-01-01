package eaglercraftonline.mods;

/** How often each mouse button was pressed in the last second. */
public final class Clicks {
	private static final long[][] when = new long[2][64];
	private static final int[] at = new int[2];

	private Clicks() {
	}

	static void add(int button) {
		if (button < 0 || button > 1) return;
		when[button][at[button]++ & 63] = System.nanoTime();
	}

	public static int perSecond(int button) {
		long from = System.nanoTime() - 1_000_000_000L;
		int n = 0;
		for (long t : when[button]) if (t != 0L && t > from) ++n;
		return n;
	}
}
