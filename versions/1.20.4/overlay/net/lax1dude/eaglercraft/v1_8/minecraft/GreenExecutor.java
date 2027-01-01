package net.lax1dude.eaglercraft.v1_8.minecraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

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
	/** How long tasks may run before the page gets a turn. Shorter while playing (EaglercraftOnline.frame). */
	public static volatile int sliceMillis = 12;

	private final String name;
	private final int maxThreads;
	private final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
	private int threads;
	private static int busy;
	private static int round;
	private static int workedIn = -1;
	private int counter;
	private static int done;
	/** All tasks that ever ended: whoever waits can see whether anything still moves. */
	public static volatile int ended;
	private static long worked;
	private static long rested;
	private static int turns;

	/** What happened since the last time somebody asked. */
	public static String times() {
		String s = done + " tasks in " + worked + " ms, " + turns + " turns, rested " + rested + " times, busy " + busy + "; "
			+ net.lax1dude.eaglercraft.v1_8.internal.vfs2.StorageTimes.take();
		done = turns = 0;
		worked = rested = 0L;
		return s;
	}
	private boolean shutdown;

	public GreenExecutor(String name, int maxThreads) {
		this.name = name;
		this.maxThreads = maxThreads;
	}

	/** Somebody waits for a task of ours or for news: lets the others work, or rests a little when nobody has any work. */
	public static void waitForTasks(BooleanSupplier news) {
		if (busy == 0) {
			rested++;
			LockSupport.parkNanos(1000000L);
			return;
		}
		long until = EagRuntime.steadyTimeMillis() + 2L;
		do {
			turn();
			round++;
			turns++;
		} while (busy > 0 && !news.getAsBoolean() && EagRuntime.steadyTimeMillis() < until);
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

	/** Lets everybody else go first: other threads, and what the browser has for us, like files. (Thread.yield does nothing here.) */
	/** Once per tick: a world that is always late never waits for anything, and then nobody read what the player typed and clicked. */
	public static void letOthers() {
		turn();
		round++;
		turns++;
	}

	private static void turn() {
		try {
			Thread.sleep(0L);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Only one of our threads works between two turns of the thread that waits, or a world's tick waits for all of them. */
	private static void takeTurn() {
		for (int i = 0; i < 3 && workedIn == round; i++) {
			turn();
		}
		workedIn = round;
	}

	private void drain() {
		takeTurn();
		long until = EagRuntime.steadyTimeMillis() + sliceMillis;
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
			long from = EagRuntime.steadyTimeMillis();
			try {
				task.run();
			} catch (Throwable t) {
				LOGGER.error("Task failed on {}", this.name, t);
			}
			done++;
			ended++;
			worked += EagRuntime.steadyTimeMillis() - from; // with what it waited for
			if (EagRuntime.steadyTimeMillis() >= until) {
				turn();
				takeTurn();
				until = EagRuntime.steadyTimeMillis() + sliceMillis;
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
