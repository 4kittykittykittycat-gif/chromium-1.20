package net.lax1dude.eaglercraft.profile;

import net.minecraft.util.Util;

/** Turns a character in a menu: hold the mouse on it and drag. It follows the mouse softly and stays where it's left. */
public final class Spin {
    private float yaw;
    private float want;
    private boolean held;
    private long last;

    public Spin(float yaw) {
        this.yaw = this.want = yaw;
    }

    public void press() {
        held = true;
    }

    /** dx: how far the mouse went, tall: how tall the character is. Dragging across it is about a quarter turn. */
    public boolean drag(double dx, float tall) {
        if (held) want += (float) dx * 130.0F / tall;
        return held;
    }

    public boolean release() {
        boolean was = held;
        held = false;
        return was;
    }

    public float yaw() {
        long now = Util.milliTime();
        float dt = Math.min(100L, now - last) / 1000.0F;
        last = now;
        yaw += (want - yaw) * (1.0F - (float) Math.exp(-14.0F * dt));
        return yaw;
    }
}
