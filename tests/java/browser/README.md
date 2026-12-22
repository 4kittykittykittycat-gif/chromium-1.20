# Java rules in the browser

`SemanticsCheck`, `NanCheck`, `ErrorsCheck` and `LibraryCheck` print the same lines in Java and in the browser. If not, TeaVM or
our corrections of it (`wasm-toolchain/teavm-eagler-patch/fixes`, `shared/teavm-compat`) behave differently from Java, and the game will too.
It takes seconds, so check here before building the whole game.

1. Put the TeaVM 0.13.1 jars from Maven Central in one folder (`teavm-core`, `teavm-tooling`, `teavm-classlib`, `teavm-jso*`, `teavm-platform`,
   `teavm-interop`, `teavm-metaprogramming-*`, `teavm-relocated-libs-*`).
2. `Run.java` compiles a class with TeaVM. In front of the jars: our patched compiler classes. Program classpath: `chromium-classlib-fixes.jar`,
   teavm-compat, `fiber-override.jar`, then the TeaVM jars. `compile.sh` shows how.
3. `compare.py` runs it in Chrome and prints every line that isn't the same as in `java.txt`.

Differences that are known and harmless: texts of exceptions, `%e` and `%.0f` in formats, the look of `OptionalInt` and statistics.
