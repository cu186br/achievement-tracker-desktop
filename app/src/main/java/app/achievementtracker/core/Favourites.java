package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The games you marked as favourites: Steam games by app id ("steam") and RetroAchievements games by game id ("retro"). */
public final class Favourites {
    private Favourites() { }

    private static String key(String kind) { return "fav_" + (kind.equals("retro") ? "retro" : "steam"); }

    public static Set<Integer> keys(Store s, String kind) {
        Set<Integer> out = new LinkedHashSet<>();
        try { for (Object o : Json.list(Json.parse(s.pref(key(kind), "[]")))) out.add((int) Json.lng(o, 0)); } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    public static boolean is(Store s, String kind, int id) { return keys(s, kind).contains(id); }

    /** Adds or removes a favourite; returns true when it is a favourite now. */
    public static boolean toggle(Store s, String kind, int id) {
        Set<Integer> p = keys(s, kind);
        boolean now = !p.remove(id);
        if (now) p.add(id);
        List<Object> raw = new ArrayList<>();
        for (int x : p) raw.add((long) x);
        s.setPref(key(kind), Json.write(raw));
        return now;
    }
}
