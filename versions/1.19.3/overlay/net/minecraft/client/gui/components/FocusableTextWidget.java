package net.minecraft.client.gui.components;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** 1.20.2 and later have a class with this name. Here it is centered text that wraps. */
public class FocusableTextWidget extends AbstractWidget {
	private final MultiLineLabel lines;

	public FocusableTextWidget(int maxWidth, Component text, Font font) {
		super(0, 0, 0, 0, text);
		this.lines = MultiLineLabel.create(font, text, maxWidth);
		this.width = Math.min(maxWidth, font.split(text, maxWidth).stream().mapToInt(font::width).max().orElse(0));
		this.height = this.lines.getLineCount() * 9;
		this.active = false;
	}

	@Override
	public void renderButton(PoseStack pose, int mouseX, int mouseY, float partial) {
		this.lines.renderCentered(pose, this.getX() + this.getWidth() / 2, this.getY(), 9, 0xFFFFFF);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
	}
}
