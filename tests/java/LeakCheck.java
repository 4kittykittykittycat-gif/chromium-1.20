import java.util.*;
/** Values of threads that have ended, and weak keys that are gone, must not stay in the memory (B-032). 20 MB when it is right, 495 MB when it was not. */
public class LeakCheck {
    static final ThreadLocal<byte[]> BIG = ThreadLocal.withInitial(() -> new byte[1 << 20]);
    static final ThreadLocal<String> NAME = new ThreadLocal<>();
    static final Map<Object, byte[]> WEAK = new WeakHashMap<>();
    public static void main(String[] a) throws Exception {
        NAME.set("main"); BIG.get()[0] = 7;
        List<String> seen = new ArrayList<>();
        Thread stays = new Thread(() -> { NAME.set("stays"); BIG.get()[0] = 9; try { Thread.sleep(3000); } catch (InterruptedException e) { } seen.add("stays " + NAME.get() + BIG.get()[0]); NAME.remove(); seen.add("removed " + NAME.get()); NAME.set(null); seen.add("null " + NAME.get()); });
        stays.start();
        for (int i = 0; i < 300; i++) {
            int n = i;
            Thread t = new Thread(() -> { String b = NAME.get(); NAME.set("t" + n); byte[] v = BIG.get(); v[0]++; if (n % 100 == 0) seen.add(b + NAME.get() + BIG.get()[0]); });
            t.start(); if (n < 3) System.out.println("a" + n); t.join(); if (n < 3) System.out.println("b" + n);
        }
        Object kept = new Object(); WEAK.put(kept, new byte[5]);
        for (int i = 0; i < 20000; i++) { WEAK.put(new Object(), new byte[10000]); if (i % 5000 == 0) System.out.println("w" + i); if (i % 50 == 0) Thread.sleep(1); }
        stays.join();
        System.out.println("seen = " + seen + NAME.get() + BIG.get()[0] + WEAK.get(kept).length);
        System.out.println("ended = 1");
    }
}
