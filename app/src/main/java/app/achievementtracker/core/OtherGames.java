package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Games from outside Steam and RetroAchievements, with playtime counted by watching for the game's program or added by hand. */
public final class OtherGames {
    private OtherGames() {}

    public static final String PREF = "other_games";

    public static final class Entry {
        public String id = "", name = "", exe = "";     // exe: file name of the program to watch for, or empty for hand-entered time only
        public long seconds;                            // total time played
        public long lastPlayed;                         // unix seconds, 0 = never
        public long added;
    }

    /** Reads the list of other games (not on Steam or RetroAchievements) from the saved setting; bad entries are skipped. */
    public static List<Entry> all(Store s) {
        List<Entry> out = new ArrayList<>();
        String raw = s.pref(PREF, "");
        if (raw.isEmpty()) return out;
        try {
            for (Object x : Json.list(Json.parse(raw))) {
                Map<String, Object> m = Json.map(x);
                Entry e = new Entry();
                e.id = Json.str(m.get("id"), "");
                e.name = Json.str(m.get("name"), "");
                e.exe = Json.str(m.get("exe"), "");
                e.seconds = Json.lng(m.get("seconds"), 0);
                e.lastPlayed = Json.lng(m.get("last"), 0);
                e.added = Json.lng(m.get("added"), 0);
                if (!e.id.isEmpty() && !e.name.isEmpty()) out.add(e);
            }
        } catch (RuntimeException ex) { /* damaged value: start empty */ }
        return out;
    }

    public static void save(Store s, List<Entry> list) {
        List<Object> arr = new ArrayList<>();
        for (Entry e : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.id); m.put("name", e.name); m.put("exe", e.exe);
            m.put("seconds", e.seconds); m.put("last", e.lastPlayed); m.put("added", e.added);
            arr.add(m);
        }
        s.setPref(PREF, Json.write(arr));
    }

    public static synchronized Entry add(Store s, String name, String exe, long hoursAlready, long nowSec) {
        List<Entry> l = all(s);
        Entry e = new Entry();
        e.id = Long.toString(nowSec, 36) + Integer.toString(l.size() + 1, 36);
        for (Entry o : l) if (o.id.equals(e.id)) e.id += "x";
        e.name = name.trim();
        e.exe = exeName(exe);
        e.seconds = Math.max(0, hoursAlready) * 3600;
        e.added = nowSec;
        l.add(e);
        save(s, l);
        return e;
    }

    public static synchronized void remove(Store s, String id) {
        List<Entry> l = all(s);
        l.removeIf(e -> e.id.equals(id));
        save(s, l);
    }

    public static long totalSeconds(Store s) {
        long t = 0;
        for (Entry e : all(s)) t += e.seconds;
        return t;
    }

    /** Most recently played first, then by name. */
    public static void sort(List<Entry> l) {
        Collections.sort(l, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) {
                if (a.lastPlayed != b.lastPlayed) return Long.compare(b.lastPlayed, a.lastPlayed);
                return a.name.compareToIgnoreCase(b.name);
            }
        });
    }

    /** The file name of a program path (either kind of slash), lower case; a plain name stays as it is. */
    public static String exeName(String pathOrName) {
        if (pathOrName == null) return "";
        String p = pathOrName.trim().replace('\\', '/');
        if (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        int i = p.lastIndexOf('/');
        return (i >= 0 ? p.substring(i + 1) : p).toLowerCase(java.util.Locale.ROOT);
    }

    private static String stem(String n) { return n.endsWith(".exe") ? n.substring(0, n.length() - 4) : n; }

    /** True when a running program (its path or name) is the one a game is waiting for; ".exe" and capitals do not matter. */
    public static boolean matches(String exe, String runningPathOrName) {
        if (exe == null || exe.isEmpty() || runningPathOrName == null || runningPathOrName.isEmpty()) return false;
        return stem(exeName(exe)).equals(stem(exeName(runningPathOrName)));
    }

    /**
     * Adds `elapsedSec` to every game whose program is among `running` (paths or names). Returns the ids of the games that were running.
     * Time is added in small steps, so the caller keeps `elapsedSec` short (the gap since the last check, capped).
     */
    public static synchronized Set<String> tick(Store s, Iterable<String> running, long elapsedSec, long nowSec) {
        Set<String> playing = new java.util.LinkedHashSet<>();
        List<Entry> l = all(s);
        boolean any = false;
        for (Entry e : l) {
            if (e.exe.isEmpty()) continue;
            for (String r : running) if (matches(e.exe, r)) { playing.add(e.id); break; }
        }
        if (playing.isEmpty() || elapsedSec <= 0) return playing;
        for (Entry e : l) if (playing.contains(e.id)) { e.seconds += elapsedSec; e.lastPlayed = nowSec; any = true; }
        if (any) save(s, l);
        return playing;
    }

    public static String hoursText(long seconds) {
        double h = seconds / 3600.0;
        if (seconds < 60) return "0 min";
        if (h < 1) return (seconds / 60) + " min";
        return String.format(java.util.Locale.US, "%.1f hours", h);
    }
}
