package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class Zoom extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "Key", g -> g.keyZoom));
	public final Setting.Amount much = this.add(new Setting.Amount("much", "How Close", 2, 10, 1, 4, "x"));
	private double now = 1.0, target = 0.25;
	private long at;

	public Zoom() {
		super("zoom", "Zoom", "Hold the key, the wheel goes closer", true);
	}

	private boolean held() {
		return this.isOn() && mc.options.keyZoom.isDown();
	}

	/** What the field of view is multiplied with. Goes there smoothly, equally fast at any frame rate. */
	public double factor() {
		boolean held = this.held();
		if (!held) {
			this.target = 1.0 / this.much.value;
			if (this.now == 1.0) return 1.0;
		}
		long t = System.nanoTime();
		double s = Math.min((t - this.at) / 1.0E9, 0.05), to = held ? this.target : 1.0;
		this.at = t;
		this.now += (to - this.now) * (1.0 - Math.exp(-9.0 * s));
		if (Math.abs(to - this.now) < 0.0005) this.now = to;
		return this.now;
	}

	/** The mouse wheel. True: it was for the zoom. */
	public boolean wheel(double by) {
		if (mc.screen != null || !this.held()) return false;
		if (by != 0.0) this.target = Math.max(0.01, Math.min(1.0, this.target - Math.signum(by) * 0.05));
		return true;
	}
}
