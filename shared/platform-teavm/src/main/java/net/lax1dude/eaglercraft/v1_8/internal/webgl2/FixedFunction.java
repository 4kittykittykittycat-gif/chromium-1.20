package net.lax1dude.eaglercraft.v1_8.internal.webgl2;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;

import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.typedarrays.Uint16Array;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLUniformLocation;
import org.teavm.jso.webgl.WebGLVertexArrayObject;

import net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted;

/**
 * The old part of OpenGL, for Minecraft 1.16.5 and older: matrices, fog, light, alpha test, vertices from the game's own memory
 * and quads. WebGL has none of it. Here are only the states and the drawing, the shaders come from {@link FixedShaders}.
 * Nothing in here reads anything back from the graphics card.
 */
public final class FixedFunction implements GLCore.Legacy {

	/** The number of the next matrix. Before IT, which takes numbers when it is made: 0 means "a program has none yet". */
	private static int versions = 1;
	public static final FixedFunction IT = new FixedFunction();

	private static final int UNITS = FixedShaders.UNITS, ALL_UNITS = 12;

	/** Made at the first call of something in GL11 or GL13 that only old versions use. From then on GLCore tells it about every state. */
	private FixedFunction() {
		GLCore.legacy = this;
		for (int i = 0; i < ALL_UNITS; i++) {
			env[i] = FixedShaders.newEnv();
			envId[i] = -1;
			texture[i] = new Stack(4);
			planes[i] = new float[16];
			coord[i] = new float[] { 0.0F, 0.0F };
		}
	}

	// ---- matrices

	/** Every value a matrix ever had gets its own number, and a pop brings the old number back. So a program knows what it has already. */
	private static final class Stack {
		float[][] m;
		int[] version;
		int top;

		Stack(int size) {
			m = new float[size][16];
			version = new int[size];
			identity(m[0]);
			version[0] = versions++;
		}

		void push() {
			if (++top == m.length) {
				m = java.util.Arrays.copyOf(m, top * 2);
				version = java.util.Arrays.copyOf(version, top * 2);
				for (int i = top; i < m.length; i++) {
					m[i] = new float[16];
				}
			}
			System.arraycopy(m[top - 1], 0, m[top], 0, 16);
			version[top] = version[top - 1];
		}

		void pop() {
			if (top > 0) {
				top--;
			}
		}

		float[] now() {
			return m[top];
		}

		void changed() {
			version[top] = versions++;
		}
	}

	private static void identity(float[] m) {
		for (int i = 0; i < 16; i++) {
			m[i] = i % 5 == 0 ? 1.0F : 0.0F;
		}
	}

	private static final float[] TMP = new float[16];

	/** out = a * b, column by column. out may be a or b. */
	private static void multiply(float[] a, float[] b, float[] out) {
		for (int c = 0; c < 16; c += 4) {
			float x = b[c], y = b[c + 1], z = b[c + 2], w = b[c + 3];
			TMP[c] = a[0] * x + a[4] * y + a[8] * z + a[12] * w;
			TMP[c + 1] = a[1] * x + a[5] * y + a[9] * z + a[13] * w;
			TMP[c + 2] = a[2] * x + a[6] * y + a[10] * z + a[14] * w;
			TMP[c + 3] = a[3] * x + a[7] * y + a[11] * z + a[15] * w;
		}
		System.arraycopy(TMP, 0, out, 0, 16);
	}

	private final Stack modelView = new Stack(32), projection = new Stack(4);
	private final Stack[] texture = new Stack[ALL_UNITS];
	private int matrixMode = 5888;
	private final float[] arg = new float[16];

	private Stack stack() {
		return matrixMode == 5889 ? projection : matrixMode == 5890 ? texture[GLCore.unit] : modelView;
	}

	public void matrixMode(int mode) {
		matrixMode = mode;
	}

	public void loadIdentity() {
		Stack s = stack();
		identity(s.now());
		s.changed();
	}

	public void push() {
		stack().push();
	}

	public void pop() {
		stack().pop();
	}

	private void multiplyBy(float[] by) {
		Stack s = stack();
		multiply(s.now(), by, s.now());
		s.changed();
	}

	public void multiply(FloatBuffer b) {
		int p = b.position();
		for (int i = 0; i < 16; i++) {
			arg[i] = b.get(p + i);
		}
		multiplyBy(arg);
	}

