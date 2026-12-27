package net.lax1dude.eaglercraft.v1_8.gpu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.LogicOp;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.minecraft.util.ARGB;
import org.lwjgl.system.MemoryUtil;
import org.teavm.jso.typedarrays.ArrayBufferView;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLTexture;
import org.teavm.jso.webgl.WebGLVertexArrayObject;

/** Everything that is drawn or copied. Settings are only sent when they really change: each call out of the game costs time. */
final class WebEncoder implements CommandEncoder {

	private static final int UNITS = 16;
	final WebDevice device;
	private final Gl2 gl;
	private boolean inPass;
	private RenderPipeline pipeline;
	private WebProgram program;
	private int unit = -1;
	/** Whose texture is in every unit: a WebTexture or a WebBuffer. Not the WebGLTexture itself: TeaVM writes a wrong type into arrays of browser objects, and Chrome refuses the whole game (B-901). */
	private final Object[] bound = new Object[UNITS];
	private int scissorOn = -1, scissorX, scissorY, scissorW = -1, scissorH;
	private int viewW = -1, viewH;
	private int depthTest = -1, depthFunc = -1, depthMask = -1, colorMask = -1, cull = -1, blend = -1, offset = -1;
	private int blend1 = -1, blend2, blend3, blend4;
	private WebGLProgram present;
	private WebGLVertexArrayObject presentVao;
	static long draws;

	WebEncoder(WebDevice device) {
		this.device = device;
		this.gl = device.gl;
	}

	// ---- settings

	private void toggle(int name, boolean on) {
		if (on) {
			this.gl.enable(name);
		} else {
			this.gl.disable(name);
		}
	}

	private void scissor(boolean on) {
		int v = on ? 1 : 0;
		if (this.scissorOn != v) {
			this.scissorOn = v;
			this.toggle(3089, on);
		}
	}

	private void scissor(int x, int y, int w, int h) {
		this.scissor(true);
		if (this.scissorX != x || this.scissorY != y || this.scissorW != w || this.scissorH != h) {
			this.gl.scissor(this.scissorX = x, this.scissorY = y, this.scissorW = w, this.scissorH = h);
		}
	}

	private void viewport(int w, int h) {
		if (this.viewW != w || this.viewH != h) {
			this.gl.viewport(0, 0, this.viewW = w, this.viewH = h);
		}
	}

	private void depthTest(boolean on) {
		int v = on ? 1 : 0;
		if (this.depthTest != v) {
			this.depthTest = v;
			this.toggle(2929, on);
		}
	}

	private void depthMask(boolean on) {
		int v = on ? 1 : 0;
		if (this.depthMask != v) {
			this.depthMask = v;
			this.gl.depthMask(on);
		}
	}

	private void colorMask(boolean color, boolean alpha) {
		int v = (color ? 1 : 0) | (alpha ? 2 : 0);
		if (this.colorMask != v) {
			this.colorMask = v;
			this.gl.colorMask(color, color, color, alpha);
		}
	}

	private void cull(boolean on) {
		int v = on ? 1 : 0;
		if (this.cull != v) {
			this.cull = v;
			this.toggle(2884, on);
		}
	}

	private void blend(boolean on) {
		int v = on ? 1 : 0;
		if (this.blend != v) {
			this.blend = v;
			this.toggle(3042, on);
		}
	}

	private void blend(int a, int b, int c, int d) {
		this.blend(true);
		if (this.blend1 != a || this.blend2 != b || this.blend3 != c || this.blend4 != d) {
			this.gl.blendFuncSeparate(this.blend1 = a, this.blend2 = b, this.blend3 = c, this.blend4 = d);
		}
	}

	private void unit(int u) {
		if (this.unit != u) {
			this.unit = u;
			this.gl.activeTexture(33984 + u);
		}
	}

	/** A texture is gone, and its place may be used by another one. */
	void forgetTexture(Object t) {
		for (int i = 0; i < UNITS; i++) {
			if (this.bound[i] == t) {
				this.bound[i] = null;
			}
		}
	}

	void forgetProgram() {
		this.program = null;
		this.pipeline = null;
	}

	/** Uploads have a unit of their own, so they never take away what a program uses. */
	void bindForUpload(WebTexture t) {
		this.unit(UNITS - 1);
		if (this.bound[UNITS - 1] != t) {
			this.gl.bindTexture(t.target, t.js);
			this.bound[UNITS - 1] = t;
		}
	}

