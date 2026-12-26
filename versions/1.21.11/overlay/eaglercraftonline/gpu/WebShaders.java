package eaglercraftonline.gpu;


/** Mojang's shaders (GLSL 3.30) in the language of WebGL2 (GLSL ES 3.00). Checked with every shader of the game by tests/shaders/check_new.py. */
public final class WebShaders {
	/** Buffers that shaders read as a list (clouds) are pictures of this width here. */
	static final int ROW_BITS = 11;
	private static final String HEAD = "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision highp sampler2D;\nprecision highp isampler2D;\nprecision highp samplerCube;\n";

	/** Desktop drivers turn whole numbers into decimals by themselves, WebGL doesn't. All places in the game's shaders where that matters. */
	private static final String[][] DECIMALS = {
		{"in vec2 UV1;", "in ivec2 UV1;"}, {"in vec2 UV2;", "in ivec2 UV2;"},
		{"(uv / 256.0)", "(vec2(uv) / 256.0)"},
		{"texCoord1 = UV1;", "texCoord1 = vec2(UV1);"}, {"texCoord2 = UV2;", "texCoord2 = vec2(UV2);"},
		{"/ TextureSize)", "/ vec2(TextureSize))"},
		{"(ChunkPosition - CameraBlockPos)", "vec3(ChunkPosition - CameraBlockPos)"},
		{"(gl_VertexID >> 3) / 1000.0", "float(gl_VertexID >> 3) / 1000.0"},
		{", MipMapLevel)", ", float(MipMapLevel))"},
		{"(vertexDistance, 0, ", "(vertexDistance, 0.0, "},
		{" * 16) / 15)", " * 16.0) / 15.0)"},
		{"float[](0, 0, 0, 0, 0, 0)", "float[](0.0, 0.0, 0.0, 0.0, 0.0, 0.0)"}
	};

	private WebShaders() {
	}

	public static String translate(String source) {
		StringBuilder out = new StringBuilder(source.length() + 256).append(HEAD);
		String list = null; // name of the isamplerBuffer
		for (String line : source.split("\n", -1)) {
			String t = line.trim();
			if (t.startsWith("#version") || t.startsWith("#line")) {
				out.append('\n');
				continue;
			}
			if (t.startsWith("uniform isamplerBuffer ")) {
				list = t.substring(23, t.indexOf(';')).trim();
				line = "uniform highp isampler2D " + list + ";";
			} else if (list != null && line.contains("texelFetch(" + list)) {
				line = fetch(line, list);
			}
			for (String[] d : DECIMALS) {
				if (line.contains(d[0])) {
					line = line.replace(d[0], d[1]);
				}
			}
			out.append(line).append('\n');
		}
		return out.toString();
	}

	/** texelFetch(List, n) becomes texelFetch(List, ivec2(n & 2047, n >> 11), 0) */
	private static String fetch(String line, String list) {
		String start = "texelFetch(" + list + ",";
		int a = line.indexOf(start);
		int i = a + start.length(), depth = 1, end = i;
		for (; end < line.length(); end++) {
			char c = line.charAt(end);
			if (c == '(') {
				depth++;
			} else if (c == ')' && --depth == 0) {
				break;
			}
		}
		String n = line.substring(i, end).trim();
		return line.substring(0, a) + "texelFetch(" + list + ", ivec2((" + n + ") & " + ((1 << ROW_BITS) - 1) + ", (" + n + ") >> " + ROW_BITS + "), 0)" + line.substring(end + 1);
	}

	/** The lines that a compiler's message is about. */
	static String explain(String log, String source) {
		String[] lines = source.split("\n", -1);
		StringBuilder out = new StringBuilder(log == null ? "" : log.trim());
		int at = 0;
		for (int n = 0; n < 5 && log != null && (at = log.indexOf("ERROR: 0:", at)) >= 0; n++) {
			at += 9;
			int number = 0;
			while (at < log.length() && Character.isDigit(log.charAt(at))) {
				number = number * 10 + log.charAt(at++) - '0';
			}
			if (number > 0 && number <= lines.length) {
				out.append("\n  ").append(number).append(": ").append(lines[number - 1].trim());
			}
		}
		return out.toString();
	}

}
