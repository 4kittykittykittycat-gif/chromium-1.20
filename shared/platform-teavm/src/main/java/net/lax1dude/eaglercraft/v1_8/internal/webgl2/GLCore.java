package net.lax1dude.eaglercraft.v1_8.internal.webgl2;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;

import org.lwjgl.system.MemoryUtil;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.typedarrays.Uint8Array;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLRenderbuffer;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLTexture;
import org.teavm.jso.webgl.WebGLUniformLocation;
import org.teavm.jso.webgl.WebGLVertexArrayObject;

import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.teavm.EaglerFakeHeap;

/**
 * The OpenGL 3.2 calls the 1.20 versions make, on WebGL2. org.lwjgl.opengl.GL11 .. GL32C extend this
 * class, so the game's own GlStateManager works unchanged. Object names are ints that index a table.
 */
public class GLCore {

	private static final int GL_ARRAY_BUFFER = 34962, GL_ELEMENT_ARRAY_BUFFER = 34963;
	private static final int GL_TEXTURE_2D = 3553, GL_PROXY_TEXTURE_2D = 32868;
	private static final int GL_RED = 6403, GL_RGB = 6407, GL_RGBA = 6408, GL_LUMINANCE = 6409, GL_LUMINANCE_ALPHA = 6410, GL_RG = 33319;
	private static final int GL_UNSIGNED_BYTE = 5121, GL_FLOAT = 5126;
	private static final int GL_COLOR_LOGIC_OP = 3058;

	protected GLCore() {
	}

	/** What versions before 1.17 need on top, see FixedFunction. Null in all others, so that none of it is in their build. */
	interface Legacy {
		void cap(int cap, boolean on);

		void used();

		void deleted(ArrayList<FixedFunction.Shape> shapes);
	}

	static Legacy legacy;
	/** The game's own shader that is in use, or 0. */
	static int program;
	static int viewWidth, viewHeight;

	private static final class Table<T> {
		private final ArrayList<T> items = new ArrayList<>();
		private final ArrayList<Integer> free = new ArrayList<>();

		int add(T item) {
			if (!free.isEmpty()) {
				int i = free.remove(free.size() - 1);
				items.set(i, item);
				return i + 1;
			}
			items.add(item);
			return items.size();
		}

		T get(int name) {
			return name > 0 && name <= items.size() ? items.get(name - 1) : null;
		}

		int size() {
			return items.size();
		}

		T remove(int name) {
			T t = get(name);
			if (t != null) {
				items.set(name - 1, null);
				free.add(name - 1);
			}
			return t;
		}
	}

	/** Minecraft makes 100,000 buffers when a world opens and fills a few thousand, so the browser's part is made at the first use. */
	static final class Buf {
		ArrayList<FixedFunction.Shape> shapes;
		WebGLBuffer js;
		/** How many vertex arrays use this as their index buffer. */
		int uses;
		/** WebGL fixes a buffer as index or vertex data at the first bind. */
		int target;
		int size;
		ByteBuffer mapped;
	}

	private static final class Vao {
		WebGLVertexArrayObject js;
		Buf index;

		void setIndex(Buf b) {
			if (index != null) {
				index.uses--;
			}
			index = b;
			if (b != null) {
				b.uses++;
			}
		}
	}

	private static final class Tex {
		WebGLTexture js;
		/** What was set last, for the 8 settings of PARAMS. The game sets them again before every upload. */
		final int[] params = new int[8];
		int known;
	}

	private static int paramSlot(int pname) {
		return switch (pname) {
			case 10240 -> 0;
			case 10241 -> 1;
			case 10242 -> 2;
			case 10243 -> 3;
			case 32882 -> 4;
			case 33082 -> 5;
			case 33083 -> 6;
			case 33085 -> 7;
			default -> -1;
		};
	}

	private static final Tex[] bound = new Tex[32];
	static int unit;

	private static final class Shad {
		WebGLShader js;
		boolean fragment;
		String source = "";
	}

	private static final Table<Buf> buffers = new Table<>();
	private static final Table<Tex> textures = new Table<>();
	private static final Table<Shad> shaders = new Table<>();
	private static final Table<WebGLProgram> programs = new Table<>();
	private static final Table<Vao> vaos = new Table<>();
	private static final Table<WebGLFramebuffer> fbos = new Table<>();
	private static final Table<WebGLRenderbuffer> rbos = new Table<>();
	/** Locations are never reused: the game keeps them for as long as the program lives. */
	private static final Table<WebGLUniformLocation> uniforms = new Table<>();
	/** The game asks for a sampler's place at every single draw. Without this, each answer was kept forever. */
	private static final HashMap<Integer, HashMap<String, Integer>> uniformNames = new HashMap<>();