	private void outsidePass() {
		if (this.inPass) {
			throw new IllegalStateException("Close the existing render pass before performing additional commands");
		}
	}

	private static WebTexture open(GpuTexture t, String what) {
		if (t.isClosed()) {
			throw new IllegalStateException(what + " texture is closed");
		}

		return (WebTexture)t;
	}

	// ---- passes

	@Override
	public RenderPass createRenderPass(Supplier<String> label, GpuTextureView color, OptionalInt clearColor) {
		return this.createRenderPass(label, color, clearColor, null, OptionalDouble.empty());
	}

	@Override
	public RenderPass createRenderPass(Supplier<String> label, GpuTextureView color, OptionalInt clearColor, GpuTextureView depth, OptionalDouble clearDepth) {
		this.outsidePass();
		if (color.isClosed() || depth != null && depth.isClosed()) {
			throw new IllegalStateException("A texture of render pass " + label.get() + " is closed");
		}

		this.inPass = true;
		this.gl.bindFramebuffer(36160, ((WebTexture)color.texture()).framebuffer(depth == null ? null : (WebTexture)depth.texture(), color.baseMipLevel()));
		this.clear(clearColor.isPresent(), clearColor.orElse(0), depth != null && clearDepth.isPresent(), clearDepth.orElse(0.0));
		this.viewport(color.getWidth(0), color.getHeight(0));
		return new WebPass(this);
	}

	void passEnded() {
		this.inPass = false;
	}

	private void clear(boolean color, int argb, boolean depth, double value) {
		if (color || depth) {
			this.scissor(false);
			this.clearHere(color, argb, depth, value);
		}
	}

	private void clearHere(boolean color, int argb, boolean depth, double value) {
		if (color) {
			this.colorMask(true, true);
			this.gl.clearColor(ARGB.redFloat(argb), ARGB.greenFloat(argb), ARGB.blueFloat(argb), ARGB.alphaFloat(argb));
		}

		if (depth) {
			this.depthMask(true);
			this.gl.clearDepth((float)value);
		}

		this.gl.clear((color ? 16384 : 0) | (depth ? 256 : 0));
		this.pipeline = null; // the masks are different now
	}

	@Override
	public void clearColorTexture(GpuTexture color, int argb) {
		this.outsidePass();
		this.gl.bindFramebuffer(36160, open(color, "Color").framebuffer(null, 0));
		this.clear(true, argb, false, 0.0);
	}

	@Override
	public void clearColorAndDepthTextures(GpuTexture color, int argb, GpuTexture depth, double value) {
		this.outsidePass();
		this.gl.bindFramebuffer(36160, open(color, "Color").framebuffer(open(depth, "Depth"), 0));
		this.clear(true, argb, true, value);
	}

	@Override
	public void clearColorAndDepthTextures(GpuTexture color, int argb, GpuTexture depth, double value, int x, int y, int width, int height) {
		this.outsidePass();
		this.gl.bindFramebuffer(36160, open(color, "Color").framebuffer(open(depth, "Depth"), 0));
		this.scissor(x, y, width, height);
		this.clearHere(true, argb, true, value);
	}

	@Override
	public void clearDepthTexture(GpuTexture depth, double value) {
		this.outsidePass();
		this.gl.bindFramebuffer(36160, open(depth, "Depth").framebuffer(null, 0));
		this.clear(false, 0, true, value);
	}

	// ---- drawing

	/** Sets everything a draw call needs. False: its shaders don't work, nothing is drawn. */
	boolean prepare(WebPass pass) {
		WebProgram p = pass.program;
		if (p == null || p.js == null) {
			return false;
		}

		this.apply(p.info);
		boolean other = this.program != p;
		if (other) {
			p.use(this.gl);
			this.program = p;
		}

		for (WebProgram.Block b : p.blocks) {
			if (other || pass.dirty.contains(b.name())) {
				GpuBufferSlice slice = pass.uniforms.get(b.name());
				if (slice != null) {
					this.bindBlock(b, slice);
				}
			}
		}

		pass.dirty.clear();
		for (WebProgram.Sampler s : p.samplers) {
			if (s.texels() != null) {
				GpuBufferSlice slice = pass.uniforms.get(s.name());
				if (slice != null) {
					this.bindTexels(s.unit(), (WebBuffer)slice.buffer(), WebTexture.internalFormat(s.texels()), WebTexture.format(s.texels()), WebTexture.type(s.texels()));
				}

				continue;
			}

			WebTexture.View view = pass.samplers.get(s.name());
			if (view != null) {
				WebTexture t = view.texture();
				if (view.isClosed()) {
					throw new IllegalStateException("Sampler " + s.name() + " (" + t.getLabel() + ") has been closed!");
				}

				this.unit(s.unit());
				if (this.bound[s.unit()] != t) {
					this.gl.bindTexture(t.target, t.js);
					this.bound[s.unit()] = t;
				}

				t.settings(view.baseMipLevel(), view.baseMipLevel() + view.mipLevels() - 1);
			}
		}

		if (pass.scissor) {
			this.scissor(pass.x, pass.y, pass.width, pass.height);
		} else {
			this.scissor(false);
		}

		return true;
	}

