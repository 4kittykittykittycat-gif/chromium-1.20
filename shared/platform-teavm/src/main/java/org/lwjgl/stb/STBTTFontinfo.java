package org.lwjgl.stb;

import java.util.HashMap;
import java.util.Map;

public class STBTTFontinfo implements AutoCloseable {
	private static final Map<Long, STBTTFontinfo> OPEN = new HashMap<>();
	private static long last;
	private final long address = ++last;
	TrueTypeFont font;

	public static STBTTFontinfo malloc() {
		STBTTFontinfo info = new STBTTFontinfo();
		OPEN.put(info.address, info);
		return info;
	}

	/** For 1.15.1 and older. */
	public static STBTTFontinfo create() {
		return malloc();
	}

	static STBTTFontinfo at(long address) {
		return OPEN.get(address);
	}

	public long address() {
		return this.address;
	}

	public void free() {
		OPEN.remove(this.address);
		this.font = null;
	}

	@Override
	public void close() {
		this.free();
	}
}
