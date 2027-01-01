package net.minecraft.client.renderer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;

/** The boxes of a menu, many in one go. It stands here because the parts of a RenderType are closed to others. */
public final class GuiBoxes extends RenderStateShard {
	public static final RenderType TYPE = RenderType.create("eo_boxes", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096,
		RenderType.CompositeState.builder()
			.setShaderState(POSITION_COLOR_SHADER)
			.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
			.setDepthTestState(LEQUAL_DEPTH_TEST)
			.createCompositeState(false));

	private GuiBoxes() {
		super("", null, null);
	}

	public static void add(MultiBufferSource to, Matrix4f at, int x0, int y0, int x1, int y1, int color) {
		int l = Math.min(x0, x1), r = Math.max(x0, x1), t = Math.min(y0, y1), b = Math.max(y0, y1);
		VertexConsumer v = to.getBuffer(TYPE);
		corner(v, at, r, t, color);
		corner(v, at, l, t, color);
		corner(v, at, l, b, color);
		corner(v, at, r, b, color);
	}

	private static void corner(VertexConsumer v, Matrix4f at, int x, int y, int color) {
		v.vertex(at, x, y, 0.0F).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
	}
}
