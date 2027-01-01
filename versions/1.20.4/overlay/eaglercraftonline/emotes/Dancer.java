package eaglercraftonline.emotes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Puts a Pose on the screen. Head and body are the model's own boxes in another place. Arms and legs are bent: every corner of the
 * model's box goes to where the limb is, cut in two at the elbow or knee. So it works for every skin and for armor just the same.
 */
public final class Dancer {
	private static final float[] M = new float[16], R = new float[36], U = new float[4], V = new float[4];
	private static final int[] AT = new int[4];
	private static final Matrix4f TURN = new Matrix4f();
	private static final Matrix3f NORMAL = new Matrix3f();
	private static final Vector3f P = new Vector3f();
	// what is being drawn right now
	private static PoseStack pose;
	private static VertexConsumer to;
	private static int light, overlay;
	private static float red, green, blue, alpha;

	private Dancer() {
	}

	/** Instead of the model's own boxes, where they would be drawn. */
	public static void draw(HumanoidModel<?> m, PoseStack p, VertexConsumer v, int lit, int over, float r, float g, float b, float a) {
		pose = p;
		to = v;
		light = lit;
		overlay = over;
		red = r;
		green = g;
		blue = b;
		alpha = a;
		Pose at = m.eoPose;
		PlayerModel<?> skin = m instanceof PlayerModel<?> s ? s : null;
		at.headMatrix(M);
		box(m.head);
		if (skin == null) box(m.hat);
		at.bodyMatrix(M);
		box(m.body);
		limbs(at, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg);
		if (skin != null) {
			// the outer layer last: you can see through parts of it
			at.headMatrix(M);
			box(m.hat);
			limbs(at, skin.rightSleeve, skin.leftSleeve, skin.rightPants, skin.leftPants);
			at.bodyMatrix(M);
			box(skin.jacket);
		}
		to = null;
	}

	/** One of the model's own boxes with everything on it, where M says. */
	private static void box(ModelPart r) {
		if (!r.visible) return;
		float px = r.x, py = r.y, pz = r.z, ax = r.xRot, ay = r.yRot, az = r.zRot;
		r.x = r.y = r.z = r.xRot = r.yRot = r.zRot = 0.0F;
		pose.pushPose();
		turn(pose);
		r.render(pose, to, light, overlay, red, green, blue, alpha);
		pose.popPose();
		r.x = px;
		r.y = py;
		r.z = pz;
		r.xRot = ax;
		r.yRot = ay;
		r.zRot = az;
	}

	private static void turn(PoseStack p) {
		p.last().pose().mul(TURN.set(M));
		p.last().normal().mul(NORMAL.set(TURN));
	}

	private static void limbs(Pose p, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg) {
		limb(p, Pose.RIGHT_ARM, rightArm);
		limb(p, Pose.LEFT_ARM, leftArm);
		limb(p, Pose.RIGHT_LEG, rightLeg);
		limb(p, Pose.LEFT_LEG, leftLeg);
	}

	private static void limb(Pose p, int k, ModelPart r) {
		if (!r.visible || r.skipDraw) return;
		ModelPart.Cube box = r.cubes.get(0);
		float cx = (box.minX + box.maxX) * 0.5F, cy = (box.minY + box.maxY) * 0.5F, cz = (box.minZ + box.maxZ) * 0.5F;
		float grow = Math.abs(box.polygons[0].vertices[0].pos.y - cy) - (box.maxY - box.minY) * 0.5F;
		p.rings(k, (box.maxX - box.minX) * 0.5F + grow, (box.maxZ - box.minZ) * 0.5F + grow, grow, cx - p.middle(k), k <= Pose.LEFT_ARM && r.y < 2.25F ? p.low : 0.0F, R);
		for (ModelPart.Polygon q : box.polygons) {
			ModelPart.Vertex[] v = q.vertices;
			if (v[0].pos.y < cy == v[3].pos.y < cy) { // the top or the bottom
				for (int i = 0; i < 4; ++i) corner(i, v[i], v[i], v[i].pos.y < cy ? 0 : 24, cx, cz);
				face();
				continue;
			}
			// a side: 0 and 3 are over each other, and so are 1 and 2. Half of it is above the joint
			for (int i = 0; i < 4; ++i) corner(i, v[i], v[i].pos.y < cy ? v[i] : v[3 - i], v[i].pos.y < cy ? 0 : 12, cx, cz);
			face();
			for (int i = 0; i < 4; ++i) corner(i, v[i], v[i].pos.y < cy ? v[3 - i] : v[i], v[i].pos.y < cy ? 12 : 24, cx, cz);
			face();
		}
	}

