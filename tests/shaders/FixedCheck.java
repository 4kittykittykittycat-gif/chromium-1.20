import java.nio.file.*;
import java.util.*;
import net.lax1dude.eaglercraft.v1_8.internal.webgl2.*;

/** Prints the shaders of FixedShaders for many mixes of states, and the full-screen shaders of 1.16.5 and older as we translate them. See fixed.py. */
public class FixedCheck {
	static String q(String s) {
		return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t").replace("\r", "") + "\"";
	}

	static int env(int... settings) {
		int[] e = FixedShaders.newEnv();
		for (int i = 0; i < settings.length; i += 2) {
			e[FixedShaders.envSlot(settings[i])] = settings[i + 1];
		}
		return FixedShaders.envId(e);
	}

	public static void main(String[] a) throws Exception {
		int plain = env();
		int overlay = env(8704, 34160, 34161, 34165, 34176, 34168, 34192, 768, 34177, 5890, 34193, 768, 34178, 5890, 34194, 770, 34162, 7681, 34184, 34168, 34200, 770);
		int outline = env(8704, 34160, 34161, 7681, 34176, 34168, 34192, 768);
		StringJoiner out = new StringJoiner(",", "[", "]");
		int[][] units = { { -1, -1, -1 }, { plain, -1, -1 }, { plain, -1, plain }, { plain, overlay, plain }, { outline, -1, -1 }, { -1, -1, plain }, { plain, overlay, -1 } };
		for (int[] u : units) {
			long base = 0L;
			for (int i = 0; i < 3; i++) {
				base |= u[i] < 0 ? 0L : (1L | (long) u[i] << FixedShaders.ENV_SHIFT) << i * FixedShaders.UNIT_BITS;
			}
			for (int gen = 0; gen < (u[0] < 0 ? 1 : 2); gen++) {
				for (long light : new long[] { 0L, FixedShaders.LIGHTING, FixedShaders.LIGHTING | FixedShaders.COLOR_MATERIAL, FixedShaders.LINE }) {
					for (long alpha : new long[] { 0, 1, 2, 3, 4, 5, 6, 7 }) {
						for (long fog = 0; fog < 4; fog++) {
							long k = base | gen * 2L | light | alpha << FixedShaders.ALPHA_SHIFT | fog << FixedShaders.FOG_SHIFT;
							out.add("[" + q("fixed " + Long.toHexString(k)) + "," + q(FixedShaders.vertex(k)) + "," + q(FixedShaders.fragment(k)) + "]");
						}
					}
				}
			}
		}
		if (a.length > 0) {
			Path dir = Path.of(a[0]);
			List<Path> all = new ArrayList<>();
			try (DirectoryStream<Path> d = Files.newDirectoryStream(dir, "*.json")) {
				d.forEach(all::add);
			}
			Collections.sort(all);
			for (Path p : all) {
				String j = Files.readString(p);
				String v = j.replaceAll("(?s).*\"vertex\"\\s*:\\s*\"([^\"]+)\".*", "$1"), f = j.replaceAll("(?s).*\"fragment\"\\s*:\\s*\"([^\"]+)\".*", "$1");
				out.add("[" + q("mojang " + p.getFileName()) + "," + q(ShaderES.translate(Files.readString(dir.resolve(v + ".vsh")), false)) + "," + q(ShaderES.translate(Files.readString(dir.resolve(f + ".fsh")), true)) + "]");
			}
		}
		System.out.print(out);
	}
}
