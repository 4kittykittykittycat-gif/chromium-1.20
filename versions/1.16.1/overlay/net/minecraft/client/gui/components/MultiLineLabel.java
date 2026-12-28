package net.minecraft.client.gui.components;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;

/** Ours. A text over several lines, for our own screens. The game has a class with this name since 1.16.2. */
public final class MultiLineLabel {
	public static final MultiLineLabel EMPTY = new MultiLineLabel(null, List.of());

	private final Font font;
	private final List<FormattedText> lines;

	private MultiLineLabel(Font font, List<FormattedText> lines) {
		this.font = font;
		this.lines = lines;
	}

	public static MultiLineLabel create(Font font, FormattedText text, int width) {
		return new MultiLineLabel(font, font.split(text, width));
	}

	public int renderCentered(PoseStack pose, int x, int y) {
		return this.renderCentered(pose, x, y, 9, 0xFFFFFF);
	}

	/** Returns where the next line would be. */
	public int renderCentered(PoseStack pose, int x, int y, int step, int color) {
		for (FormattedText line : this.lines) {
			this.font.drawShadow(pose, line, x - this.font.width(line) / 2, y, color);
			y += step;
		}
		return y;
	}

	public int getLineCount() {
		return this.lines.size();
	}
}
