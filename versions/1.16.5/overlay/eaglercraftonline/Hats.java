package eaglercraftonline;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * The hats from the launcher's Wardrobe: real blocks on the head. chromium-look.js has the list and puts a hat's cloth into the
 * part of the skin's picture that no skin uses; the blocks are made here. 1.16 and earlier build shapes by hand.
 */
public final class Hats {
	private static final float[][] NOTHING = {};
	private static final Map<String, float[][]> HATS = new HashMap<>();

	private Hats() {
	}

	/** Each block: where its cloth is, whole size, how much bigger it really is, middle, turn. In skin pixels, like the game's own models. */
	private static float[][] blocks(String id) {
		float[][] b = HATS.get(id);
		if (b == null) {
			b = NOTHING;
			String r = id.isEmpty() ? null : EaglercraftOnlineNet.call("__eaglercraftOnlineHat", id);
			if (r == null || r.isEmpty()) return b; // asked again next time, the launcher may still send it
			try {
				String[] lines = r.split(";");
				float[][] l = new float[lines.length][];
				for (int i = 0; i < l.length; ++i) {
					String[] p = lines[i].split(" ");
					l[i] = new float[12];
					for (int j = 0; j < 12; ++j) l[i][j] = Float.parseFloat(p[j]);
				}
				b = l;
			} catch (RuntimeException e) {
				// a hat this version can't read
			}
			HATS.put(id, b);
		}
		return b;
	}

	/** How far the hat goes above the head, in blocks. */
	public static float over(ResourceLocation skin) {
		float top = 8.0F;
		for (float[] b : blocks(ChromiumLook.hat(skin))) top = Math.max(top, -b[7] + b[3] / 2.0F + b[5]);
		return (top - 8.0F) / 16.0F;
	}

	/** How much higher the name has to float so that the hat doesn't go through it. */
	public static float lift(ResourceLocation skin) {
		return Math.max(0.0F, over(skin) * 0.9375F - 0.11F);
	}

	/** Gives a player's shape a place for hats. */
	public static Hat on(ModelPart head) {
		Hat hat = new Hat();
		head.addChild(hat);
		return hat;
	}

	public static void show(PlayerModel<?> model, ResourceLocation skin) {
		model.eoHat.wear(ChromiumLook.hat(skin), false);
	}

	/** Over a helmet it's a bit bigger. With a block or a head on the head there is no room for it. */
	public static void show(PlayerModel<?> model, ResourceLocation skin, LivingEntity who) {
		ItemStack head = who.getItemBySlot(EquipmentSlot.HEAD);
		model.eoHat.wear(head.isEmpty() || head.getItem() instanceof ArmorItem ? ChromiumLook.hat(skin) : "", !head.isEmpty());
	}

	public static final class Hat extends ModelPart {
		private final Map<String, ModelPart> made = new HashMap<>();
		private ModelPart now;
		private float size = 1.0F;

		private Hat() {
			super(256, 256, 0, 0);
			visible = false;
		}

		private void wear(String id, boolean helmet) {
			visible = !id.isEmpty();
			if (!visible) return;
			size = helmet ? 1.14F : 1.0F;
			now = made.get(id);
			if (now == null) {
				float[][] blocks = blocks(id);
				if (blocks.length == 0) {
					visible = false;
					return;
				}
				made.put(id, now = make(blocks));
			}
		}

		@Override
		public void render(PoseStack pose, VertexConsumer to, int light, int overlay, float r, float g, float b, float a) {
			if (!visible || now == null) return;
			pose.pushPose();
			pose.scale(size, size, size);
			now.render(pose, to, light, overlay, r, g, b, a);
			pose.popPose();
		}

		private static ModelPart make(float[][] blocks) {
			ModelPart all = new ModelPart(256, 256, 0, 0);
			for (float[] b : blocks) {
				ModelPart block = new ModelPart(256, 256, (int) b[0], (int) b[1]);
				block.addBox(-b[2] / 2.0F, -b[3] / 2.0F, -b[4] / 2.0F, b[2], b[3], b[4], b[5]);
				block.setPos(b[6], b[7], b[8]);
				block.xRot = b[9];
				block.yRot = b[10];
				block.zRot = b[11];
				all.addChild(block);
			}
			return all;
		}
	}
}
