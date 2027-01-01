package eaglercraftonline.emotes;

import com.mojang.blaze3d.platform.GlStateManager;
import eaglercraftonline.mods.Flat;
import java.util.List;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;

/** Which emote is in which slice: the wheel on the left, all emotes on the right. Drag one onto a slice, or click it and then the slice. A right click empties a slice. */
public final class EmotesScreen extends Screen {
	private static final int GAP = 6;
	private final Screen back;
	private final Wheel wheel = new Wheel();
	private int left, top, wide, tall, side, x, w, columns, scroll, most;
	/** How high the picture of a card is. Three lines of text come under it. */
	private int picture;
	/** The emote in your hand, the slice it was in (-1: it comes from the list), and whether it is being dragged or was only clicked. */
	private String held = "";
	private int from = -1;
	private boolean drags;
	private double downX, downY, waits;
	private int ticks;

	public EmotesScreen(Screen back) {
		super(new StringTextComponent("Emotes"));
		this.back = back;
	}

	@Override
	protected void init() {
		Emotes.ask(true);
		this.wide = Math.min(460, this.width - 12);
		this.tall = Math.min(296, this.height - 12);
		this.left = (this.width - this.wide) / 2;
		this.top = (this.height - this.tall) / 2;
		this.side = this.wide >= 440 ? 190 : Math.max(108, this.wide * 36 / 100);
		this.x = this.left + this.wide - this.side + 12;
		this.w = this.side - 24;
		this.columns = this.w >= 150 ? 2 : 1;
		this.picture = 70;
		if (this.shownRows() * this.columns == 1) this.picture = 46; // in a small window too there is more than one to see
		int head = this.tall > 230 ? 36 : 22, room = this.wide - this.side;
		this.wheel.size = Math.min((room - 10) / 282.0F, (this.tall - head - 24) / 282.0F);
		this.wheel.x = this.left + room / 2.0F;
		this.wheel.y = this.top + head + (this.tall - head - 22) / 2.0F;
		this.most = Math.max(0, (Clip.all().size() + this.columns - 1) / this.columns - this.shownRows());
		this.scroll = Math.min(this.scroll, this.most);
		this.addButton(new Flat.Push(this.x - 4, this.top + this.tall - 27, this.w + 8, 20, "Done", b -> this.onClose()) {
			@Override
			public void renderButton(int mouseX, int mouseY, float partialTicks) {
				Flat.box(this.x, this.y, this.width, this.height, Flat.LIGHT);
				super.renderButton(mouseX, mouseY, partialTicks);
			}
		});
	}

	private int cardHigh() {
		return this.picture + 32;
	}

	private int shownRows() {
		return Math.max(1, (this.tall - 12 - 52 + GAP) / (this.cardHigh() + GAP));
	}

	private int cardWide() {
		return (this.w + 8 - (this.columns - 1) * GAP) / this.columns;
	}

	private int cardX(int i) {
		return this.x - 4 + i % this.columns * (this.cardWide() + GAP);
	}

	private int cardY(int i) {
		return this.top + 10 + (i / this.columns - this.scroll) * (this.cardHigh() + GAP);
	}

	private boolean cardShown(int i) {
		int r = i / this.columns - this.scroll;
		return r >= 0 && r < this.shownRows();
	}

	/** The emote of the card at this place, or null. */
	private Clip card(double mx, double my) {
		List<Clip> l = Clip.all();
		for (int i = 0; i < l.size(); ++i) if (this.cardShown(i) && mx >= this.cardX(i) && mx < this.cardX(i) + this.cardWide() && my >= this.cardY(i) && my < this.cardY(i) + this.cardHigh()) return l.get(i);
		return null;
	}

	private int stayY() {
		return this.top + this.tall - 45;
	}

	private boolean onStay(double mx, double my) {
		return mx >= this.x - 4 && mx < this.x + this.w + 4 && my >= this.stayY() - 4 && my < this.stayY() + 12;
	}

	@Override
	public void tick() {
		if (++this.ticks % 20 == 0) Emotes.ask(true);
		// something in the hand over an arrow turns the page after a moment
		if (this.drags && (this.wheel.over == Wheel.BACK || this.wheel.over == Wheel.NEXT)) {
			if (Emotes.now > this.waits) {
				this.wheel.turn(this.wheel.over == Wheel.NEXT ? 1 : -1);
				this.waits = Emotes.now + 0.8;
			}
		} else this.waits = Emotes.now + 0.4;
	}

