package eaglercraftonline.voice;

import eaglercraftonline.Room;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.multiplayer.PlayerInfo;

/** Groups: the players make them, everybody here sees them, and who is in one hears the others of it everywhere. */
public final class VoiceGroupScreen extends VoiceUi {
	/** The group whose password somebody is writing, or null. */
	private Room.Group asked;
	private boolean making;
	private Field name, password;
	private String shows = "";

	VoiceGroupScreen(Screen back) {
		super("Group", back);
	}

	@Override
	protected void init() {
		this.panel(230, 180);
		this.fill();
	}

	/** What the list shows: with something else it has to be made again. */
	private static String now() {
		StringBuilder b = new StringBuilder().append(Room.on).append(Room.group);
		if (Room.group != 0) for (Room.Person p : Room.mates()) b.append(' ').append(p.mc);
		else for (Room.Group g : Room.groups) b.append(' ').append(g.id).append(g.locked).append(g.name).append(g.size);
		return b.toString();
	}

	private void fill() {
		String n = this.name == null ? "" : this.name.getValue(), w0 = this.password == null ? "" : this.password.getValue();
		this.clear();
		this.name = this.password = null;
		this.shows = now();
		int x = this.left + 12, w = this.wide - 24, half = (w - 4) / 2, end = this.top + this.tall - 28;
		if (Room.group != 0) {
			this.making = false;
			this.asked = null;
			this.row(new Mate(x, w, null));
			for (Room.Person p : Room.mates()) this.row(new Mate(x, w, p.mc));
			this.list(this.top + 28, end - 20, 20);
			this.addRenderableWidget(new Line(x, end - 18, w, "Players near me hear me too") {
				@Override
				String value() {
					return Room.near ? "1" : "0";
				}

				@Override
				void next(boolean back) {
					Room.act(Room.near ? "set\tnear\t0" : "set\tnear\t1");
				}
			});
			this.addRenderableWidget(new Plain(x, end + 4, half, 20, "Leave Group", b -> Room.act("leave")));
		} else if (this.making || this.asked != null) {
			int y = this.top + 30;
			if (this.making) {
				this.name = this.addRenderableWidget(new Field(this.font, x, y, w, "Name of the group", 24, n));
				y += 25;
			} else y += 14;
			this.password = this.addRenderableWidget(new Field(this.font, x, y, w, this.making ? "Password, if you want one" : "Password", 32, w0));
			this.focus(this.making ? this.name : this.password);
			this.addRenderableWidget(new Plain(x, end + 4, half, 20, this.making ? "Create" : "Join", b -> this.go())).strong = true;
			this.addRenderableWidget(new Plain(x + half + 4, end + 4, half, 20, "Cancel", b -> this.onClose()));
			return;
		} else {
			for (Room.Group g : Room.groups) this.row(new Entry(x, w, g));
			this.list(this.top + 28, end, 22);
			if (Room.on) this.addRenderableWidget(new Plain(x, end + 4, half, 20, "New Group", b -> {
				this.making = true;
				this.fill();
			}));
		}
		this.addRenderableWidget(new Plain(x + half + 4, end + 4, half, 20, "Done", b -> this.onClose()));
	}

	/** Makes the group, or goes into it. It is done when the relay says so: then Room.group is its number. */
	private void go() {
		if (this.making) Room.act("new\t" + this.name.getValue().trim() + "\t" + this.password.getValue());
		else if (!this.password.getValue().isEmpty()) Room.act("join\t" + this.asked.id + "\t" + this.password.getValue());
	}

	@Override
	public void onClose() {
		if (this.name == null && this.password == null) {
			super.onClose();
			return;
		}
		Room.note = "";
		this.making = false; // one step back
		this.asked = null;
		this.fill();
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (this.password == null || key != 257 && key != 335 || this.getFocused() instanceof Button) return super.keyPressed(key, scan, mods);
		this.go();
		return true;
	}

	@Override
	public void tick() {
		if (this.password != null ? Room.group != 0 : !this.shows.equals(now())) this.fill();
	}

