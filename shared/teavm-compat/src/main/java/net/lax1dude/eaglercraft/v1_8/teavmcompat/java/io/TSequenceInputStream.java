package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.io;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;

public class TSequenceInputStream extends InputStream {
	private final Enumeration<? extends InputStream> e;
	private InputStream in;

	public TSequenceInputStream(Enumeration<? extends InputStream> e) {
		this.e = e;
		next();
	}

	public TSequenceInputStream(InputStream a, InputStream b) {
		java.util.Vector<InputStream> v = new java.util.Vector<>(2);
		v.add(a);
		v.add(b);
		this.e = v.elements();
		next();
	}

	private void next() {
		in = e.hasMoreElements() ? e.nextElement() : null;
		if (in == null && e.hasMoreElements()) next();
	}

	@Override
	public int read() throws IOException {
		while (in != null) {
			int c = in.read();
			if (c != -1) return c;
			in.close();
			next();
		}
		return -1;
	}

	@Override
	public int read(byte[] b, int off, int len) throws IOException {
		if (len == 0) return 0;
		while (in != null) {
			int n = in.read(b, off, len);
			if (n > 0) return n;
			in.close();
			next();
		}
		return -1;
	}

	@Override
	public int available() throws IOException {
		return in == null ? 0 : in.available();
	}

	@Override
	public void close() throws IOException {
		while (in != null) {
			in.close();
			next();
		}
	}
}
