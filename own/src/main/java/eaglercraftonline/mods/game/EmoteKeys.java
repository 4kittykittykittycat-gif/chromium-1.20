package eaglercraftonline.mods.game;

import eaglercraftonline.emotes.EmotesScreen;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

/** Not a mod to turn on: where the key of the wheel and the slices are changed. */
public final class EmoteKeys extends Mod {
	public EmoteKeys() {
		super("emotes", "Emotes", "Hold the key, point at an emote and let go", true);
		this.add(new Setting.Key("key", "Wheel Key", g -> g.keyBindEmotes));
		this.add(new Setting.Open("open", "Your Wheel", "Edit", EmotesScreen::new));
		this.group("Utility");
		this.always();
	}
}
