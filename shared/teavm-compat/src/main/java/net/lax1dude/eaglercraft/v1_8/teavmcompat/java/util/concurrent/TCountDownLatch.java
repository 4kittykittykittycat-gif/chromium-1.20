package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

import java.util.concurrent.TimeUnit;
import net.lax1dude.eaglercraft.v1_8.teavmcompat.support.Waiting;

/**
 * java.util.concurrent.CountDownLatch for the single-threaded browser runtime.
 * Waiting lets the other cooperative threads run.
 */
public class TCountDownLatch {

	private long count;

	public TCountDownLatch(int count) {
		if (count < 0) {
			throw new IllegalArgumentException("count < 0");
		}
		this.count = count;
	}

	public void await() throws InterruptedException {
		for (int round = 0; count > 0; round++) {
			Waiting.pause(round);
		}
	}

	public boolean await(long timeout, TimeUnit unit) throws InterruptedException {
		long end = System.currentTimeMillis() + unit.toMillis(timeout);
		for (int round = 0; count > 0; round++) {
			if (System.currentTimeMillis() >= end) {
				return false;
			}
			Waiting.pause(round);
		}
		return true;
	}

	public void countDown() {
		if (count > 0) {
			--count;
		}
	}

	public long getCount() {
		return count;
	}

	@Override
	public String toString() {
		return super.toString() + "[Count = " + count + "]";
	}

}
