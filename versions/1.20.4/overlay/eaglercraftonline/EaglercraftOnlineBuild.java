package eaglercraftonline;

/** Version line of the main menu and the reports. */
public final class EaglercraftOnlineBuild {
	private EaglercraftOnlineBuild() {
	}

	/** Goes up by one on every update. Keep it the same as versions/1.20.4/VERSION: scripts/check.py compares them. */
	public static final String UPDATE = "1";

	public static String versionLine() {
		return "Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().getName() + " U" + UPDATE + " by maz_35";
	}
}
