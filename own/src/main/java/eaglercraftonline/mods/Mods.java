package eaglercraftonline.mods;

import eaglercraftonline.EaglercraftOnlineNet;
import eaglercraftonline.mods.game.*;
import eaglercraftonline.mods.hud.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** All client mods, and the places where the game calls them. */
public final class Mods {
	private static final Logger LOGGER = LogManager.getLogger("Mods");
	public static final List<Mod> ALL = new ArrayList<>();

	// on the screen
	public static final Fps FPS = add(new Fps());
	public static final Coordinates COORDINATES = add(new Coordinates());
	public static final Keystrokes KEYSTROKES = add(new Keystrokes());
	public static final Cps CPS = add(new Cps());
	public static final Ping PING = add(new Ping());
	public static final Armor ARMOR = add(new Armor());
	public static final Effects EFFECTS = add(new Effects());
	public static final Direction DIRECTION = add(new Direction());
	public static final Clock CLOCK = add(new Clock());
	// in the game
	public static final ToggleSprint SPRINT = add(new ToggleSprint());
	public static final Zoom ZOOM = add(new Zoom());
	public static final Fullbright FULLBRIGHT = add(new Fullbright());
	public static final Outline OUTLINE = add(new Outline());
	public static final Sky SKY = add(new Sky());
	public static final LowFire LOW_FIRE = add(new LowFire());
	public static final NoShake NO_SHAKE = add(new NoShake());

	private static boolean loaded;

	private Mods() {
	}

	private static <T extends Mod> T add(T m) {
		ALL.add(m);
		return m;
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
				else if (Minecraft.getInstance().gameSettings == null) continue; // they are being read right now, and tell us themselves
				else if (m == FPS) m.set(Minecraft.getInstance().gameSettings.showFps); // as it was set before there were mods
				else if (m == COORDINATES) m.set(Minecraft.getInstance().gameSettings.showXYZ);
			} catch (Throwable t) {
				LOGGER.error("The mod {} can't be loaded", m.id);
				LOGGER.error(t);
			}
		}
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

	public static void save() {
		StringBuilder b = new StringBuilder();
		for (Mod m : ALL) {
			b.append(m.id).append('\t').append(m.isOn() ? 1 : 0);
			if (m instanceof HudMod) b.append("\tx=").append(((HudMod) m).x).append("\ty=").append(((HudMod) m).y);
			for (Setting s : m.settings) b.append('\t').append(s.id).append('=').append(s.save());
			b.append('\n');
		}
		EaglercraftOnlineNet.call("__eaglercraftOnlineMods", b.toString());
	}

	/** A switch in the game's own options that is a mod now. */
	public static void option(Mod m, boolean on) {
		load();
		if (m.isOn() == on) return;
		m.set(on);
		save();
	}

	public static boolean option(Mod m) {
		load();
		return m.isOn();
	}

	// ---- what the game calls ----

	/** 20 times a second. */
	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.world == null || mc.player == null) return;
		load();
		while (mc.gameSettings.keyBindMods.isPressed()) if (mc.currentScreen == null) mc.displayGuiScreen(new ModsScreen(null));
		for (Mod m : ALL) if (m.isOn()) m.tick();
	}

	/** With the rest of what is on the screen in a world. */
	public static void draw(int w, int h) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo || mc.currentScreen instanceof HudScreen) return;
		load();
		for (Mod m : ALL) if (m instanceof HudMod && m.isOn()) ((HudMod) m).render(w, h, false);
	}

	/** A mouse button went down. */
	public static void click(int button) {
		Clicks.add(button);
	}
}
