package eaglercraftonline.mods.game;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import net.minecraft.util.Hand;

/** How it looked in 1.7 and 1.8. Only the look: what you can do and what the server sees stays the same. */
public final class OldAnimations extends Mod {
	private final Setting.Toggle block = this.add(new Setting.Toggle("block", "Sword Blocking", true));
	private final Setting.Toggle punch = this.add(new Setting.Toggle("punch", "Swing While Using", true));
	private final Setting.Toggle still = this.add(new Setting.Toggle("still", "No Cooldown Drop", true));

	public OldAnimations() {
		super("oldanimations", "Old Animations", "Sword blocking and swings like in 1.8", false);
		this.group("PvP");
	}

	/** Holds up a shield with a sword in the other hand: the sword blocks, and the shield isn't shown. */
	public boolean blocks(LivingEntity e) {
		return this.isOn() && this.block.on && e.getHeldItemMainhand().getItem() instanceof SwordItem && e.isHandActive() && e.getActiveHand() == Hand.OFF_HAND && e.getActiveItemStack().getItem() == Items.SHIELD;
	}

	public boolean hides(LivingEntity e, ItemStack s) {
		return this.isOn() && this.block.on && s.getItem() == Items.SHIELD && s == e.getHeldItemOffhand() && e.getHeldItemMainhand().getItem() instanceof SwordItem;
	}

	/** The sword in front of you. side: 1 right, -1 left. */
	public static void pose(int side) {
		GlStateManager.translatef(side * -0.14142136F, 0.08F, 0.14142136F);
		GlStateManager.rotatef(-102.25F, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotatef(side * 13.365F, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotatef(side * 78.05F, 0.0F, 0.0F, 1.0F);
	}

	public boolean still() {
		return this.isOn() && this.still.on;
	}

	/** Attack was pressed while an item is used: the arm swings here, the server hears nothing of it. */
	public void punch() {
		if (!this.isOn() || !this.punch.on || mc.player.isSwingInProgress && mc.player.swingProgressInt < 3 && mc.player.swingProgressInt >= 0) return;
		mc.player.swingProgressInt = -1;
		mc.player.isSwingInProgress = true;
		mc.player.swingingHand = Hand.MAIN_HAND;
	}
}
