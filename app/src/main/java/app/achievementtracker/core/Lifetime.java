package app.achievementtracker.core;

import java.util.LinkedHashSet;
import java.util.Set;

/** Counters that only ever grow over the life of the app (rare unlocks, night unlocks and so on), kept in preferences. They feed badges. */
public final class Lifetime {
    private Lifetime() { }

    public static long get(Store s, String key) { try { return Long.parseLong(s.pref("life_" + key, "0")); } catch (NumberFormatException e) { return 0; } }

    public static void add(Store s, String key, long n) { if (n > 0) s.setPref("life_" + key, String.valueOf(get(s, key) + n)); }

    public static void max(Store s, String key, long v) { if (v > get(s, key)) s.setPref("life_" + key, String.valueOf(v)); }

    /** A set of numbers kept as a comma list (for example the games that were unplayed when you added them). */
    public static Set<Integer> ids(Store s, String key) {
        Set<Integer> out = new LinkedHashSet<>();
        for (String p : s.pref("lifeset_" + key, "").split(",")) { try { if (!p.trim().isEmpty()) out.add(Integer.parseInt(p.trim())); } catch (NumberFormatException e) { /* skip */ } }
        return out;
    }

    public static void saveIds(Store s, String key, Set<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i : ids) { if (sb.length() > 0) sb.append(','); sb.append(i); }
        s.setPref("lifeset_" + key, sb.toString());
    }

    /** Notes how many achievements were unlocked on one day; the best day so far is the "marathon" record. */
    public static void day(Store s, long day, int count) {
        String[] p = s.pref("life_daycount", "").split(":");
        long d = -1, n = 0;
        try { if (p.length == 2) { d = Long.parseLong(p[0]); n = Long.parseLong(p[1]); } } catch (NumberFormatException e) { /* start again */ }
        n = d == day ? n + count : count;
        s.setPref("life_daycount", day + ":" + n);
        max(s, "marathon", n);
    }
}
