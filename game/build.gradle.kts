plugins {
	id("java-library")
}

// The game's source is not in this repo. scripts/prepare_game.py downloads it from Mojang and
// remaps it. scripts/apply_patches.py keeps Mojang's compiled classes and adds the sources we change.
val gameVersion = providers.gradleProperty("gameVersion").get()

sourceSets {
	named("main") {
		java.srcDirs("src/main/java") // written by scripts/apply_patches.py, our own files too
		resources.setSrcDirs(listOf<String>())
	}
}

dependencies {
	api(project(":platform"))
	// Mojang's own classes, without the ones we change (scripts/apply_patches.py)
	api(files("libs/client-base.jar"))

	// The library list of this version, from Mojang's own version file
	rootProject.file("versions/$gameVersion/libraries.txt").readLines().filter { it.isNotBlank() }.forEach { api(it) }

	api("org.jcraft:jorbis:0.0.17") // sound decoding for OggAudioStream
	compileOnly("com.google.code.findbugs:jsr305:3.0.2")
	compileOnly("org.teavm:teavm-jso:0.13.0") // our menus talk to the page
	compileOnly("org.teavm:teavm-jso-apis:0.13.1")
	compileOnly("org.jetbrains:annotations:24.1.0")
	compileOnly("ca.weblite:java-objc-bridge:1.1")
}
