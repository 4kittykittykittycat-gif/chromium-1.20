#!/usr/bin/env python3
"""The edits behind versions/1.20.4/patches, as search and replace. Run on a fresh working copy, then make_patches.py.

Usage: python3 -I scripts/edits_1204.py <working copy>/java
"""
import re, sys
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
     ("		if (!this.minecraft.is64Bit()) {\n", "		this.addRenderableWidget(new eaglercraftonline.MenuPlayer(this.width / 2 + 124, this.height / 4 + 152, this.width));\n		if (!this.minecraft.is64Bit()) {\n"),
     ('Component.translatable("menu.quit"), v0x -> this.minecraft.stop())', 'Component.literal("Edit Profile"), v0x -> eaglercraftonline.Screens.profile(this))'),
     ("		if (this.realmsNotificationsScreen == null) {\n			this.realmsNotificationsScreen = new RealmsNotificationsScreen();\n		}\n\n", ""),
     ('Component.translatable("menu.online"), v0x -> this.realmsButtonClicked())', 'Component.literal("Realms"), v0x -> eaglercraftonline.Screens.realms(this))'),
     ("this.minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)", "new JoinMultiplayerScreen(this)"),
     ("			if (Minecraft.checkModStatus().shouldReportAsModified()) {\n				v7 = v7 + I18n.get(\"menu.modded\");\n			}\n",
      "			v7 = eaglercraftonline.EaglercraftOnlineBuild.versionLine();\n			if (this.font.width(v7) + this.font.width(COPYRIGHT_TEXT) + 10 > this.width) { // a small window: both lines have to fit next to each other\n				v7 = v7.replace(\"Minecraft \", \"\");\n			}\n\n			v0.drawCenteredString(this.font, \"Current Account: \" + this.minecraft.getUser().getName(), this.width / 2, this.height / 4 + 48 + 72 + 12 + 24, 0xB070C0 | v6);\n"))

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

# --- servers that check accounts: browsers' Java doesn't know this old spelling
edit("net/minecraft/util/Crypt", ('v0.getBytes("ISO_8859_1")', 'v0.getBytes("ISO-8859-1")'))

# --- the world can be seconds behind here. Without this the player falls through ground that hasn't arrived yet.
edit("net/minecraft/client/player/LocalPlayer",
     ("		if (this.level().hasChunkAt(this.getBlockX(), this.getBlockZ())) {\n			super.tick();",
      "		if (this.level().getChunkSource().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)\n			|| this.getAbilities().flying || this.isFallFlying() || this.isSpectator() || this.isPassenger()) {\n			super.tick();"))

# --- nothing is reported to Mojang
f = R / "net/minecraft/client/Minecraft.java"
s = f.read_text()
s = s.replace("	public boolean allowsTelemetry() {\n", "	public boolean allowsTelemetry() {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return false;\n		}\n\n", 1)
f.write_text(s)

# --- connections: no sockets in a browser
LINK = HOSTED + "WebLink"
edit("net/minecraft/network/Connection",
     ("		return this.channel instanceof LocalChannel || this.channel instanceof LocalServerChannel;",
      "		return this.channel instanceof LocalChannel || this.channel instanceof LocalServerChannel || this.channel instanceof " + LINK + " link && link.isMemory();"))

# --- our own work every tick and frame
edit("net/minecraft/client/Minecraft",
     ("		this.window.updateDisplay();\n", "		this.window.updateDisplay();\n		eaglercraftonline.EaglercraftOnline.frame();\n"),
     ("	public void tick() {\n		this.clientTickCount++;\n", "	public void tick() {\n		this.clientTickCount++;\n		eaglercraftonline.EaglercraftOnline.tick();\n"))
edit("net/minecraft/client/gui/components/ChatComponent", ("	private final List<GuiMessage> allMessages", "	final List<GuiMessage> allMessages"))
# the welcome screen asks about the narrator, which a browser doesn't have
edit("net/minecraft/client/Options", ("	public boolean onboardAccessibility = true;", "	public boolean onboardAccessibility = !" + HOSTED + "EaglerHosted.isActive();"))
# the first look at Resource Packs only writes down "vanilla", nothing new has to be loaded for that
edit("net/minecraft/client/Options", ("		if (!v3.equals(v1)) {\n", "		if (!v3.equals(v1) && !(v1.isEmpty() && v3.equals(List.of(\"vanilla\")))) {\n"))
edit("net/minecraft/client/Minecraft",
     ("	private static boolean checkIs64Bit() {\n", "	private static boolean checkIs64Bit() {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return true; // the warning and what comes with it is about old Windows\n		}\n\n"))

# --- Mojang's own Realms are never asked anything
edit("com/mojang/realmsclient/client/RealmsClient",
     ("	private String execute(Request<?> v0) throws RealmsServiceException {\n",
      "	private String execute(Request<?> v0) throws RealmsServiceException {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n"
      "			throw new RealmsServiceException(new RealmsError.CustomError(503, net.minecraft.network.chat.Component.literal(\"Not part of this game\")));\n		}\n\n"))

# --- our Realms: guests, Secure Mode, the host's name
edit("net/minecraft/server/network/ServerCommonPacketListenerImpl",
     ("	private void keepConnectionAlive() {\n" if "private void keepConnectionAlive() {" in (R / "net/minecraft/server/network/ServerCommonPacketListenerImpl.java").read_text() else "	protected void keepConnectionAlive() {\n",
      "	/** Joined from outside, not the player in this browser. */\n	public boolean eoIsGuest() {\n		return !this.connection.isMemoryConnection();\n	}\n\n	protected void keepConnectionAlive() {\n"))
f = R / "net/minecraft/server/network/ServerGamePacketListenerImpl.java"
s = f.read_text()
SAME = "		PacketUtils.ensureRunningOnSameThread(v0, this, this.player." + ("serverLevel" if "serverLevel()" in s else "level") + "());\n"  # its name since 1.21.6: level (B-904)
WAIT = "		if (eaglercraftonline.RealmGuard.blocked(this.player)) {\n			return; // Secure Mode: log in first\n		}\n\n"
parts = s.split(SAME)
FREE = ("handleAcceptTeleportPacket", "handleClientInformation", "handleChatSessionUpdate", "handleChunkBatchReceived", "handleClientCommand", "handleMovePlayer")
if len(parts) < 36 or not re.search(r"void handleMovePlayer\(ServerboundMovePlayerPacket v0\) \{\n" + re.escape(SAME), s):
    sys.exit(f"Secure Mode: only {len(parts) - 1} places where a guest who hasn't logged in is stopped")
out = parts[0]
for part in parts[1:]:
    method = out[out.rindex("	public void "):]
    out += SAME + ("		if (eaglercraftonline.RealmGuard.holdStill(this)) {\n			return; // Secure Mode: stay put until logged in\n		}\n\n" if "handleMovePlayer(" in method
                   else "" if any(m + "(" in method for m in FREE) else WAIT) + part
s = out
for old, new in (
        ("	public void handleEditBook(ServerboundEditBookPacket v0) {\n", WAIT),
        ("	public void handleSignUpdate(ServerboundSignUpdatePacket v0) {\n", WAIT),
        ("	public void tick() {\n", "		eaglercraftonline.RealmGuard.tick(this);\n"),
        ("	public void onDisconnect(Component v0) {\n", "		eaglercraftonline.RealmGuard.left(this.player);\n"),
        ("			if (v1.isPresent()) {\n				this.server.submit(() -> {\n					PlayerChatMessage v2;\n", None),
        ("				this.server.submit(() -> {\n					this.performChatCommand(v0, v1.get());\n", None)):
    if s.count(old) != 1:
        sys.exit("Secure Mode: " + old)
    if new:
        s = s.replace(old, old + new)
s = s.replace("				this.server.submit(() -> {\n					PlayerChatMessage v2;\n",
              "				this.server.submit(() -> {\n					if (eaglercraftonline.RealmGuard.onChat(this)) {\n						return;\n					}\n\n					PlayerChatMessage v2;\n")
s = s.replace("				this.server.submit(() -> {\n					this.performChatCommand(v0, v1.get());\n",
              "				this.server.submit(() -> {\n					// /register and /login are handled here and never logged\n					if (eaglercraftonline.RealmGuard.onCommand(this, v0.command())) {\n						return;\n					}\n\n					this.performChatCommand(v0, v1.get());\n")
f.write_text(s)
edit("net/minecraft/server/players/PlayerList",
     ("		this.broadcastSystemMessage(v20.withStyle(ChatFormatting.YELLOW), false);\n", "		this.broadcastSystemMessage(v20.withStyle(ChatFormatting.YELLOW), false);\n		eaglercraftonline.RealmGuard.joined(v1);\n"))
edit("net/minecraft/server/network/ServerLoginPacketListenerImpl",
     ("		if (v1 != null && this.requestedUsername.equalsIgnoreCase(v1.getName())) {\n",
      "		if (!this.connection.isMemoryConnection()) { // a realm guest\n"
      "			Component refused = v1 != null && this.requestedUsername.equalsIgnoreCase(v1.getName())\n"
      "				? Component.literal(\"That's the host's name. Pick another name to join.\")\n"
      "				: eaglercraftonline.RealmGuard.refuse(this.server, this.requestedUsername);\n"
      "			if (refused != null) {\n				this.disconnect(refused);\n				return;\n			}\n\n"
      "			this.startClientVerification(UUIDUtil.createOfflineProfile(this.requestedUsername)); // the hub has no accounts to check\n			return;\n		}\n\n"
      "		if (v1 != null && this.requestedUsername.equalsIgnoreCase(v1.getName())) {\n"))

# --- the world's server: no keys (only needed to check Mojang accounts), and a crash while it starts is shown
edit("net/minecraft/server/MinecraftServer",
     ("	protected void initializeKeyPair() {\n", "	protected void initializeKeyPair() {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return;\n		}\n\n"))
edit("net/minecraft/client/Minecraft",
     ("			crash(this, this.gameDirectory, this.delayedCrash.get());\n",
      "			crash(this, this.gameDirectory, this.delayedCrash.get());\n			throw new " + HOSTED + "EaglerHosted.Stopped(); // crash() ends the program on a computer, here the page shows it\n"),
     ("		while (this.progressListener.get() == null) {\n", "		while (this.progressListener.get() == null) {\n			this.handleDelayedCrash();\n"),
     ("	public void emergencySaveAndCrash(CrashReport v0) {\n",
      "	public void emergencySaveAndCrash(CrashReport v0) {\n		if (" + HOSTED + "EaglerHosted.Stopped.in(v0.getException())) {\n			return; // already shown\n		}\n\n"),
     ("			&& !this.singleplayerServer.isPublished();\n		if (this.pause != v11) {", "			&& !this.singleplayerServer.isPublished()\n			&& !eaglercraftonline.RealmHost.isHosting(); // a menu must not freeze the guests\n		if (this.pause != v11) {"))
edit("net/minecraft/client/server/IntegratedServer",
     ("			int v4 = Math.max(2, this.minecraft.options.renderDistance().get());\n",
      "			int v4 = Math.max(2, " + HOSTED + "WorldHost.renderDistance());\n"),
     ("this.minecraft.options.simulationDistance().get()", HOSTED + "WorldHost.simulationDistance()"),
     ("(int)(this.minecraft.options.entityDistanceScaling().get() * v0)", "(int)(" + HOSTED + "WorldHost.entityScale() * v0)"),
     ("return this.minecraft.options.syncWrites;", "return false;"),
     ("v1.getProxy(), v1.getFixerUpper()", "java.net.Proxy.NO_PROXY, net.minecraft.util.datafix.DataFixers.getDataFixer()"),
     ("this.setSingleplayerProfile(v1.getGameProfile());\n		this.setDemo(v1.isDemo());", "this.setSingleplayerProfile(" + HOSTED + "WorldHost.owner());\n		this.setUUID(" + HOSTED + "WorldHost.owner().getId());"),
     ("Minecraft.getInstance().isPaused()", HOSTED + "WorldHost.isPaused()"),
     ("Minecraft.getInstance().getConnection() != null", "this.getPlayerCount() > 0"),
     ("		this.minecraft.getDebugOverlay().logTickDuration(v0);\n", ""),
     ("return this.minecraft.gameDirectory;", "return " + HOSTED + "WorldHost.directory();"),
     ("		this.minecraft.delayCrashRaw(v0);\n", "		" + HOSTED + "WorldHost.crashed(v0);\n"),
     ("		v0.setDetail(\"Launched Version\", this.minecraft::getLaunchedVersion);\n", ""),
     ("return Minecraft.checkModStatus().merge(super.getModdedStatus());", "return super.getModdedStatus();"),
     ("	public boolean publishServer(@Nullable GameType v0, boolean v1, int v2) {\n", "	public boolean publishServer(@Nullable GameType v0, boolean v1, int v2) {\n		if (this.minecraft == null) {\n			return false; // a browser can't open a port, Realms do this\n		}\n\n"))

# --- the Chromium tag, and data for Players & Bans
edit("net/minecraft/client/gui/components/PlayerTabOverlay",
     ("	public Component getNameForDisplay(PlayerInfo v0) {\n", "	public Component getNameForDisplay(PlayerInfo v0) {\n		return eaglercraftonline.ChromiumTag.tab(v0, this.eoNameForDisplay(v0));\n	}\n\n	private Component eoNameForDisplay(PlayerInfo v0) {\n"))
