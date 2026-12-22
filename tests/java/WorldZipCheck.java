import eaglercraftonline.*;
import java.io.*;
import java.nio.file.*;

/** Imports a zipped world and compares every file: WorldZipCheck world.zip original-folder */
public class WorldZipCheck {
	public static void main(String[] a) throws Exception {
		byte[] zip = Files.readAllBytes(Path.of(a[0]));
		Path original = Path.of(a[1]), saves = Files.createTempDirectory("saves");
		ZipReader.Source source = source(zip);
		int[] last = new int[1];
		String name = WorldFiles.bringIn(source, "My World.zip", saves, p -> last[0] = p);
		String again = WorldFiles.bringIn(source, "My World.zip", saves, p -> { });
		check(!name.equals(again), "a second import gets its own folder: " + name + " / " + again);
		check(last[0] == 100, "progress ends at 100");
		int[] n = new int[1];
		try (var files = Files.walk(original)) {
			for (Path f : files.filter(Files::isRegularFile).filter(f -> !f.endsWith("session.lock")).toList()) {
				check(Files.mismatch(f, saves.resolve(name).resolve(original.relativize(f).toString())) == -1, "same: " + f);
				n[0]++;
			}
		}
		System.out.println(n[0] + " files are the same");
		// damaged files must say so and leave nothing behind
		int bad = 0;
		for (int cut = 1; cut < 60; cut++) {
			byte[] b = java.util.Arrays.copyOf(zip, (int) ((long) zip.length * cut / 60));
			try {
				WorldFiles.bringIn(source(b), "x.zip", saves, p -> { });
			} catch (IOException e) {
				bad++;
			}
		}
		java.util.Random r = new java.util.Random(1);
		for (int i = 0; i < 60; i++) {
			byte[] b = zip.clone();
			for (int k = 0; k < 200; k++) {
				b[r.nextInt(b.length)] ^= (byte) (1 + r.nextInt(255));
			}
			try {
				String w = WorldFiles.bringIn(source(b), "x.zip", saves, p -> { });
				System.out.println("damaged but readable: " + w);
			} catch (IOException e) {
				bad++;
			}
		}
		System.out.println(bad + " damaged zips refused");
		try (var left = Files.list(saves)) {
			System.out.println("folders: " + left.map(p -> p.getFileName().toString()).toList());
		}
	}

	static ZipReader.Source source(byte[] zip) {
		return new ZipReader.Source() {
			public long size() {
				return zip.length;
			}

			public byte[] read(long at, int length) throws IOException {
				if (at < 0 || length < 0 || at + length > zip.length) {
					throw new IOException("The file could not be read");
				}
				return java.util.Arrays.copyOfRange(zip, (int) at, (int) at + length);
			}
		};
	}

	static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
	}
}
