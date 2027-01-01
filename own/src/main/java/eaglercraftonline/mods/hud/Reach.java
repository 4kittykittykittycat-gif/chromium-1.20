package eaglercraftonline.mods.hud;

import eaglercraftonline.mods.HudMod;
import eaglercraftonline.mods.Setting;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class Reach extends HudMod.Lines {
	private final Setting.Amount time = this.add(new Setting.Amount("time", "Shown For", 1, 10, 1, 3, "s"));
	private long at;
	private double far;

	public Reach() {
		super("reach", "Reach", "How far away your last hit was", false, 0.5, 0.57);
	}

	/** You hit something: from your eyes to the nearest point of its box. */
	public void hit(Entity e) {
		Vec3d eye = mc.player.getEyePosition(1.0F);
		AxisAlignedBB b = e.getBoundingBox();
		double x = MathHelper.clamp(eye.x, b.minX, b.maxX) - eye.x, y = MathHelper.clamp(eye.y, b.minY, b.maxY) - eye.y, z = MathHelper.clamp(eye.z, b.minZ, b.maxZ) - eye.z;
		if (mc.objectMouseOver != null && mc.pointedEntity == e) this.far = mc.objectMouseOver.getHitVec().distanceTo(eye);
		else this.far = Math.sqrt(x * x + y * y + z * z);
		this.at = System.nanoTime();
	}

	@Override
	protected String[] lines(boolean example) {
		if (example) return new String[] { "2.94 blocks" };
		if (this.at == 0L || System.nanoTime() - this.at > this.time.value * 1.0e9) return new String[0];
		long n = Math.round(this.far * 100.0);
		return new String[] { n / 100 + "." + (n % 100 < 10 ? "0" : "") + n % 100 + " blocks" };
	}
}
