package eaglercraftonline.gpu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.HashSet;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.teavm.jso.typedarrays.ArrayBufferView;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.typedarrays.Uint8Array;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLVertexArrayObject;

/** Everything that draws or copies. What WebGL knows already is never told again: each call costs time in a browser. */
final class WebEncoder implements CommandEncoder {
	private static final int UNITS = 16;
	final WebDevice device;
	private final GlContext gl;
	private final WebVertexArrays arrays;
	private final WebGLFramebuffer readFrame, drawFrame;
	private WebFence.Picture picture = new WebFence.Picture();
	private boolean inPass;

	// what WebGL was told last
	@Nullable
	private RenderPipeline state;
	@Nullable
	private WebProgram program;
	private int unit = -1, scissor = -1, sx, sy, sw = -1, sh = -1;
	private final WebTexture[] unitTexture = new WebTexture[UNITS];
	private final WebSampler[] unitSampler = new WebSampler[UNITS];

	// the last step: the finished picture goes to the page
	@Nullable
	private WebGLProgram present;
	@Nullable
	private WebGLVertexArrayObject nothing;

	WebEncoder(WebDevice device) {
		this.device = device;
		this.gl = device.gl;
		this.arrays = new WebVertexArrays(this.gl);
		this.readFrame = this.gl.createFramebuffer();
		this.drawFrame = this.gl.createFramebuffer();
	}

	/** Programs were deleted. */
	void forget() {
		this.program = null;
		this.state = null;
	}

	private void outside() {
		if (this.inPass) {
			throw new IllegalStateException("Close the existing render pass before performing additional commands");
		}
	}

	// ---- state

	private void unit(int n) {
		if (this.unit != n) {
			this.unit = n;
			this.gl.activeTexture(Gl.TEXTURE0 + n);
		}
	}

	void bindForUpload(WebTexture t) {
		this.unit(UNITS - 1); // no program uses this one
		this.gl.bindTexture(t.target(), t.id);
	}

	private void scissor(boolean on) {
		int v = on ? 1 : 0;
		if (this.scissor != v) {
			this.scissor = v;
			if (on) {
				this.gl.enable(Gl.SCISSOR_TEST);
			} else {
				this.gl.disable(Gl.SCISSOR_TEST);
			}
		}
	}

	private void scissor(int x, int y, int w, int h) {
		this.scissor(true);
		w = Math.max(0, w);
		h = Math.max(0, h);
		if (this.sx != x || this.sy != y || this.sw != w || this.sh != h) {
			this.sx = x;
			this.sy = y;
			this.sw = w;
			this.sh = h;
			this.gl.scissor(x, y, w, h);
		}
	}

	private void frame(int target, WebGLFramebuffer frame, @Nullable GpuTexture color, int level, @Nullable GpuTexture depth) {
		this.gl.bindFramebuffer(target, frame);
		this.gl.framebufferTexture2D(target, Gl.COLOR_ATTACHMENT0, Gl.TEXTURE_2D, color == null ? null : ((WebTexture)color).id, color == null ? 0 : level);
		this.gl.framebufferTexture2D(target, Gl.DEPTH_ATTACHMENT, Gl.TEXTURE_2D, depth == null ? null : ((WebTexture)depth).id, depth == null || color != null ? 0 : level);
	}

	private void clear(@Nullable Integer color, @Nullable Double depth) {
		int bits = 0;
		if (color != null) {
			this.gl.colorMask(true, true, true, true);
			this.gl.clearColor(ARGB.redFloat(color), ARGB.greenFloat(color), ARGB.blueFloat(color), ARGB.alphaFloat(color));
			bits |= Gl.COLOR_BIT;
		}
		if (depth != null) {
			this.gl.depthMask(true);
			this.gl.clearDepth(depth.floatValue());
			bits |= Gl.DEPTH_BIT;
		}
		if (bits != 0) {
			this.state = null;
			this.gl.clear(bits);
		}
	}

	// ---- passes

