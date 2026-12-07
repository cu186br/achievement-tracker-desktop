package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every achievement you earned in the games that have achievement sets (name, description, rarity, when), so a set can show them all.
 * Other games keep only their rarest ones (see Rarity), which keeps the saved file small.
 * Also remembers when a finished game was first seen finished, for the games where Steam gives no unlock times.
 */
public final class Earned {
    private Earned() { }

    private static String key(int appid) { return "earned_" + appid; }
    private static final String DONE = "done_seen";

    public static void save(Store s, int appid, List<Rarity.Own> earned) {
        if (earned.isEmpty()) { s.setPref(key(appid), ""); return; }
        List<Object> rows = new ArrayList<>();
        for (Rarity.Own o : earned) {
            List<Object> r = new ArrayList<>();
            r.add(o.name); r.add(o.desc); r.add(Math.round(Math.max(o.pct, -1) * 10)); r.add(o.time);
            rows.add(r);
        }
        s.setPref(key(appid), Json.write(rows));
    }

    public static void forget(Store s, int appid) {
        s.setPref(key(appid), "");
        setSeen(s, appid, 0);
    }

    /** Everything kept for a game, by achievement name (empty when nothing was kept). */
    public static Map<String, Rarity.Own> forGame(Store s, int appid) {
        Map<String, Rarity.Own> out = new LinkedHashMap<>();
        String raw = s.pref(key(appid), "");
        if (raw.isEmpty()) return out;
        try {
            for (Object x : Json.list(Json.parseShared(raw))) {
                List<Object> r = Json.list(x);
                if (r.size() >= 4) {
                    long p = Json.lng(r.get(2), -1);
                    out.put(Json.str(r.get(0), ""), new Rarity.Own(appid, Json.str(r.get(0), ""), Json.str(r.get(1), ""), p < 0 ? -1 : p / 10.0, Json.lng(r.get(3), 0)));
                }
            }
        } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    // ---- when a finished game was first seen finished ----

    public static long seen(Store s, int appid) {
        String raw = s.pref(DONE, "");
        if (raw.isEmpty()) return 0;
        try { return Json.lng(Json.map(Json.parseShared(raw)).get(String.valueOf(appid)), 0); } catch (RuntimeException e) { return 0; }
    }

    public static synchronized void setSeen(Store s, int appid, long sec) {
        Map<String, Object> m;
        try { m = s.pref(DONE, "").isEmpty() ? new LinkedHashMap<String, Object>() : Json.map(Json.parse(s.pref(DONE, "{}"))); } catch (RuntimeException e) { m = new LinkedHashMap<>(); }
        if (sec <= 0) { if (m.remove(String.valueOf(appid)) == null) return; }
        else m.put(String.valueOf(appid), sec);
        s.setPref(DONE, Json.write(m));
    }

    /** When a finished game was finished: Steam's own newest unlock time, else the day it was first seen finished, else 0. */
    public static long completedAt(Store s, Models.Game g) {
        if (g == null || !g.done()) return 0;
        return g.lastUnlock > 0 ? g.lastUnlock : seen(s, g.appid);
    }
}
