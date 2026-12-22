package net.minecraft.client.sounds;

import net.minecraft.util.thread.BlockableEventLoop;

/**
 * The game gives sound its own thread and waits for it when a sound starts. On one real thread that wait can never
 * end, so sound work runs right away instead.
 */
public class SoundEngineExecutor extends BlockableEventLoop<Runnable> {
	private final Thread thread = Thread.currentThread();
	private volatile boolean shutdown;

	public SoundEngineExecutor() {
		super("Sound executor");
	}

	@Override
	protected Runnable wrapRunnable(Runnable task) {
		return task;
	}

	@Override
	protected boolean shouldRun(Runnable task) {
		return !this.shutdown;
	}

	@Override
	protected boolean scheduleExecutables() {
		return false;
	}

	@Override
	protected Thread getRunningThread() {
		return this.thread;
	}

	public void flush() {
		this.shutdown = true;
		this.dropAllTasks();
		this.shutdown = false;
	}
}