	public void translate(float x, float y, float z) {
		Stack s = stack();
		float[] m = s.now();
		for (int i = 0; i < 4; i++) {
			m[12 + i] += m[i] * x + m[4 + i] * y + m[8 + i] * z;
		}
		s.changed();
	}

	public void scale(float x, float y, float z) {
		Stack s = stack();
		float[] m = s.now();
		for (int i = 0; i < 4; i++) {
			m[i] *= x;
			m[4 + i] *= y;
			m[8 + i] *= z;
		}
		s.changed();
	}

	public void rotate(float degrees, float x, float y, float z) {
		float len = (float) Math.sqrt(x * x + y * y + z * z);
		if (len == 0.0F) {
			return;
		}
		x /= len;
		y /= len;
		z /= len;
		double a = Math.toRadians(degrees);
		float c = (float) Math.cos(a), s = (float) Math.sin(a), n = 1.0F - c;
		identity(arg);
		arg[0] = x * x * n + c;
		arg[1] = y * x * n + z * s;
		arg[2] = x * z * n - y * s;
		arg[4] = x * y * n - z * s;
		arg[5] = y * y * n + c;
		arg[6] = y * z * n + x * s;
		arg[8] = x * z * n + y * s;
		arg[9] = y * z * n - x * s;
		arg[10] = z * z * n + c;
		multiplyBy(arg);
	}

	public void ortho(double l, double r, double b, double t, double n, double f) {
		identity(arg);
		arg[0] = (float) (2.0 / (r - l));
		arg[5] = (float) (2.0 / (t - b));
		arg[10] = (float) (-2.0 / (f - n));
		arg[12] = (float) (-(r + l) / (r - l));
		arg[13] = (float) (-(t + b) / (t - b));
		arg[14] = (float) (-(f + n) / (f - n));
		multiplyBy(arg);
	}

	public void getFloats(int name, FloatBuffer out) {
		float[] m = name == 2982 ? modelView.now() : name == 2983 ? projection.now() : name == 2984 ? texture[GLCore.unit].now() : null;
		if (m != null) {
			int p = out.position();
			for (int i = 0; i < 16; i++) {
				out.put(p + i, m[i]);
			}
		}
	}

	// ---- states

	private static final int ALPHA = 1, LIGHTING = 2, LIGHT0 = 4, LIGHT1 = 8, COLOR_MATERIAL = 16, FOG = 32;
	/** These belong to WebGL itself. They are only kept here for glPushAttrib. */
	private static final int[] REAL = { 3042, 2884, 2929, 32823, 3089, 2960, 3058 };
	private int caps, real;
	private final boolean[] textured = new boolean[ALL_UNITS];
	private final int[] generated = new int[ALL_UNITS];
	private final int[][] env = new int[ALL_UNITS][];
	private final int[] envId = new int[ALL_UNITS];
	private final float[][] planes = new float[ALL_UNITS][];
	private int alphaFunc = 519;
	private float alphaRef;
	private int fogMode = 2048;
	private float fogDensity = 1.0F, fogStart, fogEnd = 1.0F;
	private final float[] fogColor = new float[4];
	/** Where light 0 and 1 are, their colors, and the light from everywhere. */
	private final float[] light = { 0, 0, 1, 0, 0, 1, 1, 1, 1, 0, 0, 0, 0.2F, 0.2F, 0.2F };
	private final float[] ambient = new float[6], modelAmbient = { 0.2F, 0.2F, 0.2F }, diffuse = { 1, 1, 1, 0, 0, 0 };
	private int fogVersion = 1, lightVersion = 1, genVersion = 1;
	private float lineWidth = 1.0F;

	@Override
	public void cap(int cap, boolean on) {
		int bit = switch (cap) {
			case 3008 -> ALPHA;
			case 2896 -> LIGHTING;
			case 16384 -> LIGHT0;
			case 16385 -> LIGHT1;
			case 2903 -> COLOR_MATERIAL;
			case 2912 -> FOG;
			default -> 0;
		};
		if (bit != 0) {
			caps = on ? caps | bit : caps & ~bit;
			if ((bit & (LIGHT0 | LIGHT1)) != 0) {
				lightVersion++;
			}
		} else if (cap == 3553) {
			textured[GLCore.unit] = on;
		} else if (cap >= 3168 && cap <= 3171) {
			int g = 1 << cap - 3168;
			generated[GLCore.unit] = on ? generated[GLCore.unit] | g : generated[GLCore.unit] & ~g;
			genVersion++;
		} else {
			for (int i = 0; i < REAL.length; i++) {
				if (REAL[i] == cap) {
					real = on ? real | 1 << i : real & ~(1 << i);
				}
			}
		}
	}

