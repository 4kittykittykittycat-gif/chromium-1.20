package eaglercraftonline;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Waits for the player to pick the .zip of a world. */
public final class ImportWorldScreen extends Screen {
	private final Screen list;
	private final WorldFiles.Picked file = WorldFiles.pick();

	public ImportWorldScreen(Screen list) {
		super(Component.literal("Import World"));
		this.list = list;
	}

	@Override
	protected void init() {
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(this.width / 2 - 100, this.height / 2 + 30, 200, 20).build());
	}

	@Override
	public void tick() {
		if (this.file.isCancelled()) {
			this.onClose();
		} else if (this.file.isChosen()) {
			this.minecraft.setScreen(new WorkScreen("Importing World",
				progress -> WorldFiles.bringIn(this.file, this.file.name(), this.minecraft.getLevelSource().getBaseDir(), progress),
				() -> this.minecraft.setScreen(new SelectWorldScreen(new TitleScreen()))));
		}
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.list);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		g.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 50, 0xFFFFFF);
		g.drawCenteredString(this.font, "Pick the .zip file of a world.", this.width / 2, this.height / 2 - 25, 0xFFFFFF);
		g.drawCenteredString(this.font, "It can come from here or from Minecraft Java 1.20.4 and older.", this.width / 2, this.height / 2 - 10, 0xA0A0A0);
	}
}
