package eaglercraftonline;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * Chromium tag: the logo in front of the names of people who play on Chromium Client, in the tab list, in chat and over
 * heads. Who is on this server comes from the page (__eaglercraftOnlineTag). Red: owner, pink: media, gray: everyone else.
 */
public final class ChromiumTag {
	/** The font minecraft:chromium_logo: owner, media, player. Same file and characters as Chromium Social. */
	private static final char OWNER = '\ue100', MEDIA = '\ue101', PLAYER = '\ue102';
	private static final Style LOGO = Style.EMPTY.withFont(new ResourceLocation("chromium_logo")).withColor(0xFFFFFF)
			.withItalic(false).withBold(false);
	private static final Map<String, Character> here = new HashMap<>();
	private static String last = "";
	private static int ticks;

	private ChromiumTag() {
	}

	/** Every client tick; asks the page once a second (the page asks the server every 30 seconds). */
	public static void tick() {
		if (++ticks % 20 != 0) return;
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineTag", server() + "\t" + myName());
		if (r == null) r = "";
		if (r.equals(last)) return;
		last = r;
		here.clear();
		for (String line : r.split("\n")) {
			int i = line.indexOf(':');
			if (i <= 0) continue;
			String kind = line.substring(i + 1);
			here.put(line.substring(0, i), "owner".equals(kind) ? OWNER : "media".equals(kind) ? MEDIA : PLAYER);
		}
	}

	private static String server() {
		if (RealmHost.isHosting()) return RealmHost.getCode().isEmpty() ? "" : RealmHost.joinAddress(RealmHost.getCode());
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || mc.isLocalServer()) return "";
		ServerData d = mc.getCurrentServer();
		return d == null || d.ip == null ? "" : d.ip;
	}

	private static String myName() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? "" : mc.player.getGameProfile().getName();
	}

	private static Character logo(String name) {
		return name == null || here.isEmpty() ? null : here.get(name.toLowerCase(Locale.ROOT));
	}

	private static Component with(char logo, Component c) {
		return Component.empty().append(Component.literal(String.valueOf(logo)).setStyle(LOGO)).append(" ").append(c);
	}

	/** A name in the tab list or over a head, with the logo in front when they play on Chromium Client. */
	public static Component name(String player, Component shown) {
		if (shown == null) return shown;
		Character l = logo(player);
		return l == null ? shown : with(l, shown);
	}

	/** The logo for a chat line: the last tagged name before the first ':' or '>' ("<name> hi", "[VIP] name: hi"). */
	private static Character sender(String text) {
		if (here.isEmpty() || text == null || text.startsWith("You whisper")) return null;
		int end = -1;
		for (int i = 0, n = Math.min(text.length(), 80); i < n; ++i) {
			char c = text.charAt(i);
			if (c == ':' || c == '>' || c == '\u00bb' || c == '\u203a' || c == '\u2192') {
				end = i;
				break;
			}
		}
		if (end <= 0) return null;
		Character found = null;
		int start = -1;
		for (int i = 0; i <= end; ++i) {
			char c = text.charAt(i);
			boolean code = c == '\u00a7' && i + 1 < end;
			boolean word = !code && i < end && (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_');
			if (word) {
				if (start < 0) start = i;
			} else {
				if (start >= 0) {
					Character l = logo(text.substring(start, i));
					if (l != null) found = l;
					start = -1;
				}
				if (code) ++i;
			}
		}
		return found;
	}

	/** A chat line from the server, with the sender's logo in front when they play on Chromium Client. */
	public static Component chat(Component c) {
		if (c == null) return null;
		try {
			Character l = sender(c.getString());
			return l == null ? c : with(l, c);
		} catch (Throwable t) {
			return c;
		}
	}
}
