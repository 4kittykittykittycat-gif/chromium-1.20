package net.lax1dude.eaglercraft.v1_8.teavmcompat.javax.crypto.spec;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.security.spec.KeySpec;

public class TPBEKeySpec implements KeySpec {
	private char[] password;
	private final byte[] salt;
	private final int iterationCount, keyLength;

	public TPBEKeySpec(char[] password) { this(password, null, 0, 0); }
	public TPBEKeySpec(char[] password, byte[] salt, int iterationCount) { this(password, salt, iterationCount, 0); }

	public TPBEKeySpec(char[] password, byte[] salt, int iterationCount, int keyLength) {
		this.password = password == null ? new char[0] : password.clone();
		this.salt = salt == null ? null : salt.clone();
		this.iterationCount = iterationCount;
		this.keyLength = keyLength;
	}

	public final char[] getPassword() { if (password == null) throw new IllegalStateException("password has been cleared"); return password.clone(); }
	public final byte[] getSalt() { return salt == null ? null : salt.clone(); }
	public final int getIterationCount() { return iterationCount; }
	public final int getKeyLength() { return keyLength; }
	public final void clearPassword() { if (password != null) java.util.Arrays.fill(password, ' '); password = null; }
}
