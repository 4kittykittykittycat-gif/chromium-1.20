package eaglercraftonline;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** The hat that comes with the Santa cape: the same six blocks the launcher shows, on the head's hat part. */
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

	/** Adds the hat to the player's shape. It only shows when show() says so. */
	public static MeshDefinition on(MeshDefinition mesh) {
		PartDefinition santa = mesh.getRoot().getChild("hat").addOrReplaceChild("santa", CubeListBuilder.create(), PartPose.ZERO);
		int i = 0;
		for (float[] b : BLOCKS) {
			santa.addOrReplaceChild("block" + i++, CubeListBuilder.create().texOffs((int) b[0], (int) b[1])
					.addBox(-b[2] / 2.0F, -b[3] / 2.0F, -b[4] / 2.0F, b[2], b[3], b[4], CubeDeformation.NONE, 4.0F, 4.0F),
					PartPose.offsetAndRotation(b[5], b[6], b[7], 0.0F, 0.0F, b[8]));
		}
		return mesh;
	}

	/** Is this one of the hat's blocks? */
	public static boolean isBlock(ModelPart hat, ModelPart part) {
		try {
			return hat.getChild("santa").getAllParts().anyMatch(p -> p == part);
		} catch (java.util.NoSuchElementException e) {
			return false;
		}
	}

	public static void show(ModelPart hat, ResourceLocation skin) {
		try {
			hat.getChild("santa").visible = ChromiumLook.hasHat(skin);
		} catch (java.util.NoSuchElementException e) {
			// not a player's shape
		}
	}
}
