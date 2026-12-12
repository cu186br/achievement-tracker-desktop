package app.achievementtracker.desktop;

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;

/** Keeps the program's memory use in check, and says where it is going when someone asks. */
final class Mem {
    private Mem() { }

    /**
     * Java keeps memory it has used for itself and, by default, only hands it back to Windows after a long time, so a program that runs all day
     * looks as if it leaks. These settings can be changed while the program runs: an idle program collects its garbage every minute and gives the
     * unused part back, and the heap is not left much larger than what is in use. Settings the running Java does not allow are skipped.
     */
    static void tune() {
        try {
            com.sun.management.HotSpotDiagnosticMXBean b = ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class);
            String[][] opts = {{"G1PeriodicGCInterval", "60000"}, {"MinHeapFreeRatio", "10"}, {"MaxHeapFreeRatio", "30"}};
            for (String[] o : opts) { try { b.setVMOption(o[0], o[1]); } catch (Throwable e) { /* not available on this Java */ } }
        } catch (Throwable e) { /* no management beans: nothing to tune */ }
        try { Toolkit.getDefaultToolkit().addAWTEventListener(e -> lastInput = System.currentTimeMillis(),
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.KEY_EVENT_MASK); } catch (Throwable e) { /* headless */ }
        Thread t = new Thread(Mem::watch, "memory");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static volatile long lastInput = System.currentTimeMillis();

    /**
     * Once a minute: if Java is holding a lot more memory than the program uses and nobody has touched it for half a minute, run one full
     * clean-up. That is the only kind that shrinks the heap again, so Task Manager shows what the program really needs.
     */
    private static void watch() {
        while (true) {
            try { Thread.sleep(60_000); } catch (InterruptedException e) { return; }
            Runtime rt = Runtime.getRuntime();
            long held = rt.totalMemory(), used = held - rt.freeMemory();
            boolean idle = System.currentTimeMillis() - lastInput > 30_000;
            if (idle && held - used > 200L * 1024 * 1024) System.gc();
        }
    }

    /** Lets go of everything that can be loaded again, and asks Java to give the memory back. Returns a short description. */
    static String trim() {
        long pics = Images.trim();
        Look.trimBaked();
        System.gc();
        return "Let go of " + (pics / (1024 * 1024)) + " MB of pictures; " + usedMb() + " MB is now in use.";
    }

    static long usedMb() { return (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024); }

    /** Numbers and the biggest kinds of object in memory, for sending when memory use looks wrong. */
    static String report() {
        StringBuilder r = new StringBuilder();
        Runtime rt = Runtime.getRuntime();
        MemoryUsage h = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        r.append("Memory report\n");
        r.append("Java ").append(System.getProperty("java.version")).append(" on ").append(System.getProperty("os.name")).append("\n");
        r.append("In use: ").append(usedMb()).append(" MB   Held by Java: ").append(rt.totalMemory() / (1024 * 1024)).append(" MB   Limit: ").append(rt.maxMemory() / (1024 * 1024)).append(" MB\n");
        r.append("Heap committed: ").append(h.getCommitted() / (1024 * 1024)).append(" MB\n");
        r.append("Pictures kept: ").append(Images.describe()).append("\n");
        r.append("Threads: ").append(Thread.activeCount()).append("\n");
        try {
            for (String f : new String[]{"G1PeriodicGCInterval", "MinHeapFreeRatio", "MaxHeapFreeRatio"})
                r.append(f).append(" = ").append(ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).getVMOption(f).getValue()).append("\n");
        } catch (Throwable e) { /* ignore */ }
        try {
            javax.management.ObjectName n = new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand");
            Object out = ManagementFactory.getPlatformMBeanServer().invoke(n, "gcClassHistogram", new Object[]{new String[0]}, new String[]{String[].class.getName()});
            String[] lines = String.valueOf(out).split("\n");
            r.append("\nBiggest kinds of object (after a clean-up):\n");
            for (int i = 0; i < Math.min(lines.length, 26); i++) r.append(lines[i].trim()).append("\n");
        } catch (Throwable e) { r.append("\n(The list of object kinds is not available on this Java.)\n"); }
        return r.toString();
    }
}
