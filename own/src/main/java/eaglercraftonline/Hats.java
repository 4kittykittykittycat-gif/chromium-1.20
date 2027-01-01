package eaglercraftonline;

import com.mojang.blaze3d.platform.GlStateManager;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.renderer.entity.model.RendererModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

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
			String r = EaglercraftOnlineNet.call("__eaglercraftOnlineHat", id);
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

	public static Part on(PlayerModel<?> model) {
		Part hat = new Part(model);
		model.boxList.remove(hat);
		model.bipedHead.addChild(hat);
		return hat;
	}

	public static void show(PlayerModel<?> model, ResourceLocation skin) {
		show(model, skin, null);
	}

	/** Over a helmet it's a bit bigger. With a block or a head on the head there is no room for it. */
	public static void show(PlayerModel<?> model, ResourceLocation skin, LivingEntity who) {
		ItemStack head = who == null ? ItemStack.EMPTY : who.getItemStackFromSlot(EquipmentSlotType.HEAD);
		model.eoHat.helmet = !head.isEmpty();
		model.eoHat.worn = head.isEmpty() || head.getItem() instanceof ArmorItem ? ChromiumLook.hat(skin) : "";
	}

	public static final class Part extends RendererModel {
		private final PlayerModel<?> model;
		private final Map<String, RendererModel> made = new HashMap<>();
		private String worn = "";
		private boolean helmet;

		private Part(PlayerModel<?> model) {
			super(model);
			this.model = model;
		}

		@Override
		public void render(float scale) {
			if (worn.isEmpty() || !showModel) return;
			RendererModel hat = made.get(worn);
			if (hat == null) {
				float[][] blocks = blocks(worn);
				if (blocks.length == 0) return;
				made.put(worn, hat = make(blocks));
			}
			if (helmet) {
				GlStateManager.pushMatrix();
				GlStateManager.scalef(1.14F, 1.14F, 1.14F);
				hat.render(scale);
				GlStateManager.popMatrix();
			} else {
				hat.render(scale);
			}
		}

		private RendererModel make(float[][] blocks) {
			RendererModel hat = new RendererModel(model);
			model.boxList.remove(hat); // arrows never stick in it
			for (float[] b : blocks) {
				RendererModel block = new RendererModel(model);
				model.boxList.remove(block);
				block.setTextureSize(256, 256);
				block.setTextureOffset((int) b[0], (int) b[1]);
				block.addBox(-b[2] / 2.0F, -b[3] / 2.0F, -b[4] / 2.0F, (int) b[2], (int) b[3], (int) b[4], b[5]);
				block.setRotationPoint(b[6], b[7], b[8]);
				block.rotateAngleX = b[9];
				block.rotateAngleY = b[10];
				block.rotateAngleZ = b[11];
				hat.addChild(block);
			}
			return hat;
		}
	}
}
