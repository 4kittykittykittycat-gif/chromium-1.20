package eaglercraftonline;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.lax1dude.eaglercraft.v1_8.minecraft.WorldClient;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

/**
 * Eaglercraft Online Realms: shares the world running in this browser through the Realms hub. Each player is a stream
 * of ordinary Java protocol bytes, which RealmPeers connects to the world. The hub translates other versions.
 */
public final class RealmHost {
	private RealmHost() {
	}

	private static boolean hosting, isPublic, isSecure = true;
	/** Secure Mode choice on the Realms screen (on unless the host turns it off). */
	public static boolean secureChoice = true;
	private static String code = "", error = "";
	private static long lastInfo;
	private static boolean iconSent;
	private static final Set<Integer> guests = new HashSet<>();

	public static boolean isHosting() {
		return hosting;
	}

	public static boolean isPublic() {
		return isPublic;
	}

	public static boolean isSecure() {
		return isSecure;
	}

	public static String getCode() {
		return code;
	}

	public static String getError() {
		return error;
	}

	public static int players() {
		return guests.size() + 1;
	}

	public static boolean start(boolean makePublic, boolean secureMode) {
		if (hosting) return true;
		Minecraft mc = Minecraft.getInstance();
		if (!WorldClient.active() || mc.gameMode == null || mc.player == null) {
			error = "Open a world first.";
			return false;
		}
		GameType gt = mc.gameMode.getPlayerMode();
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmHost", (makePublic ? "1" : "0") + "|" + SharedConstants.getProtocolVersion() + "|"
				+ SharedConstants.getCurrentVersion().getName() + "|" + gt.getName() + "|8|" + (secureMode ? "1" : "0"));
		if (!"ok".equals(r)) {
			error = "busy".equals(r) ? "A realm is already open." : "Realms aren't available here.";
			return false;
		}
		WorldClient.order("realm\t1\t" + (secureMode ? "1" : "0"));
		WorldClient.guestOut = (stream, data) -> {
			if (data.length == 0) { // the world closed this guest's connection
				guests.remove(stream);
				EaglercraftOnlineNet.call("__eaglercraftOnlineRealmCloseStream", String.valueOf(stream));
			} else {
				EaglercraftOnlineNet.call("__eaglercraftOnlineRealmSend", stream + "\t" + Base64.getEncoder().encodeToString(data));
			}
		};
		hosting = true;
		isPublic = makePublic;
		isSecure = secureMode;
		iconSent = false;
		lastInfo = 0L;
		code = "";
		error = "";
		return true;
	}

	public static void stop() {
		if (hosting) close("");
	}

	private static void close(String why) {
		guests.clear();
		WorldClient.order("realm\t0\t0");
		EaglercraftOnlineNet.call("__eaglercraftOnlineRealmStop", "");
		hosting = false;
		code = "";
		error = why;
	}

	/** Every frame while hosting: hub events in, players' bytes to the integrated server. */
	public static void frame() {
		if (!hosting) return;
		if (!WorldClient.active()) {
			close("");
			return;
		}
		String ev = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmPoll", "");
		if (ev != null && !ev.isEmpty()) {
			for (String line : ev.split("\n")) {
				String[] p = line.split("\t", 3);
				switch (p[0]) {
				case "code":
					code = p.length > 1 ? p[1] : "";
					break;
				case "error":
					close(p.length > 1 ? p[1] : "Realm closed.");
					return;
				case "open":
					guests.add(Integer.parseInt(p[1]));
					WorldClient.order("open\t" + p[1]);
					break;
				case "close":
					guests.remove(Integer.valueOf(p[1]));
					WorldClient.order("close\t" + p[1]);
					break;
				case "data":
					if (p.length > 2) WorldClient.guestData(Integer.parseInt(p[1]), Base64.getDecoder().decode(p[2]));
					break;
				// the upload is behind: hold the server's packets until it catches up, so the page can't run out of memory
				case "pause":
				case "resume":
					WorldClient.order("hold\t" + (p[0].equals("pause") ? "1" : "0"));
					break;
				}
			}
		}
		long now = System.currentTimeMillis();
		if (!code.isEmpty() && now - lastInfo >= 5000L) { // only once the hub has answered (the tunnel is open)
			lastInfo = now;
			String icon = iconSent || !isPublic ? "" : WorldPicture.get();
			if (!icon.isEmpty()) iconSent = true;
			EaglercraftOnlineNet.call("__eaglercraftOnlineRealmInfo", players() + (icon.isEmpty() ? "" : "|" + icon));
		}
	}

	/** Banned names for Players & Bans (the server's reply to /realm bans). */
	public static List<String> bans = new ArrayList<>();

	/** True if this system message was realm data for the host's screens, not something to show. */
	public static boolean onSystemChat(Component c) {
		if (!hosting || c == null) return false;
		String t = c.getString();
		if (!t.startsWith(RealmGuard.BAN_LIST_MARKER)) return false;
		List<String> b = new ArrayList<>();
		for (String n : t.substring(RealmGuard.BAN_LIST_MARKER.length()).split(",")) if (!n.trim().isEmpty()) b.add(n.trim());
		bans = b;
		return true;
	}

	/** Host tools: sends /realm ... from the host's player (handled by the integrated server). */
	public static void hostCommand(String cmd) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() != null) mc.getConnection().sendCommand("realm " + cmd);
	}

	/** Address to join a realm by code. */
	public static String joinAddress(String c) {
		String a = EaglercraftOnlineNet.call("__eaglercraftOnlineRealmAddr", c);
		return a == null ? "" : a;
	}
}
