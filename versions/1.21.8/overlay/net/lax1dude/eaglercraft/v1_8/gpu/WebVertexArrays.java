package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.teavm.jso.webgl.WebGLVertexArrayObject;

/**
 * Where the vertices of a draw call are. Each buffer keeps its own vertex arrays, so a part of the world is drawn
 * by binding one thing (from 26.2). WebGL has no "base vertex", it's added to the offsets here.
 */
final class WebVertexArrays {

	private static final int MOST = 12288;
	private final Gl2 gl;
	private final Map<VertexFormat, Integer> formats = new HashMap<>();
	private final Map<VertexFormat, Vao> shared = new HashMap<>();
	private Vao bound;
	private int count;
	private VertexFormat lastFormat;
	private int lastNumber;

	WebVertexArrays(Gl2 gl) {
		this.gl = gl;
	}

	static final class Vao {
		final WebGLVertexArrayObject js;
		WebBuffer index;

		Vao(WebGLVertexArrayObject js) {
			this.js = js;
		}
	}

	private void bind(Vao v) {
		if (this.bound != v) {
			this.gl.bindVertexArray(v == null ? null : v.js);
			this.bound = v;
		}
	}

	/** Somebody else has bound one of theirs. */
	void leave() {
		this.gl.bindVertexArray(null);
		this.bound = null;
	}

	void unbind() {
		this.bind(null);
	}

	private int number(VertexFormat f) {
		if (f != this.lastFormat) {
			this.lastFormat = f;
			this.lastNumber = this.formats.computeIfAbsent(f, x -> this.formats.size());
		}

		return this.lastNumber;
	}

	void use(VertexFormat format, WebBuffer buffer, int baseVertex, WebBuffer index) {
		long from = (long)baseVertex * format.getVertexSize();
		Long key = (long)this.number(format) << 40 | from;
		Vao v = buffer.vaos == null ? null : buffer.vaos.get(key);
		if (v != null) {
			this.bind(v);
		} else if (this.count < MOST && (buffer.vaos == null || buffer.vaos.size() < 512)) {
			v = new Vao(this.gl.createVertexArray());
			this.count++;
			if (buffer.vaos == null) {
				buffer.vaos = new HashMap<>();
			}

			buffer.vaos.put(key, v);
			this.bind(v);
			this.point(format, buffer, (int)from, true);
		} else {
			v = this.shared.get(format);
			boolean fresh = v == null;
			if (fresh) {
				this.shared.put(format, v = new Vao(this.gl.createVertexArray()));
			}

			this.bind(v);
			this.point(format, buffer, (int)from, fresh);
		}

		if (index != null && v.index != index) {
			this.gl.bindBuffer(WebBuffer.ELEMENTS, index.js);
			v.index = index;
		}
	}

	private void point(VertexFormat format, WebBuffer buffer, int from, boolean enable) {
		this.gl.bindBuffer(34962, buffer.js);
		int size = format.getVertexSize();
		List<VertexFormatElement> elements = format.getElements();
		for (int i = 0; i < elements.size(); i++) {
			VertexFormatElement e = elements.get(i);
			if (enable) {
				this.gl.enableVertexAttribArray(i);
			}

			boolean color = e.usage() == VertexFormatElement.Usage.COLOR || e.usage() == VertexFormatElement.Usage.NORMAL;
			int at = from + format.getOffset(e);
			if (color || e.type() == VertexFormatElement.Type.FLOAT) {
				this.gl.vertexAttribPointer(i, e.count(), type(e.type()), color, size, at);
			} else {
				this.gl.vertexAttribIPointer(i, e.count(), type(e.type()), size, at);
			}
		}
	}

	private static int type(VertexFormatElement.Type t) {
		return switch (t) {
			case FLOAT -> 5126;
			case UBYTE -> 5121;
			case BYTE -> 5120;
			case USHORT -> 5123;
			case SHORT -> 5122;
			case UINT -> 5125;
			case INT -> 5124;
		};
	}

	/**
	 * The buffer goes away. A vertex array that still has it as its index buffer keeps the old one alive until it gets
	 * another, and a new buffer is another object, so nothing has to be searched here (B-026).
	 */
	void forget(WebBuffer buffer) {
		if (buffer.vaos != null) {
			for (Vao v : buffer.vaos.values()) {
				if (this.bound == v) {
					this.unbind();
				}

				this.gl.deleteVertexArray(v.js);
				this.count--;
			}

			buffer.vaos = null;
		}
	}
}
