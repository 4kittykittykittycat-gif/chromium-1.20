package net.lax1dude.eaglercraft.v1_8.internal.webgl2;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Desktop GLSL 1.50 (what the 1.20 versions use) to GLSL ES 3.00. ES has no implicit int to float
 * conversion, so number literals and the few known int expressions are made explicit.
 */
public final class ShaderES {

	private static final String VERTEX_HEAD = "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision highp sampler2D;\n";
	private static final String FRAGMENT_HEAD = VERTEX_HEAD + "precision highp samplerCube;\n";

	private static final Pattern VERSION = Pattern.compile("(?m)^[ \\t]*#version[^\\n]*$");
	private static final Pattern LINE = Pattern.compile("(?m)^[ \\t]*#line[^\\n]*$");
	/** ivec / float, as in the lightmap lookup */
	private static final Pattern IVEC_DIV = Pattern.compile("\\b(uv|UV[012])\\s*/\\s*(\\d+\\.\\d*)");
	private static final Pattern IVEC_COPY = Pattern.compile("\\b(texCoord\\d)\\s*=\\s*(UV[012])\\s*;");
	/**
	 * Nine of Mojang's shaders (armor, dropped items, cracks in blocks, ...) take these as floats although the game sends
	 * whole numbers. Desktop drivers don't mind, WebGL draws nothing at all.
	 */
	private static final Pattern IVEC_IN = Pattern.compile("(?m)^[ \\t]*in\\s+vec2\\s+(UV[12])\\s*;");
	private static final Pattern FLOAT_INIT = Pattern.compile("\\bfloat\\s+(\\w+)\\s*=\\s*(-?\\d+)\\s*;");
	private static final Pattern UNIFORM_INIT = Pattern.compile("(?m)^(\\s*uniform\\s+\\w+\\s+\\w+)\\s*=[^;]*;");

	private ShaderES() {
	}

	/** a + group 1 + b + group 2 + c. TeaVM's replaceAll can't be trusted with "$1". */
	private static String fill(Pattern p, String s, String a, String b, String c) {
		Matcher m = p.matcher(s);
		StringBuilder out = new StringBuilder(s.length() + 64);
		int at = 0;
		while (m.find()) {
			out.append(s, at, m.start()).append(a).append(m.group(1)).append(b);
			if (c != null) {
				out.append(m.group(2)).append(c);
			}
			at = m.end();
		}
		return out.append(s, at, s.length()).toString();
	}

	private static final Pattern EXTENSION = Pattern.compile("(?m)^[ \\t]*#extension[^\\n]*$");
	private static final Pattern OLD = Pattern.compile("\\b(attribute|varying|gl_FragColor|texture2D)\\b");

	/** GLSL 1.10 and 1.20, for the pictures of 1.16.5 and older that go over the whole screen. */
	private static String fromOld(String s, boolean fragment) {
		Matcher m = OLD.matcher(s);
		StringBuilder out = new StringBuilder(s.length() + 64);
		int at = 0;
		while (m.find()) {
			out.append(s, at, m.start()).append(switch (m.group(1)) {
				case "attribute" -> "in";
				case "varying" -> fragment ? "in" : "out";
				case "gl_FragColor" -> "eoColor";
				default -> "texture";
			});
			at = m.end();
		}
		return (fragment ? "out vec4 eoColor;\n" : "") + out.append(s, at, s.length());
	}

	public static String translate(String source, boolean fragment) {
		String s = VERSION.matcher(source).replaceAll("");
		s = LINE.matcher(s).replaceAll("");
		if (OLD.matcher(s).find()) {
			s = fromOld(EXTENSION.matcher(s).replaceAll(""), fragment);
		}
		if (!fragment) {
			s = fill(IVEC_IN, s, "in ivec2 ", ";", null);
		}
		s = fill(IVEC_DIV, s, "vec2(", ") / ", "");
		s = fill(IVEC_COPY, s, "", " = vec2(", ");");
		s = fill(FLOAT_INIT, s, "float ", " = ", ".0;");
		s = fill(UNIFORM_INIT, s, "", ";", null);
		return (fragment ? FRAGMENT_HEAD : VERTEX_HEAD) + s;
	}

	/** Compiler messages point at the translated text, so show the lines they mean. */
	public static String explain(String log, String source) {
		if (log == null) {
			return "";
		}
		String[] lines = source.split("\n", -1);
		StringBuilder sb = new StringBuilder(log);
		Matcher m = Pattern.compile("ERROR: \\d+:(\\d+)").matcher(log);
		for (int i = 0; i < 5 && m.find(); i++) {
			int n = Integer.parseInt(m.group(1));
			if (n > 0 && n <= lines.length) {
				sb.append("\n  ").append(n).append(": ").append(lines[n - 1].trim());
			}
		}
		return sb.toString();
	}
}
