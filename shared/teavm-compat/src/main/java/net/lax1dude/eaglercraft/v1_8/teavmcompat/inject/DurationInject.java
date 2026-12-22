package net.lax1dude.eaglercraft.v1_8.teavmcompat.inject;

/** java.time.Duration.toSeconds(), which TeaVM leaves out. */
public final class DurationInject {
	/** placeholder: the target already has it (never copied) */
	public long getSeconds() {
		return 0L;
	}

	public long toSeconds() {
		return getSeconds();
	}
}
