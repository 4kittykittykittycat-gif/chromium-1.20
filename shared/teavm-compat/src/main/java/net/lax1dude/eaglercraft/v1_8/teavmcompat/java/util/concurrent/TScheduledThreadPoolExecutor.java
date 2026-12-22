package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.Delayed;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Extends ThreadPoolExecutor as in real Java: the game keeps one in a field of that type, and Chrome refuses the
 * whole program if it isn't a subclass (B-002). Each task gets a cooperative thread, so waiting on a server never
 * blocks the page.
 */
public class TScheduledThreadPoolExecutor extends TThreadPoolExecutor implements ScheduledExecutorService {

	private final ThreadFactory factory;

	public TScheduledThreadPoolExecutor(int corePoolSize) {
		this(corePoolSize, null);
	}

	public TScheduledThreadPoolExecutor(int corePoolSize, ThreadFactory threadFactory) {
		super(corePoolSize, Integer.MAX_VALUE, 0L, TimeUnit.NANOSECONDS, null);
		this.factory = threadFactory;
	}

	private void start(Runnable r) {
		Thread t = this.factory != null ? this.factory.newThread(r) : new Thread(r);
		t.start();
	}

	@Override
	public void execute(Runnable command) {
		if (command == null) {
			throw new NullPointerException();
		}
		if (!this.isShutdown()) {
			this.start(command);
		}
	}

	@Override
	public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
		return this.begin(() -> {
			command.run();
			return null;
		}, unit.toMillis(delay), 0L, false);
	}

	@Override
	public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
		return this.begin(callable, unit.toMillis(delay), 0L, false);
	}

	@Override
	public ScheduledFuture<?> scheduleAtFixedRate(Runnable command, long delay, long period, TimeUnit unit) {
		return this.begin(() -> {
			command.run();
			return null;
		}, unit.toMillis(delay), Math.max(1L, unit.toMillis(period)), true);
	}

	@Override
	public ScheduledFuture<?> scheduleWithFixedDelay(Runnable command, long delay, long pause, TimeUnit unit) {
		return this.begin(() -> {
			command.run();
			return null;
		}, unit.toMillis(delay), Math.max(1L, unit.toMillis(pause)), false);
	}

	private <V> Task<V> begin(Callable<V> call, long delay, long period, boolean fixedRate) {
		Task<V> task = new Task<>(this, call, delay, period, fixedRate);
		this.start(task);
		return task;
	}

	public void setRemoveOnCancelPolicy(boolean value) {
	}

	public void setContinueExistingPeriodicTasksAfterShutdownPolicy(boolean value) {
	}

	public void setExecuteExistingDelayedTasksAfterShutdownPolicy(boolean value) {
	}

	public BlockingQueue<Runnable> getQueue() {
		return new LinkedBlockingQueue<>();
	}

	private static final class Task<V> implements ScheduledFuture<V>, Runnable {
		private final TScheduledThreadPoolExecutor owner;
		private final Callable<V> call;
		private final long period;
		private final boolean fixedRate;
		private long next;
		private V value;
		private Throwable error;
		private boolean done;
		private boolean cancelled;

		Task(TScheduledThreadPoolExecutor owner, Callable<V> call, long delay, long period, boolean fixedRate) {
			this.owner = owner;
			this.call = call;
			this.period = period;
			this.fixedRate = fixedRate;
			this.next = System.currentTimeMillis() + Math.max(0L, delay);
		}

		@Override
		public void run() {
			while (true) {
				synchronized (this) {
					long left;
					while (!this.done && (left = this.next - System.currentTimeMillis()) > 0L) {
						try {
							this.wait(left);
						} catch (InterruptedException e) {
							this.finish(null, e);
						}
					}
					if (this.done) {
						return;
					}
				}
				if (this.owner.isShutdown()) {
					this.cancel(false);
					return;
				}
				V v = null;
				Throwable t = null;
				try {
					v = this.call.call();
				} catch (Throwable e) {
					t = e;
				}
				if (this.period <= 0L || t != null) {
					this.finish(v, t);
					return;
				}
				this.next = this.fixedRate ? Math.max(this.next + this.period, System.currentTimeMillis() - this.period) : System.currentTimeMillis() + this.period;
			}
		}

		private synchronized void finish(V v, Throwable t) {
			if (!this.done) {
				this.value = v;
				this.error = t;
				this.done = true;
				this.notifyAll();
			}
		}

		@Override
		public synchronized boolean cancel(boolean interrupt) {
			if (this.done) {
				return false;
			}
			this.cancelled = true;
			this.finish(null, new java.util.concurrent.CancellationException());
			return true;
		}

		@Override
		public synchronized boolean isCancelled() {
			return this.cancelled;
		}

		@Override
		public synchronized boolean isDone() {
			return this.done;
		}

		@Override
		public synchronized V get() throws InterruptedException, ExecutionException {
			while (!this.done) {
				this.wait();
			}
			return this.result();
		}

		@Override
		public synchronized V get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
			long end = System.currentTimeMillis() + unit.toMillis(timeout);
			while (!this.done) {
				long left = end - System.currentTimeMillis();
				if (left <= 0L) {
					throw new TimeoutException();
				}
				this.wait(left);
			}
			return this.result();
		}

		private V result() throws ExecutionException {
			if (this.cancelled) {
				throw new java.util.concurrent.CancellationException();
			}
			if (this.error != null) {
				throw new ExecutionException(this.error);
			}
			return this.value;
		}

		@Override
		public long getDelay(TimeUnit unit) {
			return unit.convert(this.next - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
		}

		@Override
		public int compareTo(Delayed o) {
			return Long.compare(this.getDelay(TimeUnit.MILLISECONDS), o.getDelay(TimeUnit.MILLISECONDS));
		}
	}
}
