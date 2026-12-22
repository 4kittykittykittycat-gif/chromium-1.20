package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

/** Chromium Client: java.util.concurrent.RecursiveAction (see TForkJoinTask). */
public abstract class TRecursiveAction extends TForkJoinTask<Void> {

	protected abstract void compute();

	@Override
	public final Void getRawResult() {
		return null;
	}

	@Override
	protected final void setRawResult(final Void mustBeNull) {
	}

	@Override
	protected final boolean exec() {
		compute();
		return true;
	}
}
