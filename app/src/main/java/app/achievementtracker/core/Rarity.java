package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How rare the achievements you already earned are (the share of players who have each). Only the rarer ones are kept per game
 * (at most 12, and only ones at 40% or less), so this stays small however big the library is. Retro games are kept under the negative of their id.
 */
public final class Rarity {
    private Rarity() { }

    private static final String KEY = "owned_rare";
    public static final int PER_GAME = 12;
    public static final double LIMIT = 40;

    public static final class Own {
        public final int key;          // appid, or the negative of a retro game id
        public final String name, desc;
        public final double pct;
        public final long time;        // unix seconds, 0 = unknown
        public String icon = "";       // the achievement's picture (a web address), when known
        public Own(int key, String name, String desc, double pct, long time) { this.key = key; this.name = name; this.desc = desc; this.pct = pct; this.time = time; }
    }

    private static Map<String, Object> read(Store s) {
        try { return Json.map(Json.parse(s.pref(KEY, "{}"))); } catch (RuntimeException e) { return new LinkedHashMap<>(); }
    }

    /** The same, for reading only (it is shared between calls and must not be changed). */
    private static Map<String, Object> readOnly(Store s) {
        try { return Json.map(Json.parseShared(s.pref(KEY, "{}"))); } catch (RuntimeException e) { return new LinkedHashMap<>(); }
    }

    /** Remembers the rare ones among a game's earned achievements, replacing what was kept for it. */
    public static synchronized void save(Store s, int key, List<Own> earned) {
        List<Own> keep = new ArrayList<>();
        for (Own o : earned) if (o.pct >= 0 && o.pct <= LIMIT) keep.add(o);
        Collections.sort(keep, new Comparator<Own>() { @Override public int compare(Own a, Own b) { return Double.compare(a.pct, b.pct); } });
        while (keep.size() > PER_GAME) keep.remove(keep.size() - 1);
        Map<String, Object> all = read(s);
        if (keep.isEmpty()) all.remove(String.valueOf(key));
        else {
            List<Object> rows = new ArrayList<>();
            for (Own o : keep) {
                List<Object> r = new ArrayList<>();
                r.add(o.name); r.add(o.desc); r.add(Math.round(o.pct * 10)); r.add(o.time);
                rows.add(r);
            }
            all.put(String.valueOf(key), rows);
        }
        s.setPref(KEY, Json.write(all));
    }

    /** Forgets everything kept for a game that left the library. */
    public static synchronized void forget(Store s, int key) {
        Map<String, Object> all = read(s);
        if (all.remove(String.valueOf(key)) != null) s.setPref(KEY, Json.write(all));
    }

    /** The rare achievements kept for one game, rarest first. */
    public static List<Own> forGame(Store s, int key) {
        List<Own> out = new ArrayList<>();
        Object v = readOnly(s).get(String.valueOf(key));
        if (v == null) return out;
        try {
            for (Object x : Json.list(v)) {
                List<Object> r = Json.list(x);
                if (r.size() >= 4) out.add(new Own(key, Json.str(r.get(0), ""), Json.str(r.get(1), ""), Json.lng(r.get(2), 0) / 10.0, Json.lng(r.get(3), 0)));
            }
        } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    /** Every kept rare achievement of every Steam game. */
    public static List<Own> allKept(Store s) {
        List<Own> all = new ArrayList<>();
        for (String k : readOnly(s).keySet()) {
            try { int key = Integer.parseInt(k); if (key > 0) all.addAll(forGame(s, key)); } catch (NumberFormatException e) { /* skip */ }
        }
        return all;
    }

    /** The rarest achievements you own across every game, rarest first. */
    public static List<Own> rarest(Store s, int n) {
        List<Own> all = new ArrayList<>();
        for (String k : readOnly(s).keySet()) {
            try { all.addAll(forGame(s, Integer.parseInt(k))); } catch (NumberFormatException e) { /* skip */ }
        }
        Collections.sort(all, new Comparator<Own>() { @Override public int compare(Own a, Own b) { return Double.compare(a.pct, b.pct); } });
        return all.size() > n ? new ArrayList<>(all.subList(0, n)) : all;
    }

    // ---- reading every game once, so the rarest achievements are from all time and not only from games checked lately ----

    private static final String SCANNED = "rare_scanned";

    private static java.util.Set<Integer> scanned(Store s) {
        java.util.Set<Integer> out = new java.util.HashSet<>();
        try { for (Object o : Json.list(Json.parseShared(s.pref(SCANNED, "[]")))) out.add((int) Json.lng(o, 0)); } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    /** Steam games with earned achievements that have not been read for their rarity yet. */
    public static List<Models.Game> unscanned(Store s) {
        java.util.Set<Integer> done = scanned(s);
        Map<String, Object> have = readOnly(s);
        List<Models.Game> out = new ArrayList<>();
        for (Models.Game g : s.games()) if (g.collected > 0 && g.total > 0 && !done.contains(g.appid) && !have.containsKey(String.valueOf(g.appid))) out.add(g);
        return out;
    }

    public interface Step { boolean next(int done, int total, String game); }      // return false to stop

    /**
     * Reads the rarity of what you earned in every Steam game not read yet (one at a time, gently), and remembers the rare ones.
     * A game is marked read when Steam answered, even if none of it is rare. Stops at a rate limit; the rest is read next time.
     * Returns how many games were read.
     */
    public static int scanAll(SteamClient steam, Store s, Step step) throws SteamException {
        List<Models.Game> todo = unscanned(s);
        if (todo.isEmpty()) return 0;
        String id = steam.resolveId();
        java.util.Set<Integer> done = scanned(s);
        int n = 0;
        try {
            for (Models.Game g : todo) {
                if (!step.next(n, todo.size(), g.name)) break;
                try {
                    Models.AchData d = steam.achievements(id, g.appid);
                    if (d != null) {
                        Map<String, Double> pct = steam.globalPercentages(g.appid);
                        List<Own> own = new ArrayList<>();
                        for (Models.Ach a : d.list) if (a.achieved && pct.get(a.api) != null) own.add(new Own(g.appid, a.name, a.desc, pct.get(a.api), a.unlockTime));
                        save(s, g.appid, own);
                    }
                    done.add(g.appid);
                    n++;
                } catch (SteamException e) {
                    if (e.rateLimited()) break;
                    done.add(g.appid);                      // a game Steam will not answer for (private or no stats) is not asked again every run
                }
                try { Thread.sleep(120); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            }
        } finally {
            List<Object> out = new ArrayList<>();
            for (int a : done) out.add((long) a);
            s.setPref(SCANNED, Json.write(out));
        }
        return n;
    }
}
