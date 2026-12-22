package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class MethodHandlesExtras {
	/** The browser has no module access checks: the lookup that asked is the answer. */
	public static java.lang.invoke.MethodHandles.Lookup privateLookupIn(Class<?> target, java.lang.invoke.MethodHandles.Lookup caller) { return caller; }

	/** Libraries in the game (Guava's hashing) try this first and fall back to plain array code when it fails. */
	public static java.lang.invoke.VarHandle byteArrayViewVarHandle(Class<?> viewArrayClass, java.nio.ByteOrder order) {
		throw new UnsupportedOperationException("byte array views aren't available in the browser");
	}

	public static java.lang.invoke.VarHandle byteBufferViewVarHandle(Class<?> viewArrayClass, java.nio.ByteOrder order) {
		throw new UnsupportedOperationException("byte buffer views aren't available in the browser");
	}
}
