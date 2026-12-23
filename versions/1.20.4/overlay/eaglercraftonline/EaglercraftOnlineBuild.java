package eaglercraftonline;

/** Version line of the main menu and the reports. */
public final class EaglercraftOnlineBuild {
	private EaglercraftOnlineBuild() {
	}

	/** Goes up by one on every update. The build puts in the number from versions/<version>/VERSION, don't change it here. */
	public static final String UPDATE = "1";

	public static String versionLine() {
		return "Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().getName() + " U" + UPDATE + " by maz_35";
	}
}
