package eaglercraftonline.emotes;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/** Somebody dancing: what, since when, and how much of it shows. It comes in and goes out softly, and so does a change to another emote. */
public final class Dance {
	/** How long it takes to come in, to go out and to change, in seconds. */
	static final float SOFT = 0.25F;
	// only needed while a body is put together
	private static final Pose EMOTE = new Pose(), GAME = new Pose();

	/** The player's name, "" for yourself. */
	final String name;
	private final Pose now = new Pose(), before = new Pose(), body = new Pose();
	private Clip clip;
	private double start, last;
	private boolean stopped;
	/** All from 0 to 1: how much of the emote shows, how far the change from the one before is, how much the arms do something else. */
	private float shows, changed = 1.0F, hits, uses;
	private int hand;

	Dance(String name) {
		this.name = name;
	}

	/** at: for how long it has been going on already. */
	void play(Clip c, double at, double time) {
		if (this.shows > 0.0F) {
			this.before.set(this.now);
			this.changed = 0.0F;
		} else {
			this.changed = 1.0F;
			this.last = time;
		}
		this.clip = c;
		this.start = time - at;
		this.stopped = false;
	}

	void stop() {
		this.stopped = true;
	}

	boolean plays(double time) {
		return this.clip != null && !this.stopped && time < this.start + this.clip.length;
	}

	/** What is going on, "" when nothing is. */
	String id(double time) {
		return this.plays(time) ? this.clip.id : "";
	}

	/** Is it that one, and did it begin about then? */
	boolean is(Clip c, double at, double time) {
		return this.clip == c && !this.stopped && Math.abs(time - at - this.start) < 1.0;
	}

	/** Nothing of it is left to see. */
	boolean over(double time) {
		return !this.plays(time) && (this.shows <= 0.0F || time > this.last + 1.0);
	}

	float shows() {
		return this.shows;
	}

	/** A player's body right now, or null: as the game has put it. walks: how much the legs are needed to walk, 0 to 1. */
	public Pose of(LivingEntity who, HumanoidModel<?> m, float walks) {
		if (who.isInvisible()) {
			this.shows = 0.0F;
			return null;
		}
		// with something else to do the emote waits, it comes back when there is time for it left
		boolean free = Emotes.free(who) && m.swimAmount <= 0.0F && !m.riding && !m.young;
		HumanoidArm main = who.getMainArm(), side = who.swingingArm == InteractionHand.OFF_HAND ? main.getOpposite() : main;
		return this.of(m, Emotes.time, 1.0F, free, walks, m.attackTime > 0.0F, side == HumanoidArm.LEFT ? Pose.LEFT_ARM : Pose.RIGHT_ARM, who.isUsingItem());
	}

	/** The same for a model in a menu. There is less room there, so he doesn't go as far. */
	public Pose of(HumanoidModel<?> m) {
		return this.of(m, Emotes.now, 0.5F, true, 0.0F, false, 0, false);
	}

	private Pose of(HumanoidModel<?> m, double time, float far, boolean free, float walks, boolean hitting, int hand, boolean using) {
		float d = (float) Math.max(0.0, Math.min(1.0, time - this.last));
		this.last = time;
		this.shows = near(this.shows, free && !this.stopped && this.clip != null && time < this.start + this.clip.length - SOFT, d / SOFT);
		if (this.shows <= 0.0F) return null;
		this.changed = near(this.changed, true, d / SOFT);
		this.hits = near(this.hits, hitting, d / (hitting ? 0.06F : 0.18F));
		this.uses = near(this.uses, using, d / 0.15F);
		if (hitting) this.hand = hand;

		if (this.changed < 1.0F) {
			this.clip.at((float) (time - this.start), EMOTE);
			this.now.between(this.before, EMOTE, soft(this.changed));
		} else {
			this.clip.at((float) (time - this.start), this.now);
		}
		Dancer.game(m, GAME);
		EMOTE.set(this.now);
		if (far < 1.0F) EMOTE.near(far);
		if (GAME.arm < 0.75F) EMOTE.thinArms();
		// on the way somewhere the legs walk, above them he goes on
		walks = soft(Math.min(1.0F, walks * 2.0F));
		if (walks > 0.0F) EMOTE.stand(walks);
		this.body.between(GAME, EMOTE, soft(this.shows));
		if (walks > 0.0F) for (int k = Pose.RIGHT_LEG; k <= Pose.LEFT_LEG; ++k) this.body.limb(this.body, GAME, k, walks);
		if (this.hits > 0.0F) this.body.limb(this.body, GAME, this.hand, soft(this.hits));
		if (this.uses > 0.0F) for (int k = Pose.RIGHT_ARM; k <= Pose.LEFT_ARM; ++k) this.body.limb(this.body, GAME, k, soft(this.uses));
		return this.body;
	}

	/** For a little picture that goes on and on: where a round ends the next one begins softly. */
	static void round(Clip c, double time, Pose to) {
		float all = c.round ? c.length : c.length - SOFT, t = (float) (time % all);
		if (c.round || time < all || t >= SOFT) c.at(t, to);
		else {
			c.at(t + all, GAME);
			c.at(t, EMOTE);
			to.between(GAME, EMOTE, soft(t / SOFT));
		}
		to.near(0.5F);
	}

	private static float near(float x, boolean up, float by) {
		return up ? Math.min(1.0F, x + by) : Math.max(0.0F, x - by);
	}

	static float soft(float x) {
		return x * x * (3.0F - 2.0F * x);
	}
}
