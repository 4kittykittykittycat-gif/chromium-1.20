package eaglercraftonline.mods;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen in the look of Flat. Everything on it goes to the graphics card together, not every box for itself. */
public abstract class FlatScreen extends Screen {
	private int mouseX, mouseY;
	private float partial;
	private final Runnable all = () -> this.paint(this.mouseX, this.mouseY);

	protected FlatScreen(String title) {
		super(Component.literal(title));
	}

	protected abstract void paint(int mouseX, int mouseY);

	/** A turn of the mouse wheel: 1 up, -1 down. */
	protected abstract void wheel(double x, double y, int by);

	@Override
	public final void render(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
		Flat.g = g;
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		this.partial = partialTicks;
		g.drawManaged(this.all);
	}

	/** What is behind everything: the world, a bit darker, or the background that menus have without one. */
	protected final void behind(int dark) {
		if (this.minecraft.level != null) Flat.fill(0, 0, this.width, this.height, dark);
		else {
			this.renderDirtBackground(Flat.g);
			Flat.g.flush();
		}
	}

	/** The buttons and everything else that was added. */
	protected final void widgets() {
		for (GuiEventListener w : this.children()) if (w instanceof Renderable r) r.render(Flat.g, this.mouseX, this.mouseY, this.partial);
	}

	@Override
	public final boolean mouseScrolled(double x, double y, double dx, double by) {
		if (by != 0.0) this.wheel(x, y, by > 0.0 ? 1 : -1);
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}
}