	private static void forgetUniforms(int program) {
		HashMap<String, Integer> names = uniformNames.remove(program);
		if (names != null) {
			for (int l : names.values()) {
				uniforms.remove(l + 1);
			}
		}
	}

	private static WebGL2RenderingContextExt gl;
	static Buf arrayBuffer;
	/** Index buffer binding belongs to the vertex array, as in GL. */
	private static final Vao noVao = new Vao();
	private static Vao vao = noVao;
	private static int packRowLength;
	private static int unpackRowLength, unpackSkipRows, unpackSkipPixels, unpackAlignment = 4;
	private static int proxyWidth;
	private static int maxTextureSize;
	static boolean logicOp;
	private static int blendSrcRGB = 1, blendDstRGB = 0, blendSrcA = 1, blendDstA = 0;
	private static boolean blendOn;
	private static WebGLFramebuffer readFbo;
	private static WebGLFramebuffer boundRead;
	public static long drawCalls;
	public static boolean checkErrors;

	public static WebGL2RenderingContextExt gl() {
		if (gl == null) {
			gl = PlatformRuntime.getWebGL2Context();
			if (gl == null) {
				throw new IllegalStateException("This browser has no WebGL2");
			}
			maxTextureSize = gl.getParameteri(3379);
			gl.pixelStorei(37441, 0); // no premultiplied alpha
			gl.disable(3024); // dither
		}
		return gl;
	}

	// ---- state

	private static boolean supported(int cap) {
		return switch (cap) {
			case 3042, 2884, 2929, 32823, 3089, 2960, 32926, 32928 -> true;
			default -> false;
		};
	}

	public static void glEnable(int cap) {
		if (legacy != null) {
			legacy.cap(cap, true);
		}
		if (cap == GL_COLOR_LOGIC_OP) {
			logicOp = true;
		} else if (supported(cap)) {
			if (cap == 3042) {
				blendOn = true;
			}
			gl().enable(cap);
		}
	}

	public static void glDisable(int cap) {
		if (legacy != null) {
			legacy.cap(cap, false);
		}
		if (cap == GL_COLOR_LOGIC_OP) {
			logicOp = false;
		} else if (supported(cap)) {
			if (cap == 3042) {
				blendOn = false;
			}
			gl().disable(cap);
		}
	}

	public static void glScissor(int x, int y, int w, int h) {
		gl().scissor(x, y, Math.max(0, w), Math.max(0, h));
	}

	public static void glDepthFunc(int f) {
		gl().depthFunc(f);
	}

	public static void glDepthMask(boolean b) {
		gl().depthMask(b);
	}

	public static void glBlendFunc(int s, int d) {
		glBlendFuncSeparate(s, d, s, d);
	}

	public static void glBlendFuncSeparate(int s, int d, int sa, int da) {
		blendSrcRGB = s;
		blendDstRGB = d;
		blendSrcA = sa;
		blendDstA = da;
		gl().blendFuncSeparate(s, d, sa, da);
	}

	public static void glBlendColor(float r, float g, float b, float a) {
		gl().blendColor(r, g, b, a);
	}

	/** Selected text, see glDrawElements. */
	static void invertOn() {
		gl().enable(3042);
		gl.blendColor(0.0F, 0.0F, 1.0F, 0.0F);
		gl.blendFuncSeparate(775, 32769, 0, 1);
	}

	static void invertOff() {
		gl.blendFuncSeparate(blendSrcRGB, blendDstRGB, blendSrcA, blendDstA);
		if (!blendOn) {
			gl.disable(3042);
		}
	}

	public static void glBlendEquation(int mode) {
		gl().blendEquation(mode);
	}

	/** Wireframe doesn't exist in WebGL. */
	public static void glPolygonMode(int face, int mode) {
	}

	public static void glPolygonOffset(float factor, float units) {
		gl().polygonOffset(factor, units);
	}

	/** Only used for selected text, see glDrawElements. */
	public static void glLogicOp(int op) {
	}

