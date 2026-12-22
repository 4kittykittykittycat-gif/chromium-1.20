import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import org.teavm.tooling.ConsoleTeaVMToolLog;
import org.teavm.tooling.TeaVMProblemRenderer;
import org.teavm.tooling.TeaVMTargetType;
import org.teavm.tooling.builder.InProcessBuildStrategy;
import org.teavm.vm.TeaVMOptimizationLevel;
import org.teavm.vm.TeaVMPhase;
import org.teavm.vm.TeaVMProgressFeedback;
import org.teavm.vm.TeaVMProgressListener;

/**
 * Minimal standalone equivalent of the Gradle TeaVM WasmGC task.
 *
 * <p>The linker graph and optimizer are identical; only Gradle's resident model,
 * daemon registry and caches are absent from the linker JVM. This is important
 * for the 13 GiB hard process-tree build limit.</p>
 */
public final class StandaloneTeaVMLinker {

    private StandaloneTeaVMLinker() {
    }

    public static void main(String[] args) throws Exception {
        // 163: the link runs on its own thread with a very deep stack (CHROMIUM_LINK_STACK_MIB, default 2048).
        // TeaVM's AsyncMethodFinder walks callers recursively; with fast dependency analysis the call graph is
        // much wider and it overflowed (124, client-fast-analysis-link.log). The stack is only reserved, not used,
        // until code goes that deep.
        long stackMiB = 2048;
        try {
            String v = System.getenv("CHROMIUM_LINK_STACK_MIB");
            if (v != null && !v.isBlank()) stackMiB = Long.parseLong(v.trim());
        } catch (NumberFormatException ignored) {
        }
        Throwable[] failure = new Throwable[1];
        Thread link = new Thread(null, () -> {
            try {
                link(args);
            } catch (Throwable t) {
                failure[0] = t;
            }
        }, "teavm-link", stackMiB << 20);
        System.out.println("[standalone-teavm] link thread stack=" + stackMiB + " MB");
        link.start();
        link.join();
        if (failure[0] instanceof Exception e) throw e;
        if (failure[0] instanceof Error e) throw e;
        if (failure[0] != null) throw new RuntimeException(failure[0]);
    }

    private static void link(String[] args) throws Exception {
        if (args.length != 6 && args.length != 7) {
            throw new IllegalArgumentException(
                    "usage: StandaloneTeaVMLinker <classpath-file> <main-class> <output-dir> <output-file> "
                            + "<optimization> <obfuscated> [fast-dependency-analysis]");
        }
        boolean fastDependencyAnalysis = args.length == 7 && Boolean.parseBoolean(args[6]);
        List<String> classPath = Files.readAllLines(Path.of(args[0])).stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        Files.createDirectories(Path.of(args[2]));

        ConsoleTeaVMToolLog log = new ConsoleTeaVMToolLog(false);
        InProcessBuildStrategy builder = new InProcessBuildStrategy();
        builder.init();
        builder.setLog(log);
        builder.setProgressListener(new TeaVMProgressListener() {
            private int total;
            private int bucket = -1;

            private TeaVMPhase current;

            @Override
            public TeaVMProgressFeedback phaseStarted(TeaVMPhase phase, int count) {
                total = count;
                bucket = -1;
                System.out.println("[standalone-teavm] phase=" + phase + " workItems=" + count);
                if (current != null) MemoryReport.snapshot("end of " + current);
                current = phase;
                return TeaVMProgressFeedback.CONTINUE;
            }

            @Override
            public TeaVMProgressFeedback progressReached(int progress) {
                int nextBucket = total > 0 ? progress * 10 / total : 0;
                if (nextBucket > bucket) {
                    bucket = nextBucket;
                    System.out.println("[standalone-teavm] progress=" + progress + "/" + total);
                    if (nextBucket == 5) MemoryReport.snapshot(current + " half way");
                }
                return TeaVMProgressFeedback.CONTINUE;
            }
        });
        builder.setClassPathEntries(classPath);
        builder.setTargetType(TeaVMTargetType.WEBASSEMBLY_GC);
        builder.setMainClass(args[1]);
        builder.setTargetDirectory(Path.of(args[2]).toAbsolutePath().toString());
        builder.setTargetFileName(args[3]);
        builder.setDebugInformationGenerated(false);
        builder.setSourceMapsFileGenerated(false);
        builder.setFastDependencyAnalysis(fastDependencyAnalysis);
        builder.setOptimizationLevel(TeaVMOptimizationLevel.valueOf(args[4]));
        builder.setObfuscated(Boolean.parseBoolean(args[5]));
        builder.setStrict(true);
        builder.setClassesToPreserve(new String[0]);
        builder.setMinDirectBuffersSize(2 * 1024 * 1024);
        builder.setMaxDirectBuffersSize(32 * 1024 * 1024);
        builder.setImportedWasmMemory(false);
        builder.setProperties(new Properties());
        builder.setIncremental(false);

        System.out.println("[standalone-teavm] requestedOptimization=" + args[4]
                + " effectiveOptimization=" + (fastDependencyAnalysis ? "SIMPLE" : args[4])
                + " dependencyAnalysis=" + (fastDependencyAnalysis ? "fast" : "precise")
                + " strict=true obfuscated=" + args[5]);

        MemoryReport.start(args[3]);
        var result = builder.build();
        MemoryReport.snapshot("after the build (wasm written)");
        TeaVMProblemRenderer.describeProblems(result.getCallGraph(), result.getProblems(), log);
        if (!result.getProblems().getSevereProblems().isEmpty()) {
            throw new IllegalStateException("TeaVM reported severe problems");
        }
    }

