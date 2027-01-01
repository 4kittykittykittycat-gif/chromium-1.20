package eaglercraftonline.mods;

import eaglercraftonline.EaglercraftOnlineNet;
import eaglercraftonline.mods.game.*;
import eaglercraftonline.mods.hud.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** All client mods, and the places where the game calls them. */
public final class Mods {
	private static final Logger LOGGER = LoggerFactory.getLogger("Mods");
	public static final List<Mod> ALL = new ArrayList<>();

	public static final String[] GROUPS = { "PvP", "HUD", "Visuals", "Utility" };

	// in this order in the menu, and it stays that way: everything keeps its place
	public static final Hitboxes HITBOXES = add(new Hitboxes(false));
	public static final Hitboxes ELYTRA_HITBOX = add(new Hitboxes(true));
	public static final Crosshair CROSSHAIR = add(new Crosshair());
	public static final Centered CENTERED = add(new Centered());
	public static final ShieldStatus SHIELD = add(new ShieldStatus());
	public static final Reach REACH = add(new Reach(), "PvP");
	public static final TotemPop TOTEM_POP = add(new TotemPop());
	public static final OldAnimations OLD = add(new OldAnimations());
	public static final NoShake NO_SHAKE = add(new NoShake(), "PvP");

	public static final AppleSkin APPLE_SKIN = add(new AppleSkin());
	public static final Armor ARMOR = add(new Armor());
	public static final Effects EFFECTS = add(new Effects());
	public static final Cps CPS = add(new Cps());
	public static final Keystrokes KEYSTROKES = add(new Keystrokes());
	public static final Inventory INVENTORY = add(new Inventory());
	public static final TotemCounter TOTEMS = add(new TotemCounter());
	public static final Coordinates COORDINATES = add(new Coordinates());
	public static final Direction DIRECTION = add(new Direction());
	public static final Clock CLOCK = add(new Clock());
	public static final Fps FPS = add(new Fps());
	public static final Ping PING = add(new Ping());

	public static final Outline OUTLINE = add(new Outline(), "Visuals");
	public static final Glint GLINT = add(new Glint());
	public static final NoShading NO_SHADING = add(new NoShading());
	public static final LowFire LOW_FIRE = add(new LowFire(), "Visuals");
	public static final Fullbright FULLBRIGHT = add(new Fullbright(), "Visuals");
	public static final Sky SKY = add(new Sky(), "Visuals");

	public static final ToggleSprint SPRINT = add(new ToggleSprint(), "Utility");
	public static final ToggleSneak SNEAK = add(new ToggleSneak());
	public static final Zoom ZOOM = add(new Zoom(), "Utility");
	public static final Freelook FREELOOK = add(new Freelook());
	public static final EmoteKeys EMOTES = add(new EmoteKeys());
	public static final VoiceKeys VOICE = add(new VoiceKeys());

	private static boolean loaded;

	private Mods() {
	}

	private static <T extends Mod> T add(T m) {
		ALL.add(m);
		return m;
	}

	private static <T extends Mod> T add(T m, String group) {
		m.group(group);
		return add(m);
	}

	/** The mods of one group. */
	static List<Mod> in(String group) {
		List<Mod> l = new ArrayList<>();
		for (Mod m : ALL) if (m.group.equals(group)) l.add(m);
		return l;
	}

	// ---- saving: one line per mod, the same in all versions: id, 1 or 0, name=value ... ----

	static void load() {
		if (loaded) return;
		loaded = true;
		String all = EaglercraftOnlineNet.call("__eaglercraftOnlineMods", "");
		Map<String, String[]> lines = new HashMap<>();
		if (all != null) for (String l : all.split("\n")) {
			String[] p = l.split("\t");
			if (p.length >= 2) lines.put(p[0], p);
		}
		// one that can't be read stays as it was made, the others don't suffer from it
		for (Mod m : ALL) {
			try {
				String[] p = lines.get(m.id);
				if (p != null) load(m, p);
			} catch (Throwable t) {
				LOGGER.error("The mod {} can't be loaded", m.id, t);
			}
		}
		// Minecraft has these two itself: one switch for both, and the mods' place keeps it
		Options o = Minecraft.getInstance().options;
		if (!lines.containsKey(SNEAK.id)) SNEAK.set(o.toggleCrouch().get());
		o.toggleCrouch().set(SNEAK.isOn());
		o.toggleSprint().set(SPRINT.isOn());
	}

