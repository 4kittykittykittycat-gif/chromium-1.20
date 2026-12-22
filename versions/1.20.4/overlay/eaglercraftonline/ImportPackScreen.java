package eaglercraftonline;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Waits for the player to pick a resource or data pack and puts it with the others. */
public final class ImportPackScreen extends Screen {
	private static final long MOST = 400L << 20;
	private final Screen packs;
	private final Path folder;
	private final WorldFiles.Picked file = WorldFiles.pick();

	public ImportPackScreen(Screen packs, Path folder) {
		super(Component.literal("Import Pack"));
		this.packs = packs;
		this.folder = folder;
	}

	private void bringIn(WorldFiles.Progress progress) throws IOException {
		if (this.file.size() > MOST) {
			throw new IOException("This pack is too big for the browser");
		}
		ZipReader zip = new ZipReader(this.file); // says so when it isn't a zip
		if (zip.entries.stream().noneMatch(e -> e.name().equals("pack.mcmeta"))) {
			throw new IOException(zip.entries.stream().anyMatch(e -> e.name().endsWith("/pack.mcmeta"))
				? "The pack is inside another folder in this .zip. Zip only what is in that folder" : "This .zip is not a pack: it has no pack.mcmeta");
		}
		progress.at(30);
		String name = this.file.name().replaceAll("[^A-Za-z0-9 ._()+-]", "_");
		if (!name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
			name += ".zip";
		}
		byte[] data = this.file.read(0L, (int) this.file.size());
		progress.at(60);
		Files.createDirectories(this.folder);
		Files.write(this.folder.resolve(name), data);
		progress.at(100);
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
			this.minecraft.setScreen(new WorkScreen("Importing Pack", this::bringIn, this::onClose));
		}
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.packs);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		g.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 50, 0xFFFFFF);
		g.drawCenteredString(this.font, "Pick the .zip file of a pack for 1.20.4.", this.width / 2, this.height / 2 - 25, 0xFFFFFF);
	}
}
