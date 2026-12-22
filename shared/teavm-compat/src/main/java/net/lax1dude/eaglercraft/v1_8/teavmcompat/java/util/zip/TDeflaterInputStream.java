package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.zip;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.Deflater;

/** Reads compressed data out of an uncompressed stream. */
public class TDeflaterInputStream extends FilterInputStream {
	protected final Deflater def;
	protected final byte[] buf;
	private final boolean ownDeflater;
	private boolean reachedEof;

	public TDeflaterInputStream(InputStream in) { this(in, new Deflater(), 512, true); }
	public TDeflaterInputStream(InputStream in, Deflater d) { this(in, d, 512, false); }
	public TDeflaterInputStream(InputStream in, Deflater d, int size) { this(in, d, size, false); }

	private TDeflaterInputStream(InputStream in, Deflater d, int size, boolean own) {
		super(in);
		if (in == null || d == null) throw new NullPointerException();
		if (size < 1) throw new IllegalArgumentException("buffer size < 1");
		this.def = d;
		this.buf = new byte[size];
		this.ownDeflater = own;
	}

	@Override
	public int read() throws IOException {
		byte[] one = new byte[1];
		int n = read(one, 0, 1);
		return n <= 0 ? -1 : one[0] & 0xff;
	}

	@Override
	public int read(byte[] b, int off, int len) throws IOException {
		if (len == 0) return 0;
		int total = 0;
		while (len > 0 && !def.finished()) {
			if (def.needsInput()) {
				int n = in.read(buf, 0, buf.length);
				if (n < 0) def.finish();
				else if (n > 0) def.setInput(buf, 0, n);
			}
			int n = def.deflate(b, off, len);
			total += n;
			off += n;
			len -= n;
		}
		if (total == 0 && def.finished()) { reachedEof = true; return -1; }
		return total;
	}

	@Override public int available() { return reachedEof ? 0 : 1; }
	@Override public boolean markSupported() { return false; }
	@Override public void close() throws IOException { if (ownDeflater) def.end(); in.close(); }
}
