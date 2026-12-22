package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

import java.util.AbstractQueue;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.PriorityQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

public class TPriorityBlockingQueue<E> extends AbstractQueue<E> implements BlockingQueue<E> {

	private final PriorityQueue<E> queue;

	public TPriorityBlockingQueue() {
		this.queue = new PriorityQueue<>();
	}

	public TPriorityBlockingQueue(int capacity) {
		this.queue = new PriorityQueue<>(Math.max(1, capacity));
	}

	public TPriorityBlockingQueue(int capacity, Comparator<? super E> comparator) {
		this.queue = new PriorityQueue<>(Math.max(1, capacity), comparator);
	}

	public TPriorityBlockingQueue(Collection<? extends E> from) {
		this.queue = new PriorityQueue<>(from);
	}

	@Override
	public synchronized boolean offer(E e) {
		this.queue.add(e);
		this.notify();
		return true;
	}

	@Override
	public void put(E e) {
		this.offer(e);
	}

	@Override
	public boolean offer(E e, long timeout, TimeUnit unit) {
		return this.offer(e);
	}

	@Override
	public synchronized E take() throws InterruptedException {
		E e;
		while ((e = this.queue.poll()) == null) {
			this.wait();
		}
		return e;
	}

	@Override
	public synchronized E poll(long timeout, TimeUnit unit) throws InterruptedException {
		long end = System.currentTimeMillis() + unit.toMillis(timeout);
		E e;
		while ((e = this.queue.poll()) == null) {
			long left = end - System.currentTimeMillis();
			if (left <= 0L) {
				return null;
			}
			this.wait(left);
		}
		return e;
	}

	@Override
	public synchronized E poll() {
		return this.queue.poll();
	}

	@Override
	public synchronized E peek() {
		return this.queue.peek();
	}

	@Override
	public synchronized int size() {
		return this.queue.size();
	}

	@Override
	public synchronized boolean remove(Object o) {
		return this.queue.remove(o);
	}

	@Override
	public synchronized void clear() {
		this.queue.clear();
	}

	@Override
	public int remainingCapacity() {
		return Integer.MAX_VALUE;
	}

	@Override
	public int drainTo(Collection<? super E> to) {
		return this.drainTo(to, Integer.MAX_VALUE);
	}

	@Override
	public synchronized int drainTo(Collection<? super E> to, int max) {
		int n = 0;
		while (n < max && !this.queue.isEmpty()) {
			to.add(this.queue.poll());
			n++;
		}
		return n;
	}

	@Override
	public synchronized Iterator<E> iterator() {
		return new java.util.ArrayList<>(this.queue).iterator();
	}
}
