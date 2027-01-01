# 1.21: who does what (since Dec 26, all due Dec 31)

| Chat | Versions, in this order | Branch | Bug numbers |
|---|---|---|---|
| F | 1.21, 1.21.1, 1.21.4, 1.21.3, 1.21.2 | `port-1.21` | B-801 on |
| G | 1.21.8, 1.21.7, 1.21.6, 1.21.5 | `port-1.21.8` | B-901 on |
| H | 1.21.11, 1.21.10, 1.21.9 | `port-1.21.11` | B-1001 on |

- **1.21.5 U1 is finished and sent to maz_35 (Dec 27, 12:00): full round 52102776378, sent build 52129486517 (realm, spring, menu), rules and ends 52137814903. All nine of Chat F are done.**
- **1.21.6 U1 is finished and sent to maz_35 (Dec 27, 10:30): full round 52087881877, sent build 52124882397.**
- **1.21.8 U2 (52120954119) and 1.21.7 U2 (52120989752) sent to maz_35 (Dec 27, 09:50): Secure Mode fixed (B-904). U1 of both must not be used.**
- **1.21.8 U1 (runs 52084277927, 52109441553) and 1.21.7 U1 (52084327914, 52110528082) are finished and sent to maz_35 (Dec 27, 08:10).** Files for maz_35 are built on branch last8: port-1.21.8 has the key of another chat.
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

# 1.21.8, 1.21.7, 1.21.6, 1.21.5 (Chat G)

- 1.21.8 is built on 1.21.1 (`scripts/edits_1218.py`). All edits fit, 0 errors in the quick check, nothing missing in our own classes.
- **Renderer:** the game only talks to `GpuDevice`, and `RenderSystem` makes it in one place. Ours is `versions/1.21.8/overlay/net/lax1dude/eaglercraft/v1_8/gpu`: the design of 26.2
  (a vertex array per buffer, settings only when they change, blocks padded to their full size, the picture drawn on the page and not copied), with the interfaces of this version.
  Clouds read a texel buffer, which WebGL doesn't have: it's a picture here. Selected text uses a logic operation, which it doesn't have either: done with blending, as before.
- `tests/shaders/DumpPipelines.java` and `pipelines.py`: every pipeline with its own defines in Chrome, in a minute. 1.21.8: 83 of 83 link.
- Entity values: compared with Mojang's own numbers in normal Java, 212 of 212.
- Container clicks send CRC32C checksums since 1.21.5: `versions/1.21.8/overlay/com/google/common/hash/PlainCrc32c.java`, compared with Java's own.
- All test commands were tried on Mojang's 1.21.8 server with `scripts/dev/check_commands.py`, and the test player joins with protocol 772.

**Dec 26, 19:40 Panama: Chat F does all four now, at the same time.**
- 1.21.8: Chrome refused the first build (B-901, fixed). Run 52030542262 (SIMPLE, menu world) 32 of 32, pictures right. Run 52032229716: first FULL, all tests.
- 1.21.7 (run 52032225136) and 1.21.6 (run 52032227400): layers on 1.21.8 with almost nothing in them, 0 errors.
- 1.21.5: layer on 1.21.6, 0 errors. It has the first form of the new renderer, which still draws with plain OpenGL calls, so it uses Mojang's `GlDevice` on our OpenGL (as 1.21.4 does) and not our `gpu` folder (`without` in its version.json).

**The list of Chat G from 1:45 PM:**
1. Nothing has been started in a browser yet. The first link (run 51990960570) had 2 problems, both changed. Read the result of the build of commit 1814c76 (SIMPLE, menu world) first.
2. Look at first in its pictures: GUI, skin preview, open dropdown over other buttons, clouds, selected text, name tag in F5 but not in the inventory, pause menu.
3. Then mouse, server, Realms, all other tests, an early FULL build, the full round, `tests/RESULTS-1.21.8.md`, the file to maz_35.
4. Tests for new things are still missing: happy ghast, harness, locator bar, dialogs, creaking, pale garden, bundles.
5. `versions/1.21.7`, `1.21.6` and `1.21.5` have only `version.json` and `libraries.txt` (same libraries as 1.21.8). Next: `setup.sh` (it was stopped halfway, run it again), `try_edits.py`, `edits_1217.py` and so on.
   1.21.5 has an older form of the new renderer.
