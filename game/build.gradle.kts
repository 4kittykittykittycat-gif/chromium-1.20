plugins {
	id("java")
}

// The game's source is not in this repo. scripts/prepare_game.py downloads it from Mojang and
// decompiles it into game/src/main, then scripts/apply_patches.py puts our changes on top.
val gameVersion = providers.gradleProperty("gameVersion").get()

sourceSets {
	named("main") {
		java.srcDirs("src/main/java", rootProject.file("versions/$gameVersion/overlay"))
		resources.setSrcDirs(listOf<String>())
	}
}

dependencies {
	implementation(project(":platform"))

	// The library list of 1.20.4, from Mojang's own version file
	implementation("com.github.oshi:oshi-core:6.4.5")
	implementation("com.google.code.gson:gson:2.10.1")
	implementation("com.google.guava:failureaccess:1.0.1")
	implementation("com.google.guava:guava:32.1.2-jre")
	implementation("com.ibm.icu:icu4j:73.2")
	implementation("com.mojang:authlib:6.0.52")
	implementation("com.mojang:blocklist:1.0.10")
	implementation("com.mojang:brigadier:1.2.9")
	implementation("com.mojang:datafixerupper:6.0.8")
	implementation("com.mojang:logging:1.1.1")
	implementation("com.mojang:patchy:2.2.10")
	implementation("com.mojang:text2speech:1.17.9")
	implementation("commons-codec:commons-codec:1.16.0")
	implementation("commons-io:commons-io:2.13.0")
	implementation("commons-logging:commons-logging:1.2")
	implementation("io.netty:netty-buffer:4.1.97.Final")
	implementation("io.netty:netty-codec:4.1.97.Final")
	implementation("io.netty:netty-common:4.1.97.Final")
	implementation("io.netty:netty-handler:4.1.97.Final")
	implementation("io.netty:netty-resolver:4.1.97.Final")
	implementation("io.netty:netty-transport-classes-epoll:4.1.97.Final")
	implementation("io.netty:netty-transport-native-unix-common:4.1.97.Final")
	implementation("io.netty:netty-transport:4.1.97.Final")
	implementation("it.unimi.dsi:fastutil:8.5.12")
	implementation("net.java.dev.jna:jna-platform:5.13.0")
	implementation("net.java.dev.jna:jna:5.13.0")
	implementation("net.sf.jopt-simple:jopt-simple:5.0.4")
	implementation("org.apache.commons:commons-compress:1.22")
	implementation("org.apache.commons:commons-lang3:3.13.0")
	implementation("org.apache.httpcomponents:httpclient:4.5.13")
	implementation("org.apache.httpcomponents:httpcore:4.4.16")
	implementation("org.apache.logging.log4j:log4j-api:2.19.0")
	implementation("org.apache.logging.log4j:log4j-core:2.19.0")
	implementation("org.apache.logging.log4j:log4j-slf4j2-impl:2.19.0")
	implementation("org.joml:joml:1.10.5")
	implementation("org.lwjgl:lwjgl-glfw:3.3.2")
	implementation("org.lwjgl:lwjgl-jemalloc:3.3.2")
	implementation("org.lwjgl:lwjgl-openal:3.3.2")
	implementation("org.lwjgl:lwjgl-opengl:3.3.2")
	implementation("org.lwjgl:lwjgl-stb:3.3.2")
	implementation("org.lwjgl:lwjgl-tinyfd:3.3.2")
	implementation("org.lwjgl:lwjgl:3.3.2")
	implementation("org.slf4j:slf4j-api:2.0.7")

	compileOnly("com.google.code.findbugs:jsr305:3.0.2")
	compileOnly("org.jetbrains:annotations:24.1.0")
	compileOnly("ca.weblite:java-objc-bridge:1.1")
}