	private static void load(Mod m, String[] p) {
		for (int i = 2; i < p.length; ++i) {
			int eq = p[i].indexOf('=');
			if (eq < 0) continue;
			String k = p[i].substring(0, eq), v = p[i].substring(eq + 1);
			try {
				if (m instanceof HudMod && k.equals("x")) ((HudMod) m).x = Math.max(0.0, Math.min(1.0, Double.parseDouble(v)));
				else if (m instanceof HudMod && k.equals("y")) ((HudMod) m).y = Math.max(0.0, Math.min(1.0, Double.parseDouble(v)));
				else for (Setting s : m.settings) if (s.id.equals(k)) s.load(v);
			} catch (NumberFormatException e) {
				// stays as it is
			}
		}
		m.set(p[1].equals("1"));
	}

	private static boolean known(String id) {
		for (Mod m : ALL) if (m.id.equals(id)) return true;
		return false;
	}

	public static void save() {
		StringBuilder b = new StringBuilder();
		for (Mod m : ALL) {
			b.append(m.id).append('\t').append(m.isOn() ? 1 : 0);
			if (m instanceof HudMod) b.append("\tx=").append(((HudMod) m).x).append("\ty=").append(((HudMod) m).y);
			for (Setting s : m.settings) if (!(s instanceof Setting.Key || s instanceof Setting.Open)) b.append('\t').append(s.id).append('=').append(s.save());
			b.append('\n');
		}
		// what another version of the game has written about mods that aren't in this one stays
		String all = EaglercraftOnlineNet.call("__eaglercraftOnlineMods", "");
		if (all != null) for (String l : all.split("\n")) if (l.indexOf('\t') > 0 && !known(l.substring(0, l.indexOf('\t')))) b.append(l).append('\n');
		EaglercraftOnlineNet.call("__eaglercraftOnlineMods", b.toString());
	}

	/** One that Minecraft's own options switch too. */
	public static void option(Mod m, boolean on) {
		load();
		if (m.isOn() == on) return;
		m.set(on);
		save();
	}

	// ---- what the game calls ----

	/** 20 times a second. */
	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		load();
		if (mc.level == null || mc.player == null) return;
		while (mc.options.keyMods.consumeClick()) if (mc.screen == null) mc.setScreen(new ModsScreen(null));
		Options o = mc.options;
		flip(o.keyHitboxes, HITBOXES);
		flip(o.keyFullbright, FULLBRIGHT);
		flip(o.keySprintMod, SPRINT);
		flip(o.keySneakMod, SNEAK);
		for (Mod m : ALL) if (m.isOn()) m.tick();
	}

	/** A key that turns a mod on and off while you play. */
	private static void flip(KeyMapping k, Mod m) {
		boolean any = false;
		while (k.consumeClick()) any = !any;
		if (!any || Minecraft.getInstance().screen != null) return;
		m.set(!m.isOn());
		save();
		Minecraft.getInstance().gui.setOverlayMessage(Component.literal(m.name + (m.isOn() ? ": On" : ": Off")), false);
	}

	/** With the rest of what is on the screen in a world. */
	public static void draw(GuiGraphics g, int w, int h) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.screen instanceof HudScreen) return;
		load();
		Flat.g = g;
		wide = w;
		tall = h;
		g.drawManaged(HUD);
	}

	private static int wide, tall;
	private static final Runnable HUD = () -> {
		for (Mod m : ALL) if (m instanceof HudMod h && m.isOn()) h.render(wide, tall, false);
	};

	/** What stands on an item, with a line more when it is food. */
	public static List<Component> tooltip(ItemStack s, List<Component> lines) {
		String food = APPLE_SKIN.line(s);
		if (food == null) return lines;
		List<Component> l = new ArrayList<>(lines);
		l.add(Component.literal(food));
		return l;
	}

	/** A mouse button went down. */
	public static void click(int button) {
		Clicks.add(button);
	}
}
