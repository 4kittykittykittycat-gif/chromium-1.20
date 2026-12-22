package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class WatchServiceExtras {
	public java.nio.file.WatchKey poll() { return null; }
	/** The browser can't wait: answers right away, like poll(). */
	public java.nio.file.WatchKey poll(long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException { return poll(); }
}
