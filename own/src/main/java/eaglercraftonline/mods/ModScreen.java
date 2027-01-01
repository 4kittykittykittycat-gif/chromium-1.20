package eaglercraftonline.mods;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AbstractSlider;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;

/** The settings of one mod. What is on the screen shows them right away. */
public final class ModScreen extends Screen {
	private final Screen back;
	private final Mod mod;

	ModScreen(Screen back, Mod m) {
		super(new StringTextComponent(m.name));
		this.back = back;
		this.mod = m;
	}

	@Override
	protected void init() {
		int n = this.mod.settings.size() + 1, columns = n > 5 ? 2 : 1, rows = (n + columns - 1) / columns;
		int w = columns == 2 ? 150 : 200, left = this.width / 2 - (columns == 2 ? 154 : 100), y = Math.max(34, this.height / 2 - rows * 12 - 20);
		for (int i = 0; i < n; ++i) {
			int bx = left + i % columns * (w + 8), by = y + i / columns * 24;
			if (i == 0) this.addButton(new Button(bx, by, w, 20, this.onOff(), b -> {
				this.mod.set(!this.mod.isOn());
				b.setMessage(this.onOff());
			}));
			else {
				Setting s = this.mod.settings.get(i - 1);
				if (s instanceof Setting.Amount) this.addButton(new Slider(bx, by, w, (Setting.Amount) s));
				else this.addButton(new Pick(bx, by, w, s));
			}
		}
		this.addButton(new Button(this.width / 2 - 154, this.height - 27, 150, 20, "As It Was", b -> {
			for (Setting s : this.mod.settings) s.reset();
			if (this.mod instanceof HudMod) ((HudMod) this.mod).home();
			this.init(this.mc, this.width, this.height);
		}));
		this.addButton(new Button(this.width / 2 + 4, this.height - 27, 150, 20, "Done", b -> this.onClose()));
	}

	private String onOff() {
		return this.mod.name + ": " + (this.mod.isOn() ? "On" : "Off");
	}

	@Override
	public void render(int mouseX, int mouseY, float partialTicks) {
		if (this.mc.world == null) this.renderBackground();
		else fill(0, 0, this.width, this.height, 0x60000000); // lighter, to see what changes
		this.drawCenteredString(this.font, this.title.getFormattedText(), this.width / 2, 12, 0xFFFFFF);
		this.drawCenteredString(this.font, this.mod.about, this.width / 2, 23, 0xA0A0A0);
		super.render(mouseX, mouseY, partialTicks);
	}

	@Override
	public void onClose() {
		this.mc.displayGuiScreen(this.back);
	}

	@Override
	public void removed() {
		Mods.save();
	}

	private static final class Pick extends Button {
		private final Setting s;

		private Pick(int x, int y, int w, Setting s) {
			super(x, y, w, 20, s.label(), b -> {
			});
			this.s = s;
		}

		@Override
		public void onPress() {
			this.s.next(Screen.hasShiftDown());
			this.setMessage(this.s.label());
		}

		@Override
		public void renderButton(int mouseX, int mouseY, float partialTicks) {
			super.renderButton(mouseX, mouseY, partialTicks);
			if (this.s instanceof Setting.Color) {
				fill(this.x + this.width - 17, this.y + 4, this.x + this.width - 5, this.y + 16, 0xFF000000);
				fill(this.x + this.width - 16, this.y + 5, this.x + this.width - 6, this.y + 15, 0xFF000000 | ((Setting.Color) this.s).rgb());
			}
		}
	}

	private static final class Slider extends AbstractSlider {
		private final Setting.Amount s;

		private Slider(int x, int y, int w, Setting.Amount s) {
			super(x, y, w, 20, (s.value - s.min) / (s.max - s.min));
			this.s = s;
			this.updateMessage();
		}

		@Override
		protected void updateMessage() {
			this.setMessage(this.s.label());
		}

		@Override
		protected void applyValue() {
			this.s.put(this.s.min + this.value * (this.s.max - this.s.min));
			this.value = (this.s.value - this.s.min) / (this.s.max - this.s.min);
		}
	}
}
