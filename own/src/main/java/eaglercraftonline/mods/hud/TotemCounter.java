package eaglercraftonline.mods.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class TotemCounter extends HudMod {
	private final Setting.Toggle none = this.add(new Setting.Toggle("none", "Show at 0", false));
	private static final ItemStack TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);

	public TotemCounter() {
		super("totems", "Totem Counter", "How many totems you have left", false, 0.0, 1.0);
	}

	private static int count() {
		int n = 0;
		if (mc.player == null) return 0;
		for (ItemStack s : mc.player.inventory.mainInventory) if (s.getItem() == Items.TOTEM_OF_UNDYING) n += s.getCount();
		for (ItemStack s : mc.player.inventory.offHandInventory) if (s.getItem() == Items.TOTEM_OF_UNDYING) n += s.getCount();
		return n;
	}

	@Override
	public int width(boolean example) {
		int n = count();
		return n == 0 && !example && !this.none.on ? 0 : 19 + wide(Integer.toString(n == 0 && example ? 5 : n));
	}

	@Override
	public int height(boolean example) {
		return 16;
	}

	@Override
	protected void draw(boolean example) {
		int n = count();
		if (n == 0 && example) n = 5;
		GlStateManager.enableRescaleNormal();
		GlStateManager.enableDepthTest();
		RenderHelper.enableGUIStandardItemLighting();
		mc.getItemRenderer().renderItemAndEffectIntoGUI(TOTEM, 0, 0);
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableRescaleNormal();
		GlStateManager.disableDepthTest();
		text(Integer.toString(n), 19, 4, n == 0 ? 0xFF5555 : n == 1 ? 0xFFFF55 : 0xFFFFFF);
		GlStateManager.enableDepthTest();
	}
}
