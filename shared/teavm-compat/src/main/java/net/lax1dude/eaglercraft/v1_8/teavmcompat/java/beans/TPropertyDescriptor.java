package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.beans;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.lang.reflect.Method;

/** A bean property found through its getX/isX and setX methods. */
public class TPropertyDescriptor extends TFeatureDescriptor {
	private Method read, write;
	private Class<?> type;

	public TPropertyDescriptor(String name, Method read, Method write) throws TIntrospectionException {
		if (name == null || name.isEmpty()) throw new TIntrospectionException("bad property name");
		setName(name);
		this.read = read;
		this.write = write;
		this.type = read != null ? read.getReturnType() : write != null ? write.getParameterTypes()[0] : null;
	}

	public TPropertyDescriptor(String name, Class<?> bean) throws TIntrospectionException {
		this(name, find(bean, (bool(bean, name) ? "is" : "get") + TIntrospector.cap(name), 0), find(bean, "set" + TIntrospector.cap(name), 1));
	}

	public TPropertyDescriptor(String name, Class<?> bean, String readName, String writeName) throws TIntrospectionException {
		this(name, readName == null ? null : find(bean, readName, 0), writeName == null ? null : find(bean, writeName, 1));
	}

	private static boolean bool(Class<?> bean, String name) {
		Method m = find(bean, "is" + TIntrospector.cap(name), 0);
		return m != null && m.getReturnType() == boolean.class;
	}

	static Method find(Class<?> bean, String name, int args) {
		try {
			for (Method m : bean.getMethods()) if (m.getName().equals(name) && m.getParameterTypes().length == args) return m;
		} catch (Throwable ignored) {
		}
		return null;
	}

	public synchronized Class<?> getPropertyType() { return type; }
	public synchronized Method getReadMethod() { return read; }
	public synchronized void setReadMethod(Method m) { read = m; if (m != null) type = m.getReturnType(); }
	public synchronized Method getWriteMethod() { return write; }
	public synchronized void setWriteMethod(Method m) { write = m; if (type == null && m != null) type = m.getParameterTypes()[0]; }
	public boolean isBound() { return false; }
	public boolean isConstrained() { return false; }
}