edit("net/minecraft/client/renderer/entity/EntityRenderer",
     ("			this.renderNameTag(v0, v0.getDisplayName(), v3, v4, v5);",
      "			Component name = v0.getDisplayName();\n			this.renderNameTag(v0, v0 instanceof net.minecraft.world.entity.player.Player p ? eaglercraftonline.ChromiumTag.name(p.getGameProfile().getName(), name) : name, v3, v4, v5);"))
# --- voice chat (Room, voice/, chromium-room.js): its keys, the button on the pause screen, the sign on the screen
edit("net/minecraft/client/Options",
     ("	public final KeyMapping[] keyMappings = ArrayUtils.addAll(\n", "	public final KeyMapping keyVoice = new KeyMapping(\"Voice Chat\", 86, \"key.categories.misc\");\n	public final KeyMapping keyTalk = new KeyMapping(\"Push to Talk\", 71, \"key.categories.misc\");\n	public final KeyMapping[] keyMappings = ArrayUtils.addAll(\n"),
     ("			this.keyAdvancements\n", "			this.keyAdvancements,\n			this.keyVoice,\n			this.keyTalk\n"))
edit("net/minecraft/client/Minecraft",
     ("		this.keyboardHandler.tick();\n", "		this.keyboardHandler.tick();\n		eaglercraftonline.Room.keys();\n"))
edit("net/minecraft/client/gui/Gui",
     ("			this.chat.render(v0, this.tickCount, v28, v29);\n", "			eaglercraftonline.Room.draw(v0);\n			this.chat.render(v0, this.tickCount, v28, v29);\n"))
edit("net/minecraft/client/gui/screens/PauseScreen",
     ("		v0.visitWidgets(this::addRenderableWidget);\n",
      "		v0.visitWidgets(this::addRenderableWidget);\n		this.addRenderableWidget(new eaglercraftonline.voice.VoiceButton(this, this.disconnectButton.getX() + this.disconnectButton.getWidth() + 4, this.disconnectButton.getY() - 24));\n"))
# the tab list also when the player is alone in a world, their own logo is in it
edit("net/minecraft/client/gui/Gui",
     ("			if (!this.minecraft.options.keyPlayerList.isDown()\n				|| this.minecraft.isLocalServer() && this.minecraft.player.connection.getListedOnlinePlayers().size() <= 1 && v27 == null) {\n",
      "			if (!this.minecraft.options.keyPlayerList.isDown()) {\n"))
# the player's own name, with the camera outside (F5), but not in the picture of the inventory
edit("net/minecraft/client/renderer/entity/LivingEntityRenderer",
     ("return Minecraft.renderNames() && v0 != v3.getCameraEntity() && v5", "return Minecraft.renderNames() && (v0 != v3.getCameraEntity() || eaglercraftonline.ChromiumTag.ownHead(v0)) && v5"))
edit("net/minecraft/client/renderer/entity/EntityRenderDispatcher",
     ("		this.shouldRenderShadow = v0;\n", "		this.shouldRenderShadow = v0;\n		eaglercraftonline.ChromiumTag.picture = !v0;\n"))
f = R / "net/minecraft/client/multiplayer/chat/ChatListener.java"
s = f.read_text()
for a, b in (("addMessage(v3);", "addMessage(eaglercraftonline.ChromiumTag.chat(v3, v1.name()));"), ("addMessage(v2, v8, v7);", "addMessage(eaglercraftonline.ChromiumTag.chat(v2, v3), v8, v7);"),
             ("addMessage(v0.decorate(v10), v8, v7);", "addMessage(eaglercraftonline.ChromiumTag.chat(v0.decorate(v10), v3), v8, v7);"), ("addMessage(v0);", "addMessage(eaglercraftonline.ChromiumTag.chat(v0));")):
    if s.count(a) != 1:
        sys.exit("ChatListener: " + a)
    s = s.replace(a, b)
f.write_text(s)
edit("net/minecraft/client/multiplayer/ClientPacketListener",
     ("		this.minecraft.getChatListener().handleSystemMessage(v0.content(), v0.overlay());\n",
      "		if (eaglercraftonline.RealmHost.onSystemChat(v0.content())) {\n			return; // data for Players & Bans\n		}\n\n		this.minecraft.getChatListener().handleSystemMessage(v0.content(), v0.overlay());\n"))

# --- pause menu: Realms instead of LAN (a browser can't open a port), no links to Mojang's pages
s = (R / "net/minecraft/client/gui/screens/PauseScreen.java").read_text()
a, b = s.index("		v1.addChild(\n			this.openLinkButton(\n				SEND_FEEDBACK"), s.index("		v1.addChild(this.openScreenButton(OPTIONS")
s = s[:a] + s[b:]
old = "			v1.addChild(this.openScreenButton(SHARE_TO_LAN, () -> new ShareToLanScreen(this)));"
if s.count(old) != 1:
    sys.exit("PauseScreen")
s = s.replace(old, "			v1.addChild(this.openScreenButton(Component.literal(\"Realms\"), () -> new eaglercraftonline.RealmHostScreen(this)));")
(R / "net/minecraft/client/gui/screens/PauseScreen.java").write_text(s)

# --- Java servers, through the player's Wisp region
# a typed address can be a link, with spaces, or wss:// (B-1301). It was only in the patches once and got lost when they were made anew: everything belongs here
edit("net/minecraft/client/multiplayer/resolver/ServerAddress",
     ("				HostAndPort v1 = HostAndPort.fromString(v0).withDefaultPort(25565);\n", "				HostAndPort v1 = HostAndPort.fromString(" + HOSTED + "WispTcp.address(v0)).withDefaultPort(25565);\n"),
     ("			HostAndPort v1 = HostAndPort.fromString(v0);\n", "			HostAndPort v1 = HostAndPort.fromString(" + HOSTED + "WispTcp.address(v0));\n"))
edit("net/minecraft/client/multiplayer/resolver/ServerNameResolver",
     ("	public Optional<ResolvedServerAddress> resolveAddress(ServerAddress v0) {\n",
      "	public Optional<ResolvedServerAddress> resolveAddress(ServerAddress v0) {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return " + HOSTED + "WispTcp.resolve(v0);\n		}\n\n"),
     ("		ServerAddressResolver.SYSTEM, ServerRedirectHandler.createDnsSrvRedirectHandler(), AddressCheck.createFromService()\n",
      "		ServerAddressResolver.SYSTEM, ServerRedirectHandler.EMPTY, " + HOSTED + "EaglerHosted.isActive() ? null : AddressCheck.createFromService()\n"))
edit("net/minecraft/network/Connection",
     ("	public static ChannelFuture connect(InetSocketAddress v0, boolean v1, final Connection v2) {\n",
      "	public static ChannelFuture connect(InetSocketAddress v0, boolean v1, final Connection v2) {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n"
      "			return " + HOSTED + "WispTcp.connect(v0, pipeline -> {\n				Connection.configureSerialization(pipeline, PacketFlow.CLIENTBOUND, v2.bandwidthDebugMonitor);\n"
      "				v2.configurePacketHandler(pipeline);\n			});\n		}\n\n"))
edit("net/minecraft/client/multiplayer/ServerStatusPinger",
     ("	void pingLegacyServer(InetSocketAddress v0, final ServerAddress v1, final ServerData v2) {\n",
      "	void pingLegacyServer(InetSocketAddress v0, final ServerAddress v1, final ServerData v2) {\n		if (" + HOSTED + "EaglerHosted.isActive()) {\n			return; // servers from before 1.7 can't be joined anyway\n		}\n\n"))
edit("com/mojang/blaze3d/platform/NativeImage",
     ("		GlStateManager._getTexImage(3553, v0, this.format.glFormat(), 5121, this.pixels);\n		if (v1 && this.format.hasAlpha()) {",
      "		" + HOSTED + "EaglerHosted.textureWidth = this.getWidth();\n		GlStateManager._getTexImage(3553, v0, this.format.glFormat(), 5121, this.pixels);\n		if (v1 && this.format.hasAlpha()) {"))

# --- world files: this memory is only ever used from Java, so it can be ordinary memory
edit("net/minecraft/world/level/chunk/storage/RegionFile",
     # Minecraft looks for a file with an oversized older copy after every single chunk. In a browser that takes longer than the chunk itself.
     # The older copy says whether there is one.
     ("			v10 = () -> Files.deleteIfExists(this.getExternalChunkPath(v0));\n",
      "			boolean eoExternal = false;\n			if (v4 != 0) {\n				ByteBuffer eoOld = ByteBuffer.allocate(5);\n				this.file.read(eoOld, v4 * 4096);\n				eoExternal = eoOld.position() == 5 && isExternalStreamChunk(eoOld.get(4));\n			}\n\n			v10 = eoExternal ? () -> Files.deleteIfExists(this.getExternalChunkPath(v0)) : () -> {\n			};\n"),
     ("ByteBuffer.allocateDirect(1)", "ByteBuffer.allocate(1)"), ("ByteBuffer.allocateDirect(8192)", "ByteBuffer.allocate(8192)"))

# --- the world runs in a worker of its own (WorldHost), the page talks to it (WorldClient)
WC = HOSTED + "WorldClient"
edit("net/minecraft/client/Minecraft",
     ("			v0.saveDataTag(v2.registries().compositeAccess(), v2.worldData());\n			Services v5",
      "			v0.saveDataTag(v2.registries().compositeAccess(), v2.worldData());\n			if (" + HOSTED + "EaglerHosted.isActive()) {\n"
      "				v2.close();\n				v0.close(); // from here the worker has the world\n				this.eoLoadWorld(v0.getLevelId(), v3, v4);\n				return;\n			}\n\n			Services v5"),
     ("	public void doWorldLoad(", """	private void eoLoadWorld(String level, boolean isNew, Instant began) {
		if (isNew) {
			WH.markNew(this.levelSource.getBaseDir().resolve(level));
		}

		WC.start(level);
		this.isLocalServer = true;
		this.updateReportEnvironment(ReportEnvironment.local());
		Screen wait = null;
		while (!WC.ready() || this.overlay != null) {
			if (WC.progress() != null && !(wait instanceof LevelLoadingScreen)) {
				wait = new LevelLoadingScreen(WC.progress());
				this.setScreen(wait);
			} else if (wait == null) {
				wait = new GenericDirtMessageScreen(Component.translatable("selectWorld.data_read"));
				this.setScreen(wait);
			}

			wait.tick();
			this.runTick(false);
			this.handleDelayedCrash();
				String crash = WC.takeCrash();
			if (crash != null) {
				WC.finish(() -> {
				});
				this.isLocalServer = false;
				this.setScreen(new eaglercraftonline.WorldCrashedScreen(crash));
				return;
			}
		}

		Duration took = Duration.between(began, Instant.now());
		Connection c = WC.connect();
		c.initiateServerboundPlayConnection("local", 0, new ClientHandshakePacketListenerImpl(c, this, null, null, isNew, took, text -> {}));
		c.send(new ServerboundHelloPacket(this.getUser().getName(), this.getUser().getProfileId()));
		this.pendingConnection = c;
	}

	public void doWorldLoad(""".replace("WC.", WC + ".").replace("WH.", HOSTED + "WorldHost.")),
     ("			this.updateScreenAndTick(v0);\n			if (this.level != null) {\n				if (v2 != null) {",
      "			this.updateScreenAndTick(v0);\n			" + WC + ".finish(() -> {\n				this.runTick(false);\n				this.handleDelayedCrash();\n			});\n			if (this.level != null) {\n				if (v2 != null) {"),
     ("	private void emergencySave() {\n", "	private void emergencySave() {\n		if (" + WC + ".active()) {\n			" + WC + ".order(\"stop\"); // the world is in another thread and saves itself\n			return;\n		}\n\n"),
     ("		return this.isLocalServer && this.singleplayerServer != null;", "		return this.isLocalServer && (this.singleplayerServer != null || " + WC + ".active());"),
     ("			&& !this.singleplayerServer.isPublished()\n			&& !eaglercraftonline", "			&& !eaglercraftonline"),
     ("			boolean v1 = this.hasSingleplayerServer() && !this.singleplayerServer.isPublished();", "			boolean v1 = this.hasSingleplayerServer() && !eaglercraftonline.RealmHost.isHosting();"),
     ("		return v0 != null && !v0.isPublished();", "		return " + WC + ".active() && !eaglercraftonline.RealmHost.isHosting() || v0 != null && !v0.isPublished();"),
     ("		eaglercraftonline.EaglercraftOnline.frame();\n", "		" + WC + ".pump();\n		eaglercraftonline.EaglercraftOnline.frame();\n"))
edit("net/minecraft/client/gui/screens/PauseScreen",
     ("if (this.minecraft.hasSingleplayerServer() && !this.minecraft.getSingleplayerServer().isPublished()) {", "if (this.minecraft.hasSingleplayerServer()) {"))
edit("net/minecraft/client/gui/screens/social/SocialInteractionsScreen",
     ("v2 = v0.getSingleplayerServer().getMotd();", "v2 = \"Realm\";"))
edit("net/minecraft/client/renderer/GameRenderer",
     ("				if (v1 != null && !v1.isStopped()) {\n					v1.getWorldScreenshotFile().ifPresent(",
      "				if (" + WC + ".active()) {\n					java.util.Optional.of(" + WC + ".icon()).ifPresent("))
# the area around the spawn point that is made before a world opens and stays loaded: 2 chunks, as in 1.20.5 and later
for name in ("net/minecraft/server/MinecraftServer", "net/minecraft/server/level/ServerLevel"):
    f = R / (name + ".java")
    s = f.read_text()
    n = s.count(", 11, Unit.INSTANCE)")
    if not n:
        sys.exit(name + " spawn radius")
    f.write_text(s.replace(", 11, Unit.INSTANCE)", ", 2, Unit.INSTANCE)").replace("getTickingGenerated() != 441", "getTickingGenerated() < 9"))
