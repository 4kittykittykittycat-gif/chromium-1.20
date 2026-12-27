package net.minecraft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** Ours. The game only has a class like this since 1.20. Our own screens are written for it, so before that this one hands their drawing to the older methods. */
public final class GuiGraphics {
	private final PoseStack pose;

	public GuiGraphics(PoseStack pose) {
		this.pose = pose;
	}

	public PoseStack pose() {
		return this.pose;
	}

	public MultiBufferSource.BufferSource bufferSource() {
		return Minecraft.getInstance().renderBuffers().bufferSource();
	}

	public void flush() {
		this.bufferSource().endBatch();
	}

	public void fill(int x0, int y0, int x1, int y1, int color) {
		GuiComponent.fill(this.pose, x0, y0, x1, y1, color);
	}

	public int drawString(Font font, String text, int x, int y, int color) {
		GuiComponent.drawString(this.pose, font, text, x, y, color);
		return x + font.width(text);
	}

	public int drawString(Font font, Component text, int x, int y, int color) {
		GuiComponent.drawString(this.pose, font, text, x, y, color);
		return x + font.width(text);
	}

	public int drawString(Font font, FormattedCharSequence text, int x, int y, int color) {
		GuiComponent.drawString(this.pose, font, text, x, y, color);
		return x + font.width(text);
	}

	public int drawString(Font font, String text, int x, int y, int color, boolean shadow) {
		return shadow ? font.drawShadow(this.pose, text, x, y, color) : font.draw(this.pose, text, x, y, color);
	}

	public void drawCenteredString(Font font, String text, int x, int y, int color) {
		GuiComponent.drawCenteredString(this.pose, font, text, x, y, color);
	}

	public void drawCenteredString(Font font, Component text, int x, int y, int color) {
		GuiComponent.drawCenteredString(this.pose, font, text, x, y, color);
	}

	public void blit(ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		GuiComponent.blit(this.pose, x, y, u, v, width, height, textureWidth, textureHeight);
	}
}
