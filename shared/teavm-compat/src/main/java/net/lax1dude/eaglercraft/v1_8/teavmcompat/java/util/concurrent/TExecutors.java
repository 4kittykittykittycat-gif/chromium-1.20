package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

/**
 * java.util.concurrent.Executors for the browser. There is one real thread, so work is queued and runs on cooperative
 * threads, in order, and never inside the call that hands it over.
 */
public final class TExecutors {

	private TExecutors() {
	}

	public static TExecutorService newFixedThreadPool(int nThreads) {
		return new QueueExecutorService(nThreads, null);
	}

	public static TExecutorService newFixedThreadPool(int nThreads, TThreadFactory threadFactory) {
		return new QueueExecutorService(nThreads, threadFactory);
	}

	public static TExecutorService newSingleThreadExecutor() {
		return new QueueExecutorService(1, null);
	}

	public static TExecutorService newSingleThreadExecutor(TThreadFactory threadFactory) {
		return new QueueExecutorService(1, threadFactory);
	}

	public static TExecutorService newCachedThreadPool() {
		return new QueueExecutorService(Integer.MAX_VALUE, null);
	}

	public static TExecutorService newCachedThreadPool(TThreadFactory threadFactory) {
		return new QueueExecutorService(Integer.MAX_VALUE, threadFactory);
	}

	public static TExecutorService newWorkStealingPool() {
		return new QueueExecutorService(4, null);
	}

	public static TExecutorService newWorkStealingPool(int parallelism) {
		return new QueueExecutorService(parallelism, null);
	}

	public static TExecutorService newVirtualThreadPerTaskExecutor() {
		return new QueueExecutorService(Integer.MAX_VALUE, null);
	}

	public static TScheduledExecutorService newSingleThreadScheduledExecutor() {
		return new TScheduledThreadPoolExecutor(1);
	}

	public static TScheduledExecutorService newSingleThreadScheduledExecutor(TThreadFactory threadFactory) {
		return new TScheduledThreadPoolExecutor(1, threadFactory);
	}

	public static TScheduledExecutorService newScheduledThreadPool(int corePoolSize) {
		return new TScheduledThreadPoolExecutor(corePoolSize);
	}

	public static TScheduledExecutorService newScheduledThreadPool(int corePoolSize, TThreadFactory threadFactory) {
		return new TScheduledThreadPoolExecutor(corePoolSize, threadFactory);
	}

	public static TExecutorService unconfigurableExecutorService(TExecutorService executor) {
		return executor;
	}

	public static TScheduledExecutorService unconfigurableScheduledExecutorService(
			TScheduledExecutorService executor) {
		return executor;
	}

	public static TThreadFactory defaultThreadFactory() {
		return new DefaultThreadFactory();
	}

	public static <T> Callable<T> callable(Runnable task, T result) {
		return new TFutureTask.RunnableAdapter<>(task, result);
	}

	public static Callable<Object> callable(Runnable task) {
		return new TFutureTask.RunnableAdapter<>(task, null);
	}

	static class DefaultThreadFactory implements TThreadFactory {

		@Override
		public Thread newThread(Runnable r) {
			return new Thread(r);
		}

	}

	/**
	 * Runs tasks in order on cooperative threads, at most {@code max} at once. They used to run inside execute(), which
	 * turned "try again later" into endless recursion (B-008).
	 */
	static class QueueExecutorService extends TAbstractExecutorService {

		private final int max;
		private final TThreadFactory factory;
		private final java.util.ArrayDeque<Runnable> tasks = new java.util.ArrayDeque<>();
		private int threads;
		private boolean shutdown;

		QueueExecutorService(int max, TThreadFactory factory) {
			this.max = max;
			this.factory = factory;
		}

		@Override
		public void execute(Runnable command) {
			if (command == null) {
				throw new NullPointerException();
			}
			synchronized (this.tasks) {
				if (this.shutdown) {
					throw new TRejectedExecutionException("The executor is shut down");
				}
				this.tasks.addLast(command);
				if (this.threads >= this.max) {
					return;
				}
				++this.threads;
			}
			Thread t = this.factory != null ? this.factory.newThread(this::drain) : new Thread(this::drain);
			t.start();
		}

		private void drain() {
			while (true) {
				Runnable task;
				synchronized (this.tasks) {
					task = this.tasks.pollFirst();
					if (task == null) {
						--this.threads;
						this.tasks.notifyAll();
						return;
					}
				}
				try {
					task.run();
				} catch (Throwable t) {
					System.err.println("Uncaught error in a background task");
					t.printStackTrace();
				}
			}
		}

		@Override
		public void shutdown() {
			synchronized (this.tasks) {
				this.shutdown = true;
				this.tasks.notifyAll();
			}
		}

		@Override
		public List<Runnable> shutdownNow() {
			synchronized (this.tasks) {
				List<Runnable> left = new java.util.ArrayList<>(this.tasks);
				this.tasks.clear();
				this.shutdown();
				return left;
			}
		}

		@Override
		public boolean isShutdown() {
			return this.shutdown;
		}

		@Override
		public boolean isTerminated() {
			synchronized (this.tasks) {
				return this.shutdown && this.threads == 0;
			}
		}

		@Override
		public boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
			long end = System.currentTimeMillis() + unit.toMillis(timeout);
			synchronized (this.tasks) {
				while (!this.isTerminated()) {
					long left = end - System.currentTimeMillis();
					if (left <= 0L) {
						return false;
					}
					this.tasks.wait(left);
				}
				return true;
			}
		}

	}

}