	public static void glViewport(int x, int y, int w, int h) {
		viewWidth = Math.max(1, w);
		viewHeight = Math.max(1, h);
		gl().viewport(x, y, Math.max(0, w), Math.max(0, h));
	}

	public static void glColorMask(boolean r, boolean g, boolean b, boolean a) {
		gl().colorMask(r, g, b, a);
	}

	public static void glStencilFunc(int f, int ref, int mask) {
		gl().stencilFunc(f, ref, mask);
	}

	public static void glStencilMask(int m) {
		gl().stencilMask(m);
	}

	public static void glStencilOp(int a, int b, int c) {
		gl().stencilOp(a, b, c);
	}

	public static void glClearDepth(double d) {
		gl().clearDepth((float) d);
	}

	public static void glClearColor(float r, float g, float b, float a) {
		gl().clearColor(r, g, b, a);
	}

	public static void glClearStencil(int s) {
		gl().clearStencil(s);
	}

	public static void glClear(int mask) {
		gl().clear(mask);
	}

	/** Reading the error waits for the graphics process, so it is off unless ?glcheck is set. */
	public static int glGetError() {
		return checkErrors ? gl().getError() : 0;
	}

	public static String glGetString(int name) {
		return switch (name) {
			case 7936 -> rendererInfo(gl(), 37445, 7936);
			case 7937 -> rendererInfo(gl(), 37446, 7937);
			case 7938 -> "3.2 (WebGL 2.0)";
			case 35724 -> "1.50";
			default -> "";
		};
	}

	@JSBody(params = { "gl", "ext", "plain" }, script = "try { var e = gl.getExtension('WEBGL_debug_renderer_info');"
			+ " return '' + gl.getParameter(e ? ext : plain); } catch (x) { return 'unknown'; }")
	private static native String rendererInfo(JSObject gl, int ext, int plain);

	public static int glGetInteger(int name) {
		gl();
		return switch (name) {
			case 3379 -> maxTextureSize;
			case 34930, 35660, 35661 -> 16;
			default -> gl.getParameteri(name);
		};
	}

	// ---- textures

	public static int glGenTextures() {
		Tex t = new Tex();
		t.js = gl().createTexture();
		return textures.add(t);
	}

	public static void glGenTextures(int[] out) {
		for (int i = 0; i < out.length; i++) {
			out[i] = glGenTextures();
		}
	}

	public static void glDeleteTextures(int name) {
		Tex t = textures.remove(name);
		if (t != null) {
			gl().deleteTexture(t.js);
			for (int i = 0; i < bound.length; i++) {
				if (bound[i] == t) {
					bound[i] = null;
				}
			}
		}
	}

	public static void glDeleteTextures(int[] names) {
		for (int n : names) {
			glDeleteTextures(n);
		}
	}

	public static void glActiveTexture(int name) {
		unit = name - 33984;
		gl().activeTexture(name);
	}

	public static void glBindTexture(int target, int name) {
		Tex t = textures.get(name);
		if (target == 3553) {
			bound[unit] = t;
		}
		gl().bindTexture(target, t == null ? null : t.js);
	}

	public static void glTexParameteri(int target, int pname, int value) {
		int slot = paramSlot(pname);
		Tex t = target == 3553 && slot >= 0 ? bound[unit] : null;
		if (t != null) {
			if ((t.known & 1 << slot) != 0 && t.params[slot] == value) {
				return;
			}
			t.known |= 1 << slot;
			t.params[slot] = value;
		}
		switch (pname) {
			case 10242, 10243 -> gl().texParameteri(target, pname, value == 10496 ? 33071 : value);
			case 10240, 10241, 32882, 33084, 33085, 34892, 34893 -> gl().texParameteri(target, pname, value);
			case 33082, 33083 -> gl().texParameterf(target, pname, value);
			default -> {
				// LOD bias and swizzles don't exist in WebGL2
			}
		}
	}

	public static void glTexParameterf(int target, int pname, float value) {
		glTexParameteri(target, pname, (int) value);
	}

	public static int glGetTexLevelParameteri(int target, int level, int pname) {
		return target == GL_PROXY_TEXTURE_2D ? proxyWidth : 0;
	}

	private static int channels(int format) {
		return switch (format) {
			case GL_RGBA -> 4;
			case GL_RGB -> 3;
			case GL_RG, GL_LUMINANCE_ALPHA -> 2;
			default -> 1;
		};
	}

