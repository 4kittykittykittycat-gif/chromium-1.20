package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.WritableByteChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;

/**
 * A file that is kept in memory while it is open and written back as one piece on force() and close(). Browser
 * storage replaces a whole entry at once, so a tab that dies in the middle leaves the old file or the new one, never
 * half of each. The game's region files work on this without changes.
 */
final class TMemoryFileChannel extends TFileChannel {

	private final Path path;
	private final boolean writable;
	private final boolean append;
	private byte[] data;
	private int size;
	private long position;
	private boolean dirty;
	private boolean open = true;

	private TMemoryFileChannel(Path path, byte[] data, boolean writable, boolean append, boolean dirty) {
		this.path = path;
		this.data = data;
		this.size = data.length;
		this.writable = writable;
		this.append = append;
		this.dirty = dirty;
	}

	static TFileChannel openFile(Path path, OpenOption[] options) throws IOException {
		boolean write = false, create = false, createNew = false, truncate = false, append = false;
		for (OpenOption o : options) {
			write |= o == StandardOpenOption.WRITE || o == StandardOpenOption.APPEND;
			append |= o == StandardOpenOption.APPEND;
			create |= o == StandardOpenOption.CREATE;
			createNew |= o == StandardOpenOption.CREATE_NEW;
			truncate |= o == StandardOpenOption.TRUNCATE_EXISTING;
		}
		boolean exists = Files.exists(path);
		if (exists && createNew && write) {
			throw new FileAlreadyExistsException(path.toString());
		}
		if (!exists) {
			if (!write || !create && !createNew) {
				throw new NoSuchFileException(path.toString());
			}
			// other code checks that the file is there as soon as it has been opened
			Files.write(path, new byte[0]);
			return new TMemoryFileChannel(path, new byte[0], true, append, false);
		}
		boolean clear = truncate && write;
		return new TMemoryFileChannel(path, clear ? new byte[0] : Files.readAllBytes(path), write, append, clear);
	}

	private void check(boolean writing) throws IOException {
		if (!this.open) {
			throw new ClosedChannelException();
		}
		if (writing && !this.writable) {
			throw new IOException("File is open for reading only: " + this.path);
		}
	}

	@Override
	String name() {
		return this.path.toAbsolutePath().normalize().toString();
	}

	private static int index(long position) throws IOException {
		if (position < 0L || position > 0x7FFFFF00L) {
			throw new IOException("File position out of range: " + position);
		}
		return (int) position;
	}

	@Override
	public synchronized int read(ByteBuffer dst, long from) throws IOException {
		this.check(false);
		int at = index(from);
		if (at >= this.size) {
			return dst.hasRemaining() ? -1 : 0;
		}
		int n = Math.min(dst.remaining(), this.size - at);
		dst.put(this.data, at, n);
		return n;
	}

	@Override
	public synchronized int read(ByteBuffer dst) throws IOException {
		int n = this.read(dst, this.position);
		if (n > 0) {
			this.position += n;
		}
		return n;
	}

	@Override
	public synchronized int write(ByteBuffer src, long to) throws IOException {
		this.check(true);
		int at = index(to), n = src.remaining();
		if (n == 0) {
			return 0;
		}
		int end = index((long) at + n);
		if (end > this.data.length) {
			this.data = Arrays.copyOf(this.data, Math.max(end, index(Math.min(0x7FFFFF00L, this.data.length + (this.data.length >> 1) + 4096L))));
		}
		src.get(this.data, at, n);
		this.size = Math.max(this.size, end);
		this.dirty = true;
		return n;
	}

	@Override
	public synchronized int write(ByteBuffer src) throws IOException {
		if (this.append) {
			this.position = this.size;
		}
		int n = this.write(src, this.position);
		this.position += n;
		return n;
	}

	@Override
	public synchronized long transferTo(long from, long count, WritableByteChannel target) throws IOException {
		this.check(false);
		int at = index(from);
		if (at >= this.size) {
			return 0L;
		}
		return target.write(ByteBuffer.wrap(this.data, at, (int) Math.min(count, this.size - at)));
	}

	@Override
	public synchronized long size() throws IOException {
		this.check(false);
		return this.size;
	}

	@Override
	public synchronized long position() throws IOException {
		this.check(false);
		return this.position;
	}

	@Override
	public synchronized TFileChannel position(long newPosition) throws IOException {
		this.check(false);
		this.position = index(newPosition);
		return this;
	}

	@Override
	public synchronized TFileChannel truncate(long newSize) throws IOException {
		this.check(true);
		int n = index(newSize);
		if (n < this.size) {
			Arrays.fill(this.data, n, this.size, (byte) 0); // growing again must read zeros
			this.size = n;
			this.dirty = true;
		}
		this.position = Math.min(this.position, n);
		return this;
	}

	@Override
	public synchronized void force(boolean metaData) throws IOException {
		this.check(false);
		if (this.dirty) {
			this.dirty = false;
			try {
				Files.write(this.path, this.size == this.data.length ? this.data : Arrays.copyOf(this.data, this.size));
			} catch (IOException | RuntimeException e) {
				this.dirty = true; // storage full: keep it, so the next save tries again
				throw e;
			}
		}
	}

	@Override
	public boolean isOpen() {
		return this.open;
	}

	@Override
	public synchronized void close() throws IOException {
		if (this.open) {
			try {
				this.force(true);
			} finally {
				this.open = false;
				this.data = new byte[0];
			}
		}
	}
}
