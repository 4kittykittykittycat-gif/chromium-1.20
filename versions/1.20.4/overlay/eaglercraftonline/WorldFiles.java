package eaglercraftonline;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.annotation.Nullable;
import net.minecraft.FileUtil;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/** Worlds as .zip files in and out of the browser. The same files real Minecraft Java can use. */
public final class WorldFiles {
	private WorldFiles() {
	}

	// ---- out

	@JSBody(script = "return [];")
	private static native JSObject parts();

	@JSBody(params = { "parts", "data" }, script = "parts.push(data.slice()); if (parts.length > 256) { var b = new Blob(parts); parts.length = 0; parts.push(b); }")
	private static native void add(JSObject parts, Int8Array data);

	@JSBody(params = { "parts", "name" }, script = "var url = URL.createObjectURL(new Blob(parts, { type: 'application/zip' })), a = document.createElement('a');"
		+ "a.href = url; a.download = name; document.body.appendChild(a); a.click(); a.remove(); setTimeout(function() { URL.revokeObjectURL(url); }, 120000);")
	private static native void save(JSObject parts, String name);

	/** What is written here is downloaded when it is closed. The browser keeps it, not the game's own memory. */
	public static final class Download extends OutputStream {
		private final JSObject parts = parts();
		private final String name;
		private boolean closed;
		private boolean failed;
		public long size;

		public Download(String name) {
			this.name = name;
		}

		@Override
		public void write(int b) {
			this.write(new byte[] { (byte) b }, 0, 1);
		}

		@Override
		public void write(byte[] b, int off, int len) {
			byte[] part = new byte[len];
			System.arraycopy(b, off, part, 0, len);
			add(this.parts, Int8Array.copyFromJavaArray(part));
			this.size += len;
		}

		/** Half a world is worse than none. */
		public void fail() {
			this.failed = true;
		}

		@Override
		public void close() {
			if (!this.closed) {
				this.closed = true;
				if (!this.failed) {
					save(this.parts, this.name);
				}
			}
		}
	}

