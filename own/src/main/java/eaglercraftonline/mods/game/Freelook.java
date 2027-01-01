package eaglercraftonline.mods.game;

import eaglercraftonline.mods.Mod;
import eaglercraftonline.mods.Setting;

public final class Freelook extends Mod {
	public final Setting.Key key = this.add(new Setting.Key("key", "Key", g -> g.keyBindFreelook));
	private final Setting.Choice view = this.add(new Setting.Choice("view", "View", 0, "From Behind", "From the Front", "First Person"));
	private boolean looking;
	private float yaw, pitch;
	private int before;

	public Freelook() {
		super("freelook", "Freelook", "Hold the key and look around without turning", false);
		this.group("Utility");
	}

	/** Every frame, before the mouse turns anything. */
	public boolean looking() {
		boolean now = this.isOn() && mc.player != null && mc.currentScreen == null && mc.gameSettings.keyBindFreelook.isKeyDown();
		if (now != this.looking) {
			this.looking = now;
			if (now) {
				this.yaw = mc.player.rotationYaw;
				this.pitch = mc.player.rotationPitch;
				this.before = mc.gameSettings.thirdPersonView;
				mc.gameSettings.thirdPersonView = this.view.value == 2 ? 0 : 1;
				if (this.view.value == 1) this.yaw += 180.0F;
			} else mc.gameSettings.thirdPersonView = this.before;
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