	public static void glTexImage2D(int target, int level, int internal, int w, int h, int border, int format, int type, IntBuffer data) {
		if (target == GL_PROXY_TEXTURE_2D) {
			gl();
			proxyWidth = Math.max(w, h) <= maxTextureSize ? w : 0;
			return;
		}
		if (internal == 32841 || internal == 32843) { // GL_INTENSITY: letters of a ttf font in 1.16.5 and older
			gl().texImage2D(target, level, GL_LUMINANCE_ALPHA, w, h, 0, GL_LUMINANCE_ALPHA, 5121, (Uint8Array) null);
			markIntensity(gl());
			return;
		}
		int in = internal, f = format, t = type;
		switch (internal) {
			case GL_RGBA -> in = 32856;
			case GL_RGB -> in = 32849;
			case GL_RG, GL_LUMINANCE_ALPHA -> in = 33323;
			case GL_RED, GL_LUMINANCE -> in = 33321;
			case 6402 -> in = 36012; // DEPTH_COMPONENT32F
			default -> {
			}
		}
		switch (in) {
			case 32856 -> f = GL_RGBA;
			case 32849 -> f = GL_RGB;
			case 33323 -> f = GL_RG;
			case 33321 -> f = GL_RED;
			case 36012 -> {
				f = 6402;
				t = GL_FLOAT;
			}
			default -> {
			}
		}
		if (data == null) {
			gl().texImage2D(target, level, in, w, h, 0, f, t, (Uint8Array) null);
		} else {
			gl().texImage2D(target, level, in, w, h, 0, f, t, bytes(MemoryUtil.memByteBuffer(data)));
		}
	}

	public static void glTexSubImage2D(int target, int level, int x, int y, int w, int h, int format, int type, long pointer) {
		if (pointer == 0L || w <= 0 || h <= 0) {
			return;
		}
		int c = channels(format);
		int row = unpackRowLength > 0 ? unpackRowLength : w;
		int stride = (row * c + unpackAlignment - 1) / unpackAlignment * unpackAlignment;
		// Send only the rows this upload reads. Skips are applied here, so WebGL gets none.
		long from = pointer + (long) unpackSkipRows * stride + (long) unpackSkipPixels * c;
		int len = stride * (h - 1) + w * c;
		if (format == GL_LUMINANCE && isIntensity(gl())) { // one number for red, green, blue and alpha. WebGL has only "one for the color and one for alpha"
			ByteBuffer one = EaglerFakeHeap.slice(from, len);
			int wide = (row * 2 + unpackAlignment - 1) / unpackAlignment * unpackAlignment;
			byte[] two = new byte[wide * (h - 1) + w * 2];
			for (int r = 0; r < h; r++) {
				for (int i = 0; i < w; i++) {
					two[r * wide + i * 2] = two[r * wide + i * 2 + 1] = one.get(one.position() + r * stride + i);
				}
			}
			gl().texSubImage2D(target, level, x, y, w, h, GL_LUMINANCE_ALPHA, type, bytes(ByteBuffer.wrap(two)));
			return;
		}
		gl().texSubImage2D(target, level, x, y, w, h, uploadFormat(format), type, bytes(EaglerFakeHeap.slice(from, len)));
	}

	public static void glTexSubImage2D(int target, int level, int x, int y, int w, int h, int format, int type, IntBuffer data) {
		gl().texSubImage2D(target, level, x, y, w, h, uploadFormat(format), type, bytes(MemoryUtil.memByteBuffer(data)));
	}

	private static int uploadFormat(int f) {
		return f == GL_LUMINANCE ? GL_RED : f == GL_LUMINANCE_ALPHA ? GL_RG : f;
	}

	static Uint8Array bytes(ByteBuffer b) {
		Int8Array i = Int8Array.fromJavaBuffer(b);
		return Uint8Array.create(i.getBuffer(), i.getByteOffset(), i.getLength());
	}

	public static void glPixelStorei(int name, int value) {
		switch (name) {
			case 3314 -> {
				if (unpackRowLength != value) {
					unpackRowLength = value;
					gl().pixelStorei(3314, value);
				}
			}
			case 3315 -> unpackSkipRows = value;
			case 3316 -> unpackSkipPixels = value;
			case 3317 -> {
				// 3 channel images ask for alignment 3, which GL itself refuses too
				int v = value == 1 || value == 2 || value == 4 || value == 8 ? value : 1;
				if (unpackAlignment != v) {
					unpackAlignment = v;
					gl().pixelStorei(3317, v);
				}
			}
			case 3330 -> packRowLength = value;
			default -> {
			}
		}
	}

