package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class LongExtras {
	public static long sum(long a, long b) { return a + b; }
	public static long max(long a, long b) { return Math.max(a, b); }
	public static long min(long a, long b) { return Math.min(a, b); }
}
