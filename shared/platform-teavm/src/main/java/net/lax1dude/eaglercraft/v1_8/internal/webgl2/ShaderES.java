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
	private static final Pattern FLOAT_INIT = Pattern.compile("\\bfloat\\s+(\\w+)\\s*=\\s*(-?\\d+)\\s*;");
	private static final Pattern UNIFORM_INIT = Pattern.compile("(?m)^(\\s*uniform\\s+\\w+\\s+\\w+)\\s*=[^;]*;");

	private ShaderES() {
	}

	public static String translate(String source, boolean fragment) {
		String s = VERSION.matcher(source).replaceAll("");
		s = LINE.matcher(s).replaceAll("");
		s = IVEC_DIV.matcher(s).replaceAll(m -> "vec2(" + m.group(1) + ") / " + m.group(2));
		s = IVEC_COPY.matcher(s).replaceAll(m -> m.group(1) + " = vec2(" + m.group(2) + ");");
		s = FLOAT_INIT.matcher(s).replaceAll(m -> "float " + m.group(1) + " = " + m.group(2) + ".0;");
		s = UNIFORM_INIT.matcher(s).replaceAll(m -> m.group(1) + ";");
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
