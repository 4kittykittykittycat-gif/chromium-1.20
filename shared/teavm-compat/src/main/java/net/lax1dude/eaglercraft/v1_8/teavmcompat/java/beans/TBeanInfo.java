package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.beans;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
public interface TBeanInfo {
	TPropertyDescriptor[] getPropertyDescriptors();
	TMethodDescriptor[] getMethodDescriptors();
	TBeanDescriptor getBeanDescriptor();
}
