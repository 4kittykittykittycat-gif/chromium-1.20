plugins {
	id("java-library")
}

// The game's source is not in this repo. scripts/prepare_game.py downloads it from Mojang and
// remaps it. scripts/apply_patches.py keeps Mojang's compiled classes and adds the sources we change.
val gameVersion = providers.gradleProperty("gameVersion").get()

sourceSets {
	named("main") {
		java.srcDirs("src/main/java", rootProject.file("versions/$gameVersion/overlay"))
		resources.setSrcDirs(listOf<String>())
	}
}

dependencies {
	api(project(":platform"))
	// Mojang's own classes, without the ones we change (scripts/apply_patches.py)
	api(files("libs/client-base.jar"))

	// The library list of 1.20.4, from Mojang's own version file
	api("com.github.oshi:oshi-core:6.4.5")
	api("com.google.code.gson:gson:2.10.1")
	api("com.google.guava:failureaccess:1.0.1")
	api("com.google.guava:guava:32.1.2-jre")
	api("com.ibm.icu:icu4j:73.2")
	api("com.mojang:authlib:6.0.52")
	api("com.mojang:blocklist:1.0.10")
	api("com.mojang:brigadier:1.2.9")
	api("com.mojang:datafixerupper:6.0.8")
	api("com.mojang:logging:1.1.1")
	api("com.mojang:patchy:2.2.10")
	api("com.mojang:text2speech:1.17.9")
	api("commons-codec:commons-codec:1.16.0")
	api("commons-io:commons-io:2.13.0")
	api("commons-logging:commons-logging:1.2")
	api("io.netty:netty-buffer:4.1.97.Final")
	api("io.netty:netty-codec:4.1.97.Final")
	api("io.netty:netty-common:4.1.97.Final")
	api("io.netty:netty-handler:4.1.97.Final")
	api("io.netty:netty-resolver:4.1.97.Final")
	api("io.netty:netty-transport-classes-epoll:4.1.97.Final")
	api("io.netty:netty-transport-native-unix-common:4.1.97.Final")
	api("io.netty:netty-transport:4.1.97.Final")
	api("it.unimi.dsi:fastutil:8.5.12")
	api("net.java.dev.jna:jna-platform:5.13.0")
	api("net.java.dev.jna:jna:5.13.0")
	api("net.sf.jopt-simple:jopt-simple:5.0.4")
	api("org.apache.commons:commons-compress:1.22")
	api("org.apache.commons:commons-lang3:3.13.0")
	api("org.apache.httpcomponents:httpclient:4.5.13")
	api("org.apache.httpcomponents:httpcore:4.4.16")
	api("org.apache.logging.log4j:log4j-api:2.19.0")
	api("org.apache.logging.log4j:log4j-core:2.19.0")
	api("org.apache.logging.log4j:log4j-slf4j2-impl:2.19.0")
	api("org.joml:joml:1.10.5")
	api("org.lwjgl:lwjgl-glfw:3.3.2")
	api("org.lwjgl:lwjgl-jemalloc:3.3.2")
	api("org.lwjgl:lwjgl-openal:3.3.2")
	api("org.lwjgl:lwjgl-opengl:3.3.2")
	api("org.lwjgl:lwjgl-stb:3.3.2")
	api("org.lwjgl:lwjgl-tinyfd:3.3.2")
	api("org.lwjgl:lwjgl:3.3.2")
	api("org.slf4j:slf4j-api:2.0.7")

	api("org.jcraft:jorbis:0.0.17") // sound decoding for OggAudioStream
	compileOnly("com.google.code.findbugs:jsr305:3.0.2")
	compileOnly("org.teavm:teavm-jso:0.13.0") // our menus talk to the page
	compileOnly("org.teavm:teavm-jso-apis:0.13.1")
	compileOnly("org.jetbrains:annotations:24.1.0")
	compileOnly("ca.weblite:java-objc-bridge:1.1")
}
