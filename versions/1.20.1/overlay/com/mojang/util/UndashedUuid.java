package com.mojang.util;

import java.util.UUID;

/** Newer login libraries have a class with this name. */
public final class UndashedUuid {
	private UndashedUuid() {
	}

	public static UUID fromString(String text) {
		if (text.length() != 32) {
			throw new IllegalArgumentException("Not an account id");
		}
		return new UUID(Long.parseUnsignedLong(text.substring(0, 16), 16), Long.parseUnsignedLong(text.substring(16), 16));
	}

	public static String toString(UUID id) {
		return String.format("%016x%016x", id.getMostSignificantBits(), id.getLeastSignificantBits());
	}
}
