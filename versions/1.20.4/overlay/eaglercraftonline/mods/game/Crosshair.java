package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Flat;
import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;

/** The crosshair changes as soon as you can hit what you look at. */
public final class Crosshair extends Mod {
	private static final String[][] SHAPES = { { "#.....#", ".#...#.", "..#.#..", ".......", "..#.#..", ".#...#.", "#.....#" }, { "..###..", ".#...#.", "#.....#", "#..#..#", "#.....#", ".#...#.", "..###.." }, { ".......", ".......", "..###..", "..###..", "..###..", ".......", "......." }, { "##...##", "#.....#", ".......", "...#...", ".......", "#.....#", "##...##" } };
	private final Setting.Choice shape = this.add(new Setting.Choice("shape", "Shape", 0, "Cross", "Circle", "Dot", "Corners"));
	private final Setting.Color color = this.add(new Setting.Color("color", "Color", 4));

	public Crosshair() {
		super("crosshair", "Crosshair Indicator", "Another crosshair when you can hit somebody", false);
		this.group("PvP");
	}

	public boolean now() {
		return this.isOn() && mc.crosshairPickEntity instanceof LivingEntity && mc.crosshairPickEntity.isAlive();
	}

	private int x, y;
	private final Runnable picture = () -> this.draw(this.x, this.y);

	public void draw(GuiGraphics g, int x, int y) {
		Flat.g = g;
		this.x = x;
		this.y = y;
		g.drawManaged(this.picture);
	}

	/** Around the middle pixel at x, y. */
	private void draw(int x, int y) {
		String[] s = SHAPES[this.shape.value];
		int c = 0xFF000000 | this.color.rgb();
		for (int r = 0; r < 7; ++r) for (int q = 0; q < 7; ++q) if (s[r].charAt(q) == '#') Flat.fill(x + q - 3, y + r - 3, x + q - 2, y + r - 2, c);
	}

	@Override
	protected int previewTall() {
		return 30;
	}

	@Override
	protected void preview(int w, int h) {
		this.draw(w / 2, h / 2);
	}
}
