# chromium-1.20

Browser ports of Minecraft Java 1.20.4, 1.20.3 (protocol 765) and 1.20.1 (protocol 763). More 1.20 versions are on their way, see `PROGRESS.md`. Unofficial, not made or endorsed by Mojang or Microsoft.

This repo holds only our own code, build scripts and patches. Minecraft's code and assets are not in it:
the build downloads the game from Mojang's servers, decompiles it, applies the patches and compiles.
Don't commit anything the build produces. The finished page contains the game, so it isn't published here either.

- `shared/`: the layer between the game and the browser, for every 1.20 version
- `versions/<version>/patches`: small changes to the game's files
- `versions/<version>/overlay`: our own classes, and files we replace completely. A version builds on the one in its `version.json` (`base`)
- `scripts/`: download, decompile, patch, check
- `PROGRESS.md`, `BUGS.md`: where the work is, and every bug found

## Get the finished game

The build puts everything in one file, `Eaglercraft-Online-<version>-U<number>.html`. A public repo throws it away after the
tests, a private one keeps it:

1. On GitHub: **+ > Import repository**, paste this repo's address, choose **Private**.
2. In the copy: **Settings > Actions > General**, allow all actions.
3. **Actions > Browser build and test > Run workflow**, type the version, optimization `FULL`, and `menu` for the tests. It takes about half an hour of the free minutes a private repo has.
4. Download `Eaglercraft-Online-<version>` at the bottom of the finished run.

## Tests

`tests/game/play.py` plays the real page in Chrome with a mouse and a keyboard. In a commit message, `[link]` builds the
page and `tests: world server | save` says which tests run, `|` splits them over two machines. Servers, Realms hub, Wisp
and accounts are stand-ins on the same machine: a test never contacts the live ones.
