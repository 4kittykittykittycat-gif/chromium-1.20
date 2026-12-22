package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class ClassExtras {
	public Class<?> getComponentType() { return null; }
	public String getName() { return null; }
	public Class<?> componentType() { return getComponentType(); }
	/** Type.getTypeName(): "byte[]" for arrays, the class name otherwise. */
	public String getTypeName() {
		Class<?> c = (Class<?>) (Object) this;
		if (!c.isArray()) return c.getName();
		int dims = 0;
		while (c.isArray()) { dims++; c = c.getComponentType(); }
		StringBuilder b = new StringBuilder(c.getName());
		for (int i = 0; i < dims; i++) b.append("[]");
		return b.toString();
	}
	public Class<?> arrayType() { return java.lang.reflect.Array.newInstance((Class<?>) (Object) this, 0).getClass(); }
	public String getPackageName() {
		Class<?> c = (Class<?>) (Object) this;
		while (c.isArray()) c = c.getComponentType();
		if (c.isPrimitive()) return "java.lang";
		String n = c.getName();
		int i = n.lastIndexOf('.');
		return i < 0 ? "" : n.substring(0, i);
	}
	public java.security.ProtectionDomain getProtectionDomain() { return new java.security.ProtectionDomain(null, null); }
	public Class<?> getSuperclass() { return null; }
	/** A record extends java.lang.Record (javac makes sure of that). */
	public boolean isRecord() {
		Class<?> c = (Class<?>) (Object) this;
		return c.getSuperclass() == java.lang.Record.class && java.lang.reflect.Modifier.isFinal(c.getModifiers());
	}
	/** The record's components: its instance fields in order, each with the accessor method of the same name. */
	public java.lang.reflect.RecordComponent[] getRecordComponents() {
		Class<?> c = (Class<?>) (Object) this;
		if (!isRecord()) return null;
		java.lang.reflect.Field[] fields = c.getDeclaredFields();
		java.util.List<java.lang.reflect.RecordComponent> out = new java.util.ArrayList<>();
		for (java.lang.reflect.Field f : fields) {
			if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
			java.lang.reflect.Method acc = null;
			try { acc = c.getDeclaredMethod(f.getName()); } catch (Throwable ignored) { }
			out.add((java.lang.reflect.RecordComponent) (Object) new net.lax1dude.eaglercraft.v1_8.teavmcompat.java.lang.reflect.TRecordComponent(c, f.getName(), f.getType(), acc));
		}
		return out.toArray(new java.lang.reflect.RecordComponent[0]);
	}
	public boolean isSealed() { return false; }
	public Class<?>[] getPermittedSubclasses() { return null; }
	public boolean isHidden() { return false; }
	public Class<?> getNestHost() { return (Class<?>) (Object) this; }
}
