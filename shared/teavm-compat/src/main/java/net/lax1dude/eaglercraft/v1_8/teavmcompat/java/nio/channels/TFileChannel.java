package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.OpenOption;
import java.nio.file.Path;

/**
 * java.nio.channels.FileChannel — link-only stub referenced by the
 * RandomAccessFile.getChannel() injection (which throws); no instance ever
 * exists in the browser runtime.
 */
public abstract class TFileChannel implements SeekableByteChannel {

	protected TFileChannel() {
	}

	public static TFileChannel open(Path path, OpenOption... options) throws IOException {
		return TMemoryFileChannel.openFile(path, options);
	}

	public abstract TFileChannel position(long newPosition) throws IOException;

	public abstract TFileChannel truncate(long size) throws IOException;

	/** Two tabs can't be told apart here. The page itself makes sure a world is only open once. */
	public final TFileLock tryLock() throws IOException {
		return new TFileLock() {
			private boolean valid = true;

			@Override
			public boolean isValid() {
				return this.valid && TFileChannel.this.isOpen();
			}

			@Override
			public void release() {
				this.valid = false;
			}
		};
	}

	public final TFileLock lock() throws IOException {
		return this.tryLock();
	}

	public abstract int read(ByteBuffer dst) throws IOException;

	public abstract int write(ByteBuffer src) throws IOException;

	public abstract long size() throws IOException;

	public abstract long position() throws IOException;

	public abstract void force(boolean metaData) throws IOException;

	public int read(ByteBuffer dst, long position) throws IOException {
		throw new UnsupportedOperationException("no FileChannel support in the browser runtime");
	}

	public int write(ByteBuffer src, long position) throws IOException {
		throw new UnsupportedOperationException("no FileChannel support in the browser runtime");
	}

	public long transferTo(long position, long count, java.nio.channels.WritableByteChannel target)
			throws IOException {
		throw new UnsupportedOperationException("no FileChannel support in the browser runtime");
	}

}
