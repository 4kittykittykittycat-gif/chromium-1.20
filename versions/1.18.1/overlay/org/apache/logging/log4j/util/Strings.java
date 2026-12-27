package org.apache.logging.log4j.util;

/** Ours, see Logger. */
public final class Strings {
	private Strings() {
	}

	public static boolean isEmpty(CharSequence s) {
		return s == null || s.length() == 0;
	}
}
