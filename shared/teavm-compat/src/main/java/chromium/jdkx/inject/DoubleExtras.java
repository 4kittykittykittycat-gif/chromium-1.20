package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class DoubleExtras {
	public static double sum(double a, double b) { return a + b; }
	public static double max(double a, double b) { return Math.max(a, b); }
	public static double min(double a, double b) { return Math.min(a, b); }
}
