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
     ("		if (v10 < 260) {\n			RenderSystem.limitDisplayFPS(v10);\n		}\n", "		" + HOSTED + "EaglerHosted.fpsLimit = v10 < 260 ? v10 : 0;\n"),
     ("	private void onGameLoadFinished(@Nullable Minecraft.GameLoadCookie v0) {\n", "	private void onGameLoadFinished(@Nullable Minecraft.GameLoadCookie v0) {\n		net.lax1dude.eaglercraft.v1_8.internal.PlatformBootSignal.menuReady();\n"),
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

# --- things that ask the computer about itself
def cut(name, start, stop, new, *drop):
    f = R / (name + ".java")
    s = f.read_text()
    a = s.index(start)
    s = s[:a] + new + s[s.index(stop, a):]
    for d in drop:
        s = "\n".join(l for l in s.split("\n") if not l.startswith(d))
    f.write_text(s)


cut("net/minecraft/SystemReport", '		this.ignoreErrors("hardware"', '		this.setDetail("JVM Flags"', "", "import oshi.")
cut("net/minecraft/SystemReport", "	private void putHardware(", "	private void ignoreErrors(", "")
cut("net/minecraft/SystemReport", "	private void putPhysicalMemory(", "	public void appendToCrashReportString(", "")
cut("net/minecraft/util/profiling/metrics/profiling/ServerMetricsSamplersProvider", "		try {\n			ServerMetricsSamplersProvider.CpuStats", "		v0.add(\n", "",
    "import oshi.", "	private static final Logger")
cut("net/minecraft/util/profiling/metrics/profiling/ServerMetricsSamplersProvider", "	static class CpuStats {", "\n}\n", "")

# --- JSON in commands: the game reads a private position of Gson by reflection. Find the end of the text ourselves.
f = R / "net/minecraft/commands/ParserUtils.java"
s = f.read_text()
a, b = s.index("	private static final Field JSON_READER_POS"), s.index("	public static <T> T parseJson(")
s = s[:a] + """	/** Length of the first JSON value in the text, including spaces before it. */
	static int jsonLength(String text) {
		int i = 0;
		while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
			i++;
		}

		int depth = 0;
		boolean quoted = false;
		for (; i < text.length(); i++) {
			char c = text.charAt(i);
			if (quoted) {
				if (c == '\\\\') {
					i++;
				} else if (c == '"') {
					quoted = false;
					if (depth == 0) {
						return i + 1;
					}
				}
			} else if (c == '"') {
				quoted = true;
			} else if (c == '{' || c == '[') {
				depth++;
			} else if (c == '}' || c == ']') {
				if (--depth <= 0) {
					return depth < 0 ? i : i + 1;
				}
			} else if (depth == 0 && (Character.isWhitespace(c) || c == ',')) {
				return i;
			}
		}

		return Math.min(i, text.length());
	}

""" + s[b:]
s = s.replace("		JsonReader v2 = new JsonReader(new java.io.StringReader(v0.getRemaining()));",
              "		String text = v0.getRemaining();\n		int length = jsonLength(text);\n		JsonReader v2 = new JsonReader(new java.io.StringReader(text.substring(0, length)));")
s = s.replace("getPos(v2)", "length").replace("import java.lang.reflect.Field;\n", "")
f.write_text(s)

# --- server icon files need Java's image library. Realm pictures come from the world icon instead.
cut("net/minecraft/server/MinecraftServer", "		Optional<Path> v0 = Optional.of(this.getFile(\"server-icon.png\")", "	}\n\n", "		return Optional.empty();\n",
    "import java.awt.", "import javax.imageio.")
edit("net/minecraft/server/MinecraftServer", ("	protected void doRunTask(TickTask v0) {", "	public void doRunTask(TickTask v0) {"))

# --- files inside the jar come from the page's asset map
edit("net/minecraft/DetectedVersion", ("DetectedVersion.class.getResourceAsStream(", HOSTED + "EaglerHosted.openAsset("))
edit("net/minecraft/locale/Language", ("Language.class.getResourceAsStream(", HOSTED + "EaglerHosted.openAsset("))

# --- Netty finds out which messages a step handles through generics, which TeaVM doesn't keep
for name, kind, way in (("Connection", "Packet", "Inbound"), ("PacketBundlePacker", "Packet", "Inbound"), ("PacketBundleUnpacker", "Packet", "Outbound"),
                        ("PacketEncoder", "Packet", "Outbound"), ("Varint21LengthFieldPrepender", "ByteBuf", "Outbound"),
                        ("CipherEncoder", "ByteBuf", "Outbound"), ("CompressionEncoder", "ByteBuf", "Outbound"), ("CipherDecoder", "ByteBuf", "Inbound")):
    f = R / "net/minecraft/network" / (name + ".java")
    s = f.read_text().rstrip()
    assert s.endswith("}"), name
    f.write_text(s[:-1] + f"""
	@Override
	public boolean accept{way}Message(Object v0) {{
		return v0 instanceof {kind};
	}}
}}
""")

