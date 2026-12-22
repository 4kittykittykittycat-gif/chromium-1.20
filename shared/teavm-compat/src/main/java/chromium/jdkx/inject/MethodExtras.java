package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class MethodExtras {
	public Class<?>[] getParameterTypes() { return null; }
	public Class<?> getReturnType() { return null; }
	public int getModifiers() { return 0; }
	public Class<?> getDeclaringClass() { return null; }
	public int getParameterCount() { return getParameterTypes().length; }
	public java.lang.reflect.Parameter[] getParameters() {
		Class<?>[] t = getParameterTypes();
		java.lang.reflect.Parameter[] p = new java.lang.reflect.Parameter[t.length];
		for (int i = 0; i < t.length; i++) p[i] = (java.lang.reflect.Parameter) (Object) new net.lax1dude.eaglercraft.v1_8.teavmcompat.java.lang.reflect.TParameter("arg".concat(String.valueOf(i)), 0, t[i]);
		return p;
	}
	/** The browser keeps no generic type details: the plain types are the answer. */
	public java.lang.reflect.Type getGenericReturnType() { return getReturnType(); }
	public java.lang.reflect.Type[] getGenericParameterTypes() { return getParameterTypes(); }
	public java.lang.reflect.Type[] getGenericExceptionTypes() { return new java.lang.reflect.Type[0]; }
	public java.lang.reflect.TypeVariable<?>[] getTypeParameters() { return new java.lang.reflect.TypeVariable<?>[0]; }
	public boolean isDefault() {
		int m = getModifiers();
		return getDeclaringClass().isInterface() && !java.lang.reflect.Modifier.isStatic(m) && !java.lang.reflect.Modifier.isAbstract(m);
	}
	public boolean isVarArgs() { return (getModifiers() & 0x80) != 0; }
}
