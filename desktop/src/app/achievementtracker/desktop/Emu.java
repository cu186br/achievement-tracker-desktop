package app.achievementtracker.desktop;

import app.achievementtracker.core.Emulators;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Starts a RetroAchievements game in its emulator and counts the time it stays open. */
final class Emu {
    private Emu() { }

    private static final Map<Integer, Long> RUNNING = new ConcurrentHashMap<>();

    static boolean running(int raId) { return RUNNING.containsKey(raId); }

    /** Seconds since this game's emulator was started from the app (0 when it is not running). */
    static long runningSeconds(int raId) { Long b = RUNNING.get(raId); return b == null ? 0 : Math.max(0, (System.currentTimeMillis() - b) / 1000); }

    static String duration(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + " h " + m + " min" : sec >= 60 ? m + " min" : sec + " s";
    }

    private static File pick(JFrame f, String title, File near) {
        JFileChooser c = Chooser.make();
        c.setDialogTitle(title);
        if (near != null && near.getParentFile() != null && near.getParentFile().isDirectory()) c.setCurrentDirectory(near.getParentFile());
        return c.showOpenDialog(f) == JFileChooser.APPROVE_OPTION ? c.getSelectedFile() : null;
    }

    /** Plays the game. A missing emulator (for this console) or ROM is asked for once and remembered. */
    static void play(final JFrame f, final Store store, final int raId, final String name, final String console, final Runnable changed) {
        if (running(raId)) { if (f != null) Sheet.message(f, name + " is already running."); return; }
        Emulators.Setup u = Emulators.resolve(store, raId, console);
        String listed = Emulators.match(console);
        if (u.exe.isEmpty() || !new File(u.exe).isFile()) {
            File e = pick(f, "Choose the emulator for " + (console.isEmpty() ? name : console) + " games (it needs RetroAchievements support)", new File(Emulators.last(store)));
            if (e == null) return;
            if (!listed.isEmpty()) Emulators.setExeFor(store, listed, e.getAbsolutePath());
            else Emulators.set(store, raId, new Emulators.Setup(e.getAbsolutePath(), u.rom, u.args));       // a console that is not on the list keeps its emulator with the game
            u = Emulators.resolve(store, raId, console);
            if (u.exe.isEmpty()) u = new Emulators.Setup(e.getAbsolutePath(), u.rom, u.args);
        }
        if (u.rom.isEmpty() || !new File(u.rom).isFile()) {
            File r = pick(f, "Find the ROM file for " + name, u.rom.isEmpty() ? null : new File(u.rom));
            if (r == null) return;
            Emulators.setRom(store, raId, r.getAbsolutePath());
            u = new Emulators.Setup(u.exe, r.getAbsolutePath(), u.args);
        }
        final Emulators.Setup run = u;
        try {
            ProcessBuilder pb = new ProcessBuilder(Emulators.command(run));
            File exe = new File(run.exe);
            if (exe.getParentFile() != null) pb.directory(exe.getParentFile());          // most emulators expect to start from their own folder
            final Process p = pb.start();
            final long began = System.currentTimeMillis();
            RUNNING.put(raId, began);
            if (changed != null) changed.run();
            Thread t = new Thread(() -> {
                try { p.waitFor(); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                final long secs = (System.currentTimeMillis() - began) / 1000;
                SwingUtilities.invokeLater(() -> {
                    RUNNING.remove(raId);
                    Emulators.addSeconds(store, raId, secs);
                    if (changed != null) changed.run();
                });
            }, "emulator-watch");
            t.setDaemon(true);
            t.start();
            // Out of the way for the game: close an open game window and minimise this program (as Play in Steam does)
            Sheet.closeAll();
            if (f != null) f.setState(java.awt.Frame.ICONIFIED);
        } catch (Exception ex) { if (f != null) Sheet.message(f, "Could not start the emulator: " + ex.getMessage()); }
    }
}