# --- first settings for a weak school laptop, as in 26.2. What a player changes is kept.
f = R / "net/minecraft/client/Options.java"
s = f.read_text()
for a, b in (("			v2 ? 12 : 8,\n			v0x -> Minecraft.getInstance().levelRenderer.needsUpdate()", "			6,\n			v0x -> Minecraft.getInstance().levelRenderer.needsUpdate()"),
             ("			v2 ? 12 : 8,\n			v0x -> {}", "			5,\n			v0x -> {}"),
             ("		GraphicsStatus.FANCY,\n		v0x -> {}", "		GraphicsStatus.FAST,\n		v0x -> {}"),
             ("		CloudStatus.FANCY,\n		v0x -> {", "		CloudStatus.FAST,\n		v0x -> {"),
             ("		Codec.intRange(10, 260),\n		120,", "		Codec.intRange(10, 260),\n		260,")):
    if s.count(a) != 1:
        sys.exit("Options: " + a)
    s = s.replace(a, b)
f.write_text(s)
edit("net/minecraft/server/level/ServerLevel",
     (".sorted(Comparator.comparing(Entry::getIntValue).reversed())", ".sorted(Comparator.<Entry<String>>comparingInt(Entry::getIntValue).reversed())"))

# --- no black flashes: the game wipes the screen before it draws the next picture somewhere else. A page may show the screen in between,
# whenever drawing has to wait for another thread. The finished picture covers all of it, so nothing has to be wiped.
edit("net/minecraft/client/Minecraft",
     ("		RenderSystem.clear(16640, ON_OSX);\n		this.mainRenderTarget.bindWrite(true);\n", "		if (!" + HOSTED + "EaglerHosted.isActive()) {\n			RenderSystem.clear(16640, ON_OSX);\n		}\n\n		this.mainRenderTarget.bindWrite(true);\n"))

# --- animated textures: sending all of them every tick took 89% of the time, even in the menu
edit("net/minecraft/client/renderer/texture/TextureAtlasSprite",
     ("	public float getU0() {\n", "	private int eoWorld;\n\n	/** Something in this world shows this texture, so its animation has to move. */\n	public void eoUse() {\n		this.eoWorld = " + HOSTED + "EaglerHosted.world;\n	}\n\n	public float getU0() {\n		this.eoUse();\n"),
     ("				v0.tickAndUpload(TextureAtlasSprite.this.x, TextureAtlasSprite.this.y);",
      "				boolean seen = TextureAtlasSprite.this.eoWorld == " + HOSTED + "EaglerHosted.world;\n				v0.tickAndUpload(seen ? TextureAtlasSprite.this.x : -1, TextureAtlasSprite.this.y);"))
edit("net/minecraft/client/renderer/texture/SpriteContents",
     ("				if (vw3 != vw4) {", "				if (vw3 != vw4 && vw0 >= 0) { // below 0: not in use"),
     ("			} else if (this.interpolationData != null) {", "			} else if (this.interpolationData != null && vw0 >= 0) {"))
edit("net/minecraft/client/renderer/texture/TextureAtlas",
     ("	public void cycleAnimationFrames() {\n", "	public void cycleAnimationFrames() {\n		if (this.location == LOCATION_BLOCKS && net.minecraft.client.Minecraft.getInstance().level == null) {\n			return; // no blocks in the menu\n		}\n\n"))
edit("com/mojang/blaze3d/vertex/VertexConsumer",
     ("		float[] v9 = new float[]{v2[0], v2[1], v2[2], v2[3]};\n", "		v1.getSprite().eoUse();\n		float[] v9 = new float[]{v2[0], v2[1], v2[2], v2[3]};\n"))
s = (R / "net/minecraft/client/renderer/block/LiquidBlockRenderer.java").read_text()
import re
m = re.search(r"\n\t\tTextureAtlasSprite\[\] (\w+) = [^\n]+;\n", s)
s = s[:m.end()] + f"\n		for (TextureAtlasSprite sprite : {m[1]}) {{\n			sprite.eoUse();\n		}}\n\n" + s[m.end():]
(R / "net/minecraft/client/renderer/block/LiquidBlockRenderer.java").write_text(s)
edit("net/minecraft/client/Minecraft", ("	private void updateLevelInEngines(@Nullable ClientLevel v0) {\n", "	private void updateLevelInEngines(@Nullable ClientLevel v0) {\n		" + HOSTED + "EaglerHosted.world++;\n"))

# --- saving: files stay in memory while they are open (TMemoryFileChannel), so an autosave has to write them out too
edit("net/minecraft/world/level/chunk/storage/IOWorker",
     ("	protected IOWorker(Path v0, boolean v1, String v2) {\n", """	private static final java.util.Set<IOWorker> OPEN = new java.util.LinkedHashSet<>();

	/** Writes every open world file that changed to the browser's storage, after what is still waiting. */
	public static void eoKeepAll() {
		for (IOWorker worker : java.util.List.copyOf(OPEN)) {
			worker.synchronize(true);
		}
	}

	protected IOWorker(Path v0, boolean v1, String v2) {
		OPEN.add(this);
"""),
     ("		if (this.shutdownRequested.compareAndSet(false, true)) {\n", "		if (this.shutdownRequested.compareAndSet(false, true)) {\n			OPEN.remove(this);\n"),
     ("				LOGGER.warn(\"Failed to synchronize chunks\", (Throwable)var2x);\n", "				LOGGER.warn(\"Failed to synchronize chunks\", (Throwable)var2x);\n				" + HOSTED + "WorldHost.notSaved(var2x);\n"),
     ("				LOGGER.error(\"Failed to close storage\", (Throwable)var2);\n", "				LOGGER.error(\"Failed to close storage\", (Throwable)var2);\n				" + HOSTED + "WorldHost.notSaved(var2);\n"))
# an open region file is in the memory as a whole, up to 10 MB
edit("net/minecraft/world/level/chunk/storage/RegionFileStorage",
     ("this.regionCache.size() >= 256", "this.regionCache.size() >= 12"))
edit("net/minecraft/server/MinecraftServer",
     ("			var4 = this.saveAllChunks(v0, v1, v2);\n", "			var4 = this.saveAllChunks(v0, v1, v2);\n			net.minecraft.world.level.chunk.storage.IOWorker.eoKeepAll();\n"),
     ("	private int ticksUntilAutosave = 6000;", "	private int ticksUntilAutosave = 900;"),
     ("		int v3 = 300;\n		return Math.max(100, (int)(v1 * 300.0F));", "		return Math.max(100, (int)(v1 * 45.0F)); // every 45 seconds instead of 5 minutes: a tab can be gone at any moment"))

# --- the name can change in Edit Profile or Accounts after the game has started
edit("net/minecraft/client/Minecraft",
     ("new GameProfile(this.user.getProfileId(), this.user.getName())", "new GameProfile(this.getUser().getProfileId(), this.getUser().getName())"),
     ("	public User getUser() {\n		return this.user;", "	public User getUser() {\n		return " + HOSTED + "EaglerHosted.isActive() ? eaglercraftonline.EaglercraftOnlineAccounts.user(this.user) : this.user;"))

# --- skins: your own from Edit Profile, those of others through the tunnel
edit("net/minecraft/client/resources/SkinManager",
     ("	public Supplier<PlayerSkin> lookupInsecure(GameProfile v0) {\n", "	private static boolean eoIsMe(GameProfile v0) {\n		return " + HOSTED + "EaglerHosted.isActive() && net.minecraft.client.Minecraft.getInstance().isLocalPlayer(v0.getId());\n	}\n\n	public Supplier<PlayerSkin> lookupInsecure(GameProfile v0) {\n		if (eoIsMe(v0)) {\n			return net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile::getPlayerSkin;\n		}\n\n"),
     ("	public PlayerSkin getInsecureSkin(GameProfile v0) {\n", "	public PlayerSkin getInsecureSkin(GameProfile v0) {\n		if (eoIsMe(v0)) {\n			return net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile.getPlayerSkin();\n		}\n\n"))
edit("net/minecraft/client/renderer/texture/HttpTexture",
     ("				this.future = CompletableFuture.runAsync(() -> {\n", """				this.future = CompletableFuture.runAsync(() -> {
					if (net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.isActive()) {
						byte[] png = net.lax1dude.eaglercraft.v1_8.minecraft.WispTcp.texture(this.urlString);
						if (png == null) {
							return;
						}

						if (this.file != null) {
							try {
								FileUtils.writeByteArrayToFile(this.file, png);
							} catch (IOException var8) {
								LOGGER.warn("Could not keep a skin for later: {}", var8.toString());
							}
						}

						Minecraft.getInstance().execute(() -> {
							NativeImage image = this.load(new java.io.ByteArrayInputStream(png));
							if (image != null) {
								this.loadCallback(image);
							}
						});
						return;
					}

"""))
edit("net/minecraft/client/multiplayer/PlayerInfo",
     ("		Minecraft v1 = Minecraft.getInstance();\n		SkinManager v2 = v1.getSkinManager();\n", "		Minecraft v1 = Minecraft.getInstance();\n		SkinManager v2 = v1.getSkinManager();\n		if (" + HOSTED + "EaglerHosted.isActive()) { // signatures can't be checked here, and a skin is only a picture\n			return v2.lookupInsecure(v0);\n		}\n\n"))
edit("net/minecraft/client/Minecraft",
     ("		return v0.equals(this.getUser().getProfileId());", "		return v0.equals(this.getUser().getProfileId())\n			|| this.getConnection() != null && v0.equals(this.getConnection().getLocalGameProfile().getId()); // servers may give another id"))

# --- what players picked in the launcher's Wardrobe: skin, cape and hat (ChromiumLook, Hats, chromium-look.js)
edit("net/minecraft/client/multiplayer/PlayerInfo",
     ("		return this.skinLookup.get();", "		return eaglercraftonline.ChromiumLook.of(this.profile, this.skinLookup.get());"))
edit("net/minecraft/client/model/geom/ModelPart",
     ("	public void setPos(float v0, float v1, float v2) {\n", "	public void eoAdd(String v0, ModelPart v1) {\n		this.children.put(v0, v1);\n	}\n\n	public void setPos(float v0, float v1, float v2) {\n"))
edit("net/minecraft/client/model/PlayerModel",
     ("	private final boolean slim;\n", "	private final boolean slim;\n	public final eaglercraftonline.Hats.Hat eoHat;\n"),
     ("		this.slim = v1;\n", "		this.slim = v1;\n		this.eoHat = eaglercraftonline.Hats.on(this.head);\n"))
edit("net/minecraft/client/renderer/entity/EntityRenderer",  # the name floats over the hat
     ("v0.getNameTagOffsetY();", "v0.getNameTagOffsetY() + eaglercraftonline.ChromiumLook.lift(v0);"))
edit("net/minecraft/client/renderer/entity/player/PlayerRenderer",
     ("	private void setModelProperties(AbstractClientPlayer v0) {\n		PlayerModel<AbstractClientPlayer> v1 = this.getModel();\n", "	private void setModelProperties(AbstractClientPlayer v0) {\n		PlayerModel<AbstractClientPlayer> v1 = this.getModel();\n		eaglercraftonline.Hats.show(v1, this.getTextureLocation(v0), v0);\n"))

