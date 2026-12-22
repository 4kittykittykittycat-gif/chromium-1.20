package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

import java.util.Collection;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Chromium Client: single-threaded java.util.concurrent.ForkJoinTask for the browser. fork() runs the
 * task right away and join() returns its result, so divide-and-conquer code (fastutil's parallel
 * sorts) works unchanged, just sequentially.
 */
public abstract class TForkJoinTask<V> implements TFuture<V>, java.io.Serializable {

	private boolean done;
	private boolean cancelled;
	private Throwable exception;

	public abstract V getRawResult();

	protected abstract void setRawResult(V value);

	protected abstract boolean exec();

	final void doExec() {
		if (this.done || this.cancelled) {
			return;
		}
		try {
			exec();
		} catch (Throwable t) {
			this.exception = t;
		}
		this.done = true;
	}

	final V report() {
		if (this.cancelled) {
			throw new java.util.concurrent.CancellationException();
		}
		if (this.exception instanceof RuntimeException re) {
			throw re;
		}
		if (this.exception instanceof Error er) {
			throw er;
		}
		if (this.exception != null) {
			throw new RuntimeException(this.exception);
		}
		return getRawResult();
	}

	public final TForkJoinTask<V> fork() {
		doExec();
		return this;
	}

	public final V join() {
		doExec();
		return report();
	}

	public final V invoke() {
		doExec();
		return report();
	}

	public final void quietlyJoin() {
		doExec();
	}

	public final void quietlyInvoke() {
		doExec();
	}

	public static void invokeAll(final TForkJoinTask<?> t1, final TForkJoinTask<?> t2) {
		t1.doExec();
		t2.doExec();
		t1.report();
		t2.report();
	}

	public static void invokeAll(final TForkJoinTask<?>... tasks) {
		for (TForkJoinTask<?> t : tasks) {
			t.doExec();
		}
		for (TForkJoinTask<?> t : tasks) {
			t.report();
		}
	}

	public static <T extends TForkJoinTask<?>> Collection<T> invokeAll(final Collection<T> tasks) {
		for (T t : tasks) {
			t.doExec();
		}
		for (T t : tasks) {
			t.report();
		}
		return tasks;
	}

	@Override
	public boolean cancel(final boolean mayInterruptIfRunning) {
		if (this.done) {
			return false;
		}
		this.cancelled = true;
		this.done = true;
		return true;
	}

	@Override
	public final boolean isCancelled() {
		return this.cancelled;
	}

	@Override
	public final boolean isDone() {
		return this.done;
	}

	public final boolean isCompletedNormally() {
		return this.done && !this.cancelled && this.exception == null;
	}

	public final boolean isCompletedAbnormally() {
		return this.cancelled || this.exception != null;
	}

	public final Throwable getException() {
		return this.cancelled ? new java.util.concurrent.CancellationException() : this.exception;
	}

	public void complete(final V value) {
		setRawResult(value);
		this.done = true;
	}

	public void completeExceptionally(final Throwable ex) {
		this.exception = ex;
		this.done = true;
	}

	public void reinitialize() {
		this.done = false;
		this.cancelled = false;
		this.exception = null;
	}

	public boolean tryUnfork() {
		return false;
	}

	@Override
	public final V get() throws InterruptedException, ExecutionException {
		doExec();
		if (this.exception != null) {
			throw new ExecutionException(this.exception);
		}
		if (this.cancelled) {
			throw new java.util.concurrent.CancellationException();
		}
		return getRawResult();
	}

	@Override
	public final V get(final long timeout, final TimeUnit unit) throws InterruptedException, ExecutionException {
		return get();
	}

	public static TForkJoinPool getPool() {
		return TForkJoinPool.commonPool();
	}

	public static boolean inForkJoinPool() {
		return false;
	}

	public static int getSurplusQueuedTaskCount() {
		return 0;
	}

	public static void helpQuiesce() {
	}

	public static <T> TForkJoinTask<T> adapt(final java.util.concurrent.Callable<? extends T> callable) {
		return new TRecursiveTask<T>() {
			@Override
			protected T compute() {
				try {
					return callable.call();
				} catch (RuntimeException e) {
					throw e;
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}
		};
	}

	public static TForkJoinTask<?> adapt(final Runnable runnable) {
		return new TRecursiveAction() {
			@Override
			protected void compute() {
				runnable.run();
			}
		};
	}
}