	@Override
	public void render(int mouseX, int mouseY, float partialTicks) {
		if (this.mc.world == null) this.renderBackground();
		else fill(0, 0, this.width, this.height, 0x46000000);
		Flat.panel(this.left, this.top, this.wide, this.tall);
		fill(this.left + this.wide - this.side, this.top, this.left + this.wide, this.top + this.tall, 0x26000000);
		boolean big = this.tall > 230;
		GlStateManager.pushMatrix();
		GlStateManager.translatef(this.left + 13, this.top + (big ? 14 : 10), 0.0F);
		if (big) GlStateManager.scalef(2.0F, 2.0F, 1.0F);
		Flat.text("Emotes", 0, 0, Flat.WHITE);
		GlStateManager.popMatrix();

		this.wheel.over = this.wheel.at(mouseX, mouseY, false);
		this.wheel.lifted = this.drags ? this.from : Wheel.NOTHING;
		int slice = this.wheel.slice();
		String in = slice < 0 || slice == this.wheel.lifted ? "" : Slices.in(slice);
		this.wheel.draw(1.0F, !in.isEmpty() ? Clip.of(in).name : slice >= 0 && this.held.isEmpty() ? "Empty" : "", in.isEmpty() ? Flat.DIM : Flat.WHITE);

		List<Clip> l = Clip.all();
		Clip over = this.drags ? null : this.card(mouseX, mouseY);
		Wheel.Me.dress();
		for (int i = 0; i < l.size(); ++i) {
			if (!this.cardShown(i)) continue;
			Clip c = l.get(i);
			int cx = this.cardX(i), cy = this.cardY(i), cw = this.cardWide(), m = cx + cw / 2;
			boolean mine = Emotes.owns(c.id), picked = this.held.equals(c.id);
			if (picked) Flat.box(cx - 1, cy - 1, cw + 2, this.picture + 2, Flat.ON);
			if (picked) Flat.box(cx, cy, cw, this.picture, 0xFF0F1014);
			else Flat.box(cx, cy, cw, this.picture, mine && c == over ? 0x8C000000 : 0x5A000000);
			if (mine && c == over && !picked) Flat.box(cx, cy, cw, this.picture, Flat.LIGHT);
			Wheel.Me.draw(c, m, cy + this.picture / 2.0F + 1.0F, this.picture * 0.74F, Emotes.now, mine ? 1.0F : 0.3F);
			if (!mine) lock(cx + cw - 12, cy + 5);
			Flat.middle(c.name, m, cy + this.picture + 5, mine ? Flat.WHITE : Flat.DIM);
			if (mine) Flat.middle(Slices.has(c.id) ? "On the wheel" : "Yours", m, cy + this.picture + 16, Flat.FAINT);
			else {
				String p = Emotes.price(c.id);
				int cut = Flat.wide(p) <= cw ? -1 : p.indexOf(" in ");
				Flat.middle(cut < 0 ? p : p.substring(0, cut), m, cy + this.picture + 16, Flat.FAINT);
				if (cut >= 0) Flat.middle(p.substring(cut + 1), m, cy + this.picture + 25, Flat.FAINT);
			}
		}
		if (this.most > 0) {
			int bx = this.left + this.wide - 5, h = this.shownRows() * (this.cardHigh() + GAP) - GAP, bar = h * this.shownRows() / (this.shownRows() + this.most), by = this.top + 10 + (h - bar) * this.scroll / this.most;
			fill(bx, by, bx + 2, by + bar, 0x60FFFFFF);
		}
		Flat.text(Flat.fit("Stay in first person", this.w - 20), this.x, this.stayY(), this.onStay(mouseX, mouseY) ? Flat.TEXT : Flat.DIM);
		Flat.toggle(this.x + this.w - 18, this.stayY() - 1, this.mc.gameSettings.emoteFirstPerson ? 1.0F : 0.0F);
		int room = this.wide - this.side;
		String say = !this.held.isEmpty() ? this.drags ? "Let go over a slice" : "Now click a slice" : !in.isEmpty() ? "Drag it somewhere else, right click takes it off" : "Drag an emote onto the wheel";
		Flat.middle(Flat.fit(say, room - 16), this.left + room / 2, this.top + this.tall - 15, this.held.isEmpty() ? Flat.FAINT : Flat.ON & 0xFFFFFF);
		super.render(mouseX, mouseY, partialTicks);
		if (this.drags && !this.held.isEmpty()) Wheel.Me.draw(Clip.of(this.held), mouseX, mouseY, 62.0F * this.wheel.size, Emotes.now, 1.0F);
	}

