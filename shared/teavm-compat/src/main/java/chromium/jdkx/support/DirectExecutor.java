package chromium.jdkx.support;

import java.util.concurrent.Executor;

/** Chromium Client: runs a task right away on the game thread (or on the executor it was given). */
public final class DirectExecutor implements Executor {
	private final Executor next;
	public DirectExecutor(Executor next) { this.next = next; }
	@Override public void execute(Runnable r) { if (next != null) next.execute(r); else r.run(); }
}
