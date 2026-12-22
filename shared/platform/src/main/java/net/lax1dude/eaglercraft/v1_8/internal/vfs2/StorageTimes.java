package net.lax1dude.eaglercraft.v1_8.internal.vfs2;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;

/** How long the browser's storage takes. Other work goes on meanwhile. */
public final class StorageTimes {
	private StorageTimes() {
	}

	private static int count;
	private static long millis;
	private static String slowest = "";
	private static long slowestMillis;

	public static void done(String what, String path, long from) {
		long took = EagRuntime.steadyTimeMillis() - from;
		count++;
		millis += took;
		if (took > slowestMillis) {
			slowestMillis = took;
			slowest = what + " " + path;
		}
	}

	/** Everything since the last time somebody asked. */
	public static String take() {
		String s = count + " files in " + millis + " ms, the slowest: " + slowest + " " + slowestMillis + " ms";
		count = 0;
		millis = slowestMillis = 0L;
		slowest = "";
		return s;
	}
}