# --- main menu: Singleplayer, Multiplayer, Realms, then Options and Edit Profile. No Mojang notices, no quit.
edit("net/minecraft/client/gui/screens/TitleScreen",
     ('Component.translatable("menu.quit"), v0x -> this.minecraft.stop())', 'Component.literal("Edit Profile"), v0x -> eaglercraftonline.Screens.profile(this))'),
     ("		if (this.realmsNotificationsScreen == null) {\n			this.realmsNotificationsScreen = new RealmsNotificationsScreen();\n		}\n\n", ""),
     ('Component.translatable("menu.online"), v0x -> this.realmsButtonClicked())', 'Component.literal("Realms"), v0x -> eaglercraftonline.Screens.realms(this))'),
     ("this.minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)", "new JoinMultiplayerScreen(this)"),
     ("			if (Minecraft.checkModStatus().shouldReportAsModified()) {\n				v7 = v7 + I18n.get(\"menu.modded\");\n			}\n",
      "			v7 = eaglercraftonline.EaglercraftOnlineBuild.versionLine();\n			v0.drawCenteredString(this.font, \"Current Account: \" + this.minecraft.getUser().getName(), this.width / 2, this.height / 4 + 48 + 72 + 12 + 24, 0xB070C0 | v6);\n"))

# --- fullscreen belongs to the browser: the window is always as big as the page
edit("com/mojang/blaze3d/platform/Window",
     ("		boolean v0 = GLFW.glfwGetWindowMonitor(this.window) != 0L;\n		if (this.fullscreen) {",
      "		if (" + HOSTED + "EaglerHosted.isActive()) {\n			this.fullscreen = this.actuallyFullscreen = false;\n			return;\n		}\n\n		boolean v0 = GLFW.glfwGetWindowMonitor(this.window) != 0L;\n		if (this.fullscreen) {"),
     ("		this.fullscreen = !this.fullscreen;\n", "		" + HOSTED + "EaglerHosted.webToggleFullscreen.run();\n"),
     ("	public boolean isFullscreen() {\n		return this.fullscreen;", "	public boolean isFullscreen() {\n		return " + HOSTED + "EaglerHosted.webIsFullscreen.getAsBoolean();"))

# --- links open in a new tab
edit("net/minecraft/Util",
     ("		public void openUrl(URL vw0) {\n", "		public void openUrl(URL vw0) {\n			if (" + HOSTED + "EaglerHosted.webOpenLink != null) {\n				" + HOSTED + "EaglerHosted.webOpenLink.accept(vw0.toString());\n				return;\n			}\n\n"))

# --- text patterns TeaVM's Java doesn't know: \h, \v and named groups
SPACE = "[ \\\\t\\\\u00A0\\\\u1680\\\\u180E\\\\u2000-\\\\u200A\\\\u202F\\\\u205F\\\\u3000]"
LINES = "\\\\n\\\\u000B\\\\f\\\\r\\\\u0085\\\\u2028\\\\u2029"
for name in ("com/mojang/blaze3d/preprocessor/GlslPreprocessor", "net/minecraft/util/StringUtil"):
    f = R / (name + ".java")
    s = f.read_text()
    s = s.replace("[^\\\\v]", "[^" + LINES + "]").replace("|\\\\v)", "|[" + LINES + "])").replace("|\\\\v\"", "|[" + LINES + "]\"").replace("|\\\\h)", "|" + SPACE + ")")
    assert "\\\\v" not in s and "\\\\h" not in s, name
    f.write_text(s)
edit("net/minecraft/FileUtil",
     ('"(<name>.*) \\\\((<count>\\\\d*)\\\\)"', '"(.*) \\\\((\\\\d*)\\\\)"'),
     ('v4.group("name")', "v4.group(1)"), ('v4.group("count")', "v4.group(2)"),
     ("		Files.createDirectories(Files.exists(v0) ? v0.toRealPath() : v0);", "		if (!Files.isDirectory(v0)) { // TeaVM fails on a folder that is already there\n			Files.createDirectories(v0);\n		}"))

