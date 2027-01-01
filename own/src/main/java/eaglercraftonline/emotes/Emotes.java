package eaglercraftonline.emotes;

import eaglercraftonline.EaglercraftOnlineNet;
import eaglercraftonline.RealmHost;
import eaglercraftonline.mods.Mods;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Util;

/**
 * Who dances what. The wheel tells it what you chose, and everything that draws a player finds his Dance in eoDance. Which emotes are
 * yours says the account server (chromium-emotes.js asks it). The others here see yours through the room, and only if that server
 * finds it in your account too. While nobody dances none of this costs anything.
 */
public final class Emotes {
	/** Free for everybody. */
	public static final String FREE = "default";
	/** Seconds: in the world, where they stand still with it while it is paused, and in the menus. */
	static double time, now;
	private static long before;
	private static int ticks;

	static final Dance me = new Dance(""), menu = new Dance("");
	private static final List<Dance> others = new ArrayList<>();
	/** Somebody dances, or stops just now. */
	private static boolean any;
	private static String heard = "";
	/** The camera as it was before the emote, -1: it's not ours. */
	private static int view = -1;

	private Emotes() {
	}

	/** Every frame, before anything is drawn. */
	public static void frame() {
		Minecraft mc = Minecraft.getInstance();
		long n = Util.nanoTime();
		double d = before == 0L ? 0.0 : Math.max(0.0, (n - before) / 1.0E9);
		before = n;
		now += d;
		if (!mc.isGamePaused()) time += d;
		EmoteWheel.frame(mc, (float) Math.min(0.1, d));
		if (view >= 0 && !me.plays(time) && !Mods.FREELOOK.looking()) back(mc); // looking around borrows the camera too
	}