	/** Corner i of a face is this corner of the box, on a ring. Its picture is half way between v and other. */
	private static void corner(int i, ModelPart.Vertex v, ModelPart.Vertex other, int ring, float cx, float cz) {
		boolean left = v.pos.x > cx;
		AT[i] = ring + 3 * (v.pos.z < cz ? left ? 1 : 0 : left ? 2 : 3);
		U[i] = (v.u + other.u) * 0.5F;
		V[i] = (v.v + other.v) * 0.5F;
	}

	private static void face() {
		int p = AT[0], q = AT[1], r = AT[2], s = AT[3];
		float ax = R[r] - R[p], ay = R[r + 1] - R[p + 1], az = R[r + 2] - R[p + 2], bx = R[s] - R[q], by = R[s + 1] - R[q + 1], bz = R[s + 2] - R[q + 2];
		P.set(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx).mul(pose.last().normal());
		float l = P.lengthSquared();
		l = l < 1.0E-8F ? 0.0F : 1.0F / (float) Math.sqrt(l);
		float nx = P.x * l, ny = P.y * l, nz = P.z * l;
		for (int i = 0; i < 4; ++i) {
			P.set(R[AT[i]] * 0.0625F, R[AT[i] + 1] * 0.0625F, R[AT[i] + 2] * 0.0625F).mulPosition(pose.last().pose());
			to.vertex(P.x, P.y, P.z, red, green, blue, alpha, U[i], V[i], overlay, light, nx, ny, nz);
		}
	}

	// ---- what is on the body ----

	/** The next thing is drawn on the body, as on one that stands straight. Nothing happens when nobody dances. */
	public static void body(EntityModel<?> model, PoseStack p) {
		if (!(model instanceof HumanoidModel<?> m) || m.eoPose == null) return;
		m.eoPose.bodyMatrix(M);
		turn(p);
	}

	/** The same for the head. false: nobody dances. */
	public static boolean head(EntityModel<?> model, PoseStack p) {
		if (!(model instanceof HumanoidModel<?> m) || m.eoPose == null) return false;
		m.eoPose.headMatrix(M);
		turn(p);
		return true;
	}

	public static void hand(HumanoidModel<?> m, HumanoidArm side, PoseStack p) {
		// things are made for hands 4 wide and sit in the middle of thin ones too
		m.eoPose.limbMatrix(side == HumanoidArm.LEFT ? Pose.LEFT_ARM : Pose.RIGHT_ARM, true, side == HumanoidArm.LEFT ? 1.0F : -1.0F, M);
		turn(p);
	}

	/** On one of the model's parts, y pixels under its turning point. */
	public static void part(PlayerModel<?> m, ModelPart r, float y, PoseStack p) {
		int k = r == m.rightArm || r == m.rightSleeve ? Pose.RIGHT_ARM : r == m.leftArm || r == m.leftSleeve ? Pose.LEFT_ARM
				: r == m.rightLeg || r == m.rightPants ? Pose.RIGHT_LEG : r == m.leftLeg || r == m.leftPants ? Pose.LEFT_LEG : -1;
		if (k >= 0) m.eoPose.limbMatrix(k, y > (k <= Pose.LEFT_ARM ? 4.0F : 6.0F), m.eoPose.middle(k), M);
		else if (r == m.head || r == m.hat) m.eoPose.headMatrix(M);
		else m.eoPose.bodyMatrix(M);
		turn(p);
	}

	// ---- the way the game itself has put a model ----

	static void game(HumanoidModel<?> m, Pose p) {
		ModelPart b = m.body, h = m.head;
		p.trunk(b.xRot, b.yRot, b.zRot, b.y, h.xRot, h.yRot, h.zRot, h.y);
		game(m.rightArm, p, Pose.RIGHT_ARM);
		game(m.leftArm, p, Pose.LEFT_ARM);
		game(m.rightLeg, p, Pose.RIGHT_LEG);
		game(m.leftLeg, p, Pose.LEFT_LEG);
	}

	private static void game(ModelPart r, Pose p, int k) {
		ModelPart.Cube box = r.cubes.get(0);
		p.straight(k, r.x, r.y, r.z, r.xRot, r.yRot, r.zRot, (box.minX + box.maxX) * 0.5F, box.minY);
	}
}
