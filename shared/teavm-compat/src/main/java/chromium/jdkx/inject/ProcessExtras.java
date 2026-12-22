package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class ProcessExtras {
	public int waitFor() throws InterruptedException { return 0; }
	public boolean waitFor(long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException { waitFor(); return true; }
}
