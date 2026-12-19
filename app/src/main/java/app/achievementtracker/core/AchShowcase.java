package app.achievementtracker.core;

import app.achievementtracker.core.Models.Ach;
import app.achievementtracker.core.Models.AchData;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Two Profile cards about single achievements: "rare" (your rarest earned ones, picked for you unless you choose) and "ach" (up to six you choose).
 * A pick keeps its own details, so any achievement you earned on Steam can be chosen, not only the ones the app keeps for rarity.
 */
public final class AchShowcase {
    private AchShowcase() { }

    public static final int MAX = 6, MAX_RARE = 3;

    private static String pref(String which) { return which.equals("rare") ? "rare_show" : "ach_show"; }
    public static int max(String which) { return which.equals("rare") ? MAX_RARE : MAX; }

    public static String keyOf(Rarity.Own o) { return o.key + "|" + o.name; }

    private static String pct(double p) { return p < 0 ? "" : (p < 10 ? String.format(java.util.Locale.US, "%.1f%%", p) : Math.round(p) + "%") + " of players"; }

    // ---- storage: each pick is [key, name, description, percent*10, unlock time] ----------------

    /** Reads the saved list for one showcase ("rare" or "pins"), also understanding the older "key|name" format. */
    private static List<Rarity.Own> read(Store s, String which) {
        List<Rarity.Own> out = new ArrayList<>();
        try {
            for (Object x : Json.list(Json.parse(s.pref(pref(which), "[]")))) {
                if (x instanceof String) {                                    // an older version stored only "key|name"
                    Rarity.Own o = fromRef(s, (String) x);
                    if (o != null) out.add(o);
                    continue;
                }
                List<Object> r = Json.list(x);
                if (r.size() >= 5) {
                    Rarity.Own o = new Rarity.Own((int) Json.lng(r.get(0), 0), Json.str(r.get(1), ""), Json.str(r.get(2), ""), Json.lng(r.get(3), -10) / 10.0, Json.lng(r.get(4), 0));
                    if (r.size() >= 6) o.icon = Json.str(r.get(5), "");
                    out.add(o);
                }
            }
        } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    private static Rarity.Own fromRef(Store store, String k) {
        int bar = k.indexOf('|');
        if (bar < 0) return null;
        try {
            int key = Integer.parseInt(k.substring(0, bar));
            String name = k.substring(bar + 1);
            for (Rarity.Own o : Rarity.forGame(store, key)) if (o.name.equals(name)) return o;
        } catch (NumberFormatException e) { /* not a real key */ }
        return null;
    }

    private static void write(Store s, String which, List<Rarity.Own> l) {
        List<Object> rows = new ArrayList<>();
        for (Rarity.Own o : l) {
            List<Object> r = new ArrayList<>();
            r.add((long) o.key); r.add(o.name); r.add(o.desc); r.add(Math.round(o.pct * 10)); r.add(o.time); r.add(o.icon); r.add(o.icon);
            rows.add(r);
        }
        s.setPref(pref(which), Json.write(rows));
    }

    // ---- what the cards show ----------------------------------------------------------------

    /** A showcase tile for one earned achievement; type is "ach" (chosen) or "rare". */
    public static Showcase.Item item(Store store, Rarity.Own o, String type) {
        String game = "", image = "";
        if (o.key > 0) {
            Game g = store.game(o.key);
            if (g != null) game = g.name;
            image = SteamClient.bannerUrl(o.key);
        } else {
            RetroGame g = store.retroGame(-o.key);
            if (g != null) {
                game = g.title;
                if (!g.banner.isEmpty()) image = RaClient.mediaUrl(g.banner); else if (!g.icon.isEmpty()) image = RaClient.mediaUrl(g.icon);
            }
        }
        String p = pct(o.pct);
        String sub = p.isEmpty() ? game : p + (game.isEmpty() ? "" : "  ·  " + game);
        Showcase.Item it = new Showcase.Item(type, keyOf(o), o.name, sub, type.equals("rare") ? "#e67e22" : "#c678dd");
        it.image = image;
        it.icon = o.icon.isEmpty() ? cachedIcon(store, o) : o.icon;
        it.desc = o.desc;
        return it;
    }

    // ---- achievement pictures the app has already looked up (so the automatic rare card can show them too) ----

    private static final String ICONS = "ach_icons";

    private static String cachedIcon(Store s, Rarity.Own o) {
        try { return Json.str(Json.map(Json.parseShared(s.pref(ICONS, "{}"))).get(o.key + "|" + o.name), ""); } catch (RuntimeException e) { return ""; }
    }

    /** Looks up the pictures for these achievements' games and remembers them. Returns true when something new was learned. Asks Steam, so call it off the screen thread. */
    /** Names compared without caring about case, spacing, punctuation or curly quotes, since Steam spells them slightly differently in different lists. */
    private static String norm(String n) {
        return n == null ? "" : n.replace('\u2019', '\'').replace('\u2018', '\'').toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "");
    }

