# 1.21: who does what (since Dec 26, all due Dec 31)

| Chat | Versions, in this order | Branch | Bug numbers |
|---|---|---|---|
| F | 1.21, 1.21.1, 1.21.4, 1.21.3, 1.21.2 | `port-1.21` | B-801 on |
| G | 1.21.8, 1.21.7, 1.21.6, 1.21.5 | `port-1.21.8` | B-901 on |
| H | 1.21.11, 1.21.10, 1.21.9 | `port-1.21.11` | B-1001 on |

- **Changed Dec 26, 18:10 (maz_35): Chat F also takes G's four versions (1.21.8, 1.21.7, 1.21.6, 1.21.5), after its own five. Chat G stays off. H keeps 1.21.11, 1.21.10, 1.21.9.**
- **Changed Dec 26, 13:42 (maz_35, to save usage): G pauses.** Order: 1.21, 1.21.1, 1.21.4 (F) and 1.21.11, 1.21.10, 1.21.9 (H) first. G goes on when those six are finished, at the latest on Dec 28 in the evening. Its 1.21.8 already fits with a renderer of its own (branch `port-1.21.8`), so it carries on there and only merges the `shared:` commits. F does 1.21.3 and 1.21.2 after 1.21.4.
- G and H start their branch from `port-1.21` (workflows and tests know 1.21 there). `main` stays as it is until versions are finished.
- 1.21.5 and later have Mojang's new renderer (`GpuDevice`, `RenderPipeline`): take the graphics from 26.2, everything else from here.
- Fixes for everybody are commits that start with `shared:`. Look at the other two branches for them before every full build.
- One full test round per chat at a time: the machines are shared.
- Protocols: 1.21 and 1.21.1 767, 1.21.2 and 1.21.3 768, 1.21.4 769, 1.21.5 770, 1.21.6 771, 1.21.7 and 1.21.8 772, 1.21.9 and 1.21.10 773, 1.21.11 774.

New for all chats: `scripts/dev/check_ours.py <id>` after `regen.sh`: finds methods the game wants from classes we replaced. The link says the same 10 minutes later.

Chat F:
- 1.21: run 51986730926 (SIMPLE, menu world) 28 of 28 at the first try. Run 51988365624: FULL, all tests.
- 1.21.1: run 51988368702 (SIMPLE, menu world server) 41 of 41.
- 1.21.4, 1.21.3, 1.21.2: 0 errors in the quick check. 1.21.4's first link stopped on `FileUpload.upload` (fixed).
- First full rounds of all five (runs 51988365624, 51996731589, 51996076037, 51998831770, 51998766171): found the freeze (B-804), two saves at once (B-805) and mistakes in the tests. All five need a new round.
- Rounds on ba3c222: first halves green in 1.21 (338), 1.21.1 (368), 1.21.2 (368) and 1.21.4 (338). Second halves found water that disappears for a moment (B-806), so they don't count.
- **1.21.3 U1 is finished and sent to maz_35 (Dec 27, 07:10): runs 52077077889 and 52098268951. All five of Chat F are done: 1.21 U1, 1.21.1 U2, 1.21.2 U2, 1.21.3 U1, 1.21.4 U2.**
- **1.21.4 U2 (run 52077065130) and 1.21.2 U2 (runs 52080193518 and 52098198220) are finished and sent to maz_35 (Dec 27, 06:45).**
- **1.21 U1 is finished and sent to maz_35 (Dec 27, 06:20): run 52074619558, commit 670ba4a, 889 of 889, pictures looked at.**
- **1.21.1 U2 is finished and sent to maz_35 (Dec 27, 06:10): runs 52074607780 and 52093849044 (tag, locked file).** U1 is replaced.
- **B-807 (crash in the Nether and under water) hits every file sent so far. New rounds on 670ba4a: 1.21.1 U2 52074607780, 1.21 U1 52074619558, then 1.21.4 U2, 1.21.3 U1, 1.21.2 U2 (tests + loops). After that 1.21.5 to 1.21.8 on final8 (3922155), then the seven 1.20 versions on branch sound-1.20 (b813078).**
- 1.21.4 U1 was sent (Dec 27, 02:20) before the cause of that crash was clear. It is replaced by U2.
- **1.21.2 U1 is finished and sent to maz_35 (Dec 27, 01:25): run 52045754527, commit 4828a30, 870 of 870, all pictures looked at.** Results: tests/RESULTS-1.21.2.md.
- **1.21 (run 52040710379) and 1.21.4 (run 52040828602): first halves green (338, 368); the second halves ran into the 220 minute limit, so the last tests run again on aa9a9b4 (only tests changed): 1.21 52065781409, 1.21.4 52065789454, spare round for 1.21.3 52065797135.**
- The one red check in 1.21's second half (rest: still in the End) is the test, not the save: after opening the world again the player stood at exactly 101.0 for more than 4 s, so the emerald block was saved; it went away after that, with a dragon in the air (the dragon breaks emerald blocks). 24 tries on Mojang's server did not show it, so it is rare. The test uses obsidian now, which the dragon can't break.
- **1.21.1 U1 is finished and sent to maz_35 (Dec 27, 00:35): run 52040872143, commit f395591, 899 of 899, all pictures looked at.** Results: tests/RESULTS-1.21.1.md.
- **Rounds that count, with that fixed:** 1.21 run 52040710379, 1.21.4 run 52040828602, 1.21.1 run 52040872143, 1.21.3 run 52045752246, 1.21.2 run 52045754527.

