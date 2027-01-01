package eaglercraftonline.voice;

import eaglercraftonline.Room;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The voice menu, on V: my microphone, the sound of everybody, and the way to everything else. */
public final class VoiceScreen extends VoiceUi {
	private Plain groups;

	public VoiceScreen(Screen back) {
		super("Voice Chat", back);
	}

	@Override
	protected void init() {
		this.panel(190, 104);
		int x = this.left + 10, y = this.top + 28;
		this.addRenderableWidget(new Tile(x, y, "Mic", Flat.MIC, () -> Room.mic == 1, b -> Room.act(Room.mic == 0 ? "mic\t1" : "mic\t0")));
		this.addRenderableWidget(new Tile(x + 58, y, "Sound", Flat.SPEAKER, () -> Room.sound, b -> Room.act(Room.sound ? "snd\t0" : "snd\t1")));
		this.addRenderableWidget(new Tile(x + 116, y, "Volumes", Flat.SLIDERS, null, b -> this.minecraft.setScreen(new VoiceVolumesScreen(this))));
		this.addRenderableWidget(new Plain(x, this.top + 75, 83, 20, "Settings", b -> this.minecraft.setScreen(new VoiceSettingsScreen(this))));
		this.groups = this.addRenderableWidget(new Plain(x + 87, this.top + 75, 83, 20, "Group", b -> this.minecraft.setScreen(new VoiceGroupScreen(this))));
	}

	@Override
	void paint(int mouseX, int mouseY) {
		this.head("Voice Chat", here());
		if (Room.group != 0) Flat.box(this.groups.getX(), this.groups.getY(), this.groups.getWidth(), 20, 0x2E7ABEFF);
	}

	/** One of the three big ones, blue while it is on. */
	private static final class Tile extends Button {
		private final int icon;
		private final BooleanSupplier on;

		/** on: null for one that only opens something. */
		private Tile(int x, int y, String name, int icon, BooleanSupplier on, Button.OnPress p) {
			super(x, y, 54, 40, Component.literal(name), p, DEFAULT_NARRATION);
			this.icon = icon;
			this.on = on;
		}

		@Override
		protected MutableComponent createNarrationMessage() {
			return this.on == null ? super.createNarrationMessage() : Component.literal(this.getMessage().getString() + ": " + (this.on.getAsBoolean() ? "On" : "Off"));
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			boolean lit = this.on != null && this.on.getAsBoolean();
			Flat.box(this.getX(), this.getY(), this.width, this.height, lit ? 0x2E7ABEFF : 0x14FFFFFF);
			if (Flat.over(this.isHovered(), this.isFocused())) Flat.box(this.getX(), this.getY(), this.width, this.height, 0x12FFFFFF);
			if (lit) Flat.fill(this.getX() + 1, this.getY() + 38, this.getX() + 53, this.getY() + 40, Flat.ON);
			Flat.icon(this.on == null || lit ? this.icon : this.icon + 1, this.getX() + 19, this.getY() + 5); // the crossed one comes right after it
			Flat.middle(this.getMessage().getString(), this.getX() + 27, this.getY() + 26, lit ? Flat.TEXT : Flat.DIM);
		}
	}
}
