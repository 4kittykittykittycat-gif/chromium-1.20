package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.Game;
import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class Armor extends HudMod {
	private final Setting.Choice form = this.add(new Setting.Choice("form", "Shows", 0, "What Is Left", "Percent", "Only Items"));
	private final Setting.Toggle hand = this.add(new Setting.Toggle("hand", "Held Item", true));

	public Armor() {
		super("armor", "Armor", "Your armor and how much is left", true, 1.0, 0.65);
	}

	private final List<ItemStack> now = new ArrayList<>(5);

	private List<ItemStack> items(boolean example) {
		List<ItemStack> l = this.now;
		l.clear();
		for (int i = 3; i >= 0 && mc.player != null; --i) {
			ItemStack s = mc.player.getInventory().armor.get(i);
			if (!s.isEmpty()) l.add(s);
		}
		ItemStack h = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
		if (this.hand.on && !h.isEmpty()) l.add(h);
		if (l.isEmpty() && example) {
			l.add(new ItemStack(Items.DIAMOND_HELMET));
			l.add(new ItemStack(Items.DIAMOND_CHESTPLATE));
			l.add(new ItemStack(Items.DIAMOND_LEGGINGS));
			l.add(new ItemStack(Items.DIAMOND_BOOTS));
		}
		return l;
	}

	private String left(ItemStack s) {
		if (this.form.value == 2) return "";
		if (!s.isDamageableItem()) return s.getCount() > 1 ? "" + s.getCount() : "";
		int n = s.getMaxDamage() - s.getDamageValue();
		return this.form.value == 1 ? n * 100 / s.getMaxDamage() + "%" : "" + n;
	}

	@Override
	public int width(boolean example) {
		List<ItemStack> l = this.items(example);
		if (l.isEmpty()) return 0;
		int w = 0;
		for (ItemStack s : l) w = Math.max(w, wide(this.left(s)));
		return 16 + (w == 0 ? 0 : w + 3);
	}

	@Override
	public int height(boolean example) {
		return this.items(example).size() * 17 - 1;
	}

	@Override
	protected void draw(boolean example) {
		List<ItemStack> l = this.items(example);
		int w = this.width(example);
		boolean right = this.x > 0.5;
		for (int i = 0; i < l.size(); ++i) Game.item(l.get(i), right ? w - 16 : 0, i * 17);
		for (int i = 0; i < l.size(); ++i) {
			ItemStack s = l.get(i);
			String t = this.left(s);
			if (t.isEmpty()) continue;
			int c = !s.isDamageableItem() ? 0xFFFFFF : s.getDamageValue() * 4 > s.getMaxDamage() * 3 ? 0xFF5555 : s.getDamageValue() * 2 > s.getMaxDamage() ? 0xFFFF55 : 0xFFFFFF;
			text(t, right ? w - 19 - wide(t) : 19, i * 17 + 4, c);
		}
	}
}
