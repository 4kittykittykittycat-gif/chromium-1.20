package net.lax1dude.eaglercraft.v1_8.internal.webgl2;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Writes the shaders that do what the graphics driver did for Minecraft 1.16.5 and older ("fixed function").
 * One pair for each combination of states that the game really uses. Plain Java, so a test can run it without a browser.
 */
public final class FixedShaders {

	/** Picture, red overlay of hurt mobs, light map. */
	public static final int UNITS = 3;

	// the parts of a key. Each texture layer has 7 bits: on, made from the position, and 5 for the way it is mixed
	public static final long LIGHTING = 1L << 21, COLOR_MATERIAL = 1L << 22, LINE = 1L << 23;
	public static final int ALPHA_SHIFT = 24, FOG_SHIFT = 27;
	public static final int ENV_SHIFT = 2, ENV_MASK = 31, UNIT_BITS = 7;

	/** How a layer is mixed with the ones before: mode, function and 3 sources with 3 operands for color, the same for alpha. */
	private static final ArrayList<int[]> ENVS = new ArrayList<>();

	public static int[] newEnv() {
		return new int[] { 8448, 8448, 5890, 34168, 34166, 768, 768, 770, 8448, 5890, 34168, 34166, 770, 770, 770 };
	}

	/** Where glTexEnvi's name is in such an array, or -1. */
	public static int envSlot(int name) {
		return switch (name) {
			case 8704 -> 0;
			case 34161 -> 1;
			case 34176, 34177, 34178 -> 2 + name - 34176;
			case 34192, 34193, 34194 -> 5 + name - 34192;
			case 34162 -> 8;
			case 34184, 34185, 34186 -> 9 + name - 34184;
			case 34200, 34201, 34202 -> 12 + name - 34200;
			default -> -1;
		};
	}

	/** A number for this way of mixing. Everything but "combine" doesn't look at the rest of the settings. */
	public static int envId(int[] env) {
		int[] e = env[0] == 34160 ? env : new int[] { env[0] };
		for (int i = 0; i < ENVS.size(); i++) {
			if (Arrays.equals(ENVS.get(i), e)) {
				return i;
			}
		}
		if (ENVS.size() > ENV_MASK) {
			throw new IllegalStateException("Too many ways to mix textures");
		}
		ENVS.add(e.clone());
		return ENVS.size() - 1;
	}

	private FixedShaders() {
	}

	private static boolean on(long key, int unit) {
		return (key >> unit * UNIT_BITS & 1L) != 0L;
	}

	private static boolean gen(long key, int unit) {
		return (key >> unit * UNIT_BITS & 2L) != 0L;
	}

	public static boolean needsModelView(long key) {
		boolean g = false;
		for (int i = 0; i < UNITS; i++) {
			g |= on(key, i) && gen(key, i);
		}
		return g || (key >> FOG_SHIFT & 3L) != 0L;
	}

