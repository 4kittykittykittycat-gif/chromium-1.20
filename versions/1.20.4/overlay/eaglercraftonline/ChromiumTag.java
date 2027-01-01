package eaglercraftonline;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * Chromium tag: the logo in front of the names of people who play on Chromium Client, in the tab list, in chat and over
 * heads. Red: owner, pink: media, gray: everyone else.
 *
 * The player's own name always has one, also in singleplayer and without an account: this is our client. Its color is the one the
 * account server gave last (the page remembers it). Others only have one when the account server says so (__eaglercraftOnlineTag).
 */
public final class ChromiumTag {
	/** The font minecraft:chromium_logo: owner, media, player. Same file and characters as Chromium Social. */
	private static final char OWNER = '\ue100', MEDIA = '\ue101', PLAYER = '\ue102';
	private static final ResourceLocation FONT = new ResourceLocation("chromium_logo");
	private static final Style LOGO = Style.EMPTY.withFont(FONT).withColor(0xFFFFFF).withItalic(false).withBold(false)
			.withUnderlined(false).withStrikethrough(false).withObfuscated(false);
	/** Between a name and what it says: "Bob: hi", "Bob » hi", "Bob ➜ hi". */
	private static final String ARROWS = ">\u00bb\u203a\u2192\u279c\u27a4\u27a1\u2794\u279d\u279e\u25b6\u25ba\u21d2\u27a5\u2b9e";
	private static final Map<String, Character> here = new HashMap<>();
	private static String last = "", askedFor = "";
	private static char mine = PLAYER;
	private static int ticks;
	/** Set while the player is drawn as a picture in the inventory: no name there. */
	public static boolean picture;

	private ChromiumTag() {
	}

	/** Every client tick; asks the page once a second (the page asks the server every 30 seconds). */
	public static void tick() {
		String me = myName();
		if (++ticks % 20 != 0 && me.equals(askedFor)) return;
		askedFor = me;
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineTag", server() + "\t" + (Minecraft.getInstance().player == null ? "" : me));
		mine = kind(EaglercraftOnlineNet.call("__eaglercraftOnlineTagMine", me));
		if (r == null) r = "";
		if (r.equals(last)) return;
		last = r;
		here.clear();
		for (String line : r.split("\n")) {
			int i = line.indexOf(':');
			if (i > 0) here.put(line.substring(0, i), kind(line.substring(i + 1)));
		}
	}

	private static char kind(String s) {
		return "owner".equals(s) ? OWNER : "media".equals(s) ? MEDIA : PLAYER;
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
		return mc.player != null ? mc.player.getGameProfile().getName() : mc.getUser() != null ? mc.getUser().getName() : "";
	}

	/** Is this player here on Chromium Client too? */
	static boolean isHere(String name) {
		return !here.isEmpty() && name != null && here.containsKey(name.toLowerCase(Locale.ROOT));
	}

	private static Character logo(String name) {
		if (name == null || name.isEmpty()) return null;
		return name.equalsIgnoreCase(myName()) ? Character.valueOf(mine) : here.get(name.toLowerCase(Locale.ROOT));
	}

	/** Letters of the logo's font: the microphone and the speaker next to names (Room). */
	static Component letters(String s) {
		return Component.literal(s).setStyle(LOGO);
	}

	private static Component with(Character logo, Component c) {
		return logo == null ? c : Component.empty().append(Component.literal(String.valueOf(logo.charValue())).setStyle(LOGO)).append(" ").append(c);
	}

	/** What stands behind a name: the microphone of the voice chat. */
	private static Component signed(Component name, String player) {
		Component sign = Room.sign(player);
		return sign == Room.NONE ? name : Component.empty().append(name).append(sign);
	}

	/** A name in the tab list or over a head, with the logo in front when they play on Chromium Client, and their microphone behind it. */
	public static Component name(String player, Component shown) {
		if (shown == null) return shown;
		try {
			return signed(with(logo(player), clean(shown)), player);
		} catch (Throwable t) {
			return shown;
		}
	}

	/** A line of the tab list. Servers with a list of their own use made-up players there, then the name is in the text. */
	public static Component tab(PlayerInfo p, Component shown) {
		String real = p.getProfile().getName();
		if (shown == null || p.getTabListDisplayName() == null || logo(real) != null) return name(real, shown);
		try {
			String text = new Line(shown).text;
			if (real != null && !real.isEmpty() && text.contains(real)) return clean(shown); // a real player without a logo
			for (int i = 0; i < text.length(); ++i) {
				int end = wordEnd(text, i);
				if (end > i) {
					Character l = logo(text.substring(i, end));
					if (l != null) return signed(with(l, clean(shown)), text.substring(i, end));
					i = end;
				}
			}
			return clean(shown);
		} catch (Throwable t) {
			return shown;
		}
	}

