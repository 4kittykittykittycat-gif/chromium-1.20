package eaglercraftonline;

import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.renderer.entity.model.RendererModel;
import net.minecraft.util.ResourceLocation;

/** The hat that comes with the Santa cape: the same six blocks the launcher shows, on the head's hat part. */
public final class SantaHat {
	/** Where its cloth is in the skin (four times as fine as the skin), size in whole pixels, how much smaller it really is, middle, how far it leans. */
	private static final float[][] BLOCKS = {
			{ 96, 0, 10, 3, 10, -0.1F, 0.0F, -7.4F, 0.0F, 0.0F },
			{ 96, 13, 9, 3, 9, -0.1F, 0.0F, -9.7F, 0.0F, 0.0F },
			{ 132, 13, 7, 3, 7, 0.0F, 0.5F, -11.8F, 0.3F, 0.1F },
			{ 224, 0, 5, 3, 5, 0.0F, 2.0F, -13.2F, 0.7F, 0.5F },
			{ 224, 8, 5, 3, 4, -0.2F, 4.6F, -12.6F, 1.0F, 1.05F },
			{ 224, 16, 3, 3, 3, 0.0F, 6.4F, -10.2F, 1.2F, 0.3F } };

	private SantaHat() {
	}

	/** Puts the hat on the head's hat part. It only shows when show() says so. */
	public static RendererModel on(PlayerModel<?> model) {
		RendererModel santa = new RendererModel(model);
		for (float[] b : BLOCKS) {
			RendererModel block = new RendererModel(model);
			block.setTextureSize(256, 256);
			block.setTextureOffset((int) b[0], (int) b[1]);
			block.addBox(-b[2] / 2.0F, -b[3] / 2.0F, -b[4] / 2.0F, (int) b[2], (int) b[3], (int) b[4], b[5]);
			block.setRotationPoint(b[6], b[7], b[8]);
			block.rotateAngleZ = b[9];
			santa.addChild(block);
			model.boxList.remove(block); // arrows never stick in it
		}
		model.boxList.remove(santa);
		santa.showModel = false;
		model.bipedHeadwear.addChild(santa);
		return santa;
	}

	public static void show(PlayerModel<?> model, ResourceLocation skin) {
		model.eoSanta.showModel = ChromiumLook.hasHat(skin);
	}
}
