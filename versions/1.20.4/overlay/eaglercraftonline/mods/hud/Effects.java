package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.Game;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;

public final class Effects extends HudMod {
	private final Setting.Toggle names = this.add(new Setting.Toggle("names", "Names", true));

	public Effects() {
		super("effects", "Effect Timers", "What works on you, and how long", true, 1.0, 0.02);
	}

	private final List<MobEffectInstance> now = new ArrayList<>();

	private List<MobEffectInstance> list(boolean example) {
		List<MobEffectInstance> l = this.now;
		l.clear();
		if (mc.player != null) l.addAll(mc.player.getActiveEffects());
		if (l.isEmpty() && example) {
			l.add(Game.speed());
			l.add(Game.strength());
		}
		return l;
	}

	@Override
	public int width(boolean example) {
		int w = 0;
		for (MobEffectInstance e : this.list(example)) w = Math.max(w, 21 + Math.max(this.names.on ? wide(Game.name(e)) : 0, wide(Game.time(e))));
		return w;
	}

	@Override
	public int height(boolean example) {
		return this.list(example).size() * 21 - 3;
	}

	@Override
	protected void draw(boolean example) {
		List<MobEffectInstance> l = this.list(example);
		for (int i = 0; i < l.size(); ++i) Game.effect(l.get(i), 0, i * 21);
		for (int i = 0; i < l.size(); ++i) {
			MobEffectInstance e = l.get(i);
			boolean soon = e.getDuration() < 200 && (e.getDuration() / 5 & 1) == 0;
			if (this.names.on) text(Game.name(e), 21, i * 21, 0xFFFFFF);
			text(Game.time(e), 21, i * 21 + (this.names.on ? 10 : 5), soon ? 0xFF5555 : 0xAAAAAA);
		}
	}
}
