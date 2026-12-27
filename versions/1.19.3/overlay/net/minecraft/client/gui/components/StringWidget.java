package net.minecraft.client.gui.components;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Ours: a line of text in the middle of its box, like the class with this name since 1.19.4. */
public class StringWidget extends AbstractWidget {
	private final Font font;
	private boolean left;

	public StringWidget(int x, int y, int width, int height, Component text, Font font) {
		super(x, y, width, height, text);
		this.font = font;
		this.active = false;
	}

	public StringWidget alignLeft() {
		this.left = true;
		return this;
	}

	@Override
	public void renderButton(PoseStack pose, int mouseX, int mouseY, float partial) {
		drawString(pose, this.font, this.getMessage(), this.getX() + (this.left ? 0 : (this.getWidth() - this.font.width(this.getMessage())) / 2), this.getY() + (this.getHeight() - 9) / 2, 0xFFFFFF);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
	}
}
