package eaglercraftonline;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/** Reads a zip from its list of contents at the end, one file at a time, so a big world never has to be in memory at once. */
public final class ZipReader {
	public interface Source {
		long size();

		/** Exactly this many bytes. */
		byte[] read(long at, int length) throws IOException;
	}

	/** One file in the zip. */
	public record Entry(String name, int method, int flags, long packed, long size, long at, int crc) {
		public String getName() {
			return this.name;
		}

		public boolean isDirectory() {
			return this.name.endsWith("/");
		}
	}

	private static final int MAX_FILE = 512 << 20;
	private final Source source;
	public final List<Entry> entries = new ArrayList<>();

	public ZipReader(Source source) throws IOException {
		this.source = source;
		long size = source.size();
		int tail = (int) Math.min(size, 65557L);
		byte[] end = source.read(size - tail, tail);
		int e = tail - 22;
		while (e >= 0 && int4(end, e) != 0x06054B50) {
			e--;
		}
		if (e < 0) {
			throw new IOException("This is not a .zip file, or it is damaged");
		}
		int count = int2(end, e + 10);
		long length = int4(end, e + 12) & 0xFFFFFFFFL, start = int4(end, e + 16) & 0xFFFFFFFFL;
		if (count == 0xFFFF || start == 0xFFFFFFFFL) {
			throw new IOException("This .zip is too big. It has to stay under 4 GB");
		}
		if (start + length > size || length > MAX_FILE) {
			throw new IOException("This .zip is damaged");
		}
		byte[] list = source.read(start, (int) length);
		int p = 0;
		for (int i = 0; i < count; i++) {
			if (p + 46 > list.length || int4(list, p) != 0x02014B50) {
				throw new IOException("This .zip is damaged");
			}
			int name = int2(list, p + 28), extra = int2(list, p + 30), comment = int2(list, p + 32);
			if (p + 46 + name > list.length) {
				throw new IOException("This .zip is damaged");
			}
			this.entries.add(new Entry(new String(list, p + 46, name, StandardCharsets.UTF_8).replace('\\', '/'), int2(list, p + 10), int2(list, p + 8),
				int4(list, p + 20) & 0xFFFFFFFFL, int4(list, p + 24) & 0xFFFFFFFFL, int4(list, p + 42) & 0xFFFFFFFFL, int4(list, p + 16)));
			p += 46 + name + extra + comment;
		}
	}

	public byte[] read(Entry e) throws IOException {
		if ((e.flags & 1) != 0) {
			throw new IOException("This .zip has a password");
		}
		if (e.size > MAX_FILE || e.packed > MAX_FILE) {
			throw new IOException(e.name + " is too big");
		}
		byte[] head = this.source.read(e.at, 30);
		if (int4(head, 0) != 0x04034B50) {
			throw new IOException("This .zip is damaged");
		}
		byte[] packed = this.source.read(e.at + 30 + int2(head, 26) + int2(head, 28), (int) e.packed);
		byte[] data = this.unpack(e, packed);
		CRC32 crc = new CRC32();
		crc.update(data);
		if ((int) crc.getValue() != e.crc) {
			throw new IOException(e.name + " is damaged");
		}
		return data;
	}

	private byte[] unpack(Entry e, byte[] packed) throws IOException {
		if (e.method == 0) {
			return packed;
		}
		if (e.method != 8) {
			throw new IOException("This .zip is packed in a way that can't be read here");
		}
		Inflater inflater = new Inflater(true);
		try (InputStream in = new InflaterInputStream(new ByteArrayInputStream(packed), inflater, 1 << 16)) {
			byte[] out = new byte[(int) e.size];
			int n = 0;
			while (n < out.length) {
				int r = in.read(out, n, out.length - n);
				if (r < 0) {
					throw new IOException(e.name + " is cut off");
				}
				n += r;
			}
			return out;
		} finally {
			inflater.end();
		}
	}

	private static int int2(byte[] b, int at) {
		return b[at] & 255 | (b[at + 1] & 255) << 8;
	}

	private static int int4(byte[] b, int at) {
		return int2(b, at) | int2(b, at + 2) << 16;
	}
}
