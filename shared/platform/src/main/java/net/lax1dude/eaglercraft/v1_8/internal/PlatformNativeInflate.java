package net.lax1dude.eaglercraft.v1_8.internal;

/** Chromium: desktop stub of the web-only native inflater. Always unavailable. */
public final class PlatformNativeInflate {

	private PlatformNativeInflate() {
	}

	public static boolean available() {
		return false;
	}

	public static int inflateZlib(byte[] in, int inLen, byte[] out, int outLen) {
		return -1;
	}

}
