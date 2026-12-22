package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.security;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
public class TProtectionDomain {
	private final TCodeSource codesource;
	public TProtectionDomain(TCodeSource codesource, TPermissionCollection permissions) { this.codesource = codesource; }
	public final TCodeSource getCodeSource() { return codesource; }
	public final ClassLoader getClassLoader() { return null; }
}