# --- chunks are built by a thread of their own, in Rust, and drawn a region at a time (Terrain, TerrainTables, terrain/)
DISPATCH = "net/minecraft/client/renderer/chunk/SectionRenderDispatcher"
edit(DISPATCH,
     ("		private final Map<RenderType, VertexBuffer> buffers = RenderType.chunkBufferLayers()\n", "		/** Its number for the chunk thread, -1: the game builds chunks itself. */\n		public final int eoSlot = eaglercraftonline.Terrain.slot(this);\n		private final Map<RenderType, VertexBuffer> buffers = eaglercraftonline.Terrain.active() ? Map.of() : RenderType.chunkBufferLayers()\n"),
     ("			this.origin.set(vw0, vw1, vw2);\n", "			this.origin.set(vw0, vw1, vw2);\n			eaglercraftonline.Terrain.moved(this.eoSlot, vw0, vw1, vw2);\n"),
     ("			this.buffers.values().forEach(VertexBuffer::close);\n", "			this.buffers.values().forEach(VertexBuffer::close);\n			eaglercraftonline.Terrain.release(this);\n"),
     ("		public boolean resortTransparency(RenderType vw0, SectionRenderDispatcher vw1) {\n", """		/** The thread has built this section: what can be seen through it, and which layers have something in them. */
		public void eoDone(long sides, int layers, List<BlockEntity> all, List<BlockEntity> far) {
			SectionRenderDispatcher.CompiledSection c = new SectionRenderDispatcher.CompiledSection();
			if (sides == (1L << 36) - 1) {
				c.visibilitySet.setAll(true);
			} else {
				for (int i = 0; i < 36; i++) {
					if ((sides >> i & 1L) != 0L) {
						c.visibilitySet.set(Direction.from3DDataValue(i / 6), Direction.from3DDataValue(i % 6), true);
					}
				}
			}

			for (int i = 0; i < 5; i++) {
				if ((layers >> i & 1) != 0) {
					c.hasBlocks.add(eaglercraftonline.Terrain.layer(i));
				}
			}

			this.eoDone(c, all, far);
		}

		private void eoDone(SectionRenderDispatcher.CompiledSection c, List<BlockEntity> all, List<BlockEntity> far) {
			c.renderableBlockEntities.addAll(all);
			if (!far.isEmpty() || !this.globalBlockEntities.isEmpty()) {
				this.updateGlobalBlockEntities(far);
			}

			this.compiled.set(c);
			this.initialCompilationCancelCount.set(0);
			SectionRenderDispatcher.this.renderer.addRecentlyCompiledSection(this);
		}

		/** A section with models that only the game can build (from mods). */
		public void eoBuildHere() {
			SectionRenderDispatcher.RenderSection.RebuildTask task = (SectionRenderDispatcher.RenderSection.RebuildTask)this.createCompileTask(new RenderRegionCache());
			Vec3 from = SectionRenderDispatcher.this.getCameraPosition();
			SectionBufferBuilderPack pack = SectionRenderDispatcher.this.fixedBuffers;
			SectionRenderDispatcher.RenderSection.RebuildTask.CompileResults r = task.compile((float)from.x, (float)from.y, (float)from.z, pack);
			SectionRenderDispatcher.CompiledSection c = new SectionRenderDispatcher.CompiledSection();
			c.visibilitySet = r.visibilitySet;
			int[] size = new int[6];
			byte[] data = new byte[0];
			for (int i = 0; i < 5; i++) {
				BufferBuilder.RenderedBuffer b = r.renderedLayers.get(eaglercraftonline.Terrain.layer(i));
				if (b != null) {
					java.nio.ByteBuffer v = b.vertexBuffer();
					size[i] = v.remaining();
					int at = data.length;
					data = java.util.Arrays.copyOf(data, at + size[i]);
					v.get(data, at, size[i]);
					c.hasBlocks.add(eaglercraftonline.Terrain.layer(i));
					b.release();
				}
			}

			eaglercraftonline.Terrain.own(this.eoSlot, size, data);
			this.eoDone(c, r.blockEntities, r.globalBlockEntities);
		}

		public boolean resortTransparency(RenderType vw0, SectionRenderDispatcher vw1) {
			if (this.eoSlot >= 0) {
				return eaglercraftonline.Terrain.resort(this.eoSlot);
			}

"""),
     ("		return this.toBatchCount == 0 && this.toUpload.isEmpty();\n", "		return this.toBatchCount == 0 && this.toUpload.isEmpty() && eaglercraftonline.Terrain.idle();\n"),
     ("		return String.format(Locale.ROOT, \"pC: %03d, pU: %02d, aB: %02d\",", "		return eaglercraftonline.Terrain.active() ? eaglercraftonline.Terrain.stats() : String.format(Locale.ROOT, \"pC: %03d, pU: %02d, aB: %02d\","))
edit("net/minecraft/client/renderer/LevelRenderer",
     ("		this.level = v0;\n		if (v0 != null) {\n			this.allChanged();\n", "		this.level = v0;\n		eaglercraftonline.Terrain.world(v0);\n		if (v0 != null) {\n			this.allChanged();\n"),
     ("			this.graphicsChanged();\n			this.level.clearTintCaches();\n", "			this.graphicsChanged();\n			this.level.clearTintCaches();\n			eaglercraftonline.Terrain.everything();\n"),
     ("		this.minecraft.getProfiler().push(\"populate_sections_to_compile\");\n", "		if (eaglercraftonline.Terrain.frame(this.visibleSections, v0.getPosition())) {\n			return;\n		}\n\n		this.minecraft.getProfiler().push(\"populate_sections_to_compile\");\n"),
     ("		while (v15 ? v16.hasNext() : v16.hasPrevious()) {\n", "		boolean eoDrawn = eaglercraftonline.Terrain.draw(v0, v2, v3, v4);\n		while (!eoDrawn && (v15 ? v16.hasNext() : v16.hasPrevious())) {\n"))
edit("net/minecraft/world/level/lighting/LightEngine",
     ("		return this.storage.getDataLayerData(v0.asLong());\n	}\n", "		return this.storage.getDataLayerData(v0.asLong());\n	}\n\n	/** What the game shows now, not what waits to be worked in. */\n	public DataLayer eoShown(long v0) {\n		return this.storage.getDataLayer(v0, false);\n	}\n"))
edit("net/minecraft/client/multiplayer/ClientLevel",
     ("	public void unload(LevelChunk v0) {\n", "	public void unload(LevelChunk v0) {\n		eaglercraftonline.Terrain.unload(v0.getPos().x, v0.getPos().z);\n"))
edit("net/minecraft/world/level/chunk/LevelChunkSection",
     ("	public BlockState setBlockState(int v0, int v1, int v2, BlockState v3, boolean v4) {\n", "	/** Goes up when a block changes, so the chunk thread gets the new ones. */\n	public int eoVersion;\n\n	public BlockState setBlockState(int v0, int v1, int v2, BlockState v3, boolean v4) {\n		this.eoVersion++;\n"),
     ("	public void read(FriendlyByteBuf v0) {\n", "	public void read(FriendlyByteBuf v0) {\n		this.eoVersion++;\n"))
edit("net/minecraft/world/level/chunk/PalettedContainer",
     ("v2x -> v2x.pack(v0, v2));", "v2x -> ((PalettedContainerRO<T>)v2x).pack(v0, v2));"),
     ("	private volatile PalettedContainer.Data<T> data;\n", "	private volatile PalettedContainer.Data<T> data;\n\n	public BitStorage eoStorage() {\n		return this.data.storage();\n	}\n\n	public Palette<T> eoPalette() {\n		return this.data.palette();\n	}\n\n"))
edit("net/minecraft/client/resources/model/WeightedBakedModel",
     ("	private final List<WeightedEntry.Wrapper<BakedModel>> list;\n", "	private final List<WeightedEntry.Wrapper<BakedModel>> list;\n\n	public List<WeightedEntry.Wrapper<BakedModel>> eoVariants() {\n		return this.list;\n	}\n\n"))
edit("net/minecraft/client/resources/model/MultiPartBakedModel",
     ("	private final List<Pair<Predicate<BlockState>, BakedModel>> selectors;\n", "	private final List<Pair<Predicate<BlockState>, BakedModel>> selectors;\n\n	public List<Pair<Predicate<BlockState>, BakedModel>> eoSelectors() {\n		return this.selectors;\n	}\n\n"))

# --- the look around for particles, 20 times a second
edit("net/minecraft/client/multiplayer/ClientLevel",
     ("		FluidState v11 = this.getFluidState(v6);\n		if (!v11.isEmpty()) {\n			v11.animateTick(", "		FluidState v11 = v10.getFluidState();\n		if (!v11.isEmpty()) {\n			v11.animateTick("),
     ("		if (!v10.isCollisionShapeFullBlock(this, v6)) {\n", "		if (!v10.isCollisionShapeFullBlock(this, v6) && eaglercraftonline.AirParticles.maybe(this, v6)) {\n"))
# --- biome colors: every place is asked once (TintMemo)
edit("net/minecraft/client/multiplayer/ClientLevel",
     ("				int v9 = v1.getColor(", "				int v9 = eaglercraftonline.TintMemo.at(v1, v8) ? eaglercraftonline.TintMemo.color : v1.getColor("),
     ("				v4 += (v9 & 0xFF0000) >> 16;\n", "				eaglercraftonline.TintMemo.put(v9);\n				v4 += (v9 & 0xFF0000) >> 16;\n"))
edit("net/minecraft/client/color/block/BlockTintCache",
     ("	public void invalidateForChunk(int v0, int v1) {\n", "	public void invalidateForChunk(int v0, int v1) {\n		eaglercraftonline.TintMemo.forget();\n"),
     ("	public void invalidateAll() {\n", "	public void invalidateAll() {\n		eaglercraftonline.TintMemo.forget();\n"))
# --- a browser can't look for worlds on the local network
edit("net/minecraft/client/gui/screens/multiplayer/ServerSelectionList",
     ("		this.clearEntries();\n		this.onlineServers.forEach(v1 -> this.addEntry(v1));\n		this.addEntry(this.lanHeader);\n", """		ServerSelectionList.Entry selected = this.getSelected();
		this.clearEntries();
		this.eoLoadTop();
		if (!this.eoTop.isEmpty()) { // Top Servers come from us, above your own
			this.addEntry(new ServerSelectionList.EoHeader("Top servers", 0xFFFFC54A, "Picked by Eaglercraft Online", false));
			this.eoTop.forEach(v1 -> this.addEntry(v1));
			this.addEntry(new ServerSelectionList.EoHeader("Your servers", 0xFFE6E6E6, null, this.onlineServers.isEmpty()));
		}

		this.onlineServers.forEach(v1 -> this.addEntry(v1));
		if (selected != null && this.children().contains(selected)) {
			this.setSelected(selected);
		}
"""),
     ("	private void refreshEntries() {\n", """	private final List<ServerSelectionList.OnlineServerEntry> eoTop = Lists.newArrayList();
	private String eoTopKey = "";

	private boolean eoLoadTop() {
		StringBuilder key = new StringBuilder();
		List<String[]> list = eaglercraftonline.EaglercraftOnlineNet.topServers();
		list.forEach(v0 -> key.append(v0[0]).append('\\t').append(v0[1]).append('\\n'));
		if (key.toString().equals(this.eoTopKey)) {
			return false;
		}

		this.eoTopKey = key.toString();
		this.eoTop.clear();
		list.forEach(v0 -> this.eoTop.add(new ServerSelectionList.OnlineServerEntry(this.screen, new ServerData(v0[0], v0[1], ServerData.Type.OTHER), true)));
		return true;
	}

	/** Every tick: picks up a changed list of Top Servers. */
	public void eoTick() {
		if (this.eoLoadTop()) {
			this.refreshEntries();
		}
	}

	private void refreshEntries() {
"""),
     ("	public class OnlineServerEntry extends ServerSelectionList.Entry {\n", """	static final class EoHeader extends ServerSelectionList.Entry {
		private final String text;
		private final int color;
		@Nullable
		private final String note;
		private final boolean empty;

		EoHeader(String text, int color, @Nullable String note, boolean empty) {
			this.text = text;
			this.color = color;
			this.note = note;
			this.empty = empty;
		}

		@Override
		public void render(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered, float partial) {
			net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
			int x = left + 2, right = left + width - 4, y = this.empty ? top + 4 : top + height - 14;
			g.drawString(font, this.text, x, y, this.color);
			int end = right;
			if (this.note != null) {
				end = right - font.width(this.note);
				g.drawString(font, this.note, end, y, 0xFF7F7F86);
				end -= 6;
			}

			int start = x + font.width(this.text) + 6;
			if (end > start) {
				g.fill(start, y + 4, end, y + 5, 0x40FFFFFF);
			}

			if (this.empty) {
				g.drawString(font, "Servers you add show up here.", x, y + 13, 0xFF8A8A92);
			}
		}

		@Override
		public boolean mouseClicked(double x, double y, int button) {
			return false;
		}

		@Override
		public Component getNarration() {
			return Component.literal(this.text);
		}
	}

	public class OnlineServerEntry extends ServerSelectionList.Entry {
		/** A Top Server: not the player's own, so it can't be edited, moved or deleted. */
		public final boolean pinned;

"""),
     ("		protected OnlineServerEntry(JoinMultiplayerScreen vw1, ServerData vw2) {\n", """		private int eoPlace() {
			return ServerSelectionList.this.onlineServers.indexOf(this);
		}

		protected OnlineServerEntry(JoinMultiplayerScreen vw1, ServerData vw2) {
			this(vw1, vw2, false);
		}

		protected OnlineServerEntry(JoinMultiplayerScreen vw1, ServerData vw2, boolean pinned) {
			this.pinned = pinned;
"""),
     ("				if (vw1 > 0) {\n", "				if (this.eoPlace() > 0) {\n"),
     ("				if (vw1 < this.screen.getServers().size() - 1) {\n", "				if (!this.pinned && this.eoPlace() < this.screen.getServers().size() - 1) {\n"),
     ("				int vw4 = vw3.children().indexOf(this);\n", "				int vw4 = this.eoPlace();\n"),
     ("			ServerSelectionList.Entry vw2 = this.screen.serverSelectionList.children().get(vw1);\n", "			ServerSelectionList.Entry vw2 = this.screen.serverSelectionList.onlineServers.get(vw1);\n"),
     ("				int vw5 = this.screen.serverSelectionList.children().indexOf(this);\n", "				int vw5 = this.eoPlace();\n"),
     ("				if (vw3 < 16.0 && vw4 > 16.0 && vw5 < ", "				if (!this.pinned && vw3 < 16.0 && vw4 > 16.0 && vw5 < "))
edit("net/minecraft/client/gui/screens/multiplayer/JoinMultiplayerScreen",
     ("				this.lanServerDetector = new LanServerDetection.LanServerDetector(this.lanServerList);\n				this.lanServerDetector.start();\n",
      "				if (!" + HOSTED + "EaglerHosted.isActive()) {\n					this.lanServerDetector = new LanServerDetection.LanServerDetector(this.lanServerList);\n					this.lanServerDetector.start();\n				}\n"),
     ("		this.pinger.tick();\n", "		this.serverSelectionList.eoTick();\n		this.pinger.tick();\n"),
     ("		v5.arrangeElements();\n", "		this.addRenderableWidget(new eaglercraftonline.RegionsScreen.Chip(this));\n		v5.arrangeElements();\n"),
     ("v0.drawCenteredString(this.font, this.title, this.width / 2, 20, 16777215);", "v0.drawCenteredString(this.font, this.title, Math.max(this.width / 2, 152 + this.font.width(this.title) / 2), 20, 16777215); // next to the Regions chip, not under it"),
     ("!(v0 instanceof ServerSelectionList.LANHeader)", "!(v0 instanceof ServerSelectionList.LANHeader) && !(v0 instanceof ServerSelectionList.EoHeader)"),
     ("			if (v0 instanceof ServerSelectionList.OnlineServerEntry) {\n				this.editButton.active", "			if (v0 instanceof ServerSelectionList.OnlineServerEntry v1 && !v1.pinned) {\n				this.editButton.active"))

