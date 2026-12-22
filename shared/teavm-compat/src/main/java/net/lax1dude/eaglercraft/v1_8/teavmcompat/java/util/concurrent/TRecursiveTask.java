package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.concurrent;

/** Chromium Client: java.util.concurrent.RecursiveTask (see TForkJoinTask). */
public abstract class TRecursiveTask<V> extends TForkJoinTask<V> {

	private V result;

	protected abstract V compute();

	@Override
	public final V getRawResult() {
		return this.result;
	}

	@Override
	protected final void setRawResult(final V value) {
		this.result = value;
	}

	@Override
	protected final boolean exec() {
		this.result = compute();
		return true;
	}
}
