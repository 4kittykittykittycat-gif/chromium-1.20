package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.lang.invoke;

/**
 * java.lang.invoke.VarHandle — link-only stub. Reached from netty/guava
 * capability probes that are runtime-guarded; no instance is ever produced
 * (MethodHandles.Lookup factories all throw). Missing polymorphic accessor
 * descriptors surface as compile errors and are added to the
 * JdkMethodInjector synthetic-thrower list.
 */
public abstract class TVarHandle {

	TVarHandle() {
	}

	public static void fullFence() {
	}

	public static void acquireFence() {
	}

	public static void releaseFence() {
	}

	public static void loadLoadFence() {
	}

	public static void storeStoreFence() {
	}

	// netty 4.2's VarHandleReferenceCountUpdater (Minecraft 1.21.11). It is only chosen where PlatformDependent.hasVarHandle()
	// is true, and here it isn't. The descriptors must be exactly the ones it calls.
	private static UnsupportedOperationException none() {
		return new UnsupportedOperationException("VarHandle");
	}

	public void set(io.netty.util.ReferenceCounted o, int v) {
		throw none();
	}

	public int get(io.netty.util.ReferenceCounted o) {
		throw none();
	}

	public boolean compareAndSet(io.netty.util.ReferenceCounted o, int a, int b) {
		throw none();
	}

	public int getAcquire(io.netty.util.ReferenceCounted o) {
		throw none();
	}

	public void setRelease(io.netty.util.ReferenceCounted o, int v) {
		throw none();
	}

	public int getAndAdd(io.netty.util.ReferenceCounted o, int v) {
		throw none();
	}

}
