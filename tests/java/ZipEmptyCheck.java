import java.io.*;
import java.util.zip.*;

/** TeaVM's own zip writer with an empty file, small and big ones, read back by real Java. Run with the fixed classlib in front. */
public class ZipEmptyCheck {
	public static void main(String[] a) throws Exception {
		String t = "org.teavm.classlib.java.util.zip.";
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Class<?> zos = Class.forName(t + "TZipOutputStream"), entry = Class.forName(t + "TZipEntry");
		Object z = zos.getConstructor(OutputStream.class).newInstance(out);
		zos.getMethod("setLevel", int.class).invoke(z, 1);
		int[] sizes = { 0, 91, 0, 500000, 0 };
		java.util.Random r = new java.util.Random(4);
		byte[][] data = new byte[sizes.length][];
		for (int i = 0; i < sizes.length; i++) {
			data[i] = new byte[sizes[i]];
			r.nextBytes(data[i]);
			zos.getMethod("putNextEntry", entry).invoke(z, entry.getConstructor(String.class).newInstance("f" + i));
			((OutputStream) z).write(data[i]);
			zos.getMethod("closeEntry").invoke(z);
		}
		((OutputStream) z).close();
		ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()));
		for (int i = 0; i < sizes.length; i++) {
			in.getNextEntry();
			if (!java.util.Arrays.equals(in.readAllBytes(), data[i])) throw new AssertionError("file " + i);
		}
		System.out.println("5 files are the same");
	}
}