# --- worlds go out and come in as .zip files
edit("net/minecraft/world/level/storage/LevelStorageSource",
     ("			Path vw1 = LevelStorageSource.this.getBackupPath();\n",
      "			if (" + HOSTED + "EaglerHosted.isActive()) {\n				return eaglercraftonline.WorldFiles.takeOut(this.levelDirectory.path(), this.levelId, vw0, vw00 -> {\n				});\n			}\n\n			Path vw1 = LevelStorageSource.this.getBackupPath();\n"))
edit("net/minecraft/client/gui/screens/worldselection/EditWorldScreen",
     ("		this.layout.addChild(Button.builder(FOLDER_BUTTON,", "		if (" + HOSTED + "EaglerHosted.isActive()) { // no folders to open here, and a backup is a download\n			this.layout.addChild(Button.builder(Component.literal(\"Export World\"), v1x -> v0.setScreen(new eaglercraftonline.WorkScreen(\"Exporting World\",\n				v2x -> eaglercraftonline.WorldFiles.takeOut(v1.getLevelPath(LevelResource.ROOT), v1.getLevelId(), v1.getLevelId(), v2x), () -> v0.setScreen(this)))).width(200).build());\n			this.layout.addChild(new SpacerElement(200, 20));\n			this.layout.addChild(v6);\n			this.setInitialFocus(v5);\n			this.layout.visitWidgets(v1x -> {\n				AbstractWidget var10000 = this.addRenderableWidget(v1x);\n			});\n			return;\n		}\n\n		this.layout.addChild(Button.builder(FOLDER_BUTTON,"))
edit("net/minecraft/client/gui/screens/worldselection/SelectWorldScreen",
     ("		this.updateButtonStatus(null);\n		this.setInitialFocus(this.searchBox);", """		if (EH.isActive()) {
			Component v1 = Component.literal("Join a Realm").withStyle(net.minecraft.ChatFormatting.UNDERLINE);
			this.addRenderableWidget(new net.minecraft.client.gui.components.PlainTextButton(5, 5, this.font.width(v1), 10, v1,
				v0 -> eaglercraftonline.Screens.realms(this), this.font));
			Component v2 = Component.literal("Import World").withStyle(net.minecraft.ChatFormatting.UNDERLINE);
			this.addRenderableWidget(new net.minecraft.client.gui.components.PlainTextButton(this.width - 5 - this.font.width(v2), 5, this.font.width(v2), 10, v2,
				v0 -> this.minecraft.setScreen(new eaglercraftonline.ImportWorldScreen(this)), this.font));
		}

		this.updateButtonStatus(null);
		this.setInitialFocus(this.searchBox);""".replace("EH.", HOSTED + "EaglerHosted.")))
edit("net/minecraft/client/gui/screens/worldselection/WorldSelectionList",
     ("			CreateWorldScreen.openFresh(this.minecraft, null);\n", """			if (!EH.isActive()) {
				CreateWorldScreen.openFresh(this.minecraft, null);
			} else if (!eoAsked) { // Cancel goes to the list, where a world can be imported
				eoAsked = true;
				this.minecraft.execute(() -> CreateWorldScreen.openFresh(this.minecraft, this.screen));
			}

""".replace("EH.", HOSTED + "EaglerHosted.")),
     ("	private CompletableFuture<List<LevelSummary>> loadLevels() {\n", "	private static boolean eoAsked;\n\n	private CompletableFuture<List<LevelSummary>> loadLevels() {\n"))

# --- packs in .zip files, imported by the player or asked for by a server
f = R / "net/minecraft/server/packs/FilePackResources.java"
s = f.read_text()
for a, b in (("import java.util.zip.ZipEntry;\nimport java.util.zip.ZipFile;\n", "import eaglercraftonline.PackZip;\nimport eaglercraftonline.ZipReader;\n"),
             ("IoSupplier.create(v1, v2)", "v1.open(v2)"), ("IoSupplier.create(v4, v8)", "v4.open(v8)"),
             ("new ZipFile(", "new PackZip("), ("ZipEntry", "ZipReader.Entry"), ("Enumeration<? extends ZipReader.Entry>", "Enumeration<ZipReader.Entry>")):
    if a not in s:
        sys.exit("FilePackResources: " + a)
    s = s.replace(a, b)
s = re.sub(r"\bZipFile\b", "PackZip", s)
f.write_text(s)
edit("net/minecraft/util/HttpUtil",
     ("			v8 = (HttpURLConnection)v1.openConnection(v6);\n			v8.setInstanceFollowRedirects(true);\n			v2.forEach(v8::setRequestProperty);\n			v9 = v8.getInputStream();\n			long v14 = v8.getContentLengthLong();\n",
      "			byte[] all = " + HOSTED + "WispTcp.download(v1.toString(), v5);\n			v9 = new java.io.ByteArrayInputStream(all);\n			long v14 = all.length;\n"))
edit("net/minecraft/client/gui/screens/packs/PackSelectionScreen",
     ("		v0.drawCenteredString(this.font, DRAG_AND_DROP, this.width / 2, 20, 16777215);\n", ""),
     ("		this.watcher = PackSelectionScreen.Watcher.create(v2);\n", "		this.watcher = null; // nothing else can put files there\n"),
     ("			Button.builder(Component.translatable(\"pack.openFolder\"), v0 -> Util.getPlatform().openUri(this.packDir.toUri()))\n				.bounds(this.width / 2 - 154, this.height - 48, 150, 20)\n				.tooltip(Tooltip.create(DIRECTORY_BUTTON_TOOLTIP))\n",
      "			Button.builder(Component.literal(\"Import Pack\"), v0 -> this.minecraft.setScreen(new eaglercraftonline.ImportPackScreen(this, this.packDir)))\n				.bounds(this.width / 2 - 154, this.height - 48, 150, 20)\n"))
edit("net/minecraft/client/gui/screens/OptionsScreen",
     ("		v1.addChild(this.openScreenButton(TELEMETRY, () -> new TelemetryInfoScreen(this, this.options)));\n", ""))
edit("net/minecraft/client/gui/screens/OnlineOptionsScreen", ("		v3.add(v2.realmsNotifications());\n", ""))
edit("net/minecraft/client/gui/screens/inventory/AbstractContainerScreen", # for tests, which click on slots
     ("	protected int leftPos;", "	public int leftPos;"), ("	protected int topPos;", "	public int topPos;"))
edit("net/minecraft/world/level/storage/PrimaryLevelData", # a world nobody has played in yet: no player is not a player at 0, 0, 0
     ("CompoundTag.CODEC.parse(v0.get(\"Player\").orElseEmptyMap()).result().orElse(null)", "CompoundTag.CODEC.parse(v0.get(\"Player\").orElseEmptyMap()).result().filter(v6 -> !v6.isEmpty()).orElse(null)"))
edit("com/mojang/blaze3d/platform/GlStateManager", # a workaround for old Linux drivers: four more calls for every buffer that is deleted
     ("ON_LINUX = Util.getPlatform() == Util.OS.LINUX;", "ON_LINUX = false;"))
edit("net/minecraft/util/thread/BlockableEventLoop", # see GreenExecutor: these two waits took up to 8 ms, thousands of times per world
     ("		Thread.yield();\n		LockSupport.parkNanos(\"waiting for tasks\", 100000L);\n", "		" + HOSTED + "GreenExecutor.waitForTasks(() -> !this.pendingRunnables.isEmpty());\n"))

# --- strongholds: Minecraft searches a place for all 128 of them whenever a world opens, a third of the whole time here.
# Where each one can be is known without the search (it moves them by at most 112 blocks), so only those nearby are searched.
CG = "net/minecraft/world/level/chunk/"
edit(CG + "ChunkGeneratorStructureState",
     ("			List<CompletableFuture<ChunkPos>> v5 = new ArrayList<>(v4);\n", "			List<ChunkGeneratorStructureState.EoRing> v5 = new ArrayList<>(v4);\n"),
     ("					CompletableFuture.supplyAsync(\n						() -> {\n", "					new ChunkGeneratorStructureState.EoRing(\n						v14,\n						v15,\n						() -> {\n"),
     ("						},\n						Util.backgroundExecutor()\n					)\n", "						}\n					)\n"),
     ("""			return Util.sequence(v5).thenApply(v2x -> {
				double v3x = v2.stop().elapsed(TimeUnit.MILLISECONDS) / 1000.0;
				LOGGER.debug("Calculation for {} took {}s", v0, v3x);
				return v2x;
			});
""", "			return v5;\n"),
     ("			Stopwatch v2 = Stopwatch.createStarted(Util.TICKER);\n", ""),
     ("	private CompletableFuture<List<ChunkPos>> generateRingPositions(", """	/** One stronghold: about where it is, and the exact place once somebody needed it. */
	public static final class EoRing {
		final int x;
		final int z;
		private java.util.function.Supplier<ChunkPos> search;
		private ChunkPos exact;

		EoRing(int x, int z, java.util.function.Supplier<ChunkPos> search) {
			this.x = x;
			this.z = z;
			this.search = search;
		}

		synchronized ChunkPos exact() {
			if (this.exact == null) {
				this.exact = this.search.get();
				this.search = null;
			}

			return this.exact;
		}
	}

	/** Is there one exactly in this chunk? */
	public boolean eoIsRing(ConcentricRingsStructurePlacement v0, int x, int z) {
		this.ensureStructuresGenerated();
		for (ChunkGeneratorStructureState.EoRing ring : this.ringPositions.getOrDefault(v0, List.of())) {
			if (Math.abs(ring.x - x) <= 9 && Math.abs(ring.z - z) <= 9) {
				ChunkPos exact = ring.exact();
				if (exact.x == x && exact.z == z) {
					return true;
				}
			}
		}

		return false;
	}

	/** Every one that can be the nearest. */
	public List<ChunkPos> eoNearest(ConcentricRingsStructurePlacement v0, BlockPos from) {
		this.ensureStructuresGenerated();
		List<ChunkGeneratorStructureState.EoRing> rings = this.ringPositions.getOrDefault(v0, List.of());
		double x = from.getX() / 16.0, z = from.getZ() / 16.0, nearest = Double.MAX_VALUE;
		for (ChunkGeneratorStructureState.EoRing ring : rings) {
			nearest = Math.min(nearest, Math.hypot(ring.x - x, ring.z - z));
		}

		List<ChunkPos> out = new ArrayList<>();
		for (ChunkGeneratorStructureState.EoRing ring : rings) {
			if (Math.hypot(ring.x - x, ring.z - z) <= nearest + 26.0) { // each can be 9 chunks further along x and z
				out.add(ring.exact());
			}
		}

		return out;
	}

	private List<ChunkGeneratorStructureState.EoRing> generateRingPositions("""),
     ("			return CompletableFuture.completedFuture(List.of());\n", "			return List.of();\n"),
     ("		CompletableFuture<List<ChunkPos>> v1 = this.ringPositions.get(v0);\n		return v1 != null ? v1.join() : null;", "		List<ChunkGeneratorStructureState.EoRing> v1 = this.ringPositions.get(v0);\n		return v1 != null ? v1.stream().map(ChunkGeneratorStructureState.EoRing::exact).toList() : null;"),
     ("Map<ConcentricRingsStructurePlacement, CompletableFuture<List<ChunkPos>>> ringPositions", "Map<ConcentricRingsStructurePlacement, List<ChunkGeneratorStructureState.EoRing>> ringPositions"))
edit("net/minecraft/world/level/levelgen/structure/placement/ConcentricRingsStructurePlacement",
     ("		List<ChunkPos> v3 = v0.getRingPositionsFor(this);\n		return v3 == null ? false : v3.contains(new ChunkPos(v1, v2));", "		return v0.eoIsRing(this, v1, v2);"))
edit(CG + "ChunkGenerator",
     ("		List<ChunkPos> v6 = v1.getChunkSource().getGeneratorState().getRingPositionsFor(v5);\n", "		List<ChunkPos> v6 = v1.getChunkSource().getGeneratorState().eoNearest(v5, v3);\n"))
# --- a long save reaches the browser's storage piece by piece
edit(CG + "storage/IOWorker",
     ("			this.storage.write(v0, v1.data);\n			v1.result.complete(null);\n", "			this.storage.write(v0, v1.data);\n			v1.result.complete(null);\n			long now = System.currentTimeMillis();\n			if (now - this.eoLastKept > 5000L) {\n				this.storage.flush();\n				this.eoLastKept = System.currentTimeMillis();\n			}\n"),
     ("	private static final java.util.Set<IOWorker> OPEN", "	private long eoLastKept = System.currentTimeMillis();\n	private static final java.util.Set<IOWorker> OPEN"),
     ("		for (IOWorker worker : java.util.List.copyOf(OPEN)) {\n			worker.synchronize(true);\n		}\n",
      "		java.util.List<CompletableFuture<Void>> all = new java.util.ArrayList<>();\n		for (IOWorker worker : java.util.List.copyOf(OPEN)) {\n			all.add(worker.synchronize(true));\n		}\n\n		CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).thenRun(" + HOSTED + "WorldHost::kept);\n"))