	public void alphaFunc(int func, float ref) {
		alphaFunc = func;
		alphaRef = ref;
	}

	public void fog(int name, float value) {
		switch (name) {
			case 2917 -> fogMode = (int) value;
			case 2914 -> fogDensity = value;
			case 2915 -> fogStart = value;
			case 2916 -> fogEnd = value;
			default -> {
				return;
			}
		}
		fogVersion++;
	}

	public void fogColor(int name, float[] value) {
		if (name == 2918) {
			System.arraycopy(value, 0, fogColor, 0, 4);
			fogVersion++;
		}
	}

	/** The light's place is moved by the matrix of now, as in OpenGL. The game only has lights that are endlessly far away. */
	public void light(int which, int name, FloatBuffer v) {
		int l = which - 16384, p = v.position();
		if (l < 0 || l > 1) {
			return;
		}
		float x = v.get(p), y = v.get(p + 1), z = v.get(p + 2);
		switch (name) {
			case 4611 -> {
				float[] m = modelView.now();
				float a = m[0] * x + m[4] * y + m[8] * z, b = m[1] * x + m[5] * y + m[9] * z, c = m[2] * x + m[6] * y + m[10] * z;
				float len = (float) Math.sqrt(a * a + b * b + c * c);
				len = len == 0.0F ? 1.0F : len;
				light[l * 3] = a / len;
				light[l * 3 + 1] = b / len;
				light[l * 3 + 2] = c / len;
			}
			case 4609 -> {
				diffuse[l * 3] = x;
				diffuse[l * 3 + 1] = y;
				diffuse[l * 3 + 2] = z;
			}
			case 4608 -> {
				ambient[l * 3] = x;
				ambient[l * 3 + 1] = y;
				ambient[l * 3 + 2] = z;
			}
			default -> {
				return; // nothing shines in this game
			}
		}
		lightVersion++;
	}

	public void lightModel(int name, FloatBuffer v) {
		if (name == 2899) {
			for (int i = 0; i < 3; i++) {
				modelAmbient[i] = v.get(v.position() + i);
			}
			lightVersion++;
		}
	}

	public void texEnv(int target, int name, int value) {
		int slot = target == 8960 ? FixedShaders.envSlot(name) : -1;
		int u = GLCore.unit;
		if (slot >= 0 && env[u][slot] != value) {
			env[u][slot] = value;
			envId[u] = -1;
		}
	}

	/** Only "from the eye" (9216) is used, for the End portal. */
	public void texGenPlane(int coordinate, int name, FloatBuffer v) {
		if (name != 9474) {
			return;
		}
		// the plane goes through the inverse of the matrix of now
		float[] inv = new float[16];
		if (!invert(modelView.now(), inv)) {
			return;
		}
		int at = (coordinate - 8192) * 4, p = v.position();
		for (int c = 0; c < 4; c++) {
			planes[GLCore.unit][at + c] = v.get(p) * inv[c * 4] + v.get(p + 1) * inv[c * 4 + 1] + v.get(p + 2) * inv[c * 4 + 2] + v.get(p + 3) * inv[c * 4 + 3];
		}
		genVersion++;
	}

