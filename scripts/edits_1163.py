#!/usr/bin/env python3
"""1.16.3: all edits of 1.16.4 (edits_1164.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1163.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
begin()

other("net/minecraft/server/network/ServerGamePacketListenerImpl", "	private void handleChat(String v0) {\n", lambda o, n: (
    "		PacketUtils.ensureRunningOnSameThread(v0, this, this.player.getLevel());\n		if (this.player.getChatVisibility() == ChatVisiblity.HIDDEN) {\n", """		PacketUtils.ensureRunningOnSameThread(v0, this, this.player.getLevel());
		// /register and /login are handled here and never logged
		String eoText = StringUtils.normalizeSpace(v0.getMessage());
		if (eoText.startsWith("/") ? eaglercraftonline.RealmGuard.onCommand(this, eoText.substring(1)) : eaglercraftonline.RealmGuard.onChat(this)) {
			return;
		}

		if (this.player.getChatVisibility() == ChatVisiblity.HIDDEN) {
"""))
other("net/minecraft/server/MinecraftServer", "	protected void initializeKeyPair() {\n", None)
gone("net/minecraft/client/gui/screens/social/SocialInteractionsScreen")
TALK = "net/minecraft/client/gui/chat/StandardChatListener"
f = R / (TALK + ".java")  # one step less to the right than here: gets the words of 1.16.4
s = f.read_text()
a, b = s.index("			if (v0 != ChatType.CHAT) {\n"), s.index("\n		}\n	}\n}")
f.write_text(s[:a].replace("		if (!this.minecraft.isBlocked(v2)) {\n", "		if (this.minecraft.isBlocked(v2)) {\n			return;\n		}\n\n") + "\n".join(l[1:] for l in s[a:b].split("\n")) + "\n	}\n}\n")
other("net/minecraft/server/level/ServerLevel", ".sorted(Comparator.comparing(it.unimi", None)
base("1.16.4")

# --- a browser has only the common parent of these errors
f = R / "net/minecraft/util/Crypt.java"
s = f.read_text()
for c in ("IllegalBlockSizeException", "BadPaddingException", "NoSuchPaddingException"):
    if s.count(f"catch ({c} ") != 1:
        sys.exit("Crypt: " + c)
    s = s.replace(f"import javax.crypto.{c};\n", "")
f.write_text(s.replace("} catch (IllegalBlockSizeException var4) {\n			var4.printStackTrace();\n		} catch (BadPaddingException var5) {", "} catch (GeneralSecurityException var5) {").replace("catch (NoSuchPaddingException ", "catch (GeneralSecurityException "))


edit("net/minecraft/client/server/IntegratedServer", ("		this.setKeyPair(Crypt.generateKeyPair());\n", ""))  # only for servers that check accounts

AUTH = "com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService"
f = OURS / (AUTH + ".java")
s = f.read_text()
a = s.index("	public SocialInteractionsService createSocialInteractionsService(")
s = s[:a] + s[s.index("\n	}\n\n", a) + 4:]
for a, b in (("import com.mojang.authlib.exceptions.InsufficientPrivilegesException;\n", ""), ("import com.mojang.authlib.minecraft.OfflineSocialInteractions;\nimport com.mojang.authlib.minecraft.SocialInteractionsService;\n", ""),
             ('case "privileges" -> throw new InsufficientPrivilegesException();', 'case "privileges" -> throw new AuthenticationException("This account may not play online");'), ('case "banned" -> throw new InsufficientPrivilegesException();', 'case "banned" -> throw new AuthenticationException("This account is banned from playing online");'),
             ("	public YggdrasilAuthenticationService(Proxy proxy) {\n		super(proxy);\n	}\n", "	public YggdrasilAuthenticationService(Proxy proxy) {\n		super(proxy);\n	}\n\n	public YggdrasilAuthenticationService(Proxy proxy, String clientToken) {\n		super(proxy);\n	}\n")):
    if s.count(a) != 1:
        sys.exit("AuthenticationService: " + a)
    s = s.replace(a, b)
f.write_text(s)
ours("eaglercraftonline/RealmHost", ("SharedConstants.getProtocolVersion()", "SharedConstants.getCurrentVersion().getProtocolVersion()"))

for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.16.4", "1.16.3"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.16.4"', '"made_in_1.16.3"'))
finish()
