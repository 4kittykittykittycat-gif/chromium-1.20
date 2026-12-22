import java.io.*;
import java.util.Random;
import java.util.zip.DeflaterOutputStream;

/** Reads packed data with random reads and skips, through TeaVM's InflaterInputStream (first argument: its class). */
public class SkipCheck {
	public static void main(String[] a) throws Exception {
		var make = Class.forName(a[0]).getConstructor(InputStream.class);
		int bad = 0;
		for (int run = 0; run < 500; run++) {
			Random r = new Random(run);
			byte[] data = new byte[20000 + r.nextInt(60000)];
			for (int i = 0; i < data.length; i++) data[i] = (byte) (r.nextInt(4) == 0 ? r.nextInt(256) : i / 50);
			ByteArrayOutputStream packed = new ByteArrayOutputStream();
			try (var d = new DeflaterOutputStream(packed)) { d.write(data); }
			InputStream in = (InputStream) make.newInstance(new ByteArrayInputStream(packed.toByteArray()));
			int at = 0;
			try {
				while (at < data.length) {
					if (r.nextBoolean()) {
						at += (int) in.skip(Math.min(1 + r.nextInt(5000), data.length - at));
					} else {
						byte[] b = new byte[1 + r.nextInt(300)];
						int n = in.read(b);
						for (int i = 0; i < n; i++) if (b[i] != data[at + i]) throw new IOException("wrong byte");
						at += n;
					}
				}
			} catch (IOException | RuntimeException e) {
				bad++;
			}
		}
		System.out.println(bad + " of 500 runs wrong");
	}
}
