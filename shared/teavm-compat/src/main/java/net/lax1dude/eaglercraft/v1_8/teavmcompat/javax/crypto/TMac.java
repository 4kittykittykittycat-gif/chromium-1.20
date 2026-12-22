package net.lax1dude.eaglercraft.v1_8.teavmcompat.javax.crypto;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.security.Key;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** HMAC (RFC 2104) over the browser build's SHA-1 and SHA-256: HmacSHA1, HmacSHA256. */
public class TMac implements Cloneable {
	private final String algorithm;
	private final String digestName;
	private final int blockSize;
	private MessageDigest inner, outer;
	private byte[] key;

	private TMac(String algorithm, String digestName) {
		this.algorithm = algorithm;
		this.digestName = digestName;
		this.blockSize = 64;
	}

	public static TMac getInstance(String algorithm) throws NoSuchAlgorithmException {
		String a = algorithm.toUpperCase().replace("-", "");
		if (a.equals("HMACSHA256")) return new TMac(algorithm, "SHA-256");
		if (a.equals("HMACSHA1")) return new TMac(algorithm, "SHA-1");
		throw new NoSuchAlgorithmException(algorithm + " isn't available in the browser");
	}

	public static TMac getInstance(String algorithm, String provider) throws NoSuchAlgorithmException { return getInstance(algorithm); }
	public final String getAlgorithm() { return algorithm; }

	public final int getMacLength() {
		return digestName.equals("SHA-256") ? 32 : 20;
	}

	public final void init(Key k) throws java.security.InvalidKeyException {
		if (k == null || k.getEncoded() == null) throw new java.security.InvalidKeyException("no key");
		initRaw(k.getEncoded());
	}

	public final void init(Key k, java.security.spec.AlgorithmParameterSpec params) throws java.security.InvalidKeyException { init(k); }

	/** For PBKDF2: the password bytes as the key. */
	void initRaw(byte[] raw) {
		try {
			if (raw.length > blockSize) raw = MessageDigest.getInstance(digestName).digest(raw);
			key = new byte[blockSize];
			System.arraycopy(raw, 0, key, 0, raw.length);
			inner = MessageDigest.getInstance(digestName);
			outer = MessageDigest.getInstance(digestName);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
		reset();
	}

	public final void reset() {
		if (key == null) return;
		inner.reset();
		byte[] ipad = new byte[blockSize];
		for (int i = 0; i < blockSize; i++) ipad[i] = (byte) (key[i] ^ 0x36);
		inner.update(ipad);
	}

	private void need() { if (key == null) throw new IllegalStateException("MAC not initialized"); }
	public final void update(byte b) { need(); inner.update(b); }
	public final void update(byte[] b) { need(); inner.update(b); }
	public final void update(byte[] b, int off, int len) { need(); inner.update(b, off, len); }
	public final void update(java.nio.ByteBuffer b) { need(); inner.update(b); }

	public final byte[] doFinal() {
		need();
		byte[] h = inner.digest();
		outer.reset();
		byte[] opad = new byte[blockSize];
		for (int i = 0; i < blockSize; i++) opad[i] = (byte) (key[i] ^ 0x5c);
		outer.update(opad);
		outer.update(h);
		byte[] r = outer.digest();
		reset();
		return r;
	}

	public final byte[] doFinal(byte[] b) { update(b); return doFinal(); }

	public final void doFinal(byte[] out, int off) {
		byte[] r = doFinal();
		System.arraycopy(r, 0, out, off, r.length);
	}

	@Override
	public Object clone() throws CloneNotSupportedException { throw new CloneNotSupportedException(); }
}
