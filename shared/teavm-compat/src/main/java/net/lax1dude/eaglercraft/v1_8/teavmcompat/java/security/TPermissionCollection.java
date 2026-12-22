package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.security;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.security.Permission;

public abstract class TPermissionCollection {
	public abstract void add(Permission p);
	public abstract boolean implies(Permission p);
	public boolean isReadOnly() { return true; }
	public void setReadOnly() { }
}
