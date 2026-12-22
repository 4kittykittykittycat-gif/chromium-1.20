package eaglercraftonline;

import java.util.ArrayList;
import java.util.List;
import org.teavm.jso.JSBody;

/**
 * The page side lives in eaglercraft-online-net.js (window.__eaglercraftOnline*), the same
 * functions and localStorage keys as 1.14.4, so accounts, regions and top servers are shared between versions.
 */
public final class EaglercraftOnlineNet {
	private EaglercraftOnlineNet() {
	}

	@JSBody(params = { "fn", "arg" }, script = "try { var f = window[fn]; return typeof f === 'function' ? String(f(arg)) : null; } catch (e) { console.error('page function ' + fn, e); return null; }")
	private static native String call0(String fn, String arg);

	public static String call(String fn, String arg) {
		try {
			return call0(fn, arg == null ? "" : arg);
		} catch (Throwable t) {
			return null;
		}
	}

	/** Each region: id, name, url, players today ("-" if unknown). */
	public static List<String[]> regions() {
		List<String[]> out = new ArrayList<>();
		String r = call("__eaglercraftOnlineRegionList", "");
		if (r != null && !r.isEmpty()) {
			for (String line : r.split("\n")) {
				String[] p = line.split("\t", -1);
				if (p.length >= 4) out.add(p);
			}
		}
		if (out.isEmpty()) {
			out.add(new String[] { "nae", "New York (NAE)", "wss://140-82-13-220.sslip.io/", "-" });
			out.add(new String[] { "naw", "Los Angeles (NAW)", "wss://149-28-90-55.sslip.io/", "-" });
		}
		return out;
	}

	public static String currentWisp() {
		String r = call("__eaglercraftOnlineGetWisp", "");
		return r == null ? "" : r;
	}

	public static void setWisp(String url) {
		call("__eaglercraftOnlineSetWisp", url);
	}

	/** Name and address of each Top Server (banned ones already removed). */
	public static List<String[]> topServers() {
		List<String[]> out = new ArrayList<>();
		String r = call("__eaglercraftOnlineTopList", "");
		if (r == null || r.isEmpty()) return out;
		String[] parts = r.split("\n");
		for (int i = 0; i + 1 < parts.length; i += 2) out.add(new String[] { parts[i], parts[i + 1] });
		return out;
	}
}