	/** WebGL needs the whole block, also when the game wrote less. */
	void bindBlock(WebProgram.Block b, GpuBufferSlice slice) {
		WebBuffer buffer = (WebBuffer)slice.buffer();
		buffer.check();
		this.gl.bindBufferRange(35345, b.binding(), buffer.js, slice.offset(), Math.min(Math.max(b.need(), slice.length()), buffer.capacity - slice.offset()));
	}

	/** The buffer's content as a picture. The card copies it itself. */
	private void bindTexels(int unit, WebBuffer buffer, int internal, int format, int type) {
		buffer.check();
		this.unit(unit);
		if (buffer.texels == null) {
			buffer.texels = this.gl.createTexture();
			buffer.texelRows = (buffer.size() + WebShaders.TEXELS - 1) / WebShaders.TEXELS;
			this.bound[unit] = buffer;
			this.gl.bindTexture(3553, buffer.texels);
			this.gl.texImage2D(3553, 0, internal, WebShaders.TEXELS, buffer.texelRows, 0, format, type, (ArrayBufferView)null);
			this.gl.texParameteri(3553, 10241, 9728);
			this.gl.texParameteri(3553, 10240, 9728);
		} else if (this.bound[unit] != buffer) {
			this.bound[unit] = buffer;
			this.gl.bindTexture(3553, buffer.texels);
		}

		if (buffer.texelsVersion != buffer.version) {
			buffer.texelsVersion = buffer.version;
			this.unpack(0, 0, 0, 1);
			this.gl.bindBuffer(35052, buffer.js);
			int rows = buffer.size() / WebShaders.TEXELS, rest = buffer.size() % WebShaders.TEXELS;
			if (rows > 0) {
				this.gl.texSubImage2D(3553, 0, 0, 0, WebShaders.TEXELS, rows, format, type, 0);
			}

			if (rest > 0) {
				this.gl.texSubImage2D(3553, 0, 0, rows, rest, 1, format, type, rows * WebShaders.TEXELS);
			}

			this.gl.bindBuffer(35052, null);
		}
	}

	private void apply(RenderPipeline p) {
		if (this.pipeline == p) {
			return;
		}

		this.pipeline = p;
		boolean test = p.getDepthTestFunction() != DepthTestFunction.NO_DEPTH_TEST;
		this.depthTest(test);
		if (test) {
			int func = switch (p.getDepthTestFunction()) {
				case NO_DEPTH_TEST -> 519;
				case EQUAL_DEPTH_TEST -> 514;
				case LEQUAL_DEPTH_TEST -> 515;
				case LESS_DEPTH_TEST -> 513;
				case GREATER_DEPTH_TEST -> 516;
			};
			if (this.depthFunc != func) {
				this.gl.depthFunc(this.depthFunc = func);
			}
		}

		this.cull(p.isCull());
		if (p.getBlendFunction().isPresent()) {
			BlendFunction b = p.getBlendFunction().get();
			this.blend(factor(b.sourceColor()), factor(b.destColor()), factor(b.sourceAlpha()), factor(b.destAlpha()));
		} else {
			this.blend(false);
		}

		this.depthMask(p.isWriteDepth());
		this.colorMask(p.isWriteColor(), p.isWriteAlpha());
		boolean push = p.getDepthBiasConstant() != 0.0F || p.getDepthBiasScaleFactor() != 0.0F;
		if (push) {
			this.gl.polygonOffset(p.getDepthBiasScaleFactor(), p.getDepthBiasConstant());
		}

		if (this.offset != (push ? 1 : 0)) {
			this.offset = push ? 1 : 0;
			this.toggle(32823, push);
		}
	}

