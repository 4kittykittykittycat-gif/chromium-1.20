package eaglercraftonline.emotes;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Many little players who belong together. The game draws them into one picture, and the picture onto the screen. */
final class Dancers implements PictureInPictureRenderState {
	private static final int BRIGHT = 15728880, STEP = 64;

	private static final class One {
		float x, top, size, yaw, pitch;
		int color;
		final Pose pose = new Pose();
	}

	/** Each of those in one frame needs a picture of its own. */
	private final int number;
	private One[] all = new One[0];
	private int count;
	private float left, up, right, down;
	PlayerModel model;
	Identifier skin, cape;

	Dancers(int number) {
		this.number = number;
	}

	void clear() {
		this.count = 0;
		this.left = this.up = 1.0E6F;
		this.right = this.down = -1.0E6F;
	}

	/** x: the middle, feet: where he stands, tall: without the hat, over: how much higher than that he is. */
	void add(float x, float feet, float tall, float over, float yaw, float pitch, Pose pose, float light) {
		if (this.count == this.all.length) {
			this.all = java.util.Arrays.copyOf(this.all, this.count + 8);
			for (int i = this.count; i < this.all.length; ++i) this.all[i] = new One();
		}
		One o = this.all[this.count++];
		o.size = tall / 2.0F;
		o.x = x;
		o.top = feet - 1.5F * o.size;
		o.yaw = yaw;
		o.pitch = pitch;
		o.pose.set(pose);
		int l = Math.round(light * 255.0F);
		o.color = 0xFF000000 | l << 16 | l << 8 | l;
		this.left = Math.min(this.left, x - tall * 0.8F);
		this.right = Math.max(this.right, x + tall * 0.8F);
		this.up = Math.min(this.up, feet - tall * (over + 0.3F));
		this.down = Math.max(this.down, feet + tall * 0.2F);
	}

	boolean isEmpty() {
		return this.count == 0;
	}

	@Override
	public int x0() {
		return (int) Math.floor(this.left);
	}

	@Override
	public int y0() {
		return (int) Math.floor(this.up);
	}

	// in steps: a picture of another size is a new one for the graphics card, and they grow a little under the mouse

	@Override
	public int x1() {
		return this.x0() + ((int) (this.right - this.left) / STEP + 1) * STEP;
	}

	@Override
	public int y1() {
		return this.y0() + ((int) (this.down - this.up) / STEP + 1) * STEP;
	}

	@Override
	public float scale() {
		return 1.0F;
	}

	@Override
	public ScreenRectangle scissorArea() {
		return null;
	}

	@Override
	public ScreenRectangle bounds() {
		return PictureInPictureRenderState.getBounds(this.x0(), this.y0(), this.x1(), this.y1(), null);
	}

	/** The game has one of these. It makes a picture for each group. */
	static final class Painter extends PictureInPictureRenderer<Dancers> {
		private final Painter[] more;

		Painter(MultiBufferSource.BufferSource b, int groups) {
			super(b);
			this.more = new Painter[groups];
			for (int i = 0; i < groups; ++i) this.more[i] = new Painter(b, 0);
		}

		@Override
		public void prepare(Dancers d, GuiRenderState to, int scale) {
			if (this.more.length == 0) super.prepare(d, to, scale);
			else this.more[d.number].prepare(d, to, scale);
		}

		@Override
		protected float getTranslateY(int high, int scale) {
			return 0.0F;
		}

		@Override
		protected void renderToTexture(Dancers d, PoseStack p) {
			Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
			p.translate(-d.x0() - (d.x1() - d.x0()) / 2.0F, -d.y0(), 0.0F);
			for (int cape = d.cape == null ? 1 : 0; cape < 2; ++cape) for (int i = 0; i < d.count; ++i) {
				One o = d.all[i];
				p.pushPose();
				p.translate(o.x, o.top, 0.0F);
				p.scale(o.size, o.size, o.size);
				p.mulPose(Axis.XP.rotationDegrees(o.pitch));
				p.mulPose(Axis.YP.rotationDegrees(-o.yaw));
				d.model.eoPose = o.pose;
				if (cape == 0) {
					Dancer.body(d.model, p);
					Picture.cloak.renderToBuffer(p, this.bufferSource.getBuffer(RenderTypes.entitySolid(d.cape)), BRIGHT, OverlayTexture.NO_OVERLAY, o.color);
				} else d.model.renderToBuffer(p, this.bufferSource.getBuffer(d.model.renderType(d.skin)), BRIGHT, OverlayTexture.NO_OVERLAY, o.color);
				d.model.eoPose = null;
				p.popPose();
			}
		}

		@Override
		public Class<Dancers> getRenderStateClass() {
			return Dancers.class;
		}

		@Override
		protected String getTextureLabel() {
			return "dancers";
		}

		@Override
		public void close() {
			for (Painter m : this.more) m.close();
			super.close();
		}
	}
}
