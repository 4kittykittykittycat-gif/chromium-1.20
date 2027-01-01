package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.Clicks;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.settings.KeyBinding;

public final class Keystrokes extends HudMod {
	private static final int KEY = 20, GAP = 2, ALL = KEY * 3 + GAP * 2;
	private final Setting.Color color = this.add(new Setting.Color("color", "Color", 0));
	private final Setting.Toggle mouse = this.add(new Setting.Toggle("mouse", "Mouse Buttons", true));
	private final Setting.Toggle jump = this.add(new Setting.Toggle("jump", "Jump", true));

	public Keystrokes() {
		super("keystrokes", "Keystrokes", "The keys you press", false, 0.0, 0.45);
	}

	@Override
	public int width(boolean example) {
		return ALL;
	}

	@Override
	public int height(boolean example) {
		return KEY * 2 + GAP + (this.mouse.on ? KEY + GAP : 0) + (this.jump.on ? 12 + GAP : 0);
	}

	private void key(KeyBinding k, String s, String small, int x, int y, int w, int h) {
		boolean down = k.isKeyDown();
		AbstractGui.fill(x, y, x + w, y + h, down ? 0xB0FFFFFF : 0x80000000);
		int c = down ? 0x202020 : this.color.rgb();
		if (s == null) AbstractGui.fill(x + w / 2 - 9, y + h / 2 - 1, x + w / 2 + 9, y + h / 2 + 1, 0xFF000000 | c);
		else if (small == null) text(s, x + (w - wide(s)) / 2 + 1, y + (h - 8) / 2, c);
		else {
			text(s, x + (w - wide(s)) / 2 + 1, y + 2, c);
			text(small, x + (w - wide(small)) / 2 + 1, y + 11, c);
		}
	}

	private static String name(KeyBinding k) {
		String s = k.getLocalizedName();
		return s.length() > 3 ? s.substring(0, 3) : s.toUpperCase(java.util.Locale.ROOT);
	}

	@Override
	protected void draw(boolean example) {
		int step = KEY + GAP, y = step * 2;
		key(mc.gameSettings.keyBindForward, name(mc.gameSettings.keyBindForward), null, step, 0, KEY, KEY);
		key(mc.gameSettings.keyBindLeft, name(mc.gameSettings.keyBindLeft), null, 0, step, KEY, KEY);
		key(mc.gameSettings.keyBindBack, name(mc.gameSettings.keyBindBack), null, step, step, KEY, KEY);
		key(mc.gameSettings.keyBindRight, name(mc.gameSettings.keyBindRight), null, step * 2, step, KEY, KEY);
		if (this.mouse.on) {
			int w = (ALL - GAP) / 2;
			key(mc.gameSettings.keyBindAttack, "LMB", Clicks.perSecond(0) + "", 0, y, w, KEY);
			key(mc.gameSettings.keyBindUseItem, "RMB", Clicks.perSecond(1) + "", w + GAP, y, w, KEY);
			y += step;
		}
		if (this.jump.on) key(mc.gameSettings.keyBindJump, null, null, 0, y, ALL, 12);
	}
}