	@Override
	public RenderPass createRenderPass(Supplier<String> name, GpuTextureView color, OptionalInt clear) {
		return this.createRenderPass(name, color, clear, null, OptionalDouble.empty());
	}

	@Override
	public RenderPass createRenderPass(Supplier<String> name, GpuTextureView color, OptionalInt clear, @Nullable GpuTextureView depth, OptionalDouble clearDepth) {
		this.outside();
		if (color.isClosed() || depth != null && depth.isClosed()) {
			throw new IllegalStateException("Texture is closed");
		}
		this.frame(Gl.FRAMEBUFFER, this.drawFrame, color.texture(), color.baseMipLevel(), depth == null ? null : depth.texture());
		if (clear.isPresent() || depth != null && clearDepth.isPresent()) {
			this.scissor(false);
			this.clear(clear.isPresent() ? clear.getAsInt() : null, depth != null && clearDepth.isPresent() ? clearDepth.getAsDouble() : null);
		}
		this.gl.viewport(0, 0, color.getWidth(0), color.getHeight(0));
		this.inPass = true;
		return new WebPass(this, this.device.getUniformOffsetAlignment());
	}

	void endPass() {
		this.inPass = false;
	}

	@Override
	public void clearColorTexture(GpuTexture color, int value) {
		this.outside();
		this.frame(Gl.FRAMEBUFFER, this.drawFrame, color, 0, null);
		this.scissor(false);
		this.clear(value, null);
	}

	@Override
	public void clearColorAndDepthTextures(GpuTexture color, int value, GpuTexture depth, double far) {
		this.outside();
		this.frame(Gl.FRAMEBUFFER, this.drawFrame, color, 0, depth);
		this.scissor(false);
		this.clear(value, far);
	}

	@Override
	public void clearColorAndDepthTextures(GpuTexture color, int value, GpuTexture depth, double far, int x, int y, int width, int height) {
		this.outside();
		this.frame(Gl.FRAMEBUFFER, this.drawFrame, color, 0, depth);
		this.scissor(x, y, width, height);
		this.clear(value, far);
	}

	@Override
	public void clearDepthTexture(GpuTexture depth, double far) {
		this.outside();
		this.frame(Gl.FRAMEBUFFER, this.drawFrame, null, 0, depth);
		this.scissor(false);
		this.clear(null, far);
	}

	// ---- buffers

	@Override
	public void writeToBuffer(GpuBufferSlice slice, ByteBuffer data) {
		this.outside();
		WebBuffer b = (WebBuffer)slice.buffer();
		b.checkUsable();
		if (data.remaining() > slice.length()) {
			throw new IllegalArgumentException("Cannot write more data than the slice allows (" + data.remaining() + " bytes into " + slice.length() + ")");
		}
		b.write((int)slice.offset(), data);
	}

	@Override
	public GpuBuffer.MappedView mapBuffer(GpuBuffer buffer, boolean read, boolean write) {
		return this.mapBuffer(buffer.slice(), read, write);
	}

	@Override
	public GpuBuffer.MappedView mapBuffer(GpuBufferSlice slice, boolean read, boolean write) {
		this.outside();
		WebBuffer b = (WebBuffer)slice.buffer();
		if (b.isClosed()) {
			throw new IllegalStateException("Buffer already closed");
		}
		if (!read && !write || read && (b.usage() & GpuBuffer.USAGE_MAP_READ) == 0 || write && (b.usage() & GpuBuffer.USAGE_MAP_WRITE) == 0) {
			throw new IllegalStateException("Buffer can't be mapped like this");
		}
		return b.map((int)slice.offset(), (int)slice.length(), read, write);
	}

