package eaglercraftonline;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Eaglercraft Online Realms Secure Mode (runs in the integrated server). Guests must /register once and /login every
 * time they join. Only salted, stretched hashes are kept, inside the world's own save. Login commands are handled here
 * and never reach chat, command handling or logs. The host never needs (or can be targeted by) a login.
 * It runs on the server side: it must not touch client classes.
 */
public final class RealmGuard {
	private RealmGuard() {
	}

	private static final int ITERATIONS = 20000, LOGIN_SECONDS = 90, MAX_TRIES = 3;
	/** The text the host's game reads (and hides) to fill its Banned list. */
	public static final String BAN_LIST_MARKER = "\u00a7r\u00a70\u00a7r[eo-realm-bans]";

	private static final Logger LOGGER = LoggerFactory.getLogger("RealmGuard");
	private static boolean secure, open;
	private static final Set<UUID> authed = new HashSet<>();
	private static final Map<UUID, Waiting> waiting = new HashMap<>();
	private static final java.util.Random random = new java.security.SecureRandom();

	private static final class Waiting {
		final double x, y, z;
		final float yaw, pitch;
		int ticks, tries, lastHold = -100;

		Waiting(ServerPlayer p) {
			x = p.getX();
			y = p.getY();
			z = p.getZ();
			yaw = p.getYRot();
			pitch = p.getXRot();
		}
	}

	/** Saved with the world: lower-case name -> "salt:hash" (hex), and banned names. */
	public static final class Accounts extends SavedData {
		static final SavedData.Factory<Accounts> FACTORY = new SavedData.Factory<>(Accounts::new, Accounts::load, null);
		final Map<String, String> entries = new HashMap<>();
		final Set<String> banned = new TreeSet<>();

		public Accounts() {
		}

		static Accounts load(CompoundTag tag) {
			Accounts a = new Accounts();
			CompoundTag accounts = tag.getCompound("accounts");
			for (String name : accounts.getAllKeys()) a.entries.put(name, accounts.getString(name));
			ListTag banned = tag.getList("banned", Tag.TAG_STRING);
			for (int i = 0; i < banned.size(); i++) a.banned.add(banned.getString(i));
			return a;
		}

		@Override
		public CompoundTag save(CompoundTag tag) {
			CompoundTag accounts = new CompoundTag();
			this.entries.forEach(accounts::putString);
			tag.put("accounts", accounts);
			ListTag banned = new ListTag();
			for (String name : this.banned) banned.add(StringTag.valueOf(name));
			tag.put("banned", banned);
			return tag;
		}
	}

	/** From the LAN control packet: "realm:1" secure, "realm:0" open; null when the world stops being shared. */
	public static void setOpen(boolean isOpen, boolean isSecure) {
		open = isOpen;
		secure = isOpen && isSecure;
		authed.clear();
		waiting.clear();
	}

	public static boolean isOpen() {
		return open;
	}

	private static Accounts accounts(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(Accounts.FACTORY, "eaglercraftonline_realm_accounts");
	}

	private static String name(ServerPlayer p) {
		return p.getGameProfile().getName();
	}

	/** Refusal message for a banned name joining from outside, or null. */
	public static Component refuse(MinecraftServer server, String name) {
		if (!open || name == null) return null;
		try {
			if (accounts(server).banned.contains(name.toLowerCase())) return Component.literal("You're banned from this realm.");
		} catch (RuntimeException e) {
			LOGGER.error("Could not read this realm's ban list", e);
			return Component.literal("This realm's ban list can't be read. Ask the host.");
		}
		return null;
	}

	/** A player who joined from somewhere else (Realms or LAN), not the host playing in this browser. */
	public static boolean isGuest(ServerPlayer p) {
		return p != null && p.connection != null && p.connection.eoIsGuest();
	}

	/** A guest of a Secure Mode realm who hasn't logged in yet. */
	public static boolean blocked(ServerPlayer p) {
		return secure && isGuest(p) && !authed.contains(p.getUUID());
	}

	private static void say(ServerPlayer p, String msg, ChatFormatting color) {
		p.sendSystemMessage(Component.literal(msg).withStyle(color));
	}

	private static boolean registered(ServerPlayer p) {
		return accounts(p.level().getServer()).entries.containsKey(name(p).toLowerCase());
	}

	private static void prompt(ServerPlayer p) {
		say(p, registered(p) ? "This realm is in secure mode. Log in with /login <password>"
				: "This realm is in secure mode. Make an account with /register <password> <password>", ChatFormatting.GOLD);
	}

