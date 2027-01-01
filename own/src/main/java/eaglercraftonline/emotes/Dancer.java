package eaglercraftonline.emotes;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.renderer.entity.model.RendererModel;
import net.minecraft.client.renderer.model.ModelBox;
import net.minecraft.client.renderer.model.PositionTextureVertex;
import net.minecraft.client.renderer.model.TexturedQuad;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.HandSide;

/**
 * Puts a Pose on the screen. Head and body are the model's own boxes in another place. Arms and legs are bent: every corner of the
 * model's box goes to where the limb is, cut in two at the elbow or knee. So it works for every skin and for armor just the same.
 */
public final class Dancer {
	private static final float[] M = new float[16], R = new float[36], U = new float[4], V = new float[4];
	private static final int[] AT = new int[4];

	private Dancer() {
	}

	/** Instead of the model's own boxes, where they would be drawn. */
	public static void draw(BipedModel<?> m, float scale) {
		Pose p = m.eoPose;
		PlayerModel<?> skin = m instanceof PlayerModel ? (PlayerModel<?>) m : null;
		p.headMatrix(M);
		box(m.bipedHead, scale);
		if (skin == null) box(m.bipedHeadwear, scale);
		p.bodyMatrix(M);
		box(m.bipedBody, scale);
		limbs(p, m.bipedRightArm, m.bipedLeftArm, m.bipedRightLeg, m.bipedLeftLeg, scale);
		if (skin == null) return;
		// the outer layer last: you can see through parts of it
		p.headMatrix(M);
		box(m.bipedHeadwear, scale);
		limbs(p, skin.bipedRightArmwear, skin.bipedLeftArmwear, skin.bipedRightLegwear, skin.bipedLeftLegwear, scale);
		p.bodyMatrix(M);
		box(skin.bipedBodyWear, scale);
	}

	/** One of the model's own boxes with everything on it, where M says. */
	private static void box(RendererModel r, float scale) {
		if (!r.showModel || r.isHidden) return;
		float px = r.rotationPointX, py = r.rotationPointY, pz = r.rotationPointZ, ax = r.rotateAngleX, ay = r.rotateAngleY, az = r.rotateAngleZ;
		r.rotationPointX = r.rotationPointY = r.rotationPointZ = r.rotateAngleX = r.rotateAngleY = r.rotateAngleZ = 0.0F;
		GlStateManager.pushMatrix();
		GlStateManager.multMatrix(M);
		r.render(scale);
		GlStateManager.popMatrix();
		r.rotationPointX = px;
		r.rotationPointY = py;
		r.rotationPointZ = pz;
		r.rotateAngleX = ax;
		r.rotateAngleY = ay;
		r.rotateAngleZ = az;
	}

	private static void limbs(Pose p, RendererModel rightArm, RendererModel leftArm, RendererModel rightLeg, RendererModel leftLeg, float scale) {
		if (!rightArm.showModel && !leftArm.showModel && !rightLeg.showModel && !leftLeg.showModel) return;
		Tessellator t = Tessellator.getInstance();
		BufferBuilder b = t.getBuffer();
		b.begin(7, DefaultVertexFormats.OLDMODEL_POSITION_TEX_NORMAL);
		limb(b, p, Pose.RIGHT_ARM, rightArm, scale);
		limb(b, p, Pose.LEFT_ARM, leftArm, scale);
		limb(b, p, Pose.RIGHT_LEG, rightLeg, scale);
		limb(b, p, Pose.LEFT_LEG, leftLeg, scale);
		t.draw();
	}

	private static void limb(BufferBuilder b, Pose p, int k, RendererModel r, float scale) {
		if (!r.showModel || r.isHidden) return;
		ModelBox box = r.cubeList.get(0);
		float cx = (box.posX1 + box.posX2) * 0.5F, cy = (box.posY1 + box.posY2) * 0.5F, cz = (box.posZ1 + box.posZ2) * 0.5F;
		float grow = (float) Math.abs(box.quads[0].field_78239_a[0].vector3D.y - cy) - (box.posY2 - box.posY1) * 0.5F;
		p.rings(k, (box.posX2 - box.posX1) * 0.5F + grow, (box.posZ2 - box.posZ1) * 0.5F + grow, grow, cx - p.middle(k), k <= Pose.LEFT_ARM && r.rotationPointY < 2.25F ? p.low : 0.0F, R);
		for (TexturedQuad q : box.quads) {
			PositionTextureVertex[] v = q.field_78239_a;
			if (v[0].vector3D.y < cy == v[3].vector3D.y < cy) { // the top or the bottom
				for (int i = 0; i < 4; ++i) corner(i, v[i], v[i], v[i].vector3D.y < cy ? 0 : 24, cx, cz);
				face(b, scale);
				continue;
			}
			// a side: 0 and 3 are over each other, and so are 1 and 2. Half of it is above the joint
			for (int i = 0; i < 4; ++i) corner(i, v[i], v[i].vector3D.y < cy ? v[i] : v[3 - i], v[i].vector3D.y < cy ? 0 : 12, cx, cz);
			face(b, scale);
			for (int i = 0; i < 4; ++i) corner(i, v[i], v[i].vector3D.y < cy ? v[3 - i] : v[i], v[i].vector3D.y < cy ? 12 : 24, cx, cz);
			face(b, scale);
		}
	}

