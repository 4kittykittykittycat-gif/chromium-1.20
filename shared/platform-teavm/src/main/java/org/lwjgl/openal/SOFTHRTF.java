package org.lwjgl.openal;

import java.nio.IntBuffer;

/** Browsers have no HRTF switch. The capability is off, so the option does nothing. */
public class SOFTHRTF {
	public static boolean alcResetDeviceSOFT(long device, IntBuffer attributes) {
		return true;
	}
}
