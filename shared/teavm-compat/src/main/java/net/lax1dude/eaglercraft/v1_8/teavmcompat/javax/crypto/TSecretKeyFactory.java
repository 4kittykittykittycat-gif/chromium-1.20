package net.lax1dude.eaglercraft.v1_8.teavmcompat.javax.crypto;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.security.NoSuchAlgorithmException;
import java.security.spec.KeySpec;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import net.lax1dude.eaglercraft.v1_8.teavmcompat.javax.crypto.spec.TPBEKeySpec;

/** PBKDF2WithHmacSHA1 / PBKDF2WithHmacSHA256 (RFC 8018). */
public class TSecretKeyFactory {
	private final String algorithm;
	private final String mac;

	private TSecretKeyFactory(String algorithm, String mac) { this.algorithm = algorithm; this.mac = mac; }

	public static TSecretKeyFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
		String a = algorithm.toUpperCase();
		if (a.equals("PBKDF2WITHHMACSHA256")) return new TSecretKeyFactory(algorithm, "HmacSHA256");
		if (a.equals("PBKDF2WITHHMACSHA1")) return new TSecretKeyFactory(algorithm, "HmacSHA1");
		throw new NoSuchAlgorithmException(algorithm + " isn't available in the browser");
	}

	public static TSecretKeyFactory getInstance(String algorithm, String provider) throws NoSuchAlgorithmException { return getInstance(algorithm); }
	public final String getAlgorithm() { return algorithm; }

	public final SecretKey generateSecret(KeySpec spec) throws java.security.spec.InvalidKeySpecException {
		if (!(spec instanceof TPBEKeySpec)) throw new java.security.spec.InvalidKeySpecException("only PBEKeySpec is supported");
		TPBEKeySpec p = (TPBEKeySpec) spec;
		if (p.getSalt() == null || p.getKeyLength() <= 0) throw new java.security.spec.InvalidKeySpecException("salt and key length are needed");
		char[] pw = p.getPassword();
		byte[] pwBytes = new String(pw).getBytes(java.nio.charset.StandardCharsets.UTF_8);
		try {
			TMac m = TMac.getInstance(mac);
			m.initRaw(pwBytes);
			int hLen = m.getMacLength(), dkLen = p.getKeyLength() / 8;
			byte[] out = new byte[dkLen];
			int blocks = (dkLen + hLen - 1) / hLen;
			for (int i = 1; i <= blocks; i++) {
				m.update(p.getSalt());
				m.update(new byte[] { (byte) (i >>> 24), (byte) (i >>> 16), (byte) (i >>> 8), (byte) i });
				byte[] u = m.doFinal(), t = u.clone();
				for (int c = 1; c < p.getIterationCount(); c++) {
					u = m.doFinal(u);
					for (int k = 0; k < t.length; k++) t[k] ^= u[k];
				}
				System.arraycopy(t, 0, out, (i - 1) * hLen, Math.min(hLen, dkLen - (i - 1) * hLen));
			}
			return new SecretKeySpec(out, algorithm);
		} catch (NoSuchAlgorithmException e) {
			throw new java.security.spec.InvalidKeySpecException(e);
		}
	}
}
