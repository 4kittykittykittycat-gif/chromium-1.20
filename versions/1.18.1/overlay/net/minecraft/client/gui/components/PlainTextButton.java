package net.minecraft.client.gui.components;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/** Ours: a button that is only its text, like the class with this name since 1.18.2. */
public class PlainTextButton extends Button {
	private final Font font;

	public PlainTextButton(int x, int y, int width, int height, Component text, Button.OnPress press, Font font) {
		super(x, y, width, height, text, press);
		this.font = font;
	}

	@Override
	public void renderButton(PoseStack pose, int mouseX, int mouseY, float partial) {
		Component text = this.isHoveredOrFocused() ? this.getMessage().copy().withStyle(ChatFormatting.UNDERLINE) : this.getMessage();
		drawString(pose, this.font, text, this.x, this.y, 0xFFFFFF);
	}
}
