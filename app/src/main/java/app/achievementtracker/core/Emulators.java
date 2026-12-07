package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.List;

/** Which emulator and ROM file open a RetroAchievements game. Kept in preferences, so it is saved and restored with everything else. */
public final class Emulators {
    private Emulators() { }

    /** One game's setup: the emulator program, the ROM file and any extra start-up words. */
    public static final class Setup {
        public final String exe, rom, args;
        public Setup(String exe, String rom, String args) { this.exe = exe == null ? "" : exe.trim(); this.rom = rom == null ? "" : rom.trim(); this.args = args == null ? "" : args.trim(); }
        public boolean ready() { return !exe.isEmpty() && !rom.isEmpty(); }
    }

    private static String key(int raId) { return "emu_" + raId; }

    public static Setup get(Store s, int raId) {
        String[] p = s.pref(key(raId), "").split("\n", -1);
        return new Setup(p.length > 0 ? p[0] : "", p.length > 1 ? p[1] : "", p.length > 2 ? p[2] : "");
    }

    public static void set(Store s, int raId, Setup u) {
        s.setPref(key(raId), u.exe.isEmpty() && u.rom.isEmpty() ? "" : u.exe + "\n" + u.rom + "\n" + u.args);
        if (!u.exe.isEmpty()) s.setPref("emu_last", u.exe);
    }

    public static void clear(Store s, int raId) { s.setPref(key(raId), ""); }

    /** The emulator used last, offered as the starting point for the next game. */
    public static String last(Store s) { return s.pref("emu_last", ""); }

    /** The command line: program, then any extra words (quotes keep a spaced word together), then the ROM path as one piece. */
    public static List<String> command(Setup u) {
        List<String> out = new ArrayList<>();
        out.add(u.exe);
        StringBuilder cur = new StringBuilder();
        boolean quoted = false, any = false;
        for (char c : u.args.toCharArray()) {
            if (c == '"') { quoted = !quoted; any = true; }
            else if (Character.isWhitespace(c) && !quoted) { if (any || cur.length() > 0) out.add(cur.toString()); cur.setLength(0); any = false; }
            else cur.append(c);
        }
        if (any || cur.length() > 0) out.add(cur.toString());
        out.add(u.rom);
        return out;
    }

    /** How many games have a setup, for the Statistics-style summaries and checks. */
    public static boolean has(Store s, int raId) { return get(s, raId).ready(); }
}
