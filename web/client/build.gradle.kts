// The browser client. scripts/link.sh asks this project for its classpaths and runs the patched TeaVM on them.
buildscript {
	repositories {
		mavenCentral()
	}
	dependencies {
		// Patched classes first, so they win over the stock ones
		classpath(files(rootProject.file("wasm-toolchain/teavm-eagler-patch/teavm-core-0.13.1-eagler.jar")))
		classpath(files(rootProject.file("wasm-toolchain/teavm-eagler-patch/teavm-jso-impl-0.13.1-eagler.jar")))
		classpath("org.teavm:teavm-core:0.13.1")
		classpath("org.teavm:teavm-jso-impl:0.13.1")
	}
}

plugins {
	id("java")
	id("org.teavm") version "0.13.1"
}

// Replaced by our own classes, or never used in a browser
configurations.configureEach {
	exclude(group = "org.slf4j")
	exclude(group = "org.apache.logging.log4j")
	exclude(group = "com.mojang", module = "logging")
	exclude(group = "com.mojang", module = "text2speech")
	exclude(group = "org.lwjgl")
	exclude(group = "com.ibm.icu")
	exclude(group = "com.github.oshi")
	exclude(group = "net.java.dev.jna")
	exclude(group = "io.netty", module = "netty-transport-native-epoll")
}

dependencies {
	val patch = "wasm-toolchain/teavm-eagler-patch"
	implementation(files(rootProject.file("$patch/chromium-classlib-fixes.jar")))
	implementation(files(rootProject.file("$patch/uri-classlib-override.jar")))
	implementation(files(rootProject.file("$patch/fiber-override.jar")))
	implementation(files(rootProject.file("$patch/classlib-override.jar")))
	// The browser versions of PlatformRuntime and friends must come before the stubs in :platform
	implementation(project(":platform-teavm"))
	implementation(project(":platform"))
	implementation(project(":game"))
	implementation(project(":teavm-compat"))
	implementation(teavm.libs.jso)
	implementation(teavm.libs.jsoApis)
}

teavm.all {
	mainClass = "net.lax1dude.eaglercraft.v1_8.internal.wasm_gc_teavm.MainClass"
}

tasks.register("writeClasspaths") {
	dependsOn("classes", ":platform:jar", ":platform-teavm:jar", ":game:jar", ":teavm-compat:jar", "jar")
	val out = layout.buildDirectory.dir("classpaths")
	doLast {
		val dir = out.get().asFile
		dir.mkdirs()
		val task = tasks.named<org.teavm.gradle.tasks.GenerateWasmGCTask>("generateWasmGC").get()
		dir.resolve("program.txt").writeText(task.classpath.files.joinToString("\n"))
		dir.resolve("tool.txt").writeText(buildscript.configurations.getByName("classpath").files.joinToString("\n"))
	}
}
