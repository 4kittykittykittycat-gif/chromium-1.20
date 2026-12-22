package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class URLConnectionExtras {
	public int getContentLength() { return -1; }
	public long getContentLengthLong() { return getContentLength(); }
}