	public static String vertex(long key) {
		boolean line = (key & LINE) != 0L, light = (key & LIGHTING) != 0L, eye = needsModelView(key);
		StringBuilder s = new StringBuilder("#version 300 es\nprecision highp float;\nprecision highp int;\n");
		s.append("layout(location=0) in vec3 a_pos;\nlayout(location=1) in vec4 a_color;\nlayout(location=5) in vec3 a_normal;\nuniform mat4 u_mvp;\nout vec4 v_color;\n");
		if (line) {
			s.append("layout(location=6) in vec3 a_end;\nuniform vec3 u_line;\n");
		}
		if (eye) {
			s.append("uniform mat4 u_mv;\nout vec3 v_eye;\n");
		}
		for (int i = 0; i < UNITS; i++) {
			if (on(key, i)) {
				s.append("layout(location=").append(2 + i).append(") in vec4 a_uv").append(i).append(";\nuniform mat4 u_tm").append(i).append(";\nout ").append(gen(key, i) ? "vec4" : "vec2").append(" v_uv").append(i).append(";\n");
				if (gen(key, i)) {
					s.append("uniform vec4 u_gen").append(i).append("[4];\nuniform vec4 u_genOn").append(i).append(";\n");
				}
			}
		}
		if (light) {
			s.append("uniform mat3 u_nm;\nuniform vec3 u_light[5];\n"); // where light 0 and 1 are, their colors, and the light from everywhere
		}
		s.append("void main() {\n");
		if (line) {
			// a line that is wider than one pixel: a rectangle from a_pos to a_end. The part behind the eye is cut off first
			s.append("	bool last = gl_VertexID > 1;\n	vec3 at = last ? a_end : a_pos;\n	vec4 a = u_mvp * vec4(a_pos, 1.0), b = u_mvp * vec4(a_end, 1.0);\n"
				+ "	float da = a.z + a.w, db = b.z + b.w;\n	if (da < 0.0 && db > 0.0) a = mix(a, b, da / (da - db) + 0.0001);\n	else if (db < 0.0 && da > 0.0) b = mix(b, a, db / (db - da) + 0.0001);\n"
				+ "	vec2 way = (b.xy / b.w - a.xy / a.w) * u_line.xy;\n	float len = length(way);\n	way = len > 0.0001 ? way / len : vec2(1.0, 0.0);\n"
				+ "	gl_Position = last ? b : a;\n	gl_Position.xy += vec2(-way.y, way.x) * ((gl_VertexID & 1) == 0 ? -1.0 : 1.0) * u_line.z / u_line.xy * gl_Position.w;\n");
		} else {
			s.append("	vec3 at = a_pos;\n	gl_Position = u_mvp * vec4(at, 1.0);\n");
		}
		if (eye) {
			s.append("	vec4 eye = u_mv * vec4(at, 1.0);\n	v_eye = eye.xyz;\n");
		}
		if (light) {
			s.append("	vec3 n = u_nm * a_normal;\n	float nl = length(n);\n	n = nl > 0.0 ? n / nl : n;\n");
			boolean own = (key & COLOR_MATERIAL) != 0L;
			s.append("	vec3 lit = ").append(own ? "" : "0.2 * ").append("u_light[4] + ").append(own ? "" : "0.8 * ").append("(max(dot(n, u_light[0]), 0.0) * u_light[2] + max(dot(n, u_light[1]), 0.0) * u_light[3]);\n");
			s.append(own ? "	v_color = vec4(clamp(a_color.rgb * lit, 0.0, 1.0), a_color.a);\n" : "	v_color = vec4(clamp(lit, 0.0, 1.0), 1.0);\n");
		} else {
			s.append("	v_color = clamp(a_color, 0.0, 1.0);\n");
		}
		for (int i = 0; i < UNITS; i++) {
			if (on(key, i)) {
				if (gen(key, i)) {
					s.append("	vec4 g").append(i).append(" = mix(a_uv").append(i).append(", vec4(dot(eye, u_gen").append(i).append("[0]), dot(eye, u_gen").append(i).append("[1]), dot(eye, u_gen").append(i).append("[2]), dot(eye, u_gen").append(i).append("[3])), u_genOn").append(i).append(");\n");
					s.append("	v_uv").append(i).append(" = u_tm").append(i).append(" * g").append(i).append(";\n");
				} else {
					s.append("	v_uv").append(i).append(" = (u_tm").append(i).append(" * a_uv").append(i).append(").xy;\n");
				}
			}
		}
		return s.append("}\n").toString();
	}

	private static String source(int source, int operand, int unit, String previous) {
		String of = switch (source) {
			case 5890 -> "t" + unit;
			case 34167 -> "v_color";
			case 34168 -> previous;
			default -> "vec4(0.0)"; // the constant color, which the game never sets
		};
		return switch (operand) {
			case 768 -> of + ".rgb";
			case 769 -> "(1.0 - " + of + ".rgb)";
			case 771 -> "(1.0 - " + of + ".a)";
			default -> of + ".a";
		};
	}