    /** Looks up the icons of showcased achievements that have none yet (one request per game) and saves them; returns true when it learned something new. */
    public static boolean fetchIcons(SteamClient steam, Store s, List<Rarity.Own> want) {
        java.util.Set<Integer> games = new java.util.LinkedHashSet<>();
        for (Rarity.Own o : want) if (o.key > 0 && o.icon.isEmpty() && cachedIcon(s, o).isEmpty()) games.add(o.key);
        boolean learned = false;
        Map<String, Object> cache;
        try { cache = Json.map(Json.parse(s.pref(ICONS, "{}"))); } catch (RuntimeException e) { cache = new java.util.LinkedHashMap<>(); }
        cache = new java.util.LinkedHashMap<>(cache);
        for (int appid : games) {
            try {
                Map<String, String> ic = new java.util.HashMap<>();
                for (Map.Entry<String, String> e : steam.achievementIcons(appid).entrySet()) ic.put(norm(e.getKey()), e.getValue());
                boolean missing = false;
                for (Rarity.Own o : want) if (o.key == appid && !ic.containsKey(norm(o.name))) missing = true;
                if (missing) for (Map.Entry<String, String> e : steam.communityIcons(steam.resolveId(), appid).entrySet()) if (!ic.containsKey(norm(e.getKey()))) ic.put(norm(e.getKey()), e.getValue());      // pictures the schema leaves out
                missing = false;
                for (Rarity.Own o : want) if (o.key == appid && !ic.containsKey(norm(o.name))) missing = true;
                if (missing) for (Map.Entry<String, String> e : steam.globalIcons(appid).entrySet()) if (!ic.containsKey(norm(e.getKey()))) ic.put(norm(e.getKey()), e.getValue());      // the game's public page
                for (Rarity.Own o : want) if (o.key == appid && ic.containsKey(norm(o.name))) { cache.put(o.key + "|" + o.name, ic.get(norm(o.name))); learned = true; }
            } catch (SteamException e) { if (e.rateLimited()) break; }
        }
        if (learned) s.setPref(ICONS, Json.write(cache));
        return learned;
    }

    /**
     * Looks up the pictures of every achievement the cards could show and does not have one for yet: all the rare ones kept for every game,
     * and anything you picked. One game at a time; stops at a rate limit (the rest is done next time). Returns how many games were asked.
     */
    public static int fillAllIcons(SteamClient steam, Store s, Rarity.Step step) {
        List<Rarity.Own> want = new ArrayList<>();
        want.addAll(read(s, "ach")); want.addAll(read(s, "rare")); want.addAll(Rarity.allKept(s));
        Map<Integer, List<Rarity.Own>> byGame = new java.util.LinkedHashMap<>();
        for (Rarity.Own o : want) if (o.key > 0 && o.icon.isEmpty() && cachedIcon(s, o).isEmpty()) {
            List<Rarity.Own> l = byGame.get(o.key);
            if (l == null) { l = new ArrayList<>(); byGame.put(o.key, l); }
            l.add(o);
        }
        int n = 0;
        for (Map.Entry<Integer, List<Rarity.Own>> e : byGame.entrySet()) {
            if (!step.next(n, byGame.size(), "")) break;
            fetchIcons(steam, s, e.getValue());
            n++;
            try { Thread.sleep(120); } catch (InterruptedException x) { Thread.currentThread().interrupt(); break; }
        }
        return n;
    }

    private static List<Showcase.Item> items(Store store, String which) {
        List<Showcase.Item> out = new ArrayList<>();
        for (Rarity.Own o : read(store, which)) out.add(item(store, o, which));
        return out;
    }

