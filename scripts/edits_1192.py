#!/usr/bin/env python3
"""1.19.2: all edits of 1.19.3 (edits_1193.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1192.py <working copy>/java
"""
import re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
WC = HOSTED + "WorldClient"
LISTENER = "net/minecraft/server/network/ServerGamePacketListenerImpl"
CHAT = "net/minecraft/client/multiplayer/chat/ChatListener"
TITLE = "net/minecraft/client/gui/screens/TitleScreen"
PACKS = "net/minecraft/client/gui/screens/packs/PackSelectionScreen"
EDIT_WORLD = "net/minecraft/client/gui/screens/worldselection/EditWorldScreen"

begin()

# --- the game's own files: see the end of this script
gone("net/minecraft/server/packs/VanillaPackResourcesBuilder", "net/minecraft/server/packs/repository/BuiltInPackSource")

# --- Minecraft
other(MC, "		if (v10 < 260) {\n", swap(("v10", "v9")))
other(MC, "			&& !this.singleplayerServer.isPublished();\n		if (this.pause != v11)", swap(("v11", "v10")))
other(MC, "			v1.saveDataTag(v3.registries().compositeAccess()", swap(("v3.registries().compositeAccess()", "v3.registryAccess()"), ("Services v6", "Services v5")))
other(MC, "		return v0 != null && !v0.isPublished();", None)
other(MC, "this.user.getGameProfile()", lambda o, n: ("fillProfileProperties(this.user.getGameProfile()", "fillProfileProperties(this.getUser().getGameProfile()"))

# --- screens
other(TITLE, 'Component.translatable("menu.online"), v0x -> this.realmsButtonClicked())', lambda o, n: (
    'Component.translatable("menu.online"), v0x -> this.realmsButtonClicked(), v4)', 'Component.literal("Realms"), v0x -> eaglercraftonline.Screens.realms(this), v4)'))
other("net/minecraft/client/gui/screens/PauseScreen", "			v1.addChild(this.openScreenButton(SHARE_TO_LAN", lambda o, n: (
    """Component.translatable("menu.shareToLan"),
					v0x -> this.minecraft.setScreen(new ShareToLanScreen(this))""", """Component.literal("Realms"),
					v0x -> this.minecraft.setScreen(new eaglercraftonline.RealmHostScreen(this))"""))
other("net/minecraft/client/gui/screens/OptionsScreen", "		v1.addChild(this.openScreenButton(TELEMETRY", None)
other("net/minecraft/client/gui/screens/OnlineOptionsScreen", "		v3.add(v2.realmsNotifications());", None)
other(PACKS, '			Button.builder(Component.translatable("pack.openFolder")', lambda o, n: (
    """				Component.translatable("pack.openFolder"),
				v0 -> Util.getPlatform().openFile(this.packDir),
				new Button.OnTooltip() {
					@Override
					public void onTooltip(Button vw0, PoseStack vw1, int vw2, int vw3) {
						PackSelectionScreen.this.renderTooltip(vw1, PackSelectionScreen.DIRECTORY_BUTTON_TOOLTIP, vw2, vw3);
					}

					@Override
					public void narrateTooltip(Consumer<Component> vw0) {
						vw0.accept(PackSelectionScreen.DIRECTORY_BUTTON_TOOLTIP);
					}
				}
""", """				Component.literal("Import Pack"),
				v0 -> this.minecraft.setScreen(new eaglercraftonline.ImportPackScreen(this, this.packDir.toPath()))
"""))


def edit_world(o, n):
    old = '		this.addRenderableWidget(\n			new Button(\n				this.width / 2 - 100,\n				this.height / 4 + 24 + 5,\n				200,\n				20,\n				Component.translatable("selectWorld.edit.openFolder")'
    head = "		this.addRenderableWidget(\n			Button.builder(\n"
    if n.count(head) != 1:
        sys.exit("edit_world: the edit of 1.19.3 looks different now")
    return old, n[:n.index(head)] + old


other(EDIT_WORLD, "		this.addRenderableWidget(\n			Button.builder(\n", edit_world)

# --- the tab list, chat, animated textures
other("net/minecraft/client/gui/Gui", "			if (!this.minecraft.options.keyPlayerList.isDown()", swap(("getListedOnlinePlayers", "getOnlinePlayers"), ("v27", "v25")))
other(CHAT, "addMessage(v3);", lambda o, n: ("getChat().addMessage(v2);", "getChat().addMessage(eaglercraftonline.ChromiumTag.chat(v2, v0.name()));"))
gone("net/minecraft/client/renderer/texture/SpriteContents")
other("net/minecraft/client/renderer/texture/TextureAtlasSprite", "				v0.tickAndUpload(", lambda o, n: (
    "				if (vw1 != vw2) {\n					this.uploadFrame(vw2);", "				if (vw1 != vw2 && this.eoSeen()) {\n					this.uploadFrame(vw2);"))

# --- Secure Mode: a guest's chat and commands
other(LISTENER, "				this.server.submit(() -> {\n					PlayerChatMessage v2;", swap(("PlayerChatMessage v2;", "PlayerChatMessage v1 = this.getSignedMessage(v0);")))
other(LISTENER, "				this.server.submit(() -> {\n					this.performChatCommand(", swap(("performChatCommand(v0, v1.get())", "performChatCommand(v0)")))

# --- strongholds: see below
gone("net/minecraft/world/level/chunk/ChunkGeneratorStructureState")
other("net/minecraft/world/level/levelgen/structure/placement/ConcentricRingsStructurePlacement", "		List<ChunkPos> v3 = ", lambda o, n: (
    "		List<ChunkPos> v5 = v0.getRingPositionsFor(this, v1);\n		return v5 == null ? false : v5.contains(new ChunkPos(v3, v4));", "		return v0.eoIsRing(this, v1, v3, v4);"))
other("net/minecraft/world/level/chunk/ChunkGenerator", "		List<ChunkPos> v6 = v1.getChunkSource()", lambda o, n: (
    "		List<ChunkPos> v6 = this.getRingPositionsFor(v5, v1.getChunkSource().randomState());\n", "		List<ChunkPos> v6 = this.eoNearest(v5, v1.getChunkSource().randomState(), v3);\n"))

# --- the rest
other("net/minecraft/FileUtil", "		Files.createDirectories(Files.exists(v0)", None)
other("net/minecraft/client/multiplayer/ClientPacketListener", "		RemoteChatSession.Data v3 = v0.chatSession();", None)
other(LISTENER, "					SignatureValidator v4 = this.server.getServiceSignatureValidator();", None)
skip('cut("net/minecraft/client/gui/screens/PauseScreen"',
     'f = R / "net/minecraft/server/packs/FilePackResources.java"')

base("1.19.3")

finish()
