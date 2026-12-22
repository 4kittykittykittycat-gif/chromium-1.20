package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class SecureRandomExtras {
	public static java.security.SecureRandom getInstanceStrong() { return new java.security.SecureRandom(); }
}