6. The private half of `.github/keys/port-1.21.8.pem` is only in Chat G's workspace. If that is gone, make a new pair before a `keep=yes` build.

- **A text without alpha in its color isn't drawn since 1.21.6** (`0xFFFFFF` is invisible, `0xFFFFFFFF` is white). No compiler says so.

# Progress

**Dec 27: new files of all 1.20 versions with the fix of B-807 (crash in the Nether and under water), branch sound-1.20. Sent to maz_35: 1.20.1 U5 (runs 52109261734, 52124965872), 1.20.3 U5 (52112782164, 52133589894), 1.20.4 U5 (52102802377, file 52129540317, uses and ends 52137842966), 1.20.6 U2 (52116664045, file 52141459193, last tests 52148660744), 1.20.5 U2 (52116733748, file 52148596993, last tests 52153178081), 1.20.2 U3 (52133558244, hopper 52169348796), 1.20 U3 (52141430679, keys 52169370328). All seven 1.20 versions are done.**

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

Dec 28: B-1300 (held keys) is fixed in every version, branches held-12111, held-1218, held-121, held-120, held-119, held-117, held-114 (1.14.4), and held-keys in chromium-create and Cobblemon.

```
Held-key fix (B-1300), 2026-12-28

Eaglercraft-Online-1.21-U2.html
  build:   U2 68d48ebd (run 52426856814)
  SHA-256: 846a2d78045a6bf6cbccf564c4ad218a1f89b4ed2f7355536e326075fac58a1e
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.1-U3.html
  build:   U3 68d48ebd (run 52426861661)
  SHA-256: feac5801a65d06a641ec01211002aa615fb0cecaba978c954fe146e645d6cdc1
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.2-U3.html
  build:   U3 68d48ebd (run 52426866906)
  SHA-256: bcc9217928034a8bda9ac75b1f577c36ef9da6f8e9af5f5b310e1515a65eedcd
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.3-U2.html
  build:   U2 68d48ebd (run 52426871856)
  SHA-256: 9c1e52b066181894ec034f555c7e2af2734f7114cfd77172538bdc1d8409c8b8
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.4-U3.html
  build:   U3 68d48ebd (run 52426876990)
  SHA-256: 22babf6855ba07e74a38954e1260d05069beea4d849eec83a521c26be15b4b02
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.5-U2.html
  build:   U2 c9944719 (run 52426831798)
  SHA-256: 963426b75b5202e836fbf7ef68933f5f3600d4c1286be2f13773492bbfb63fd7
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.6-U2.html
  build:   U2 46188f6b (run 52433200848)
  SHA-256: ac19588d80e74e0ed1ec282197e5d15fa6907c6cb87815333ef306349b142a8a
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.7-U3.html
  build:   U3 46188f6b (run 52433203359)
  SHA-256: 04d507cdc910e0eb216618437d6190ec591884304acd0519f84149cf0da8e861
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.8-U3.html
  build:   U3 46188f6b (run 52433205977)
  SHA-256: ac5462d5f9e8c3407cf44c77adfe91904a585755ec9ae0b4a55ab10448b223be
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.9-U2.html
  build:   U2 9e0d253a (run 52433208385)
  SHA-256: 9b181c29fc335100ac1174e8ff3e08975e79e0377c699929b25b0f8c5cb3585f
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.10-U2.html
  build:   U2 9e0d253a (run 52433210703)
  SHA-256: 1ed2adc0215bda69aea78666e5e809d7db69e841853a9471ccb20c1768136987
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.21.11-U2.html
  build:   U2 9e0d253a (run 52433213065)
  SHA-256: 256988726d753ba4f173bc7209c9a683ad479acecd4b5bd94336acfece45f19a
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.20-U4.html
  build:   U4 729bb4dd (run 52426885986)
  SHA-256: fcbc7caca3aeb4cb4e706772b0252e4fc13cfff601217571ef5a814c25a77119
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.20.1-U6.html
  build:   U6 729bb4dd (run 52426892010)
  SHA-256: 6d1e1e24cf2d8647da89c650da922849137590f1886396d6eab35ca8ec9a25b0
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.20.2-U4.html
  build:   U4 729bb4dd (run 52426898126)
  SHA-256: 3bd4cafc74343608de42fa1341bc095da1a432e75a7c055357bd2743ef6e47f3
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.20.3-U6.html
  build:   U6 729bb4dd (run 52426904203)
  SHA-256: d45b74791f11db09f583a9d76fcb612c42eeda43d9915b94a02060990496ccdf
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.20.4-U6.html
  build:   U6 729bb4dd (run 52428318973)
  SHA-256: 7a34533f5fb95f4b2f2a30b74b22f84c413ac17cdb35d745288742e3cdf8ba1f
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.20.5-U3.html
  build:   U3 729bb4dd (run 52426909982)
  SHA-256: 132928bcc0aebf91e39832b5a632862d6208d91fc5e2aa0696e17ae1e5834d40
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.20.6-U3.html
  build:   U3 729bb4dd (run 52426916537)
  SHA-256: 3b596e0c3689f8c4bb0e5b7127ef2c320f6e9cced12fbc94239a9e9859eab113
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.19-U2.html
  build:   U2 6fda9c6c (run 52426926404)
  SHA-256: 8af8169ee9818b6cb46f58a334ce75947244e2b8071de955ebcbcf45fd1d54b1
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.19.1-U2.html
  build:   U2 6fda9c6c (run 52426932176)
  SHA-256: 89766257237354ee26f7e5dd219b7efde34a30863c6d81e446bd996b2f7a8c09
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.19.2-U2.html
  build:   U2 6fda9c6c (run 52426937809)
  SHA-256: d97b6fb66a2298218825434364a8069bd362bfb2997061bd8790df580bcdbb57
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.19.3-U2.html
  build:   U2 6fda9c6c (run 52426943489)
  SHA-256: 7199172a7d202c7eb7eb3c306dd38c6a1655f4ba0310f328289be0d3d36fe0f4
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.19.4-U2.html
  build:   U2 6fda9c6c (run 52426949161)
  SHA-256: 3eaab3322888ce981e8b59e32e273c6d2a92c1cbf911c2bae76d92fa1c180e97
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.18-U2.html
  build:   U2 6fda9c6c (run 52426954773)
  SHA-256: 59ff12e47d401b989301b9896e146649b9f081c51c33a039a340bb62b925c2a7
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.18.1-U2.html
  build:   U2 6fda9c6c (run 52426960406)
  SHA-256: efc457300c61aa57faa53e9eeb5a01db0ac1386137fa307fc978018f61733879
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.18.2-U2.html
  build:   U2 6fda9c6c (run 52426965724)
  SHA-256: 8292d3067c1abbbe03cb36b5db6e5ba9d39c50789aaca16e24ef640fc4bb0656
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.17-U3.html
  build:   U3 5c5a5c27 (run 52427019797)
  SHA-256: 75b70907dabad849dc8099994eb8a5d701837a17a4267c926aa26a3a1a7dc25e
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.17.1-U3.html
  build:   U3 5c5a5c27 (run 52427024401)
  SHA-256: 1d6e75e82b4ff02672e9caed66dc376cb7cb099133d5dbcd9718d7026695bb7e
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.16-U2.html
  build:   U2 5c5a5c27 (run 52426987041)
  SHA-256: 10ee11fe226193714f0d4e0c9a5426a44df99297ef18a883ae4f6e9f783a1d67
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.16.1-U3.html
  build:   U3 5c5a5c27 (run 52426992295)
  SHA-256: 6a6e4f8e909b80d97501354981f7fb37748474a65d6a02d791c02054f4999d95
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.16.2-U2.html
  build:   U2 5c5a5c27 (run 52426997518)
  SHA-256: 9cf6c9eb86b2b902e7d8077764965100706585816fd7e6b41be295c42c336498
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.16.3-U2.html
  build:   U2 5c5a5c27 (run 52427002881)
  SHA-256: 0202500e6e662d94890414366b3af4dda14286bd99af372d9ce1dcb4c0947134
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.16.4-U3.html
  build:   U3 5c5a5c27 (run 52427008425)
  SHA-256: 325ddbb288e87cbf6165088917d222e66f9ca07c78e55c1d918f77b2f989bc45
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.16.5-U3.html
  build:   U3 5c5a5c27 (run 52427013724)
  SHA-256: 8055fb4166938fea301485556ce51a3a895206f97a5ff6a1a2c20f94620425be
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.15-U2.html
  build:   U2 04118d90 (run 52424377678)
  SHA-256: 322625fac75fa6c2b04ef3a75e11b5175073e32d685f986d07e815534ae280e5
  tests:   PASS, input test 66 of 66, all checks 68 of 68

Eaglercraft-Online-1.15.1-U2.html
  build:   U2 5c5a5c27 (run 52426975870)
  SHA-256: 3324577ba4a5a16f55dd7ff400c3ceec96dcb5a3471695c9f6f59f9d6c9a9cc1
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.15.2-U2.html
  build:   U2 5c5a5c27 (run 52426981211)
  SHA-256: 745a587fe4bf6717d7788db5fbdbf11970cd1d9686a0f33fa0bddf4ce4d0816c
  tests:   PASS, input test 66 of 66, all checks 115 of 115

Eaglercraft-Online-1.14.4-U30.html
  build:   U30 (run 52424795325)
  SHA-256: 5d2ec418fb8d49735165eb26ab8c942b14fe8f93cf6c985306e2ca6bcf3a1e11
  tests:   PASS, input test 64 of 64, all checks 64 of 64

Eaglercraft-Online-1.20.1-Create-U5.html
  build:   U5 4bd7ae90 (run 52433215330)
  SHA-256: c6e88934bfddfefe8fae52384fc1f81c472c9a5181cd940c5a69c5d8b9440c40
  tests:   PASS, input test 65 of 65, all checks 122 of 122

Eaglercraft-Online-1.20.1-Cobblemon-U2.html
  build:   U2 872a088a (run 52440870741)
  SHA-256: 8e3ae369573023fd46828b5710f0760dc3cbf404a2f185c621ca55d87e872103
  tests:   PASS, input test 65 of 65, all checks 126 of 126
```

