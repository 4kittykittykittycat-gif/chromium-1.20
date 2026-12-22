package org.lwjgl.stb;

public class STBTTFontinfo implements AutoCloseable {
	public static STBTTFontinfo malloc() {
		return new STBTTFontinfo();
	}

	public long address() {
		return 0L;
	}

	public void free() {
	}

	@Override
	public void close() {
	}
}
