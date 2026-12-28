package net.minecraft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Ours. Our own screens are written for the class with this name in 1.20. Here it hands their drawing to the methods of 1.15, which have no PoseStack. */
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

	/** What a screen moved with pose() counts for these methods too. */
	private void begin() {
		RenderSystem.pushMatrix();
		RenderSystem.multMatrix(this.pose.last().pose());
	}

	public void fill(int x0, int y0, int x1, int y1, int color) {
		this.begin();
		GuiComponent.fill(x0, y0, x1, y1, color);
		RenderSystem.popMatrix();
	}

	public int drawString(Font font, String text, int x, int y, int color) {
		return this.drawString(font, text, x, y, color, true);
	}

	public int drawString(Font font, Component text, int x, int y, int color) {
		return this.drawString(font, text.getColoredString(), x, y, color, true);
	}

	public int drawString(Font font, String text, int x, int y, int color, boolean shadow) {
		this.begin();
		if (shadow) {
			font.drawShadow(text, x, y, color);
		} else {
			font.draw(text, x, y, color);
		}
		RenderSystem.popMatrix();
		return x + font.width(text);
	}

	public void drawCenteredString(Font font, String text, int x, int y, int color) {
		this.drawString(font, text, x - font.width(text) / 2, y, color, true);
	}

	public void drawCenteredString(Font font, Component text, int x, int y, int color) {
		this.drawCenteredString(font, text.getColoredString(), x, y, color);
	}

	public void blit(ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		this.begin();
		Minecraft.getInstance().getTextureManager().bind(texture);
		RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
		GuiComponent.blit(x, y, u, v, width, height, textureWidth, textureHeight);
		RenderSystem.popMatrix();
	}
}
