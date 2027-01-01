package eaglercraftonline.mods.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/** Green: ready. Blue: up. Red: broken by an axe, with the time it takes. Also for the player you look at. */
public final class ShieldStatus extends HudMod {
	private static final long OFF = 5_000_000_000L; // 100 ticks
	private static final ItemStack SHIELD = new ItemStack(Items.SHIELD);
	private final Setting.Toggle enemy = this.add(new Setting.Toggle("enemy", "Your Opponent's Too", true));
	private final Map<Integer, Long> broken = new HashMap<>();
	private PlayerEntity last;
	private long lastAt;

	public ShieldStatus() {
		super("shield", "Shield Status", "If shields are ready, up or broken", false, 0.5, 0.72);
		this.group("PvP");
	}

	/** The server says that somebody's shield was broken with an axe. */
	public void broke(Entity e) {
		if (this.broken.size() > 100) this.broken.clear();
		this.broken.put(e.getEntityId(), System.nanoTime());
	}

	private static boolean has(PlayerEntity p) {
		return p.getHeldItem(Hand.MAIN_HAND).getItem() == Items.SHIELD || p.getHeldItem(Hand.OFF_HAND).getItem() == Items.SHIELD;
	}

	private PlayerEntity opponent() {
		if (!this.enemy.on) return null;
		if (mc.pointedEntity instanceof PlayerEntity) {
			this.last = (PlayerEntity) mc.pointedEntity;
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

	private void one(PlayerEntity p, int x, int kind) {
		float left = 0.0F;
		if (p != null) {
			Long at = this.broken.get(p.getEntityId());
			if (at != null) left = Math.max(0.0F, 1.0F - (System.nanoTime() - at) / (float) OFF);
			if (p == mc.player) left = mc.player.getCooldownTracker().getCooldown(Items.SHIELD, 0.0F);
			kind = left > 0.0F ? 2 : p.isHandActive() && p.getActiveItemStack().getItem() == Items.SHIELD ? 1 : 0;
		} else if (kind == 2) left = 0.6F;
		int c = kind == 2 ? 0xFFFF5656 : kind == 1 ? 0xFF7ABEFF : 0xFF5CE66E;
		GlStateManager.enableRescaleNormal();
		GlStateManager.enableDepthTest();
		RenderHelper.enableGUIStandardItemLighting();
		mc.getItemRenderer().renderItemAndEffectIntoGUI(SHIELD, x, 0);
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableRescaleNormal();
		GlStateManager.disableDepthTest();
		text(kind == 2 ? Math.round(left * 50.0F) / 10.0F + "s" : kind == 1 ? "Up" : "OK", x + 18, 3, c & 0xFFFFFF);
		AbstractGui.fill(x + 18, 13, x + 42, 15, 0x80000000);
		AbstractGui.fill(x + 18, 13, x + 18 + Math.round(24.0F * (kind == 2 ? 1.0F - left : 1.0F)), 15, c);
		GlStateManager.enableDepthTest();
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
		PlayerEntity o = this.opponent();
		if (o != null) this.one(o, x, 0);
	}
}
