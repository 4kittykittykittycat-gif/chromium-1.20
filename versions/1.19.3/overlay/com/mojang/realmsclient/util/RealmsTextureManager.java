package com.mojang.realmsclient.util;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.util.UUIDTypeAdapter;
import javax.annotation.Nullable;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

/** Same name and methods as the game's class, written new: Mojang's Realms are not part of this game, and theirs needs Java's image library. */
public class RealmsTextureManager {
	private static final ResourceLocation TEMPLATE_ICON = new ResourceLocation("textures/gui/presets/isles.png");

	public static void bindWorldTemplate(String id, @Nullable String image) {
		RenderSystem.setShaderTexture(0, TEMPLATE_ICON);
	}

	public static void withBoundFace(String id, Runnable draw) {
		RenderSystem.setShaderTexture(0, DefaultPlayerSkin.getDefaultSkin(UUIDTypeAdapter.fromString(id)));
		draw.run();
	}
}
