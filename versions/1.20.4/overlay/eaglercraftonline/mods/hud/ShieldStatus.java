package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.Flat;
import eaglercraftonline.mods.Game;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Green: ready. Blue: up. Red: broken by an axe, with the time it takes. Also for the player you look at. */
public final class ShieldStatus extends HudMod {
	private static final long OFF = 5_000_000_000L; // 100 ticks
	private static final ItemStack SHIELD = new ItemStack(Items.SHIELD);
	private final Setting.Toggle enemy = this.add(new Setting.Toggle("enemy", "Opponent's Too", true));
	private final Map<Integer, Long> broken = new HashMap<>();
	private Player last;
	private long lastAt;

	public ShieldStatus() {
		super("shield", "Shield Status", "If shields are ready, up or broken", false, 0.5, 0.66);
		this.group("PvP");
	}

	/** The server says that somebody's shield was broken with an axe. */
	public void broke(Entity e) {
		if (this.broken.size() > 100) this.broken.clear();
		this.broken.put(e.getId(), System.nanoTime());
	}

	private static boolean has(Player p) {
		return p.getMainHandItem().getItem() == Items.SHIELD || p.getOffhandItem().getItem() == Items.SHIELD;
	}

	private Player opponent() {
		if (!this.enemy.on) return null;
		if (mc.crosshairPickEntity instanceof Player) {
			this.last = (Player) mc.crosshairPickEntity;
			this.lastAt = System.nanoTime();
		}
		return this.last != null && this.last.isAlive() && System.nanoTime() - this.lastAt < 3_000_000_000L && has(this.last) ? this.last : null;
	}

	@Override
	public int width(boolean example) {
		if (example) return this.enemy.on ? 92 : 42;
		if (mc.player == null) return 0;
		int w = has(mc.player) ? 42 : 0;
		return this.opponent() != null ? w + (w > 0 ? 50 : 42) : w;
	}

	@Override
	public int height(boolean example) {
		return 18;
	}

	private void one(Player p, int x, int kind) {
		float left = 0.0F;
		if (p != null) {
			Long at = this.broken.get(p.getId());
			if (at != null) left = Math.max(0.0F, 1.0F - (System.nanoTime() - at) / (float) OFF);
			if (p == mc.player) left = mc.player.getCooldowns().getCooldownPercent(Items.SHIELD, 0.0F);
			kind = left > 0.0F ? 2 : p.isUsingItem() && p.getUseItem().getItem() == Items.SHIELD ? 1 : 0;
		} else if (kind == 2) left = 0.6F;
		int c = kind == 2 ? 0xFFFF5656 : kind == 1 ? 0xFF7ABEFF : 0xFF5CE66E;
		Game.item(SHIELD, x, 0);
		text(kind == 2 ? Math.round(left * 50.0F) / 10.0F + "s" : kind == 1 ? "Up" : "OK", x + 18, 3, c & 0xFFFFFF);
		Flat.fill(x + 18, 13, x + 42, 15, 0x80000000);
		Flat.fill(x + 18, 13, x + 18 + Math.round(24.0F * (kind == 2 ? 1.0F - left : 1.0F)), 15, c);
	}

	@Override
	protected void draw(boolean example) {
		if (example) {
			this.one(null, 0, 0);
			if (this.enemy.on) this.one(null, 50, 2);
			return;
		}
		int x = 0;
		if (has(mc.player)) {
			this.one(mc.player, 0, 0);
			x = 50;
		}
		Player o = this.opponent();
		if (o != null) this.one(o, x, 0);
	}
}