	void draw(WebPass pass, int baseVertex, int firstIndex, int count, VertexFormat.IndexType type, int instances) {
		draws++;
		RenderPipeline p = pass.program.info;
		if (pass.vertices == null) {
			throw new IllegalStateException("Missing vertex buffer at slot 0");
		}

		pass.vertices.check();
		if (type != null) {
			pass.indices.check();
		}

		this.device.vertexArrays.use(p.getVertexFormat(), pass.vertices, type == null ? 0 : baseVertex, type == null ? null : pass.indices);
		boolean highlight = p.getColorLogic() == LogicOp.OR_REVERSE;
		if (highlight) {
			// Selected text: blue "or" the opposite of what is behind, which WebGL can't do. That is 1-r, 1-g and full blue, drawn in
			// white (the color input switched off) with blending: white * (1 - behind) + behind * (0, 0, 1).
			this.gl.disableVertexAttribArray(1);
			this.gl.vertexAttrib4f(1, 1.0F, 1.0F, 1.0F, 1.0F);
			this.gl.blendColor(0.0F, 0.0F, 1.0F, 0.0F);
			this.blend(775, 32769, 0, 1);
		}

		int mode = switch (p.getVertexFormatMode()) {
			case LINES, TRIANGLES, QUADS -> 4;
			case LINE_STRIP, TRIANGLE_STRIP -> 5;
			case DEBUG_LINES -> 1;
			case DEBUG_LINE_STRIP -> 3;
			case TRIANGLE_FAN -> 6;
		};
		if (type == null) {
			this.gl.drawArrays(mode, baseVertex, count);
		} else {
			int kind = type == VertexFormat.IndexType.SHORT ? 5123 : 5125;
			if (instances > 1) {
				this.gl.drawElementsInstanced(mode, count, kind, firstIndex * type.bytes, instances);
			} else {
				this.gl.drawElements(mode, count, kind, firstIndex * type.bytes);
			}
		}

		if (highlight) {
			this.gl.enableVertexAttribArray(1);
			this.pipeline = null;
		}
	}

	private static int factor(SourceFactor f) {
		return switch (f) {
			case CONSTANT_ALPHA -> 32771;
			case CONSTANT_COLOR -> 32769;
			case DST_ALPHA -> 772;
			case DST_COLOR -> 774;
			case ONE -> 1;
			case ONE_MINUS_CONSTANT_ALPHA -> 32772;
			case ONE_MINUS_CONSTANT_COLOR -> 32770;
			case ONE_MINUS_DST_ALPHA -> 773;
			case ONE_MINUS_DST_COLOR -> 775;
			case ONE_MINUS_SRC_ALPHA -> 771;
			case ONE_MINUS_SRC_COLOR -> 769;
			case SRC_ALPHA -> 770;
			case SRC_ALPHA_SATURATE -> 776;
			case SRC_COLOR -> 768;
			case ZERO -> 0;
		};
	}

	private static int factor(DestFactor f) {
		return switch (f) {
			case CONSTANT_ALPHA -> 32771;
			case CONSTANT_COLOR -> 32769;
			case DST_ALPHA -> 772;
			case DST_COLOR -> 774;
			case ONE -> 1;
			case ONE_MINUS_CONSTANT_ALPHA -> 32772;
			case ONE_MINUS_CONSTANT_COLOR -> 32770;
			case ONE_MINUS_DST_ALPHA -> 773;
			case ONE_MINUS_DST_COLOR -> 775;
			case ONE_MINUS_SRC_ALPHA -> 771;
			case ONE_MINUS_SRC_COLOR -> 769;
			case SRC_ALPHA -> 770;
			case SRC_COLOR -> 768;
			case ZERO -> 0;
		};
	}

	// ---- buffers

	@Override
	public void writeToBuffer(GpuBufferSlice slice, ByteBuffer data) {
		this.outsidePass();
		if (data.remaining() > slice.length()) {
			throw new IllegalArgumentException("Can't write " + data.remaining() + " bytes into a slice of " + slice.length());
		}

		if (data.hasRemaining()) {
			((WebBuffer)slice.buffer()).write(slice.offset(), data);
		}
	}

	@Override
	public GpuBuffer.MappedView mapBuffer(GpuBuffer buffer, boolean read, boolean write) {
		return this.mapBuffer(buffer.slice(), read, write);
	}

	@Override
	public GpuBuffer.MappedView mapBuffer(GpuBufferSlice slice, boolean read, boolean write) {
		this.outsidePass();
		return ((WebBuffer)slice.buffer()).map(slice.offset(), slice.length(), read, write);
	}