	private static boolean invert(float[] m, float[] out) {
		double[][] a = new double[4][8];
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 4; c++) {
				a[r][c] = m[c * 4 + r];
			}
			a[r][4 + r] = 1.0;
		}
		for (int i = 0; i < 4; i++) {
			int best = i;
			for (int r = i + 1; r < 4; r++) {
				if (Math.abs(a[r][i]) > Math.abs(a[best][i])) {
					best = r;
				}
			}
			if (Math.abs(a[best][i]) < 1.0E-12) {
				return false;
			}
			double[] row = a[best];
			a[best] = a[i];
			a[i] = row;
			double by = row[i];
			for (int c = 0; c < 8; c++) {
				row[c] /= by;
			}
			for (int r = 0; r < 4; r++) {
				if (r != i) {
					double f = a[r][i];
					for (int c = 0; c < 8; c++) {
						a[r][c] -= f * row[c];
					}
				}
			}
		}
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 4; c++) {
				out[c * 4 + r] = (float) a[r][4 + c];
			}
		}
		return true;
	}

	public void lineWidth(float w) {
		lineWidth = w;
	}

	private record Saved(int mask, int caps, int real, boolean[] textured, int[] generated, int[][] env, float[] light, float[] ambient, float[] modelAmbient, float[] diffuse) {
	}

	private final ArrayList<Saved> saved = new ArrayList<>();

	public void pushAttrib(int mask) {
		int[][] e = new int[ALL_UNITS][];
		for (int i = 0; i < ALL_UNITS; i++) {
			e[i] = env[i].clone();
		}
		saved.add(new Saved(mask, caps, real, textured.clone(), generated.clone(), e, light.clone(), ambient.clone(), modelAmbient.clone(), diffuse.clone()));
	}

	public void popAttrib() {
		if (saved.isEmpty()) {
			return;
		}
		Saved s = saved.remove(saved.size() - 1);
		if ((s.mask & 8192) != 0) {
			caps = s.caps;
			System.arraycopy(s.textured, 0, textured, 0, ALL_UNITS);
			System.arraycopy(s.generated, 0, generated, 0, ALL_UNITS);
			for (int i = 0; i < REAL.length; i++) {
				boolean on = (s.real & 1 << i) != 0;
				if (on != ((real & 1 << i) != 0)) {
					if (on) {
						GLCore.glEnable(REAL[i]);
					} else {
						GLCore.glDisable(REAL[i]);
					}
				}
			}
			genVersion++;
		}
		if ((s.mask & 64) != 0) {
			int mine = LIGHTING | LIGHT0 | LIGHT1 | COLOR_MATERIAL;
			caps = caps & ~mine | s.caps & mine;
			System.arraycopy(s.light, 0, light, 0, light.length);
			System.arraycopy(s.ambient, 0, ambient, 0, ambient.length);
			System.arraycopy(s.modelAmbient, 0, modelAmbient, 0, 3);
			System.arraycopy(s.diffuse, 0, diffuse, 0, diffuse.length);
		}
		if ((s.mask & 262144) != 0) {
			for (int i = 0; i < ALL_UNITS; i++) {
				env[i] = s.env[i];
				envId[i] = -1;
			}
		}
		lightVersion++;
	}

	// ---- vertices. The places in the shader: 0 position, 1 color, 2 to 4 the texture layers, 5 normal

	private static final int PLACES = 6;
	private final boolean[] array = new boolean[PLACES];
	private final int[] type = new int[PLACES];
	private final long[] pointer = new long[PLACES];
	private final int[] stride = new int[PLACES];
	private GLCore.Buf buffer;
	private int clientUnit;
	/** What a vertex without its own color, texture place or normal gets, and what WebGL has already. */
	private final float[] color = { 1, 1, 1, 1 }, normal = { 0, 0, 1 };
	private final float[][] coord = new float[ALL_UNITS][];
	private final float[][] constant = new float[PLACES][];

	private int place(int name) {
		return switch (name) {
			case 32884 -> 0;
			case 32886 -> 1;
			case 32885 -> 5;
			case 32888 -> clientUnit < UNITS ? 2 + clientUnit : -1;
			default -> -1;
		};
	}

	public void clientUnit(int name) {
		clientUnit = name - 33984;
	}

	public void clientState(int name, boolean on) {
		int p = place(name);
		if (p >= 0) {
			array[p] = on;
		}
	}

	public void pointer(int name, int size, int kind, int step, long at) {
		int p = place(name);
		if (p < 0) {
			return;
		}
		type[p] = kind;
		pointer[p] = at;
		stride[p] = step;
		if (p == 0) {
			buffer = GLCore.arrayBuffer;
		}
	}

	public void color(float r, float g, float b, float a) {
		color[0] = r;
		color[1] = g;
		color[2] = b;
		color[3] = a;
	}

	public void normal(float x, float y, float z) {
		normal[0] = x;
		normal[1] = y;
		normal[2] = z;
	}

	public void coord(int name, float u, float v) {
		float[] c = coord[name - 33984];
		c[0] = u;
		c[1] = v;
	}

	private static int size(int place) {
		return place == 0 || place == 5 ? 3 : place == 1 ? 4 : 2;
	}

	/** The whole layout in one number: for each place whether it is there, its type and where it starts, and the size of a vertex. */
	private long layout(long base) {
		long l = stride[0];
		boolean fits = stride[0] > 0 && stride[0] < 64;
		for (int p = 0; p < PLACES; p++) {
			if (array[p]) {
				long at = pointer[p] - base;
				int k = switch (type[p]) {
					case 5126 -> 0;
					case 5121 -> 1;
					case 5120 -> 2;
					case 5122 -> 3;
					default -> 4;
				};
				fits &= at >= 0L && at < 64L && k < 4 && stride[p] == stride[0];
				l |= (1L | k << 1 | at << 3) << 6 + p * 9;
			}
		}
		if (!fits) {
			throw new IllegalStateException("A vertex format that isn't known: " + java.util.Arrays.toString(type) + " " + java.util.Arrays.toString(stride) + " " + java.util.Arrays.toString(pointer) + " from " + base);
		}
		return l;
	}

	static final class Shape {
		final long layout;
		final WebGLVertexArrayObject js;
		/** Which numbers for the corners of quads are in it: 0 none yet, 1 short, 2 long. */
		int index;

		Shape(long layout, WebGLVertexArrayObject js) {
			this.layout = layout;
			this.js = js;
		}
	}

	private static WebGL2RenderingContextExt gl() {
		return GLCore.gl();
	}

	private static final int[] KINDS = { 5126, 5121, 5120, 5122 };

	private static void attribute(int location, int place, long layout, int step, int more) {
		int bits = (int) (layout >> 6 + place * 9 & 511L);
		if ((bits & 1) != 0) {
			gl().enableVertexAttribArray(location);
			gl().vertexAttribPointer(location, size(place), KINDS[bits >> 1 & 3], place == 1 || place == 5, step, (bits >> 3) + more);
		}
	}

	/** Leaves it bound. */
	private static Shape shape(long layout, WebGLBuffer from) {
		Shape s = new Shape(layout, gl().createVertexArray());
		gl().bindVertexArray(s.js);
		gl().bindBuffer(34962, from);
		for (int p = 0; p < PLACES; p++) {
			attribute(p, p, layout, (int) (layout & 63L), 0);
		}
		return s;
	}

	@Override
	public void deleted(ArrayList<Shape> shapes) {
		for (Shape s : shapes) {
			if (s == bound) {
				bound = null;
			}
			gl().deleteVertexArray(s.js);
		}
	}

	private Shape bound;

	private void bind(Shape s) {
		if (bound != s) {
			bound = s;
			gl().bindVertexArray(s.js);
		}
	}

	/** Vertices from the game's memory go through a few buffers in turn, so that none is filled while the graphics card still reads it. */
	private static final class Stream {
		final WebGLBuffer[] js = new WebGLBuffer[16];
		final Shape[] shapes = new Shape[16];
		int next;
	}

	private final HashMap<Long, Stream> streams = new HashMap<>();
	private long lastLayout = -1L;
	private Stream lastStream;

	private void upload(long layout, ByteBuffer data) {
		Stream s = lastStream;
		if (layout != lastLayout) {
			s = streams.get(layout);
			if (s == null) {
				streams.put(layout, s = new Stream());
			}
			lastLayout = layout;
			lastStream = s;
		}
		int i = s.next;
		s.next = i + 1 & 15;
		if (s.js[i] == null) {
			s.js[i] = gl().createBuffer();
			bound = s.shapes[i] = shape(layout, s.js[i]);
		} else {
			bind(s.shapes[i]);
			gl().bindBuffer(34962, s.js[i]);
		}
		gl().bufferData(34962, GLCore.bytes(data), 35040);
		streamed = s.js[i];
	}

	private WebGLBuffer streamed;
	private WebGLBuffer shortIndex, longIndex;
	private int longQuads;

	/** The numbers that make two triangles of each quad, in the shape that is bound. */
	private boolean quads(int vertices) {
		boolean big = vertices > 65536;
		int kind = big ? 2 : 1;
		if (!big && shortIndex == null) {
			shortIndex = gl().createBuffer();
			gl().bindBuffer(34963, shortIndex);
			Uint16Array a = Uint16Array.create(98304);
			for (int q = 0, i = 0; q < 65536; q += 4) {
				a.set(i++, q);
				a.set(i++, q + 1);
				a.set(i++, q + 2);
				a.set(i++, q + 2);
				a.set(i++, q + 3);
				a.set(i++, q);
			}
			gl().bufferData(34963, a, 35044);
		} else if (big && vertices / 4 > longQuads) {
			longQuads = Math.max(vertices / 4, longQuads * 2);
			if (longIndex == null) {
				longIndex = gl().createBuffer();
			}
			gl().bindBuffer(34963, longIndex);
			Int32Array a = Int32Array.create(longQuads * 6);
			for (int q = 0, i = 0; i < longQuads * 6; q += 4) {
				a.set(i++, q);
				a.set(i++, q + 1);
				a.set(i++, q + 2);
				a.set(i++, q + 2);
				a.set(i++, q + 3);
				a.set(i++, q);
			}
			gl().bufferData(34963, a, 35044);
		} else if (bound.index != kind) {
			gl().bindBuffer(34963, big ? longIndex : shortIndex);
		}
		bound.index = kind;
		return big;
	}

	// ---- programs

	private static final class Prog {
		final WebGLProgram js;
		final WebGLUniformLocation mvp, mv, nm, light, alpha, fog, fogColor, line;
		final WebGLUniformLocation[] tm = new WebGLUniformLocation[UNITS], gen = new WebGLUniformLocation[UNITS], genOn = new WebGLUniformLocation[UNITS];
		int hasModelView, hasProjection, hasView, hasNormal, hasLight, hasFog, hasGen;
		final int[] hasTexture = new int[UNITS];
		float hasAlpha = Float.NaN;
		float hasWidth = -1.0F;
		int hasWide, hasHigh;

		Prog(long key) {
			js = gl().createProgram();
			WebGLShader v = compile(35633, FixedShaders.vertex(key)), f = compile(35632, FixedShaders.fragment(key));
			gl().attachShader(js, v);
			gl().attachShader(js, f);
			gl().linkProgram(js);
			if (!gl().getProgramParameterb(js, 35714)) {
				throw new IllegalStateException("Shader " + Long.toHexString(key) + ": " + gl().getShaderInfoLog(v) + gl().getShaderInfoLog(f) + gl().getProgramInfoLog(js));
			}
			gl().deleteShader(v);
			gl().deleteShader(f);
			mvp = at("u_mvp");
			mv = at("u_mv");
			nm = at("u_nm");
			light = at("u_light");
			alpha = at("u_alpha");
			fog = at("u_fog");
			fogColor = at("u_fogColor");
			line = at("u_line");
			gl().useProgram(js);
			for (int i = 0; i < UNITS; i++) {
				tm[i] = at("u_tm" + i);
				gen[i] = at("u_gen" + i);
				genOn[i] = at("u_genOn" + i);
				WebGLUniformLocation t = at("u_t" + i);
				if (t != null) {
					gl().uniform1i(t, i);
				}
			}
		}

		private WebGLUniformLocation at(String name) {
			return gl().getUniformLocation(js, name);
		}

		private static WebGLShader compile(int kind, String text) {
			WebGLShader s = gl().createShader(kind);
			gl().shaderSource(s, text);
			gl().compileShader(s);
			return s;
		}
	}

	private final HashMap<Long, Prog> programs = new HashMap<>();
	private long lastKey = -1L;
	private Prog program;
	/** False after the game used a shader of its own. */
	private boolean inUse;

	@Override
	public void used() {
		inUse = false;
	}

	private long key(boolean line) {
		long k = line ? FixedShaders.LINE : 0L;
		for (int i = 0; i < UNITS; i++) {
			if (textured[i]) {
				if (envId[i] < 0) {
					envId[i] = FixedShaders.envId(env[i]);
				}
				k |= (1L | (generated[i] != 0 ? 2L : 0L) | (long) envId[i] << FixedShaders.ENV_SHIFT) << i * FixedShaders.UNIT_BITS;
			}
		}
		if ((caps & LIGHTING) != 0) {
			k |= FixedShaders.LIGHTING | ((caps & COLOR_MATERIAL) != 0 ? FixedShaders.COLOR_MATERIAL : 0L);
		}
		if ((caps & ALPHA) != 0 && alphaFunc != 519) {
			k |= (long) (alphaFunc - 511) << FixedShaders.ALPHA_SHIFT;
		}
		if ((caps & FOG) != 0) {
			k |= (fogMode == 9729 ? 1L : fogMode == 2048 ? 2L : 3L) << FixedShaders.FOG_SHIFT;
		}
		return k;
	}

	private static final Float32Array[] SEND = new Float32Array[17];

	private static Float32Array send(float[] from, int n) {
		Float32Array a = SEND[n];
		if (a == null) {
			a = SEND[n] = Float32Array.create(n);
		}
		for (int i = 0; i < n; i++) {
			a.set(i, from[i]);
		}
		return a;
	}

	private final float[] product = new float[16], small = new float[16];
	private int productView, productProjection;

	private void ready(boolean line) {
		long k = key(line);
		if (k != lastKey || program == null) {
			program = programs.get(k);
			if (program == null) {
				programs.put(k, program = new Prog(k));
			}
			lastKey = k;
			inUse = false;
		}
		Prog p = program;
		if (!inUse) {
			gl().useProgram(p.js);
			inUse = true;
		}
		int mv = modelView.version[modelView.top], pr = projection.version[projection.top];
		if (p.hasModelView != mv || p.hasProjection != pr) {
			if (productView != mv || productProjection != pr) {
				multiply(projection.now(), modelView.now(), product);
				productView = mv;
				productProjection = pr;
			}
			gl().uniformMatrix4fv(p.mvp, false, send(product, 16));
			p.hasModelView = mv;
			p.hasProjection = pr;
		}
		if (p.mv != null && p.hasView != mv) {
			gl().uniformMatrix4fv(p.mv, false, send(modelView.now(), 16));
			p.hasView = mv;
		}
		if (p.nm != null && p.hasNormal != mv) {
			normalMatrix(modelView.now(), small);
			gl().uniformMatrix3fv(p.nm, false, send(small, 9));
			p.hasNormal = mv;
		}
		for (int i = 0; i < UNITS; i++) {
			if (p.tm[i] != null) {
				int t = texture[i].version[texture[i].top];
				if (p.hasTexture[i] != t) {
					gl().uniformMatrix4fv(p.tm[i], false, send(texture[i].now(), 16));
					p.hasTexture[i] = t;
				}
			}
		}
		if (p.hasGen != genVersion) {
			for (int i = 0; i < UNITS; i++) {
				if (p.gen[i] != null) {
					gl().uniform4fv(p.gen[i], send(planes[i], 16));
					gl().uniform4f(p.genOn[i], generated[i] & 1, generated[i] >> 1 & 1, generated[i] >> 2 & 1, generated[i] >> 3 & 1);
				}
			}
			p.hasGen = genVersion;
		}
		if (p.light != null && p.hasLight != lightVersion) {
			for (int c = 0; c < 3; c++) {
				boolean one = (caps & LIGHT0) != 0, two = (caps & LIGHT1) != 0;
				light[6 + c] = one ? diffuse[c] : 0.0F;
				light[9 + c] = two ? diffuse[3 + c] : 0.0F;
				light[12 + c] = modelAmbient[c] + (one ? ambient[c] : 0.0F) + (two ? ambient[3 + c] : 0.0F);
			}
			gl().uniform3fv(p.light, send(light, 15));
			p.hasLight = lightVersion;
		}
		if (p.alpha != null && p.hasAlpha != alphaRef) {
			gl().uniform1f(p.alpha, alphaRef);
			p.hasAlpha = alphaRef;
		}
		if (p.fog != null && p.hasFog != fogVersion) {
			gl().uniform3f(p.fog, fogDensity, fogStart, fogEnd);
			gl().uniform4f(p.fogColor, fogColor[0], fogColor[1], fogColor[2], fogColor[3]);
			p.hasFog = fogVersion;
		}
		if (line && (p.hasWidth != lineWidth || p.hasWide != GLCore.viewWidth || p.hasHigh != GLCore.viewHeight)) {
			gl().uniform3f(p.line, GLCore.viewWidth, GLCore.viewHeight, lineWidth);
			p.hasWidth = lineWidth;
			p.hasWide = GLCore.viewWidth;
			p.hasHigh = GLCore.viewHeight;
		}
	}

	/** The matrix for directions: the inverse of the upper left part, turned over. The length doesn't matter, the shader makes it 1. */
	private static void normalMatrix(float[] m, float[] o) {
		float a = m[0], b = m[4], c = m[8], d = m[1], e = m[5], f = m[9], g = m[2], h = m[6], i = m[10];
		float s = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g) < 0.0F ? -1.0F : 1.0F;
		o[0] = (e * i - f * h) * s;
		o[1] = (c * h - b * i) * s;
		o[2] = (b * f - c * e) * s;
		o[3] = (f * g - d * i) * s;
		o[4] = (a * i - c * g) * s;
		o[5] = (c * d - a * f) * s;
		o[6] = (d * h - e * g) * s;
		o[7] = (b * g - a * h) * s;
		o[8] = (a * e - b * d) * s;
	}

	private void constant(int place, float x, float y, float z, float w) {
		float[] c = constant[place];
		if (c == null) {
			c = constant[place] = new float[] { Float.NaN, 0, 0, 0 };
		}
		if (c[0] != x || c[1] != y || c[2] != z || c[3] != w) {
			c[0] = x;
			c[1] = y;
			c[2] = z;
			c[3] = w;
			gl().vertexAttrib4f(place, x, y, z, w);
		}
	}

	private void constants(boolean white) {
		if (white) {
			constant(1, 1.0F, 1.0F, 1.0F, 1.0F);
		} else if (!array[1]) {
			constant(1, color[0], color[1], color[2], color[3]);
		}
		if (!array[5]) {
			constant(5, normal[0], normal[1], normal[2], 0.0F);
		}
		for (int i = 0; i < UNITS; i++) {
			if (textured[i] && !array[2 + i]) {
				constant(2 + i, coord[i][0], coord[i][1], 0.0F, 1.0F);
			}
		}
	}

	private WebGLVertexArrayObject lineShape;

	public void draw(int mode, int first, int count) {
		if (count <= 0 || !array[0]) {
			return;
		}
		GLCore.drawCalls++;
		boolean own = GLCore.program != 0;
		long layout = layout(0L);
		WebGLBuffer from;
		if (buffer != null) {
			ArrayList<Shape> all = buffer.shapes;
			if (all == null) {
				all = buffer.shapes = new ArrayList<>(1);
			}
			Shape s = null;
			for (int i = 0; i < all.size(); i++) {
				if (all.get(i).layout == layout) {
					s = all.get(i);
				}
			}
			if (s == null) {
				all.add(bound = shape(layout, buffer.js));
				restore();
			} else {
				bind(s);
			}
			from = buffer.js;
		} else {
			ByteBuffer data = EaglerHosted.vertices.duplicate(); // see BufferUploader in edits_1165.py
			data.limit(data.position() + (first + count) * stride[0]);
			upload(layout, data);
			from = streamed;
			restore();
		}
		boolean text = GLCore.logicOp && !own;
		boolean wide = (mode == 1 || mode == 3) && lineWidth > 1.0F && !own;
		if (!own) {
			ready(wide);
			constants(text);
		}
		if (text) {
			GLCore.invertOn();
		}
		if (wide) {
			lines(mode, first, count, layout, from);
		} else if (mode == 7) {
			count &= ~3;
			boolean big = quads(first + count);
			gl().drawElements(4, count / 4 * 6, big ? 5125 : 5123, first / 4 * 6 * (big ? 4 : 2));
		} else {
			gl().drawArrays(mode == 8 ? 5 : mode == 9 ? 6 : mode, first, count);
		}
		if (text) {
			GLCore.invertOff();
		}
	}

	/** Somebody else draws now with what is set here: its own vertices in the places of this shader (chromium-terrain.js). */
	public void lend() {
		GLCore.drawCalls++;
		ready(false);
		constants(false);
		bound = null;
	}

	/** The game's own binding, which glBufferData looks at. */
	private static void restore() {
		gl().bindBuffer(34962, GLCore.arrayBuffer == null ? null : GLCore.arrayBuffer.js);
	}

	private void lines(int mode, int first, int count, long layout, WebGLBuffer from) {
		if (lineShape == null) {
			lineShape = gl().createVertexArray();
			gl().bindVertexArray(lineShape);
			for (int i = 0; i < 7; i++) {
				gl().vertexAttribDivisor(i, 1);
			}
		} else {
			gl().bindVertexArray(lineShape);
		}
		bound = null;
		int size = (int) (layout & 63L), step = mode == 1 ? size * 2 : size;
		gl().bindBuffer(34962, from);
		for (int p = 0; p < PLACES; p++) {
			if (!array[p]) {
				gl().disableVertexAttribArray(p);
			}
			attribute(p, p, layout, step, first * size);
		}
		attribute(6, 0, layout, step, (first + 1) * size);
		gl().drawArraysInstanced(5, 0, 4, mode == 1 ? count / 2 : count - 1);
		restore();
	}
}
