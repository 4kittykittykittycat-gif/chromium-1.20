package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;
import net.minecraft.client.CameraType;

public final class Freelook extends Mod {
	private static final CameraType[] VIEWS = { CameraType.THIRD_PERSON_BACK, CameraType.THIRD_PERSON_BACK, CameraType.FIRST_PERSON };
	public final Setting.Key key = this.add(new Setting.Key("key", "Key", g -> g.keyFreelook));
	private final Setting.Choice view = this.add(new Setting.Choice("view", "View", 0, "From Behind", "From the Front", "First Person"));
	private boolean looking;
	private float yaw, pitch;
	private CameraType before = CameraType.FIRST_PERSON;

	public Freelook() {
		super("freelook", "Freelook", "Hold the key and look around without turning", false);
		this.group("Utility");
	}

	/** Every frame, before the mouse turns anything. */
	public boolean looking() {
		boolean now = this.isOn() && mc.player != null && mc.screen == null && mc.options.keyFreelook.isDown();
		if (now != this.looking) {
			this.looking = now;
			if (now) {
				this.yaw = mc.player.getYRot();
				this.pitch = mc.player.getXRot();
				this.before = mc.options.getCameraType();
				mc.options.setCameraType(VIEWS[this.view.value]);
				if (this.view.value == 1) this.yaw += 180.0F;
			} else mc.options.setCameraType(this.before);
		}
		return now;
	}

	public void turn(double x, double y) {
		this.yaw += (float) (x * 0.15);
		this.pitch = Math.max(-90.0F, Math.min(90.0F, this.pitch + (float) (y * 0.15)));
	}

	public float yaw() {
		return this.yaw;
	}

	public float pitch() {
		return this.pitch;
	}
}
