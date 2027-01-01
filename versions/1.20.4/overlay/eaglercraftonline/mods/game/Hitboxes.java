package eaglercraftonline.mods.game;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ThickLines;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The boxes you can hit, and where somebody looks. elytra: only players who fly with one. They stand in for the boxes of F3+B. */
public final class Hitboxes extends Mod {
	private final boolean elytra;
	private final Setting.Color color = this.add(new Setting.Color("color", "Color", 0));
	private final Setting.Toggle facing = this.add(new Setting.Toggle("facing", "Facing Line", true));
	private final Setting.Toggle eyes = this.add(new Setting.Toggle("eyes", "Eye Line", true));
	private final Setting.Toggle players;
	private final Setting.Toggle near = this.add(new Setting.Toggle("near", "Red When in Reach", true));
	private final Setting.Amount wide = this.add(new Setting.Amount("wide", "Line", 1, 5, 0.5, 2, ""));

	public Hitboxes(boolean elytra) {
		super(elytra ? "elytrabox" : "hitboxes", elytra ? "Elytra Hitbox" : "Hitboxes", elytra ? "Boxes only around players who fly" : "The box you have to hit, and where they look", false);
		this.elytra = elytra;
		this.group("PvP");
		if (!elytra) this.add(new Setting.Key("key", "On/Off Key", g -> g.keyHitboxes));
		this.players = elytra ? null : this.add(new Setting.Toggle("players", "Only Players", false));
	}

	/** Draws it if it is on for this one. p: where the entity stands. */
	public boolean draw(Entity e, PoseStack p, MultiBufferSource to, float partialTicks) {
		if (!this.isOn() || e == mc.player && mc.options.getCameraType().isFirstPerson() || e.isInvisible()) return false;
		if (this.elytra ? !(e instanceof Player l && l.isFallFlying()) : !(e instanceof Player) && (this.players.on || !(e instanceof LivingEntity))) return false;
		int c = this.near.on && mc.crosshairPickEntity == e ? 0xFF4040 : this.color.rgb();
		float r = (c >> 16 & 255) / 255.0F, g = (c >> 8 & 255) / 255.0F, b = (c & 255) / 255.0F;
		double h = e.getBbWidth() / 2.0;
		VertexConsumer v = to.getBuffer(ThickLines.of(this.wide.value));
		LevelRenderer.renderLineBox(p, v, -h, 0.0, -h, h, e.getBbHeight(), h, r, g, b, 1.0F);
		float ey = e.getEyeHeight();
		if (this.eyes.on && e instanceof LivingEntity) LevelRenderer.renderLineBox(p, v, -h, ey - 0.01, -h, h, ey + 0.01, h, 1.0F, 0.3F, 0.3F, 1.0F);
		if (this.facing.on) {
			Vec3 l = e.getViewVector(partialTicks);
			float x = (float) l.x, y = (float) l.y, z = (float) l.z;
			v.vertex(p.last().pose(), 0.0F, ey, 0.0F).color(122, 190, 255, 255).normal(p.last().normal(), x, y, z).endVertex();
			v.vertex(p.last().pose(), x * 2.0F, ey + y * 2.0F, z * 2.0F).color(122, 190, 255, 255).normal(p.last().normal(), x, y, z).endVertex();
		}
		return true;
	}
}
