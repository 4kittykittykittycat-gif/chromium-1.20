#!/usr/bin/env python3
"""The edits behind versions/1.20.4/patches, as search and replace. Run on a fresh working copy, then make_patches.py.

Usage: python3 -I scripts/edits_1204.py <working copy>/java
"""
import sys
from pathlib import Path

R = Path(sys.argv[1])
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."


def edit(name, *pairs):
    f = R / (name + ".java")
    s = f.read_text()
    for old, new in pairs:
        if s.count(old) != 1:
            sys.exit(f"{name}: found {s.count(old)} times: {old[:90]!r}")
        s = s.replace(old, new)
    f.write_text(s)


# --- threads and files
edit("net/minecraft/Util",
     ('.orElseThrow(() -> new IllegalStateException("No jar file system provider found"));', ".orElse(null); // browsers have none"),
     ("	private static ExecutorService makeExecutor(String v0) {\n",
      f"	private static ExecutorService makeExecutor(String v0) {{\n		if ({HOSTED}EaglerHosted.isActive()) {{\n			return new {HOSTED}GreenExecutor(v0, 4);\n		}}\n\n"),
     ("	private static ExecutorService makeIoExecutor(String v0, boolean v1) {\n",
      f"	private static ExecutorService makeIoExecutor(String v0, boolean v1) {{\n		if ({HOSTED}EaglerHosted.isActive()) {{\n			return new {HOSTED}GreenExecutor(v0, 4);\n		}}\n\n"))

# --- built in packs come from the page's asset map
edit("net/minecraft/server/packs/VanillaPackResourcesBuilder",
     ("Util.make(() -> {\n		synchronized", f"{HOSTED}EaglerHosted.isActive() ? Map.of() : Util.make(() -> {{\n		synchronized"),
     ("		return new VanillaPackResources(this.metadata,",
      f"		if ({HOSTED}EaglerHosted.isActive()) {{\n			return new AssetMapPack(this.metadata, Set.copyOf(this.namespaces), {HOSTED}EaglerHosted.webAssetMapSupplier.get(), \"\", \"vanilla\");\n		}}\n\n		return new VanillaPackResources(this.metadata,"))
edit("net/minecraft/server/packs/repository/BuiltInPackSource",
     ("		this.vanillaPack.listRawPaths(this.packType,",
      f"""		if ({HOSTED}EaglerHosted.isActive()) {{
			Map<String, byte[]> files = {HOSTED}EaglerHosted.webAssetMapSupplier.get();
			String folder = this.packType.getDirectory() + "/" + this.packDir.getNamespace() + "/" + this.packDir.getPath() + "/";
			for (String name : net.minecraft.server.packs.AssetMapPack.packsBelow(files, folder)) {{
				PackResources pack = new net.minecraft.server.packs.AssetMapPack(null, java.util.Set.of("minecraft"), files, folder + name + "/", name);
				v0.accept(name, id -> this.createBuiltinPack(id, fixedResources(pack), this.getPackTitle(id)));
			}}

			return;
		}}

		this.vanillaPack.listRawPaths(this.packType,"""))

# --- data fixers: nothing to do for current data, and starting them needs reflection
edit("net/minecraft/util/datafix/DataFixTypes",
     ("	public <T> Dynamic<T> update(DataFixer v0, Dynamic<T> v1, int v2, int v3) {\n",
      "	public <T> Dynamic<T> update(DataFixer v0, Dynamic<T> v1, int v2, int v3) {\n		if (v2 >= v3) {\n			return v1;\n		}\n\n"))

# --- window, frame pacing, input
edit("com/mojang/blaze3d/systems/RenderSystem",
     ("	public static void limitDisplayFPS(int v0) {\n		double v1 = lastDrawTime + 1.0 / v0;\n",
      "	public static void limitDisplayFPS(int v0) {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return; // the browser paces frames, see WebFrame\n		}\n\n		double v1 = lastDrawTime + 1.0 / v0;\n"))
s = (R / "com/mojang/blaze3d/platform/InputConstants.java").read_text()
a, b = s.index("		Lookup v0 = MethodHandles.lookup();"), s.index("		GLFW_RAW_MOUSE_MOTION_SUPPORTED = v2;")
s = s[:a] + "		MethodHandle v2 = null; // the browser side always asks for raw movement itself\n		int v3 = 0;\n" + s[b:]
a = s.index("		try {\n			return GLFW_RAW_MOUSE_MOTION_SUPPORTED")
b = s.index("	public static void updateRawMouseInput")
s = s[:a] + "		return false;\n	}\n\n" + s[b:]
(R / "com/mojang/blaze3d/platform/InputConstants.java").write_text(s)
s = (R / "com/mojang/blaze3d/platform/GLX.java").read_text()
a, b = s.index("		try {\n			CentralProcessor"), s.index("		GlDebug.enableDebugCallback($$0" if "$$0" in s else "		GlDebug.enableDebugCallback(")
s = s[:a] + "		cpuInfo = \"Browser\";\n" + s[b:]
s = s.replace("import oshi.SystemInfo;\nimport oshi.hardware.CentralProcessor;\n", "")
(R / "com/mojang/blaze3d/platform/GLX.java").write_text(s)

# --- crashes: show the report, stop the game
edit("net/minecraft/client/Minecraft",
     ("this.<CompletableFuture<Void>>submit(this::reloadResourcePacks)", "this.submit((Supplier<CompletableFuture<Void>>)this::reloadResourcePacks)"),
     ("	public static void crash(@Nullable Minecraft v0,", "	/** Called while the page itself is failing, so it must not throw. */\n	public static void webStop() {\n		Minecraft game = instance;\n		if (game != null) {\n			game.running = false;\n		}\n	}\n\n	public static void crash(@Nullable Minecraft v0,"),
     ("	public static void crash(@Nullable Minecraft v0, File v1, CrashReport v2) {\n",
      f"""	public static void crash(@Nullable Minecraft v0, File v1, CrashReport v2) {{
		if ({HOSTED}EaglerHosted.webCrashReporter != null) {{
			if (v0 != null) {{
				v0.running = false;
			}}

			{HOSTED}EaglerHosted.webCrashReporter.accept(v2.getFriendlyReport());
			return;
		}}

"""))
