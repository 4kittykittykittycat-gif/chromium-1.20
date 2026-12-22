package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.beans;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Finds a class's bean properties from its public getX/isX/setX methods. */
public class TIntrospector {
	public static final int USE_ALL_BEANINFO = 1, IGNORE_IMMEDIATE_BEANINFO = 2, IGNORE_ALL_BEANINFO = 3;

	private TIntrospector() { }

	public static TBeanInfo getBeanInfo(Class<?> bean) throws TIntrospectionException { return getBeanInfo(bean, null); }
	public static TBeanInfo getBeanInfo(Class<?> bean, int flags) throws TIntrospectionException { return getBeanInfo(bean, null); }

	public static TBeanInfo getBeanInfo(Class<?> bean, Class<?> stop) throws TIntrospectionException {
		Map<String, Method[]> props = new TreeMap<>();
		List<TMethodDescriptor> methods = new ArrayList<>();
		Method[] all;
		try {
			all = bean.getMethods();
		} catch (Throwable t) {
			all = new Method[0];
		}
		for (Method m : all) {
			if (Modifier.isStatic(m.getModifiers())) continue;
			if (stop != null && m.getDeclaringClass().isAssignableFrom(stop)) continue;
			methods.add(new TMethodDescriptor(m));
			String n = m.getName();
			int args = m.getParameterTypes().length;
			if (args == 0 && n.startsWith("get") && n.length() > 3 && m.getReturnType() != void.class) slot(props, decapitalize(n.substring(3)))[0] = m;
			else if (args == 0 && n.startsWith("is") && n.length() > 2 && m.getReturnType() == boolean.class) slot(props, decapitalize(n.substring(2)))[0] = m;
			else if (args == 1 && n.startsWith("set") && n.length() > 3 && m.getReturnType() == void.class) slot(props, decapitalize(n.substring(3)))[1] = m;
		}
		List<TPropertyDescriptor> pds = new ArrayList<>();
		for (Map.Entry<String, Method[]> e : props.entrySet()) pds.add(new TPropertyDescriptor(e.getKey(), e.getValue()[0], e.getValue()[1]));
		TPropertyDescriptor[] p = pds.toArray(new TPropertyDescriptor[0]);
		TMethodDescriptor[] md = methods.toArray(new TMethodDescriptor[0]);
		TBeanDescriptor bd = new TBeanDescriptor(bean);
		return new TBeanInfo() {
			public TPropertyDescriptor[] getPropertyDescriptors() { return p.clone(); }
			public TMethodDescriptor[] getMethodDescriptors() { return md.clone(); }
			public TBeanDescriptor getBeanDescriptor() { return bd; }
		};
	}

	private static Method[] slot(Map<String, Method[]> m, String k) { return m.computeIfAbsent(k, x -> new Method[2]); }

	public static String decapitalize(String s) {
		if (s == null || s.isEmpty()) return s;
		if (s.length() > 1 && Character.isUpperCase(s.charAt(1)) && Character.isUpperCase(s.charAt(0))) return s;
		return Character.toLowerCase(s.charAt(0)) + s.substring(1);
	}

	static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

	public static void flushCaches() { }
	public static void flushFromCaches(Class<?> c) { }
}