	public static void glCopyTexSubImage2D(int target, int level, int xo, int yo, int x, int y, int w, int h) {
		gl().copyTexSubImage2D(target, level, xo, yo, x, y, w, h);
	}

	/** WebGL can only read RGBA from a framebuffer, so other formats are read as RGBA and squeezed. */
	private static void readInto(int x, int y, int w, int h, int format, ByteBuffer out) {
		int c = channels(format);
		Uint8Array px = Uint8Array.create(w * h * 4);
		gl().readPixels(x, y, w, h, GL_RGBA, GL_UNSIGNED_BYTE, px);
		int row = packRowLength > 0 ? packRowLength : w;
		int base = out.position();
		for (int j = 0; j < h; j++) {
			int o = base + j * row * c;
			int p = j * w * 4;
			for (int i = 0; i < w; i++, p += 4) {
				for (int k = 0; k < c; k++) {
					out.put(o++, (byte) px.get(p + k));
				}
			}
		}
	}

	public static void glReadPixels(int x, int y, int w, int h, int format, int type, ByteBuffer out) {
		if (format != 6402) { // depth can't be read back
			readInto(x, y, w, h, format, out);
		}
	}

	public static void glReadPixels(int x, int y, int w, int h, int format, int type, long pointer) {
		if (format != 6402) {
			int row = packRowLength > 0 ? packRowLength : w;
			readInto(x, y, w, h, format, EaglerFakeHeap.slice(pointer, row * h * channels(format)));
		}
	}

	@JSBody(params = "gl", script = "return gl.getParameter(32873);")
	private static native WebGLTexture boundTexture(JSObject gl);

	@JSBody(params = "gl", script = "gl.getParameter(gl.TEXTURE_BINDING_2D).eoIntensity = true;")
	private static native void markIntensity(JSObject gl);

	@JSBody(params = "gl", script = "var t = gl.getParameter(gl.TEXTURE_BINDING_2D); return !!t && !!t.eoIntensity;")
	private static native boolean isIntensity(JSObject gl);

	/** The game always passes an image of exactly the texture's size, and keeps that size in the slice. */
	public static void glGetTexImage(int target, int level, int format, int type, long pointer) {
		int bytes = EaglerFakeHeap.resolveBase(pointer).capacity() - EaglerFakeHeap.offsetOf(pointer);
		int w = net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.textureWidth; // WebGL can't tell a texture's size
		glGetTexImage(level, format, pointer, w, bytes / channels(format) / Math.max(1, w));
	}

	private static void glGetTexImage(int level, int format, long pointer, int w, int h) {
		WebGLTexture t = boundTexture(gl());
		if (t == null || w <= 0 || h <= 0) {
			return;
		}
		if (readFbo == null) {
			readFbo = gl.createFramebuffer();
		}
		gl.bindFramebuffer(36008, readFbo);
		gl.framebufferTexture2D(36008, 36064, GL_TEXTURE_2D, t, level);
		int saved = packRowLength;
		packRowLength = 0;
		try {
			glReadPixels(0, 0, w, h, format, GL_UNSIGNED_BYTE, pointer);
		} finally {
			packRowLength = saved;
			gl.framebufferTexture2D(36008, 36064, GL_TEXTURE_2D, null, 0);
			gl.bindFramebuffer(36008, boundRead);
		}
	}

	public static void glDrawPixels(int w, int h, int format, int type, long pointer) {
	}

	// ---- framebuffers

	public static int glGenFramebuffers() {
		return fbos.add(gl().createFramebuffer());
	}

	public static int glGenRenderbuffers() {
		return rbos.add(gl().createRenderbuffer());
	}

	public static void glDeleteFramebuffers(int name) {
		WebGLFramebuffer f = fbos.remove(name);
		if (f != null) {
			if (f == boundRead) {
				boundRead = null;
			}
			gl().deleteFramebuffer(f);
		}
	}

	public static void glDeleteRenderbuffers(int name) {
		WebGLRenderbuffer r = rbos.remove(name);
		if (r != null) {
			gl().deleteRenderbuffer(r);
		}
	}

