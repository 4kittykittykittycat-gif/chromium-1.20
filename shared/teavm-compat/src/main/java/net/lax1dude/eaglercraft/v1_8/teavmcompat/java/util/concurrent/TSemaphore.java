package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

import java.util.concurrent.TimeUnit;
import net.lax1dude.eaglercraft.v1_8.teavmcompat.support.Waiting;

/**
 * java.util.concurrent.Semaphore — absent from teavm-classlib 0.13.
 * Functional single-thread implementation backed by an int permit counter.
 * Waiting lets the other cooperative threads run.
 */
public class TSemaphore {

	private int permits;

	public TSemaphore(int permits) {
		this.permits = permits;
	}

	public TSemaphore(int permits, boolean fair) {
		this.permits = permits;
	}

	public void acquire() throws InterruptedException {
		acquire(1);
	}

	public void acquire(int permitsToAcquire) throws InterruptedException {
		if (permitsToAcquire < 0) {
			throw new IllegalArgumentException();
		}
		for (int round = 0; permits < permitsToAcquire; round++) {
			Waiting.pause(round);
		}
		permits -= permitsToAcquire;
	}

	public void acquireUninterruptibly() {
		acquireUninterruptibly(1);
	}

	public void acquireUninterruptibly(int permitsToAcquire) {
		if (permitsToAcquire < 0) {
			throw new IllegalArgumentException();
		}
		for (int round = 0; permits < permitsToAcquire; round++) {
			Waiting.pauseQuietly(round);
		}
		permits -= permitsToAcquire;
	}

	public boolean tryAcquire() {
		return tryAcquire(1);
	}

	public boolean tryAcquire(int permitsToAcquire) {
		if (permitsToAcquire < 0) {
			throw new IllegalArgumentException();
		}
		if (permits >= permitsToAcquire) {
			permits -= permitsToAcquire;
			return true;
		}
		return false;
	}

	public boolean tryAcquire(long timeout, TimeUnit unit) throws InterruptedException {
		long end = System.currentTimeMillis() + unit.toMillis(timeout);
		for (int round = 0; !tryAcquire(1); round++) {
			if (System.currentTimeMillis() >= end) {
				return false;
			}
			Waiting.pause(round);
		}
		return true;
	}

	public void release() {
		release(1);
	}

	public void release(int permitsToRelease) {
		if (permitsToRelease < 0) {
			throw new IllegalArgumentException();
		}
		permits += permitsToRelease;
	}

	public int availablePermits() {
		return permits;
	}

	public int drainPermits() {
		int drained = permits;
		if (drained > 0) {
			permits = 0;
		}
		return drained;
	}

	@Override
	public String toString() {
		return super.toString() + "[Permits = " + permits + "]";
	}
}
