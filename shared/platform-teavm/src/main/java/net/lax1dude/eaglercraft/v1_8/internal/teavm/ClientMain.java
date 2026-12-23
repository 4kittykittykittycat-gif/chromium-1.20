/*
 * Copyright (c) 2022-2024 lax1dude. All Rights Reserved.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 */

package net.lax1dude.eaglercraft.v1_8.internal.teavm;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.json.JSONException;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.browser.Window;
import org.teavm.jso.core.JSArrayReader;
import org.teavm.jso.core.JSError;
import org.teavm.jso.dom.html.HTMLElement;

import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.EaglercraftRandom;
import net.lax1dude.eaglercraft.v1_8.HString;
import net.lax1dude.eaglercraft.v1_8.internal.ContextLostError;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformApplication;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformIncompatibleException;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.teavm.opts.JSEaglercraftXOptsAssetsURI;
import net.lax1dude.eaglercraft.v1_8.internal.teavm.opts.JSEaglercraftXOptsRoot;
import net.lax1dude.eaglercraft.v1_8.log4j.ILogRedirector;
import net.lax1dude.eaglercraft.v1_8.log4j.LogManager;
import net.lax1dude.eaglercraft.v1_8.log4j.Logger;

/**
 * Upstream: EaglercraftX-1.8-workspace-master src/teavm ClientMain — the browser
 * entry point: reads window.eaglercraftXOpts, installs the DOM crash overlay,
 * runs EagRuntime.create(), then hands off to Minecraft's client main.
 *
 * Phase 3.2a adaptations (docs/phase3-web-toolchain-map.md):
 *  - Logging bridge (item 3): both the lax1dude log4j facade
 *    ({@link LogManager#logRedirector}) AND the slf4j facade
 *    ({@code org.slf4j.LoggerFactory.setEaglerRedirector}) are wired at the very
 *    top of {@link #_main()}, before anything else logs, funnelling every line
 *    into PlatformApplication.addLogMessage (the console/overlay stream).
 *  - Minecraft handoff DEFERRED: instead of {@code net.minecraft.client.main.Main}
 *    we log "eagler: web boot OK" + the asset count and present a black canvas.
 *    // TODO(3.3): net.minecraft.client.main.Main
 *  - Crash / context-lost / incompatible overlays are copied faithfully (the big
 *    red image + full debug dump). GL/ES6/deobfuscator/username/boot-menu/
 *    integrated-server pieces are stubbed or dropped for this increment.
 */
public class ClientMain {


	// avoid inlining of constant

	// Eagler 26.2: TeaVM 0.13 emits strict-mode JS — a bare-global assignment throws,
	// so the upstream guard is rewritten against globalThis
	@JSBody(params = {}, script = "if((typeof globalThis.__isEaglerX188Running === \"string\") && globalThis.__isEaglerX188Running === \"yes\") return true; globalThis.__isEaglerX188Running = \"yes\"; return false;")
	private static native boolean getRunningFlag();

	private static final PrintStream systemOut = System.out;
	private static final PrintStream systemErr = System.err;

	private static JSObject windowErrorHandler = null;

