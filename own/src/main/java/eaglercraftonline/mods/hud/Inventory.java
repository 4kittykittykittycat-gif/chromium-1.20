package eaglercraftonline.mods.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;

public final class Inventory extends HudMod {
	private final Setting.Toggle empty = this.add(new Setting.Toggle("empty", "Hide When Empty", true));

	public Inventory() {
		super("inventory", "Inventory", "What is in your inventory, all the time", false, 1.0, 0.94);
	}

	private static boolean nothing() {
		if (mc.player == null) return true;
		for (int i = 9; i < 36; ++i) if (!mc.player.inventory.mainInventory.get(i).isEmpty()) return false;
		return true;
	}

	@Override
	public int width(boolean example) {
		return !example && this.empty.on && nothing() ? 0 : 162;
	}

	@Override
	public int height(boolean example) {
		return 54;
	}

	@Override
	protected void draw(boolean example) {
		GlStateManager.enableBlend();
		AbstractGui.fill(0, 0, 162, 54, 0x60000000);
		for (int i = 1; i < 9; ++i) AbstractGui.fill(i * 18, 0, i * 18 + 1, 54, 0x18FFFFFF);
		for (int i = 1; i < 3; ++i) AbstractGui.fill(0, i * 18, 162, i * 18 + 1, 0x18FFFFFF);
		if (mc.player == null) return;
		GlStateManager.enableRescaleNormal();
		GlStateManager.enableDepthTest();
		RenderHelper.enableGUIStandardItemLighting();
		for (int i = 9; i < 36; ++i) {
			ItemStack s = mc.player.inventory.mainInventory.get(i);
			if (s.isEmpty()) continue;
			int x = (i - 9) % 9 * 18 + 1, y = (i - 9) / 9 * 18 + 1;
			mc.getItemRenderer().renderItemAndEffectIntoGUI(s, x, y);
			mc.getItemRenderer().renderItemOverlays(mc.fontRenderer, s, x, y);
		}
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableRescaleNormal();
		GlStateManager.enableDepthTest();
	}
}
