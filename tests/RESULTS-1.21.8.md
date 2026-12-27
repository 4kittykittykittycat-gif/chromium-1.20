# Common-Bugs.md on 1.21.8

**This table is U1 (full round 52084277927). U2 has only one change, the lock of Secure Mode (B-904). On U2 itself run 52120954119 (f251df1): the tests realm, spring and menu, 44 of 44.**

From run 52084277927 (aa84ce4, FULL), test spring again in 52109441553 (87f91a3, same game code) because the test did not expect the window. Made by `tests/game/report.py`.

## Mouse (M1 to M13)

| Test | Result |
|---|---|
| M1 Escape opens the pause menu, camera stands still | passed (2) |
| M2 Back to Game right away | passed (2) |
| M3 20 times fast | passed (2) |
| M4 inventory, chat, chest, sign, book | passed (6) |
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
| Saves by itself | passed (1) |
| Tab closed without saving | passed (1) |
| Browser killed | passed (1) |
| Inventory, ender chest, position, time, Nether, End | passed (4) |
| Storage full | passed (2) |
| Blocked storage | passed (1) |
| Two tabs | passed (1) |
| Export and import | passed (3) |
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
| No memory leak: dimensions, rejoining, packs | passed (5) |
| Out of memory | passed (2) |
| The world crashes | passed (3) |
| Packs, also broken ones | passed (11) |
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

603 of 603 checks passed.
