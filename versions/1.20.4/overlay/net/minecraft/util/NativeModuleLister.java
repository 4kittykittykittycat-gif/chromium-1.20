package net.minecraft.util;

import java.util.List;
import java.util.Optional;
import net.minecraft.CrashReportCategory;

/** A page has no native libraries to list. */
public class NativeModuleLister {
	public static List<NativeModuleInfo> listModules() {
		return List.of();
	}

	public static void addCrashSection(CrashReportCategory category) {
	}

	public static class NativeModuleInfo {
		public final String name;
		public final Optional<NativeModuleVersion> version;

		public NativeModuleInfo(String name, Optional<NativeModuleVersion> version) {
			this.name = name;
			this.version = version;
		}
	}

	public static class NativeModuleVersion {
		public final String description;
		public final String version;
		public final String company;

		public NativeModuleVersion(String description, String version, String company) {
			this.description = description;
			this.version = version;
			this.company = company;
		}
	}
}