	public static void glBindFramebuffer(int target, int name) {
		WebGLFramebuffer f = fbos.get(name);
		if (target != 36009) {
			boundRead = f;
		}
		gl().bindFramebuffer(target, f);
	}

	public static void glBindRenderbuffer(int target, int name) {
		gl().bindRenderbuffer(target, rbos.get(name));
	}

	public static void glRenderbufferStorage(int target, int format, int w, int h) {
		gl().renderbufferStorage(target, format == 6402 ? 36012 : format, w, h);
	}

	public static void glFramebufferRenderbuffer(int target, int attachment, int rbTarget, int name) {
		gl().framebufferRenderbuffer(target, attachment, rbTarget, rbos.get(name));
	}

	public static void glFramebufferTexture2D(int target, int attachment, int texTarget, int name, int level) {
		Tex t = textures.get(name);
		gl().framebufferTexture2D(target, attachment, texTarget, t == null ? null : t.js, level);
	}

	public static int glCheckFramebufferStatus(int target) {
		return gl().checkFramebufferStatus(target);
	}

	public static void glBlitFramebuffer(int a, int b, int c, int d, int e, int f, int g, int h, int mask, int filter) {
		gl().blitFramebuffer(a, b, c, d, e, f, g, h, mask, (mask & 256) != 0 ? 9728 : filter);
	}

	// ---- buffers

	public static int glGenBuffers() {
		return buffers.add(new Buf());
	}

	public static void glDeleteBuffers(int name) {
		Buf b = buffers.remove(name);
		if (b != null) {
			if (arrayBuffer == b) {
				arrayBuffer = null;
			}
			if (b.uses > 0) {
				noVao.setIndex(noVao.index == b ? null : noVao.index);
				for (int i = 1; i <= vaos.size() && b.uses > 0; i++) {
					Vao v = vaos.get(i);
					if (v != null && v.index == b) {
						v.setIndex(null);
					}
				}
			}
			if (b.shapes != null && legacy != null) {
				legacy.deleted(b.shapes);
			}
			if (b.js != null) {
				gl().deleteBuffer(b.js);
			}
		}
	}

	private static Buf bound(int target) {
		return target == GL_ELEMENT_ARRAY_BUFFER ? vao.index : arrayBuffer;
	}

	public static void glBindBuffer(int target, int name) {
		Buf b = buffers.get(name);
		if (b != null) {
			if (b.target == 0) {
				b.target = target;
			} else if (b.target != target) {
				// GL allows this and WebGL doesn't. The game only does it to empty a buffer before deleting it.
				b = null;
			}
		}
		if (b != null && b.js == null) {
			b.js = gl().createBuffer();
		}
		gl().bindBuffer(target, b == null ? null : b.js);
		if (target == GL_ELEMENT_ARRAY_BUFFER) {
			vao.setIndex(b);
		} else {
			arrayBuffer = b;
		}
	}

	public static void glBufferData(int target, ByteBuffer data, int usage) {
		Buf b = bound(target);
		if (b != null) {
			b.size = data.remaining();
			gl().bufferData(target, bytes(data), usage);
		}
	}

	public static void glBufferData(int target, long size, int usage) {
		Buf b = bound(target);
		if (b != null) {
			b.size = (int) size;
			gl().bufferData(target, (int) size, usage);
		}
	}

	/** Browser memory can't be mapped: hand out plain memory, and upload it on unmap. */
	public static ByteBuffer glMapBuffer(int target, int access) {
		Buf b = bound(target);
		if (b == null) {
			return null;
		}
		b.mapped = ByteBuffer.allocate(b.size).order(ByteOrder.LITTLE_ENDIAN);
		return b.mapped;
	}

	public static boolean glUnmapBuffer(int target) {
		Buf b = bound(target);
		if (b != null && b.mapped != null) {
			b.mapped.clear();
			gl().bufferSubData(target, 0, bytes(b.mapped));
			b.mapped = null;
		}
		return true;
	}

	public static int glGenVertexArrays() {
		return vaos.add(new Vao());
	}

	public static void glBindVertexArray(int name) {
		Vao v = vaos.get(name);
		if (v != null && v.js == null) {
			v.js = gl().createVertexArray();
		}
		vao = v == null ? noVao : v;
		gl().bindVertexArray(vao.js);
	}

