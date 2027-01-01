package eaglercraftonline;

import com.mojang.blaze3d.platform.InputConstants;
import eaglercraftonline.voice.Flat;
import eaglercraftonline.voice.VoiceScreen;
import eaglercraftonline.voice.VoiceUi;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * Everybody who plays on Chromium Client on this server or realm, for the voice chat. The page does the work (chromium-room.js):
 * it holds the connection, the microphone and the sound. The game only tells it where the players are, and shows what it says.
 */
public final class Room {
	/** Somebody else who is here on Chromium Client. */
	public static final class Person {
		public int id, group, volume = 100;
		/** The name in small letters. */
		public String mc = "";
		public boolean mic, sound, muted, talks;
	}

	/** Made by a player, gone when nobody is in it anymore. */
	public static final class Group {
		public int id, size;
		public String name = "";
		public boolean locked;
	}

	/** By name. */
	public static final List<Person> people = new ArrayList<>();
	public static final List<Group> groups = new ArrayList<>();
	/** What is wrong, or "". */
	public static String problem = "";
	/** The last thing the player should know (a wrong password), or "". */
	public static String note = "";
	/** 0: off, 1: on, 2: the browser asks the player for it. */
	public static int mic;
	/** The number of the group I am in, 0 without one. */
	public static int group;
	/** on: connected. waiting: not yet. push: push to talk. near: those near me hear me too while I am in a group. speaks: others hear me right now. */
	public static boolean on, waiting, sound = true, push, near = true, speaks;

	private static final Map<String, Person> byName = new HashMap<>();
	private static final Map<UUID, Person> real = new HashMap<>();
	private static final StringBuilder feed = new StringBuilder();
	private static String last = "";
	private static int ticks, want, others, rev = -1, read = -1, readAt, notes = -1;
	private static long noteAt;
	private static boolean in, key;

	private Room() {
	}

	/** See __chromiumVoiceDo in chromium-room.js: "mic\t1" turns my microphone on. */
	public static void act(String what) {
		note = "";
		EaglercraftOnlineNet.call("__chromiumVoiceDo", what);
		read();
	}

