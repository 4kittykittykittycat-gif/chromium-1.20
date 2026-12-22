package eaglercraftonline;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.packs.resources.IoSupplier;

/** A resource or data pack in a .zip. The zip is read from storage once and stays packed in memory; files are unpacked when they are asked for. */
public final class PackZip implements Closeable {
	private final Map<String, ZipReader.Entry> entries = new LinkedHashMap<>();
	private final ZipReader reader;

	public PackZip(File file) throws IOException {
		byte[] data = Files.readAllBytes(file.toPath());
		this.reader = new ZipReader(new ZipReader.Source() {
			@Override
			public long size() {
				return data.length;
			}

			@Override
			public byte[] read(long at, int length) throws IOException {
				if (at < 0L || length < 0 || at + length > data.length) {
					throw new IOException("The pack is cut off");
				}
				byte[] part = new byte[length];
				System.arraycopy(data, (int) at, part, 0, length);
				return part;
			}
		});
		for (ZipReader.Entry e : this.reader.entries) {
			this.entries.put(e.name(), e);
		}
	}

	@Nullable
	public ZipReader.Entry getEntry(String name) {
		return this.entries.get(name);
	}

	public Enumeration<ZipReader.Entry> entries() {
		return Collections.enumeration(this.entries.values());
	}

	public IoSupplier<InputStream> open(ZipReader.Entry e) {
		return () -> new ByteArrayInputStream(this.reader.read(e));
	}

	@Override
	public void close() {
	}
}
