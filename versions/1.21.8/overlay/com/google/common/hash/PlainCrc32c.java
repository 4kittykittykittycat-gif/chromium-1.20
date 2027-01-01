package com.google.common.hash;

/**
 * Guava's CRC32C in plain Java. Hashing.crc32c() picks the one of the JDK through a method handle, which TeaVM doesn't have.
 * Since 1.21.5 every click in a container sends such checksums of the items (HashOps).
 */
public final class PlainCrc32c {

	public static final HashFunction INSTANCE = Crc32cHashFunction.CRC_32_C;

	private PlainCrc32c() {
	}
}
