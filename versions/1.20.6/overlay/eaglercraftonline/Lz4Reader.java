package eaglercraftonline;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

/**
 * Reads what lz4-java's LZ4BlockOutputStream writes: servers can pack their world files that way.
 * Each block has the word "LZ4Block", a byte for the kind, the packed size, the real size and a checksum.
 */
public final class Lz4Reader extends InputStream {

	private static final byte[] START = {'L', 'Z', '4', 'B', 'l', 'o', 'c', 'k'};
	private static final int LARGEST = 1 << 25;

	private final InputStream in;
	private final byte[] head = new byte[21];
	private byte[] block = new byte[0];
	private int at;
	private boolean ended;

	public Lz4Reader(InputStream in) {
		this.in = in;
	}

	private int number(int p) {
		return this.head[p] & 255 | (this.head[p + 1] & 255) << 8 | (this.head[p + 2] & 255) << 16 | (this.head[p + 3] & 255) << 24;
	}

	private boolean next() throws IOException {
		if (this.ended) {
			return false;
		}
		int n = this.in.readNBytes(this.head, 0, this.head.length);
		if (n < this.head.length) {
			throw new EOFException("LZ4: the end is missing");
		}
		for (int i = 0; i < START.length; i++) {
			if (this.head[i] != START[i]) {
				throw new IOException("LZ4: not a block");
			}
		}
		int kind = this.head[8] & 0xF0, packed = this.number(9), size = this.number(13);
		if (packed < 0 || size < 0 || packed > LARGEST || size > LARGEST || kind != 0x10 && kind != 0x20) {
			throw new IOException("LZ4: damaged block");
		}
		if (size == 0) {
			this.ended = true;
			return false;
		}
		byte[] data = this.in.readNBytes(packed);
		if (data.length < packed) {
			throw new EOFException("LZ4: the block is cut off");
		}
		this.block = kind == 0x10 ? data : unpack(data, size);
		this.at = 0;
		if (this.block.length != size) {
			throw new IOException("LZ4: damaged block");
		}
		return true;
	}

	static byte[] unpack(byte[] from, int size) throws IOException {
		byte[] out = new byte[size];
		int p = 0, o = 0;
		try {
			while (true) {
				int token = from[p++] & 255;
				int count = token >> 4;
				if (count == 15) {
					int b;
					do {
						b = from[p++] & 255;
						count += b;
					} while (b == 255);
				}
				if (count < 0 || count > size - o || count > from.length - p) {
					throw new IOException("LZ4: damaged block");
				}
				System.arraycopy(from, p, out, o, count);
				p += count;
				o += count;
				if (p == from.length) { // the last part has no copy after it
					if (o != size) {
						throw new IOException("LZ4: damaged block");
					}
					return out;
				}
				int back = from[p] & 255 | (from[p + 1] & 255) << 8;
				p += 2;
				count = token & 15;
				if (count == 15) {
					int b;
					do {
						b = from[p++] & 255;
						count += b;
					} while (b == 255);
				}
				count += 4;
				if (back == 0 || back > o || count < 0 || count > size - o) {
					throw new IOException("LZ4: damaged block");
				}
				for (int end = o + count; o < end; o++) { // may overlap, so one by one
					out[o] = out[o - back];
				}
			}
		} catch (ArrayIndexOutOfBoundsException e) {
			throw new IOException("LZ4: damaged block");
		}
	}

	@Override
	public int read() throws IOException {
		while (this.at >= this.block.length) {
			if (!this.next()) {
				return -1;
			}
		}
		return this.block[this.at++] & 255;
	}

	@Override
	public int read(byte[] to, int start, int count) throws IOException {
		if (count == 0) {
			return 0;
		}
		while (this.at >= this.block.length) {
			if (!this.next()) {
				return -1;
			}
		}
		int n = Math.min(count, this.block.length - this.at);
		System.arraycopy(this.block, this.at, to, start, n);
		this.at += n;
		return n;
	}

	@Override
	public int available() {
		return this.block.length - this.at;
	}

	@Override
	public void close() throws IOException {
		this.in.close();
	}
}
