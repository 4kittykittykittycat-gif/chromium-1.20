package eaglercraftonline.voice;

import eaglercraftonline.Room;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

/** How loud everybody is for me: one slider per player, up to four times as loud, and a button that silences him. */
public final class VoiceVolumesScreen extends VoiceUi {
	private String shows = "";

	VoiceVolumesScreen(Screen back) {
		super("Volumes", back);
	}

	@Override
	protected void init() {
		this.panel(250, 56 + 26 * Math.max(3, Math.min(8, (this.height - 44 - 56) / 26)));
		this.fill();
	}

	/** Who is here, without what changes all the time. */
	private static String who() {
		StringBuilder b = new StringBuilder();
		for (Room.Person p : Room.people) b.append(p.mc).append(' ');
		return b.toString();
	}

	private void fill() {
		this.clear();
		this.shows = who();
		int w = this.wide - 24;
		this.row(new Volume(this.left + 10, w - 24, null), new Silence(this.left + this.wide - 34, null));
		for (Room.Person p : Room.people) this.row(new Volume(this.left + 10, w - 24, p.mc), new Silence(this.left + this.wide - 34, p.mc));
		this.list(this.top + 28, this.top + this.tall - 28, 26);
		this.addRenderableWidget(new Plain(this.left + this.wide - 72, this.top + this.tall - 25, 60, 18, "Done", b -> this.onClose()));
	}

	@Override
	public void tick() {
		if (!this.isDragging() && !this.shows.equals(who())) this.fill();
	}

	@Override
	void paint() {
		this.head("Volumes", here());
		if (Room.people.isEmpty()) Flat.text(Flat.fit("Nobody else is here on Chromium.", this.wide - 90), this.left + 12, this.top + this.tall - 20, Flat.FAINT);
	}

	/** A head, a name and a line to drag on. 100 % is as loud as he really is. */
	private final class Volume extends Slide {
		/** In small letters, null: everybody. */
		private final String mc;
		private final String name;
		private final PlayerInfo info;

		private Volume(int x, int w, String mc) {
			super(x, 0, w, 26, "", 0.0, mc == null ? 200.0 : 400.0, 5.0, 0.0);
			this.mc = mc;
			this.info = mc == null ? null : VoiceVolumesScreen.this.info(mc);
			this.name = mc == null ? "Everyone" : this.info == null ? mc : this.info.getProfile().getName();
			this.setMessage(Component.literal(this.name));
			Room.Person p = mc == null ? null : Room.person(mc);
			this.value = mc == null ? Math.round(VoiceSettingsScreen.number("vol", 1.0) * 100.0) : p == null ? 100.0 : p.volume;
		}

		@Override
		int from() {
			return this.getX() + 23;
		}

		@Override
		int to() {
			return this.getX() + this.width - 6;
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) { // not on the name: a finger that scrolls shouldn't change anything
			return x >= this.from() - 4 && y >= this.getY() + 11 && super.mouseClicked(x, y, button);
		}

		@Override
		void set(double v) {
			super.set(Math.abs(v - 100.0) < 8.0 && Math.abs(v - this.value) > this.step ? 100.0 : v);
		}

		@Override
		void put() {
			if (this.mc == null) Room.act("set\tvol\t" + this.value / 100.0);
			else Room.act("vol\t" + this.mc + "\t" + (int) this.value);
		}

		@Override
		String label() {
			return (int) this.value + " %";
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			Room.Person p = this.mc == null ? null : Room.person(this.mc);
			boolean muted = this.mc == null ? !Room.sound : p == null || p.muted;
			if (p != null && p.talks && !muted) Flat.fill(this.getX() - 6, this.getY() + 4, this.getX() - 4, this.getY() + 20, Flat.ON); // that is the one who is so loud
			if (this.mc == null) Flat.icon(Flat.SLIDERS, this.getX(), this.getY() + 4);
			else Flat.face(this.info, this.getX(), this.getY() + 4, !muted);
			String v = this.label();
			Component sign = this.mc == null ? Component.empty() : Room.sign(this.mc);
			String n = Flat.fit(this.name, this.to() - this.from() - Flat.wide(v) - Flat.wide(sign) - 4);
			Flat.text(sign, this.from() + Flat.wide(n), this.getY() + 4, Flat.WHITE);
			Flat.text(n, this.from(), this.getY() + 4, muted ? Flat.FAINT : Flat.over(this.isHovered(), this.isFocused()) ? Flat.WHITE : Flat.TEXT);
			Flat.right(v, this.to(), this.getY() + 4, muted ? Flat.FAINT : Flat.DIM);
			this.line(this.getY() + 17, muted ? 0xFF5B6270 : Flat.ON);
			int at = this.at(100.0);
			if (this.value < 97.0 || this.value > 103.0) Flat.fill(at, this.getY() + 16, at + 1, this.getY() + 20, 0x80FFFFFF);
		}
	}

	/** Silences one of them, or everybody. */
	private static final class Silence extends Button {
		private final String mc;

		private Silence(int x, String mc) {
			super(x, 0, 20, 22, Component.literal("Mute"), b -> {
				if (mc == null) Room.act(Room.sound ? "snd\t0" : "snd\t1");
				else Room.act("mute\t" + mc + (muted(mc) ? "\t0" : "\t1"));
			}, DEFAULT_NARRATION);
			this.mc = mc;
		}

		private static boolean muted(String mc) {
			Room.Person p = Room.person(mc);
			return p != null && p.muted;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			if (Flat.over(this.isHovered(), this.isFocused())) Flat.box(this.getX(), this.getY() + 2, 20, 20, Flat.LIGHT);
			Flat.icon((this.mc == null ? Room.sound : !muted(this.mc)) ? Flat.SPEAKER : Flat.SOUND_OFF, this.getX() + 2, this.getY() + 4);
		}
	}
}