	/** Corner i of a face is this corner of the box, on a ring. Its picture is half way between v and other. */
	private static void corner(int i, PositionTextureVertex v, PositionTextureVertex other, int ring, float cx, float cz) {
		boolean left = v.vector3D.x > cx;
		AT[i] = ring + 3 * (v.vector3D.z < cz ? left ? 1 : 0 : left ? 2 : 3);
		U[i] = (v.texturePositionX + other.texturePositionX) * 0.5F;
		V[i] = (v.texturePositionY + other.texturePositionY) * 0.5F;
	}

	private static void face(BufferBuilder b, float scale) {
		int p = AT[0], q = AT[1], r = AT[2], s = AT[3];
		float ax = R[r] - R[p], ay = R[r + 1] - R[p + 1], az = R[r + 2] - R[p + 2], bx = R[s] - R[q], by = R[s + 1] - R[q + 1], bz = R[s + 2] - R[q + 2];
		float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = nx * nx + ny * ny + nz * nz;
		l = l < 1.0E-8F ? 0.0F : 1.0F / (float) Math.sqrt(l);
		for (int i = 0; i < 4; ++i) b.pos(R[AT[i]] * scale, R[AT[i] + 1] * scale, R[AT[i] + 2] * scale).tex(U[i], V[i]).normal(0.0F, 0.0F, 0.0F).endVertex();
		b.putNormal(nx * l, ny * l, nz * l);
	}

	// ---- what is on the body ----

	/** The next thing is drawn on the body, as on one that stands straight. */
	public static void body(BipedModel<?> m) {
		if (m.eoPose == null) return;
		m.eoPose.bodyMatrix(M);
		GlStateManager.multMatrix(M);
	}

	public static void head(BipedModel<?> m) {
		m.eoPose.headMatrix(M);
		GlStateManager.multMatrix(M);
	}

	public static void hand(BipedModel<?> m, HandSide side) {
		// things are made for hands 4 wide and sit in the middle of thin ones too
		m.eoPose.limbMatrix(side == HandSide.LEFT ? Pose.LEFT_ARM : Pose.RIGHT_ARM, true, side == HandSide.LEFT ? 1.0F : -1.0F, M);
		GlStateManager.multMatrix(M);
	}

	/** On one of the model's parts, y pixels under its turning point. */
	public static void part(BipedModel<?> m, RendererModel r, float y) {
		PlayerModel<?> skin = m instanceof PlayerModel ? (PlayerModel<?>) m : null;
		int k = r == m.bipedRightArm || skin != null && r == skin.bipedRightArmwear ? Pose.RIGHT_ARM : r == m.bipedLeftArm || skin != null && r == skin.bipedLeftArmwear ? Pose.LEFT_ARM
				: r == m.bipedRightLeg || skin != null && r == skin.bipedRightLegwear ? Pose.RIGHT_LEG : r == m.bipedLeftLeg || skin != null && r == skin.bipedLeftLegwear ? Pose.LEFT_LEG : -1;
		if (k >= 0) m.eoPose.limbMatrix(k, y > (k <= Pose.LEFT_ARM ? 4.0F : 6.0F), m.eoPose.middle(k), M);
		else if (r == m.bipedHead || r == m.bipedHeadwear) m.eoPose.headMatrix(M);
		else m.eoPose.bodyMatrix(M);
		GlStateManager.multMatrix(M);
	}

	// ---- the way the game itself has put a model ----

	static void game(BipedModel<?> m, Pose p) {
		RendererModel b = m.bipedBody, h = m.bipedHead;
		p.trunk(b.rotateAngleX, b.rotateAngleY, b.rotateAngleZ, h.rotateAngleX, h.rotateAngleY, h.rotateAngleZ, h.rotationPointY);
		game(m.bipedRightArm, p, Pose.RIGHT_ARM);
		game(m.bipedLeftArm, p, Pose.LEFT_ARM);
		game(m.bipedRightLeg, p, Pose.RIGHT_LEG);
		game(m.bipedLeftLeg, p, Pose.LEFT_LEG);
	}

	private static void game(RendererModel r, Pose p, int k) {
		ModelBox box = r.cubeList.get(0);
		p.straight(k, r.rotationPointX, r.rotationPointY, r.rotationPointZ, r.rotateAngleX, r.rotateAngleY, r.rotateAngleZ, (box.posX1 + box.posX2) * 0.5F, box.posY1);
	}
}
