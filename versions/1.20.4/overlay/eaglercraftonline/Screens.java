package eaglercraftonline;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Where our menu buttons go. */
public final class Screens {
	private Screens() {
	}

	public static void profile(Screen parent) {
		Minecraft.getInstance().setScreen(new NotYet("Edit Profile", parent));
	}

	public static void realms(Screen parent) {
		Minecraft.getInstance().setScreen(new NotYet("Realms", parent));
	}

	/** Placeholder while 1.20.4 is being built. Must be gone before milestone 5. */
	private static final class NotYet extends Screen {
		private final Screen parent;

		NotYet(String title, Screen parent) {
			super(Component.literal(title));
			this.parent = parent;
		}

		@Override
		protected void init() {
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> this.onClose()).bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
		}

		@Override
		public void onClose() {
			this.minecraft.setScreen(this.parent);
		}

		@Override
		public void render(GuiGraphics g, int mx, int my, float pt) {
			super.render(g, mx, my, pt);
			g.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFFFF);
			g.drawCenteredString(this.font, "Not in this test build yet.", this.width / 2, this.height / 2, 0xFFA0A0A0);
		}
	}
}
