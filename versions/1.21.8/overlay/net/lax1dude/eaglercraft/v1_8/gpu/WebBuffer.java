package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import java.nio.ByteBuffer;
import java.util.HashMap;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLTexture;

/** A buffer on the graphics card. WebGL can't keep one mapped, so mapping works on a copy that is sent when it's closed. */
final class WebBuffer extends GpuBuffer {

	static final int ELEMENTS = 34963;
	final WebDevice device;
	final WebGLBuffer js;
	/** Index buffers can't be bound as anything else in WebGL, and nothing else as an index buffer. */
	final int target;
	/** What is really there. Uniform buffers are rounded up: a block needs its full size behind it. */
	int capacity;
	private boolean closed;
	/** Vertex arrays that point into this buffer. */
	HashMap<Long, WebVertexArrays.Vao> vaos;
	/** Goes up with every change, for texel buffers. */
	int version;
	/** The picture that stands in for a texel buffer (WebGL has none), and the version in it. */
	WebGLTexture texels;
	int texelsVersion = -1;
	int texelRows;

	WebBuffer(WebDevice device, int usage, int size, ByteBuffer data) {
		super(usage, size);
		this.device = device;
		this.target = (usage & USAGE_VERTEX) != 0 ? 34962 : (usage & USAGE_INDEX) != 0 ? ELEMENTS : (usage & USAGE_UNIFORM) != 0 ? 35345 : 36663;
		this.js = device.gl.createBuffer();
		this.capacity = (usage & USAGE_UNIFORM) != 0 ? size + 15 & ~15 : size;
		this.bind();
		if (data != null && this.capacity == size) {
			device.gl.bufferData(this.target, GpuMemory.signed(data), this.hint());
		} else {
			device.gl.bufferData(this.target, this.capacity, this.hint());
			if (data != null) {
				device.gl.bufferSubData(this.target, 0, GpuMemory.signed(data));
			}
		}
	}

	private int hint() {
		return (this.usage() & (USAGE_MAP_WRITE | USAGE_COPY_DST)) != 0 ? 35048 : (this.usage() & USAGE_MAP_READ) != 0 ? 35049 : 35044;
	}

	void bind() {
		if (this.target == ELEMENTS) {
			this.device.vertexArrays.unbind(); // the index buffer belongs to the vertex array
		}

		this.device.gl.bindBuffer(this.target, this.js);
	}

	void check() {
		if (this.closed) {
			throw new IllegalStateException("Buffer already closed");
		}
	}

	void write(int offset, ByteBuffer data) {
		this.check();
		int length = data.remaining();
		this.bind();
		this.version++;
		if (offset == 0 && (this.usage() & (USAGE_VERTEX | USAGE_INDEX)) != 0) {
			// Drawing data is always replaced as a whole. New memory for it, or the card has to finish everything that still uses the old one.
			this.device.gl.bufferData(this.target, GpuMemory.signed(data), 35048);
			this.capacity = length;
			return;
		}

		if (offset + length > this.capacity) {
			this.grow();
		}

		this.device.gl.bufferSubData(this.target, offset, GpuMemory.signed(data));
	}

	/** Back to the full size, with what was in it. */
	private void grow() {
		ByteBuffer old = GpuMemory.take(this.size());
		if (this.capacity > 0) {
			this.device.gl.getBufferSubData(this.target, 0, GpuMemory.signed(old), 0, this.capacity);
		}

		this.device.gl.bufferData(this.target, GpuMemory.signed(old), 35048);
		this.capacity = this.size();
		GpuMemory.giveBack(old);
	}

	MappedView map(int offset, int length, boolean read, boolean write) {
		this.check();
		ByteBuffer copy = GpuMemory.take(length);
		if (read) {
			this.bind();
			this.device.gl.getBufferSubData(this.target, offset, GpuMemory.signed(copy), 0, length);
		}

		return new MappedView() {
			private boolean done;

			@Override
			public ByteBuffer data() {
				return copy;
			}

			@Override
			public void close() {
				if (!this.done) {
					this.done = true;
					if (write) {
						copy.position(0);
						copy.limit(length);
						WebBuffer.this.bind();
						WebBuffer.this.version++;
						WebBuffer.this.device.gl.bufferSubData(WebBuffer.this.target, offset, GpuMemory.signed(copy));
					}

					GpuMemory.giveBack(copy);
				}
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
			this.device.vertexArrays.forget(this);
			if (this.texels != null) {
				this.device.encoder.forgetTexture(this.texels);
				this.device.gl.deleteTexture(this.texels);
			}

			this.device.gl.deleteBuffer(this.js);
		}
	}
}
