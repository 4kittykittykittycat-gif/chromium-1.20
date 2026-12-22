package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class DatagramSocketExtras {
	public java.net.InetAddress getLocalAddress() { return java.net.InetAddress.getLoopbackAddress(); }
}
