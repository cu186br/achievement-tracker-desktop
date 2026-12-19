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

    /** The consoles RetroAchievements supports, as it names them. Each can have a default emulator. */
    public static final String[] CONSOLES = {
        "Arcade", "NES/Famicom", "SNES/Super Famicom", "Nintendo 64", "Game Boy", "Game Boy Color", "Game Boy Advance", "Nintendo DS", "Nintendo DSi", "Virtual Boy", "Pokemon Mini",
        "Genesis/Mega Drive", "Sega CD", "32X", "Master System", "Game Gear", "SG-1000", "Saturn", "Dreamcast",
        "PlayStation", "PlayStation 2", "PlayStation Portable",
        "PC Engine/TurboGrafx-16", "PC Engine CD/TurboGrafx-CD", "PC-FX", "3DO Interactive Multiplayer",
        "Atari 2600", "Atari 7800", "Atari Lynx", "Atari Jaguar", "Atari Jaguar CD",
        "Neo Geo Pocket", "Neo Geo CD", "WonderSwan", "ColecoVision", "Intellivision", "Vectrex", "Magnavox Odyssey 2", "Fairchild Channel F",
        "Apple II", "MSX", "Amstrad CPC", "ZX81", "PC-8000/8800", "Arduboy", "WASM-4", "Uzebox", "TIC-80"};

    private static String norm(String t) { return t == null ? "" : t.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", ""); }

    /** Which listed console a game's console name belongs to ("" if none): the same name, or one name is the other's start ("SNES" for "SNES/Super Famicom"). */
    public static String match(String gameConsole) {
        String g = norm(gameConsole);
        if (g.isEmpty()) return "";
        for (String c : CONSOLES) if (norm(c).equals(g)) return c;
        for (String c : CONSOLES) for (String part : c.split("/")) { String n = norm(part); if (!n.isEmpty() && n.equals(g)) return c; }
        return "";
    }

    private static String conKey(String console) { return "emu_con:" + norm(console); }

    /** The emulator chosen for a console (the listed name), or "". */
    public static String exeFor(Store s, String console) { return s.pref(conKey(console), ""); }

    public static void setExeFor(Store s, String console, String exe) {
        s.setPref(conKey(console), exe == null ? "" : exe.trim());
        if (exe != null && !exe.trim().isEmpty()) s.setPref("emu_last", exe.trim());
    }

    /** What to start for a game: its own emulator if one was set, else the console's default; and its ROM. */
    public static Setup resolve(Store s, int raId, String gameConsole) {
        Setup own = get(s, raId);
        String exe = own.exe;
        if (exe.isEmpty()) { String c = match(gameConsole); if (!c.isEmpty()) exe = exeFor(s, c); }
        return new Setup(exe, own.rom, own.args);
    }

    public static void setRom(Store s, int raId, String rom) {
        Setup o = get(s, raId);
        s.setPref(key(raId), o.exe + "\n" + (rom == null ? "" : rom.trim()) + "\n" + o.args);
    }

    /** Seconds spent in the emulator, counted only when it was started from the program. */
    public static long seconds(Store s, int raId) {
        try { return Long.parseLong(s.pref("emu_time_" + raId, "0")); } catch (NumberFormatException e) { return 0; }
    }

    public static void addSeconds(Store s, int raId, long sec) { if (sec > 0) s.setPref("emu_time_" + raId, String.valueOf(seconds(s, raId) + sec)); }

    /** How many games have a setup, for the Statistics-style summaries and checks. */
    public static boolean has(Store s, int raId) { return get(s, raId).ready(); }
}
