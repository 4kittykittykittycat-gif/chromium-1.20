package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class IntegerExtras {
	public static int sum(int a, int b) { return a + b; }
	public static int max(int a, int b) { return Math.max(a, b); }
	public static int min(int a, int b) { return Math.min(a, b); }
}