	@Override
	public void copyToBuffer(GpuBufferSlice from, GpuBufferSlice to) {
		this.outsidePass();
		WebBuffer a = (WebBuffer)from.buffer(), b = (WebBuffer)to.buffer();
		a.check();
		b.check();
		if (from.length() != to.length()) {
			throw new IllegalArgumentException("Can't copy " + from.length() + " bytes to a slice of " + to.length());
		}

		b.version++;
		if ((a.target == WebBuffer.ELEMENTS) != (b.target == WebBuffer.ELEMENTS) || to.offset() + to.length() > b.capacity) {
			// WebGL never copies between an index buffer and another kind (26.2: black menus on real graphics cards)
			ByteBuffer copy = GpuMemory.take(from.length());
			a.bind();
			this.gl.getBufferSubData(a.target, from.offset(), GpuMemory.signed(copy), 0, from.length());
			b.write(to.offset(), copy);
			GpuMemory.giveBack(copy);
			return;
		}

		this.gl.bindBuffer(36662, a.js);
		this.gl.bindBuffer(36663, b.js);
		this.gl.copyBufferSubData(36662, 36663, from.offset(), to.offset(), from.length());
	}

	// ---- textures

	private void unpack(int row, int skipPixels, int skipRows, int alignment) {
		this.gl.pixelStorei(3314, row);
		this.gl.pixelStorei(3316, skipPixels);
		this.gl.pixelStorei(3315, skipRows);
		this.gl.pixelStorei(3317, alignment);
	}

	@Override
	public void writeToTexture(GpuTexture texture, NativeImage image) {
		if (image.getWidth() != texture.getWidth(0) || image.getHeight() != texture.getHeight(0)) {
			throw new IllegalArgumentException("Cannot replace texture of size " + texture.getWidth(0) + "x" + texture.getHeight(0) + " with image of size " + image.getWidth() + "x" + image.getHeight());
		}

		this.writeToTexture(texture, image, 0, 0, 0, 0, texture.getWidth(0), texture.getHeight(0), 0, 0);
	}

	@Override
	public void writeToTexture(GpuTexture texture, NativeImage image, int mip, int layer, int x, int y, int width, int height, int fromX, int fromY) {
		if (fromX + width > image.getWidth() || fromY + height > image.getHeight()) {
			throw new IllegalArgumentException("Copy source (" + image.getWidth() + "x" + image.getHeight() + ") is too small for " + width + "x" + height + " from " + fromX + "," + fromY);
		}

		// only the rows this upload reads
		int c = image.format().components(), row = image.getWidth() * c;
		if (width > 0 && height > 0) {
			ByteBuffer data = MemoryUtil.memByteBuffer(image.getPointer() + (long)fromY * row + (long)fromX * c, row * (height - 1) + width * c);
			this.upload(texture, data, image.format(), image.getWidth(), mip, layer, x, y, width, height);
		}
	}

	@Override
	public void writeToTexture(GpuTexture texture, IntBuffer data, NativeImage.Format format, int mip, int layer, int x, int y, int width, int height) {
		if (width * height > data.remaining()) {
			throw new IllegalArgumentException("Copy would overrun the source buffer (" + data.remaining() + " left, but copy is " + width + "x" + height + ")");
		}

		this.upload(texture, MemoryUtil.memByteBuffer(data), format, width, mip, layer, x, y, width, height);
	}

	private void upload(GpuTexture texture, ByteBuffer data, NativeImage.Format format, int row, int mip, int layer, int x, int y, int width, int height) {
		this.outsidePass();
		WebTexture t = open(texture, "Destination");
		if (mip < 0 || mip >= t.getMipLevels() || x + width > t.getWidth(mip) || y + height > t.getHeight(mip)) {
			throw new IllegalArgumentException(width + "x" + height + " at " + x + "," + y + " (mip level " + mip + ") doesn't fit into " + t.getLabel());
		}

		this.bindForUpload(t);
		ByteBuffer own = null;
		int components = format.components();
		if (format == NativeImage.Format.RGB) { // WebGL doesn't add the missing alpha itself
			own = GpuMemory.take(width * height * 4);
			for (int j = 0, to = 0; j < height; j++) {
				for (int i = 0, from = j * row * 3; i < width; i++) {
					own.put(to++, data.get(from++)).put(to++, data.get(from++)).put(to++, data.get(from++)).put(to++, (byte)-1);
				}
			}

			data = own;
			row = width;
			components = 4;
		}

		this.unpack(row, 0, 0, components == 3 ? 1 : components);
		int outside = switch (format) {
			case RGBA, RGB -> 6408;
			case LUMINANCE_ALPHA -> 33319;
			case LUMINANCE -> 6403;
		};
		this.gl.texSubImage2D(t.target == 34067 ? WebDevice.CUBE[layer % 6] : 3553, mip, x, y, width, height, outside, 5121, GpuMemory.unsigned(data));
		if (own != null) {
			GpuMemory.giveBack(own);
		}
	}