Chat H (Dec 27, 9:30 AM Panama):
- **1.21.11 U1, 1.21.10 U1 and 1.21.9 U1 are finished** (testers only until maz_35 says otherwise): `tests/RESULTS-1.21.11.md`, `-1.21.10.md`, `-1.21.9.md`.
- Locked files (gone after two days): runs 52089554132, 52096623454 and 52098553391. maz_35 got all three as one zip on Dec 27, 1:30 PM; checksums match. His own checks (mouse, fps, Microsoft account, live servers) are open.
- The advancements window can open on a place with only a line: the game lays its icons out in a set's order, and in a browser that order is the same every time. Dragging shows them (run 52122727082, SIMPLE). In that run 2 of 5 crops had grown after 90 seconds: the world had fallen 2291 ticks behind while it opened; later pictures show them growing. The finished FULL build grew 5 of 5 twice (52116969783).

Chat H (Dec 27, 8:10 AM Panama):
- 1.21.11: 670 of 672 (52080196120), 1.21.10: 669 of 671 (52089503436), all pictures of both looked at. The fails are the tests: a click while the slow world still moves the player is refused, as in Java
  (Teleport not confirmed yet); the server list's 9 instead of 10 fps on a slow machine. Those tests play again: 52111722152 (1.21.11), 52111735883 (1.21.10).
- The advancements screen that shows only a line in 1.21.10 is Minecraft: it keeps the children in a set without order.
- B-807 (sound), B-1006 (ttf) and B-1010 (world after a crash) are fixed. Long rounds: 52089554132 (1.21.11), 52096623454 (1.21.10), 52098553391 (1.21.9). 1.21.9 halves: 52089529686.

Chat H (Dec 27, 4:55 AM Panama):
- Final rounds with the sound fix (B-807): 1.21.11 halves 52080196120, long 52089554132; 1.21.10 halves 52089503436; 1.21.9 halves 52089529686. The long rounds of 1.21.10 and 1.21.9 start when these have linked.
- Long tests on the build before the sound fix (f32b66f): 1.21.11 342 of 342 (52072944367), 1.21.10 312 of 312 (52072991266), 33 minutes twice, memory stays at 465 to 485 MB. 1.21.9 still running (52073037999).
- Pictures come out of the logs with `scripts/dev/sheets.py`.

Chat H (Dec 26, 5:20 PM Panama):
- **1.21.11** runs. FULL run 52000031888: 352 of 363. One bug of ours in it (B-1005, fake logos, fixed), the others were tests that didn't know new names and formats. The next FULL round plays those again
  and all tests that hadn't run yet, except the long ones.
- **1.21.10**: SIMPLE, 188 of 188 (runs 52007707172 and 52010527881: menu world server save keys account realm mouse screens servers). **1.21.9**: SIMPLE, 46 of 46 (run 52009109065: menu world server).
  `scripts/edits_12110.py` has what is different from 1.21.11, `edits_1219.py` nearly nothing. No FULL build of either yet.
