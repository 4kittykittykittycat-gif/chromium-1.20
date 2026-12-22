package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class ArrayExtras {
	private static IllegalArgumentException chromium$bad() { return new IllegalArgumentException("argument type mismatch"); }
	public static void setBoolean(Object a, int i, boolean v) { if (a instanceof boolean[]) ((boolean[]) a)[i] = v; else throw chromium$bad(); }
	public static void setByte(Object a, int i, byte v) {
		if (a instanceof byte[]) ((byte[]) a)[i] = v; else setShort(a, i, v);
	}
	public static void setShort(Object a, int i, short v) {
		if (a instanceof short[]) ((short[]) a)[i] = v; else setInt(a, i, v);
	}
	public static void setChar(Object a, int i, char v) {
		if (a instanceof char[]) ((char[]) a)[i] = v; else setInt(a, i, v);
	}
	public static void setInt(Object a, int i, int v) {
		if (a instanceof int[]) ((int[]) a)[i] = v; else setLong(a, i, v);
	}
	public static void setLong(Object a, int i, long v) {
		if (a instanceof long[]) ((long[]) a)[i] = v; else setFloat(a, i, v);
	}
	public static void setFloat(Object a, int i, float v) {
		if (a instanceof float[]) ((float[]) a)[i] = v; else setDouble(a, i, v);
	}
	public static void setDouble(Object a, int i, double v) {
		if (a instanceof double[]) ((double[]) a)[i] = v; else throw chromium$bad();
	}
}
