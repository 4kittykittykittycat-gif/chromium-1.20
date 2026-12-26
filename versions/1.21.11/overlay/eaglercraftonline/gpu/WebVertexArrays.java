package eaglercraftonline.gpu;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.teavm.jso.webgl.WebGLVertexArrayObject;

/**
 * Where the parts of a corner are in a buffer. WebGL can't start at another corner by itself (baseVertex), so that goes into the places.
 * Each buffer keeps its arrays: a piece of land only has to be bound to be drawn.
 */
final class WebVertexArrays {
	private static final int MOST = 12288, MOST_PER_BUFFER = 256;
	private static int live;
	private final GlContext gl;
	private final Map<VertexFormat, Entry> shared = new IdentityHashMap<>();
	@Nullable
	private Entry bound;

	static final class Entry {
		final WebGLVertexArrayObject id;
		final int number;
		@Nullable
		WebBuffer buffer;
		int first;

		Entry(WebGLVertexArrayObject id, int number) {
			this.id = id;
			this.number = number;
		}
	}

	WebVertexArrays(GlContext gl) {
		this.gl = gl;
	}

	static void release(GlContext gl, HashMap<Long, Entry> arrays) {
		for (Entry e : arrays.values()) {
			gl.deleteVertexArray(e.id);
			live--;
		}
		arrays.clear();
	}

	/** Something else was bound in between, or a buffer with arrays was deleted. */
	void forget() {
		this.bound = null;
	}

	private void use(Entry e) {
		if (this.bound != e) {
			this.gl.bindVertexArray(e.id);
			this.bound = e;
		}
	}

	void bind(VertexFormat format, @Nullable WebBuffer buffer, int first) {
		Entry common = this.shared.get(format);
		if (common == null) {
			common = new Entry(this.gl.createVertexArray(), this.shared.size());
			this.shared.put(format, common);
		}
		if (buffer == null || format.getElements().isEmpty()) {
			this.use(common);
			return;
		}
		long key = (long)common.number << 32 | first & 0xFFFFFFFFL;
		Entry own = buffer.arrays == null ? null : buffer.arrays.get(key);
		if (own == null && live < MOST && (buffer.arrays == null || buffer.arrays.size() < MOST_PER_BUFFER)) {
			own = new Entry(this.gl.createVertexArray(), common.number);
			if (buffer.arrays == null) {
				buffer.arrays = new HashMap<>();
			}
			buffer.arrays.put(key, own);
			live++;
			this.use(own);
			this.point(format, buffer, first);
			return;
		}
		if (own != null) {
			this.use(own);
			return;
		}
		this.use(common);
		if (common.buffer != buffer || common.first != first) {
			common.buffer = buffer;
			common.first = first;
			this.point(format, buffer, first);
		}
	}

	private void point(VertexFormat format, WebBuffer buffer, int first) {
		GlContext gl = this.gl;
		gl.bindBuffer(Gl.ARRAY_BUFFER, buffer.handle);
		int size = format.getVertexSize();
		List<VertexFormatElement> elements = format.getElements();
		for (int i = 0; i < elements.size(); i++) {
			VertexFormatElement e = elements.get(i);
			int at = first * size + format.getOffset(e);
			gl.enableVertexAttribArray(i);
			switch (e.usage()) {
				case NORMAL, COLOR -> gl.vertexAttribPointer(i, e.count(), Gl.of(e.type()), true, size, at);
				default -> {
					if (e.type() == VertexFormatElement.Type.FLOAT) {
						gl.vertexAttribPointer(i, e.count(), Gl.of(e.type()), false, size, at);
					} else {
						gl.vertexAttribIPointer(i, e.count(), Gl.of(e.type()), size, at);
					}
				}
			}
		}
	}
}