	/** Every client tick. With nobody else here and the microphone off it only looks twice a second. */
	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			if (!in) return;
			in = false;
			real.clear();
			act("out");
			return;
		}
		in = true;
		++ticks;
		boolean open = mc.screen instanceof VoiceUi;
		if (others == 0 && mic == 0 && !open && ticks % 10 != 0) return;
		int was = want;
		ask(want == 2 || want == 1 && ticks % 4 == 0 ? where(mc) : "");
		if (want == 2 && was != 2) ask(where(mc)); // somebody begins to speak: his first word shouldn't wait for the next tick
		if (rev != read && (open || ticks - readAt >= 4)) read();
	}

	private static void ask(String where) {
		String r = EaglercraftOnlineNet.call("__chromiumVoiceTick", where);
		if (r == null || r.isEmpty() || r.equals(last)) return;
		last = r;
		String[] p = r.split(" ");
		rev = Integer.parseInt(p[0]);
		want = Integer.parseInt(p[1]);
		speaks = p[2].equals("1");
		others = Integer.parseInt(p[3]);
	}

	/** Where I look, and where the others are, seen from my eyes: the page needs it while somebody speaks. */
	private static String where(Minecraft mc) {
		Entity me = mc.getCameraEntity();
		if (me == null || mc.getConnection() == null) return "";
		if (ticks % 10 == 0 || real.isEmpty()) know(mc);
		Camera eye = mc.gameRenderer.getMainCamera();
		feed.setLength(0);
		feed.append(Math.round(eye.getYRot() * 10.0F)).append(' ').append(Math.round(eye.getXRot() * 10.0F));
		double x = me.getX(), y = me.getEyeY(), z = me.getZ();
		for (AbstractClientPlayer p : mc.level.players()) {
			Person o = real.get(p.getUUID());
			if (o == null || p == mc.player) continue;
			double dx = p.getX() - x, dy = p.getEyeY() - y, dz = p.getZ() - z;
			if (dx * dx + dy * dy + dz * dz > 32.0 * 32.0) continue; // far out of hearing
			feed.append(';').append(o.id).append(' ').append(Math.round(dx * 16.0)).append(' ').append(Math.round(dy * 16.0)).append(' ').append(Math.round(dz * 16.0));
			if (p.isSpectator() != mc.player.isSpectator()) feed.append(p.isSpectator() ? " 1" : " 2"); // ghosts hear the living, not the other way round
		}
		return feed.toString();
	}

	/** Only real players: a shop keeper of the server can have a player's name too, but he isn't in the tab list with it. */
	private static void know(Minecraft mc) {
		real.clear();
		for (AbstractClientPlayer p : mc.level.players()) {
			Person o = person(p.getGameProfile().getName());
			if (o == null) continue;
			PlayerInfo i = mc.getConnection().getPlayerInfo(p.getUUID());
			if (i != null && p.getGameProfile().getName().equals(i.getProfile().getName())) real.put(p.getUUID(), o);
		}
	}

	private static void read() {
		readAt = ticks;
		read = rev;
		String r = EaglercraftOnlineNet.call("__chromiumVoiceState", "");
		if (r == null || r.isEmpty()) return;
		people.clear();
		byName.clear();
		groups.clear();
		for (String line : r.split("\n")) {
			String[] p = line.split("\t", -1);
			if (p[0].equals("p") && p.length >= 9) {
				Person o = new Person();
				o.id = Integer.parseInt(p[1]);
				o.mc = p[2];
				o.mic = p[3].equals("1");
				o.sound = p[4].equals("1");
				o.group = Integer.parseInt(p[5]);
				o.volume = Integer.parseInt(p[6]);
				o.muted = p[7].equals("1");
				o.talks = p[8].equals("1");
				people.add(o);
				byName.put(o.mc, o);
			} else if (p[0].equals("g") && p.length >= 5) {
				Group g = new Group();
				g.id = Integer.parseInt(p[1]);
				g.name = p[2].replace('\u00a7', ' ');
				g.locked = p[3].equals("1");
				g.size = Integer.parseInt(p[4]);
				groups.add(g);
			} else if (p[0].equals("me") && p.length >= 10) {
				on = p[1].equals("on");
				mic = Integer.parseInt(p[2]);
				sound = p[3].equals("1");
				group = Integer.parseInt(p[4]);
				waiting = p[1].equals("wait");
				problem = waiting ? "" : p[5];
				push = p[8].equals("ptt");
				near = p[9].equals("1");
				int n = Integer.parseInt(p[6]);
				if (n != notes) {
					note = notes < 0 && n == 0 ? "" : p[7];
					notes = n;
					noteAt = System.currentTimeMillis();
					Minecraft mc = Minecraft.getInstance();
					if (!note.isEmpty() && mc.level != null && !(mc.screen instanceof VoiceUi)) mc.gui.setOverlayMessage(Component.literal(note), false);
				}
			}
		}
		others = people.size();
		people.sort((a, b) -> a.mc.compareTo(b.mc));
		if (!real.isEmpty()) real.replaceAll((id, o) -> byName.getOrDefault(o.mc, o));
	}

	/** What the voice screens say below: what is wrong, or what just happened. */
	public static String message() {
		if (!note.isEmpty() && System.currentTimeMillis() - noteAt < 7000L) return note;
		if (mic == 2) return "Your browser asks if you allow the microphone.";
		return problem;
	}

	public static Person person(String name) {
		return byName.isEmpty() || name == null ? null : byName.get(name.toLowerCase(Locale.ROOT));
	}

	public static Group group(int id) {
		for (Group g : groups) if (g.id == id) return g;
		return null;
	}

	/** The people in my group without me. */
	public static List<Person> mates() {
		if (group == 0) return Collections.emptyList();
		List<Person> l = new ArrayList<>();
		for (Person p : people) if (p.group == group) l.add(p);
		return l;
	}

	// ---- the signs next to names ----

	private static final Component[] SIGNS = new Component[4];
	static final Component NONE = Component.empty();

	static {
		for (int i = 0; i < 4; ++i) SIGNS[i] = ChromiumTag.letters((i % 2 == 1 ? "\ue103" : "\ue104") + (i < 2 ? "\ue105" : ""));
	}

	/** Goes right behind the name of a player who is here on Chromium Client: a green or a red microphone, and a red speaker when he hears nobody. */
	public static Component sign(String name) {
		if (!on || name == null || name.isEmpty()) return NONE;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && name.equalsIgnoreCase(mc.player.getGameProfile().getName())) return SIGNS[(mic == 1 ? 1 : 0) + (sound ? 2 : 0)];
		Person p = person(name);
		return p == null ? NONE : SIGNS[(p.mic ? 1 : 0) + (p.sound ? 2 : 0)];
	}

	// ---- keys and screen ----

	/** Right after the keys of this tick came in. */
	public static void keys() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		boolean menu = false;
		while (mc.options.keyVoice.consumeClick()) menu = true;
		if (menu && mc.screen == null) mc.setScreen(new VoiceScreen(null));
		boolean held = mic == 1 && push && held(mc, mc.options.keyTalk);
		if (held == key) return;
		key = held;
		EaglercraftOnlineNet.call("__chromiumVoiceDo", held ? "key\t1" : "key\t0");
	}

	/** Push to talk goes on in a chest or in these menus, but never while somebody types. */
	private static boolean held(Minecraft mc, KeyMapping k) {
		if (mc.screen == null) return k.isDown();
		if (!(mc.screen instanceof ContainerScreen) && !(mc.screen instanceof VoiceUi ui && !ui.typing())) return false;
		InputConstants.Key i = InputConstants.getKey(k.saveString());
		return i.getType() == InputConstants.Type.KEYSYM && !k.isUnbound() && InputConstants.isKeyDown(mc.getWindow().getWindow(), i.getValue());
	}

	/** Left of the hotbar: others hear me right now, or they can't. Nothing when nobody else is here. */
	public static void draw(GuiGraphics g) {
		if (!on || people.isEmpty() || mic == 1 && !speaks && sound) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;
		int x = g.guiWidth() / 2 - 141, y = g.guiHeight() - 19;
		if (mic != 1 || speaks) {
			Flat.icon(g, mic == 1 ? Flat.MIC : Flat.MUTED, x, y, mic == 1 ? 1.0F : 0.7F);
			x -= 18;
		}
		if (!sound) Flat.icon(g, Flat.SOUND_OFF, x, y, 0.7F);
	}
}
