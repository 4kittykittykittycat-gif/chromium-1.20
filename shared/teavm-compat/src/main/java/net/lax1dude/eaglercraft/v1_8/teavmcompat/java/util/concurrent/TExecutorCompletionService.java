package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Finished tasks come back in the order they finish. */
public class TExecutorCompletionService<V> implements TCompletionService<V> {
	private final Executor executor;
	private final BlockingQueue<Future<V>> done;

	public TExecutorCompletionService(Executor executor) { this(executor, new LinkedBlockingQueue<>()); }

	public TExecutorCompletionService(Executor executor, BlockingQueue<Future<V>> queue) {
		if (executor == null || queue == null) throw new NullPointerException();
		this.executor = executor;
		this.done = queue;
	}

	private final class Task extends FutureTask<V> {
		Task(Callable<V> c) { super(c); }
		Task(Runnable r, V v) { super(r, v); }
		@Override protected void done() { TExecutorCompletionService.this.done.add(this); }
	}

	@Override public Future<V> submit(Callable<V> task) { Task t = new Task(task); executor.execute(t); return t; }
	@Override public Future<V> submit(Runnable task, V result) { Task t = new Task(task, result); executor.execute(t); return t; }
	@Override public Future<V> take() throws InterruptedException { return done.take(); }
	@Override public Future<V> poll() { return done.poll(); }
	@Override public Future<V> poll(long timeout, TimeUnit unit) throws InterruptedException { return done.poll(timeout, unit); }
}
