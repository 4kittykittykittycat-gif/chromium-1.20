package eaglercraftonline.mods.game;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;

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
		return this.isOn() && this.block.on && e.isUsingItem() && e.getUsedItemHand() == InteractionHand.OFF_HAND && e.getUseItem().is(Items.SHIELD) && e.getMainHandItem().getItem() instanceof SwordItem;
	}

	public boolean hides(LivingEntity e, ItemStack s) {
		return this.isOn() && this.block.on && s.is(Items.SHIELD) && s == e.getOffhandItem() && e.getMainHandItem().getItem() instanceof SwordItem;
	}

	/** The sword in front of you. */
	public static void pose(PoseStack p, HumanoidArm arm) {
		int side = arm == HumanoidArm.RIGHT ? 1 : -1;
		p.translate(side * -0.14142136F, 0.08F, 0.14142136F);
		p.mulPose(Axis.XP.rotationDegrees(-102.25F));
		p.mulPose(Axis.YP.rotationDegrees(side * 13.365F));
		p.mulPose(Axis.ZP.rotationDegrees(side * 78.05F));
	}

	public boolean still() {
		return this.isOn() && this.still.on;
	}

	/** Attack was pressed while an item is used: the arm swings here, the server hears nothing of it. */
	public void punch() {
		if (!this.isOn() || !this.punch.on || mc.player.swinging && mc.player.swingTime < 3 && mc.player.swingTime >= 0) return;
		mc.player.swingTime = -1;
		mc.player.swinging = true;
		mc.player.swingingArm = InteractionHand.MAIN_HAND;
	}
}
