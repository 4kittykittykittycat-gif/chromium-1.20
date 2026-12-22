package eaglercraftonline;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineLabel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The world's own thread crashed. The game itself is fine, so the player goes back to the menu and can open a world again. */
public final class WorldCrashedScreen extends Screen {
	private final String report;
	private MultiLineLabel text = MultiLineLabel.EMPTY;

	public WorldCrashedScreen(String report) {
		super(Component.literal("The world stopped"));
		String kept = EaglercraftOnlineNet.call("__eaglerPersistCrashReport", report);
		this.report = kept == null ? report : kept;
	}

	/** The error itself, without everything around it. */
	private String shortly() {
		String cause = null;
		for (String line : this.report.split("\n")) {
			String s = line.strip();
			if (s.startsWith("Description:")) {
				cause = s.substring(12).strip();
			} else if (cause != null && !s.isEmpty()) {
				return cause + "\n" + s;
			}
		}
		return cause == null ? "" : cause;
	}

	@Override
	protected void init() {
		this.text = MultiLineLabel.create(this.font, Component.literal(this.shortly()
			+ "\n\nThe world is kept as it was at the last save, at most 45 seconds ago. Your other worlds are fine."), this.width - 40);
		this.addRenderableWidget(Button.builder(Component.literal("Copy bug report"), b -> {
			EaglercraftOnlineNet.call("__eaglercraftOnlineCopy", this.report);
			b.setMessage(Component.literal("Copied"));
		}).bounds(this.width / 2 - 154, this.height - 40, 150, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_TO_TITLE, b -> this.onClose()).bounds(this.width / 2 + 4, this.height - 40, 150, 20).build());
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(new TitleScreen());
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		g.drawCenteredString(this.font, this.title, this.width / 2, 30, 0xFFFFFF);
		this.text.renderCentered(g, this.width / 2, 60);
	}
}