- No picture has been looked at yet: Chat H's workspace can't reach GitHub's storage for pictures and files.
- A workspace that can't reach Mojang: `gh workflow run compile.yml --ref <branch> -f version=<id> -f regen=yes` runs the edits on GitHub, prints what doesn't fit and the type errors, and commits the patches.
  Without an edits script it lists which edits of the base don't fit. `scripts/dev/packet_numbers.py` prints the numbers for the test player.
- The renderer for `GpuDevice` is `versions/1.21.11/overlay/eaglercraftonline/gpu`.

# Progress

| Version | State | Who |
|---|---|---|
| 1.20.4 | **finished**, U4 with the compiler fix (B-612) and the memory note (B-210), run 51549349213 (835 of 835, long test twice), `tests/RESULTS-1.20.4.md`. Speed next to 1.14.4 is for maz_35 to test | Chat C |
| 1.20.1 | **finished**, U4 with the compiler fix (B-612) and the memory note (B-210), run 51549363522 (834 of 835, long test twice), the one failure (sign text, B-075, open) passed twice in run 51584576701, `tests/RESULTS-1.20.1.md`. Speed next to 1.14.4 is for maz_35 to test | Chat C |
| 1.20.3 | **finished**, U4 with the compiler fix (B-612) and the memory note (B-210), run 51551080772 (835 of 835, long test twice), `tests/RESULTS-1.20.3.md`. Speed next to 1.14.4 is for maz_35 to test | Chat C |
| 1.20.6 | **finished** (Dec 24, 1:15 AM), U1, run 51516442458 (locked file), long test twice in a row in run 51494577756 with the same game code, `tests/RESULTS-1.20.6.md`. Speed is for maz_35 to test | Chat D, branch `port-1.20.6` |
| 1.20.5 | **finished** (Dec 24, 6:51 AM), U1, run 51561068557 (locked file), long test twice in a row in the same run, `tests/RESULTS-1.20.5.md`. Speed is for maz_35 to test | Chat D, branch `port-1.20.6` |
| 1.20.2 | **finished**, U2, run 51578337461 (long twice), test hopper again in 51615380328, `tests/RESULTS-1.20.2.md` | Chat E, branch `port-1.20.2` |
| 1.20 | **finished**, U2, run 51548727010 (861 of 861, long twice), `tests/RESULTS-1.20.md` | Chat E, branch `port-1.20.2` |

**For Chats D and E:** `main` has a new Chromium tag (B-074: every chat format, singleplayer, no account, own name in F5). Merge `main`, run `scripts/dev/regen.sh` for your versions (tried on Dec 23: 0 errors in 1.20, 1.20.2, 1.20.5 and 1.20.6), and run the new test `tag` on the finished file. Look at its pictures.

**Next for Chat C:** when Chat D or E marks a version as finished on its branch, merge that branch into `main` (only `PROGRESS.md` and `BUGS.md` can conflict), start one build of 1.20.4 to be sure nothing of the shared code changed for it, and send maz_35 the file (`keep: yes` in the workflow).

## A new version on top of a finished one