	private static String combine(int[] e, int at, boolean color, int unit) {
		String t = color ? "vec3" : "float";
		String a = t + "(" + source(e[at + 1], e[at + 4], unit, "c") + ")", b = t + "(" + source(e[at + 2], e[at + 5], unit, "c") + ")", c = t + "(" + source(e[at + 3], e[at + 6], unit, "c") + ")";
		return switch (e[at]) {
			case 7681 -> a;
			case 260 -> a + " + " + b;
			case 34164 -> a + " + " + b + " - 0.5";
			case 34165 -> a + " * " + c + " + " + b + " * (1.0 - " + c + ")";
			case 34023 -> a + " - " + b;
			default -> a + " * " + b;
		};
	}

	public static String fragment(long key) {
		StringBuilder s = new StringBuilder("#version 300 es\nprecision highp float;\nprecision highp int;\nprecision highp sampler2D;\nin vec4 v_color;\nout vec4 o_color;\n");
		int alpha = (int) (key >> ALPHA_SHIFT & 7L), fog = (int) (key >> FOG_SHIFT & 3L);
		if (alpha != 0) {
			s.append("uniform float u_alpha;\n");
		}
		if (needsModelView(key)) {
			s.append("in vec3 v_eye;\n");
		}
		if (fog != 0) {
			s.append("uniform vec3 u_fog;\nuniform vec4 u_fogColor;\n");
		}
		for (int i = 0; i < UNITS; i++) {
			if (on(key, i)) {
				s.append("uniform sampler2D u_t").append(i).append(";\nin ").append(gen(key, i) ? "vec4" : "vec2").append(" v_uv").append(i).append(";\n");
			}
		}
		s.append("void main() {\n	vec4 c = v_color;\n");
		for (int i = 0; i < UNITS; i++) {
			if (!on(key, i)) {
				continue;
			}
			s.append("	vec4 t").append(i).append(gen(key, i) ? " = textureProj(u_t" : " = texture(u_t").append(i).append(", v_uv").append(i).append(");\n");
			int[] e = ENVS.get((int) (key >> i * UNIT_BITS + ENV_SHIFT & ENV_MASK));
			switch (e[0]) {
				case 34160 -> s.append("	c = clamp(vec4(").append(combine(e, 1, true, i)).append(", ").append(combine(e, 8, false, i)).append("), 0.0, 1.0);\n");
				case 7681 -> s.append("	c = t").append(i).append(";\n");
				case 8449 -> s.append("	c.rgb = mix(c.rgb, t").append(i).append(".rgb, t").append(i).append(".a);\n");
				case 260 -> s.append("	c = clamp(vec4(c.rgb + t").append(i).append(".rgb, c.a * t").append(i).append(".a), 0.0, 1.0);\n");
				default -> s.append("	c *= t").append(i).append(";\n");
			}
		}
		if (alpha != 0) { // the test says what stays: 1 nothing, then less, equal, less or equal, greater, not equal, greater or equal
			s.append("	if (").append(alpha == 1 ? "true" : "!(c.a " + new String[] { "<", "==", "<=", ">", "!=", ">=" }[alpha - 2] + " u_alpha)").append(") discard;\n");
		}
		if (fog != 0) {
			s.append("	float far = length(v_eye);\n	float f = ").append(switch (fog) {
				case 1 -> "(u_fog.z - far) / (u_fog.z - u_fog.y)";
				case 2 -> "exp(-u_fog.x * far)";
				default -> "exp(-u_fog.x * u_fog.x * far * far)";
			}).append(";\n	c.rgb = mix(u_fogColor.rgb, c.rgb, clamp(f, 0.0, 1.0));\n");
		}
		return s.append("	o_color = c;\n}\n").toString();
	}
}
