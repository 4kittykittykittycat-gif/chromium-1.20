import java.io.*;
import java.util.*;
import net.jpountz.lz4.LZ4BlockOutputStream;

/** Our LZ4 reader (1.20.5 and later) against the real library: 2,000 random files, then damaged ones, which may only fail with an IOException. */
public class Lz4Check {
	public static void main(String[] args) throws Exception {
		Random r = new Random(1206);
		int wrong = 0, strange = 0;
		for (int run = 0; run < 2000; run++) {
			byte[] data = new byte[r.nextInt(1 << r.nextInt(18))];
			int kind = r.nextInt(3);
			for (int i = 0; i < data.length; i++) {
				data[i] = (byte) (kind == 0 ? r.nextInt() : kind == 1 ? (i / 40) % 7 : i > 300 && r.nextInt(50) > 0 ? data[i - 1 - r.nextInt(5)] : r.nextInt(6));
			}
			var out = new ByteArrayOutputStream();
			try (var lz = new LZ4BlockOutputStream(out)) {
				for (int p = 0; p < data.length;) {
					int n = Math.min(data.length - p, 1 + r.nextInt(5000));
					lz.write(data, p, n);
					p += n;
				}
			}
			byte[] packed = out.toByteArray();
			try (var in = new BufferedInputStream(new eaglercraftonline.Lz4Reader(new ByteArrayInputStream(packed)))) {
				if (!Arrays.equals(data, in.readAllBytes())) wrong++;
			}
			for (int k = 0; k < 3; k++) {
				byte[] bad = packed.clone();
				bad[r.nextInt(bad.length)] ^= (byte) (1 + r.nextInt(255));
				try {
					new eaglercraftonline.Lz4Reader(new ByteArrayInputStream(bad, 0, k == 2 ? r.nextInt(bad.length) : bad.length)).readAllBytes();
				} catch (IOException e) {
					// right
				} catch (Throwable t) {
					strange++;
				}
			}
		}
		System.out.println(wrong + " of 2000 wrong, " + strange + " of 6000 damaged ones failed in a strange way");
	}
}
