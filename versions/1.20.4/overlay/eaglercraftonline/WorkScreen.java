package eaglercraftonline;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Something that takes a while, with a bar. Closes itself when it is done, or says what went wrong. */
public final class WorkScreen extends Screen {
	public interface Job {
		void run(WorldFiles.Progress progress) throws Exception;
	}

	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("Worlds");
	private final Job job;
	private final Runnable after;
	private boolean started;
	private volatile int percent;
	private volatile String problem;
	private volatile boolean done;

	public WorkScreen(String title, Job job, Runnable after) {
		super(Component.literal(title));
		this.job = job;
		this.after = after;
	}

	@Override
	protected void init() {
		Button back = this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> this.onClose()).bounds(this.width / 2 - 100, this.height / 2 + 30, 200, 20).build());
		back.visible = this.problem != null;
		if (!this.started) {
			this.started = true;
			new Thread(() -> {
				try {
					this.job.run(p -> this.percent = p);
					this.done = true;
				} catch (Exception e) {
					LOGGER.error("{} failed", this.title.getString(), e);
					this.problem = e.getMessage() == null ? e.toString() : e.getMessage();
					this.minecraft.execute(this::rebuildWidgets);
				}
			}, "Worlds").start();
		}
	}

	@Override
	public void tick() {
		if (this.done) {
			this.onClose();
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return this.problem != null;
	}

	@Override
	public void onClose() {
		this.after.run();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		g.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 50, 0xFFFFFF);
		if (this.problem != null) {
			g.drawCenteredString(this.font, "That didn't work.", this.width / 2, this.height / 2 - 25, 0xFF5555);
			g.drawCenteredString(this.font, this.font.plainSubstrByWidth(this.problem, this.width - 20), this.width / 2, this.height / 2 - 10, 0xA0A0A0);
			return;
		}
		g.drawCenteredString(this.font, this.percent + "%", this.width / 2, this.height / 2 - 25, 0xA0A0A0);
		int x = this.width / 2 - 100, y = this.height / 2 - 8;
		g.fill(x, y, x + 200, y + 4, 0xFF404040);
		g.fill(x, y, x + this.percent * 2, y + 4, 0xFF55AA55);
	}
}