# --- the dragon's behaviors: Minecraft makes them by reflection, which only works for classes that TeaVM was told about
PH = "net/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhase"
edit(PH,
     *[(f'create({c}.class, "{n}")', f'create({c}.class, "{n}", {c}::new)') for c, n in (("DragonHoldingPatternPhase", "HoldingPattern"), ("DragonStrafePlayerPhase", "StrafePlayer"), ("DragonLandingApproachPhase", "LandingApproach"), ("DragonLandingPhase", "Landing"), ("DragonTakeoffPhase", "Takeoff"), ("DragonSittingFlamingPhase", "SittingFlaming"), ("DragonSittingScanningPhase", "SittingScanning"), ("DragonSittingAttackingPhase", "SittingAttacking"), ("DragonChargePlayerPhase", "ChargingPlayer"), ("DragonDeathPhase", "Dying"), ("DragonHoverPhase", "Hover"))],
     ("	private final String name;\n", "	private final String name;\n	private final java.util.function.Function<EnderDragon, ? extends DragonPhaseInstance> eoMaker;\n"),
     ("	private EnderDragonPhase(int v0, Class<? extends DragonPhaseInstance> v1, String v2) {\n", "	private EnderDragonPhase(int v0, Class<? extends DragonPhaseInstance> v1, String v2, java.util.function.Function<EnderDragon, ? extends DragonPhaseInstance> maker) {\n		this.eoMaker = maker;\n"),
     ("""		try {
			Constructor<? extends DragonPhaseInstance> v1 = this.getConstructor();
			return v1.newInstance(v0);
		} catch (Exception var3) {
			throw new Error(var3);
		}
""", "		return this.eoMaker.apply(v0);\n"),
     ("""	protected Constructor<? extends DragonPhaseInstance> getConstructor() throws NoSuchMethodException {
		return this.instanceClass.getConstructor(EnderDragon.class);
	}

""", ""),
     ("import java.lang.reflect.Constructor;\n", ""),
     ("create(Class<T> v0, String v1) {", "create(Class<T> v0, String v1, java.util.function.Function<EnderDragon, T> maker) {"),
     ("new EnderDragonPhase<>(phases.length, v0, v1)", "new EnderDragonPhase<>(phases.length, v0, v1, maker)"))

# --- says in the log what a world that stands still is waiting for
edit("net/minecraft/server/level/ServerChunkCache",
     ("			v4.incrementCounter(\"getChunkCacheMiss\");\n			CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> v8 = this.getChunkFutureMainThread(v0, v1, v2, v3);\n			this.mainThreadProcessor.managedBlock(v8::isDone);\n",
      "			v4.incrementCounter(\"getChunkCacheMiss\");\n			CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>> v8 = this.getChunkFutureMainThread(v0, v1, v2, v3);\n			" + HOSTED + "GreenExecutor.times();\n			long eoFrom = System.currentTimeMillis();\n			this.mainThreadProcessor.managedBlock(v8::isDone);\n			long eoWaited = System.currentTimeMillis() - eoFrom;\n			if (eoWaited > 3000L) {\n				org.slf4j.LoggerFactory.getLogger(\"World\").info(\"Waited {} ms for chunk {} {} ({}) in {}: {}\", eoWaited, v0, v1, v2, this.level.dimension().location(), " + HOSTED + "GreenExecutor.times(), new Throwable(\"needed by\"));\n			}\n\n"),
     ("		protected boolean pollTask() {\n", "		public boolean pollTask() {\n"))
# An automatic save skips chunks while something around them is still being made. On a slow computer that can be always, and
# then what was built there is never saved until Save and Quit. A finished chunk can be saved at any time.
edit("net/minecraft/server/level/ChunkMap",
     ("			ChunkAccess v1 = v0.getChunkToSave().getNow(null);\n",
      "			ChunkAccess v1 = v0.getChunkToSave().getNow(null);\n			if (v1 == null) {\n				v1 = v0.getFullChunk();\n				if (v1 == null || v1.isUnsaved()) {\n					" + HOSTED + "WorldHost.busyChunk(v1 != null);\n				}\n			}\n\n"),
     # "save now" (pausing, a hidden tab, every 45 seconds) really means now: Minecraft leaves out chunks it already saved in the last 10 seconds
     ("			this.visibleChunkMap.values().forEach(this::saveChunkIfNeeded);\n		}\n", "			this.chunkSaveCooldowns.clear();\n			// what the players are building first: a browser can be closed before all of it is written\n			java.util.List<ChunkHolder> eoAll = new java.util.ArrayList<>(this.visibleChunkMap.values());\n			eoAll.sort(java.util.Comparator.comparingInt(this::eoFromPlayers));\n			eoAll.forEach(this::saveChunkIfNeeded);\n		}\n"),
     ("	protected void saveAllChunks(boolean v0) {\n", "	private int eoFromPlayers(ChunkHolder v0) {\n		int v1 = Integer.MAX_VALUE;\n\n		for (ServerPlayer v2 : this.level.players()) {\n			v1 = Math.min(v1, v0.getPos().getChessboardDistance(v2.chunkPosition()));\n		}\n\n		return v1;\n	}\n\n	protected void saveAllChunks(boolean v0) {\n"),
     # decompiler: generics
     (")).thenApplyAsync(v1 -> {\n			this.level.getProfiler().incrementCounter(\"chunkLoad\");", ")).<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>thenApplyAsync(v1 -> {\n			this.level.getProfiler().incrementCounter(\"chunkLoad\");"),
     ("v1.<Either>thenApplyAsync(\n				v0x -> v0x.mapLeft(v0xx -> (LevelChunk)v0xx.get(v0xx.size() / 2))", "v1.<Either<LevelChunk, ChunkHolder.ChunkLoadingFailure>>thenApplyAsync(\n				v0x -> v0x.mapLeft(v0xx -> (LevelChunk)v0xx.get(v0xx.size() / 2))"))
# --- the player in this browser can't time out in their own world: the tab may have been in the background for hours
edit("net/minecraft/server/network/ServerCommonPacketListenerImpl",
     ("		if (v0 - this.keepAliveTime >= 15000L) {\n", "		if (v0 - this.keepAliveTime >= 15000L && this.eoIsGuest()) {\n"))

# a chunk that doesn't fit any more: say so, and keep it for the next save
edit(CG + "storage/IOWorker",
     ("			LOGGER.error(\"Failed to store chunk {}\", v0, var4);\n", "			LOGGER.error(\"Failed to store chunk {}\", v0, var4);\n			" + HOSTED + "WorldHost.notSaved(var4);\n"))

# --- chunks from before 1.18 need their edges blended into new ones, and Minecraft looks for them in every chunk around.
# A world that was made here can't have any.
edit(CG + "storage/IOWorker",
     ("	public boolean isOldChunkAround(ChunkPos v0, int v1) {\n", "	public boolean isOldChunkAround(ChunkPos v0, int v1) {\n		if (" + HOSTED + "WorldHost.madeHere()) {\n			return false;\n		}\n\n"))

# --- in the own world the player can't get ahead of the land. Minecraft lets them fly on, and then the whole world stands still
# for every chunk they enter (B-064). Now they wait at the edge until it is there, and the world goes on.
edit("net/minecraft/world/entity/Entity",
     ("	public void move(MoverType v0, Vec3 v1) {\n", "	public void move(MoverType v0, Vec3 v1) {\n		if (this.level().isClientSide && this.isControlledByLocalInstance() && !eaglercraftonline.LandAhead.isThere(this, v1)) {\n			this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.0, 1.0));\n			return;\n		}\n\n"))

# --- without spare time the world keeps up to 2000 finished chunks per dimension only to unload them later. That is hundreds of MB.
edit("net/minecraft/server/level/ChunkMap",
     ("|| this.toDrop.size() > 2000)", "|| this.toDrop.size() > 400)"),
     ("this.unloadQueue.size() - 2000)", "this.unloadQueue.size() - 200)"))

# --- a tab in the background: the world stands still, so the page has to as well, or the player walks and falls on without it
edit("net/minecraft/client/Minecraft",
     ("this.overlay != null && this.overlay.isPauseScreen())\n", "this.overlay != null && this.overlay.isPauseScreen()\n				|| eaglercraftonline.EaglercraftOnline.away())\n"))

# the browser's BufferedInputStream doubles its memory every time a looping sound starts over; after 13 rounds the game crashed (B-807)
edit("net/minecraft/client/sounds/LoopingAudioStream",
     ("import java.io.BufferedInputStream;\n", "import java.io.ByteArrayInputStream;\n"),
     ("	private final BufferedInputStream bufferedInputStream;\n", "	private final ByteArrayInputStream bufferedInputStream;\n"),
     ("		this.bufferedInputStream = new BufferedInputStream(v1);\n		this.bufferedInputStream.mark(Integer.MAX_VALUE);\n",
      "		this.bufferedInputStream = new ByteArrayInputStream(v1.readAllBytes());\n		v1.close();\n"))

# --- client mods (eaglercraftonline/mods): the menu, and what stands on the screen
MODS = "eaglercraftonline.mods.Mods."
edit("net/minecraft/client/Options",  # all keys of ours are in Minecraft's own Controls
     ("	public final KeyMapping[] keyMappings = ArrayUtils.addAll(\n", "	public final KeyMapping keyMods = new KeyMapping(\"Client Mods\", 344, \"key.categories.misc\");\n	public final KeyMapping[] keyMappings = ArrayUtils.addAll(\n"),
     ("			this.keyTalk\n		}),", "			this.keyTalk,\n			this.keyMods\n		}),"))
edit("net/minecraft/client/gui/Gui",
     ("					v0.blitSprite(CROSSHAIR_SPRITE, (this.screenWidth - 15) / 2, (this.screenHeight - 15) / 2, 15, 15);\n",
      f"""					v0.pose().pushPose();
					v0.pose().translate({MODS}CENTERED.x(), {MODS}CENTERED.y(), 0.0);
					if ({MODS}CROSSHAIR.now()) {{
						{MODS}CROSSHAIR.draw(v0, (this.screenWidth - 15) / 2 + 7, (this.screenHeight - 15) / 2 + 7);
						RenderSystem.enableBlend();
						RenderSystem.blendFuncSeparate(
							GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
							GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
							GlStateManager.SourceFactor.ONE,
							GlStateManager.DestFactor.ZERO
						);
					}} else {{
						v0.blitSprite(CROSSHAIR_SPRITE, (this.screenWidth - 15) / 2, (this.screenHeight - 15) / 2, 15, 15);
					}}

					v0.pose().popPose();
"""),
     ("			this.renderHearts(v0, v1, v8, v10, v14, v18, v11, v2, v5, v12, v3);\n", f"			this.renderHearts(v0, v1, v8, v10, v14, v18, v11, v2, v5, v12, v3);\n			if ({MODS}APPLE_SKIN.isOn()) {{\n				{MODS}APPLE_SKIN.health(v0, v1, v8, v10, v14);\n			}}\n\n"),
     ("				v16 -= 10;\n", f"				if ({MODS}APPLE_SKIN.isOn()) {{\n					{MODS}APPLE_SKIN.food(v0, v1, v9, v10);\n					RenderSystem.enableBlend();\n				}}\n\n				v16 -= 10;\n"),
     ("		if (!v1.isEmpty() && !(this.minecraft.screen instanceof EffectRenderingInventoryScreen", f"		if (!{MODS}EFFECTS.isOn() && !v1.isEmpty() && !(this.minecraft.screen instanceof EffectRenderingInventoryScreen"),
     ("		this.renderEffects(v0);\n", f"		this.renderEffects(v0);\n		{MODS}draw(v0, this.screenWidth, this.screenHeight);\n"))
edit("net/minecraft/client/gui/screens/Screen",
     ("		return v1.getTooltipLines(v0.player, v0.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL);\n",
      f"		return {MODS}tooltip(v1, v1.getTooltipLines(v0.player, v0.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL));\n"))
edit("net/minecraft/client/MouseHandler", ("				this.activeButton = v5;\n", f"				{MODS}click(v5);\n				this.activeButton = v5;\n"))
edit("net/minecraft/client/multiplayer/MultiPlayerGameMode", ("		this.ensureHasSentCarriedItem();\n		this.connection.send(ServerboundInteractPacket.createAttackPacket(", f"		this.ensureHasSentCarriedItem();\n		{MODS}REACH.hit(v1);\n		this.connection.send(ServerboundInteractPacket.createAttackPacket("))
edit("net/minecraft/client/multiplayer/ClientPacketListener", ("			switch (v0.getEventId()) {\n				case 21:\n", f"			if (v0.getEventId() == 30) {{\n				{MODS}SHIELD.broke(v1);\n			}}\n\n			switch (v0.getEventId()) {{\n				case 21:\n"))
edit("net/minecraft/client/gui/screens/PauseScreen",
     ("		Component v2 = this.minecraft.isLocalServer() ? RETURN_TO_MENU", "		v1.addChild(Button.builder(Component.literal(\"Client Mods\"), v0x -> this.minecraft.setScreen(new eaglercraftonline.mods.ModsScreen(this))).width(204).build(), 2);\n		Component v2 = this.minecraft.isLocalServer() ? RETURN_TO_MENU"))