    /**
     * Chromium Client: with CHROMIUM_LINK_MEMORY=1, writes what fills the link's memory at each stage to
     * wasm-toolchain/generated/classes-memory.txt (mesh-worker-memory.txt for the mesh worker) (a class histogram of live objects; it runs a full GC
     * first, so "used" is what is really in use). Costs a few minutes; nothing else changes.
     */
    static final class MemoryReport {
        static final boolean ON = "1".equals(System.getenv("CHROMIUM_LINK_MEMORY"));
        static final long START = System.nanoTime();

        static java.nio.file.Path file;
        static jdk.jfr.Recording rec;

        static void start(String outputName) throws java.io.IOException {
            if (!ON) return;
            file = java.nio.file.Path.of("wasm-toolchain", "generated", outputName.replace(".wasm", "") + "-memory.txt");
            Files.deleteIfExists(file);
            // 162: which code allocated what is still alive at the peak (JFR old-object samples with stack traces),
            // dumped at the end of dependency analysis to <name>-oldobjects.jfr. Cheap; nothing else changes.
            try {
                rec = new jdk.jfr.Recording();
                rec.enable("jdk.OldObjectSample").withStackTrace().with("cutoff", "infinity");
                rec.setToDisk(true);
                rec.start();
            } catch (Throwable t) {
                rec = null;
                System.out.println("[standalone-teavm] old-object recording not available: " + t);
            }
            snapshot("start");
        }

        static synchronized void snapshot(String label) {
            if (!ON || file == null) return;
            try {
                var server = java.lang.management.ManagementFactory.getPlatformMBeanServer();
                var name = new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand");
                String histo = (String) server.invoke(name, "gcClassHistogram", new Object[] { new String[0] },
                        new String[] { String[].class.getName() });
                var rt = Runtime.getRuntime();
                long used = rt.totalMemory() - rt.freeMemory();
                var out = new StringBuilder();
                out.append("== ").append(label).append(String.format(" (%.0f s): live %,d MB, heap %,d MB%n",
                        (System.nanoTime() - START) / 1e9, used >> 20, rt.totalMemory() >> 20));
                String[] lines = histo.split("\n");
                for (int i = 0; i < Math.min(lines.length, 90); i++) out.append(lines[i]).append('\n');
                if (lines.length > 0) out.append(lines[lines.length - 1]).append('\n');
                out.append('\n');
                Files.writeString(file, out.toString(), java.nio.file.StandardOpenOption.CREATE,
                        java.nio.file.StandardOpenOption.APPEND);
                System.out.println("[standalone-teavm] memory: " + label + " live=" + (used >> 20) + " MB");
                if (rec != null && label.startsWith("end of DEPENDENCY_ANALYSIS")) {
                    java.nio.file.Path jfr = java.nio.file.Path.of(file.toString().replace("-memory.txt", "-oldobjects.jfr"));
                    rec.dump(jfr);
                    rec.close();
                    rec = null;
                    System.out.println("[standalone-teavm] old-object samples: " + jfr);
                }
            } catch (Throwable t) {
                System.out.println("[standalone-teavm] memory report failed: " + t);
            }
        }
    }
}