	public static void glDeleteVertexArrays(int name) {
		Vao v = vaos.remove(name);
		if (v != null) {
			v.setIndex(null);
			if (vao == v) {
				vao = noVao;
			}
			if (v.js != null) {
				gl().deleteVertexArray(v.js);
			}
		}
	}

	public static void glVertexAttribPointer(int i, int size, int type, boolean norm, int stride, long offset) {
		gl().vertexAttribPointer(i, size, type, norm, stride, (int) offset);
	}

	public static void glVertexAttribIPointer(int i, int size, int type, int stride, long offset) {
		gl().vertexAttribIPointer(i, size, type, stride, (int) offset);
	}

	public static void glEnableVertexAttribArray(int i) {
		gl().enableVertexAttribArray(i);
	}

	public static void glDisableVertexAttribArray(int i) {
		gl().disableVertexAttribArray(i);
	}

	public static void glDrawElements(int mode, int count, int type, long offset) {
		drawCalls++;
		if (!logicOp) {
			gl().drawElements(mode, count, type, (int) offset);
			return;
		}
		// Selected text is the only user: blue "or" the opposite of what is behind. That is 1-r, 1-g and full blue,
		// drawn in white (the color input switched off) with blending: white * (1 - behind) + behind * (0, 0, 1).
		gl().enable(3042);
		gl.disableVertexAttribArray(1);
		gl.vertexAttrib4f(1, 1.0F, 1.0F, 1.0F, 1.0F);
		gl.blendColor(0.0F, 0.0F, 1.0F, 0.0F);
		gl.blendFuncSeparate(775, 32769, 0, 1);
		gl.drawElements(mode, count, type, (int) offset);
		gl.enableVertexAttribArray(1);
		gl.blendFuncSeparate(blendSrcRGB, blendDstRGB, blendSrcA, blendDstA);
		if (!blendOn) {
			gl.disable(3042);
		}
	}

	// ---- shaders

	public static int glCreateShader(int type) {
		Shad s = new Shad();
		s.js = gl().createShader(type);
		s.fragment = type == 35632;
		return shaders.add(s);
	}

