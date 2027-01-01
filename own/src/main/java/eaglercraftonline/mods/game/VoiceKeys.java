package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import eaglercraftonline.voice.VoiceSettingsScreen;

/** Not a mod to turn on: where the voice chat's keys are changed, and the way to its settings. */
public final class VoiceKeys extends Mod {
	public VoiceKeys() {
		super("voice", "Voice Chat", "Talk to players near you", true);
		this.add(new Setting.Key("key", "Menu Key", g -> g.keyBindVoice));
		this.add(new Setting.Key("talk", "Push to Talk", g -> g.keyBindTalk));
		this.add(new Setting.Open("open", "Settings", "Open", VoiceSettingsScreen::new));
		this.group("Utility");
		this.always();
	}
}