	public static void _main() {
		if(getRunningFlag()) {
			systemErr.println("ClientMain: [ERROR] eaglercraftx is already running!");
			return;
		}
		try {
			// ==== Eagler hosted flag (Phase 3.3b item 2) — MUST precede any :game class ====
			// EaglerHosted.ACTIVE reads Boolean.getBoolean("eagler.hosted") in its clinit;
			// nothing in :game may load before this line (mirrors LWJGLEntryPoint).
			System.setProperty("eagler.hosted", "true");
			// ==== netty allocator (world-load gap #7) — MUST precede any netty class ====
			// netty 4.2's default "adaptive" allocator hard-requires MethodHandles: its
			// ConcurrentSkipListIntObjMultimap.<clinit> throws ExceptionInInitializerError
			// when Lookup.findStatic fails (no graceful fallback), killing the integrated
			// server's LocalChannel bind on TeaVM. Unpooled is also the right choice on a
			// single-threaded green-thread runtime (pooling machinery is pure overhead).
			System.setProperty("io.netty.allocator.type", "unpooled");

			systemOut.println("ClientMain: [INFO] eaglercraftx is starting...");
			emitBootStageJS(5, "Preparing Eaglercraft Online 1.20.4…");

			// ==== logging bridge (Phase 3.2a item 3) — wired before anything else logs ====
			// (1) lax1dude log4j facade -> single web log stream.
			LogManager.logRedirector = new ILogRedirector() {
				@Override
				public void log(String txt, boolean err) {
					PlatformApplication.addLogMessage(txt, err);
				}
			};
			// (2) slf4j / com.mojang.logging facade (see teavm-compat, docs §3.0b)
			//     -> same stream, so Minecraft's own loggers land in the overlay too.
			org.slf4j.LoggerFactory.setEaglerRedirector((line, isErr) -> {
				ILogRedirector r = LogManager.logRedirector;
				if(r != null) {
					r.log(line, isErr != null && isErr.booleanValue());
				}
			});

			JSObject opts = getEaglerXOpts();

			if(opts == null) {
				systemErr.println("ClientMain: [ERROR] the \"window.eaglercraftXOpts\" variable is undefined");
				systemErr.println("ClientMain: [ERROR] eaglercraftx cannot start");
				Window.alert("ERROR: game cannot start, the \"window.eaglercraftXOpts\" variable is undefined");
				return;
			}

			try {
				JSEaglercraftXOptsRoot eaglercraftOpts = (JSEaglercraftXOptsRoot)opts;
				crashOnUncaughtExceptions = eaglercraftOpts.getCrashOnUncaughtExceptions(false);
				PlatformRuntime.isDeobfStackTraces = eaglercraftOpts.getDeobfStackTraces(true);

				configRootElementId = eaglercraftOpts.getContainer();
				if(configRootElementId == null) {
					throw new JSONException("window.eaglercraftXOpts.container is undefined!");
				}
				configRootElement = Window.current().getDocument().getElementById(configRootElementId);

				HTMLElement oldContent;
				while(configRootElement != null && (oldContent = configRootElement.querySelector("._eaglercraftX_wrapper_element")) != null) {
					oldContent.delete();
				}

				String epkSingleURL = eaglercraftOpts.getAssetsURI();
				if(epkSingleURL != null) {
					configEPKFiles = new EPKFileEntry[] { new EPKFileEntry(epkSingleURL, "") };
				}else {
					JSArrayReader<JSEaglercraftXOptsAssetsURI> epkURLs = eaglercraftOpts.getAssetsURIArray();
					int len = epkURLs.getLength();
					if(len == 0) {
						throw new JSONException("assetsURI array cannot be empty!");
					}
					configEPKFiles = new EPKFileEntry[len];
					for(int i = 0; i < len; ++i) {
						JSEaglercraftXOptsAssetsURI etr = epkURLs.get(i);
						String url = etr.getURL();
						if(url == null) {
							throw new JSONException("assetsURI is missing a url!");
						}
						configEPKFiles[i] = new EPKFileEntry(url, etr.getPath(""));
					}
				}

				configLocalesFolder = eaglercraftOpts.getLocalesURI("lang");
				if(configLocalesFolder.endsWith("/")) {
					configLocalesFolder = configLocalesFolder.substring(0, configLocalesFolder.length() - 1);
				}

					((TeaVMClientConfigAdapter)TeaVMClientConfigAdapter.instance).loadNative(eaglercraftOpts);
					

				systemOut.println("ClientMain: [INFO] configuration was successful");
				emitBootStageJS(15, "Loading configuration…");
			}catch(Throwable t) {
				systemErr.println("ClientMain: [ERROR] the \"window.eaglercraftXOpts\" variable is invalid");
				EagRuntime.debugPrintStackTraceToSTDERR(t);
				systemErr.println("ClientMain: [ERROR] eaglercraftx cannot start");
				Window.alert("ERROR: game cannot start, the \"window.eaglercraftXOpts\" variable is invalid: " + t.toString());
				return;
			}

			if(crashOnUncaughtExceptions) {
				systemOut.println("ClientMain: [INFO] registering crash handlers");

				windowErrorHandler = setWindowErrorHandler(Window.current(), new WindowErrorHandler() {

					@Override
					public void call(String message, String file, int line, int col, JSError error) {
						if(windowErrorHandler != null) {
							error = TeaVMUtils.ensureDefined(error);
							if(error == null) {
								systemErr.println("ClientMain: [ERROR] recieved error event, but the error is null, ignoring");
								return;
							}

							StringBuilder str = new StringBuilder();

							str.append("Native Browser Exception\n");
							str.append("----------------------------------\n");
							str.append("  Line: ").append((file == null ? "unknown" : file) + ":" + line + ":" + col).append('\n');
							str.append("  Type: ").append(error.getName()).append('\n');
							str.append("  Desc: ").append(error.getMessage() == null ? "null" : error.getMessage()).append('\n');

							if(message != null) {
								if(error.getMessage() == null || !message.endsWith(error.getMessage())) {
									str.append("  Desc: ").append(message).append('\n');
								}
							}

							str.append("----------------------------------\n\n");
							// TODO(3.6): TeaVMRuntimeDeobfuscator source-map deobfuscation (DROP)
							String stack = TeaVMUtils.getStackSafe(error);
							str.append(stack == null ? "No stack trace is available" : stack).append('\n');

							// The library that talks to our Wisp regions and signs in is a program of its own. When it
							// fails, a connection is lost, and the game says so itself. That is no reason to stop.
							if((stack != null && (stack.contains("__wbg") || stack.contains("wasm_bindgen")))
									|| (error.getMessage() != null && error.getMessage().contains("closure invoked"))) {
								systemErr.println("ClientMain: [ERROR] network library: " + str);
								return;
							}

							showCrashScreen(str.toString());
						}
					}

				});
			}

			systemOut.println("ClientMain: [INFO] initializing eaglercraftx runtime");
			emitBootStageJS(30, "Downloading assets…");

			try {
				EagRuntime.create();
			}catch(ContextLostError ex) {
				systemErr.println("ClientMain: [ERROR] webgl context lost during initialization!");
				try {
					showContextLostScreen(EagRuntime.getStackTrace(ex));
				}catch(Throwable t) {
				}
				return;
			}catch(PlatformIncompatibleException ex) {
				systemErr.println("ClientMain: [ERROR] this browser is incompatible with eaglercraftx!");
				systemErr.println("ClientMain: [ERROR] Reason: " + ex.getMessage());
				try {
					showIncompatibleScreen(ex.getMessage());
				}catch(Throwable t) {
				}
				return;
			}catch(Throwable t) {
				systemErr.println("ClientMain: [ERROR] eaglercraftx's runtime could not be initialized!");
				EagRuntime.debugPrintStackTraceToSTDERR(t);
				showCrashScreen("EaglercraftX's runtime could not be initialized!", t);
				systemErr.println("ClientMain: [ERROR] eaglercraftx cannot start");
				return;
			}

			// ==== Phase 3.2a boot marker (kept as the boot-log spine) ====
			Logger bootLogger = LogManager.getLogger("ClientMain");
			int assetCount = PlatformRuntime.getAssetCountTeaVM();
			bootLogger.info("eagler: web boot OK");
			bootLogger.info("eagler: {} resources loaded from EPK", Integer.valueOf(assetCount));
			systemOut.println("eagler: web boot OK (" + assetCount + " assets)");
			emitBootStageJS(65, "Loaded " + assetCount + " assets");
			PlatformRuntime.fillCanvasBlackTeaVM();

			// GZIP round-trip self-test: verifies the TGZIPOutputStream.flush() Z_BUF_ERROR(-5)
			// classlib fix (GZIPOutputStreamInject) that unblocks NbtIo.writeCompressed —
			// i.e. singleplayer world saves (level.dat) + profile. One-shot boot log.
			try {
				java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
				java.util.zip.GZIPOutputStream gz = new java.util.zip.GZIPOutputStream(bo);
				gz.write("eagler-gzip-selftest-payload".getBytes("UTF-8"));
				gz.close();
				byte[] comp = bo.toByteArray();
				java.util.zip.GZIPInputStream gi = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(comp));
				java.io.ByteArrayOutputStream ro = new java.io.ByteArrayOutputStream();
				byte[] tmp = new byte[64];
				int r;
				while ((r = gi.read(tmp)) > 0) {
					ro.write(tmp, 0, r);
				}
				gi.close();
				String back = new String(ro.toByteArray(), "UTF-8");
				systemOut.println("eagler-gzip-selftest: " + ("eagler-gzip-selftest-payload".equals(back)
						? ("OK (" + comp.length + " bytes compressed, round-trip verified)") : ("MISMATCH: " + back)));
			} catch (Throwable t) {
				systemErr.println("eagler-gzip-selftest: FAILED — world saves will not work: " + t);
				EagRuntime.debugPrintStackTraceToSTDERR(t);
			}

			// Everything the game gets from the page. Set before any game class loads.
			net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webAssetMapSupplier = PlatformRuntime::getAssetsMapTeaVM;
			net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webToggleFullscreen = net.lax1dude.eaglercraft.v1_8.internal.PlatformInput::toggleFullscreen;
			net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webIsFullscreen = net.lax1dude.eaglercraft.v1_8.internal.PlatformInput::isFullscreen;
			// Escape frees the mouse without telling the game. Pause, as if it had seen the key.
			org.lwjgl.glfw.GLFW.eaglerLockLost = () -> {
				net.minecraft.client.Minecraft game = net.minecraft.client.Minecraft.getInstance();
				if (game != null && game.level != null) {
					game.pauseGame(false);
				}
			};
			net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webOpenLink = net.lax1dude.eaglercraft.v1_8.internal.PlatformApplication::openLink;
			net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webCrashReporter = ClientMain::showCrashScreen;
			net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webDownloadBytes = url -> PlatformRuntime.downloadRemoteURIByteArray(url, false);
			net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted.webDownloadBytesAsync = (url, callback) -> PlatformRuntime.downloadRemoteURIByteArray(url, false, callback::accept);

			systemOut.println("ClientMain: [INFO] handing off to net.minecraft.client.main.Main");
			emitBootStageJS(80, "Starting Minecraft — registries, textures, shaders, and block models…");
			// paint yield: Main.main freezes the tab through registry bootstrap +
			// model bake + the (inline-executor) resource reload, so without giving
			// the browser one beat here the 80% status line never paints.
			try {
				Thread.sleep(60);
			} catch (InterruptedException ignored) {
			}
			try {
				net.minecraft.client.main.WebMain.main(getEaglerUsername());
			}catch(Throwable t) {
				systemErr.println("ClientMain: [ERROR] Minecraft client crashed out of Main.main!");
				EagRuntime.debugPrintStackTraceToSTDERR(t);
				showCrashScreen("Minecraft client crashed out of Main.main!", t);
				return;
			}

		}finally {
			systemErr.println("ClientMain: [INFO] eaglercraftx main thread has exited");
		}
	}

	@JSBody(params = {}, script = "if(typeof eaglercraftXOpts === \"undefined\") {return null;}"
			+ "else if(typeof eaglercraftXOpts === \"string\") {return JSON.parse(eaglercraftXOpts);}"
			+ "else {return eaglercraftXOpts;}")
	private static native JSObject getEaglerXOpts();

	// Phase 3.2b: opt-in flag for the input self-test; tolerates opts being a JSON string.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "return !!(o && o.inputSelfTest === true);")
	private static native boolean getInputSelfTestFlag();

	// Phase 3.3a: opt-in flag for the WebGL2 backend self-test.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
				+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
				+ "var search = (typeof location !== \"undefined\" && location.search) ? location.search : \"\";"
				+ "return !!((o && o.webgl2SelfTest === true) || search.indexOf(\"webgl2test\") >= 0);")
	private static native boolean getWebGL2SelfTestFlag();

	// WebGPU backend increment 1: opt-in flag to select the WebGPU backend over
	// WebGL2. True if eaglercraftXOpts.webgpu === true OR the URL has ?webgpu.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "var urlFlag = false;"
			+ "if(typeof location !== \"undefined\") { try {"
			+ " var p = new URLSearchParams(location.search || \"\");"
			+ " urlFlag = p.has(\"webgpu\") && p.get(\"webgpu\") !== \"0\" && p.get(\"webgpu\") !== \"false\";"
			+ "} catch(e) {} }"
			+ "return !!((o && o.webgpu === true) || urlFlag);")
	private static native boolean getWebGPUFlag();

	// WebGPU backend increment 1: opt-in flag for the WebGPU backend self-test.
	// True if eaglercraftXOpts.webgpuSelfTest === true OR the URL has ?webgputest.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "var urlFlag = false;"
			+ "if(typeof location !== \"undefined\") { try {"
			+ " var p = new URLSearchParams(location.search || \"\");"
			+ " urlFlag = p.has(\"webgputest\") && p.get(\"webgputest\") !== \"0\" && p.get(\"webgputest\") !== \"false\";"
			+ "} catch(e) {} }"
			+ "return !!((o && o.webgpuSelfTest === true) || urlFlag);")
	private static native boolean getWebGPUSelfTestFlag();

	// Phase 3.3b: opt-in flag for the title-screen pixel/drawcall probe.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "return !!(o && o.titleProbe === true);")
	private static native boolean getTitleProbeFlag();

	// Mesh-worker plan Phase A: opt-in flag for the mesh-worker echo self-test.
	// True if eaglercraftXOpts.meshWorkerSelfTest === true OR the URL has ?meshtest
	// (so it can be triggered headlessly without editing opts).
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "var urlFlag = (typeof location !== \"undefined\" && location.search"
			+ " && location.search.indexOf(\"meshtest\") >= 0);"
			+ "return !!((o && o.meshWorkerSelfTest === true) || urlFlag);")
	private static native boolean getMeshWorkerSelfTestFlag();

	// Mesh-worker plan Phase B: opt-in flag for the worker-compile byte-parity self-test.
	// True if eaglercraftXOpts.meshWorkerCompileTest === true OR the URL has ?meshtest2.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "var urlFlag = (typeof location !== \"undefined\" && location.search"
			+ " && location.search.indexOf(\"meshtest2\") >= 0);"
			+ "return !!((o && o.meshWorkerCompileTest === true) || urlFlag);")
	private static native boolean getMeshWorkerCompileTestFlag();

	// Mesh-worker plan Phase C: master flag for routing real gameplay meshing to the worker
	// pool. Default ON this build: enabled unless explicitly turned off. ?nomesh (the kill
	// switch) always wins; then an explicit eaglercraftXOpts.meshWorkers === false is honored;
	// ?meshworkers force-enables; absent opts default to ON.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "var search = (typeof location !== \"undefined\" && location.search) ? location.search : \"\";"
			+ "if(search.indexOf(\"nomesh\") >= 0) return false;"
			+ "if(search.indexOf(\"meshworkers\") >= 0) return true;"
			+ "if(o && o.meshWorkers === false) return false;"
			+ "return true;")
	private static native boolean getMeshWorkersFlag();

	// Mesh-worker plan Phase C: the 1-in-32 runtime byte-parity tripwire (a worker result is
	// also compiled inline and byte-compared). This is diagnostic work and is OFF by default;
	// eaglercraftXOpts.meshWorkerVerify === true or ?meshworkerverify explicitly enables it.
	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "var search = (typeof location !== \"undefined\" && location.search) ? location.search : \"\";"
			+ "if(search.indexOf(\"meshworkerverify\") >= 0) return true;"
			+ "return !!(o && o.meshWorkerVerify === true);")
	private static native boolean getMeshWorkerVerifyFlag();

	@JSBody(params = {}, script = "var o = (typeof eaglercraftXOpts !== \"undefined\") ? eaglercraftXOpts : null;"
			+ "if(typeof o === \"string\") { try { o = JSON.parse(o); } catch(e) { o = null; } }"
			+ "var search = (typeof location !== \"undefined\" && location.search) ? location.search : \"\";"
			+ "return !!((o && o.perfDebug === true) || search.indexOf(\"perfdebug\") >= 0);")
	private static native boolean getPerfDebugFlag();

	// F3 heap stats: performance.memory is Chromium-only (undefined elsewhere).
	@JSBody(params = {}, script = "try { var m = typeof performance !== \"undefined\" && performance.memory;"
			+ " return !!(m && Number(m.usedJSHeapSize) > 0 && Number(m.totalJSHeapSize) > 0"
			+ " && Number(m.jsHeapSizeLimit) > 0); } catch(e) { return false; }")
	private static native boolean hasPerformanceMemory();

	@JSBody(params = {}, script = "return Number(performance.memory.usedJSHeapSize) || 0;")
	private static native double perfMemUsed();

	@JSBody(params = {}, script = "return Number(performance.memory.totalJSHeapSize) || 0;")
	private static native double perfMemTotal();

	@JSBody(params = {}, script = "return Number(performance.memory.jsHeapSizeLimit) || 0;")
	private static native double perfMemLimit();

	@JSBody(params = {}, script = "try {"
			+ "var p = globalThis.__meshWorkerPool || {};"
			+ "return [p.gpuAllocatedBytes || 0, p.gpuCapacityBytes || 0,"
			+ "p.gpuHeaps || 0, p.gpuAllocations || 0, p.stagedAllocations || 0];"
			+ "} catch(e) { return null; }")
	private static native double[] rendererMemoryStats();

	@JSBody(params = {}, script = "try {"
			+ "var n = (navigator && navigator.hardwareConcurrency) | 0;"
			+ "return n > 0 ? (n + ' logical threads (model/clock hidden)')"
			+ " : 'model/clock hidden by browser';"
			+ "} catch(e) { return 'model/clock hidden by browser'; }")
	private static native String browserCpuInfo();

	// ---- serverWorker (Phase 3.4 seam b): hand the resolved EPK URL(s) to the worker realm ----
	// JS statics are per-realm: a freshly spawned server Web Worker has an empty
	// PlatformAssets.assets and a null configEPKFiles, so ServerPacksSource.createVanillaPackSource
	// would fall through to the desktop classpath path and fail. The client already resolved the
	// assets.epk URL(s) at boot (eaglercraftXOpts.assetsURI), so it packs them into the role:server
	// meta and the worker re-fetches assets.epk itself (same-origin, already HTTP-cached from the
	// client boot — near-zero extra cost) and populates its own PlatformAssets map.
	private static final char EPK_MARK = '\u0001';   // "role:server" <MARK> packed
	private static final char EPK_ENTRY_SEP = '\u0002'; // between EPK entries
	private static final char EPK_FIELD_SEP = '\u0003'; // between url and path

	/** [CLIENT] the role:server meta with the resolved EPK URL(s) appended for the worker realm. */
	public static String buildServerWorkerRoleMeta() {
		// StringBuilder on purpose: a `+` concat here constant-folds EPK_MARK () into the
		// makeConcatWithConstants recipe, and TeaVM 0.13's StringConcatFactorySubstitutor throws
		// IndexOutOfBoundsException on recipes with embedded / constants (link-breaker).
		return new StringBuilder("role:server").append(EPK_MARK).append(packConfigEPKForWorker()).toString();
	}

	/** [CLIENT] pack {@link #configEPKFiles} as url&lt;F&gt;path&lt;E&gt;url&lt;F&gt;path... */
	public static String packConfigEPKForWorker() {
		EPKFileEntry[] files = configEPKFiles;
		if(files == null || files.length == 0) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		boolean first = true;
		for(int i = 0; i < files.length; ++i) {
			// c97 perf (server-start): the integrated-server worker only needs the DATAPACK
			// (data/minecraft/... worldgen/tags/recipes/loot/advancements) + the built-in pack
			// metadata, all of which live in assets.epk (~5.5 MB). sounds.epk (~26 MB) and music.epk
			// (~41 MB) are PURE ogg audio the server never touches — sound events are code-registered
			// (BuiltInRegistries.SOUND_EVENT), sounds.json is a client-only resource. Skipping them
			// saves the worker realm re-fetching + indexing ~66 MB (measured ~3.7 s of the boot path,
			// c96 trace) and ~66 MB of worker RAM (relieves the 3-worker-parse peak). The client realm
			// still loads all three for playback; this only trims what crosses to the server worker.
			String url = files[i].url;
			if(isAudioOnlyEPK(url)) {
				continue;
			}
			if(!first) {
				sb.append(EPK_ENTRY_SEP);
			}
			first = false;
			// Resolve to ABSOLUTE here in the client (page) realm. The deployed assetsURI is a
			// page-relative URL (e.g. "assets.epk?v=cNN"); the worker is spawned from the classes.js
			// Blob, so its self.location is blob:origin/<uuid> and a relative fetch()/XHR inside the
			// worker would misresolve (and EPKDownloadHelper's win.getLocation() fallback NPEs there
			// because PlatformRuntime.win is unset in the worker realm). An absolute URL fetches the
			// same origin-rooted asset the client already cached.
			sb.append(url == null ? "" : resolveAbsoluteURLForWorker(url)).append(EPK_FIELD_SEP)
					.append(files[i].path == null ? "" : files[i].path);
		}
		return sb.toString();
	}

	/** [CLIENT] audio-only EPK (sounds/music) — never needed by the integrated server worker.
	 *  Matched on the URL's file segment so query strings (?v=cNN) don't defeat it. Conservative:
	 *  only the two known audio pack names are skipped; anything else (incl. assets.epk) is kept. */
	private static boolean isAudioOnlyEPK(String url) {
		if(url == null) {
			return false;
		}
		String u = url.toLowerCase(java.util.Locale.ROOT);
		return u.contains("sounds.epk") || u.contains("music.epk");
	}

	// [CLIENT realm] resolve a (possibly page-relative) URL to absolute against the page's base
	// URL. data:/blob:/already-absolute URLs pass through unchanged. Falls back to the raw url if
	// URL construction is unavailable.
	@JSBody(params = { "url" }, script =
			"try {"
			+ " var base = (typeof document !== \"undefined\" && document.baseURI) ? document.baseURI"
			+ "   : ((typeof location !== \"undefined\" && location.href) ? location.href : null);"
			+ " return base ? new URL(url, base).href : url;"
			+ "} catch(e) { return url; }")
	private static native String resolveAbsoluteURLForWorker(String url);

	/** [WORKER] strip the "role:server" prefix + {@link #EPK_MARK} and return the packed EPK payload. */
	public static String extractWorkerEPKPayload(String roleMeta) {
		if(roleMeta == null) {
			return "";
		}
		int i = roleMeta.indexOf(EPK_MARK);
		return i < 0 ? "" : roleMeta.substring(i + 1);
	}

	/**
	 * [WORKER] parse the packed EPK string and fetch the EPK(s) into
	 * {@link net.lax1dude.eaglercraft.v1_8.internal.PlatformAssets#assets}. No version check
	 * (the client already validated the same file at boot). Throws if nothing was passed.
	 */
	public static void downloadWorkerEPK(String packed) {
		if(packed == null || packed.isEmpty()) {
			throw new IllegalStateException(
					"serverWorker: no EPK URL(s) were passed to the worker realm (empty role:server meta)");
		}
		String[] entries = packed.split("\u0002");
		EPKFileEntry[] files = new EPKFileEntry[entries.length];
		for(int i = 0; i < entries.length; ++i) {
			int sep = entries[i].indexOf(EPK_FIELD_SEP);
			String url = sep < 0 ? entries[i] : entries[i].substring(0, sep);
			String path = sep < 0 ? "" : entries[i].substring(sep + 1);
			files[i] = new EPKFileEntry(url, path);
		}
		// PlatformAssets.assets is package-private to net.lax1dude...internal; route the actual
		// map population through PlatformRuntime (same package as PlatformAssets).
		net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime.populateWorkerAssets(files);
	}

	public static String configRootElementId = null;
	public static HTMLElement configRootElement =  null;
	public static EPKFileEntry[] configEPKFiles = null;
	public static String configLocalesFolder = null;
	public static boolean crashOnUncaughtExceptions = false;

	// Ported from 1.8 workspace EaglerProfile: the default-username name pool and
	// generator (two names + 4 digits, retried until <= 16 chars). The chosen name
	// persists in Eagler local storage ("<ns>.username") so it is stable across
	// reloads; the Profile screen will write the same key once it is ported.
	private static final String[] defaultNames = new String[] {
			"Yeeish", "Yeeish", "Yee", "Yee", "Yeer", "Yeeler", "Eagler", "Eagl",
			"Darver", "Darvler", "Vool", "Vigg", "Vigg", "Deev", "Yigg", "Yeeg"
	};

	public static String getEaglerUsername() {
		try {
			byte[] b = PlatformApplication.getLocalStorage("username");
			if(b != null) {
				String s = (new String(b, StandardCharsets.UTF_8)).trim();
				if(!s.isEmpty()) {
					return s.replaceAll("[^A-Za-z0-9]", "_");
				}
			}
		}catch(Throwable t) {
		}
		EaglercraftRandom rand = new EaglercraftRandom();
		String username;
		do {
			username = HString.format("%s%s%04d", defaultNames[rand.nextInt(defaultNames.length)],
					defaultNames[rand.nextInt(defaultNames.length)], rand.nextInt(10000));
		}while(username.length() > 16);
		try {
			PlatformApplication.setLocalStorage("username", username.getBytes(StandardCharsets.UTF_8));
		}catch(Throwable t) {
		}
		return username;
	}

	@JSFunctor
	private static interface WindowErrorHandler extends JSObject {
		void call(String message, String file, int line, int col, JSError error);
	}

	@JSBody(params = { "win", "handler" }, script = "var evtHandler = function(e) { handler("
			+ "(typeof e.message === \"string\") ? e.message : null,"
			+ "(typeof e.filename === \"string\") ? e.filename : null,"
			+ "(typeof e.lineno === \"number\") ? e.lineno : 0,"
			+ "(typeof e.colno === \"number\") ? e.colno : 0,"
			+ "(typeof e.error === \"undefined\") ? null : e.error);}; win.addEventListener(\"error\", evtHandler);"
			+ "return evtHandler;")
	private static native JSObject setWindowErrorHandler(Window win, WindowErrorHandler handler);

	@JSBody(params = { "win", "handler" }, script = "win.removeEventListener(\"error\", handler);")
	private static native void removeWindowErrorHandler(Window win, JSObject handler);

	public static void removeErrorHandler(Window win) {
		if(windowErrorHandler != null) {
			removeWindowErrorHandler(win, windowErrorHandler);
			windowErrorHandler = null;
		}
	}

	public static void showCrashScreen(String message, Throwable t) {
		try {
			showCrashScreen(message + "\n\n" + EagRuntime.getStackTrace(t));
		}catch(Throwable tt) {
		}
	}

	private static boolean isCrashed = false;

	public static void showCrashScreen(String t) {
		stopGame("The game crashed", t);
	}

	public static void showIncompatibleScreen(String t) {
		stopGame("This browser can't run the game", t);
	}

	public static void showContextLostScreen(String t) {
		stopGame("The browser stopped the game's graphics", "This happens when the graphics card or its driver restarts, or when the computer runs out of memory.\n\n" + t);
	}

	/**
	 * The end of the game for this page: shows index.html's stop screen with the report, and lets an open world save
	 * itself. Only the first problem is shown, what comes after it is nearly always caused by it.
	 */
	private static void stopGame(String title, String text) {
		if (isCrashed) {
			systemErr.println("After the crash: " + text);
			return;
		}
		isCrashed = true;
		try {
			net.minecraft.client.Minecraft.webStop();
		} catch (Throwable tt) {
			systemErr.println("Could not stop the game: " + tt);
		}
		try {
			net.lax1dude.eaglercraft.v1_8.minecraft.WorldClient.stopAfterCrash();
		} catch (Throwable tt) {
			systemErr.println("Could not tell the world to save: " + tt);
		}
		Window.setTimeout(net.lax1dude.eaglercraft.v1_8.sp.internal.ClientPlatformSingleplayer::killWorker, 30000);
		showStopScreen(title, text + "\n\n" + describePage());
		try {
			PlatformRuntime.removeEventHandlers();
		} catch (Throwable tt) {
			systemErr.println("Could not let go of the mouse and keyboard: " + tt);
		}
		disposeGameCanvasJS();
	}

	@JSBody(params = { "title", "text" }, script = "window.__stop(title, text);")
	private static native void showStopScreen(String title, String text);

	/** What a bug report needs to know about the browser. Nothing that says who or where the player is. */
	@JSBody(params = {}, script = "var o = [], c, g, i, m;"
			+ "try { o.push('Browser: ' + navigator.userAgent); } catch(e) {}"
			+ "try { c = document.querySelector('canvas._eaglercraftX_canvas_element'); g = c && c.getContext('webgl2'); i = g && g.getExtension('WEBGL_debug_renderer_info');"
			+ " o.push('Graphics: ' + (g ? g.getParameter(i ? i.UNMASKED_RENDERER_WEBGL : g.RENDERER) + (g.isContextLost() ? ' (stopped)' : '') : 'none')); } catch(e) {}"
			+ "try { o.push('Window: ' + innerWidth + 'x' + innerHeight + ' at ' + devicePixelRatio); } catch(e) {}"
			+ "try { m = performance.memory; if (m) o.push('Memory: ' + Math.round(m.usedJSHeapSize / 1048576) + ' of ' + Math.round(m.jsHeapSizeLimit / 1048576) + ' MB'); } catch(e) {}"
			+ "try { o.push('Time since start: ' + Math.round(performance.now() / 1000) + ' s'); } catch(e) {}"
			+ "return o.join('\\n');")
	private static native String describePage();

	/** Crash cleanup: force-free the crashed instance's GPU memory + canvas. getContext
	 *  on an already-initialized canvas returns the SAME live context, so
	 *  WEBGL_lose_context.loseContext() releases its textures/buffers/FBOs; then the
	 *  canvas is detached so the compositor drops the backbuffer too. Best-effort. */
	@JSBody(params = { }, script = "try {"
			+ " var cvs = document.getElementsByClassName('_eaglercraftX_canvas_element');"
			+ " for(var i = cvs.length - 1; i >= 0; --i) { var c = cvs[i];"
			+ "  try { var gl = c.getContext('webgl2') || c.getContext('webgl');"
			+ "   if(gl) { var ext = gl.getExtension('WEBGL_lose_context'); if(ext) ext.loseContext(); } } catch(e) {}"
			+ "  try { if(c.parentNode) c.parentNode.removeChild(c); } catch(e) {} }"
			+ "} catch(e) {}")
	private static native void disposeGameCanvasJS();

	/** Drive the index.html eagler boot splash's progress bar + status line so the
	 *  long black parse/EPK/model-bake window shows genuine "unpacking assets" progress
	 *  instead of a black screen (Matej). No-op if the splash already handed off. */
	@JSBody(params = { "pct", "text" }, script =
			"try { if(typeof window.__eaglerBoot === 'function') window.__eaglerBoot(pct, text); } catch(e) {}")
	private static native void emitBootStageJS(int pct, String text);
}