	public static void nglShaderSource(int shader, int count, long strings, long lengths) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < count; i++) {
			sb.append(MemoryUtil.memUTF8(MemoryUtil.memGetAddress(strings + i * 8L)));
		}
		MemoryUtil.nmemFree(strings);
		Shad s = shaders.get(shader);
		s.source = ShaderES.translate(sb.toString(), s.fragment);
		gl().shaderSource(s.js, s.source);
	}

	/** 1.16.5 and older. */
	public static void glShaderSource(int shader, CharSequence text) {
		Shad s = shaders.get(shader);
		s.source = ShaderES.translate(text.toString(), s.fragment);
		gl().shaderSource(s.js, s.source);
	}

	public static void glCompileShader(int shader) {
		gl().compileShader(shaders.get(shader).js);
	}

	public static int glGetShaderi(int shader, int pname) {
		return pname == 35713 ? gl().getShaderParameterb(shaders.get(shader).js, pname) ? 1 : 0
				: gl().getShaderParameteri(shaders.get(shader).js, pname);
	}

	public static String glGetShaderInfoLog(int shader, int max) {
		Shad s = shaders.get(shader);
		return ShaderES.explain(gl().getShaderInfoLog(s.js), s.source);
	}

	public static void glDeleteShader(int shader) {
		Shad s = shaders.remove(shader);
		if (s != null) {
			gl().deleteShader(s.js);
		}
	}

	public static int glCreateProgram() {
		return programs.add(gl().createProgram());
	}

	public static void glDeleteProgram(int p) {
		WebGLProgram js = programs.remove(p);
		if (js != null) {
			forgetUniforms(p);
			gl().deleteProgram(js);
		}
	}

	public static void glAttachShader(int p, int shader) {
		gl().attachShader(programs.get(p), shaders.get(shader).js);
	}

	public static void glLinkProgram(int p) {
		if (legacy != null) {
			gl().bindAttribLocation(programs.get(p), 0, "Position"); // the first vertex array is the position, see FixedFunction
		}
		forgetUniforms(p); // linking moves them
		gl().linkProgram(programs.get(p));
	}

	public static int glGetProgrami(int p, int pname) {
		return pname == 35714 ? gl().getProgramParameterb(programs.get(p), pname) ? 1 : 0
				: gl().getProgramParameteri(programs.get(p), pname);
	}

	public static String glGetProgramInfoLog(int p, int max) {
		String s = gl().getProgramInfoLog(programs.get(p));
		return s == null ? "" : s;
	}

	public static void glUseProgram(int p) {
		program = p;
		if (legacy != null) {
			legacy.used();
			if (p == 0) {
				return; // the next draw brings its own
			}
		}
		gl().useProgram(programs.get(p));
	}

	public static void glBindAttribLocation(int p, int index, CharSequence name) {
		gl().bindAttribLocation(programs.get(p), index, name.toString());
	}

	public static int glGetAttribLocation(int p, CharSequence name) {
		return gl().getAttribLocation(programs.get(p), name.toString());
	}

	public static int glGetUniformLocation(int p, CharSequence name) {
		HashMap<String, Integer> names = uniformNames.computeIfAbsent(p, k -> new HashMap<>());
		String n = name.toString();
		Integer known = names.get(n);
		if (known == null) {
			WebGLUniformLocation l = gl().getUniformLocation(programs.get(p), n);
			known = l == null ? -1 : uniforms.add(l) - 1; // a place can be 0, a name in Table can't
			names.put(n, known);
		}
		return known;
	}

	private static WebGLUniformLocation loc(int l) {
		return uniforms.get(l + 1);
	}

	private static final Float32Array[] FLOATS = new Float32Array[17];
	private static final Int32Array[] INTS = new Int32Array[17];

	private static Float32Array floats(FloatBuffer b, int unit) {
		int n = b.remaining() / unit * unit;
		Float32Array a;
		if (n <= 16) {
			a = FLOATS[n];
			if (a == null) {
				a = FLOATS[n] = Float32Array.create(n);
			}
		} else {
			a = Float32Array.create(n);
		}
		int p = b.position();
		for (int i = 0; i < n; i++) {
			a.set(i, b.get(p + i));
		}
		return a;
	}

	private static Int32Array ints(IntBuffer b, int unit) {
		int n = b.remaining() / unit * unit;
		Int32Array a;
		if (n <= 16) {
			a = INTS[n];
			if (a == null) {
				a = INTS[n] = Int32Array.create(n);
			}
		} else {
			a = Int32Array.create(n);
		}
		int p = b.position();
		for (int i = 0; i < n; i++) {
			a.set(i, b.get(p + i));
		}
		return a;
	}

	public static void glUniform1i(int l, int v) {
		gl().uniform1i(loc(l), v);
	}

	public static void glUniform1iv(int l, IntBuffer b) {
		gl().uniform1iv(loc(l), ints(b, 1));
	}

	public static void glUniform2iv(int l, IntBuffer b) {
		gl().uniform2iv(loc(l), ints(b, 2));
	}

	public static void glUniform3iv(int l, IntBuffer b) {
		gl().uniform3iv(loc(l), ints(b, 3));
	}

	public static void glUniform4iv(int l, IntBuffer b) {
		gl().uniform4iv(loc(l), ints(b, 4));
	}

	public static void glUniform1fv(int l, FloatBuffer b) {
		gl().uniform1fv(loc(l), floats(b, 1));
	}

	public static void glUniform2fv(int l, FloatBuffer b) {
		gl().uniform2fv(loc(l), floats(b, 2));
	}

	public static void glUniform3fv(int l, FloatBuffer b) {
		gl().uniform3fv(loc(l), floats(b, 3));
	}

	public static void glUniform4fv(int l, FloatBuffer b) {
		gl().uniform4fv(loc(l), floats(b, 4));
	}

	public static void glUniformMatrix2fv(int l, boolean transpose, FloatBuffer b) {
		gl().uniformMatrix2fv(loc(l), transpose, floats(b, 4));
	}

	public static void glUniformMatrix3fv(int l, boolean transpose, FloatBuffer b) {
		gl().uniformMatrix3fv(loc(l), transpose, floats(b, 9));
	}

	public static void glUniformMatrix4fv(int l, boolean transpose, FloatBuffer b) {
		gl().uniformMatrix4fv(loc(l), transpose, floats(b, 16));
	}

	// ---- timer queries: not offered (GLCapabilities says so)

	public static int glGenQueries() {
		return 0;
	}

	public static void glBeginQuery(int target, int id) {
	}

	public static void glEndQuery(int target) {
	}

	public static void glDeleteQueries(int id) {
	}

	public static int glGetQueryObjecti(int id, int pname) {
		return 1;
	}
}
