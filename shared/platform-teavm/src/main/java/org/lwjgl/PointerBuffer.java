package org.lwjgl;

/**
 * Eagler 26.2 Phase 3.3b LWJGL linkage stub (web build only; desktop never sees
 * this module). Minimal pointer array used by Window.checkGlfwError,
 * MonitorManager, freetype init, and as a RenderPassBackend signature type.
 */
public class PointerBuffer {

	private final long[] values;
	private int position;
	private int limit;

	public PointerBuffer(final int capacity) {
		this.values = new long[capacity];
		this.limit = capacity;
	}

	public long get() {
		return this.values[this.position++];
	}

	public long get(final int index) {
		return this.values[index];
	}

	public PointerBuffer put(final int index, final long value) {
		this.values[index] = value;
		return this;
	}

	public PointerBuffer put(final long value) {
		this.values[this.position++] = value;
		return this;
	}

	public int limit() {
		return this.limit;
	}

	public PointerBuffer position(final int position) {
		this.position = position;
		return this;
	}

	public int position() {
		return this.position;
	}

	public int remaining() {
		return this.limit - this.position;
	}

	/** Stores the address of a buffer, as LWJGL does. */
	public PointerBuffer put(final java.nio.ByteBuffer buffer) {
		return this.put(org.lwjgl.system.MemoryUtil.memAddress(buffer));
	}

	/** The values as memory, for calls that take a pointer to pointers. Lives as long as this object is used. */
	public long address0() {
		long a = org.lwjgl.system.MemoryUtil.nmemAlloc(Math.max(8L, this.values.length * 8L));
		for (int i = 0; i < this.values.length; ++i) {
			org.lwjgl.system.MemoryUtil.memPutLong(a + i * 8L, this.values[i]);
		}
		return a;
	}
}
