#!/usr/bin/env python3
"""1.19: all edits of 1.19.1 (edits_1191.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_119.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
LISTENER = "net/minecraft/server/network/ServerGamePacketListenerImpl"
LOGIN = "net/minecraft/server/network/ServerLoginPacketListenerImpl"
begin()

other(MC, "			this.reloadStateTracker.finishReload();", lambda o, n: (
    "						this.selfTest();\n					}\n\n					this.reloadStateTracker.finishReload();\n",
    "						this.selfTest();\n					}\n\n					this.reloadStateTracker.finishReload();\n					net.lax1dude.eaglercraft.v1_8.internal.PlatformBootSignal.menuReady();\n"))
other(MC, "	public void doWorldLoad(", swap(("Optional.empty(), Optional.ofNullable(this.getUser().getProfileId())", "java.util.Optional.empty()"), ("		this.updateReportEnvironment(ReportEnvironment.local());\n", "")))
other("net/minecraft/client/gui/screens/TitleScreen", 'Component.translatable("menu.online"), v0x -> this.realmsButtonClicked(), v4)', swap((", v4)", ", v3)")))
other("net/minecraft/client/gui/components/ChatComponent", "	private final List<GuiMessage> allMessages", swap(("List<GuiMessage>", "List<GuiMessage<Component>>")))
other("net/minecraft/server/players/PlayerList", "		this.broadcastSystemMessage(v17", swap((", false);", ", ChatType.SYSTEM);")))
other(LOGIN, "		if (v1 != null && v0.name()", swap(("v1 != null", "v2 != null"), ("v1.getName()", "v2.getName()")))
other(LOGIN, "			if (v0 == null) {\n				if (v3) {\n", lambda o, n: (
    "			Optional<ProfilePublicKey.Data> v3 = v0.publicKey();\n", "			if (v1 == null) {\n				return null;\n			}\n\n			Optional<ProfilePublicKey.Data> v3 = v0.publicKey();\n"))

# --- Secure Mode: a guest's chat and commands
other(LISTENER, "				this.server.submit(() -> {\n					PlayerChatMessage v1", lambda o, n: (
    "	private void handleChat(ServerboundChatPacket v0, FilteredText<String> v1) {\n",
    "	private void handleChat(ServerboundChatPacket v0, FilteredText<String> v1) {\n		if (eaglercraftonline.RealmGuard.onChat(this)) {\n			return;\n		}\n\n"))
other(LISTENER, "				this.server.submit(() -> {\n					this.performChatCommand(", lambda o, n: (
    "			if (this.tryHandleChat(v0.command(), v0.timeStamp())) {\n",
    "			if (this.tryHandleChat(v0.command(), v0.timeStamp())) {\n				// /register and /login are handled here and never logged\n				if (eaglercraftonline.RealmGuard.onCommand(this, v0.command())) {\n					return;\n				}\n\n"))
other(LISTENER, "	private void performChatCommand(", swap(("	private void performChatCommand(", "	private void sendPreviewResponse(")))
other(LISTENER, "		if (this.handlesPreviewRequests()) {\n", swap(("this.handlesPreviewRequests()", "this.server.previewsChat()")))

# --- chat
gone("net/minecraft/client/multiplayer/chat/ChatListener")
other("net/minecraft/client/multiplayer/ClientPacketListener", "		this.minecraft.getChatListener()", swap(("this.minecraft.getChatListener().handleSystemMessage(v0.content(), v0.overlay());", "this.minecraft.gui.handleSystemChat(v2, v0.content());")))
other("net/minecraft/client/multiplayer/PlayerInfo", "			if (v4 != null) {\n", swap(("v4 != null", "v3 != null"), ("v3 = ProfilePublicKey", "v2 = ProfilePublicKey")))
other("net/minecraft/client/multiplayer/PlayerInfo", "SignedMessageValidator.create(v3, v2)", None)

# --- pause menu
other("net/minecraft/client/gui/screens/PauseScreen", 'Component.translatable("menu.shareToLan")', swap(("\n					v0x", "\n				v0x")))
other("net/minecraft/client/gui/screens/PauseScreen", "if (this.minecraft.hasSingleplayerServer() && ", lambda o, n: (
    "v4.active = this.minecraft.hasSingleplayerServer() && !this.minecraft.getSingleplayerServer().isPublished();", "v4.active = this.minecraft.hasSingleplayerServer();"))

# --- not needed here
other("com/mojang/blaze3d/platform/Window", "		Locale v10 = ", None)
other("com/mojang/blaze3d/platform/Window", "		Locale.setDefault(Category.FORMAT, v10);", None)
other("com/mojang/blaze3d/platform/Window", "import java.util.Locale.Category;", None)
other("com/mojang/realmsclient/util/RealmsPersistence", "		} catch (FileNotFoundException var3) {", None)

other("net/minecraft/client/renderer/chunk/ChunkRenderDispatcher", "		return String.format(Locale.ROOT, ", swap(("String.format(Locale.ROOT, ", "String.format(")))
base("1.19.1")

edit("net/minecraft/client/gui/chat/StandardChatListener",
     ("			Component v3 = v2x.decorate(v1, v2);\n", """			Component v3 = v2x.decorate(v1, v2);
			net.minecraft.client.multiplayer.ClientPacketListener v4 = this.minecraft.getConnection();
			net.minecraft.client.multiplayer.PlayerInfo v5 = v2 == null || v4 == null ? null : v4.getPlayerInfo(v2.uuid());
			v3 = v5 != null ? eaglercraftonline.ChromiumTag.chat(v3, v5) : v2 != null ? eaglercraftonline.ChromiumTag.chat(v3, v2.name()) : eaglercraftonline.ChromiumTag.chat(v3);
"""))

edit("net/minecraft/client/User",
     ("	public String getUuid() {\n", "	@javax.annotation.Nullable\n	public java.util.UUID getProfileId() {\n		return this.getGameProfile().getId();\n	}\n\n	public String getUuid() {\n"))
ours("com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService",
     ("import com.mojang.authlib.exceptions.UserBannedException;\n", ""), ("new UserBannedException()", "new InsufficientPrivilegesException()"))
f = OURS / "eaglercraftonline/EaglercraftOnline.java"
s = f.read_text()
if s.count('Component.literal("Continue"), true)') != 2:
    sys.exit("EaglercraftOnline: AlertScreen")
f.write_text(s.replace('Component.literal("Continue"), true)', 'Component.literal("Continue"))'))
ours("eaglercraftonline/RealmHost", ("mc.player.commandUnsigned(", "mc.player.command("))
ours("net/minecraft/client/gui/components/TestView", ("List<GuiMessage> chat", "List<GuiMessage<net.minecraft.network.chat.Component>> chat"), ("chat.get(i).content()", "chat.get(i).getMessage()"))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.19.1", "1.19"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.19.1"', '"made_in_1.19"'))
finish()
