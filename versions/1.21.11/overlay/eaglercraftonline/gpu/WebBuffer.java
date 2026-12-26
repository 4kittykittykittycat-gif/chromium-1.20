package eaglercraftonline.gpu;

import com.mojang.blaze3d.GpuOutOfMemoryException;
import com.mojang.blaze3d.buffers.GpuBuffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.HashMap;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.webgl.WebGLBuffer;

final class WebBuffer extends GpuBuffer {
	private final GlContext gl;
	final WebGLBuffer handle;
	final int target;
	/** Room in WebGL. Blocks of values are rounded up to 16 bytes: a real graphics card draws nothing when a block is one byte short. */
	final int room;
	/** Goes up with every change of the content. */
	int version;
	private int mapped;
	private boolean closed;
	/** Ready-made vertex arrays that point into this buffer. */
	@Nullable
	HashMap<Long, WebVertexArrays.Entry> arrays;

	WebBuffer(GlContext gl, @GpuBuffer.Usage int usage, long size, @Nullable ByteBuffer data) {
		super(usage, size);
		if (size > Integer.MAX_VALUE - 16) {
			throw new GpuOutOfMemoryException("Could not allocate buffer of " + size);
		}
		this.gl = gl;
		this.target = Gl.target(usage);
		this.handle = gl.createBuffer();
		this.room = (usage & USAGE_UNIFORM) != 0 ? (int)size + 15 & ~15 : (int)size;
		gl.bindBuffer(this.target, this.handle);
		if (data != null && this.room == size) {
			gl.bufferData(this.target, Int8Array.fromJavaBuffer(data), Gl.usage(usage));
		} else {
			gl.bufferData(this.target, this.room, Gl.usage(usage));
			if (data != null) {
				gl.bufferSubData(this.target, 0, Int8Array.fromJavaBuffer(data));
			}
		}
		gl.bindBuffer(this.target, null);
	}

	void write(int offset, ByteBuffer data) {
		this.gl.bindBuffer(this.target, this.handle);
		this.gl.bufferSubData(this.target, offset, Int8Array.fromJavaBuffer(data));
		this.gl.bindBuffer(this.target, null);
		this.version++;
	}

	void read(int offset, int length, Int8Array into) {
		this.gl.bindBuffer(this.target, this.handle);
		this.gl.getBufferSubData(this.target, offset, into, 0, length);
		this.gl.bindBuffer(this.target, null);
	}

	void checkUsable() {
		if (this.closed) {
			throw new IllegalStateException("Buffer already closed");
		}
		if (this.mapped != 0) {
			throw new IllegalStateException("Buffer is still mapped");
		}
	}

	/** WebGL can't show its memory to Java: the game writes into memory of ours, and closing the view sends it. */
	GpuBuffer.MappedView map(int offset, int length, boolean read, boolean write) {
		this.mapped++;
		ByteBuffer copy = Pool.take(length);
		if (read) {
			this.read(offset, length, Int8Array.fromJavaBuffer(copy));
		}
		return new GpuBuffer.MappedView() {
			private boolean done;

			@Override
			public ByteBuffer data() {
				return copy;
			}

			@Override
			public void close() {
				if (this.done) {
					return;
				}
				this.done = true;
				WebBuffer.this.mapped--;
				if (write && !WebBuffer.this.closed) {
					copy.position(0).limit(length);
					WebBuffer.this.write(offset, copy);
				}
				Pool.giveBack(copy);
			}
		};
	}

	@Override
	public boolean isClosed() {
		return this.closed;
	}

	@Override
	public void close() {
		if (!this.closed) {
			this.closed = true;
			if (this.arrays != null) {
				WebVertexArrays.release(this.gl, this.arrays);
				this.arrays = null;
			}
			this.gl.deleteBuffer(this.handle);
		}
	}

	/** Memory for map(), used again: dozens of small ones are needed for every picture. */
	private static final class Pool {
		private static final int LARGEST = 22, KEEP = 4;
		private static final ArrayDeque<?>[] FREE = new ArrayDeque<?>[LARGEST + 1];

		private static int size(int length) {
			return length <= 256 ? 8 : 32 - Integer.numberOfLeadingZeros(length - 1);
		}

		@SuppressWarnings("unchecked")
		private static ArrayDeque<ByteBuffer> list(int c) {
			ArrayDeque<ByteBuffer> l = (ArrayDeque<ByteBuffer>)FREE[c];
			if (l == null) {
				FREE[c] = l = new ArrayDeque<>();
			}
			return l;
		}

		static ByteBuffer take(int length) {
			int c = size(length);
			ByteBuffer b = c > LARGEST ? null : list(c).pollLast();
			if (b == null) {
				b = ByteBuffer.allocateDirect(c > LARGEST ? length : 1 << c);
			}
			b.clear().limit(length);
			b.order(ByteOrder.LITTLE_ENDIAN); // the graphics card's order. Mojang's writers use the one of the buffer
			if (length <= 1024) {
				for (int i = 0; i < length; i++) {
					b.put(i, (byte)0);
				}
			}
			return b;
		}

		static void giveBack(ByteBuffer b) {
			int c = size(b.capacity());
			if (c <= LARGEST && b.capacity() == 1 << c && list(c).size() < KEEP) {
				list(c).addLast(b);
			}
		}
	}
}
