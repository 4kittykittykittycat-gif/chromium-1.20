package eaglercraftonline.voice;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The microphone on the pause screen, for everybody who doesn't know the key. */
public final class VoiceButton extends Button {
	public VoiceButton(Screen back, int x, int y) {
		super(x, y, 20, 20, Component.literal("Voice Chat"), b -> Minecraft.getInstance().setScreen(new VoiceScreen(back)), DEFAULT_NARRATION);
		this.setTooltip(Tooltip.create(this.getMessage()));
	}

	@Override
	public void renderString(GuiGraphics g, net.minecraft.client.gui.Font font, int color) {
		Flat.icon(g, Flat.MIC, this.getX() + 2, this.getY() + 2, 1.0F);
	}
}
