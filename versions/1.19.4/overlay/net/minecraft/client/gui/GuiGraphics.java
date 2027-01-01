package net.minecraft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.GuiBoxes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Ours. The game only has a class like this since 1.20. Our own screens are written for it, so before that this one hands their drawing to the older methods. */
public final class GuiGraphics {
	private static GuiGraphics last;
	/** Inside of drawManaged boxes and text are collected, and what lies on each other goes to the graphics card together. */
	private static boolean managed;
	private static float red = 1.0F, green = 1.0F, blue = 1.0F, alpha = 1.0F;
	private final PoseStack pose;

	public GuiGraphics(PoseStack pose) {
		this.pose = pose;
	}

	/** For what is drawn every frame: the same one again. */
	public static GuiGraphics of(PoseStack pose) {
		return last != null && last.pose == pose ? last : (last = new GuiGraphics(pose));
	}

	public int guiWidth() {
		return Minecraft.getInstance().getWindow().getGuiScaledWidth();
	}

	public int guiHeight() {
		return Minecraft.getInstance().getWindow().getGuiScaledHeight();
	}

	public void drawManaged(Runnable all) {
		this.flush();
		boolean before = managed;
		managed = true;
		try {
			all.run();
		} finally {
			this.flush();
			managed = before;
		}
	}

	/** For pictures, until the next one. */
	public void setColor(float r, float g, float b, float a) {
		if (managed) this.flush();
		red = r;
		green = g;
		blue = b;
		alpha = a;
		RenderSystem.setShaderColor(r, g, b, a);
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
		if (managed) GuiBoxes.add(this.bufferSource(), this.pose.last().pose(), x0, y0, x1, y1, color);
		else GuiComponent.fill(this.pose, x0, y0, x1, y1, color);
	}

	public int drawString(Font font, String text, int x, int y, int color) {
		return this.drawString(font, text, x, y, color, true);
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
		if (managed) return font.drawInBatch(text, x, y, color, shadow, this.pose.last().pose(), this.bufferSource(), Font.DisplayMode.NORMAL, 0, 15728880);
		return shadow ? font.drawShadow(this.pose, text, x, y, color) : font.draw(this.pose, text, x, y, color);
	}

	public int drawString(Font font, Component text, int x, int y, int color, boolean shadow) {
		if (managed) return font.drawInBatch(text, x, y, color, shadow, this.pose.last().pose(), this.bufferSource(), Font.DisplayMode.NORMAL, 0, 15728880);
		return shadow ? font.drawShadow(this.pose, text, x, y, color) : font.draw(this.pose, text, x, y, color);
	}

	public int drawString(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
		if (managed) return font.drawInBatch(text, x, y, color, shadow, this.pose.last().pose(), this.bufferSource(), Font.DisplayMode.NORMAL, 0, 15728880);
		return shadow ? font.drawShadow(this.pose, text, x, y, color) : font.draw(this.pose, text, x, y, color);
	}

	public void drawWordWrap(Font font, FormattedText text, int x, int y, int width, int color) {
		for (FormattedCharSequence line : font.split(text, width)) {
			font.draw(this.pose, line, x, y, color);
			y += 9;
		}
	}

	public void drawCenteredString(Font font, String text, int x, int y, int color) {
		GuiComponent.drawCenteredString(this.pose, font, text, x, y, color);
	}

	public void drawCenteredString(Font font, Component text, int x, int y, int color) {
		GuiComponent.drawCenteredString(this.pose, font, text, x, y, color);
	}

	private void picture(ResourceLocation texture) {
		if (managed) this.flush();
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.setShaderColor(red, green, blue, alpha);
	}

	public void blit(ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		this.picture(texture);
		GuiComponent.blit(this.pose, x, y, u, v, width, height, textureWidth, textureHeight);
	}

	/** Bigger or smaller than in the picture. */
	public void blit(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int uWidth, int vHeight, int textureWidth, int textureHeight) {
		this.picture(texture);
		GuiComponent.blit(this.pose, x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight);
	}

	public void blit(ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
		this.blit(texture, x, y, (float) u, (float) v, width, height, 256, 256);
	}

	public void blit(int x, int y, int z, int width, int height, TextureAtlasSprite sprite) {
		this.picture(sprite.atlasLocation());
		GuiComponent.blit(this.pose, x, y, z, width, height, sprite);
	}

	public void renderItem(ItemStack item, int x, int y) {
		if (managed) this.flush();
		Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(this.pose, item, x, y);
	}

	public void renderItemDecorations(Font font, ItemStack item, int x, int y) {
		if (managed) this.flush();
		Minecraft.getInstance().getItemRenderer().renderGuiItemDecorations(this.pose, font, item, x, y);
	}
}
