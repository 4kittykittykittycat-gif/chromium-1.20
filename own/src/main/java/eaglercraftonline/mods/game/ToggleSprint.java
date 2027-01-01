package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;

/** Runs without holding the sprint key. Everything that stops a sprint still does. */
public final class ToggleSprint extends Mod {
	public ToggleSprint() {
		super("sprint", "Toggle Sprint", "Always sprint when you walk", false);
	}
}
