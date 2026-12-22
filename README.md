# chromium-1.20

A browser port of Minecraft Java 1.20.4 (protocol 765). Unofficial, not made or endorsed by Mojang or Microsoft.

This repo holds only our own code, build scripts and patches. Minecraft's code and assets are not in it:
the build downloads the game from Mojang's servers, decompiles it, applies the patches and compiles.
Don't commit anything the build produces. The finished page contains the game, so it isn't published here either.

- `shared/`: the layer between the game and the browser, for every 1.20 version
- `versions/1.20.4/patches`: small changes to the game's files
- `versions/1.20.4/overlay`: our own classes, and files we replace completely
- `scripts/`: download, decompile, patch, check
- `PROGRESS.md`, `BUGS.md`: where the work is, and every bug found
