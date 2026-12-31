package eaglercraftonline;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;

/** The hat that comes with the Santa cape: the same six blocks the launcher shows, on the head's hat part. 1.16 and earlier build shapes by hand. */
public final class SantaHat {
	/** Where its cloth is in the skin (four times as fine as the skin), size, middle, how far it leans. */
	private static final float[][] BLOCKS = {
			{ 96, 0, 9.8F, 2.4F, 9.8F, 0.0F, -7.4F, 0.0F, 0.0F },
			{ 96, 13, 8.8F, 2.6F, 8.8F, 0.0F, -9.7F, 0.0F, 0.0F },
			{ 132, 13, 7.0F, 2.6F, 7.0F, 0.5F, -11.8F, 0.3F, 0.1F },
			{ 224, 0, 5.0F, 2.6F, 5.0F, 2.0F, -13.2F, 0.7F, 0.5F },
			{ 224, 8, 4.6F, 2.6F, 3.6F, 4.6F, -12.6F, 1.0F, 1.05F },
			{ 224, 16, 3.0F, 3.0F, 3.0F, 6.4F, -10.2F, 1.2F, 0.3F } };

	private SantaHat() {
	}

	/** Puts the hat on the head's hat part. It only shows when show() says so. */
	public static ModelPart on(ModelPart hat) {
		ModelPart santa = new ModelPart(256, 256, 0, 0);
		for (float[] b : BLOCKS) {
			ModelPart block = new ModelPart(256, 256, (int) b[0], (int) b[1]);
			block.addBox(-b[2] / 2.0F, -b[3] / 2.0F, -b[4] / 2.0F, b[2], b[3], b[4]);
			block.setPos(b[5], b[6], b[7]);
			block.zRot = b[8];
			santa.addChild(block);
		}
		santa.visible = false;
		hat.addChild(santa);
		return santa;
	}

	public static void show(PlayerModel<?> model, ResourceLocation skin) {
		model.eoSanta.visible = ChromiumLook.hasHat(skin);
	}
}
