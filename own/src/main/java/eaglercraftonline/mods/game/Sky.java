package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

/** Only how it looks for you: the server's time and weather stay what they are. */
public final class Sky extends Mod {
	private static final long[] TIMES = { -1L, 1000L, 6000L, 12500L, 18000L };
	private final Setting.Choice time = this.add(new Setting.Choice("time", "Time", 2, "Real", "Morning", "Noon", "Sunset", "Night"));
	private final Setting.Toggle dry = this.add(new Setting.Toggle("dry", "No Rain", true));

	public Sky() {
		super("sky", "Time and Weather", "Pick the sky you like", false);
	}

	/** -1: the real one. */
	public long time() {
		return this.isOn() ? TIMES[this.time.value] : -1L;
	}

	public boolean dry() {
		return this.isOn() && this.dry.on;
	}
}
