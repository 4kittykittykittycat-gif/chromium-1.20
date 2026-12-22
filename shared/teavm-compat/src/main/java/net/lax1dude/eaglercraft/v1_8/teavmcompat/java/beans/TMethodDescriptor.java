package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.beans;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.lang.reflect.Method;

public class TMethodDescriptor extends TFeatureDescriptor {
	private final Method method;
	public TMethodDescriptor(Method m) { method = m; setName(m.getName()); }
	public Method getMethod() { return method; }
}
