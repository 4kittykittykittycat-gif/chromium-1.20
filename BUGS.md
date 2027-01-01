# Bugs

B-605 (the hint on top of the crash report), B-606 (empty Language screen) and B-608 (worlds from older versions can't be converted) from Chat D are also in 1.20.2 and 1.20.
Their fixes are taken over here (`git cherry-pick`), they are described on branch `port-1.20.6`. Seen working in 1.20.2: B-605 and B-606 in run 51408852872 (pictures), B-608 together with B-206 in run 51414260858.

## B-1306 | fixed | online | all versions
What happens: "invalid uri character" when joining; wss:// says that nothing answers though the server is there; "Invalid session" without any help.
How to make it happen: a space or https:// in the address; wss:// for a server that only has the Java way in; a name that belongs to a Microsoft account on a server that checks such names.
Found in build: by maz_35, 1.21.1 U4.
Fix, and commit: WispTcp.address cleans the address; server-net.js takes the Java way when no websocket answers at a wss:// address, and says what to do when the server wants a Microsoft account. The first server in the list may take 6 seconds instead of 2.5 before the others start (B-1302 on slow computers).
Tested again in build: the page's script against real servers. The builds: see PROGRESS.md.

## B-1303 | fixed | online | all versions
What happens: no server answers any more until the page is loaded again.
How to make it happen: the connection to the Wisp region is lost once (sleep, another Wi-Fi, a long time without use).
Found in build: 26.2, then shown in every version with tests outside the game.
Real cause: the Wisp library never opens a new connection: "Multiplexor task ended", forever.
Fix, and commit: wispcraft-login.js opens a new one when it is needed next, and tries again.
Tested again in build: the connection cut on purpose, the next try answers after 0.2 s.

## B-1302 | fixed | online | all versions
What happens: in the server list some servers stay at "Pinging...", others come after seconds, and after Refresh it is others.
How to make it happen: open Multiplayer with several servers in the list, right after a start.
Found in build: by maz_35. Shown in 1.15.2 U2 (two of three) and 1.20.1 (all of them, also after Refresh).
Real cause: the list starts several threads at once. The first use of a class sets it up, and a second thread that comes in between sees it half finished: "NullPointerException: key". What was set up wrong stayed wrong.
Fix, and commit: WispTcp: the very first connection goes alone until its answer is there. server-net.js: looks names up at two name servers and remembers them for 5 minutes, and asks a silent server once more.
Tested again in build: test list, and the real list of 1.15.2 and 1.20.1.

## B-1301 | fixed | online | all versions
What happens: "Invalid session" on servers that other Eaglercraft games can join, and wss:// addresses don't work at all.
How to make it happen: join play.goofysmp.com without a Microsoft account.
Found in build: by maz_35. Shown in 1.15.2 U2.
Real cause: the ports only had the Java way in (over Wisp). The Eaglercraft login over a websocket was never brought along, so the game always came to the server's Java side, which wants a Microsoft account.
Fix, and commit: server-net.js speaks the Eaglercraft login (versions 3 to 5) for wss:// and ws:// addresses. A plain address stays a Java server. Only when it wants a Microsoft account and nobody is signed in, the Eaglercraft entrance at the same name is used, if there is one.
Tested again in build: test eagler, and real joins of play.goofysmp.com.

## B-1300 | fixed | big | all versions
What happens: a held key or button stays pressed after its release: the player goes on jumping, crouching or walking.
How to make it happen: hold Space on a slow moment, leave the window and come back before the game's next frame, let go meanwhile. Or let go in front of a flood of key repeats.
Found in build: by maz_35. Shown in 1.18.2 U1 and 1.14.4 U29 with the test held.
Real cause: the page forgot its keys when the focus was lost but didn't tell the game when the focus was back within a frame; a full list of key events dropped releases; a release without a key name was dropped; a mouse button let go outside the canvas wasn't seen; a release the browser never sends was never made up for.
Fix, and commit: PlatformInput and GLFW: "let go of everything" is an event in the same order as the keys, releases are never dropped, a key lets go of what it pressed, and Shift, Ctrl and the buttons are compared with what the browser says in later events. Keys that are really down stay down.
Tested again in build: test held (tests/game/held.py) in every version.

## B-807 | fixed | crash | all versions, also 1.20 to 1.20.6
What happens: the game crashes while a sound that starts over and over is played: the air of the Nether and being under water (the only sounds of the game that are streamed and loop). "requested new array is too large", in LoopingAudioStream.
How to make it happen: stay in one biome of the Nether for 4 to 7 minutes, or under water for 4 to 5 (worked out from the length of the real sounds; in the run about 5 minutes).
Found in build: run 52065781409 (1.21, aa9a9b4), test uses.
Real cause: TeaVM's BufferedInputStream doubles its memory at every end of the sound, also when nothing is missing. Shown with the class itself: 100 KB read 14 times, 1 GB of memory, then the crash. Before that it takes more and more memory.
Fix, and commit: LoopingAudioStream keeps the bytes of the sound once (edits_121.py). For 1.20 to 1.20.6 on branch sound-1.20 (edits_1204.py), b813078.
Tested again in build:
- Tested again in the finished builds of all seven 1.20 versions (Dec 27): 1.20 U3, 1.20.1 U5, 1.20.2 U3, 1.20.3 U5, 1.20.4 U5, 1.20.5 U2, 1.20.6 U2.

## B-075 | open | small | all versions, seen in 1.20.1
What happens: very rarely the text of a new sign is lost. The player sees it until the world is opened again, but the world has an empty sign: "tried to change non-editable sign".
How to make it happen: put down a sign on a very slow page. One click is then long enough to place the sign and to use it.
Found in build: run 51549363522 (1.20.1 U4), test uses. Seen 3 times in all runs so far.
Real cause: the world opens the sign's editor twice. The second screen replaces the first, and closing the first sends an empty text. After one text the world takes no more. Minecraft Java has the same weakness with a slow connection.
Fix, and commit: not yet. Idea: when the editor of the same sign is open already, don't open it again.
Tested again in build:

## B-074 | fixed | visual | all versions
What happens: the Chromium tag is missing in chat lines with other formats (ranks, arrows, a color per letter), always in singleplayer, and always without an account.
How to make it happen: a server that writes "name ➜ hi" or "★ name [Lv. 50] hi". Any singleplayer world. A page without a signed-in account.
Found in build: by maz_35
Real cause: the sender was only searched before the first ":" or ">", there was no logo without a server address, and the page answered nothing without an account.
Fix, and commit: ChromiumTag looks for the sender in the signature, then in what the parts of the line do (insertion, "/msg name", player hover), then for the first player of the tab list in the text without color codes.
The own name always has a logo, the page remembers its color (chromium.tag.v1). It's over the own head in F5, and the tab list also comes when alone in a world: the game shows neither. A logo that somebody else puts into a text is taken out. New test "tag".
Tested again in build: tests tag and tagtab in U3 of 1.20.1 (runs 51464534055, 51504269735) and 1.20.3 (runs 51467910068, 51504257478), pictures looked at. 1.20.4: test tag in run 51464519127. U3 of 1.20.4 (runs 51496114069, 51509233503), pictures looked at.

## B-210 | fixed | small
What happens: the note "Memory is almost full" is wider than a small window (854x480), its first letter is cut off. All versions.
How to make it happen: a small window, memory almost full (test rest, picture memory-message).
Found in build: run 51501574811 (1.20)
Real cause: the note is one long line, `EaglercraftOnline.java` in the shared overlay.
Fix, and commit: the note breaks into lines (`SystemToast.multiline`), a `shared:` commit on port-1.20.2.
Tested again in build: run 51561068557 (1.20.5): the whole note can be read at 854x480. run 51548727010 (1.20 FULL), picture memory-message: the whole note is there. U4 of 1.20.4 and 1.20.1 (test memorynote on the finished files) and 1.20.3 (run 51551080772): the whole note can be read.

## B-209 | fixed | small
What happens: two wrong error messages at every start: "Couldn't set icon" (1.20 and 1.20.1) and "Failed to read Realms storage" (1.20). Nothing is broken, but they hide real errors.
How to make it happen: start the game and read the console.
Found in build: run 51417758517 (test older)
Real cause: the game's window icons are not packed, a tab has its own. And 1.20 only knows the old exception for "no such file", TeaVM throws the newer one.
Fix, and commit: no icon is loaded (edits_1201.py), both exceptions count as "no file yet" (edits_120.py).
Tested again in build: run 51433362058, 1.20 FULL (789 of 789), test older: nothing complains U3 of 1.20.1 (run 51464534055) and 1.20.3 (run 51467910068), pictures looked at. U3 of 1.20.4 (runs 51464519127, 51496114069), pictures looked at.

## B-208 | fixed | visual
What happens: the whole screen is black for a moment, also crosshair and hotbar. All versions. This is probably B-611 of Chat D.
How to make it happen: open a world where a lot has to be loaded, like an older one (test older): the picture taken right then was black in 2 of 2 runs here.
Found in build: runs 51408852872 and 51414260858, by searching all 740 pictures for black ones.
Real cause: `Minecraft.runTick` wipes the screen, draws the next picture into its own target, and copies it to the screen at the end. When drawing has to wait for another
thread in between, the page goes on and shows the wiped screen.
Fix, and commit: the screen isn't wiped (edits_1204.py). The finished picture covers all of it. Every picture of every test is checked for black now, and older takes 12 of them at that moment.
Tested again in build: run 51430608000 (1.20). 12 of 12 pictures at that moment are fine, before 2 of 2 were black in the same kind of build. U3 of 1.20.1 (run 51464534055) and 1.20.3 (run 51467910068), pictures looked at. U3 of 1.20.4 (runs 51464519127, 51496114069), pictures looked at.

## B-207 | fixed | small
What happens: U2 of 1.20.1, 1.20.3 and 1.20.4 says "U1" in the main menu.
How to make it happen: look at the main menu of a build whose VERSION is 2.
Found in build: none, found by reading after main's U2.
Real cause: the number was written in two places, `VERSION` and `EaglercraftOnlineBuild`.
Fix, and commit: the build takes it from `VERSION` (apply_patches.py).
Tested again in build: U3 of 1.20.1 (run 51464534055) and 1.20.3 (run 51467910068), pictures looked at. U3 of 1.20.4 (runs 51464519127, 51496114069), pictures looked at.

## B-206 | fixed | lost world
What happens: a world from 1.19.4 opens, but none of its chunks can be read ("Failed to read chunk"), and saving it never ends. All versions, also with the fix of B-608.
How to make it happen: import a world from Mojang's 1.19.4 and open it (test older).
Found in build: run 51408852872
Real cause: "Cannot clone Cloneable type java.util.BitSet". Mojang's converter copies a BitSet through reflection (Commons Lang, ObjectUtils.clone), which TeaVM only allows for methods it was told about.
Fix, and commit: the build allows BitSet.clone (ChromiumConfigReflectionSupplier). It's the only place in the converter that uses reflection.
Tested again in build: run 51414260858 (1.20.2). Chest, sign and wolf are there, also after saving, and saving ends. Mojang's own 1.20.2 server gives the same answers for the same world. U3 of 1.20.1 (run 51464534055) and 1.20.3 (run 51467910068), pictures looked at. U3 of 1.20.4 (runs 51464519127, 51496114069), pictures looked at.

## B-205 | fixed | small
What happens: the note about an automatic name ("Default Username Detected") doesn't come for some names. All versions.
How to make it happen: a new player whose automatic name is like "YeerYeeg1234", Edit Profile, Done.
Found in build: run 51405156374, a picture was missing.
Real cause: a mistake in TeaVM's text patterns. In a group with an exact count, like (yee|yeer){2}, it doesn't go back and try the other words. 39 of 169 word pairs failed.
Compared with real Java in 200,000 random patterns: also wrong for (?:..){2}, rarely for x*? and (?:..)+ with a dot. The game itself and its libraries have no pattern of the first kind.
Fix, and commit: the words are written twice instead of {2}. All 169 pairs are right.
Tested again in build: run 51407618253, the note came, and the test now asks for it every time. All 169 word pairs checked outside the browser. U3 of 1.20.1 (run 51464534055) and 1.20.3 (run 51467910068), pictures looked at. U3 of 1.20.4 (runs 51464519127, 51496114069), pictures looked at.

## B-204 | fixed | visual
What happens: in a window of 320x240 the version line of the main menu is drawn over the copyright line, the note about an automatic name runs off
the screen, and the title of Multiplayer starts under the Regions box. All versions.
How to make it happen: make the window 320x240 and look at the bottom of the main menu.
Found in build: run 51350134799, on a picture. The tests only looked at buttons, and only at two screens in this size.
Real cause: both lines together are wider than the window.
Fix, and commit: when they don't fit next to each other, the word "Minecraft" is left out. The note gets two lines, the title moves next to the box, Players & Bans has a shorter hint. New test "small": all our own screens at 320x240.
Tested again in build: runs 51407618253 (1.20.2) and 51430608000 (1.20). Test small passed, all pictures at 320x240 looked at. U3 of 1.20.1 (run 51464534055) and 1.20.3 (run 51467910068), pictures looked at. U3 of 1.20.4 (runs 51464519127, 51496114069), pictures looked at.

## B-203 | fixed | memory
What happens: not seen, found by reading after B-069. 1.20.2 needs about 100 MB more after every visit to a server or a world, until the browser stops it.
How to make it happen: join and leave a server a few times (test again, test staysserver).
Found in build: none
Real cause: the same as B-069. Minecraft 1.20.2 also makes the drawing buffers of its chunk builder anew for every world and never gives them back. Since 1.20.3 it uses the same ones again.
Fix, and commit: 1.20.2 keeps the chunk builder like 1.20.1 (edits_1202.py, there it's called SectionRenderDispatcher).
Tested again in build: run 51350134799. Staysserver: 543 MB after the first and the eighth visit. Again: 562 MB after ten.

## B-202 | fixed | lost world
What happens: not seen, found by reading after B-067. 1.20.2 can't open a world whose level.dat is damaged, although there is a copy.
How to make it happen: damage level.dat, then play the world (test rest).
Found in build: none
Real cause: the same as B-067. Minecraft 1.20.2 reads this file exactly like 1.20.1, only 1.20.3 and later use the copy.
Fix, and commit: 1.20.2 takes the fix of 1.20.1 (edits_1202.py).
Tested again in build: run 51350134799 (test rest): the damaged file is in the log, the world opened from the copy.

## B-201 | fixed | lost data
What happens: not seen, found by reading. In 1.20.1 and 1.20 a player's advancements could not be read back, or stop the save.
How to make it happen: 1.20.1 or 1.20, get an advancement, save, open the world again.
Found in build: none
Real cause: `PlayerAdvancements` tells Gson its types through Java generics, which TeaVM doesn't keep. Since 1.20.2 the game does it another way.
Fix, and commit: the types are named (`Types.of`), in edits_1201.py, commit fdbce01. Outside the browser, 50 advancements give the same file as real Java.
Tested again in build: run 51433362058, 1.20 FULL (789 of 789), test advancements: a done and a half done one are kept

## B-001 | fixed | small
What happens: the browser test ran 14 minutes on a "file not found" page and looked like a frozen game.
How to make it happen: let `scripts/package.sh` fail.
Found in build: link 5
Real cause: the asset packer needed a desktop class that isn't in this repo, and the workflow hid its error behind `tail`.
Fix, and commit: own packer `make_epk.py`, the step fails on errors, the test refuses a missing file and ends itself if the page freezes.
Tested again in build: link 8, packed, checked and served.

## B-002 | fixed | crash
What happens: Chrome refuses the whole game file, "global.set expected type ... found ref.cast".
How to make it happen: open the page.
Found in build: link 8
Real cause: our stand-in for Java's ScheduledThreadPoolExecutor didn't extend ThreadPoolExecutor, and the server list keeps one in a field of that type.
Fix, and commit: written again as a real subclass with cooperative threads. `tests/java/CompareHierarchy.java` compares all 230 stand-ins with real Java. 55 other differences are parts the game doesn't use, as far as is known.
Tested again in build: link 10, Chrome runs the file.

## B-003 | fixed | small
What happens: a build mistake told the player "This game needs a newer browser".
How to make it happen: B-002 in a new Chrome.
Found in build: link 8
Real cause: every compile error was blamed on an old browser.
Fix, and commit: only says so when the browser really is old.
Tested again in build: link 43: the message for old browsers only comes in an old browser

## B-004 | fixed | crash
What happens: the game stops while starting: "Bootstrap", IllegalArgumentException without a message.
How to make it happen: open the page.
Found in build: link 10
Real cause: translations with %d go through Java's text replacement with a group that can be empty. TeaVM fails on that.
Fix, and commit: replaced by hand in Language. Same kind of mistake looked for in all 32 text patterns of the game: \h, \v and named groups fixed in GlslPreprocessor, StringUtil and FileUtil, and in our own ShaderES.
Tested again in build: link 12, startup gets through.

## B-005 | fixed | lost data
What happens: not seen, found by reading. Synced entity values could get wrong numbers, so entities would be garbage on servers and in worlds.
How to make it happen: a child entity class sets up before its parent.
Found in build: none
Real cause: TeaVM doesn't promise Java's order for setting up classes.
Fix, and commit: fixed table made from the 1.20.4 classes (91 classes, 205 values). It stops the game if it ever doesn't match.
Tested again in build: links 27 and 30. Pigs, sheep and players on a real server look and move right.

## B-006 | fixed | freeze
What happens: not seen, found by reading. Starting a sound could wait forever.
How to make it happen: any sound.
Found in build: none
Real cause: the game waits for its sound thread, and a page has one real thread.
Fix, and commit: sound work runs right away.
Tested again in build: link 30. Sounds start in worlds and on servers without a freeze.

## B-007 | fixed | crash
What happens: "FileChannel.open is unsupported in the browser runtime" while the game is being built.
How to make it happen: open the page.
Found in build: link 12
Real cause: the game keeps logs and worlds open as files, and the stand-in for that was empty.
Fix, and commit: TMemoryFileChannel, keeps the file in memory and writes it back in one piece. 8 checks in tests/java/FileChannelCheck.java pass outside the browser.
Tested again in build: link 13, startup gets through.

## B-008 | fixed | crash
What happens: "Maximum call stack size exceeded" while the game is being built.
How to make it happen: open the page.
Found in build: link 13
Real cause: two mistakes. Mojang's login library asked Mojang for its keys, which this game must never do. And our stand-in for Java's timers ran "try again in a minute" at once, inside itself, forever.
Fix, and commit: own login service that never contacts Mojang. Executors now queue their work on cooperative threads, and timers really wait. Same mistake looked for elsewhere: all nine kinds of executor had it.
Tested again in build: link 15, first frame drawn.

## B-009 | fixed | crash
What happens: crash one second after the first frame, "reading 'devicePixelRatio'" of nothing.
How to make it happen: open the page.
Found in build: link 15
Real cause: the keyboard, mouse and window listeners were never attached. In 26.2 the game's Window class does it, in 1.20.4 nothing did.
Fix, and commit: attached when the game creates its window (GLFW.glfwCreateWindow).
Tested again in build: link 16, the game stays up and reaches the welcome screen (picture checked).

## B-010 | fixed | cosmetic
What happens: the main menu warned about a "32-bit system", and that check asked Mojang's own Realms server (Chrome refused it).
How to make it happen: open the page.
Found in build: link 17
Real cause: the game looks for "64" in Java settings a browser doesn't have.
Fix, and commit: the browser counts as 64-bit. Mojang's Realms client never asks anything. The page refuses any outside address for the game's Java code, and tests fail if an address that isn't ours is asked for.
Tested again in build: link 19, no outside address asked for.

## B-011 | fixed | crash
What happens: a new world never opens.
How to make it happen: Singleplayer, Create New World.
Found in build: link 18
Real cause: the world's server makes encryption keys to check Mojang accounts. A browser has none, and this game never needs them.
Fix, and commit: skipped.
Tested again in build: link 19, startup gets past it.

## B-012 | fixed | freeze
What happens: the game hangs on a dirt screen when a world's server crashes while it starts.
How to make it happen: B-011.
Found in build: link 18
Real cause: the game waits for the server's progress without looking whether it is still alive. Also in the original.
Fix, and commit: it looks for a crash while it waits, and the game's loop ends after a crash is shown.
Tested again in build: link 19, a crash while starting shows the crash screen.

## B-013 | fixed | crash
What happens: "CompletableFuture observed before completion" while a new world is made.
How to make it happen: Singleplayer, Create New World.
Found in build: link 19
Real cause: our stand-ins for Java's waiting classes refused to wait. The world's server waits for its chunk workers.
Fix, and commit: they give the page's thread back and look again. Same mistake fixed in futures, tasks, latches, queues and semaphores. 8 checks in tests/java/WaitingCheck.java pass outside the browser.
Tested again in build: link 21, the world is made and the player joins.

## B-014 | fixed | data loss
What happens: "Chunk header is truncated", chunks that were never saved are read as damaged.
How to make it happen: make a new world.
Found in build: link 21
Real cause: TeaVM gives out direct memory without clearing it, Java promises zeros. A new region file's table of contents was full of rubbish.
Fix, and commit: the memory is cleared (wasm-toolchain/teavm-eagler-patch/fixes), and region files use ordinary memory.
Tested again in build: link 22, no damaged chunks in a new world.

## B-015 | fixed | crash
What happens: crash in ParticleEngine.tickParticle soon after joining a world.
How to make it happen: open a world with particles.
Found in build: link 21
Real cause: a bug in TeaVM's ArrayDeque. Removing an item while going through the list skipped the next ones and then read empty places. The game uses that list in many places.
Fix, and commit: corrected copy of the class. Compared with real Java in 20,000 random runs: 3,092 wrong before, 0 after.
Tested again in build: link 22, the world stays open and can be played.

## B-016 | fixed | performance
What happens: making a world takes about 5 minutes on the test machine (4 slow cores without graphics card).
How to make it happen: make a new world.
Found in build: link 21
Real cause: measured in link 32, 172 s for a world. A third went into searching places for all 128 strongholds before the first chunk. Waiting for each other cost up to 8 ms each time, because browsers stretch "right away" to 4 ms. The rest is honest work of a build that isn't optimized yet.
Fix, and commit: a stronghold's exact place is only searched when a player comes near it. Threads take turns through messages: 5,000 turns in 46 ms instead of 20 s.
Tested again in build: link 37: 65 to 112 s instead of 5 minutes

## B-017 | fixed | data loss
What happens: nothing seen yet. Found by comparing TeaVM's basic types with real Java after B-015.
How to make it happen: tests/java/CollectionsCheck.java, 4,000 random runs per type.
Found in build: link 21 and all before
Real cause: BitSet lost or changed bits when written out (light data and saves use that). PriorityQueue lost its order after a removal from the middle. TreeMap deleted past the end of a part, and several of its functions only returned null. ArrayList and LinkedList iterators went wrong after adding or removing.
Fix, and commit: corrected copies in wasm-toolchain/teavm-eagler-patch/fixes. Before: up to 3,964 of 4,000 runs wrong. After: 0 for all ten types.
Tested again in build: links 36 to 42: worlds, inventories and commands work with the corrected classes

## B-018 | fixed | keyboard
What happens: Ctrl+A, Ctrl+C and Ctrl+V do nothing when a frame takes long.
How to make it happen: press Ctrl+A quickly while the game is slow.
Found in build: link 22
Real cause: the game asks whether Ctrl is held while it handles the A. It got the state at the end of the frame, when Ctrl was already up again.
Fix, and commit: the game now sees keys as held in the order they were pressed. Leaving the window also lets go of every key and button.
Tested again in build: link 30. Ctrl+A works in text boxes at 21 fps.

## B-019 | fixed | mouse
What happens: Escape can't close a menu in a window when Chrome keeps the key for itself.
How to make it happen: not seen, found by reading the code. The part that passes Escape on was not connected in 1.20.4.
Found in build: link 22
Real cause: nobody listened to PlatformInput's Escape handler.
Fix, and commit: GLFW passes it on as a normal Escape key.
Tested again in build: link 38: M1 to M7 pass both ways

## B-020 | fixed | online
What happens: joining a server fails.
How to make it happen: join any Java server with compression on (nearly all).
Found in build: link 23
Real cause: two things. Our stand-in for Java's Inflater couldn't read from buffers, which every compressed packet needs. And the page was so slow on the server list that the login timed out first (B-021).
Fix, and commit: the Inflater methods are written.
Tested again in build: links 27 and 30, joined a real 1.20.4 server with compressed packets.

## B-021 | fixed | performance
What happens: 0 to 1 fps in every menu on the test machine.
How to make it happen: open the page without a graphics card.
Found in build: link 23
Real cause: measured. 89% of the time went into sending the animated block textures (water, lava, fire) to the graphics card 20 times a second, also in menus, and into setting the same texture settings again each time.
Fix, and commit: no block animations without a world, in a world only for textures something shows, and repeated settings are skipped.
Tested again in build: link 27. 21 fps in the menu, 41 on the server list, the page's thread is 90% free.

## B-022 | fixed | freezes
What happens: a world never opens, "Reading world data..." forever.
How to make it happen: open any world with the world in its own thread.
Found in build: link 27
Real cause: the game sends everything printed to the log, and in the world's thread the log was itself printing: one line repeated itself forever.
Fix, and commit: the thread's log keeps the real output from before the game replaces it.
Tested again in build: link 30. The world opens, 21 fps without a graphics card, and opens again after a reload.

## B-023 | fixed | visual
What happens: armor, dropped items, cracks in blocks and some mobs are not drawn. The console says "Vertex shader input type does not match".
How to make it happen: enter any world.
Found in build: link 22 and 27
Real cause: nine of Mojang's shaders take whole numbers as if they were decimals. Desktop drivers don't mind, WebGL draws nothing.
Fix, and commit: ShaderES corrects the input type for all shaders.
Tested again in build: link 42: armor, frames, items, cracks and shine seen on pictures

## B-024 | fixed | lost worlds
What happens: the autosave only reached memory. Closing the tab without "Save and Quit" would have lost everything since the world was opened.
How to make it happen: found by reading, before anybody lost anything.
Real cause: world files stay in memory while they are open, and Minecraft's autosave never asks for them to be written out.
Fix, and commit: every save writes them out, every 45 seconds instead of 5 minutes, and at once when the tab is hidden or the game is paused. A world can only be open in one tab. If the browser refuses to store it, the player is told.
Tested again in build: link 36 and 37: two saves by itself, the block is there after the tab was closed without saving

## B-025 | fixed | servers
What happens: the name chosen in Edit Profile, a Microsoft account and the chosen skin were ignored in worlds and on servers until the next start (the skin always).
How to make it happen: change the name, open a world.
Real cause: 1.20.4 keeps the name from the start of the program.
Fix, and commit: the game asks for the current name, id and skin each time.
Tested again in build: link 38: the game has the account's name

## B-026 | fixed | servers
What happens: a server drops the player after about a minute with "Timed out".
How to make it happen: join a server on the test machine.
Found in build: link 27
Real cause: measured. Joining a world throws away 100,000 chunk buffers, and for each one our graphics layer searched through all of the others: 15 of 20 seconds. The page stood still and the server gave up.
Fix, and commit: a buffer knows whether anything uses it, and buffers are only made when they are first filled.
Tested again in build: link 32. Joined twice, stayed, left, kicked with the right reason.

## B-027 | fixed | visual
What happens: a crash showed a white page full of technical details, and the player's name was in it.
How to make it happen: any crash.
Real cause: the screen was the old Eaglercraft one.
Fix, and commit: one screen with the error, the version, the build and "Copy bug report". Tokens, realm codes and server addresses are taken out. An open world gets 30 seconds to save itself.
Tested again in build: link 38

## B-028 | fixed | worlds
What happens: a new world starts the player at 0, 0, 0, inside the ground.
How to make it happen: make a world with the world in its own thread.
Found in build: link 30
Real cause: Minecraft reads "nobody has played here yet" back as a player at 0, 0, 0. It normally never opens such a world from its files, we always do.
Fix, and commit: an empty player counts as no player. This also helps worlds imported from servers.
Tested again in build: link 32. The player starts on the ground at the spawn point.

## B-029 | fixed | worlds
What happens: when a world opens, hundreds of errors "Failed to bulk scan chunk", and it opens slower. No chunk is lost.
How to make it happen: open a world a second time.
Found in build: link 30, 32
Real cause: TeaVM's InflaterInputStream.skip reads the skipped part into the array that still holds the packed data. The game skips when it checks whether chunks come from an old version.
Fix, and commit: corrected copy in fixes/. tests/java/SkipCheck.java: 500 of 500 runs wrong before, 0 after.
Tested again in build: link 34. No such error left, and the world opened in 32 s instead of 121.

## B-030 | fixed | lost worlds
What happens: a block placed 75 seconds before the tab was closed was gone.
How to make it happen: slow machine, new world, close the tab during the first autosave.
Found in build: link 32
Real cause: an autosave only reached the browser's storage when all of its chunks were packed, which took longer than that.
Fix, and commit: finished chunks are written every 5 seconds while a save runs.
Tested again in build: link 36 and 37

## B-031 | fixed | mouse
What happens: on a computer with a slow graphics card, the mouse and keys react seconds late although the game says 20 fps.
How to make it happen: play without a graphics card.
Found in build: link 32
Real cause: after 50 ms without a sign from the browser the game drew the next picture anyway, so pictures piled up at the graphics card and everything waited behind them.
Fix, and commit: a new picture is only drawn when the browser asks for one.
Tested again in build: link 34. 44 fps in a world on the same machine, and the mouse answers at once.

## B-032 | fixed | memory
What happens: memory grows all the time while playing, about 1 GB per hour, in the page and in the world.
How to make it happen: play for a long time over new land and in other dimensions (long test, "memory doesn't grow without end").
Found in build: seen by reading after link 32's profile, measured in runs 51207103351 and 51215752564.
Real cause: every background thread has its own copies of some caches (100 KB each, like the one for hidden block sides). The game starts thousands of short threads. TeaVM keeps those copies in a map that is tidied up through a reference queue, and that queue never gets anything in our page, so the copies stayed for ever.
Also: places of texture settings were remembered for every draw (corrected earlier), and the world kept up to 2000 finished chunks per dimension only to unload them later.
Fix, and commit: a thread's values are kept in the thread and go with it. Weak maps look for dead entries themselves before they grow. At most 200 to 400 chunks wait for unloading, and at most 12 region files per kind and dimension stay open (they are in the memory as a whole). `tests/java/LeakCheck.java`: 495 MB before, 20 MB after.
Tested again in build: run 51232713369. The page: 466 MB after 8 minutes, 485 MB after 31. The world: 322 and 408 MB (more land open). Before the fix 713 to 1317 and 303 to 570.

## B-033 | fixed | online
What happens: joining a server that is off only says "Disconnected".
How to make it happen: join an address where nothing runs.
Found in build: link 34
Real cause: Wisp opens every connection at once and closes it when nobody is there, so it looked like a normal end.
Fix, and commit: when nothing at all was heard, the screen says that nothing answered and what to check.
Tested again in build: link 36

## B-034 | fixed | visual
What happens: "Player Skin" and "Java Skin" are drawn over each other in Edit Profile.
Found in build: link 34
Real cause: the label was centered.
Fix, and commit: left, like in the guide.
Tested again in build: run 51088038810: picture of Edit Profile is right

## B-035 | fixed | performance
What happens: making a world got slower after the faster scheduler, 475 s.
How to make it happen: make a new world.
Found in build: link 34
Real cause: before the first chunk, Minecraft looks into 4,096 chunk places for chunks from before 1.18, one after the other, and each look waits for another thread. Only 5% of the time was real work.
Fix, and commit: worlds made here are marked, and skip that search. Waiting threads look less often as long as others work.
Tested again in build: link 37: 65 to 112 s on the test machine

## B-036 | fixed | performance
What happens: opening Resource Packs for the first time and closing it loads all of the game's files again. Clicks do nothing meanwhile.
How to make it happen: new profile, Options, Resource Packs, Done.
Found in build: link 36
Real cause: the list of packs goes from empty to "vanilla", which the game takes for a change.
Fix, and commit: that step doesn't load anything. caa205b
Tested again in build: run 51088038810: Resource Packs closes at once, other buttons work right after

## B-037 | fixed | lost worlds
What happens: the last block placed before Save and Quit was gone after a reload.
How to make it happen: a world that is seconds behind (slow computer), place a block, Save and Quit at once.
Found in build: link 36
Real cause: the page closed the connection while the world still had the player's last packets waiting, and Minecraft drops those after a disconnect.
Fix, and commit: closing now waits its turn behind them (WebLink.closeWhenDone, WorldHost).
Tested again in build: link 38: the last block is there

## B-038 | fixed | freeze
What happens: during the save test nothing answered for 26 minutes, right after placing a block and pausing.
How to make it happen: not known yet. It may be the test itself: it asks Chrome to crash the page and waits for an answer.
Found in build: link 36
Real cause: not known yet. The tests now kill the page from outside, and report any page that doesn't answer for 4 minutes with what the test was doing.
Fix, and commit:
Tested again in build: link 37: no freeze any more. It was the test, not the game

## B-039 | fixed | online
What happens: after "Disconnect" the player stays on the Java server until they join again or close the page. A closed realm keeps its connection to the hub too.
How to make it happen: join a server through Wisp, leave, look at the server.
Found in build: link 37
Real cause: the Wisp library in wispcraft-login.js never sends the "close" message, its close() waits forever. Our other versions use the same library.
Fix, and commit: server-net.js notes the number of every connection and sends "close" itself. Tried alone in Chrome against a Wisp server: the other side closes at once.
Tested again in build: link 38: the server sees the player leave, twice

## B-040 | fixed | visual
What happens: the Chromium logo in chat and the tab list is an empty box.
How to make it happen: be in a realm with another Chromium player.
Found in build: link 37
Real cause: make_assets.py put our own files one folder too high in the page's files.
Fix, and commit: right folder. Versions built on another one now also get its files.
Tested again in build: link 38: logo seen in chat, tab list and over a head

## B-041 | fixed | online
What happens: "Internal Exception: Protocol error" on servers that check accounts.
How to make it happen: join a server with online-mode=true.
Found in build: link 37
Real cause: Minecraft asks for the character set "ISO_8859_1", which TeaVM only knows as "ISO-8859-1".
Fix, and commit: edits_1204.py, Crypt.
Tested again in build: link 38: signed in, the session is accepted

## B-042 | fixed | lost worlds
What happens: "Export World" stops with "Error: -5" and the download is not complete.
How to make it happen: export a world that has an empty file in it (left over when the browser died during a save).
Found in build: link 37
Real cause: TeaVM's Deflater treats "nothing to do right now" as an error. Java returns 0.
Fix, and commit: fixed TDeflater in our classlib fixes. tests/java/ZipEmptyCheck.java fails without it and passes with it.
Tested again in build: link 38: exported, imported and opened again

## B-043 | fixed | lost worlds
What happens: a new player who never picked a name is another player after every reload. Advancements, statistics and rights are gone.
How to make it happen: new profile, play a world, reload, open it again.
Found in build: link 37
Real cause: the random first name of the profile was never saved.
Fix, and commit: EaglerProfile keeps and saves the name of the first start.
Tested again in build: link 38: same player in five starts

## B-044 | fixed | lost worlds
What happens: after opening a world the player falls through the ground, down to -363, and everything is black.
How to make it happen: open a world on a slow computer, so that the ground arrives some seconds late.
Found in build: link 38
Real cause: the client says about every chunk that it is there, so the player falls through the ones that aren't. On a computer they arrive at once.
Fix, and commit: the player only moves when the chunk is there, or when flying (edits_1204.py, LocalPlayer).
Tested again in build: link 39: on the ground in all four starts

## B-045 | fixed | mouse
What happens: pressing Escape twice quickly closes only one screen.
How to make it happen: Options, Music & Sounds, Escape twice within a quarter of a second.
Found in build: link 38
Real cause: one Escape can arrive as a key and as a lost mouse lock, so everything within 250 ms counted as the same press.
Fix, and commit: only a key after a lost lock (or the other way round) is the same press.
Tested again in build: link 39

## B-046 | fixed | visual
What happens: fonts in .ttf files from resource packs show as the normal font.
How to make it happen: a resource pack with a "ttf" font.
Found in build: none, found by chat D by reading (B-601)
Real cause: STBTruetype was empty.
Fix, and commit: TrueTypeFont.java reads and draws them. Compared with FreeType in three fonts and three sizes: same letters, same widths, pixels differ by 1 of 255 on average. For 1.20.5 and later the FreeType stand-in can use the same class. Not for .otf fonts.
Tested again in build: run 51107643583, see the picture packs-*-world-with-pack

## B-047 | fixed | mouse
What happens: after leaving a world, a kick or a lost connection the browser still holds the mouse. Menus work with the game's own cursor, but the mouse can't leave the page without Escape.
How to make it happen: join a server, get kicked, move the mouse out of the page.
Found in build: 1.20.3's first run (test M9)
Real cause: menus over a world keep the lock on purpose, and nothing gave it back when the world was gone.
Fix, and commit: PlatformInput.leftWorld when the world is gone.
Tested again in build: link 41: free on the crash screen, 1.20.3 after a kick next

## B-048 | fixed | lost worlds
What happens: a block that was there for two automatic saves is gone when the tab is closed without saving.
How to make it happen: slow computer, new world, place a block at once, wait 90 seconds, close the tab.
Found in build: link 39 (it was fine in links 36 and 37)
Real cause: probably that an automatic save skips every chunk with work going on around it. The game now says in its log how many that were.
Fix, and commit: finished chunks are saved also then (edits_1204.py, ChunkMap).
Tested again in build: link 41: the block is there after closing the tab and after killing the browser

## B-049 | fixed | crash or freeze
What happens: some seconds after coming back to a tab that was in the background, "Connection Lost: Timed out" in your own world.
How to make it happen: play, switch to another tab for 100 seconds, come back, wait 15 seconds.
Found in build: link 39
Real cause: the world asks every 15 seconds if the player is still there. The answer was still on its way when the tab went to sleep.
Fix, and commit: that question is only for guests, not for the player in this browser (edits_1204.py, edits_1201.py).
Tested again in build: link 41: 100 s in the background

## B-050 | fixed | crash
What happens: the optimized build crashes with "dereferencing a null pointer" while a command is typed.
How to make it happen: FULL build, wait until the browser has cleaned up memory once, type /give.
Found in build: first FULL build (link 41)
Real cause: a cleaned up weak reference reaches the game through a function that only JavaScript calls. TeaVM's optimizer thinks the queue is always empty and removes the code that handles it.
Fix, and commit: worker-bootstrap.js never puts anything in that queue. Same for every version, also for 1.20.5 and later.
Tested again in build: link 42: 20 minutes of commands in the optimized build

## B-051 | fixed | lost worlds
What happens: after "The browser stopped the game's graphics", reloading at once loses the last blocks.
How to make it happen: place a block, lose the graphics (WEBGL_lose_context), reload within a few seconds on a slow computer.
Found in build: link 41
Real cause: saving goes on after the page has stopped, and the screen didn't say when it was done.
Fix, and commit: the screen says "Your world is being saved. Wait with reloading." and then "Your world is saved. You can reload now."
Tested again in build: link 43: the screen says so, the block is there

## B-052 | fixed | mouse
What happens: in a browser that can't hold the mouse, you can't look around and nothing says why (test M11).
How to make it happen: a browser without requestPointerLock.
Found in build: link 41
Real cause: the message only existed for a refused lock.
Fix, and commit: a line on the screen says so.
Tested again in build: run 51088038810: test M11 passes

## B-053 | fixed | lost worlds
What happens: with a full disk, chunks that can't be saved are only mentioned in the log. The player sees nothing.
How to make it happen: fill the browser's storage while playing (test "storage").
Found in build: link 43
Real cause: the message was only shown when a whole file failed to close, not for a single chunk.
Fix, and commit: also for a chunk (edits_1204.py, IOWorker).
Tested again in build: run 51097659514: the message shows

## B-054 | fixed | lost worlds
What happens: with blocked storage (some private windows) the warning before playing didn't show when there was no world yet.
How to make it happen: block IndexedDB, click Singleplayer (test "storage").
Found in build: run 51088038810
Real cause: without worlds the list goes on to the screen for a new one at once, before the warning.
Fix, and commit: the warning waits half a second and shows on either screen.
Tested again in build: run 51097659514

## B-055 | fixed | lost worlds
What happens: a block placed a few seconds before pausing was gone when the browser was killed 15 seconds later.
How to make it happen: place two blocks in one chunk within 10 seconds, with an automatic save in between, pause, kill the browser (test "save").
Found in build: run 51091703627 (1.20.3), once in three tries
Real cause: Minecraft doesn't save a chunk again within 10 seconds. The save when pausing left it out and still said that everything was kept.
Fix, and commit: saving on request forgets about those 10 seconds (edits_1204.py, ChunkMap).
Tested again in build: run 51107643583: test save passes

## B-056 | fixed | gameplay
What happens: boats don't move.
How to make it happen: put a boat on water, get in, hold W (test "boat").
Found in build: run 51081055078
Real cause: a mistake in TeaVM, the program that turns Java into browser code. In Java, a comparison with NaN ("not a number") is always false. TeaVM turned "not greater" into "less or equal", so NaN could count as greater than zero. A boat that touches no ground gets 0/0 as its friction and must ignore it. Here it used it, and its speed became NaN too.
Fix, and commit: the patched compiler compares like Java everywhere (ProgramParser, OptimizingVisitor, ExprOptimizer, GlobalValueNumbering, WasmRuntime). tests/java/NanCheck.java gives the same 105 results in Chrome as in Java, before the fix 27 were different. Every game built with this compiler has the mistake, also our 26.2.
Tested again in build: run 51107643583: a boat on water goes 7.8 blocks

## B-057 | fixed | crash
What happens: dividing a whole number by zero, or making an array with a negative size, stops the page instead of giving an error that the game can handle. A guest in a realm could stop the host's world with a broken packet.
How to make it happen: tests/java/ErrorsCheck.java in the browser.
Found in build: none, found by comparing 1,450 lines of Java rules with real Java after B-056
Real cause: WebAssembly stops everything there, and TeaVM doesn't look first. Also, a "catch" that only ever gets errors of this kind was compiled as if nothing could arrive.
Fix, and commit: the patched compiler checks first and throws Java's own exceptions.
Tested again in build: runs 51154435853, 51162367486 and 51168923025 (test every, 121 of 121 checks); tests/java/ErrorsCheck.java

## B-058 | fixed | gameplay
What happens: small wrong results: the remainder of big numbers (2,000,000 % 24,000.5 for example), rounding of halves below zero, minus zero, and java.util.Random ignoring its seed.
How to make it happen: tests/java/SemanticsCheck.java in the browser.
Found in build: none, found by comparing with real Java
Real cause: shortcuts in TeaVM.
Fix, and commit: exact versions (WasmRuntime, TMath, TRandom). 24,000 random calculations give the same results as Java.
Tested again in build: the same runs; tests/java/SemanticsCheck.java

## B-059 | fixed | crash
What happens: after about two minutes in the End the world stops with a crash report.
How to make it happen: go to the End, stay near the main island (test "rest", test "every").
Found in build: run 51103159724 (1.20.1). Every version of ours before had it.
Real cause: Minecraft makes the dragon's behaviors by reflection. TeaVM only allows that for classes it was told about.
Fix, and commit: made directly (edits_1204.py, EnderDragonPhase).
Tested again in build: runs 51112396871 (1.20.3) and 51116913131 (1.20.4): five minutes in the End

## B-060 | fixed | worlds
What happens: a data pack that is a folder can't be loaded. The world with it only opens in "safe mode".
How to make it happen: import a world that has a folder in datapacks (test "every").
Found in build: run 51116913131. Every version of ours before had it.
Real cause: TeaVM's Files.find stops with an error at every folder, and its paths can't be gone through name by name (iterator() gave nothing), aren't equal to themselves, and get relative paths wrong.
Fix, and commit: TFiles corrected, TDefaultPath written again.
Tested again in build: run 51154435853: a world with a data pack folder opens, its functions run

## B-061 | fixed | crash
What happens: when something fails while a file is being closed, the first error gets lost and a different one shows up. Arrays.copyOfRange, String.isBlank and Collectors.joining also differ from Java.
How to make it happen: tests/java/LibraryCheck.java in the browser.
Found in build: none, found by comparing 82 lines of library features with real Java after B-060
Real cause: mistakes in TeaVM's library.
Fix, and commit: TThrowable, TArrays, TString, TCollectors, Duration.toSeconds.
Tested again in build: the same runs; tests/java/LibraryCheck.java

## B-062 | fixed | performance
What happens: the world stands still for 30 to 70 seconds on the test machine when somebody enters the End or the Nether, or goes far away. Making a world waits just as long.
How to make it happen: /execute in minecraft:the_end run tp @s 100 60 0 (test "ends").
Found in build: run 51126519418, measured in run 51148860331
Real cause: while one thread waits, it lets the others go first with Thread.yield. In TeaVM that only does something once every 100 ms, so every file and every hand-over between threads took 100 ms or more. Half of the time nobody worked.
Fix, and commit: GreenExecutor gives real turns (sleep of 0 ms).
Tested again in build: runs 51154391781 and 51154435853: 114 files take 0.6 s instead of 25 s; the End 21 s instead of 65 s, that is real work

## B-063 | fixed | mouse
What happens: on a slow computer, a quick Shift+click in a chest or furnace picks the item up instead of moving it over.
How to make it happen: Shift down, click, Shift up, all within one slow frame (long test: furnace, chest).
Found in build: run 51168923025
Real cause: all waiting keys were handled before all waiting clicks, so Shift was already let go when the click came.
Fix, and commit: keys and clicks are handled in the order they happened (GLFW, PlatformInput).
Tested again in build: run 51180704995 (long: smelting, long: chest keeps things)

## B-064 | fixed | performance
What happens: after a fast flight over new land the world stands still: nothing answers, and the land comes in slowly.
How to make it happen: sprint-fly for a minute over land nobody has seen, on a slow computer (long test).
Found in build: run 51180704995
Real cause: Minecraft lets the player fly into land that isn't made yet. For every step into such a chunk the world stops everything else until the chunk is done (`handleMovePlayer`, `getChunkForCollisions`), 3 to 6 seconds each.
Fix, and commit: in the own world the player waits at the edge until the land is there (LandAhead). The world never has to stop for them.
Tested again in build: run 51188249791 (three flights over new land: the land is there right away, no waiting during the flight)

## B-065 | fixed | freeze
What happens: waiting for a thread that has already ended (`Thread.join`) waits for ever.
How to make it happen: `tests/java/LeakCheck.java`. In the game it could stop the sound or the end of a world.
Found in build: found with the small check for B-032, never seen in the game.
Real cause: TeaVM doesn't look whether the thread still lives.
Fix, and commit: it does now (TThread).
Tested again in build: run 51232713369 (long test) and `tests/java/LeakCheck.java`, which ends now

## B-066 | fixed | crash
What happens: "The game crashed" on the server list when the Wisp region can't be reached. It happens now and then, not every time.
How to make it happen: open Multiplayer while the region is down or the internet is gone, and refresh a few times (test servers).
Found in build: run 51240908143 (test servers, 1 of 418 checks)
Real cause: the library for Wisp (wispcraft-login.js) throws a socket away, and the browser still brings news about it a moment later. The library calls that a mistake ("closure invoked recursively or after being dropped"), and our page stopped the game for every mistake on the page.
Fix, and commit: news about something that was thrown away is ignored in the library, and a mistake in that library never stops the game: only the connection is lost.
Tested again in build: run 51266814866: test servers with 12 refreshes while the region is down, and a mistake in the library on purpose

## B-067 | fixed | lost world
What happens: 1.20.1 can't open a world whose level.dat is damaged ("Errors in currently selected data packs"), although there is a copy.
How to make it happen: damage level.dat, then play the world (test rest).
Found in build: run 51243400320 (1.20.1). 1.20.3 and 1.20.4 offer the copy by themselves.
Real cause: Minecraft 1.20.1 stops at the first file it can't read. Java 1.20.1 has the same mistake.
Fix, and commit: the damaged file is written down in the log and the copy (level.dat_old) is used.
Tested again in build: run 51269502181 (1.20.1, test rest: the world opens again)

## B-068 | fixed | small
What happens: with the tab in the background the world stands still, but the page goes on: the time runs ahead and the player keeps falling, and jumps back when the tab is opened again.
How to make it happen: hide the tab for 100 seconds in the own world (test keys, "the time stood still").
Found in build: run 51243400320 (1.20.1)
Real cause: only the world was told about the hidden tab.
Fix, and commit: the page pauses with it.
Tested again in build: run 51266814866 (27 ticks in 100 seconds, was 2032)

## B-069 | fixed | memory
What happens: 1.20.1 needs 108 MB more after every visit to a server or a world, until the browser stops it.
How to make it happen: join and leave a server a few times (test again, test staysserver).
Found in build: run 51243400320, measured in run 51275869111 (552 MB after the first visit, 1294 MB after the eighth)
Real cause: Minecraft 1.20.1 makes the drawing buffers of its chunk builder anew for every world and never gives them back. Java has the same mistake. Later versions give them back.
Fix, and commit: the chunk builder is kept and used again.
Tested again in build: run 51312229148 (test again: 557 MB after the second visit and after the tenth)

## B-070 | fixed | crash
What happens: with full storage the game stops when a command is typed (1.20.3 and 1.20.4).
How to make it happen: fill the browser's storage, type a command (test storage).
Found in build: run 51245419268 (1.20.3)
Real cause: the game writes command_history.txt after every command and expects an IOException when that fails. Our storage threw something else, which nobody catches.
Fix, and commit: every failed write, new folder, rename and delete tells the game in the way Java does (EaglerVirtualFilesystem).
Tested again in build: run 51279551238 (test storage)

## B-071 | not a bug | mouse
What happened: after leaving a world and opening it again, the camera looked about 30 degrees higher than where the last block was placed.
Real cause: the test itself moved the mouse back to the middle of the window before it opened the pause menu. The camera turned with it, by exactly as much (run 51303968138, every movement recorded). Test world now checks that.

## B-072 | fixed | keyboard
What happens: on a slow computer, text typed on a sign right before Escape is lost, and the letters act as keys in the game.
How to make it happen: type and press Escape within one slow frame (test jumps, long test: "hanging sign", "chiseled bookshelf").
Found in build: run 51266814866 (1.20.4)
Real cause: Escape was handled at the start of a frame, before the keys and clicks that came earlier.
Fix, and commit: Escape has its place in the order of events, like every key and click (GLFW).
Tested again in build: run 51293883139 (test jumps: 2.5 seconds without a frame, then text, Escape and a key)

## B-073 | fixed | account | all versions
What happens: after signing in with Microsoft, Edit Profile shows a default skin instead of the account's, until the page is loaded again.
How to make it happen: Edit Profile, Sign in with Microsoft, Login with Java, back to Edit Profile. Done and opening it again doesn't help (test accountskin).
Found in build: U1 of 1.20.1, 1.20.3 and 1.20.4, by maz_35's main chat
Real cause: EaglerProfileScreen read the worn skin only when it was made. After signing in the same screen comes back with the old choice, and Done, Capes and Import/Export wrote that choice over the account's skin. The name in the box had the same problem on the way back to the own profile, and an account that is used a second time didn't bring its skin again.
Fix, and commit: the screen reads skin and name again whenever it opens or the account changes, also when the skin arrives later. It never writes a skin while the account's is worn, and Add Skin and Clear List are hidden then. The player's own skin is remembered and comes back with "Use my Eaglercraft Online profile" (EaglerProfileScreen, EaglercraftOnlineAccounts).
Tested again in build: U2 of 1.20.4 (run 51410843697), 1.20.1 (51413306620) and 1.20.3 (51415803514), test accountskin on the finished file, all passed. On the old code 10 of its checks fail (run 51413300534).

## B-601 | fixed | visual | 1.20.5 and later
What happens: fonts in .ttf files, which some resource packs and servers use, show as the normal font.
How to make it happen: use a resource pack with a "ttf" font.
Found in build: none, found by reading.
Real cause: the game draws them with FreeType since 1.20.5, a native library.
Fix, and commit: our own TrueTypeGlyphProvider on the font reader of B-046, with FreeType's sizes. Compared with FreeType in 4 fonts and 3 sizes: 6,290 of 6,309 letters are exactly as wide. Not for .otf fonts.
Tested again in build: run 51403896399 (1.20.5), letters from a .ttf font are in the chat.

## B-602 | fixed | crash | 1.20.5 and later
What happens: not seen, found by reading. Every entity would stop the game.
How to make it happen: open a world.
Found in build: none
Real cause: our fixed table (B-005) gives out the numbers of synced values. This version also asks how many a class has, and that question went to the game's own list, which stays empty.
Fix, and commit: EntityDataLayout.count answers it. The table is made again for 1.20.6 (207 values, 6 classes different).
Tested again in build: run 51351206727. Wolves, armadillos, pigs and players work, and all 380 numbers are the same as in the original.

## B-603 | fixed | crash | 1.20.5 and later
What happens: the game can't be built, "Method FileUpload.<init> was not found".
How to make it happen: build 1.20.6.
Found in build: run 51339842555, the first one. It was the only error.
Real cause: Mojang's world upload for paid Realms has one more parameter in this version, and our empty stand-in didn't.
Fix, and commit: added. My check for missing methods stopped looking too early and now finds this kind before a build.
Tested again in build: run 51351206727, links without errors.

## B-604 | fixed | performance | 1.20.5 and later
What happens: every menu except the main menu is slow, 11 fps in the server list on the test machine (26 in the main menu).
How to make it happen: open Multiplayer on a computer with a weak graphics card.
Found in build: run 51351206727
Real cause: since 1.20.5 the game blurs what is behind every menu, in every frame.
Fix, and commit: the blur is off at first. Options, Accessibility Settings, Menu Background Blur turns it on.
Tested again in build: run 51369462390, 49 fps in the server list instead of 11.

## B-605 | fixed | visual | all versions
What happens: "Click to keep playing" lies on top of the crash report.
How to make it happen: a crash while playing with the mouse locked.
Found in build: run 51351206727, seen on the picture. The test didn't notice.
Real cause: the crash screen frees the mouse, and the page takes that for a lost lock.
Fix, and commit: the crash screen hides it (index.html, a commit of its own starting with "shared:").
Tested again in build: run 51356991883, the picture of the crash screen is clean.

## B-606 | fixed | visual | all versions
What happens: the Language screen is empty, no other language can be chosen.
How to make it happen: Options, Language.
Found in build: run 51356991883, seen on the picture. The test only looked whether the screen opens.
Real cause: the list of languages is in Mojang's pack.mcmeta, and make_assets.py left that file out.
Fix, and commit: it is packed, in the place where the game looks for it. New test "languages".
Tested again in build: run 51369462390, the list is full and Pirate Speak could be chosen.

## B-607 | fixed | visual | 1.20.5 and later, the others look the same in the code
What happens: "Minecraft 1.20.6 U1 by maz_35" and the copyright line are drawn over each other in a very small window.
How to make it happen: main menu at 320x240.
Found in build: run 51356991883, seen on the picture.
Real cause: together they are wider than the window.
Fix, and commit: the word "Minecraft" goes when there is no room (edits_1206.py).
Tested again in build: run 51403896399 (1.20.5), the picture at 320x240 has both lines next to each other.

## B-608 | fixed | lost worlds | all versions
What happens: a world from an older Minecraft can't be converted, although Import World says it can.
How to make it happen: import a world from an older version. Seen first as "Failed to load options" with a damaged settings file.
Found in build: run 51356991883
Real cause: Mojang's converter compares types with Guava's TypeToken, which reads generics, and TeaVM doesn't keep those.
Fix, and commit: our own TypeToken with a fixed table (versions/1.20.4/overlay/com/google). In normal Java a 1.20.4 world with 2,025 chunks is converted exactly as with the original. New test "older" with a world from Mojang's own 1.20.4 server.
Tested again in build: run 51403896399 (1.20.5), a world from Mojang's 1.20.4 server opens, with its sword, potion, bread, sign and wolf.

## B-609 | fixed | visual | 1.20.5 and later
What happens: gray text on bright sky in menus over a world, hard to read.
How to make it happen: pause menu, Realms, on a bright day.
Found in build: run 51356991883, seen on the pictures.
Real cause: these versions count on the blur (B-604) and hardly darken the world.
Fix, and commit: without the blur the dark background of 1.20.4 is used.
Tested again in build: run 51369462390, seen on the pictures of the Realms screens.

## B-610 | fixed | small | 1.20.5 and later
What happens: an imported resource pack isn't in the list, until the screen is closed and opened again.
How to make it happen: Options, Resource Packs, Import Pack.
Found in build: run 51369462390
Real cause: a screen that is shown again is only arranged again in these versions, not built again.
Fix, and commit: the import tells the list to look for new packs. The other screens of ours that go back to a Minecraft screen were checked.
Tested again in build: run 51403896399 (1.20.5), imported packs are in the list at once.

## B-611 | fixed | visual
What happens: one picture of 513 was completely black, also without crosshair and hotbar. The next one was fine.
How to make it happen: not known. It was seconds after opening a big old world, while the computer was busy.
Found in build: run 51403896399, seen on the picture older-03-opened.
Real cause: the same as B-208: the game wiped the screen before drawing, and when drawing had to wait, the page showed the wiped screen.
Fix, and commit: the one of B-208, from main (edits_1204.py). The new test "flicker" also records what Chrome shows and counts black frames.
Tested again in build: run 51469925481 (1.20.6 FULL): no black frame in 14,347, and none in 102 pictures, also at the moment that was black twice before.

## B-612 | fixed | crash | all versions (FULL only), seen in 1.20.5 and 1.20.6
What happens: an open hopper (only air above it) stops the world: "Ticking block entity", NullPointerException in suckInItems. A hopper under a chest works.
How to make it happen: the first open hopper in a world, in a FULL build. In a SIMPLE build it works.
Found in build: runs 51403896399 (1.20.5) and 51437545143 (1.20.6), test "every", blocks2
Real cause: a mistake in TeaVM. FULL leaves out "set up the interface Hopper first" when a method of Hopper was called before in the same piece of code. In Java that is only right for classes. So the
interface's constant (the box in which it looks for items) was still null at its first use. The same call a moment later was right.
Seven interfaces of the game have such a constant (SignalGetter, NeighborUpdater, Toast, ...), so older versions can be hit in other places.
Fix, and commit: our copy of TeaVM's ClassInitElimination doesn't count interfaces. A program of 20 lines broke before and is right now, with the same compiler.
Tested again in build: run 51469925481 (1.20.6 FULL): all block lists, 178 of 178 checks. Run 51524902144 (1.20.5 FULL): 275 of 275.
The finished U3 files of 1.20.4, 1.20.3 and 1.20.1 (without the fix) don't have the hopper crash: test hopper on each file, the first hopper of a new world with only air above it, passed. They get the fix in U4, because the same mistake can hit other places.
U4 with the fix: test hopper and all block lists passed in 1.20.4 (run 51549349213), 1.20.1 (51549363522) and 1.20.3 (51551080772).

## B-613 | not a bug | test | all versions
What happens: test "ends" said the world answers nothing for 196 seconds on the way to the Nether.
Found in build: run 51403896399
Real cause: the world kept ticking and saving all the time. "Loading terrain" closed the chat while the test typed its question, so the question was never sent, and the test waited three minutes for the answer.
Fix, and commit: the test asks again after 40 seconds of silence (tests/game/more.py, passed).
Tested again in build:

## B-614 | not a bug | performance | all versions
What happens: "Saving world" takes more than 400 seconds on the test machine after 12 jumps of 700 blocks over new land (test "flicker").
Found in build: runs 51437545143 (1.20.6) and 51524902144 (1.20.5). In 1.20.6 it passed when the test waited for the world after every jump, in 1.20.5 it didn't.
Real cause: the amount of work: before a world closes, Minecraft finishes all land that was started (4 minutes here), then it saves every chunk. The test
gave up before the end.
Fix, and commit: the test now waits 25 minutes, says how long it took and opens the world again.
Tested again in build: run 51561068557 (1.20.5 FULL): the world closes after 359 s and opens again.

## B-615 | fixed | crash | 1.20.5 and later
What happens: when the browser's storage is full and the player walks into new land, the world stops: "Exception in server tick loop", NullPointerException.
How to make it happen: fill the storage, go far away (test "storage"). It depends on which chunk is read first: 1.20.5 passed once.
Found in build: run 51437545143
Real cause: since 1.20.5 the world shows a note on the screen when a chunk can't be read or written. Our world runs in a worker without a screen.
Fix, and commit: the world tells the page, and the page shows the note (edits_1206.py).
Tested again in build: run 51469925481 (1.20.6 FULL): the storage is full, the world goes on and opens again afterwards. Run 51524902144 (1.20.5 FULL): the same.

## B-901 | fixed | crash at the start | 1.19.2 and earlier
What happens: the loading screen stays at about 80 % forever.
Found in build: run 52179156081 (1.19)
Real cause: four parts of the game each load a picture atlas in the game's pool of four threads and wait there for smaller tasks in the same pool. Nobody is left to do them.
Fix, and commit: the pictures load in their own pool (edits_1192.py).

## B-902 | fixed | crash at the start | 1.18.2 and earlier
What happens: the page runs out of memory before the menu.
Found in build: run 52180350532 (1.18.2)
Real cause: these versions make all rules for converting old worlds at the start. That took 70 s and all of the page's memory.
Fix, and commit: a rule is made when it is needed, like in newer versions (edits_1182.py).

## B-903 | fixed | crash | 1.19.3 and earlier
What happens: horses, camels and goats, and before 1.19 paintings, don't work. Never sent to anybody.
Found by reading the code: the table of entity values was the one of 1.19.4 in all of these.
Fix, and commit: the table is counted in every version by itself now (scripts/layers.py).

## B-904 | open, can't be fixed here | servers | 1.19.1 and 1.19.2
What happens: a server that checks accounts and has enforce-secure-profile=true (Mojang's default for these two versions) answers "Missing profile public key" or "Invalid signature".
Found in build: runs 52186525768 (1.19.2) and 52186537577 (1.19.1)
Real cause: in these two versions such a server only lets players in who have a chat key signed by Mojang. Our account server doesn't hand these out. Servers with
enforce-secure-profile=false, servers without account checks and realms work.

## B-905 | fixed | lost worlds | 1.19.3 and earlier
What happens: a saved world can't be opened again: "Connection Lost". The world itself is fine. Never sent to anybody.
Found in build: run 52186513650 (1.19.3), test "world"
Real cause: these versions read the player's advancements with a file channel, which browsers don't have.
Fix, and commit: read like the statistics (edits_1193.py).

## B-906 | fixed | visual | 1.19.2 and earlier
What happens: most default skins in Edit Profile, and so many new players, are pink.
Found by looking at the pictures of run 52186550504 (1.19). Real cause: seven of the nine default skins came with 1.19.3.
Fix, and commit: these versions offer their own two, Steve and Alex (edits_1192.py).

## B-907 | fixed | small | 1.18.2 and earlier
What happens: "[Server] maz_35 is cool" from /say has maz_35's logo in front. Found in build: run 52186562095.
Fix, and commit: the sender comes from the game's own message (edits_1182.py).

## B-908 | fixed | freeze | 1.18.2 and earlier
What happens: a world with functions in a data pack never opens ("The world gave no sign of life for 120 seconds").
Found in build: runs 52191322390, 52191333075, 52191343794, test "every"
Real cause: the data packs were put to use on the threads of the pool that also loads them.
Fix, and commit: on the thread that waits for them, like in the page and in newer versions (onThisThread in edits_1182.py).

## B-909 | fixed | visual | 1.19.3 and earlier
What happens: no pictures in the list of worlds, "Invalid icon for world" in the log. Real cause: files have no channel in a browser, like B-905.
Fix, and commit: TextureUtil reads them as a stream (edits_1193.py).

## B-910 | fixed | freeze | 1.19.3 and earlier, worst on slow computers
What happens: somebody flies fast into new land (elytra, or flying and sprinting). The world stops for about 5 s at every chunk on the way, for minutes in total. Never sent to anybody.
Found in build: run 52197981648 (1.18.1 FULL), test "long": no land after 180 s. 254 waits, 1.19.4 has 45 in the same test.
Real cause: a player's move asks for the chunk it leads into, and Minecraft stops the whole world until that one is ready. These versions make land about 25 % slower, so
flying gets ahead of it, and then every move waits. 1.19 passed the test but waited 203 times (run 52199011924).
Fix, and commit: the player is held at the edge of the finished land until it's there, the world goes on (eoLandReady in edits_1193.py). 1.19.3 passed with 158 waits (run 52200544429)
and has the fix too.
Seen fixed in finished builds: waits in test long 1.19.3 158 -> 49, 1.19 203 -> 57, 1.19.2 59, 1.19.1 74 (1.19.4: 45). 1.18.2 still had 137, 1.18.1 172, 1.18 149: the check for walls looks one block further than the player and waits there too. 1.18.x now stops one block earlier. Seen in finished builds: 1.18.2 137 -> 23, 1.18.1 172 -> 27, 1.18 149 -> 56.
1.16.5 and earlier: held 3 blocks before the edge, because looking for mobs there reaches 2 blocks past the player (1.16.1 had 286 lines of waiting in test long, run 52252029222; edits_1165.py). Testing.

## B-911 | open | small | 1.19.4
What happens: "Couldn't set icon" in the log at the start. Nothing is missing on the screen: the picture in the tab comes from the page. Gone in 1.19.3 and earlier.

## B-912 | fixed | big | 1.18.1, 1.18
What happens: 1.18 and 1.18.1: the world can stop forever while new land is made (no command, no block, no dimension change works any more). Mojang's code finishes new land inside the queue that the land itself waits for. Carried back from 1.18.2, where Mojang does it after the queue. Seen in test long (1.18, 1.18.1) and turns (1.18).
Seen fixed in finished builds: test long and turns ran to the end in 1.18 and 1.18.1.

## B-1201 | fixed | crash | 1.16.5 and older

- What happens: the game crashes at the first text it draws, `ArrayIndexOutOfBoundsException` in `BufferBuilder.sortQuads`.
- How to make it happen: start 1.16.5.
- Found in build: run 52204770035 (SIMPLE).
- Real cause: TeaVM 0.13.1, `TFloatBufferOverByteBuffer.putImpl`: the place in the source and the place in the target are exchanged. The buffers for other numbers may have the same mistake.
- Fix: `edits_1165.py` moves whole quads as whole numbers (as decimal numbers white text became blue, run 52205898642). TeaVM itself isn't changed, because finished versions are built with it.
- Tested again in build: 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1202 | fixed | crash | 1.17.1 and earlier
What happens: every world stops 5 minutes after it was opened, "The world stopped". How to make it happen: play for 5 minutes.
Found in build: run 52203722585 (1.17.1, FULL), tests long and turns.
Real cause: every 6000 ticks the old statistics (Snooper) ask the game window for its number, and the world runs in a thread without a window.
Fix, and commit: no statistics at all (edits_1171.py).
Tested again in build: 1.17.1 U2 run 52317154226, 1.17 U2 run 52317168022, 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1203 | fixed | lost worlds | 1.16.1 and earlier
What happens: a world stops while it starts (1.16.1, 1.16) or when it is opened the second time (1.15.2 and earlier). The world itself is not damaged. How to make it happen: open a world, close it, open it again.
Found in build: run 52207068869 (1.16.1), and a local build of 1.15.2, test world.
Real cause: Gson finds out what is in a List from Java's generics, and those are not kept in the browser. The list of known players became plain maps.
Fix, and commit: the list is read entry by entry (Types.list; edits_1161.py, edits_1152.py), for operators and bans too.
Tested again in build: 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1204 | fixed | visual | 1.15.2 and earlier
What happens: every letter is a box, and texts show their names like "menu.options". How to make it happen: start the game.
Found in build: run 52213278839, menu picture.
Real cause: distinct() after Stream.concat forgets its first half in TeaVM 0.13.1, so the fonts were turned around twice. The names: replaceAll with a group that found nothing throws an error there.
Fix, and commit: edits_1152.py, without either of the two.
Tested again in build: 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1205 | fixed | crash | 1.17.1 and earlier
What happens: the world stands still for ever, commands and blocks do nothing, while the picture goes on. How to make it happen: teleport to the End and back a few times, or far away and back.
Found in build: runs 52216544393 (1.15.2) and 52216533777 (1.16.5), test turns.
Real cause: the last step of a chunk (postProcessGeneration) asks for blocks next to it. If that neighbour is being loaded again just then, it waits in the same queue behind the chunk that asks. The game has this in Java too, where it is much rarer.
Fix, and commit: that step runs after the queue on the world's thread, like in 1.18.2 (the same as B-912; edits_1171.py).
Tested again in build: 1.17.1 U2 run 52317154226, 1.17 U2 run 52317168022, 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1206 | fixed | lost worlds | 1.15.2 and earlier
What happens: the same world can be opened in two browser tabs. The tab that saves last wins, and what was built in the other one is gone. How to make it happen: open a world, open the page in a second tab, open the same world.
Found in build: run 52216544393 (1.15.2), test save.
Real cause: Minecraft itself locks a world only since 1.16.
Fix, and commit: a lock of our own (WorldLock, edits_1152.py). The list says "open in another tab", and the world can't be opened, changed or deleted there.
Tested again in build: 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1207 | fixed | crash | 1.17.1 and earlier
What happens: "Connection Lost, Internal Exception: NullPointerException" in the player's own world. How to make it happen: 1.16.1: fly fast, or teleport while a chunk behind you changes a lot.
Found in build: run 52225370452 (1.16.1, SIMPLE), tests long and accountskin.
Real cause: 1.16.1 and 1.16 use a chunk that is already gone. In Java that error is only written into the log. Here packets are handled at once and not from a queue, so any error in one cut the connection.
Fix, and commit: 1.16.1 and 1.16 look first, and an error in one packet is written down and the game goes on, like in Java (edits_1171.py, edits_1161.py). Versions from 1.18 on may do the same as before (not looked at here).
Tested again in build: 1.17.1 U2 run 52317154226, 1.17 U2 run 52317168022, 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1208 | fixed | crash | 1.17.1 to 1.16
What happens: thousands of endermen in the End, 1 picture per second, the world is a minute behind. How to make it happen: go to the End, away, and back at once on a slow computer.
Found in build: run 52225370452 (1.16.1, SIMPLE), test endloop: 2172 things in the End.
Real cause, as far as I can tell from the code (not seen happening a second time here): mobs come in chunks that tick, but only those in full chunks are counted, and that is one step later. My first fix for B-1205 let the first step overtake the queue and made the gap long.
Fix, and commit: B-1205 is done like in 1.18.2, and mobs in a chunk that ticks are counted too (edits_1171.py).
Tested again in build: 1.17.1 U2 run 52317154226, 1.17 U2 run 52317168022, 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655 (all FULL).

## B-1209 | fixed | visual | 1.16.5 and earlier
What happens: letters from a ttf font of a resource pack are missing. How to make it happen: use a pack with a ttf font.
Found in build: run 52233963015 (1.16.5, SIMPLE), test packs: "WebGL refuses nothing".
Real cause: these versions ask for an "intensity" texture, and WebGL doesn't have it.
Fix, and commit: GLCore makes a texture with two channels of it and doubles every point.
Tested again in build: 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1210 | fixed | big | 1.16.1 and 1.16
What happens: a pack that was just imported is not in the list, only after leaving the screen. How to make it happen: Options, Resource Packs, Import Pack.
Found in build: run 52252029222 (1.16.1, SIMPLE), test loops.
Real cause: these versions read the folder only when the screen is made.
Fix, and commit: the screen looks again when you come back to it (edits_1161.py).
Tested again in build: 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655 (both FULL).

## B-1211 | fixed | freeze | 1.17.1 and earlier, and by its code every version of this project
What happens: on a slow computer the player's own world does not react for a long time: commands, clicks and new land come up to 90 seconds late, while the picture is fluent. How to make it happen: a world that needs more than 50 ms per tick (new land, a slow processor).
Found in build: test keys in runs 52252029222 (1.16.1), 52233963015 (1.16.5) and 52202217027 (1.17), all SIMPLE.
Real cause: all threads of the world share one. The world lets the others work only when it has time left in a tick. A world that is always a little late never has, and then nobody reads what the page sends or sends anything back.
Measured on 1.16.1 with two busy processors: 5 to over 90 s before, 4 to 23 s after.
Fix, and commit: the others get a turn once per tick (GreenExecutor.letOthers, edits_1171.py). Versions from 1.18 on need the same line in MinecraftServer.waitUntilNextTick.
Tested again in build: no test waited in vain for the world again in: 1.17.1 U2 run 52317154226, 1.17 U2 run 52317168022, 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1212 | fixed | visual | 1.16.5 and earlier
What happens: in Edit Profile and Edit Cape the front of the figure is much darker than in 1.17 and later. How to make it happen: Edit Profile.
Found in build: run 52288144071 (1.16.5, FULL), pictures.
Real cause: our screen used the light for blocks. Java's own inventory has it too in these versions and stays as it is.
Fix, and commit: the light comes from the front, like in 1.17 (edits_1165.py, edits_1152.py). The rounds that ran on Dec 28 in the morning (1.16.5, 1.16.4, 1.16.1, 1.15.2) don't have it yet.
Tested again in build: pictures are bright in 1.16.5 U2, 1.16.4 U2, 1.16.3 U1, 1.16.2 U1, 1.16.1 U2, 1.16 U1, 1.15.2 U1, 1.15.1 U1, 1.15 U1, runs as in B-1201 (all FULL).

## B-1213 | fixed | visual | 1.15.2, 1.15.1, 1.15
What happens: players and mobs seen from outside (F5) are about half as bright as they should be, from every side. How to make it happen: F5 at noon. Whatever is drawn before something in the hand was lit is dark.
Found in build: run 52288168950 (1.15.2, FULL), pictures, compared with 1.16.1.
Real cause: FixedFunction counts the values of its matrices, 0 means that a shader has none yet. The one instance was made before the line that sets the counter to 1, so the very first matrix got the number 0 and its direction matrix was never sent: all zeros, no light from the sides. 1.16 loads a new matrix in every frame and doesn't show it.
Fix, and commit: the counter starts before the instance is made (FixedFunction.java).
Tested again in build: pictures are bright in 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1214 | fixed | crash | all versions
What happens: very rarely a world stops while it opens, "NullPointerException: alloc". Opening it again works, nothing is lost. How to make it happen: only by luck, seen once in about 60 openings.
Found in build: run 52288181260 (1.16.1, FULL), test ends.
Real cause: the server's thread was still making the class Unpooled (it writes a line to the log meanwhile and so lets others work) when the first packet arrived and used it. In TeaVM other threads see a class that is only half made.
Fix, and commit: WorldHost makes that class before the server's thread exists (versions/1.20.4/overlay, so all versions get it when they are built again).
Tested again in build: not seen again in the full rounds of all eleven versions, but it was too rare for that to be a proof; the order is right by the code. 1.17.1 U2 run 52317154226, 1.17 U2 run 52317168022, 1.16.5 U2 run 52341489146, 1.16.4 U2 run 52341501815, 1.16.3 U1 run 52319111960, 1.16.2 U1 run 52347095024, 1.16.1 U2 run 52385997434, 1.16 U1 run 52389511655, 1.15.2 U1 run 52317180397, 1.15.1 U1 run 52371623264, 1.15 U1 run 52378041180 (all FULL).

## B-1215 | open | freeze | 1.16.1, maybe all versions
What happens: "Saving world" for more than 400 seconds after leaving a world. How to make it happen: not known. Once, in test every: jumps to 18 structures in three dimensions, then leave. 1.16.5 needed 75 s in the same place, all others less than 2 s. The same test passed on a local build of 1.16.1 with no chunk taking longer than 15 s.
Found in build: run 52288181260 (1.16.1, FULL).
Real cause: not known. The world waits for a chunk of the overworld that is still being made. Either that is much work on a slow machine (like B-614) or it never ends. The regular save one second earlier was complete, apart from chunks that were still being made.
Fix, and commit: none for the cause. From 1.16.5 on down the log now says every 15 s which chunk and which step it waits for, and when nothing at all has moved for a minute, the world is closed without that chunk (edits_1165.py).
Since then: not seen again in the full rounds of all eleven versions; the new line was not in the log either. With chunks that never get ready (made on purpose, local build of 1.16.1) the world closed after 150 s and kept what was built. 1.17.1, 1.17, 1.16.3 U1 and 1.15.2 U1 don't have the way out.

## B-1216 | fixed | visual | 1.16.1 and 1.16
What happens: in Options, Resource Packs, the entry "Default" has a gray picture instead of the grass block, and it is red as if it were made for another version. Packs that are switched on lose their picture too. How to make it happen: open the screen.
Found in build: run 52347081440 (1.16.1, FULL), pictures of screens.
Real cause: two. The picture: the fix for B-1210 reads the packs again, that closes the old ones, and the list still showed the old ones. The red: Mojang's list of extra files is the same for all of 1.16 and names format 6, 1.16 and 1.16.1 expect 5 (so Java shows it red too).
Fix, and commit: the list takes the new entries (edits_1161.py), and the format comes from the jar (make_assets.py).
Tested again in build: pictures of 1.16.1 U2 run 52385997434 and 1.16 U1 run 52389511655 (both FULL).
## B-1304: 26.3 WASM and Rust 26.3: servers that want a Java account
- WASM U1: a plain address without a Java account ended in "needs a Java account". U2 (branch wasm-26.3) then joins the server's Eaglercraft entrance, and shows the first reason when there is none. Seen working in the finished file.
- Rust U4: `wss://` was not an address, and plain addresses had no Eaglercraft login. U5 (branch rust-26.3) adds both. Tested: address unit test and the page's connection script against a real server. Not tested: joining in the whole game, which needs a player's prepared game files.
