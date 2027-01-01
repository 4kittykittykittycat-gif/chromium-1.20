package net.minecraft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GuiBoxes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Ours. Our own screens are written for the class with this name in 1.20. Here it hands their drawing to the methods of 1.15, which have no PoseStack. */
public final class GuiGraphics {
	/** For what the game itself draws every frame. */
	public static final GuiGraphics SCREEN = new GuiGraphics(new PoseStack());
	/** Inside of drawManaged boxes and text are collected, and what lies on each other goes to the graphics card together. */
	private static boolean managed;
	private static float red = 1.0F, green = 1.0F, blue = 1.0F, alpha = 1.0F;
	private final PoseStack pose;

	public GuiGraphics(PoseStack pose) {
		this.pose = pose;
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
			if (!before) { // what the game draws next is used to this
				RenderSystem.enableBlend();
				RenderSystem.defaultBlendFunc();
				RenderSystem.enableAlphaTest();
				RenderSystem.enableDepthTest();
				RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
			}
		}
	}

	/** For pictures, until the next one. */
	public void setColor(float r, float g, float b, float a) {
		if (managed) this.flush();
		red = r;
		green = g;
		blue = b;
		alpha = a;
		RenderSystem.color4f(r, g, b, a);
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
		if (managed) {
			GuiBoxes.add(this.bufferSource(), this.pose.last().pose(), x0, y0, x1, y1, color);
			return;
		}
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
		if (managed) return font.drawInBatch(text, x, y, color, shadow, this.pose.last().pose(), this.bufferSource(), false, 0, 15728880);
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

	public int drawString(Font font, Component text, int x, int y, int color, boolean shadow) {
		return this.drawString(font, text.getColoredString(), x, y, color, shadow);
	}

	public void drawWordWrap(Font font, Component text, int x, int y, int width, int color) {
		for (String line : font.split(text, width)) {
			this.drawString(font, line, x, y, color, false);
			y += 9;
		}
	}

	private void picture(ResourceLocation texture) {
		if (managed) this.flush();
		Minecraft.getInstance().getTextureManager().bind(texture);
		RenderSystem.color4f(red, green, blue, alpha);
		this.begin();
	}

	public void blit(ResourceLocation texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		this.picture(texture);
		GuiComponent.blit(x, y, u, v, width, height, textureWidth, textureHeight);
		RenderSystem.popMatrix();
	}

	/** Bigger or smaller than in the picture. */
	public void blit(ResourceLocation texture, int x, int y, int width, int height, float u, float v, int uWidth, int vHeight, int textureWidth, int textureHeight) {
		this.picture(texture);
		GuiComponent.blit(x, y, width, height, u, v, uWidth, vHeight, textureWidth, textureHeight);
		RenderSystem.popMatrix();
	}

	public void blit(ResourceLocation texture, int x, int y, int u, int v, int width, int height) {
		this.blit(texture, x, y, (float) u, (float) v, width, height, 256, 256);
	}

	public void blit(int x, int y, int z, int width, int height, TextureAtlasSprite sprite) {
		this.picture(sprite.atlas().location());
		GuiComponent.blit(x, y, z, width, height, sprite);
		RenderSystem.popMatrix();
	}

	public void renderItem(ItemStack item, int x, int y) {
		if (managed) this.flush();
		this.begin();
		Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(item, x, y);
		RenderSystem.popMatrix();
	}

	public void renderItemDecorations(Font font, ItemStack item, int x, int y) {
		if (managed) this.flush();
		this.begin();
		Minecraft.getInstance().getItemRenderer().renderGuiItemDecorations(font, item, x, y);
		RenderSystem.popMatrix();
	}
}
