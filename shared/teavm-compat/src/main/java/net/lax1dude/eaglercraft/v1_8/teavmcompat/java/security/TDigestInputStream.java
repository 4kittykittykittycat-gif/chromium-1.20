package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.security;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;

public class TDigestInputStream extends FilterInputStream {
	protected MessageDigest digest;
	private boolean on = true;

	public TDigestInputStream(InputStream in, MessageDigest digest) {
		super(in);
		this.digest = digest;
	}

	public MessageDigest getMessageDigest() { return digest; }
	public void setMessageDigest(MessageDigest d) { digest = d; }
	public void on(boolean on) { this.on = on; }

	@Override
	public int read() throws IOException {
		int c = in.read();
		if (on && c != -1) digest.update((byte) c);
		return c;
	}

	@Override
	public int read(byte[] b, int off, int len) throws IOException {
		int n = in.read(b, off, len);
		if (on && n > 0) digest.update(b, off, n);
		return n;
	}
}