	@Override
	public void copyToBuffer(GpuBufferSlice from, GpuBufferSlice to) {
		this.outside();
		WebBuffer a = (WebBuffer)from.buffer(), b = (WebBuffer)to.buffer();
		a.checkUsable();
		b.checkUsable();
		int length = (int)from.length();
		if (length != to.length()) {
			throw new IllegalArgumentException("Cannot copy from slice of size " + length + " to slice of size " + to.length() + ", they must be equal");
		}
		b.version++;
		if ((a.target == Gl.ELEMENT_ARRAY_BUFFER) != (b.target == Gl.ELEMENT_ARRAY_BUFFER)) {
			// real graphics cards refuse a direct copy between these two kinds (seen in 26.2)
			Int8Array data = new Int8Array(length);
			a.read((int)from.offset(), length, data);
			this.gl.bindBuffer(b.target, b.handle);
			this.gl.bufferSubData(b.target, (int)to.offset(), data);
			this.gl.bindBuffer(b.target, null);
			return;
		}
		this.gl.bindBuffer(Gl.COPY_READ_BUFFER, a.handle);
		this.gl.bindBuffer(Gl.COPY_WRITE_BUFFER, b.handle);
		this.gl.copyBufferSubData(Gl.COPY_READ_BUFFER, Gl.COPY_WRITE_BUFFER, (int)from.offset(), (int)to.offset(), length);
		this.gl.bindBuffer(Gl.COPY_READ_BUFFER, null);
		this.gl.bindBuffer(Gl.COPY_WRITE_BUFFER, null);
	}

	// ---- textures

	@Override
	public void writeToTexture(GpuTexture texture, NativeImage image) {
		if (image.getWidth() != texture.getWidth(0) || image.getHeight() != texture.getHeight(0)) {
			throw new IllegalArgumentException("Cannot replace texture of size " + texture.getWidth(0) + "x" + texture.getHeight(0) + " with image of size " + image.getWidth() + "x" + image.getHeight());
		}
		this.writeToTexture(texture, image, 0, 0, 0, 0, image.getWidth(), image.getHeight(), 0, 0);
	}

	@Override
	public void writeToTexture(GpuTexture texture, NativeImage image, int level, int layer, int x, int y, int width, int height, int fromX, int fromY) {
		if (fromX + width > image.getWidth() || fromY + height > image.getHeight()) {
			throw new IllegalArgumentException("Copy source (" + image.getWidth() + "x" + image.getHeight() + ") is not large enough to read " + width + "x" + height + " from " + fromX + "x" + fromY);
		}
		int size = image.format().components();
		ByteBuffer all = MemoryUtil.memByteBuffer(image.getPointer(), image.getWidth() * image.getHeight() * size);
		this.upload(texture, all, image.format(), level, layer, x, y, width, height, image.getWidth(), fromX, fromY);
	}

	@Override
	public void writeToTexture(GpuTexture texture, ByteBuffer data, NativeImage.Format format, int level, int layer, int x, int y, int width, int height) {
		if (width * height * format.components() > data.remaining()) {
			throw new IllegalArgumentException("Copy would overrun the source buffer (" + data.remaining() + " bytes for " + width + "x" + height + " of format " + format + ")");
		}
		this.upload(texture, data, format, level, layer, x, y, width, height, width, 0, 0);
	}

