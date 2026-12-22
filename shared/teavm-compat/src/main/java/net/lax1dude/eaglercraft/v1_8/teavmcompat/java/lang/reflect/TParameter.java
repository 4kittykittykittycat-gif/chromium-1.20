package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.lang.reflect;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Type;

/** A method parameter. The browser keeps no parameter names, so they are arg0, arg1, ... like javac without -parameters. */
public final class TParameter implements AnnotatedElement {
	private final String name;
	private final int modifiers;
	private final Class<?> type;

	public TParameter(String name, int modifiers, Class<?> type) {
		this.name = name;
		this.modifiers = modifiers;
		this.type = type;
	}

	public String getName() { return name; }
	public int getModifiers() { return modifiers; }
	public Class<?> getType() { return type; }
	public Type getParameterizedType() { return type; }
	public boolean isNamePresent() { return false; }
	public boolean isImplicit() { return false; }
	public boolean isSynthetic() { return false; }
	public boolean isVarArgs() { return false; }
	@Override public <T extends Annotation> T getAnnotation(Class<T> c) { return null; }
	@Override public Annotation[] getAnnotations() { return new Annotation[0]; }
	@Override public Annotation[] getDeclaredAnnotations() { return new Annotation[0]; }
	@Override @SuppressWarnings("unchecked") public <T extends Annotation> T[] getAnnotationsByType(Class<T> c) { return (T[]) java.lang.reflect.Array.newInstance(c, 0); }
	@Override public <T extends Annotation> T getDeclaredAnnotation(Class<T> c) { return null; }
	@Override @SuppressWarnings("unchecked") public <T extends Annotation> T[] getDeclaredAnnotationsByType(Class<T> c) { return (T[]) java.lang.reflect.Array.newInstance(c, 0); }
	@Override public boolean isAnnotationPresent(Class<? extends Annotation> c) { return false; }
	@Override public String toString() { return type.getName() + " " + name; }
}
