package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.beans;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
public class TBeanDescriptor extends TFeatureDescriptor {
	private final Class<?> bean;
	public TBeanDescriptor(Class<?> bean) { this.bean = bean; setName(bean.getSimpleName()); }
	public Class<?> getBeanClass() { return bean; }
	public Class<?> getCustomizerClass() { return null; }
}
