package net.minecraft.client.resources;

import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/** 1.20.2 and later have a class with this name. Our menus use it, so 1.20.1 gets a plain one of our own. */
public record PlayerSkin(
	ResourceLocation texture, @Nullable String textureUrl, @Nullable ResourceLocation capeTexture, @Nullable ResourceLocation elytraTexture, PlayerSkin.Model model, boolean secure
) {
	public enum Model {
		SLIM("slim"),
		WIDE("default");

		private final String id;

		Model(String id) {
			this.id = id;
		}

		public String id() {
			return this.id;
		}
	}
}