Dec 29: B-1301, B-1302, B-1303 in every version. scripts/finished: how page scripts get into finished files (1.8.8, 1.12.2, 26.2, 26.4), and the join of a real server.

```
V1 launcher builds, 2026-12-29: held keys (B-1300), Eaglercraft login and wss:// (B-1301), server list (B-1302), region reconnect (B-1303)
The page scripts were refreshed after most GitHub tests; the tries on play.goofysmp.com were made with exactly these files.

Eaglercraft-Online-1.21-U3.html
  build:   U3 b613b6c3 (run 52627692987)
  SHA-256: c49f58a2c9f059e969deaa2892626822fc2c259bb158c276416a0fb98985806f
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.1-U4.html
  build:   U4 b613b6c3 (run 52627699095)
  SHA-256: fa00becfd547dc90a75bc06b8958b7358c9e1b9d3465f861d2810a00f2756d0d
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.2-U4.html
  build:   U4 b613b6c3 (run 52627705198)
  SHA-256: 9b7d59384b583d5723ebc72944776095ab33ac344aaa3a2a1824573e98af1913
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.3-U3.html
  build:   U3 b613b6c3 (run 52627711090)
  SHA-256: e4422d0c5a551e9fc0529ac339eb563a3d27bfeb4f9464a0cf71a69d1e4f4d9e
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.4-U4.html
  build:   U4 b613b6c3 (run 52627717186)
  SHA-256: 561fe4a3daa4c86d20a39a70eb14c2bb24b678dcbcd261723012763dca8bc334
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.5-U3.html
  build:   U3 754288e7 (run 52627667705)
  SHA-256: 106e6290a2c3be2ebe3d997ff54b674a6742b5ca712a3e5cdaf328e9c0eba9bf
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.6-U3.html
  build:   U3 754288e7 (run 52627673644)
  SHA-256: c6503a3b9fd5c76610203e3388c1d2e57ea5cd5cbcbb9e085aa3da4b48e5d0f8
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.7-U5.html
  build:   U5 24a79c72 (run 52633614709)
  SHA-256: ad1a092641a5dedcee382745c6a5ecaff8eb0cc0a9a77bda34371510284a89f3
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.8-U4.html
  build:   U4 754288e7 (run 52627686073)
  SHA-256: 157cc489d990e41f06c5e3670a537325f43c3554094cbd82c2ef507f5f55293a
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.9-U3.html
  build:   U3 c9fef95b (run 52634572488)
  SHA-256: 7b145daef4fe04669e14cd78d814c5995ba46e7b4b97c4e8956f4037f84d1490
  tests:   124 of 125 on GitHub: the server list drew 7 pictures a second there, 10 wanted (no graphics card). Repeated on this file: 11, PASS, server test 14 of 14
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.10-U3.html
  build:   U3 02c81d1b (run 52627661558)
  SHA-256: 4fe760052da153c4cd38cd17308075adef1cb1c17cfed8554b5c24b1f26ea89d
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.21.11-U3.html
  build:   U3 02c81d1b (run 52627637792)
  SHA-256: 311e8b93ffce314f0086e312ae4b1b4434e12f46edfb98d7f78ca24c1bbe8c42
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.20-U5.html
  build:   U5 7aa079e2 (run 52627723375)
  SHA-256: b6924196eebe0920c4535f16a1ea77a78f7b9be07086ed83d7426fc7cf677faa
  tests:   PASS, all checks 125 of 125
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.20.1-U7.html
  build:   U7 7aa079e2 (run 52627643659)
  SHA-256: 8fc81abfbee57767301757f5a486b05b6489d81c73a7f17c3643cf4cf2d0fdcd
  tests:   PASS, all checks 125 of 125
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.20.2-U5.html
  build:   U5 7aa079e2 (run 52627729354)
  SHA-256: 73eb390d010024be88ba1ee8182084dfc98a934294d8bc85e7ba74dbeaf4ce35
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.20.3-U7.html
  build:   U7 7aa079e2 (run 52627735284)
  SHA-256: 36d0c34e5581023ae2f43e34e8617085b4bae31deff600c994a1d26e24726a49
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.20.4-U7.html
  build:   U7 7aa079e2 (run 52627864590)
  SHA-256: 3ce4e745a670cd139f52ed13aa76d0ff1addbdf8045bfa9dc945eef381cb7ecc
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.20.5-U4.html
  build:   U4 7aa079e2 (run 52627741121)
  SHA-256: 2a01c1d472d022573fd8822da51ce6233c4c48f2d41fa0fcae8626fad02ea761
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.20.6-U4.html
  build:   U4 7aa079e2 (run 52627746989)
  SHA-256: 941d86af26925fd80175a83455a9a38171691fc255fcbad9489bf6dabe1b38e2
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.19-U3.html
  build:   U3 3cae113d (run 52639937377)
  SHA-256: 462fafb39fdb6f2e00eb221c4274c952a23dcf3135af67a213a55ab82e5bdf22
  tests:   PASS, all checks 125 of 125
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.19.1-U3.html
  build:   U3 0e2e68b0 (run 52627758915)
  SHA-256: b372baa28cac9a838a11e0f2c69b36bcc7905549ca8d6eff4e047e43cdafd4ec
  tests:   PASS, all checks 125 of 125
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.19.2-U3.html
  build:   U3 0e2e68b0 (run 52627764830)
  SHA-256: 104ffcf4312d1f2ae0dad38ce8b5712458e4e2c6ead27192e7293e5d42bfe67c
  tests:   PASS, all checks 125 of 125
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.19.3-U3.html
  build:   U3 3cae113d (run 52639944968)
  SHA-256: 5c8ae941a4944768d6dfabad5decc00f6c5825e5df79527ab298c5ef44f2aae7
  tests:   PASS, all checks 125 of 125
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.19.4-U3.html
  build:   U3 0e2e68b0 (run 52627776483)
  SHA-256: 2b04ecba0f92eaa2da0e61f855a30bb68a00d2074411664c2af64fdd5f946c0a
  tests:   PASS, all checks 125 of 125
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.18-U3.html
  build:   U3 0e2e68b0 (run 52627782514)
  SHA-256: 7c4551928dc4bee775b3d3288e4924b4d9edbd9591a62fc94ad04f6eefb97fbe
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.18.1-U3.html
  build:   U3 3cae113d (run 52639941293)
  SHA-256: 1eab2dd6c1fee81a4a8f26a956ac05f0e19ccd06432f13fcf8460bdffa8f5d74
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.18.2-U3.html
  build:   U3 3cae113d (run 52634575935)
  SHA-256: f251455b23c0250ec69219c78ca2a1d39812fc92ffd5ec7b245331336bcd7c90
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.17-U4.html
  build:   U4 78228867 (run 52627844528)
  SHA-256: 59ae18585d824c3b7f823c5a537dd321f0e716bbe16cec5dd38c814294bbc760
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.17.1-U4.html
  build:   U4 78228867 (run 52627851662)
  SHA-256: cc775b27342c9e7e357eb38e917ca954cc0f7d260f19033af8e175faaa8d6510
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.16-U3.html
  build:   U3 78228867 (run 52627801312)
  SHA-256: 0a711c05dbdf5b5237a7dd2ad6deb121755b20068adb77112989b3d63869209c
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.16.1-U4.html
  build:   U4 78228867 (run 52627808441)
  SHA-256: e26df8754f108993900d2976aa933d7be3a99ef9090dce71db7e0df51576958c
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.16.2-U3.html
  build:   U3 78228867 (run 52627816135)
  SHA-256: 22c54da602b596d538e03a50d7669fa6fc6dff412ca66445d929646915a5405c
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.16.3-U3.html
  build:   U3 78228867 (run 52627823138)
  SHA-256: 51f3b4dd499e8af3189052643cd25b836f1ed95386e6695844b19a9dc8ef339f
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.16.4-U4.html
  build:   U4 78228867 (run 52627829677)
  SHA-256: cdf21972ee412a0176d06b25652e95c5c7ba1f547d71c1861a67c3706ceddbb2
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.16.5-U4.html
  build:   U4 78228867 (run 52627837323)
  SHA-256: 990755d7f36f4386c27f52a47a6e7d33e113c7b05b243f9db9cb2b6609a2f8da
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.15-U3.html
  build:   U3 78228867 (run 52627858337)
  SHA-256: f4f65502f7f904c353be1ac752d2c7afc656396e35f6c3e2185f5f1b45c546a1
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.15.1-U3.html
  build:   U3 78228867 (run 52627795603)
  SHA-256: 0d91db0dc1849f8b76b8851372324a15df2150211393b526360bd0ea02847631
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.15.2-U3.html
  build:   U3 78228867 (run 52627630289)
  SHA-256: 253d4a66bdcad24c07821fa828fb1807ff1995fc6939f07f144eebb09e0223be
  tests:   PASS, all checks 125 of 125
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-1.14.4-U31.html
  build:   U31 (run 52633768324)
  SHA-256: abf85648ec16d8f3b788b8c31c9c62c79a58f9908f532808decc162469923f79
  tests:   PASS, input 64 of 64 (on this file)
  server:  joined play.goofysmp.com

Eaglercraft-Online-1.20.1-Create-U6.html
  build:   U6 4677d505 (run 52627872938)
  SHA-256: c106633d826131494e03c841050513c79a1d2d9fd3fd87e83a0deb3cc1736536
  tests:   PASS, all checks 109 of 109
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.20.1-Cobblemon-U3.html
  build:   U3 58a2d5b6 (run 52627881141)
  SHA-256: 570cb19cdf02b3de06adb08a968c5e88aebbd8eda6db5a0b685cfdfbcefdc426
  tests:   PASS, all checks 101 of 101
  server:  play.goofysmp.com ends every login of this game version itself; the GitHub test joined an Eaglercraft test server

Eaglercraft-Online-1.8.8-U15.html
  build:   the last finished build with new page scripts; its menu still shows the old number
  SHA-256: 0acc0cb218b214dd6f1b73f6a8be18dfbb105f7432b0ddb5ae33a76bf5a860c0
  tests:   server join only; NO held-key fix in this one
  server:  reaches the password screen of play.goofysmp.com (this version sets its password before joining; none was entered)

Eaglercraft-Online-1.12.2-U2.html
  build:   the last finished build with new page scripts; its menu still shows the old number
  SHA-256: cbbc328923b4945a613aaca6f2d1fc855a2c440e1895c5a70451ffcd02eee3aa
  tests:   server join only; NO held-key fix in this one
  server:  as 1.8.8

Eaglercraft-Online-26.2-Premade-U15.html
  build:   the last finished build with new page scripts; its menu still shows the old number
  SHA-256: a8fbcee0d932cdc4e0569965d1cf7d272c5fd2ac0fee6389d24afa5a7fb31ad0
  tests:   server join only; NO held-key fix in this one
  server:  joined play.goofysmp.com with wss:// and as a plain address

Eaglercraft-Online-26.2-Dawn-U15.html
  build:   the last finished build with new page scripts; its menu still shows the old number
  SHA-256: 3f8066d736e13ec8e6ed19f4afcbe11278139b26751e59271a4a9ba8757e62fe
  tests:   server join only; NO held-key fix in this one
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-26.2-Lunar-U15.html
  build:   the last finished build with new page scripts; its menu still shows the old number
  SHA-256: 40f2cf608ec1a8668be1f1820c21f80b18d8fffd2139a52f7af5a02c4bb75b0c
  tests:   server join only; NO held-key fix in this one
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-26.2-OneClient-U15.html
  build:   the last finished build with new page scripts; its menu still shows the old number
  SHA-256: 7b700a3ed72de7959eec88c7eb8c5a94b1536133ad96badec029ed54bff35248
  tests:   server join only; NO held-key fix in this one
  server:  joined play.goofysmp.com with wss://

Eaglercraft-Online-26.4-U15.html
  build:   the last finished build with new page scripts; its menu still shows the old number
  SHA-256: 18582db1d21f1c5dea45afd46f292c63138e30f22370921b5b276f80464c0f61
  tests:   server join only; NO held-key fix in this one
  server:  reaches play.goofysmp.com, which only lets in 1.7.2 to 26.3
```

- 26.3 WASM U2 and Rust 26.3 U5 built and handed over (B-1304). Nothing deployed.

- 2026-12-30: 40 new builds (1.15 to 1.21.11, Create, Cobblemon) with B-1305 and B-1306, all tests passed; 31 joined play.goofysmp.com, the other 9 (1.19 to 1.20.1, Create, Cobblemon) are ended by that server. Nothing deployed.