edit("net/minecraft/client/gui/screens/TitleScreen",
     ("	@Override\n	public void tick() {\n", """	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (this.minecraft.options.keyMods.matches(key, scan)) {
			this.minecraft.setScreen(new eaglercraftonline.mods.ModsScreen(this));
			return true;
		}

		return super.keyPressed(key, scan, modifiers);
	}

	@Override
	public void tick() {
"""))
edit("net/minecraft/client/renderer/GameRenderer", ("this.minecraft.getToasts().render(", "if (!(this.minecraft.screen instanceof eaglercraftonline.mods.FlatScreen) && !eaglercraftonline.emotes.EmoteWheel.isOpen()) this.minecraft.getToasts().render("))

# --- client mods: what they change in the game itself
edit("net/minecraft/client/Options",
     ('	public final KeyMapping keyMods = new KeyMapping("Client Mods", 344, "key.categories.misc");\n',
      "".join(f'	public final KeyMapping {f} = new KeyMapping("{n}", {k}, "key.categories.misc");\n' for f, n, k in (
          ("keyMods", "Client Mods", 344), ("keyZoom", "Zoom", 67), ("keyHitboxes", "Hitboxes On/Off", -1), ("keyFullbright", "Fullbright On/Off", -1),
          ("keySprintMod", "Toggle Sprint On/Off", -1), ("keySneakMod", "Toggle Sneak On/Off", -1), ("keyFreelook", "Freelook", 342)))),
     ("			this.keyMods\n", "			this.keyMods,\n			this.keyZoom,\n			this.keyHitboxes,\n			this.keyFullbright,\n			this.keySprintMod,\n			this.keySneakMod,\n			this.keyFreelook\n"),
     # Minecraft's two options and the mods are one switch, and the mods do the work
     ('		"key.sneak", OptionInstance.noTooltip(), (v0x, v1x) -> v1x ? MOVEMENT_TOGGLE : MOVEMENT_HOLD, OptionInstance.BOOLEAN_VALUES, false, v0x -> {}\n',
      f'		"key.sneak", OptionInstance.noTooltip(), (v0x, v1x) -> v1x ? MOVEMENT_TOGGLE : MOVEMENT_HOLD, OptionInstance.BOOLEAN_VALUES, false, v0x -> {MODS}option({MODS}SNEAK, v0x)\n'),
     ('		"key.sprint", OptionInstance.noTooltip(), (v0x, v1x) -> v1x ? MOVEMENT_TOGGLE : MOVEMENT_HOLD, OptionInstance.BOOLEAN_VALUES, false, v0x -> {}\n',
      f'		"key.sprint", OptionInstance.noTooltip(), (v0x, v1x) -> v1x ? MOVEMENT_TOGGLE : MOVEMENT_HOLD, OptionInstance.BOOLEAN_VALUES, false, v0x -> {MODS}option({MODS}SPRINT, v0x)\n'),
     ("this.toggleCrouch::get", f"() -> {MODS}SNEAK.toggles()"), ("this.toggleSprint::get", "() -> false"))
edit("net/minecraft/client/KeyMapping",  # Zoom has the same key as the saved hotbars: both are held then, whoever comes first in the map
     ("		if (v2 != null) {\n			v2.setDown(v1);\n		}\n",
      "		if (v2 != null) {\n			v2.setDown(v1);\n		}\n\n		if (v2 != ZOOM && ZOOM != null && ZOOM.key.equals(v0)) {\n			ZOOM.setDown(v1);\n		}\n"),
     ("	public static void resetMapping() {\n		MAP.clear();\n\n		for (KeyMapping v0 : ALL.values()) {\n			MAP.put(v0.key, v0);\n		}\n",
      """	private static KeyMapping ZOOM;

	/** One key does one thing: where somebody uses one of our new keys for something else already, his own choice stays. */
	private static boolean ours(KeyMapping v0) {
		return v0.name.equals("Zoom") || v0.name.equals("Voice Chat") || v0.name.equals("Push to Talk") || v0.name.equals("Emote Wheel");
	}

	public static void resetMapping() {
		MAP.clear();

		for (KeyMapping v0 : ALL.values()) {
			if (ours(v0)) {
				MAP.put(v0.key, v0);
			}
		}

		for (KeyMapping v0 : ALL.values()) {
			if (!ours(v0)) {
				MAP.put(v0.key, v0);
			}
		}
"""),
     ("		ALL.put(v0, this);\n", "		ALL.put(v0, this);\n		if (v0.equals(\"Zoom\")) {\n			ZOOM = this;\n		}\n\n"))
edit("net/minecraft/client/player/LocalPlayer", ("v5 && this.minecraft.options.keySprint.isDown()) {", f"v5 && (this.minecraft.options.keySprint.isDown() || {MODS}SPRINT.isOn())) {{"))
edit("net/minecraft/client/MouseHandler",
     ("			boolean v3 = this.minecraft.options.discreteMouseScroll().get();\n", f"			if ({MODS}ZOOM.wheel(v2)) {{\n				return;\n			}}\n\n			boolean v3 = this.minecraft.options.discreteMouseScroll().get();\n"),
     ("				this.minecraft.player.turn(v7, v8 * v13);\n", f"				if ({MODS}FREELOOK.looking()) {{\n					{MODS}FREELOOK.turn(v7, v8 * v13);\n				}} else {{\n					this.minecraft.player.turn(v7, v8 * v13);\n				}}\n"))
edit("net/minecraft/client/Camera", ("		this.setRotation(v1.getViewYRot(v4), v1.getViewXRot(v4));\n",
      f"		if (v1 == net.minecraft.client.Minecraft.getInstance().player && {MODS}FREELOOK.looking()) {{\n			this.setRotation({MODS}FREELOOK.yaw(), {MODS}FREELOOK.pitch());\n		}} else {{\n			this.setRotation(v1.getViewYRot(v4), v1.getViewXRot(v4));\n		}}\n\n"))
edit("net/minecraft/client/Minecraft",
     ("			while (this.options.keyAttack.consumeClick()) {\n			}\n", f"			while (this.options.keyAttack.consumeClick()) {{\n				{MODS}OLD.punch();\n			}}\n"))
edit("net/minecraft/client/renderer/GameRenderer",
     ("0.85714287F);\n			}\n\n			return v3;\n", f"0.85714287F);\n			}}\n\n			return v3 * {MODS}ZOOM.factor();\n"),
     ("	private void bobHurt(PoseStack v0, float v1) {\n		if (", f"	private void bobHurt(PoseStack v0, float v1) {{\n		if (!{MODS}NO_SHAKE.isOn() && "),
     ("this.itemActivationTicks--;\n", f"this.itemActivationTicks = Math.max(0, this.itemActivationTicks - {MODS}TOTEM_POP.step());\n"),
     ("			float v4 = (v3 + v2) / 40.0F;\n", f"			float v4 = Math.min(1.0F, (v3 + v2 * {MODS}TOTEM_POP.step()) / 40.0F);\n"),
     ("			float v12 = 50.0F + 175.0F * Mth.sin(v8);\n", f"			float v12 = (50.0F + 175.0F * Mth.sin(v8)) * {MODS}TOTEM_POP.size();\n"))
edit("net/minecraft/client/renderer/ScreenEffectRenderer", ("* 0.24F, -0.3F, 0.0F);", f"* 0.24F, {MODS}LOW_FIRE.isOn() ? -0.55F : -0.3F, 0.0F);"))
edit("net/minecraft/client/renderer/LightTexture", ("float v29 = this.minecraft", f"float v29 = {MODS}FULLBRIGHT.isOn() ? 15.0F : this.minecraft"))
edit("net/minecraft/client/multiplayer/ClientPacketListener", ("ParticleTypes.TOTEM_OF_UNDYING, 30);", f"ParticleTypes.TOTEM_OF_UNDYING, {MODS}TOTEM_POP.dust());"))
edit("net/minecraft/client/multiplayer/ClientLevel",
     ("		boolean v2 = this.effects().constantAmbientLight();\n		if (!v1) {", f"		boolean v2 = this.effects().constantAmbientLight();\n		if (!v1 || {MODS}NO_SHADING.isOn()) {{"),
     ("	@Override\n	public float getShade(", f"""	@Override
	public float getTimeOfDay(float v0) {{
		long v1 = {MODS}SKY.time();
		return v1 < 0L ? super.getTimeOfDay(v0) : this.dimensionType().timeOfDay(v1);
	}}

	@Override
	public float getRainLevel(float v0) {{
		return {MODS}SKY.dry() ? 0.0F : super.getRainLevel(v0);
	}}

	/** The sky is only painted dry: a trident still flies in the rain that there is. */
	@Override
	public boolean isRaining() {{
		return super.getRainLevel(1.0F) > 0.2;
	}}

	@Override
	public float getShade("""))
edit("net/minecraft/client/renderer/LevelRenderer",
     ("				VertexConsumer v53 = v22.getBuffer(RenderType.lines());\n", f"				VertexConsumer v53 = v22.getBuffer({MODS}OUTLINE.line());\n"),
     ("v6.getZ() - v5, 0.0F, 0.0F, 0.0F, 0.4F);", f"v6.getZ() - v5, {MODS}OUTLINE.part(16), {MODS}OUTLINE.part(8), {MODS}OUTLINE.part(0), {MODS}OUTLINE.alpha());"))
edit("net/minecraft/client/renderer/entity/EntityRenderDispatcher",  # not in the pictures of an entity in a menu: those have no shadow
     ("			if (this.renderHitBoxes && !v0.isInvisible()", f"			boolean boxed = this.shouldRenderShadow && ({MODS}HITBOXES.draw(v0, v6, v7, v5) || {MODS}ELYTRA_HITBOX.draw(v0, v6, v7, v5));\n			if (!boxed && this.renderHitBoxes && !v0.isInvisible()"))
edit("net/minecraft/client/renderer/RenderStateShard", *[
     (f'		"{n}glint_texturing", () -> setupGlintTexturing({f}F), () -> RenderSystem.resetTextureMatrix()\n',
      f'		"{n}glint_texturing", () -> {{\n			setupGlintTexturing({f}F);\n			{MODS}GLINT.begin();\n		}}, () -> {{\n			{MODS}GLINT.end();\n			RenderSystem.resetTextureMatrix();\n		}}\n') for n, f in (("", "8.0"), ("entity_", "0.16"))])
edit("net/minecraft/client/renderer/entity/ItemRenderer",
     ("				if (hasAnimatedTexture(v0) && v0.hasFoil()) {\n", f"				if (hasAnimatedTexture(v0) && v0.hasFoil() && !{MODS}GLINT.none(false)) {{\n"),
     ("		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.armorGlint()", f"		return v3 && !{MODS}GLINT.none(true) ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.armorGlint()"),
     ("		if (v3) {\n			return Minecraft.useShaderTransparency()", f"		if (v3 && !{MODS}GLINT.none(false)) {{\n			return Minecraft.useShaderTransparency()"),
     ("		return v3 ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glintDirect()", f"		return v3 && !{MODS}GLINT.none(false) ? VertexMultiConsumer.create(v0.getBuffer(v2 ? RenderType.glintDirect()"))
edit("net/minecraft/client/renderer/entity/layers/HumanoidArmorLayer", ("				if (v6.hasFoil()) {\n", f"				if (v6.hasFoil() && !{MODS}GLINT.none(true)) {{\n"))
edit("net/minecraft/client/renderer/entity/player/PlayerRenderer",
     ("		ItemStack v2 = v0.getItemInHand(v1);\n		if (v2.isEmpty()) {\n", f"		if ({MODS}OLD.blocks(v0)) {{\n			return v1 == InteractionHand.MAIN_HAND ? HumanoidModel.ArmPose.BLOCK : HumanoidModel.ArmPose.EMPTY;\n		}}\n\n		ItemStack v2 = v0.getItemInHand(v1);\n		if (v2.isEmpty()) {{\n"))
edit("net/minecraft/client/renderer/entity/layers/ItemInHandLayer",
     ("		if (!v1.isEmpty()) {\n			v4.pushPose();", f"		if (!v1.isEmpty() && !{MODS}OLD.hides(v0, v1)) {{\n			v4.pushPose();"))
edit("net/minecraft/client/renderer/ItemInHandRenderer",
     ("			float v3 = v0.getAttackStrengthScale(1.0F);\n", f"			float v3 = {MODS}OLD.still() ? 1.0F : v0.getAttackStrengthScale(1.0F);\n"),
     ("		if (!v0.isScoping()) {\n", f"		if (!v0.isScoping() && !(v3 == InteractionHand.OFF_HAND && {MODS}OLD.hides(v0, v5))) {{\n"),
     ("				boolean v23 = v11 == HumanoidArm.RIGHT;\n				if (v0.isUsingItem()", f"""				boolean v23 = v11 == HumanoidArm.RIGHT;
				if (v10 && {MODS}OLD.blocks(v0)) {{
					this.applyItemArmTransform(v7, v11, v6);
					if (v4 > 0.0F) {{
						this.applyItemArmAttackTransform(v7, v11, v4);
					}}

					eaglercraftonline.mods.game.OldAnimations.pose(v7, v11);
				}} else if (v0.isUsingItem()"""),
     ("							this.applyEatTransform(v7, v1, v11, v5);\n							this.applyItemArmTransform(v7, v11, v6);\n",
      f"							this.applyEatTransform(v7, v1, v11, v5);\n							this.applyItemArmTransform(v7, v11, v6);\n							if (v4 > 0.0F && {MODS}OLD.isOn()) {{\n								this.applyItemArmAttackTransform(v7, v11, v4);\n							}}\n\n"),
     ("							this.applyItemArmTransform(v7, v11, v6);\n							v7.translate(v24 * -0.2785682F,", f"							this.applyItemArmTransform(v7, v11, v6);\n							if (v4 > 0.0F && {MODS}OLD.isOn()) {{\n								this.applyItemArmAttackTransform(v7, v11, v4);\n							}}\n\n							v7.translate(v24 * -0.2785682F,"))

