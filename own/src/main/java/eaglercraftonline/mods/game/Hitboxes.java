package eaglercraftonline.mods.game;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** The boxes you can hit, and where somebody looks. elytra: only players who fly with one. */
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
		if (!elytra) this.add(new Setting.Key("key", "On/Off Key", g -> g.keyBindHitboxes));
		this.players = elytra ? null : this.add(new Setting.Toggle("players", "Only Players", false));
	}

	public boolean wants(Entity e) {
		if (!this.isOn() || e == mc.player && mc.gameSettings.thirdPersonView == 0 || e.isInvisible()) return false;
		if (this.elytra) return e instanceof PlayerEntity && ((PlayerEntity) e).isElytraFlying();
		return e instanceof PlayerEntity || !this.players.on && e instanceof LivingEntity;
	}

	/** x, y, z: where the entity is drawn. */
	public void draw(Entity e, double x, double y, double z, float partialTicks) {
		int c = this.near.on && mc.pointedEntity == e ? 0xFF4040 : this.color.rgb();
		float r = (c >> 16 & 255) / 255.0F, g = (c >> 8 & 255) / 255.0F, b = (c & 255) / 255.0F;
		double h = e.getWidth() / 2.0;
		GlStateManager.depthMask(false);
		GlStateManager.disableTexture();
		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.disableBlend();
		GlStateManager.lineWidth((float) this.wide.value);
		WorldRenderer.drawBoundingBox(x - h, y, z - h, x + h, y + e.getHeight(), z + h, r, g, b, 1.0F);
		double ey = y + e.getEyeHeight();
		if (this.eyes.on && e instanceof LivingEntity) WorldRenderer.drawBoundingBox(x - h, ey - 0.01, z - h, x + h, ey + 0.01, z + h, 1.0F, 0.3F, 0.3F, 1.0F);
		if (this.facing.on) {
			Vec3d v = e.getLook(partialTicks);
			Tessellator t = Tessellator.getInstance();
			BufferBuilder bb = t.getBuffer();
			bb.begin(3, DefaultVertexFormats.POSITION_COLOR);
			bb.pos(x, ey, z).color(122, 190, 255, 255).endVertex();
			bb.pos(x + v.x * 2.0, ey + v.y * 2.0, z + v.z * 2.0).color(122, 190, 255, 255).endVertex();
			t.draw();
		}
		GlStateManager.lineWidth(1.0F);
		GlStateManager.enableTexture();
		GlStateManager.enableLighting();
		GlStateManager.enableCull();
		GlStateManager.disableBlend();
		GlStateManager.depthMask(true);
	}
}
