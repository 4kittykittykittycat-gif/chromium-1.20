plugins {
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "chromium-1.20"

include("platform", "teavm-compat", "game", "platform-teavm")
project(":platform").projectDir = file("shared/platform")
project(":teavm-compat").projectDir = file("shared/teavm-compat")
project(":platform-teavm").projectDir = file("shared/platform-teavm")