	@Override
	void paint(int mouseX, int mouseY) {
		int x = this.left + 12, w = this.wide - 24;
		if (Room.group != 0) {
			Room.Group g = Room.group(Room.group);
			this.head(g == null ? "Group" : g.name, Room.mates().size() + 1 + " in it");
		} else if (this.making) {
			this.head("New Group", "");
			Flat.lines("Everybody here can see the group. With a password only your friends can join.", x, this.top + 86, w, Flat.DIM);
		} else if (this.asked != null) {
			this.head(this.asked.name, "");
			Flat.text("This group has a password.", x, this.top + 30, Flat.DIM);
		} else {
			this.head("Groups", here());
			if (Room.groups.isEmpty()) {
				int y = this.top + this.tall / 2 - 18;
				Flat.middle("No groups here yet.", this.width / 2, y, Flat.TEXT);
				Flat.middle("In a group you hear each other,", this.width / 2, y + 14, Flat.DIM);
				Flat.middle("no matter how far away you are.", this.width / 2, y + 24, Flat.DIM);
			}
		}
	}

	private static String players(int n) {
		return n == 1 ? "1 player" : n + " players";
	}

	/** A group somebody can join. */
	private final class Entry extends Button {
		private final Room.Group g;

		private Entry(int x, int w, Room.Group g) {
			super(x, 0, w, 20, Component.literal(g.name), b -> {
				if (!g.locked) {
					Room.act("join\t" + g.id + "\t");
					return;
				}
				VoiceGroupScreen.this.asked = g;
				VoiceGroupScreen.this.fill();
			}, DEFAULT_NARRATION);
			this.g = g;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			boolean over = Flat.over(this.isHovered(), this.isFocused());
			String more = over ? "Join" : players(this.g.size);
			Flat.box(this.getX(), this.getY(), this.width, this.height, over ? Flat.LIGHTER : 0x12FFFFFF);
			int room = this.width - Flat.wide(more) - 24 - (this.g.locked ? 12 : 0);
			String s = Flat.fit(this.g.name, room);
			Flat.text(s, this.getX() + 8, this.getY() + 6, over ? Flat.WHITE : Flat.TEXT);
			if (this.g.locked) lock(this.getX() + 12 + Flat.wide(s), this.getY() + 5, 0xFFA0A5B0);
			Flat.right(more, this.getX() + this.width - 8, this.getY() + 6, over ? 0x7ABEFF : Flat.DIM);
		}
	}

	private static void lock(int x, int y, int c) {
		Flat.fill(x + 2, y, x + 5, y + 1, c);
		Flat.fill(x + 1, y + 1, x + 2, y + 3, c);
		Flat.fill(x + 5, y + 1, x + 6, y + 3, c);
		Flat.fill(x, y + 3, x + 7, y + 8, c);
	}

	/** Somebody in my group, null: me. */
	private final class Mate extends AbstractWidget {
		private final String mc, shown;
		private final PlayerInfo info;

		private Mate(int x, int w, String mc) {
			super(x, 0, w, 20, Component.empty());
			String me = VoiceGroupScreen.this.minecraft.player == null ? "" : VoiceGroupScreen.this.minecraft.player.getGameProfile().getName();
			this.mc = mc == null ? me : mc;
			this.info = VoiceGroupScreen.this.info(this.mc);
			this.shown = this.info == null ? this.mc : this.info.getProfile().getName();
			this.active = false;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
			Room.Person p = Room.person(this.mc);
			if (p == null ? Room.speaks : p.talks) Flat.fill(this.getX() - 6, this.getY() + 2, this.getX() - 4, this.getY() + 18, Flat.ON);
			Flat.face(this.info, this.getX(), this.getY() + 2, true);
			Flat.text(this.shown, this.getX() + 23, this.getY() + 6, Flat.TEXT);
			Flat.text(Room.sign(this.mc), this.getX() + 23 + Flat.wide(this.shown), this.getY() + 6, Flat.WHITE);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput o) {
		}
	}
}