# --- "%d" and "%1$d" in translations become "%s". TeaVM can't put an empty group into a replacement.
edit("net/minecraft/locale/Language",
     ("UNSUPPORTED_FORMAT_PATTERN.matcher(GsonHelper.convertToString(v3.getValue(), v3.getKey())).replaceAll(\"%$1s\")", "plainFormats(GsonHelper.convertToString(v3.getValue(), v3.getKey()))"),
     ("	public static void loadFromJson(", """	private static String plainFormats(String text) {
		if (text.indexOf('%') < 0) {
			return text;
		}

		java.util.regex.Matcher m = UNSUPPORTED_FORMAT_PATTERN.matcher(text);
		StringBuilder out = new StringBuilder();
		int at = 0;
		while (m.find()) {
			String number = m.group(1);
			out.append(text, at, m.start()).append('%').append(number == null ? "" : number).append('s');
			at = m.end();
		}

		return out.append(text, at, text.length()).toString();
	}

	public static void loadFromJson("""))

# --- entity values are numbered from a fixed table, not from the order classes set up in
f = R / "net/minecraft/network/syncher/SynchedEntityData.java"
s = f.read_text()
a, b = s.index("		int v3;\n		if (ENTITY_ID_POOL"), s.index("		if (v3 > 254)")
s = s[:a] + "		int v3 = EntityDataLayout.next(v0);\n" + s[b:]
s = s.replace("			ENTITY_ID_POOL.put(v0, v3);\n", "")
f.write_text(s)

# --- Gson type tokens
edit("net/minecraft/client/Options", ("new TypeToken<List<String>>() {}", HOSTED + "Types.of(List.class, String.class)"))
edit("net/minecraft/client/sounds/SoundManager",
     ("new TypeToken<Map<String, SoundEventRegistration>>() {}", HOSTED + "Types.of(Map.class, String.class, SoundEventRegistration.class)"))

# --- nothing is reported to Mojang
f = R / "net/minecraft/client/Minecraft.java"
s = f.read_text()
s = s.replace("	public boolean allowsTelemetry() {\n", "	public boolean allowsTelemetry() {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return false;\n		}\n\n", 1)
f.write_text(s)

# --- connections: no sockets in a browser
LINK = HOSTED + "WebLink"
edit("net/minecraft/network/Connection",
     ("		return this.channel instanceof LocalChannel || this.channel instanceof LocalServerChannel;",
      "		return this.channel instanceof LocalChannel || this.channel instanceof LocalServerChannel || this.channel instanceof " + LINK + " link && link.isMemory();"),
     ("		final Connection v1 = new Connection(PacketFlow.CLIENTBOUND);\n		new Bootstrap()",
      "		final Connection v1 = new Connection(PacketFlow.CLIENTBOUND);\n		if (v0 instanceof " + LINK + ".Local local) {\n			local.connect(link -> {\n"
      "				configureInMemoryPipeline(link.pipeline(), PacketFlow.CLIENTBOUND);\n				v1.configurePacketHandler(link.pipeline());\n			});\n			return v1;\n		}\n\n		new Bootstrap()"))
edit("net/minecraft/server/network/ServerConnectionListener",
     ("	public SocketAddress startMemoryChannel() {\n",
      "	public SocketAddress startMemoryChannel() {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return new " + LINK + ".Local() {\n				@Override\n"
      "				protected void accept(" + LINK + " server) {\n					Connection c = new Connection(PacketFlow.SERVERBOUND);\n"
      "					c.setListenerForServerboundHandshake(new MemoryServerHandshakePacketListenerImpl(ServerConnectionListener.this.server, c));\n"
      "					ServerConnectionListener.this.connections.add(c);\n					Connection.configureInMemoryPipeline(server.pipeline(), PacketFlow.SERVERBOUND);\n"
      "					c.configurePacketHandler(server.pipeline());\n				}\n			};\n		}\n\n"))

# --- our own work every tick and frame
edit("net/minecraft/client/Minecraft",
     ("		this.window.updateDisplay();\n", "		this.window.updateDisplay();\n		eaglercraftonline.EaglercraftOnline.frame();\n"),
     ("	public void tick() {\n		this.clientTickCount++;\n", "	public void tick() {\n		this.clientTickCount++;\n		eaglercraftonline.EaglercraftOnline.tick();\n"))
edit("net/minecraft/client/gui/components/ChatComponent", ("	private final List<GuiMessage> allMessages", "	final List<GuiMessage> allMessages"))
# the welcome screen asks about the narrator, which a browser doesn't have
edit("net/minecraft/client/Options", ("	public boolean onboardAccessibility = true;", "	public boolean onboardAccessibility = !" + HOSTED + "EaglerHosted.isActive();"))