	public static void joined(ServerPlayer p) {
		if (!blocked(p)) return;
		waiting.put(p.getUUID(), new Waiting(p));
		p.setInvulnerable(true);
		p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(registered(p) ? "/login <password>" : "/register <password> <password>")));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Secure realm").withStyle(ChatFormatting.GOLD)));
		prompt(p);
	}

	public static void left(ServerPlayer p) {
		if (p == null) return;
		if (waiting.remove(p.getUUID()) != null) p.setInvulnerable(false); // never saved invulnerable
		authed.remove(p.getUUID());
	}

	/** Every server tick for each player: remind a guest who hasn't logged in, and time out. */
	public static void tick(ServerGamePacketListenerImpl h) {
		ServerPlayer p = h.player;
		if (!blocked(p)) return;
		Waiting w = waiting.get(p.getUUID());
		if (w == null) {
			joined(p);
			return;
		}
		++w.ticks;
		if (w.ticks % 200 == 0) prompt(p);
		if (w.ticks > LOGIN_SECONDS * 20) h.disconnect(Component.literal("You took too long to log in."));
	}

	/** Movement while not logged in: send them back to where they joined. True if the move was refused. */
	public static boolean holdStill(ServerGamePacketListenerImpl h) {
		if (!blocked(h.player)) return false;
		Waiting w = waiting.get(h.player.getUUID());
		// The client answers every correction with a move of its own, so correcting each move would bounce packets back
		// and forth without end (thousands a second). A few corrections a second keep them in place.
		if (w != null && w.ticks - w.lastHold >= 10) {
			w.lastHold = w.ticks;
			h.teleport(w.x, w.y, w.z, w.yaw, w.pitch);
		}
		return true;
	}

	/** A chat message. True if it was refused (a guest who hasn't logged in). */
	public static boolean onChat(ServerGamePacketListenerImpl h) {
		if (!blocked(h.player)) return false;
		prompt(h.player);
		return true;
	}

	/**
	 * A command, without the slash. Login commands are always handled (and hidden) here; anything else from a guest who
	 * hasn't logged in is refused. Returns true if the command was consumed.
	 */
	public static boolean onCommand(ServerGamePacketListenerImpl h, String raw) {
		if (!open) return false;
		ServerPlayer p = h.player;
		String[] a = raw.trim().split("\\s+");
		String cmd = a[0].toLowerCase();
		if (!isGuest(p)) {
			if (cmd.equals("realm")) {
				hostCommand(p, a);
				return true;
			}
			if (secure && (cmd.equals("login") || cmd.equals("register") || cmd.equals("l") || cmd.equals("reg") || cmd.equals("changepassword"))) {
				say(p, "You're the host, so you never need to log in.", ChatFormatting.GRAY);
				return true;
			}
			return false;
		}
		if (!secure) return false;
		String name = name(p).toLowerCase();
		Accounts acc = accounts(p.level().getServer());
		boolean in = authed.contains(p.getUUID());
		switch (cmd) {
		case "register":
		case "reg": {
			String bad = in ? null : a.length == 3 ? checkPassword(a[1], name) : null;
			if (in) say(p, "You're already logged in.", ChatFormatting.GRAY);
			else if (acc.entries.containsKey(name)) say(p, "This name already has an account here. Use /login <password>", ChatFormatting.RED);
			else if (a.length != 3 || !a[1].equals(a[2])) say(p, "Usage: /register <password> <password> (type the same password twice)", ChatFormatting.RED);
			else if (bad != null) say(p, bad, ChatFormatting.RED);
			else {
				acc.entries.put(name, hash(a[1], null));
				acc.setDirty();
				pass(p, "Account made. Next time, log in with /login <password>");
			}
			return true;
		}
		case "login":
		case "l": {
			String stored = acc.entries.get(name);
			if (in) say(p, "You're already logged in.", ChatFormatting.GRAY);
			else if (stored == null) say(p, "No account yet. Use /register <password> <password>", ChatFormatting.RED);
			else if (a.length != 2) say(p, "Usage: /login <password>", ChatFormatting.RED);
			else if (matches(a[1], stored)) pass(p, "Logged in. Welcome back!");
			else {
				Waiting w = waiting.get(p.getUUID());
				int tries = w != null ? ++w.tries : MAX_TRIES;
				if (tries >= MAX_TRIES) h.disconnect(Component.literal("Wrong password too many times."));
				else say(p, "Wrong password. " + (MAX_TRIES - tries) + (MAX_TRIES - tries == 1 ? " try left." : " tries left."), ChatFormatting.RED);
			}
			return true;
		}
		case "changepassword": {
			String stored = acc.entries.get(name);
			String bad = a.length == 3 ? checkPassword(a[2], name) : null;
			if (!in) say(p, "Log in first.", ChatFormatting.RED);
			else if (a.length != 3) say(p, "Usage: /changepassword <old password> <new password>", ChatFormatting.RED);
			else if (stored == null || !matches(a[1], stored)) say(p, "Your old password is wrong.", ChatFormatting.RED);
			else if (bad != null) say(p, bad, ChatFormatting.RED);
			else {
				acc.entries.put(name, hash(a[2], null));
				acc.setDirty();
				say(p, "Password changed.", ChatFormatting.GREEN);
			}
			return true;
		}
		default:
			if (!in) {
				prompt(p);
				return true;
			}
			return false;
		}
	}

	/** Host tools: /realm kick|ban|unban|reset <name>, /realm bans */
	private static void hostCommand(ServerPlayer host, String[] a) {
		MinecraftServer server = host.level().getServer();
		Accounts acc = accounts(server);
		String sub = a.length > 1 ? a[1].toLowerCase() : "";
		if (sub.equals("bans")) {
			host.sendSystemMessage(Component.literal(BAN_LIST_MARKER + String.join(",", acc.banned)));
			return;
		}
		String name = a.length > 2 ? a[2].replaceAll("[^A-Za-z0-9_]", "") : "", key = name.toLowerCase();
		if (name.isEmpty()) sub = "";
		ServerPlayer target = null;
		for (ServerPlayer sp : server.getPlayerList().getPlayers()) if (isGuest(sp) && name(sp).equalsIgnoreCase(name)) target = sp;
		switch (sub) {
		case "kick":
			if (target == null) {
				say(host, name + " isn't in your realm.", ChatFormatting.RED);
			} else {
				target.connection.disconnect(Component.literal("You were kicked by the host."));
				say(host, "Kicked " + name + ".", ChatFormatting.YELLOW);
			}
			break;
		case "ban":
			acc.banned.add(key);
			acc.setDirty();
			if (target != null) target.connection.disconnect(Component.literal("You're banned from this realm."));
			say(host, "Banned " + name + ". They can't join this world's realm anymore.", ChatFormatting.YELLOW);
			break;
		case "unban":
			if (acc.banned.remove(key)) {
				acc.setDirty();
				say(host, "Unbanned " + name + ".", ChatFormatting.GREEN);
			} else {
				say(host, name + " isn't banned.", ChatFormatting.GRAY);
			}
			break;
		case "reset":
			if (acc.entries.remove(key) != null) {
				acc.setDirty();
				say(host, "Reset " + name + "'s login. Next time they join they make a new password with /register.", ChatFormatting.GREEN);
				if (target != null) say(target, "The host reset your login. Next time you join, use /register again.", ChatFormatting.GOLD);
			} else {
				say(host, name + " doesn't have a login on this world.", ChatFormatting.GRAY);
			}
			break;
		default:
			say(host, "Realm tools: /realm kick <name>, /realm ban <name>, /realm unban <name>, /realm reset <name>", ChatFormatting.GRAY);
		}
	}

	private static void pass(ServerPlayer p, String msg) {
		authed.add(p.getUUID());
		waiting.remove(p.getUUID());
		p.setInvulnerable(false);
		p.connection.send(new ClientboundClearTitlesPacket(true));
		say(p, msg, ChatFormatting.GREEN);
	}

	private static String checkPassword(String pw, String name) {
		if (pw.length() < 5) return "Use at least 5 characters.";
		if (pw.length() > 64) return "That password is too long (64 characters max).";
		if (pw.equalsIgnoreCase(name)) return "Don't use your name as your password.";
		return null;
	}

	private static String hex(byte[] b) {
		StringBuilder sb = new StringBuilder(b.length * 2);
		for (byte x : b) sb.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
		return sb.toString();
	}

	private static byte[] unhex(String s) {
		byte[] b = new byte[s.length() / 2];
		for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
		return b;
	}

	private static String hash(String pw, byte[] salt) {
		if (salt == null) {
			salt = new byte[16];
			random.nextBytes(salt);
		}
		byte[] h = Sha256.of(salt, pw.getBytes(StandardCharsets.UTF_8));
		for (int i = 0; i < ITERATIONS; i++) h = Sha256.of(h, salt);
		return hex(salt) + ":" + hex(h);
	}

	private static boolean matches(String pw, String stored) {
		int i = stored.indexOf(':');
		if (i <= 0) return false;
		String test = hash(pw, unhex(stored.substring(0, i)));
		if (test.length() != stored.length()) return false;
		int diff = 0;
		for (int k = 0; k < test.length(); k++) diff |= test.charAt(k) ^ stored.charAt(k);
		return diff == 0;
	}
}
