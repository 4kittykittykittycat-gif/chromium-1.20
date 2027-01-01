package eaglercraftonline.voice;

import eaglercraftonline.Room;
import eaglercraftonline.mods.Flat;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;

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
		this.addButton(new Tile(x, y, "Mic", VoiceIcons.MIC, () -> Room.mic == 1, b -> Room.act(Room.mic == 0 ? "mic\t1" : "mic\t0")));
		this.addButton(new Tile(x + 58, y, "Sound", VoiceIcons.SPEAKER, () -> Room.sound, b -> Room.act(Room.sound ? "snd\t0" : "snd\t1")));
		this.addButton(new Tile(x + 116, y, "Volumes", VoiceIcons.SLIDERS, null, b -> this.mc.displayGuiScreen(new VoiceVolumesScreen(this))));
		this.addButton(new Plain(x, this.top + 75, 83, 20, "Settings", b -> this.mc.displayGuiScreen(new VoiceSettingsScreen(this))));
		this.groups = this.addButton(new Plain(x + 87, this.top + 75, 83, 20, "Group", b -> this.mc.displayGuiScreen(new VoiceGroupScreen(this))));
	}

	@Override
	void paint(int mouseX, int mouseY) {
		this.head("Voice Chat", here());
		if (Room.group != 0) Flat.box(this.groups.x, this.groups.y, this.groups.getWidth(), 20, 0x2E7ABEFF);
	}

	/** One of the three big ones, blue while it is on. */
	private static final class Tile extends Button {
		private final int icon;
		private final BooleanSupplier on;

		/** on: null for one that only opens something. */
		private Tile(int x, int y, String name, int icon, BooleanSupplier on, Button.IPressable p) {
			super(x, y, 54, 40, name, p);
			this.icon = icon;
			this.on = on;
		}

		@Override
		protected String getNarrationMessage() {
			return this.on == null ? super.getNarrationMessage() : this.getMessage() + ": " + (this.on.getAsBoolean() ? "On" : "Off");
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			boolean lit = this.on != null && this.on.getAsBoolean();
			glass(this.x, this.y, this.width, this.height, lit ? 0x2E7ABEFF : 0x14FFFFFF);
			if (this.isHovered()) glass(this.x, this.y, this.width, this.height, 0x12FFFFFF);
			if (lit) AbstractGui.fill(this.x + 1, this.y + 38, this.x + 53, this.y + 40, Flat.ON);
			VoiceIcons.draw(this.on == null || lit ? this.icon : this.icon + 1, this.x + 19, this.y + 5); // the crossed one comes right after it
			Flat.middle(this.getMessage(), this.x + 27, this.y + 26, lit ? Flat.TEXT : Flat.DIM);
		}
	}
}