	/** Every client tick. */
	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.world == null || mc.player == null) {
			if (any || view >= 0) forget(mc);
			return;
		}
		if (++ticks % 4 == 0) listen(mc);
		if (!any) return;
		if (!mc.player.isAlive()) stop();
		for (Iterator<Dance> all = others.iterator(); all.hasNext();) if (all.next().over(time)) all.remove();
		any = !me.over(time) || !others.isEmpty();
		for (AbstractClientPlayerEntity p : mc.world.getPlayers()) p.eoDance = !any ? null : p != mc.player ? of(p.getGameProfile().getName()) : me.over(time) ? null : me;
	}

	private static Dance of(String name) {
		for (Dance d : others) if (d.name.equalsIgnoreCase(name)) return d;
		return null;
	}

	/** The world is gone. */
	private static void forget(Minecraft mc) {
		others.clear();
		heard = "";
		any = false;
		me.stop();
		if (view >= 0 && mc.gameSettings.thirdPersonView == 2) mc.gameSettings.thirdPersonView = view;
		view = -1;
	}

	// ---- the others ----

	/** What the room says about the others here: a line for each, the name, the emote and for how many milliseconds already. */
	private static void listen(Minecraft mc) {
		boolean alone = mc.isSingleplayer() && !RealmHost.isHosting();
		String count = alone ? "" : EaglercraftOnlineNet.call("__chromiumRoomTick", "");
		if (count == null) count = "";
		if (count.equals(heard)) return;
		heard = count;
		String all = alone ? null : EaglercraftOnlineNet.call("__chromiumRoomEmotes", "");
		String self = mc.player.getGameProfile().getName();
		List<Dance> still = new ArrayList<>();
		if (all != null) for (String line : all.split("\n")) {
			String[] p = line.split("\t");
			if (p.length < 3 || p[0].isEmpty() || p[0].equalsIgnoreCase(self)) continue;
			Clip c = Clip.of(p[1]);
			double at;
			try {
				at = Math.max(0.0, Double.parseDouble(p[2]) / 1000.0);
			} catch (NumberFormatException e) {
				continue;
			}
			if (c == null || !(at < c.length)) continue; // a newer version's, or it's over
			Dance d = of(p[0]);
			if (d == null) others.add(d = new Dance(p[0]));
			if (!d.is(c, at, time)) d.play(c, at, time);
			still.add(d);
			any = true;
		}
		for (Dance d : others) if (!still.contains(d)) d.stop();
	}

	// ---- you ----

	/** In the world, or the you in the main menu. */
	public static void play(String id) {
		Clip c = Clip.of(id);
		if (c == null || !owns(id)) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.world == null || mc.player == null) {
			menu.play(c, 0.0, now);
			return;
		}
		String not = not(mc.player);
		if (not != null) {
			mc.ingameGUI.setOverlayMessage(not, false);
			return;
		}
		me.play(c, 0.0, time);
		mc.player.eoDance = me;
		any = true;
		EaglercraftOnlineNet.call("__chromiumEmotePlay", id);
		if (mc.gameSettings.emoteFirstPerson || mc.gameSettings.thirdPersonView == 2) return;
		view = mc.gameSettings.thirdPersonView;
		look(mc, 2);
	}

	public static void stop() {
		menu.stop();
		if (me.plays(time)) EaglercraftOnlineNet.call("__chromiumEmotePlay", "");
		me.stop();
	}

	static boolean plays() {
		return Minecraft.getInstance().world == null ? menu.plays(now) : me.plays(time);
	}

	/** You in the main menu, or null while you just stand there. */
	public static Dance menu() {
		return menu.over(now) ? null : menu;
	}

	/** Why you can't right now, or null. Sneaking is fine: it starts when you stand up. */
	private static String not(ClientPlayerEntity p) {
		if (!p.isAlive() || p.isSpectator()) return "You can't do emotes right now";
		if (p.isPassenger()) return "You can't do emotes while you ride";
		if (p.isElytraFlying() || p.isSwimming() || p.isSleeping()) return "Stand up for an emote";
		if (p.getEaglerSkinModel().highPoly != null && Minecraft.getInstance().gameSettings.enableFNAWSkins) return "Your skin's model can't do emotes";
		return null;
	}

	/** Has this body nothing else to do? */
	static boolean free(LivingEntity e) {
		return e.isAlive() && e.getPose() == net.minecraft.entity.Pose.STANDING && !e.isPassenger() && !e.isSpectator();
	}

	// ---- the camera ----

	/** The same as F5 does it. */
	private static void look(Minecraft mc, int how) {
		mc.gameSettings.thirdPersonView = how;
		mc.gameRenderer.loadEntityShader(how == 0 ? mc.getRenderViewEntity() : null);
		mc.worldRenderer.setDisplayListEntitiesDirty();
	}

	/** Back to how it was, unless it has been changed on the way. */
	private static void back(Minecraft mc) {
		if (mc.gameSettings.thirdPersonView == 2) look(mc, view);
		view = -1;
	}

	// ---- what is yours ----

	private static final Map<String, String[]> told = new HashMap<>();
	private static String told0 = null;

	/** Only what the account server has said. Saying something else to this game helps nobody: the others don't get to see it. */
	public static boolean owns(String id) {
		if (FREE.equals(id)) return true;
		String[] p = told.get(id);
		return p != null && p[1].equals("1");
	}

	/** What a locked one says: what it costs, or that nobody can buy it yet. */
	public static String price(String id) {
		String[] p = told.get(id);
		return p == null || p[2].isEmpty() ? "Coming soon" : p[2] + " coins in the Shop";
	}

	/** fresh: somebody is looking, so the page may ask the server again when its answer is old. */
	public static void ask(boolean fresh) {
		String r = EaglercraftOnlineNet.call("__chromiumEmotes", fresh ? "1" : "");
		if (r == null) r = "";
		if (r.equals(told0)) return;
		told0 = r;
		told.clear();
		for (String line : r.split("\n")) {
			String[] p = line.split("\t", -1);
			if (p.length == 3) told.put(p[0], p);
		}
		Slices.welcome();
	}

	/** For the tests. */
	public static String json() {
		Minecraft mc = Minecraft.getInstance();
		StringBuilder b = new StringBuilder("{\"playing\":\"").append(mc.world == null ? menu.id(now) : me.id(time)).append("\",\"shows\":").append(mc.world == null ? menu.over(now) ? 0.0F : menu.shows() : me.over(time) ? 0.0F : me.shows());
		b.append(",\"view\":").append(mc.gameSettings.thirdPersonView).append(",\"owned\":[");
		String comma = "";
		for (Clip c : Clip.all()) {
			if (!owns(c.id)) continue;
			b.append(comma).append('"').append(c.id).append('"');
			comma = ",";
		}
		b.append("],\"slots\":[");
		for (int i = 0; i < Slices.ALL; ++i) b.append(i == 0 ? "\"" : ",\"").append(Slices.in(i)).append('"');
		b.append("],\"others\":{");
		comma = "";
		for (Dance d : others) {
			b.append(comma).append('"').append(d.name).append("\":[\"").append(d.id(time)).append("\",").append(d.shows()).append(']');
			comma = ",";
		}
		b.append("},\"wheel\":").append(EmoteWheel.json());
		if (mc.currentScreen instanceof EmotesScreen) b.append(",\"screen\":").append(((EmotesScreen) mc.currentScreen).json());
		return b.append('}').toString();
	}
}
