package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class FloatExtras {
	public static float sum(float a, float b) { return a + b; }
	public static float max(float a, float b) { return Math.max(a, b); }
	public static float min(float a, float b) { return Math.min(a, b); }
}