1. `versions/<id>/version.json` with `id`, `protocol`, `base` (the version it is built on), `manifest` and `manifestSha1` (from Mojang's version list),
   `VERSION` with `1`, and `libraries.txt` (the base's list with the version numbers from Mojang's file).
2. `scripts/dev/setup.sh <id>` gets the game's code next to the repo, in `../port/<id>`. Never copy it into the repo.
3. `scripts/dev/try_edits.py <base> <id>` lists the edits of the base that don't fit.
4. Write `scripts/edits_<id without dots>.py` for those. `scripts/layers.py` explains the words, `scripts/edits_1201.py` is the example.
   Whole files that only this version needs go in `versions/<id>/overlay`. Small changes to our own files are `ours(..)` in the edits script.
5. `scripts/dev/regen.sh <id>` after every change: runs the edits, writes the patches and type-checks everything in seconds.
6. In a commit message, `version: <id>` makes GitHub build that version. Without it 1.20.4 is built.
   Compile check of any version without a push: `gh workflow run compile.yml --ref <branch> -f version=<id>`.

Check by hand for every version: the table in `net/minecraft/network/syncher/EntityDataLayout.java` (`scripts/dev/entity_layout.py <id>` makes it),
and texts with a version number in our own files.

# Progress on 1.20.2 and 1.20 (Chat E)

Steps 1 to 3 are done for both. 1.20.4's code is final since Dec 23, so the full builds of 1.20.2 have started. Runs are listed at the end of this part.
1.20 starts full builds when 1.20.2 can save and reopen a world and 1.20.1 is finished.

- 1.20.2 is between the two others: joining, skins screens and entity Display like 1.20.4, crashes, saving, downloads, Edit World and boats like 1.20.1.
  `edits_1202.py` takes those edits out of `edits_1201.py` by their first words (`like_1201`). If one is renamed there, it stops and says which.
- 1.20 differs from 1.20.1 in 11 files. Only connecting (`Connection`) needed its own edit, and widgets draw in a public method.
- Compared with 1.20.4, both use no new graphics calls and one other shader (`rendertype_translucent_no_crumbling`).
  All 157 shaders compile and 89 programs link in Chrome for both (tests/shaders).
- For Chat C, `shared:` commits: 9c43b35 (test player knows protocol 764), fdbce01 (B-201, affects 1.20.1).
- Decided: 1.20.2 has its own login library class made from both others, because its library (authlib 5) is between them.

Runs of 1.20.2:

- run 1 (51340976520, SIMPLE): menu world save | mouse server. Linked at the first try, **81 of 81 passed**.
- run 2 (51350134799, FULL): long twice, staysserver, structures: **299 of 299**. Every other test: **444 of 446**. The two are the tests' own:
  the new player stood in front of a tree (walking), and a snow golem melts in a hot biome (Java too, `SnowGolem.aiStep`). Both tests don't depend on the place any more.
- run 3 (51385664611, FULL): world twice, every, advancements: **151 of 151**. But the pictures showed bugs no test looked for: B-204 to B-207, and B-605, B-606, B-608 of Chat D.
- quick builds 51403266033 to 51414260858 (SIMPLE): the fixes, with the new tests small, older, languages. All passed in the end.
- **Everything has to run once more on the changed code:** first 1.20, then 1.20.2. FULL, long twice + staysserver + structures | all other tests.
- 1.20: run 51417758517 (FULL) stopped after 421 passed checks, because of B-208 (black flashes, all versions). Quick build 51430608000: 68 of 69, the one was B-209, fixed after it.
- 1.20: run 51433362058 (FULL, everything). After it the same for 1.20.2.
- 1.20: run 51433362058 (FULL, everything): 789 of 789, then the tag (B-074) changed the code. Quick FULL builds with the tag: 83 of 83 for each version.
- **1.20.2 final: run 51474984839 (FULL, long twice, everything, tag, tagtab): 854 of 854**, all 614 pictures looked at. `tests/RESULTS-1.20.2.md`.
- 1.20 final: run 51501574811, running. Test pausesave is new and also has to run on 1.20.2 once.
- New `shared:` commits for Chat C: 2f22513 (test tagtab: tab lists that the server made up), 897ed59 (a branch can have its own key for the locked file).
- The finished versions on `main` need these `shared:` commits too, most of all B-606 (empty Language screen), B-608 and B-206 (older worlds), B-208 (black flashes).

# Progress on 1.20.4

To carry on: read this file and `BUGS.md`, check the running builds, continue with the first open step.
Never sit and wait for a build. Write the next part or review what is already written.
While working, message maz_35 every 30 minutes: what is new, what is running, milestones, a new predicted finish time.

## Plan

**From 26.2:** `platform`, `platform-teavm`, `teavm-compat`, the patched TeaVM 0.13.1 and the standalone linker.
It already replaces `org.lwjgl.*`, `MemoryUtil`, STB, GLFW and OpenAL, has the IndexedDB files, green threads and the server worker.

**From 1.14.4:** mouse lock handling (`platformInput.js`), Realms, Regions, accounts, tag, screen layouts.

**New for 1.20.4:**
- `org.lwjgl.opengl.GL11..GL32C` on WebGL2. The game makes about 80 different GL calls, nearly all in `GlStateManager`,
  so the game's own render code stays almost untouched. 26.2's renderer (GpuDevice) does not fit and is not used.
- GLSL 150 core to GLSL 300 es for the game's core and post shaders.
- `STBTruetype`, `STBVorbis`, `glfwSetCharModsCallback`: 26.2 has no versions of these.
- Server worker, world storage and packet bridge adapted to 1.20.4's class names.

**Not published:** the finished HTML has Mojang's whole game in it, so it isn't put on a public branch, artifact or release.
Browser tests run inside the Actions runner; only logs and screenshots are kept.

## Steps

- [x] Repo, download, remap, decompile (4721 files, 0 failed)
- [x] 1. Compiles (run 5, 0 errors, game + browser layer)
- [x] 2. Main menu (run 51168923025)
- [x] 3. World: make, save, reopen (link 30)
- [x] 4. Mouse lock and input tests, M1 to M13 (run 51180704995)
- [x] 5. Servers through our Wisp (run 51180704995, own test servers)
- [x] 6. Realms, logins, tag (run 51180704995, own test hub and test account server)
- [x] 7. Bug list, long test twice (run 51309243129)

## Builds

- run 1: 361 errors, nearly all from hidden variable names in inner classes. Fixed at the cause in `prepare_game.py`.
- run 2: 115 errors, decompiler generics. The build now keeps Mojang's compiled classes and only recompiles files we change.
- run 3: 1 error left in the game. `platform-teavm` not reached yet.
- run 4: 5 errors in the browser layer. run 5: 0 errors.
- link 2: 46 problems, link 3: 21 (all Mojang Realms upload). Both fixed by cause.
- link 4: every class compiles to browser code (27,813 classes, 167,499 methods, 90 s). Stopped on two file lookups, now read from the page assets.
- link 5: linked with 0 errors. The page was never packaged (B-001), so nothing ran in Chrome.
- link 6: javac error in our new menu code. link 7: linked and packed, but `.gitignore` had kept the page out of the repo. link 8: first real start. Chrome refused the file (B-002). link 9: replaced by 10. link 10: Chrome accepts the file. Assets and storage work, Minecraft stops in Bootstrap (B-004). link 11: all registries load, stops in Language (B-004). link 12: startup done, stops while building the game object: no file channels (B-007). link 13: files work, endless loop in the login library (B-008). link 14/15: own login service, real queues. **First frame drawn** (1:19 AM Dec 22). link 16: listeners attached (B-009), **welcome screen with panorama, logo and buttons seen on a picture**. link 17: first try at a world (tests/game/play.py plays with real mouse and keys, TestView tells it what the game shows). links 18-21: world server without keys, waiting classes, TeaVM fixes. link 22: **world made, walked in, commands work, blocks broken; Java server seen in the list with ping** (2:44 AM). Slow: 267 s for a new world on the runner, 0 fps. links 23-25: joining fails (B-020), crawling menus (B-021). link 27: **menus fast (21 to 41 fps without a graphics card), joined the Java server and chatted both ways** (3:49 AM), dropped after a minute (B-026). The world in its own thread stopped on its own log (B-022). links 28, 29: link errors. link 30: **the world runs in its own thread, 21 fps without a graphics card, saved, reloaded and opened again** (4:15 AM). New world in 95 s. Joining a server froze for 15 s (B-026).

Quick local check before every push: javac of all changed files against the mapped jar takes 3 seconds.

World plan: first run the integrated server inside the page over the game's own local connection. Then move it to a worker for speed.

Shaders: 157 of 157 compile and 89 of 89 programs link in Chrome WebGL2 after `ShaderES` (tests/shaders).

## How to change a game file

Add the edit to `scripts/edits_1204.py`, then run `scripts/dev/regen.sh 1.20.4` (after `scripts/dev/setup.sh 1.20.4` once).
Whole classes of our own go in `versions/1.20.4/overlay`.

## TeaVM traps 26.2 already found (check each in 1.20.4)

- Netty can't find generic types: `Connection`, `PacketEncoder`, `PacketBundlePacker`/`Unpacker`, `Varint21LengthFieldPrepender` need an explicit type check.
- `Throwable.getSuppressed()` can crash on errors that come from JavaScript (`Connection`, `ServerConnectionListener`).
- `System.exit` does nothing. Crash paths must stop the game themselves.
- Data fixers use reflection that doesn't exist. Skip them for current data.
- `Files.find()` can return null, and `Files.createDirectories` can throw for a folder that exists.
- `CompoundTag` and `ListTag` must never store null.
- `SynchedEntityData`: a subclass can be set up before its parent class.
- `SoundEngineExecutor`: `join()` can deadlock.
- `LocateCommand` and worldgen must hand the page back regularly.
- Named groups in `FileUtil`'s regex don't work.
