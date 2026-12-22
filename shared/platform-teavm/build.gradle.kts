plugins {
	id("java-library")
}

// The browser side. org.lwjgl.* here replaces the real LWJGL, so those jars must stay off this classpath.
val teavmVersion = "0.13.0"

configurations.configureEach {
	exclude(group = "org.lwjgl")
}

dependencies {
	api(project(":platform"))
	api(project(":game"))
	compileOnly(project(":teavm-compat"))
	compileOnly("org.jspecify:jspecify:1.0.0")
	implementation("org.teavm:teavm-jso:$teavmVersion")
	implementation("org.teavm:teavm-jso-apis:$teavmVersion")
	implementation("org.teavm:teavm-interop:$teavmVersion")
	compileOnly("org.teavm:teavm-core:$teavmVersion")
}
