package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class ServerSocketExtras {
	private boolean chromium$reuse;
	private int chromium$rcvbuf; /* 0 = not set (donor field values aren't copied) */
	public boolean getReuseAddress() { return chromium$reuse; }
	public void setReuseAddress(boolean on) { chromium$reuse = on; }
	public int getReceiveBufferSize() { return chromium$rcvbuf == 0 ? 65536 : chromium$rcvbuf; }
	public void setReceiveBufferSize(int size) { if (size > 0) chromium$rcvbuf = size; }
}
