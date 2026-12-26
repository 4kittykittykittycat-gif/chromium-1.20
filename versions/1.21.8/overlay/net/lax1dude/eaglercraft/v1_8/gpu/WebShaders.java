package net.lax1dude.eaglercraft.v1_8.gpu;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Desktop GLSL 1.50 to GLSL ES 3.00, like ShaderES for the versions before the new renderer. */
public final class WebShaders {

	/** Width of the picture that stands in for a texel buffer. */
	static final int TEXELS = 2048;
	private static final String HEAD = "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision highp sampler2D;\nprecision highp isampler2D;\nprecision highp samplerCube;\n";
	private static final Pattern VERSION = Pattern.compile("(?m)^[ \\t]*#version[^\\n]*$");
	private static final Pattern LINE = Pattern.compile("(?m)^[ \\t]*#line[^\\n]*$");
	/** Shaders that take whole numbers as decimals: WebGL draws nothing then (B-023) */
	private static final Pattern IVEC_IN = Pattern.compile("(?m)^[ \\t]*in\\s+vec2\\s+(UV[12])\\s*;");
	private static final Pattern IVEC_DIV = Pattern.compile("\\b(uv|UV[012])\\s*/\\s*(\\d+\\.\\d*)");
	private static final Pattern IVEC_COPY = Pattern.compile("\\b(texCoord\\d)\\s*=\\s*(UV[12])\\s*;");
	private static final Pattern FLOAT_INIT = Pattern.compile("\\bfloat\\s+(\\w+)\\s*=\\s*(-?\\d+)\\s*;");
	/** floor(x * 16) / 15 in the light map, linear_fog_value(distance, 0, end) in the clouds: ES doesn't make a decimal of a whole number itself */
	private static final Pattern FLOOR = Pattern.compile("(floor\\([\\w.]+ \\* \\d+)\\) / (\\d+)(?![\\d.])");
	private static final Pattern FOG_START = Pattern.compile("(linear_fog_value\\(\\w+, \\d+)(?=,)");
	private static final Pattern BUFFER = Pattern.compile("uniform\\s+(isampler|usampler|sampler)Buffer\\s+(\\w+)\\s*;");

	private WebShaders() {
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

	public static String translate(String source, boolean fragment) {
		String s = VERSION.matcher(source).replaceAll("");
		s = LINE.matcher(s).replaceAll("");
		if (!fragment) {
			s = fill(IVEC_IN, s, "in ivec2 ", ";", null);
		}

		s = fill(IVEC_DIV, s, "vec2(", ") / ", "");
		s = fill(IVEC_COPY, s, "", " = vec2(", ");");
		s = fill(FLOAT_INIT, s, "float ", " = ", ".0;");
		s = fill(FLOOR, s, "", ".0) / ", ".0");
		s = fill(FOG_START, s, "", ".0", null);
		// a texel buffer becomes a picture, texelFetch(name, i) a look at its row and column
		for (Matcher m = BUFFER.matcher(s); m.find(); m = BUFFER.matcher(s)) {
			String name = m.group(2), fetch = "texelFetch(" + name + ",";
			s = s.substring(0, m.start()) + "uniform highp " + m.group(1) + "2D " + name + ";" + s.substring(m.end());
			for (int at = s.indexOf(fetch); at >= 0; at = s.indexOf(fetch, at + 1)) {
				int from = at + fetch.length(), end = from;
				for (int depth = 0; depth >= 0; end++) {
					char c = s.charAt(end);
					depth += c == '(' ? 1 : c == ')' ? -1 : 0;
				}

				String i = s.substring(from, end - 1).trim();
				s = s.substring(0, from) + " ivec2((" + i + ") % " + TEXELS + ", (" + i + ") / " + TEXELS + "), 0)" + s.substring(end);
			}
		}

		return HEAD + s;
	}

	/** The compiler's messages point at the translated text, so show the lines they mean. */
	static String explain(String log, String source) {
		if (log == null) {
			return "";
		}

		String[] lines = source.split("\n", -1);
		StringBuilder sb = new StringBuilder(log.trim());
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