    /** The rare card: the ones you chose, otherwise your rarest earned achievements, rarest first. */
    public static List<Showcase.Item> rarest(Store store, int n) {
        List<Showcase.Item> picked = items(store, "rare");
        if (!picked.isEmpty()) return picked.size() > n ? new ArrayList<>(picked.subList(0, n)) : picked;
        List<Showcase.Item> out = new ArrayList<>();
        for (Rarity.Own o : Rarity.rarest(store, n)) out.add(item(store, o, "rare"));
        return out;
    }

    /** True when the rare card shows your own choice instead of picking for you. */
    public static boolean customRare(Store store) { return !read(store, "rare").isEmpty(); }

    /** The achievements you chose for the achievement showcase. */
    public static List<Showcase.Item> chosen(Store store) { return items(store, "ach"); }

    /** What is chosen for the card (not the automatic rare list). */
    public static List<Showcase.Item> picks(Store store, String which) { return items(store, which); }

    public static boolean has(Store s, String which, String key) {
        for (Rarity.Own o : read(s, which)) if (keyOf(o).equals(key)) return true;
        return false;
    }

    /** Adds one; false when it is already there or the card is full. */
    public static boolean add(Store s, String which, Rarity.Own o) {
        List<Rarity.Own> l = read(s, which);
        for (Rarity.Own x : l) if (keyOf(x).equals(keyOf(o))) return false;
        if (l.size() >= max(which)) return false;
        l.add(o);
        write(s, which, l);
        return true;
    }

    public static void remove(Store s, String which, String key) {
        List<Rarity.Own> l = read(s, which);
        for (int i = 0; i < l.size(); i++) if (keyOf(l.get(i)).equals(key)) { l.remove(i); break; }
        write(s, which, l);
    }

    public static void move(Store s, String which, String key, int by) {
        List<Rarity.Own> l = read(s, which);
        int i = -1;
        for (int k = 0; k < l.size(); k++) if (keyOf(l.get(k)).equals(key)) i = k;
        int j = i + by;
        if (i < 0 || j < 0 || j >= l.size()) return;
        Rarity.Own t = l.get(i); l.set(i, l.get(j)); l.set(j, t);
        write(s, which, l);
    }

    public static void clear(Store s, String which) { write(s, which, new ArrayList<Rarity.Own>()); }

    public static int count(Store s, String which) { return read(s, which).size(); }

    /** The rare ones the app already keeps (no waiting), rarest first. */
    public static List<Rarity.Own> kept(Store store) { return Rarity.rarest(store, 1000); }

    /** Every achievement you earned in one Steam game, rarest first (those with an unknown rate last). Asks Steam, so call it off the screen thread. */
    public static List<Rarity.Own> earnedOf(SteamClient steam, String steamId, int appid) throws SteamException {
        AchData d = steam.achievements(steam.resolveId(), appid);       // the ID can be typed as a profile name, so it is resolved first, as everywhere else
        List<Rarity.Own> out = new ArrayList<>();
        if (d == null) return out;
        Map<String, Double> pct = new java.util.HashMap<>();
        try { pct = steam.globalPercentages(appid); } catch (SteamException e) { if (e.rateLimited()) throw e; }
        Map<String, String> icons = new java.util.HashMap<>();
        try { icons = steam.achievementIcons(appid); } catch (SteamException e) { if (e.rateLimited()) throw e; }
        boolean gaps = false;
        for (Ach a : d.list) if (a.achieved && !icons.containsKey(a.api)) gaps = true;
        Map<String, String> more = gaps ? steam.communityIcons(steam.resolveId(), appid) : new java.util.HashMap<String, String>();    // some games leave pictures out of the schema
        for (Ach a : d.list) if (a.achieved) {
            Double p = pct.get(a.api);
            Rarity.Own o = new Rarity.Own(appid, a.name, a.desc, p == null ? -1 : p, a.unlockTime);
            String ic = icons.get(a.api);
            if (ic == null) ic = more.containsKey(a.api) ? more.get(a.api) : more.get(a.name);
            o.icon = ic == null ? "" : ic;
            out.add(o);
        }
        java.util.Collections.sort(out, new java.util.Comparator<Rarity.Own>() {
            @Override public int compare(Rarity.Own a, Rarity.Own b) {
                double x = a.pct < 0 ? 1000 : a.pct, y = b.pct < 0 ? 1000 : b.pct;
                return Double.compare(x, y);
            }
        });
        return out;
    }
}
