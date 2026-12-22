package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.lang.reflect;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
public class TUndeclaredThrowableException extends RuntimeException {
	private final Throwable undeclared;
	public TUndeclaredThrowableException(Throwable t) { super(t); undeclared = t; }
	public TUndeclaredThrowableException(Throwable t, String s) { super(s, t); undeclared = t; }
	public Throwable getUndeclaredThrowable() { return undeclared; }
}