# --- emotes (eaglercraftonline/emotes): a player's body where the emote has it
EMOTES = "eaglercraftonline.emotes."
edit("net/minecraft/client/Options",
     ('	public final KeyMapping keyFreelook = new KeyMapping("Freelook", 342, "key.categories.misc");\n',
      '	public final KeyMapping keyFreelook = new KeyMapping("Freelook", 342, "key.categories.misc");\n	public final KeyMapping keyEmotes = new KeyMapping("Emote Wheel", 66, "key.categories.misc");\n	public String emoteSlices = "", emotesMet = "";\n	public boolean emoteFirstPerson;\n'),
     ("			this.keyFreelook\n", "			this.keyFreelook,\n			this.keyEmotes\n"),
     ('		this.lastMpIp = v0.process("lastServer", this.lastMpIp);\n',
      '		this.lastMpIp = v0.process("lastServer", this.lastMpIp);\n		this.emoteSlices = v0.process("emoteSlices", this.emoteSlices);\n		this.emotesMet = v0.process("emotesMet", this.emotesMet);\n		this.emoteFirstPerson = v0.process("emoteFirstPerson", this.emoteFirstPerson);\n'))
edit("net/minecraft/client/Minecraft",
     ("		this.mouseHandler.turnPlayer();\n", f"		{EMOTES}Emotes.frame();\n		this.mouseHandler.turnPlayer();\n"))
edit("net/minecraft/client/MouseHandler",
     ("			int v5 = v1;\n			if (v4) {\n", f"			int v5 = v1;\n			if (v4 && {EMOTES}EmoteWheel.click(v5)) {{\n				return;\n			}}\n\n			if (v4) {{\n"),
     (f"			if ({MODS}ZOOM.wheel(v2)) {{\n", f"			if ({EMOTES}EmoteWheel.scroll(v2) || {MODS}ZOOM.wheel(v2)) {{\n"),
     ("		this.lastMouseEventTime = v0;\n", f"		this.lastMouseEventTime = v0;\n		if ({EMOTES}EmoteWheel.move(this.accumulatedDX, this.accumulatedDY)) {{\n			this.accumulatedDX = 0.0;\n			this.accumulatedDY = 0.0;\n			return;\n		}}\n\n"))
edit("net/minecraft/client/renderer/GameRenderer",
     ("				if (!this.minecraft.options.hideGui || this.minecraft.screen != null) {\n					this.renderItemActivationAnimation(",
      f"				if ({EMOTES}EmoteWheel.isOpen()) {{\n					{EMOTES}EmoteWheel.draw(v10);\n					RenderSystem.clear(256, Minecraft.ON_OSX);\n				}} else if (!this.minecraft.options.hideGui || this.minecraft.screen != null) {{\n					this.renderItemActivationAnimation("))
edit("net/minecraft/client/gui/screens/TitleScreen",
     ("			this.minecraft.setScreen(new eaglercraftonline.mods.ModsScreen(this));\n			return true;\n		}\n",
      f"			this.minecraft.setScreen(new eaglercraftonline.mods.ModsScreen(this));\n			return true;\n		}}\n\n		if (this.minecraft.options.keyEmotes.matches(key, scan)) {{\n			{EMOTES}EmoteWheel.openOver(this);\n			return true;\n		}}\n"),
     ("	@Override\n	public boolean keyPressed(int key, int scan, int modifiers) {\n", """	/** The picture behind the menu, for what opens over it. */
	public void eoBehind(GuiGraphics v0, int v1, int v2) {
		v0.flush();
		this.panorama.render(this.minecraft.getDeltaFrameTime(), 1.0F);
		RenderSystem.enableBlend();
		v0.blit(PANORAMA_OVERLAY, 0, 0, v1, v2, 0.0F, 0.0F, 16, 128, 16, 128);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
"""))
edit("net/minecraft/client/player/AbstractClientPlayer",
     ("public abstract class AbstractClientPlayer extends Player {\n", f"public abstract class AbstractClientPlayer extends Player {{\n	/** The emote this player dances (Emotes puts it here), nearly always null. */\n	public {EMOTES}Dance eoDance;\n"))
edit("net/minecraft/client/model/geom/ModelPart",  # Dancer bends the boxes
     ("	private final List<ModelPart.Cube> cubes;", "	public final List<ModelPart.Cube> cubes;"),
     ("		private final ModelPart.Polygon[] polygons;", "		public final ModelPart.Polygon[] polygons;"),
     ("	static class Polygon {", "	public static class Polygon {"), ("	static class Vertex {", "	public static class Vertex {"))
edit("net/minecraft/client/model/HumanoidModel",
     ("	public boolean crouching;\n", f"	public boolean crouching;\n	/** Somebody dances: where the body is then. null: the boxes are where their angles say, like always. */\n	public {EMOTES}Pose eoPose;\n"),
     ("		v0.crouching = this.crouching;\n", "		v0.crouching = this.crouching;\n		v0.eoPose = this.eoPose;\n"),
     ("		this.getArm(v0).translateAndRotate(v1);\n", f"		if (this.eoPose != null) {{\n			{EMOTES}Dancer.hand(this, v0, v1);\n		}} else {{\n			this.getArm(v0).translateAndRotate(v1);\n		}}\n"),
     ("	@Override\n	protected Iterable<ModelPart> headParts() {\n", f"""	@Override
	public void renderToBuffer(PoseStack v0, com.mojang.blaze3d.vertex.VertexConsumer v1, int v2, int v3, float v4, float v5, float v6, float v7) {{
		if (this.eoPose != null) {{
			{EMOTES}Dancer.draw(this, v0, v1, v2, v3, v4, v5, v6, v7);
		}} else {{
			super.renderToBuffer(v0, v1, v2, v3, v4, v5, v6, v7);
		}}
	}}

	@Override
	protected Iterable<ModelPart> headParts() {{
"""))
edit("net/minecraft/client/model/PlayerModel",
     ("	public final eaglercraftonline.Hats.Hat eoHat;\n", f"	public final eaglercraftonline.Hats.Hat eoHat;\n	/** What the player that is being drawn dances, or null. */\n	public {EMOTES}Dance eoDance;\n"),
     ("		this.ear.x = 0.0F;\n", "		if (this.eoPose != null) {\n			this.ear.setRotation(0.0F, 0.0F, 0.0F);\n		}\n\n		this.ear.x = 0.0F;\n"),
     ("		super.setupAnim(v0, v1, v2, v3, v4, v5);\n", "		super.setupAnim(v0, v1, v2, v3, v4, v5);\n		if (this.eoDance != null && this.eoPose == null) {\n			this.eoPose = this.eoDance.of(v0, this, v2);\n		}\n\n"),
     ("		ModelPart v2 = this.getArm(v0);\n		if (this.slim) {\n", f"		ModelPart v2 = this.getArm(v0);\n		if (this.eoPose != null) {{\n			{EMOTES}Dancer.hand(this, v0, v1);\n		}} else if (this.slim) {{\n"))
edit("net/minecraft/client/renderer/entity/player/PlayerRenderer",
     ("		this.setModelProperties(v0);\n		super.render(v0, v1, v2, v3, v4, v5);\n	}\n", """		this.setModelProperties(v0);
		this.model.eoPose = null;
		this.model.eoDance = v0.eoDance;
		super.render(v0, v1, v2, v3, v4, v5);
		this.model.eoDance = null;
		this.model.eoPose = null;
	}

	/** A dancer's arms and steps go further than the player's box. */
	@Override
	public boolean shouldRender(AbstractClientPlayer v0, net.minecraft.client.renderer.culling.Frustum v1, double v2, double v3, double v4) {
		return super.shouldRender(v0, v1, v2, v3, v4) || v0.eoDance != null && v0.shouldRender(v2, v3, v4) && v1.isVisible(v0.getBoundingBox().inflate(1.4, 0.7, 1.4));
	}
"""))
LAYERS = "net/minecraft/client/renderer/entity/layers/"
BODY = f"					{EMOTES}Dancer.body(this.getParentModel(), v0);\n"
edit(LAYERS + "CapeLayer", ("v0.pushPose();\n", "v0.pushPose();\n" + BODY))
edit(LAYERS + "ElytraLayer", ("			v0.pushPose();\n", "			v0.pushPose();\n" + BODY[2:]))
edit(LAYERS + "ParrotOnShoulderLayer", ("			v0.pushPose();\n", "			v0.pushPose();\n" + BODY[2:]))
edit(LAYERS + "CustomHeadLayer", ("			this.getParentModel().getHead().translateAndRotate(v0);\n", f"			if (!{EMOTES}Dancer.head(this.getParentModel(), v0)) {{\n				this.getParentModel().getHead().translateAndRotate(v0);\n			}}\n\n"))
edit(LAYERS + "Deadmau5EarsLayer",
     ("				v0.pushPose();\n", f"				v0.pushPose();\n				if ({EMOTES}Dancer.head(this.getParentModel(), v0)) {{\n					v13 = v14 = 0.0F;\n				}}\n\n"))
edit(LAYERS + "StuckInBodyLayer",
     ("				v13.translateAndRotate(v0);\n", ""),
     ("				v0.translate(v18, v19, v20);\n", f"				if (this.getParentModel().eoPose != null) {{\n					{EMOTES}Dancer.part(this.getParentModel(), v13, v19 * 16.0F, v0);\n				}} else {{\n					v13.translateAndRotate(v0);\n				}}\n\n				v0.translate(v18, v19, v20);\n"))

# every block that is read or written went through two checks that can't fail here (the arrays check themselves)
edit("net/minecraft/util/SimpleBitStorage",
     *[(a + "		Validate.inclusiveBetween(0L, (long)(this.size - 1), (long)v0);\n" + b, a) for a, b in (
         ("	public int getAndSet(int v0, int v1) {\n", "		Validate.inclusiveBetween(0L, this.mask, (long)v1);\n"), ("	public void set(int v0, int v1) {\n", "		Validate.inclusiveBetween(0L, this.mask, (long)v1);\n"),
         ("	public int get(int v0) {\n", ""))])

# the picture behind the menu was drawn four times over the whole screen, each time a 500th of a block further. Nobody sees that; weak graphics cards feel it
edit("net/minecraft/client/renderer/CubeMap", ("		for (int v9 = 0; v9 < 4; v9++) {\n", "		for (int v9 = 0; v9 < 1; v9++) {\n"))

edit("net/minecraft/util/ZeroBitStorage",
     *[(a + "		Validate.inclusiveBetween(0L, (long)(this.size - 1), (long)v0);\n" + b, a) for a, b in (
         ("	public int getAndSet(int v0, int v1) {\n", "		Validate.inclusiveBetween(0L, 0L, (long)v1);\n"), ("	public void set(int v0, int v1) {\n", "		Validate.inclusiveBetween(0L, 0L, (long)v1);\n"),
         ("	public int get(int v0) {\n", ""))])
# land near a village: every block of it asked every house how far away it is. Mojang looks at one box around them all first since 1.21.9, and so do we
edit("net/minecraft/world/level/levelgen/Beardifier",
     ("		this.pieceIterator = v0;\n		this.junctionIterator = v1;\n	}\n",
      "		this.pieceIterator = v0;\n		this.junctionIterator = v1;\n"
      "		while (v0.hasNext()) {\n			Beardifier.Rigid r = v0.next();\n			BoundingBox b = r.box();\n			int ground = b.minY() + r.groundLevelDelta();\n"
      "			this.eoAround(b.minX(), Math.min(ground, b.minY()), b.minZ(), b.maxX(), Math.max(ground, b.maxY()), b.maxZ());\n		}\n		v0.back(Integer.MAX_VALUE);\n"
      "		while (v1.hasNext()) {\n			JigsawJunction j = v1.next();\n			this.eoAround(j.getSourceX(), j.getSourceGroundY(), j.getSourceZ(), j.getSourceX(), j.getSourceGroundY(), j.getSourceZ());\n		}\n		v1.back(Integer.MAX_VALUE);\n	}\n\n"
      "	private int eoX0 = Integer.MAX_VALUE, eoY0 = Integer.MAX_VALUE, eoZ0 = Integer.MAX_VALUE, eoX1 = Integer.MIN_VALUE, eoY1 = Integer.MIN_VALUE, eoZ1 = Integer.MIN_VALUE;\n\n"
      "	/** Nothing further than 12 blocks away from a piece feels it. */\n	private void eoAround(int x0, int y0, int z0, int x1, int y1, int z1) {\n"
      "		this.eoX0 = Math.min(this.eoX0, x0 - 13);\n		this.eoY0 = Math.min(this.eoY0, y0 - 13);\n		this.eoZ0 = Math.min(this.eoZ0, z0 - 13);\n"
      "		this.eoX1 = Math.max(this.eoX1, x1 + 13);\n		this.eoY1 = Math.max(this.eoY1, y1 + 13);\n		this.eoZ1 = Math.max(this.eoZ1, z1 + 13);\n	}\n"),
     ("		int v3 = v0.blockZ();\n		double v4 = 0.0;\n",
      "		int v3 = v0.blockZ();\n		if (v2 < this.eoY0 || v2 > this.eoY1 || v1 < this.eoX0 || v1 > this.eoX1 || v3 < this.eoZ0 || v3 > this.eoZ1) return 0.0;\n		double v4 = 0.0;\n"))
