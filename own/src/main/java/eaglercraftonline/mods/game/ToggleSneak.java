package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class ToggleSneak extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "On/Off Key", g -> g.keyBindSneakMod));
	private boolean down, was;

	public ToggleSneak() {
		super("sneak", "Toggle Sneak", "Press sneak once to stay down, again to get up", false);
		this.group("Utility");
	}

	/** What the game should take for the sneak key. */
	public boolean sneak(boolean key) {
		if (!this.isOn() || mc.player.isSpectator() || mc.player.abilities.isFlying || mc.player.isPassenger()) {
			this.down = false;
			this.was = key;
			return key;
		}
		if (key && !this.was) this.down = !this.down;
		this.was = key;
		return this.down;
	}
}
