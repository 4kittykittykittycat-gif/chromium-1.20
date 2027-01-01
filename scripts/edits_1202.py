#!/usr/bin/env python3
"""1.20.2: all edits of 1.20.4 (edits_1204.py), except where the game is different. Those are here.
In many of those places 1.20.2 is still like 1.20.1, so they are taken from edits_1201.py and not written again.

Usage: python3 -I scripts/edits_1202.py <working copy>/java
"""
import ast, re, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
HOSTED = "net.lax1dude.eaglercraft.v1_8.minecraft."
TEXT = script("1.20.1").read_text()
STATEMENTS = [ast.get_source_segment(TEXT, n) for n in ast.parse(TEXT).body]


def like_1201(first, last=None):
    """Runs one statement of edits_1201.py, or all from the first to the last."""
    a = [i for i, s in enumerate(STATEMENTS) if s.startswith(first)]
    b = [i for i, s in enumerate(STATEMENTS) if s.startswith(last)] if last else a
    if len(a) != 1 or len(b) != 1 or b[0] < a[0]:
        sys.exit(f"not once in edits_1201.py any more: {first!r} {last!r}")
    for s in STATEMENTS[a[0]:b[0] + 1]:
        exec(compile(s, "edits_1201.py", "exec"), globals())


def pairs_1201(first, *numbers):
    """Some of the changes in one ours(..) of edits_1201.py, counted from 0."""
    found = [s for s in STATEMENTS if s.startswith(first)]
    if len(found) != 1:
        sys.exit(f"not once in edits_1201.py any more: {first!r}")
    args = ast.parse(found[0]).body[0].value.args[1:]
    return [eval(compile(ast.Expression(args[n]), "edits_1201.py", "eval"), globals()) for n in numbers]


begin()

# --- Minecraft: crashes and saving are like 1.20.1, joining a world is like 1.20.4
like_1201('other(MC, "	public static void crash(@Nullable Minecraft v0,"')
like_1201('other(MC, "	public static void crash(@Nullable Minecraft v0, File v1')
like_1201('other(MC, "	public void tick() {')
like_1201('other(MC, "			crash(this, this.gameDirectory')
like_1201('other(MC, "	public void emergencySaveAndCrash(')
like_1201('other(MC, "			v0.saveDataTag(')
like_1201('other(MC, "	private void emergencySave() {')
like_1201('other(MC, "			this.updateScreenAndTick(v0);')
other(MC, "	public void doWorldLoad(", swap(("	private void eoLoadWorld(", f"""	private void handleDelayedCrash() {{
		if (this.delayedCrash != null) {{
			crash(this.delayedCrash.get());
			throw new {HOSTED}EaglerHosted.Stopped(); // crash() ends the program on a computer, here the page shows it
		}}
	}}

	private void eoLoadWorld(""")))

# --- the rest that is like 1.20.1
like_1201('other("net/minecraft/Util"')
like_1201('other("net/minecraft/server/MinecraftServer", "	private int ticksUntilAutosave"')
like_1201('other("net/minecraft/server/MinecraftServer", "		int v3 = 300;"')
like_1201('other("net/minecraft/client/gui/screens/worldselection/SelectWorldScreen"')
like_1201('other("net/minecraft/client/gui/screens/worldselection/EditWorldScreen"')
like_1201('other("net/minecraft/util/HttpUtil"')
like_1201('other("net/minecraft/world/level/storage/PrimaryLevelData"')
other("net/minecraft/server/network/ServerLoginPacketListenerImpl", "		if (v1 != null && this.requestedUsername", swap(("UUIDUtil.createOfflineProfile", "createOfflineProfile")))
skip('f = R / "net/minecraft/commands/ParserUtils.java"')

other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v53 = v22.getBuffer(", swap(("v53 = v22.", "v50 = v20.")))  # the block outline
other("net/minecraft/client/renderer/GameRenderer", "				if (!this.minecraft.options.hideGui || this.minecraft.screen != null) {\n					this.renderItem", swap(("EmoteWheel.draw(v10)", "EmoteWheel.draw(v9)")))
base("1.20.4")

like_1201("src = (ROOT", 'edit("net/minecraft/network/chat/Component"')  # JSON in commands
like_1201("edit(MC,")  # crashes that are on the screen already
like_1201('edit("net/minecraft/util/HttpUtil"')
like_1201('edit("net/minecraft/world/level/storage/LevelStorageSource"')  # a damaged level.dat: use the copy (B-067, B-202)
# the chunk builder's buffers are never given back here either (B-069, B-203). It only has another name.
edit("net/minecraft/client/renderer/LevelRenderer",
     *[tuple(t.replace("chunkRenderDispatcher", "sectionRenderDispatcher") for t in p) for p in pairs_1201('edit("net/minecraft/client/renderer/LevelRenderer"', 0)])
like_1201('edit("net/minecraft/Util", ("		return Util.IdentityStrategy')  # decompiler: generics

# --- our own files of 1.20.4 (versions/1.20.4/overlay), where they touch something that is different here
ours("com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService",  # the login library is between the two others
     ("import com.mojang.authlib.SignatureState;\n", ""), ("import com.mojang.authlib.minecraft.MinecraftProfileTextures;\n", ""),
     ("createUserApiService(String accessToken) {", "createUserApiService(String accessToken) throws AuthenticationException {"))
f = OURS / "com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService.java"
s = f.read_text()
old = (ROOT / "versions/1.20.1/overlay/com/mojang/authlib/yggdrasil/YggdrasilAuthenticationService.java").read_text()
a, b = old.index("		@Override\n		public Map<MinecraftProfileTexture.Type"), old.index("		@Nullable\n		private static MinecraftProfileTexture read(")
c, d = s.index("		@Nullable\n		@Override\n		public Property getPackedTextures("), s.index("		@Nullable\n		private static MinecraftProfileTexture read(")
f.write_text(s[:c] + old[a:b].replace("p.getValue()", "p.value()") + s[d:])
for f in OURS.rglob("*.java"):
    s = f.read_text()
    if "SystemToast.SystemToastId." in s:
        f.write_text(s.replace("SystemToast.SystemToastId.", "SystemToast.SystemToastIds."))
like_1201('ours("eaglercraftonline/mods/Game", ("formatDuration')
like_1201('ours("eaglercraftonline/RealmsScreen"')
like_1201('ours("com/mojang/blaze3d/platform/MacosUtil"')
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldClient", ("getLevelSource().getLevelPath(level)", "getLevelSource().getBaseDir().resolve(level)"))
ours("net/lax1dude/eaglercraft/v1_8/profile/EaglerProfile", ("readCompressed(new EaglerInputStream(profileStorage), NbtAccounter.unlimitedHeap())", "readCompressed(new EaglerInputStream(profileStorage))"))
ours("net/minecraft/client/main/WebMain", *pairs_1201('ours("net/minecraft/client/main/WebMain"', 1))
ours("net/minecraft/client/gui/components/TestView", *pairs_1201('ours("net/minecraft/client/gui/components/TestView"', 0, 1))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.20.4"', '"made_in_1.20.2"'),
     *pairs_1201('ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost",\n', 0, 1, 2, 3))
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.20.4", "1.20.2"))
like_1201("T = ")
ours("net/minecraft/network/syncher/EntityDataLayout",  # scripts/dev/entity_layout.py 1.20.2
     *pairs_1201('ours("net/minecraft/network/syncher/EntityDataLayout"', 1, 2, 3, 4), ("protocol 765", "protocol 764"))

finish()