	private static void lock(int x, int y) {
		int c = 0xFF000000 | Flat.DIM;
		fill(x + 2, y, x + 5, y + 1, c);
		fill(x + 1, y + 1, x + 2, y + 3, c);
		fill(x + 5, y + 1, x + 6, y + 3, c);
		fill(x, y + 3, x + 7, y + 8, c);
		fill(x + 3, y + 5, x + 4, y + 7, 0xFF0F1014);
	}

	private void click() {
		this.mc.getSoundHandler().play(SimpleSound.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	/** What is in the hand goes into this slice. */
	private void put(int slice) {
		if (this.from < 0) Slices.put(slice, this.held);
		else if (this.from != slice) Slices.swap(this.from, slice);
		this.drop();
		this.click();
	}

	private void drop() {
		this.held = "";
		this.from = -1;
		this.drags = false;
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) return true;
		this.downX = mx;
		this.downY = my;
		this.wheel.over = this.wheel.at(mx, my, false);
		int slice = this.wheel.slice();
		if (this.wheel.over == Wheel.BACK || this.wheel.over == Wheel.NEXT) {
			this.wheel.turn(this.wheel.over == Wheel.NEXT ? 1 : -1);
			this.click();
		} else if (button == 1) {
			this.drop();
			if (slice < 0 || Slices.in(slice).isEmpty()) return true;
			Slices.put(slice, "");
			this.click();
		} else if (button != 0) {
			return true;
		} else if (slice >= 0) {
			if (!this.held.isEmpty()) this.put(slice);
			else if (!Slices.in(slice).isEmpty()) {
				this.held = Slices.in(slice);
				this.from = slice;
			}
		} else if (this.onStay(mx, my)) {
			this.mc.gameSettings.emoteFirstPerson = !this.mc.gameSettings.emoteFirstPerson;
			this.mc.gameSettings.saveOptions();
			this.click();
		} else {
			Clip c = this.card(mx, my);
			boolean again = c != null && this.held.equals(c.id) && this.from < 0;
			this.drop();
			if (c != null && Emotes.owns(c.id) && !again) this.held = c.id;
		}
		return true;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (button == 0 && !this.held.isEmpty() && Math.abs(mx - this.downX) + Math.abs(my - this.downY) > 4.0) this.drags = true;
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (button == 0 && this.drags) {
			this.wheel.over = this.wheel.at(mx, my, false);
			if (this.wheel.slice() >= 0) this.put(this.wheel.slice());
			else this.drop();
		}
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double by) {
		int d = by > 0.0 ? -1 : 1;
		if (mx < this.left + this.wide - this.side) this.wheel.turn(d);
		else this.scroll = Math.max(0, Math.min(this.most, this.scroll + d));
		return true;
	}

	@Override
	public void onClose() {
		if (!this.held.isEmpty()) this.drop();
		else this.mc.displayGuiScreen(this.back);
	}

	/** For the tests: where everything is. */
	String json() {
		StringBuilder b = new StringBuilder("{\"x\":").append(this.wheel.x).append(",\"y\":").append(this.wheel.y).append(",\"size\":").append(this.wheel.size).append(",\"page\":").append(this.wheel.page);
		b.append(",\"held\":\"").append(this.held).append("\",\"stay\":[").append(this.x + this.w - 9).append(',').append(this.stayY() + 4).append("],\"cards\":{");
		List<Clip> l = Clip.all();
		for (int i = 0; i < l.size(); ++i) {
			b.append(i == 0 ? "\"" : ",\"").append(l.get(i).id).append("\":[").append(this.cardX(i) + this.cardWide() / 2).append(',').append(this.cardY(i) + this.picture / 2).append(',').append(Emotes.owns(l.get(i).id)).append(",\"");
			b.append(Emotes.owns(l.get(i).id) ? "" : Emotes.price(l.get(i).id)).append("\"]");
		}
		return b.append("}}").toString();
	}
}