	/** The game never shows a player their own name over their head. Ours has the logo, so it's there when the camera is outside. */
	public static boolean ownHead(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		return e == mc.player && !picture && !mc.options.getCameraType().isFirstPerson();
	}

	/** A chat line from the server, with the sender's logo in front when they play on Chromium Client. */
	public static Component chat(Component c) {
		if (c == null) return null;
		try {
			c = clean(c);
			return with(logo(sender(c)), c);
		} catch (Throwable t) {
			return c;
		}
	}

	/** A chat line whose sender the game knows. */
	public static Component chat(Component c, GameProfile sender) {
		if (c == null || sender == null || sender.getName() == null || sender.getName().isEmpty()) return chat(c);
		try {
			return with(logo(sender.getName()), clean(c));
		} catch (Throwable t) {
			return c;
		}
	}

	/** A chat line without a signature: the server only says what to show as the sender's name. */
	public static Component chat(Component c, Component shownName) {
		if (c == null || shownName == null) return chat(c);
		try {
			String player = sender(shownName), text = new Line(shownName).text.trim();
			if (player == null && (text.isEmpty() || !new Line(c).text.contains(text))) return chat(c);
			c = clean(c);
			return with(logo(player), c); // "[Server] maz_35 is cool" was sent by the server
		} catch (Throwable t) {
			return c;
		}
	}

	/** The text of a line without color codes, and its parts: where each one begins and its style. */
	private static final class Line {
		final List<Style> styles = new ArrayList<>();
		final List<Integer> starts = new ArrayList<>();
		final String text;
		private boolean code;

		Line(Component c) {
			StringBuilder b = new StringBuilder();
			c.visit((style, s) -> {
				styles.add(style);
				starts.add(b.length());
				for (int i = 0; i < s.length(); ++i) {
					char ch = s.charAt(i);
					if (code) code = false;
					else if (ch == '\u00a7') code = true;
					else b.append(ch);
				}
				return Optional.empty();
			}, Style.EMPTY);
			this.text = b.toString();
		}

		String part(int i) {
			return text.substring(starts.get(i), i + 1 < starts.size() ? starts.get(i + 1) : text.length());
		}
	}

