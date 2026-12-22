package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class CompletableFutureExtras {
	public boolean isDone() { return false; }
	public boolean isCancelled() { return false; }
	public boolean isCompletedExceptionally() { return false; }
	public java.util.concurrent.Future.State state() {
		if (!isDone()) return java.util.concurrent.Future.State.RUNNING;
		if (isCancelled()) return java.util.concurrent.Future.State.CANCELLED;
		return isCompletedExceptionally() ? java.util.concurrent.Future.State.FAILED : java.util.concurrent.Future.State.SUCCESS;
	}
	/** There are no background threads in the browser: the task runs on the game thread straight away. */
	public static java.util.concurrent.Executor delayedExecutor(long delay, java.util.concurrent.TimeUnit unit) { return new chromium.jdkx.support.DirectExecutor(null); }
	public static java.util.concurrent.Executor delayedExecutor(long delay, java.util.concurrent.TimeUnit unit, java.util.concurrent.Executor e) { return new chromium.jdkx.support.DirectExecutor(e); }
}
