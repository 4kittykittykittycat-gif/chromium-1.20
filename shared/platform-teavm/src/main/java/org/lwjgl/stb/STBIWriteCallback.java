package org.lwjgl.stb;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;

/** Callbacks are found by a made up address, since the browser has no function pointers. */
public abstract class STBIWriteCallback implements STBIWriteCallbackI, Pointer, AutoCloseable {

	private static final Map<Long, STBIWriteCallback> LIVE = new HashMap<>();
	private static long next = 1L;

	private final long id;

	protected STBIWriteCallback() {
		synchronized (LIVE) {
			this.id = next++;
			LIVE.put(this.id, this);
		}
	}

	static STBIWriteCallback find(long address) {
		synchronized (LIVE) {
			return LIVE.get(address);
		}
	}

	public static ByteBuffer getData(long data, int size) {
		return MemoryUtil.memByteBuffer(data, size);
	}

	@Override
	public long address() {
		return this.id;
	}

	public void free() {
		synchronized (LIVE) {
			LIVE.remove(this.id);
		}
	}

	@Override
	public void close() {
		this.free();
	}
}
