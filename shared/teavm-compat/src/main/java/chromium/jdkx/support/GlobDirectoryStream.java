package chromium.jdkx.support;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Pattern;

/** Chromium Client: Files.newDirectoryStream(dir, glob) for the browser build. */
public final class GlobDirectoryStream implements DirectoryStream<Path> {
	private final List<Path> items;

	private GlobDirectoryStream(List<Path> items) { this.items = items; }

	public static DirectoryStream<Path> open(Path dir, String glob) throws IOException {
		Pattern p = Pattern.compile(toRegex(glob));
		List<Path> out = new ArrayList<>();
		try (DirectoryStream<Path> all = Files.newDirectoryStream(dir)) {
			for (Path e : all) {
				Path n = e.getFileName();
				if (n != null && p.matcher(n.toString()).matches()) out.add(e);
			}
		}
		return new GlobDirectoryStream(out);
	}

	/** *, ?, [abc], {a,b}; the rest is literal. */
	static String toRegex(String g) {
		StringBuilder r = new StringBuilder();
		boolean inGroup = false;
		for (int i = 0; i < g.length(); i++) {
			char c = g.charAt(i);
			switch (c) {
				case '*': r.append("[^/]*"); break;
				case '?': r.append("[^/]"); break;
				case '[': r.append('['); break;
				case ']': r.append(']'); break;
				case '{': r.append("(?:"); inGroup = true; break;
				case '}': r.append(')'); inGroup = false; break;
				case ',': r.append(inGroup ? "|" : ","); break;
				case '\\': if (i + 1 < g.length()) r.append(Pattern.quote(String.valueOf(g.charAt(++i)))); break;
				default:
					if ("().+^$|".indexOf(c) >= 0) r.append('\\');
					r.append(c);
			}
		}
		return r.toString();
	}

	@Override public Iterator<Path> iterator() { return items.iterator(); }
	@Override public void close() { }
}
