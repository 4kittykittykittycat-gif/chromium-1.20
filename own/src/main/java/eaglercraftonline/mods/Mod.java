package eaglercraftonline.mods;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/**
 * One client mod: its own class, its own switch, its own settings. To add one: extend this (or HudMod for something on the
 * screen) and put it into the list in Mods. Everything else (the Mods screen, saving, moving it around) works by itself.
 */
public abstract class Mod {
	protected static final Minecraft mc = Minecraft.getInstance();
	public final String id, name, about;
	final boolean first;
	final List<Setting> settings = new ArrayList<>();
	String group = "HUD";
	private boolean on, always;

	/** id: how it is saved, never changes. first: on for somebody new. */
	protected Mod(String id, String name, String about, boolean first) {
		this.id = id;
		this.name = name;
		this.about = about;
		this.first = first;
		this.on = first;
	}

	public final boolean isOn() {
		return this.on;
	}

	public final void set(boolean on) {
		if (this.on == on || this.always) return;
		this.on = on;
		this.switched();
	}

	protected final <T extends Setting> T add(T s) {
		this.settings.add(s);
		return s;
	}

	/** No switch: it only has settings. */
	protected final void always() {
		this.always = true;
	}

	final boolean isAlways() {
		return this.always;
	}

	/** Where it stands in the Mods menu: one of Mods.GROUPS. */
	protected final void group(String g) {
		this.group = g;
	}

	/** How tall its picture in the Mods menu is. 0: none, its words are there instead. */
	protected int previewTall() {
		return 0;
	}

	protected void preview(int w, int h) {
	}

	/** It was turned on or off. */
	protected void switched() {
	}

	/** 20 times a second while it is on and a world is open. */
	public void tick() {
	}
}
