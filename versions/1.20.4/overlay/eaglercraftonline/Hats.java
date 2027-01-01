package eaglercraftonline;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * The hats from the launcher's Wardrobe: real blocks on the head. chromium-look.js has the list and puts a hat's cloth into the
 * part of the skin's picture that no skin uses; the blocks are made here.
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

	/** Gives a player's shape a place for hats. Empty at first, so arrows never stick in it. */
	public static Hat on(ModelPart head) {
		Hat hat = new Hat();
		head.eoAdd("chromium_hat", hat.part);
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

	public static final class Hat {
		private final Map<String, ModelPart> made = new HashMap<>();
		private final ModelPart part = new ModelPart(List.of(), made);
		private String worn = "";

		private Hat() {
			part.visible = false;
		}

		private void wear(String id, boolean helmet) {
			part.visible = !id.isEmpty();
			if (!part.visible) return;
			part.xScale = part.yScale = part.zScale = helmet ? 1.14F : 1.0F;
			ModelPart now = made.get(id);
			if (now == null) {
				float[][] blocks = blocks(id);
				if (blocks.length == 0) {
					part.visible = false;
					return;
				}
				made.put(id, now = make(blocks));
				now.visible = false;
			}
			if (!id.equals(worn) || !now.visible) {
				for (ModelPart p : made.values()) p.visible = false;
				now.visible = true;
				worn = id;
			}
		}

		private static ModelPart make(float[][] blocks) {
			MeshDefinition mesh = new MeshDefinition();
			int i = 0;
			for (float[] b : blocks) {
				mesh.getRoot().addOrReplaceChild("block" + i++, CubeListBuilder.create().texOffs((int) b[0], (int) b[1])
						.addBox(-b[2] / 2.0F, -b[3] / 2.0F, -b[4] / 2.0F, b[2], b[3], b[4], new CubeDeformation(b[5]), 4.0F, 4.0F),
						PartPose.offsetAndRotation(b[6], b[7], b[8], b[9], b[10], b[11]));
			}
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}
	}
}
