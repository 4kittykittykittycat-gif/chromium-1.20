package eaglercraftonline.mods;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;

/** Everything on the screen can be dragged to where it should be. It sticks to the edges and the middle. */
public final class HudScreen extends Screen {
	private final Screen back;
	private HudMod held;
	private double atX, atY;
	private boolean lineX, lineY;

	HudScreen(Screen back) {
		super(new StringTextComponent("Move Things Around"));
		this.back = back;
	}

	@Override
	protected void init() {
		this.addButton(new Button(this.width / 2 - 102, this.height / 2 - 10, 100, 20, "As It Was", b -> {
			for (Mod m : Mods.ALL) if (m instanceof HudMod) ((HudMod) m).home();
		}));
		this.addButton(new Button(this.width / 2 + 2, this.height / 2 - 10, 100, 20, "Done", b -> this.onClose()));
	}

	private HudMod under(double x, double y) {
		for (int i = Mods.ALL.size() - 1; i >= 0; --i) {
			Mod m = Mods.ALL.get(i);
			if (!(m instanceof HudMod) || !m.isOn()) continue;
			int[] b = ((HudMod) m).box(this.width, this.height, true);
			if (x >= b[0] - 3 && x < b[0] + b[2] + 3 && y >= b[1] - 3 && y < b[1] + b[3] + 3) return (HudMod) m;
		}
		return null;
	}

	@Override
	public void render(int mouseX, int mouseY, float partialTicks) {
		if (this.mc.world == null) this.renderBackground();
		else fill(0, 0, this.width, this.height, 0x60000000);
		if (this.held != null && this.lineX) fill(this.width / 2, 0, this.width / 2 + 1, this.height, 0x80FFFFFF);
		if (this.held != null && this.lineY) fill(0, this.height / 2, this.width, this.height / 2 + 1, 0x80FFFFFF);
		HudMod over = this.held != null ? this.held : this.under(mouseX, mouseY);
		boolean any = false;
		for (Mod m : Mods.ALL) {
			if (!(m instanceof HudMod) || !m.isOn()) continue;
			any = true;
			int[] b = ((HudMod) m).box(this.width, this.height, true);
			fill(b[0] - 2, b[1] - 2, b[0] + b[2] + 2, b[1] + b[3] + 2, m == over ? 0x80FFFFFF : 0x40FFFFFF);
			((HudMod) m).render(this.width, this.height, true);
		}
		if (this.held != null) return;
		this.drawCenteredString(this.font, any ? "Drag things where you want them" : "Turn on something first", this.width / 2, this.height / 2 - 24, 0xFFFFFF);
		super.render(mouseX, mouseY, partialTicks);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (super.mouseClicked(x, y, button)) return true;
		this.held = button == 0 ? this.under(x, y) : null;
		if (this.held != null) {
			int[] b = this.held.box(this.width, this.height, true);
			this.atX = x - b[0];
			this.atY = y - b[1];
			this.lineX = this.lineY = false;
		}
		return this.held != null;
	}

	/** Moves it, and lets it stick when it is within 4 of an edge or the middle. */
	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		if (this.held == null) return super.mouseDragged(x, y, button, dx, dy);
		int[] b = this.held.box(this.width, this.height, true);
		double roomX = Math.max(1, this.width - 4 - b[2]), roomY = Math.max(1, this.height - 4 - b[3]);
		double fx = (x - this.atX - 2) / roomX, fy = (y - this.atY - 2) / roomY;
		this.lineX = Math.abs(fx - 0.5) * roomX < 4;
		this.lineY = Math.abs(fy - 0.5) * roomY < 4;
		this.held.x = this.lineX ? 0.5 : fx * roomX < 4 ? 0.0 : (1.0 - fx) * roomX < 4 ? 1.0 : fx;
		this.held.y = this.lineY ? 0.5 : fy * roomY < 4 ? 0.0 : (1.0 - fy) * roomY < 4 ? 1.0 : fy;
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		if (this.held == null) return super.mouseReleased(x, y, button);
		this.held = null;
		return true;
	}

	@Override
	public void onClose() {
		this.mc.displayGuiScreen(this.back);
	}

	@Override
	public void removed() {
		Mods.save();
	}
}
