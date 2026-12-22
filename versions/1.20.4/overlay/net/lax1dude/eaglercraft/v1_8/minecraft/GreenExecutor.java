package net.lax1dude.eaglercraft.v1_8.minecraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stand-in for the game's thread pools. A browser page has one real thread, and the game's background work
 * would block it. Tasks run in order on a few cooperative threads that hand the page back every few
 * milliseconds, so frames keep coming. More than one, because a task may wait for another task.
 */
public final class GreenExecutor extends AbstractExecutorService {

	private static final Logger LOGGER = LoggerFactory.getLogger("GreenExecutor");
	/** How long all tasks together may run before the page gets a turn. Shorter while playing (EaglercraftOnline.frame). */
	public static volatile int sliceMillis = 12;
	private static long turnEnds;

	private final String name;
	private final int maxThreads;
	private final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
	private int threads;
	private static int busy;
	private int counter;
	private boolean shutdown;

	public GreenExecutor(String name, int maxThreads) {
		this.name = name;
		this.maxThreads = maxThreads;
	}

	/** Somebody who waits for a task: lets the others go on, or rests a little when there is nothing to wait for. */
	public static void waitForTasks() {
		if (busy > 0) {
			Thread.yield();
		} else {
			LockSupport.parkNanos(1000000L);
		}
	}

	@Override
	public void execute(Runnable task) {
		if (task == null) {
			throw new NullPointerException("task");
		}
		synchronized (this.tasks) {
			this.tasks.addLast(task);
			if (this.threads >= this.maxThreads) {
				return;
			}
			this.threads++;
			busy++;
			this.counter++;
		}
		Thread t = new Thread(this::drain, this.name + "-" + this.counter);
		t.setDaemon(true);
		t.start();
	}

	private void drain() {
		while (true) {
			Runnable task;
			synchronized (this.tasks) {
				task = this.tasks.pollFirst();
				if (task == null) {
					this.threads--;
					busy--;
					this.tasks.notifyAll();
					return;
				}
			}
			try {
				task.run();
			} catch (Throwable t) {
				LOGGER.error("Task failed on {}", this.name, t);
			}
			if (EagRuntime.steadyTimeMillis() >= turnEnds) {
				Thread.yield();
				long now = EagRuntime.steadyTimeMillis();
				if (now >= turnEnds) {
					turnEnds = now + sliceMillis;
				}
			}
		}
	}

	@Override
	public void shutdown() {
		this.shutdown = true;
	}

	@Override
	public List<Runnable> shutdownNow() {
		this.shutdown = true;
		synchronized (this.tasks) {
			List<Runnable> left = new ArrayList<>(this.tasks);
			this.tasks.clear();
			return left;
		}
	}

	@Override
	public boolean isShutdown() {
		return this.shutdown;
	}

	@Override
	public boolean isTerminated() {
		return this.shutdown && this.threads == 0;
	}

	@Override
	public boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
		long end = EagRuntime.steadyTimeMillis() + unit.toMillis(timeout);
		synchronized (this.tasks) {
			while (this.threads > 0) {
				long left = end - EagRuntime.steadyTimeMillis();
				if (left <= 0L) {
					return false;
				}
				this.tasks.wait(left);
			}
		}
		return true;
	}
}
