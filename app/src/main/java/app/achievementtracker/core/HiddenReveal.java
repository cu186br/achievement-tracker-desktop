package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Hidden achievements you chose to look at. A hidden achievement keeps its details out of sight until you earn it or ask to see them;
 * the ones you asked for are remembered here as "key|name" (key is the Steam appid, or minus the RetroAchievements game id).
 */
public final class HiddenReveal {
    private HiddenReveal() { }

    private static final String KEY = "ach_revealed";

    private static Set<String> read(Store s) {
        Set<String> out = new LinkedHashSet<>();
        try { for (Object o : Json.list(Json.parseShared(s.pref(KEY, "[]")))) out.add(Json.str(o, "")); } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    private static String id(int key, String name) { return key + "|" + name; }

    public static boolean has(Store s, int key, String name) { return read(s).contains(id(key, name)); }

    /** Shows (true) or hides (false) one achievement's details from now on. */
    public static void set(Store s, int key, String name, boolean shown) {
        Set<String> all = read(s);
        if (shown) all.add(id(key, name)); else all.remove(id(key, name));
        s.setPref(KEY, all.isEmpty() ? "" : Json.write(new ArrayList<Object>(all)));
    }

    /** Forgets everything remembered for a game that left the library. */
    public static void forget(Store s, int key) {
        Set<String> all = read(s);
        List<String> drop = new ArrayList<>();
        for (String x : all) if (x.startsWith(key + "|")) drop.add(x);
        if (drop.isEmpty()) return;
        all.removeAll(drop);
        s.setPref(KEY, all.isEmpty() ? "" : Json.write(new ArrayList<Object>(all)));
    }
}
