# Common-Bugs.md on 1.21.11

From runs 52080196120 (all tests, a61bcf4), 52089554132 (long test twice, the finished file, fada7e8: the same game code) and 52111722152 (save and trial again), FULL. Made by `tests/game/report.py`.

## Mouse (M1 to M13)

| Test | Result |
|---|---|
| M1 Escape opens the pause menu, camera stands still | passed (2) |
| M2 Back to Game right away | passed (2) |
| M3 20 times fast | passed (2) |
| M4 inventory, chat, chest, sign, book | passed (7) |
| M5 death screen | passed (2) |
| M6 leaving the window | passed (3) |
| M7 no walking on after the inventory | passed (1) |
| M8 fullscreen | passed (6) |
| M9 kick, lost connection, dimension, crash | passed (4) |
| M10 refused lock | passed (2) |
| M11 no raw movement, no lock at all | passed (2) |
| M12 no jumps | passed (1) |
| M13 buttons and wheel | passed (1) |

## Keyboard

| Test | Result |
|---|---|
| No key stays stuck | passed (2) |
| Sprint without Ctrl, leaving asks first | passed (2) |
| Function keys, Tab, Space, arrows stay in the game | passed (2) |
| Copy and paste | passed (2) |
| Other keyboard layouts and accents | passed (1) |
| Works right after loading, also in a frame | passed (1) |

## Worlds

| Test | Result |
|---|---|
| Saves by itself | passed (3) |
| Tab closed without saving | passed (3) |
| Browser killed | passed (3) |
| Inventory, ender chest, position, time, Nether, End | passed (4) |
| Storage full | passed (2) |
| Blocked storage | passed (1) |
| Two tabs | passed (1) |
| Export and import | passed (9) |
| Chunks don't reset | passed (2) |
| A broken world | passed (2) |
| Own storage | passed (1) |

## Crashes and freezes

| Test | Result |
|---|---|
| Starts again and again | passed (2) |
| Damaged settings | passed (1) |
| Lost graphics | passed (3) |
| Tab in the background | passed (2) |
| No memory leak: dimensions, rejoining, packs | passed (7) |
| Out of memory | passed (3) |
| The world crashes | passed (5) |
| Packs, also broken ones | passed (12) |
| No freeze | passed (4) |
| Browser too old | passed (1) |

## Looks

| Test | Result |
|---|---|
| Chunks, light, water, signs, skins, sky, particles (looked at every picture) | passed (9) |
| Every GUI scale and 320x240 | passed (11) |

## Sound

| Test | Result |
|---|---|
| Starts after the first click | passed (1) |
| Nothing doubled, nothing left over | passed (2) |
| Volume stays | passed (1) |
| Quiet in the background | passed (1) |

## Rules and commands

| Test | Result |
|---|---|
| Commands and Tab | passed (4) |
| Recipe book, advancements, trading, books, command blocks, potions, fireballs, boats, TNT, shields | passed (18) |
| Water, crops, mobs | passed (3) |
| 20 ticks a second | passed (1) |

## Online

| Test | Result |
|---|---|
| Clear messages | passed (9) |
| Right version number | passed (1) |
| Join and leave 10 times | passed (5) |
| Resource packs of servers | passed (3) |
| Closing a realm | passed (1) |
| Secure Mode without a flood | passed (1) |

## Speed

| Test | Result |
|---|---|
| Next to 1.14.4, on a normal computer | maz_35 has to test |
| No regular stutter | passed (1) |

798 of 800 checks passed. The two that didn't, in run 52080196120, were the test: a click while the slow world still moved the player (refused in Java too). In run 52111722152 the save test passed twice and the disc once; in run 52104574768 both kinds of click worked three times.

Long test: 35 minutes, twice in a row, on the finished file. Memory stays between 431 and 484 MB. Every picture of these runs was looked at.
Finished file: `Eaglercraft-Online-1.21.11-U1.html`, sha256 `516e71d8a6fd9c3ba4112c9858822ecccf0bbe81221fb9afa6ab754d5f63e84d`.

maz_35 has to test: how the mouse feels at 100, 125 and 150 % screen scaling, the fps next to 1.14.4 on a normal computer, a real Microsoft account, and the live hub, realms and regions. The tests only use stand-ins for those.