	private void upload(GpuTexture to, ByteBuffer data, NativeImage.Format format, int level, int layer, int x, int y, int width, int height, int row, int skipX, int skipY) {
		this.outside();
		WebTexture t = (WebTexture)to;
		if (t.isClosed()) {
			throw new IllegalStateException("Destination texture is closed");
		}
		if (level < 0 || level >= t.getMipLevels() || x + width > t.getWidth(level) || y + height > t.getHeight(level) || layer >= t.getDepthOrLayers()) {
			throw new IllegalArgumentException("Dest texture (" + t.getWidth(level) + "x" + t.getHeight(level) + ") is not large enough to write " + width + "x" + height + " at " + x + "x" + y + " (at mip level " + level + ")");
		}
		if (width == 0 || height == 0) {
			return;
		}
		int kind = Gl.of(format), size = format.components();
		if (kind != Gl.outside(t.getFormat())) { // WebGL takes only pixels of the texture's own kind
			ByteBuffer plain = ByteBuffer.allocateDirect(width * height * t.getFormat().pixelSize());
			for (int j = 0, o = 0; j < height; j++) {
				for (int i = 0; i < width; i++) {
					int at = data.position() + ((skipY + j) * row + skipX + i) * size;
					for (int c = 0; c < t.getFormat().pixelSize(); c++) {
						plain.put(o++, c < size ? data.get(at + c) : (byte)(c == 3 ? 255 : 0));
					}
				}
			}
			data = plain;
			kind = Gl.outside(t.getFormat());
			size = t.getFormat().pixelSize();
			row = width;
			skipX = skipY = 0;
		}
		this.bindForUpload(t);
		this.unpack(row, skipX, skipY, size);
		Int8Array bytes = Int8Array.fromJavaBuffer(data);
		this.gl.texSubImage2D(t.cube ? Gl.CUBE_FACES[layer % 6] : Gl.TEXTURE_2D, level, x, y, width, height, kind, Gl.UNSIGNED_BYTE,
			(ArrayBufferView)new Uint8Array(bytes.getBuffer(), bytes.getByteOffset(), bytes.getLength()));
	}

	private void unpack(int row, int skipX, int skipY, int alignment) {
		this.gl.pixelStorei(Gl.UNPACK_ROW_LENGTH, row);
		this.gl.pixelStorei(Gl.UNPACK_SKIP_PIXELS, skipX);
		this.gl.pixelStorei(Gl.UNPACK_SKIP_ROWS, skipY);
		this.gl.pixelStorei(Gl.UNPACK_ALIGNMENT, alignment == 3 ? 1 : alignment);
	}

	@Override
	public void copyTextureToBuffer(GpuTexture from, GpuBuffer to, long offset, Runnable then, int level) {
		this.copyTextureToBuffer(from, to, offset, then, level, 0, 0, from.getWidth(level), from.getHeight(level));
	}

	@Override
	public void copyTextureToBuffer(GpuTexture from, GpuBuffer to, long offset, Runnable then, int level, int x, int y, int width, int height) {
		this.outside();
		WebBuffer b = (WebBuffer)to;
		b.checkUsable();
		if ((long)width * height * from.getFormat().pixelSize() + offset > b.size()) {
			throw new IllegalArgumentException("Buffer of size " + b.size() + " is not large enough to hold " + width + "x" + height + " pixels");
		}
		this.frame(Gl.READ_FRAMEBUFFER, this.readFrame, from, level, null);
		this.gl.bindBuffer(Gl.PIXEL_PACK_BUFFER, b.handle);
		this.gl.pixelStorei(Gl.PACK_ROW_LENGTH, width);
		this.gl.pixelStorei(Gl.PACK_ALIGNMENT, from.getFormat().pixelSize());
		this.gl.readPixelsInto(x, y, width, height, Gl.outside(from.getFormat()), Gl.type(from.getFormat()), (int)offset);
		this.gl.bindBuffer(Gl.PIXEL_PACK_BUFFER, null);
		b.version++;
		RenderSystem.queueFencedTask(then);
	}

	@Override
	public void copyTextureToTexture(GpuTexture from, GpuTexture to, int level, int toX, int toY, int fromX, int fromY, int width, int height) {
		this.outside();
		boolean depth = from.getFormat().hasDepthAspect();
		this.frame(Gl.READ_FRAMEBUFFER, this.readFrame, depth ? null : from, level, depth ? from : null);
		this.frame(Gl.DRAW_FRAMEBUFFER, this.drawFrame, depth ? null : to, level, depth ? to : null);
		this.scissor(false);
		this.gl.blitFramebuffer(fromX, fromY, fromX + width, fromY + height, toX, toY, toX + width, toY + height, depth ? Gl.DEPTH_BIT : Gl.COLOR_BIT, Gl.NEAREST);
	}

	/** Drawn, not copied: copying to the page's canvas silently does nothing in some browsers (seen in 26.2). */
	@Override
	public void presentTexture(GpuTextureView view) {
		this.outside();
		GlContext gl = this.gl;
		if (this.present == null) {
			this.present = gl.createProgram();
			this.part(35633, "out vec2 at;\nvoid main() {\n  at = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n  gl_Position = vec4(at * 2.0 - 1.0, 0.0, 1.0);\n}\n");
			this.part(35632, "uniform sampler2D picture;\nin vec2 at;\nout vec4 color;\nvoid main() {\n  color = vec4(texture(picture, at).rgb, 1.0);\n}\n");
			gl.linkProgram(this.present);
			this.nothing = gl.createVertexArray();
		}
		WebTexture t = ((WebTextureView)view).texture();
		gl.bindFramebuffer(Gl.FRAMEBUFFER, null);
		gl.viewport(0, 0, view.getWidth(0), view.getHeight(0));
		this.scissor(false);
		gl.disable(Gl.DEPTH_TEST);
		gl.disable(Gl.BLEND);
		gl.disable(Gl.CULL_FACE);
		gl.colorMask(true, true, true, true);
		this.forget();
		gl.useProgram(this.present);
		this.unit(0);
		gl.bindTexture(Gl.TEXTURE_2D, t.id);
		gl.bindSampler(0, null);
		this.unitTexture[0] = null;
		this.unitSampler[0] = null;
		gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.NEAREST); // without this a texture with one level counts as unfinished
		gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.NEAREST);
		gl.bindVertexArray(this.nothing);
		this.arrays.forget();
		gl.drawArrays(4, 0, 3);
		this.picture.end(gl);
		this.picture = new WebFence.Picture();
	}

	private void part(int type, String text) {
		WebGLShader s = this.gl.createShader(type);
		this.gl.shaderSource(s, "#version 300 es\nprecision highp float;\n" + text);
		this.gl.compileShader(s);
		this.gl.attachShader(this.present, s);
		this.gl.deleteShader(s);
	}

	@Override
	public GpuFence createFence() {
		this.outside();
		return new WebFence(this.gl, this.picture);
	}

	/** Browsers don't say how long the graphics card worked. */
	@Override
	public GpuQuery timerQueryBegin() {
		return new GpuQuery() {
			@Override
			public OptionalLong getValue() {
				return OptionalLong.of(0L);
			}

			@Override
			public void close() {
			}
		};
	}

	@Override
	public void timerQueryEnd(GpuQuery query) {
	}

	// ---- drawing

	void draw(WebPass pass, int base, int first, int count, VertexFormat.@Nullable IndexType type, int instances) {
		if (this.prepare(pass)) {
			this.draw(pass, base, first, count, type, pass.order, instances);
		}
	}

	<T> void drawAll(WebPass pass, Collection<RenderPass.Draw<T>> draws, @Nullable GpuBuffer order, VertexFormat.@Nullable IndexType type, T argument) {
		if (!this.prepare(pass)) {
			return;
		}
		WebProgram program = pass.program;
		RenderPass.UniformUploader uploader = (name, slice) -> {
			for (WebProgram.Block b : program.blocks) {
				if (b.name().equals(name)) {
					this.bindBlock(b, slice);
				}
			}
		};
		for (RenderPass.Draw<T> d : draws) {
			VertexFormat.IndexType t = d.indexType() != null ? d.indexType() : type != null ? type : VertexFormat.IndexType.SHORT;
			pass.setIndexBuffer(d.indexBuffer() == null ? order : d.indexBuffer(), t);
			pass.setVertexBuffer(d.slot(), d.vertexBuffer());
			BiConsumer<T, RenderPass.UniformUploader> values = d.uniformUploaderConsumer();
			if (values != null) {
				values.accept(argument, uploader);
			}
			this.draw(pass, 0, d.firstIndex(), d.indexCount(), t, pass.order, 1);
		}
	}

	/** See WebPass.lend. */
	void lend(WebPass pass, String block, GpuBufferSlice[] places, int from, int to, Runnable stroke) {
		if (!this.prepare(pass)) {
			return;
		}
		this.arrays.forget();
		for (int i = from; i < to; i++) {
			for (WebProgram.Block b : pass.program.blocks) {
				if (b.name().equals(block)) {
					this.bindBlock(b, places[i]);
				}
			}
			stroke.run();
		}
		this.gl.bindVertexArray(null);
	}

	private void draw(WebPass pass, int base, int first, int count, VertexFormat.@Nullable IndexType type, @Nullable WebBuffer order, int instances) {
		RenderPipeline info = pass.program.info;
		int mode = Gl.of(info.getVertexFormatMode());
		if (type == null) {
			this.arrays.bind(info.getVertexFormat(), pass.corners, 0); // the shader may count corners itself, so they keep their numbers
			if (instances > 1) {
				this.gl.drawArraysInstanced(mode, base, count, instances);
			} else {
				this.gl.drawArrays(mode, base, count);
			}
			return;
		}
		this.arrays.bind(info.getVertexFormat(), pass.corners, base);
		this.gl.bindBuffer(Gl.ELEMENT_ARRAY_BUFFER, order.handle);
		if (instances > 1) {
			this.gl.drawElementsInstanced(mode, count, Gl.of(type), first * type.bytes, instances);
		} else {
			this.gl.drawElements(mode, count, Gl.of(type), first * type.bytes);
		}
	}

	private static final Set<String> SHORT = new HashSet<>();

	private void bindBlock(WebProgram.Block block, GpuBufferSlice slice) {
		WebBuffer b = (WebBuffer)slice.buffer();
		int offset = (int)slice.offset(), length = (int)slice.length();
		if (block.size() > length) { // the card wants the whole block, also when the game wrote less
			length = Math.min(block.size(), b.room - offset);
			if (length < block.size() && SHORT.add(block.name())) {
				System.err.println("graphics: " + block.name() + " needs " + block.size() + " bytes, there are " + length);
			}
		}
		this.gl.bindBufferRange(Gl.UNIFORM_BUFFER, block.place(), b.handle, offset, length);
	}

	private boolean prepare(WebPass pass) {
		WebProgram p = pass.program;
		if (p == null || p.id == null) {
			return false;
		}
		this.state(p.info);
		boolean other = this.program != p;
		if (other) {
			this.program = p;
			this.gl.useProgram(p.id);
		}
		if (!p.told) {
			p.told = true;
			for (WebProgram.Picture s : p.pictures) {
				this.gl.uniform1i(s.location(), s.unit());
			}
			for (WebProgram.Listed l : p.lists) {
				this.gl.uniform1i(l.location, l.unit);
			}
		}
		for (WebProgram.Block b : p.blocks) {
			if (other || pass.changed.contains(b.name())) {
				GpuBufferSlice slice = pass.values.get(b.name());
				if (slice != null) {
					this.bindBlock(b, slice);
				}
			}
		}
		for (WebProgram.Listed l : p.lists) {
			GpuBufferSlice slice = pass.values.get(l.name);
			if (slice != null) {
				this.bindList(l, (WebBuffer)slice.buffer());
			}
		}
		for (WebProgram.Picture s : p.pictures) {
			WebPass.Bound bound = pass.pictures.get(s.name());
			if (bound != null) {
				this.bindPicture(s.unit(), bound);
			}
		}
		pass.changed.clear();
		if (pass.scissor.enabled()) {
			this.scissor(pass.scissor.x(), pass.scissor.y(), pass.scissor.width(), pass.scissor.height());
		} else {
			this.scissor(false);
		}
		return true;
	}

	private void bindPicture(int unit, WebPass.Bound bound) {
		WebTexture t = bound.view().texture();
		int base = bound.view().baseMipLevel(), max = base + bound.view().mipLevels() - 1;
		boolean bind = this.unitTexture[unit] != t;
		if (bind || t.base != base || t.max != max) {
			this.unit(unit);
			if (bind) {
				WebTexture before = this.unitTexture[unit];
				if (before != null && before.cube != t.cube) {
					this.gl.bindTexture(before.target(), null);
				}
				this.gl.bindTexture(t.target(), t.id);
				this.unitTexture[unit] = t;
			}
			if (t.base != base) {
				t.base = base;
				this.gl.texParameteri(t.target(), Gl.TEXTURE_BASE_LEVEL, base);
			}
			if (t.max != max) {
				t.max = max;
				this.gl.texParameteri(t.target(), Gl.TEXTURE_MAX_LEVEL, max);
			}
		}
		if (this.unitSampler[unit] != bound.sampler()) {
			this.unitSampler[unit] = bound.sampler();
			this.gl.bindSampler(unit, bound.sampler().id);
		}
	}

	/** Copies the buffer into a texture with 2048 numbers in a row, once for every new content. */
	private void bindList(WebProgram.Listed l, WebBuffer from) {
		GlContext gl = this.gl;
		this.unit(l.unit);
		if (l.texture == null) {
			l.texture = gl.createTexture();
		}
		this.unitTexture[l.unit] = null;
		if (this.unitSampler[l.unit] != null) {
			this.unitSampler[l.unit] = null;
			gl.bindSampler(l.unit, null);
		}
		gl.bindTexture(Gl.TEXTURE_2D, l.texture);
		if (l.from == from && l.version == from.version) {
			return;
		}
		int row = 1 << WebShaders.ROW_BITS, size = (int)from.size(), rows = size >> WebShaders.ROW_BITS, rest = size & row - 1;
		int height = rows + (rest > 0 ? 1 : 0);
		if (l.height < height) {
			l.height = height;
			gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.NEAREST);
			gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.NEAREST);
			gl.texImage2D(Gl.TEXTURE_2D, 0, 33329, row, height, 0, 36244, 5120, (ArrayBufferView)null);
		}
		this.unpack(row, 0, 0, 1);
		gl.bindBuffer(Gl.PIXEL_UNPACK_BUFFER, from.handle);
		if (rows > 0) {
			gl.texSubImageFrom(Gl.TEXTURE_2D, 0, 0, 0, row, rows, 36244, 5120, 0);
		}
		if (rest > 0) {
			gl.texSubImageFrom(Gl.TEXTURE_2D, 0, 0, rows, rest, 1, 36244, 5120, rows << WebShaders.ROW_BITS);
		}
		gl.bindBuffer(Gl.PIXEL_UNPACK_BUFFER, null);
		l.from = from;
		l.version = from.version;
	}

	private void state(RenderPipeline p) {
		if (this.state == p) {
			return;
		}
		this.state = p;
		GlContext gl = this.gl;
		if (p.getDepthTestFunction() != DepthTestFunction.NO_DEPTH_TEST) {
			gl.enable(Gl.DEPTH_TEST);
			gl.depthFunc(Gl.of(p.getDepthTestFunction()));
		} else {
			gl.disable(Gl.DEPTH_TEST);
		}
		if (p.isCull()) {
			gl.enable(Gl.CULL_FACE);
		} else {
			gl.disable(Gl.CULL_FACE);
		}
		if (p.getBlendFunction().isPresent()) {
			BlendFunction b = p.getBlendFunction().get();
			gl.enable(Gl.BLEND);
			gl.blendFuncSeparate(Gl.of(b.sourceColor()), Gl.of(b.destColor()), Gl.of(b.sourceAlpha()), Gl.of(b.destAlpha()));
		} else {
			gl.disable(Gl.BLEND);
		}
		gl.depthMask(p.isWriteDepth());
		gl.colorMask(p.isWriteColor(), p.isWriteColor(), p.isWriteColor(), p.isWriteAlpha());
		if (p.getDepthBiasConstant() == 0.0F && p.getDepthBiasScaleFactor() == 0.0F) {
			gl.disable(Gl.POLYGON_OFFSET_FILL);
		} else {
			gl.polygonOffset(p.getDepthBiasScaleFactor(), p.getDepthBiasConstant());
			gl.enable(Gl.POLYGON_OFFSET_FILL);
		}
	}
}