	@Override
	public void copyTextureToBuffer(GpuTexture texture, GpuBuffer buffer, int offset, Runnable done, int mip) {
		this.copyTextureToBuffer(texture, buffer, offset, done, mip, 0, 0, texture.getWidth(mip), texture.getHeight(mip));
	}

	@Override
	public void copyTextureToBuffer(GpuTexture texture, GpuBuffer buffer, int offset, Runnable done, int mip, int x, int y, int width, int height) {
		this.outsidePass();
		WebTexture t = open(texture, "Source");
		WebBuffer b = (WebBuffer)buffer;
		b.check();
		this.gl.bindFramebuffer(36160, t.framebuffer(null, mip));
		this.gl.bindBuffer(35051, b.js);
		this.gl.pixelStorei(3330, width);
		this.gl.pixelStorei(3333, t.getFormat().pixelSize());
		this.gl.readPixels(x, y, width, height, WebTexture.format(t.getFormat()), WebTexture.type(t.getFormat()), offset);
		this.gl.bindBuffer(35051, null);
		b.version++;
		RenderSystem.queueFencedTask(done);
	}

	@Override
	public void copyTextureToTexture(GpuTexture from, GpuTexture to, int mip, int toX, int toY, int fromX, int fromY, int width, int height) {
		this.outsidePass();
		WebGLFramebuffer a = open(from, "Source").framebuffer(null, mip), b = open(to, "Destination").framebuffer(null, mip);
		this.scissor(false);
		this.gl.bindFramebuffer(36008, a);
		this.gl.bindFramebuffer(36009, b);
		this.gl.blitFramebuffer(fromX, fromY, fromX + width, fromY + height, toX, toY, toX + width, toY + height, from.getFormat().hasDepthAspect() ? 256 : 16384, 9728);
	}

	// ---- the finished picture

	private WebGLShader small(int type, String source) {
		WebGLShader s = this.gl.createShader(type);
		this.gl.shaderSource(s, "#version 300 es\nprecision highp float;\nprecision highp sampler2D;\n" + source);
		this.gl.compileShader(s);
		return s;
	}

	/** Draws the picture on the page. Copying it there does nothing in some browsers (26.2). */
	@Override
	public void presentTexture(GpuTextureView view) {
		this.outsidePass();
		if (this.present == null) {
			this.present = this.gl.createProgram();
			this.gl.attachShader(this.present, this.small(35633, "void main() { gl_Position = vec4(vec2((gl_VertexID << 1) & 2, gl_VertexID & 2) * 2.0 - 1.0, 0.0, 1.0); }"));
			this.gl.attachShader(this.present, this.small(35632, "uniform sampler2D picture;\nout vec4 color;\nvoid main() { color = vec4(texelFetch(picture, ivec2(gl_FragCoord.xy), 0).rgb, 1.0); }"));
			this.gl.linkProgram(this.present);
			this.presentVao = this.gl.createVertexArray();
		}

		WebTexture t = open(view.texture(), "Color");
		this.gl.bindFramebuffer(36160, null);
		this.viewport(view.getWidth(0), view.getHeight(0));
		this.scissor(false);
		this.depthTest(false);
		this.blend(false);
		this.cull(false);
		this.colorMask(true, true);
		this.forgetProgram();
		this.unit(0);
		if (this.bound[0] != t) {
			this.bound[0] = t;
			this.gl.bindTexture(3553, t.js);
		}

		t.settings(0, t.getMipLevels() - 1);
		this.gl.useProgram(this.present);
		this.device.vertexArrays.unbind();
		this.gl.bindVertexArray(this.presentVao);
		this.gl.drawArrays(4, 0, 3);
		this.gl.bindVertexArray(null);
	}

	@Override
	public GpuFence createFence() {
		return new WebFence(this.gl);
	}
}