	/** Downloads a world that isn't open as "name.zip". Returns how many bytes that are. */
	public static long takeOut(Path world, String levelId, String name, Progress progress) throws IOException {
		List<Path> files;
		try (Stream<Path> all = Files.walk(world)) {
			files = all.filter(f -> Files.isRegularFile(f) && !f.endsWith("session.lock")).toList();
		}
		Download out = new Download(name + ".zip");
		boolean done = false;
		try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(out, 1 << 16))) {
			zip.setLevel(1); // chunks are packed already
			for (int i = 0; i < files.size(); i++) {
				zip.putNextEntry(new ZipEntry(levelId + "/" + world.relativize(files.get(i)).toString().replace('\\', '/')));
				zip.write(Files.readAllBytes(files.get(i)));
				zip.closeEntry();
				progress.at((i + 1) * 100 / files.size());
				Thread.yield();
			}
			done = true;
		} finally {
			if (!done) {
				out.fail();
			}
		}
		return out.size;
	}

	// ---- in

	@JSBody(params = "accept", script = "var p = { state: 0, file: null }, i = document.createElement('input'); i.type = 'file'; i.accept = accept; i.style.display = 'none';"
		+ "i.addEventListener('change', function() { p.file = i.files[0] || null; p.state = p.file ? 1 : 2; i.remove(); });"
		+ "i.addEventListener('cancel', function() { p.state = 2; i.remove(); }); document.body.appendChild(i); i.click(); return p;")
	private static native JSObject pick0(String accept);

	@JSBody(params = "p", script = "return p.state;")
	private static native int picked(JSObject p);

	@JSBody(params = "p", script = "return p.file.name;")
	private static native String name(JSObject p);

	@JSBody(params = "p", script = "return p.file.size;")
	private static native double size(JSObject p);

	@JSBody(params = { "p", "from", "to" }, script = "var r = { state: 0, data: null }; p.file.slice(from, to).arrayBuffer().then(function(b) { r.data = new Int8Array(b); r.state = 1; }, function() { r.state = 2; }); return r;")
	private static native JSObject read0(JSObject p, double from, double to);

	@JSBody(params = "r", script = "return r.data;")
	private static native Int8Array data(JSObject r);

	@JSBody(params = "r", script = "return r.state;")
	private static native int readState(JSObject r);

	/** A file the player picks. Null state means: still choosing. */
	public static final class Picked implements ZipReader.Source {
		private final JSObject p;

		private Picked(JSObject p) {
			this.p = p;
		}

		public boolean isChosen() {
			return picked(this.p) == 1;
		}

		public boolean isCancelled() {
			return picked(this.p) == 2;
		}

		public String name() {
			return WorldFiles.name(this.p);
		}

		@Override
		public long size() {
			return (long) WorldFiles.size(this.p);
		}

		@Override
		public byte[] read(long at, int length) throws IOException {
			JSObject r = read0(this.p, at, at + length);
			while (readState(r) == 0) {
				try {
					Thread.sleep(1L);
				} catch (InterruptedException e) {
					throw new IOException("stopped", e);
				}
			}
			Int8Array d = readState(r) == 1 ? data(r) : null;
			if (d == null || d.getLength() != length) {
				throw new IOException("The file could not be read");
			}
			return d.copyToJavaArray();
		}
	}

	public static Picked pick() {
		return new Picked(pick0(".zip,application/zip"));
	}

	public interface Progress {
		void at(int percent);
	}

	/** Puts the world from a zip next to the others. Returns the name of its folder. Nothing is left behind when it fails. */
	public static String bringIn(ZipReader.Source zip, String fileName, Path saves, Progress progress) throws IOException {
		ZipReader reader = new ZipReader(zip);
		String root = root(reader.entries);
		if (root == null) {
			throw new IOException("There is no world in this .zip: it has no level.dat");
		}
		String name = root.isEmpty() ? fileName.toLowerCase(Locale.ROOT).endsWith(".zip") ? fileName.substring(0, fileName.length() - 4) : fileName : root.substring(root.lastIndexOf('/', root.length() - 2) + 1, root.length() - 1);
		name = name.replaceFirst("^\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d_", "").strip();
		List<ZipReader.Entry> files = new ArrayList<>();
		long all = 0L;
		for (ZipReader.Entry e : reader.entries) {
			if (e.isDirectory() || !e.name().startsWith(root)) {
				continue;
			}
			String rest = e.name().substring(root.length());
			if (rest.equals("session.lock") || rest.isEmpty()) {
				continue;
			}
			for (String part : rest.split("/", -1)) {
				if (part.isEmpty() || part.equals(".") || part.equals("..")) {
					throw new IOException("This .zip has file names that aren't allowed");
				}
			}
			files.add(e);
			all += Math.max(e.size(), 1L);
		}
		// the world only shows up in the list when level.dat is there, so that one comes last
		files.sort(Comparator.comparing(e -> e.name().substring(root.length()).startsWith("level.dat")));
		Files.createDirectories(saves);
		Path world = saves.resolve(FileUtil.findAvailableName(saves, name.isEmpty() ? "World" : name, ""));
		boolean done = false;
		try {
			long at = 0L;
			for (ZipReader.Entry e : files) {
				byte[] data = reader.read(e);
				Path file = world.resolve(e.name().substring(root.length()));
				Files.createDirectories(file.getParent());
				Files.write(file, data);
				at += Math.max(e.size(), 1L);
				progress.at((int) (at * 100L / all));
			}
			done = true;
		} finally {
			if (!done) {
				delete(world);
			}
		}
		return world.getFileName().toString();
	}

	/** The folder with level.dat in it, the one nearest to the top. */
	@Nullable
	private static String root(List<ZipReader.Entry> entries) {
		String best = null;
		for (ZipReader.Entry e : entries) {
			String n = e.name();
			if (n.equals("level.dat") || n.endsWith("/level.dat")) {
				String r = n.substring(0, n.length() - 9);
				if (best == null || depth(r) < depth(best)) {
					best = r;
				}
			}
		}
		return best;
	}

	private static int depth(String path) {
		int n = 0;
		for (int i = 0; i < path.length(); i++) {
			if (path.charAt(i) == '/') {
				n++;
			}
		}
		return n;
	}

	private static void delete(Path world) throws IOException {
		if (!Files.exists(world)) {
			return;
		}
		List<Path> all;
		try (Stream<Path> files = Files.walk(world)) {
			all = new ArrayList<>(files.toList());
		}
		for (int i = all.size() - 1; i >= 0; i--) {
			Files.deleteIfExists(all.get(i));
		}
	}
}
