package net.minecraft.client.renderer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;

/** Lines like RenderType.lines(), as thick as a client mod wants them. It stands here because the parts of a RenderType are closed to others. */
public final class ThickLines extends RenderStateShard {
	private static final RenderType[] MADE = new RenderType[256];

	private ThickLines() {
		super("", null, null);
	}

	/** wide: like Minecraft's own 2.5, on a big screen they get thicker too. */
	public static RenderType of(double wide) {
		int i = Math.min(MADE.length - 1, (int) Math.round(wide * 4.0 * Math.max(1.0, Minecraft.getInstance().getWindow().getWidth() / 1920.0)));
		RenderType t = MADE[i];
		return t != null ? t : (MADE[i] = make(i / 4.0));
	}

	private static RenderType make(double wide) {
		return RenderType.create("eo_lines_" + wide, DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536,
			RenderType.CompositeState.builder()
				.setShaderState(RENDERTYPE_LINES_SHADER)
				.setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(wide == 1.0 ? 1.01 : wide))) // it takes 1 for "leave it"
				.setLayeringState(VIEW_OFFSET_Z_LAYERING)
				.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
				.setOutputState(ITEM_ENTITY_TARGET)
				.setWriteMaskState(COLOR_DEPTH_WRITE)
				.setCullState(NO_CULL)
				.createCompositeState(false));
	}
}