	/** Who sent this line? Null when nobody did, or when it can't be told. */
	private static String sender(Component c) {
		if (c.getContents() instanceof TranslatableContents t && t.getKey().equals("chat.type.admin") && t.getArgs().length > 0) {
			Object by = t.getArgs()[0]; // "[Server: Teleported maz_35 to ...]": only who did it
			return sender(by instanceof Component n ? n : Component.literal(String.valueOf(by)));
		}
		Line line = new Line(c);
		Map<String, String> tab = new HashMap<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() != null) {
			for (PlayerInfo p : mc.getConnection().getOnlinePlayers()) {
				String n = p.getProfile().getName();
				if (n != null && !n.isEmpty()) tab.put(n.toLowerCase(Locale.ROOT), n);
			}
		}
		if (c.getContents() instanceof TranslatableContents t && !t.getKey().startsWith("chat.type.") && t.getKey().indexOf('.') > 0 && t.getKey().indexOf('%') < 0 && t.getKey().indexOf(' ') < 0) {
			// the game's own messages: "maz_35 joined the game" is about maz_35, "Teleported maz_35 to ..." isn't
			int end = wordEnd(line.text, 0);
			return end > 0 ? known(line.text.substring(0, end), tab) : null;
		}
		// the first name of a player in the text
		String byText = null;
		int at = Integer.MAX_VALUE;
		for (int i = 0; i < line.text.length(); ++i) {
			int end = wordEnd(line.text, i);
			if (end == i) continue;
			String n = i > 0 ? known(line.text.substring(i - 1, end), tab) : null; // ".Name" is somebody else than "Name"
			if (n == null) n = known(line.text.substring(i, end), tab);
			if (n != null) {
				at = i;
				byText = said(line.text, i, end) ? null : n;
				break;
			}
			i = end;
		}
		// what a part of the line says about its player
		for (int i = 0; i < line.styles.size() && line.starts.get(i) <= at; ++i) {
			String n = player(line.styles.get(i), line.part(i), tab);
			if (n != null) return said(line.text, line.starts.get(i), line.starts.get(i) + line.part(i).length()) ? null : n; // "Bobby: @maz_35 is cool"
		}
		return byText;
	}

	private static String known(String word, Map<String, String> tab) {
		String low = word.toLowerCase(Locale.ROOT), n = tab.get(low);
		if (n != null) return n.equals(word) ? n : null; // "The" isn't the player "the"
		return word.equals(myName()) || here.containsKey(low) ? word : null;
	}

	/** The end of the word that begins at i, or i when none begins there. */
	private static int wordEnd(String s, int i) {
		while (i < s.length() && nameChar(s.charAt(i))) ++i;
		return i;
	}

	private static boolean nameChar(char c) {
		return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
	}

	private static boolean isName(String s) {
		return s.length() >= 3 && s.length() <= 16 && wordEnd(s, 0) == s.length();
	}

	/** Is this place after a "<name>"? Then the name was somebody's we don't know, and this is what they said. */
	private static boolean closed(String s, int at) {
		int open = s.indexOf('<');
		int close = open < 0 ? -1 : s.indexOf('>', open);
		return close > open + 1 && close < at;
	}

	/** Is the name part of what somebody said? "Bobby: maz_35 is cool" yes, "Lobby » maz_35 » hi" no. */
	private static boolean said(String s, int start, int end) {
		return closed(s, start) || separator(s, 0, start) && !separator(s, end, Math.min(s.length(), end + 24));
	}

	/** Is there a "name:" or "name »" between these places? */
	private static boolean separator(String s, int from, int to) {
		boolean word = from > 0;
		for (int i = from; i < to; ++i) {
			char c = s.charAt(i);
			if (Character.isLetterOrDigit(c)) word = true;
			else if (word && (ARROWS.indexOf(c) >= 0 || c == ':' && (i + 1 >= s.length() || s.charAt(i + 1) == ' '))) return true;
		}
		return false;
	}

	/** The player a part of a line belongs to, from what happens when it's pointed at or clicked. */
	private static String player(Style style, String text, Map<String, String> tab) {
		if (style.isEmpty()) return null;
		String in = style.getInsertion();
		if (in != null && isName(in) && (text.contains(in) || known(in, tab) != null)) return in;
		ClickEvent click = style.getClickEvent();
		if (click != null && (click.getAction() == ClickEvent.Action.SUGGEST_COMMAND || click.getAction() == ClickEvent.Action.RUN_COMMAND)) {
			String[] w = click.getValue().trim().split(" ");
			for (int i = 1; i < w.length; ++i) {
				if (i == 1 && isName(w[1]) && isMessage(w[0]) || known(w[i], tab) != null) return w[i];
			}
		}
		HoverEvent hover = style.getHoverEvent();
		HoverEvent.EntityTooltipInfo e = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ENTITY);
		if (e != null && e.type == EntityType.PLAYER) {
			Minecraft mc = Minecraft.getInstance();
			PlayerInfo p = mc.getConnection() == null || e.id == null ? null : mc.getConnection().getPlayerInfo(e.id);
			if (p != null) return p.getProfile().getName();
			List<Component> lines = e.getTooltipLines();
			String n = lines.isEmpty() ? "" : new Line(lines.get(0)).text.trim();
			if (isName(n)) return n;
		}
		return null;
	}

	private static boolean isMessage(String command) {
		String c = command.toLowerCase(Locale.ROOT);
		return c.equals("/msg") || c.equals("/tell") || c.equals("/w") || c.equals("/whisper") || c.equals("/m") || c.equals("/pm") || c.equals("/dm") || c.equals("/message");
	}

	private static boolean isLogo(char c) {
		return c >= OWNER && c <= '\ue105'; // the signs of the voice chat come right after the logos
	}

	/** Takes out logos that somebody else put into a text. In any other font the characters are no logo, but maybe a server's own picture. */
	private static Component clean(Component c) {
		boolean[] fake = new boolean[1];
		c.visit((style, s) -> {
			if (FONT.equals(style.getFont())) {
				for (int i = 0; i < s.length(); ++i) fake[0] |= isLogo(s.charAt(i));
			}
			return Optional.empty();
		}, Style.EMPTY);
		if (!fake[0]) return c;
		MutableComponent out = Component.empty();
		c.visit((style, s) -> {
			if (FONT.equals(style.getFont())) {
				StringBuilder b = new StringBuilder();
				for (int i = 0; i < s.length(); ++i) if (!isLogo(s.charAt(i))) b.append(s.charAt(i));
				s = b.toString();
			}
			out.append(Component.literal(s).setStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}
}
