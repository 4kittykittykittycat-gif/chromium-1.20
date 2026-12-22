package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * java.lang.reflect.Type.getTypeName(): teavm-compat only had a throwing stand-in. */
public final class TypeExtras {
	public String getTypeName() {
		Object self = this;
		if (!(self instanceof Class)) return self.toString();
		Class<?> c = (Class<?>) self;
		int dims = 0;
		while (c.isArray()) { dims++; c = c.getComponentType(); }
		StringBuilder b = new StringBuilder(c.getName());
		for (int i = 0; i < dims; i++) b.append("[]");
		return b.toString();
	}
}
