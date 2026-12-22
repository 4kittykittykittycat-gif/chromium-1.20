# Bugs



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

## B-003 | open | small
What happens: a build mistake told the player "This game needs a newer browser".
How to make it happen: B-002 in a new Chrome.
Found in build: link 8
Real cause: every compile error was blamed on an old browser.
Fix, and commit: only says so when the browser really is old.
Tested again in build:

## B-004 | open | crash
What happens: the game stops while starting: "Bootstrap", IllegalArgumentException without a message.
How to make it happen: open the page.
Found in build: link 10
Real cause:
Fix, and commit:
Tested again in build:
