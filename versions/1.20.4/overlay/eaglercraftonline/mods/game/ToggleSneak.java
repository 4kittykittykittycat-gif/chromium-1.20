package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

/** The same switch as Minecraft's own option, and Minecraft's own key does it. */
public final class ToggleSneak extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "On/Off Key", g -> g.keySneakMod));

	public ToggleSneak() {
		super("sneak", "Toggle Sneak", "Press sneak once to stay down, again to get up", false);
		this.group("Utility");
	}

	@Override
	protected void switched() {
		mc.options.toggleCrouch().set(this.isOn());
	}

	/** Does a press of the sneak key right now stay until the next one? Flying down and getting off a horse always take holding it. */
	public boolean toggles() {
		return this.isOn() && mc.player != null && !mc.player.getAbilities().flying && !mc.player.isPassenger() && !mc.player.isSpectator();
	}
}
