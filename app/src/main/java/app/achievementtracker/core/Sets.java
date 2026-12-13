package app.achievementtracker.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Steam achievement sets: a game's achievements grouped by the developer (a base-game set, one set for each DLC, and so on),
 * with archived achievements that nobody can earn any more. Steam's Web API does not list sets, so they are read from the
 * public achievements page of each game (steamcommunity.com/achievements/APPID), which carries the groups in the page data.
 * That page is not a documented interface and may change: when it cannot be read, the game simply shows no sets.
 */
public final class Sets {
    private Sets() { }

    /** One set of a game. */
    public static final class AchSet {
        public int id;
        public String name = "";
        public int dlcAppId;                 // 0 for the base game
        public boolean archived;
        public final List<String> names = new ArrayList<>();         // achievement names in the set
        public final Set<String> archivedNames = new HashSet<>();    // the ones in it that can no longer be earned
    }

    /** How far you are in one set. */
    public static final class Progress {
        public String name = "";
        public int dlcAppId, total, collected;
        public boolean archived;
        public final List<String> locked = new ArrayList<>();
        public final List<String> all = new ArrayList<>();            // every achievement in the set, in the developer's order
        public final Set<String> retired = new HashSet<>();           // the ones that can no longer be earned
        public boolean done() { return total > 0 && collected >= total; }
    }

    private static final long REFRESH_SEC = 30 * 86400L;

    private static String key(int appid) { return "sets_" + appid; }

    // ---- reading the page --------------------------------------------------------------------------

    /** The sets found in an achievements page, an empty list for a game that has none, or null when the page held nothing readable. */
    public static List<AchSet> parse(String page) {
        if (page == null || page.isEmpty()) return null;
        String[] variants = {page, page.replace("&quot;", "\"").replace("&amp;", "&"), unescape(page), page.replace("\\\"", "\"")};
        for (String v : variants) {
            int from = 0;
            while (true) {
                int at = v.indexOf("\"groups\"", from);
                if (at < 0) break;
                from = at + 8;
                int i = from;
                while (i < v.length() && (v.charAt(i) == ' ' || v.charAt(i) == ':')) i++;
                if (i >= v.length() || v.charAt(i) != '[') continue;
                int end = balanced(v, i);
                if (end < 0) continue;
                try {
                    List<AchSet> out = fromGroups(Json.list(Json.parse(v.substring(i, end + 1))));
                    if (out != null) return out;
                } catch (RuntimeException e) { /* not the one: keep looking */ }
            }
        }
        return null;
    }

    /**
     * The page data sits inside a quoted string, so every quote is written \" and every backslash \\. Undoing that one character at a time
     * (a plain replace of \" breaks on text that itself holds a quote, which Steam writes as \\\") gives the data as ordinary JSON again.
     */
    static String unescape(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                if (n == '\\' || n == '"' || n == '/') { b.append(n); i++; continue; }
            }
            b.append(c);
        }
        return b.toString();
    }

    /** Index of the bracket that closes the one at `open`, skipping text inside quotes. */
    private static int balanced(String s, int open) {
        int depth = 0;
        boolean str = false;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (str) { if (c == '\\') i++; else if (c == '"') str = false; continue; }
            if (c == '"') str = true;
            else if (c == '[' || c == '{') depth++;
            else if (c == ']' || c == '}') { depth--; if (depth == 0) return i; }
        }
        return -1;
    }

    /** Turns a list of achievement groups into sets; returns null when the list is not the kind of groups it knows. */
    private static List<AchSet> fromGroups(List<Object> groups) {
        List<AchSet> out = new ArrayList<>();
        boolean sawAch = false;
        for (Object o : groups) {
            if (!(o instanceof Map)) return null;                              // some other "groups"
            Map<String, Object> g = Json.map(o);
            if (!g.containsKey("achievements")) {
                if (g.containsKey("id") || g.containsKey("name")) continue;     // a set with nothing listed: skip it, the rest still counts
                return null;
            }
            sawAch = true;
            AchSet s = new AchSet();
            s.id = (int) Json.lng(g.get("id"), 0);
            s.name = Json.str(g.get("name"), "");
            s.dlcAppId = (int) Json.lng(g.get("dlcappid"), 0);
            s.archived = Json.bool(g.get("archived"), false);
            for (Object a : Json.list(g.get("achievements"))) {
                if (!(a instanceof Map)) continue;
                Map<String, Object> m = Json.map(a);
                String n = Json.str(m.get("name"), "");
                if (n.isEmpty()) continue;
                s.names.add(n);
                if (s.archived || Json.bool(m.get("archived"), false)) s.archivedNames.add(n);
            }
            out.add(s);
        }
        if (!sawAch) return null;
        if (out.size() == 1 && out.get(0).name.isEmpty() && out.get(0).dlcAppId == 0) return new ArrayList<>();      // one plain set: the game has no sets
        return out;
    }

    // ---- keeping them ------------------------------------------------------------------------------

    private static void write(Store store, int appid, List<AchSet> sets, long nowSec) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", nowSec);
        List<Object> l = new ArrayList<>();
        for (AchSet s : sets) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("i", s.id); r.put("n", s.name); r.put("d", s.dlcAppId); r.put("x", s.archived ? 1 : 0);
            r.put("a", new ArrayList<Object>(s.names)); r.put("r", new ArrayList<Object>(s.archivedNames));
            l.add(r);
        }
        m.put("g", l);
        store.setPref(key(appid), Json.write(m));
    }

    /** The sets kept for a game (empty when it has none, or has not been read). */
    public static List<AchSet> forGame(Store store, int appid) {
        List<AchSet> out = new ArrayList<>();
        String raw = store.pref(key(appid), "");
        if (raw.isEmpty()) return out;
        try {
            for (Object o : Json.list(Json.map(Json.parseShared(raw)).get("g"))) {
                Map<String, Object> r = Json.map(o);
                AchSet s = new AchSet();
                s.id = (int) Json.lng(r.get("i"), 0); s.name = Json.str(r.get("n"), ""); s.dlcAppId = (int) Json.lng(r.get("d"), 0); s.archived = Json.lng(r.get("x"), 0) == 1;
                for (Object n : Json.list(r.get("a"))) s.names.add(Json.str(n, ""));
                for (Object n : Json.list(r.get("r"))) s.archivedNames.add(Json.str(n, ""));
                out.add(s);
            }
        } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    /** Drops what was kept for a game, so it is read again at the next chance. */
    public static void forget(Store store, int appid) { if (!store.pref(key(appid), "").isEmpty()) store.setPref(key(appid), ""); }

    /** True when a game has more than its plain set of achievements. */
    public static boolean has(Store store, int appid) { return !forGame(store, appid).isEmpty(); }

    /** Names of a game's achievements that can no longer be earned (archived by the developer). */
    public static Set<String> archived(Store store, int appid) {
        Set<String> out = new HashSet<>();
        if (store.pref(key(appid), "").isEmpty()) return out;
        for (AchSet s : forGame(store, appid)) out.addAll(s.archivedNames);
        return out;
    }

    /** Whether the sets of a game should be read now: never read, or read more than a month ago. */
    public static boolean due(Store store, int appid, long nowSec) {
        String raw = store.pref(key(appid), "");
        if (raw.isEmpty()) return true;
        try { return nowSec - Json.lng(Json.map(Json.parseShared(raw)).get("t"), 0) > REFRESH_SEC; } catch (RuntimeException e) { return true; }
    }

    /** What happened when a game's page was read. */
    public enum Outcome { OK, UNREADABLE, FAILED }

    private static final long RETRY_UNREADABLE_SEC = 3 * 86400L;

    /** Reads a game's sets from its public achievements page and keeps them. Returns false when the page could not be fetched at all. */
    public static boolean refresh(Http http, Store store, int appid, long nowSec) { return read(http, store, appid, nowSec) != Outcome.FAILED; }

    /**
     * The same, saying more: FAILED is the network or Steam refusing (counts against the run), UNREADABLE is a page that came back fine
     * but held no sets data we know (tried again after three days, and a sample is kept for the diagnostics), OK is anything understood.
     */
    public static Outcome read(Http http, Store store, int appid, long nowSec) {
        try {
            java.util.Map<String, String> h = new java.util.LinkedHashMap<>();
            h.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36");
            h.put("Accept-Language", "en-US,en;q=0.9");
            h.put("Cookie", "birthtime=631152001; lastagecheckage=1-January-1990; wants_mature_content=1; Steam_Language=english");     // past the age question some games ask
            Http.Response r = http.send("GET", "https://steamcommunity.com/achievements/" + appid + "?l=english", h, null, null);
            if (r.code != 200) { debug(store, appid, r.code, r.body, "http " + r.code); return Outcome.FAILED; }
            List<AchSet> sets = parse(r.body);
            if (sets == null) {
                write(store, appid, new ArrayList<AchSet>(), nowSec - REFRESH_SEC + RETRY_UNREADABLE_SEC);
                debug(store, appid, r.code, r.body, "no sets data found");
                return Outcome.UNREADABLE;
            }
            write(store, appid, sets, nowSec);
            return Outcome.OK;
        } catch (IOException | RuntimeException e) { debug(store, appid, 0, "", e.getClass().getSimpleName() + ": " + e.getMessage()); return Outcome.FAILED; }
    }

    private static final String DEBUG = "sets_debug";

    /** Keeps a short note about the last few pages that could not be used, so what Steam really sends can be looked at. */
    private static synchronized void debug(Store store, int appid, int code, String body, String why) {
        try {
            List<Object> l = store.pref(DEBUG, "").isEmpty() ? new ArrayList<Object>() : Json.list(Json.parse(store.pref(DEBUG, "[]")));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("app", appid); m.put("code", code); m.put("why", why); m.put("len", body == null ? 0 : body.length());
            String b = body == null ? "" : body;
            int at = b.indexOf("group");
            if (at < 0) at = b.indexOf("achievement");
            m.put("sample", b.isEmpty() ? "" : b.substring(Math.max(0, at - 150 < 0 ? 0 : at - 150), Math.min(b.length(), Math.max(0, at - 150 < 0 ? 0 : at - 150) + 700)));
            l.add(m);
            while (l.size() > 8) l.remove(0);
            store.setPref(DEBUG, Json.write(l));
        } catch (RuntimeException e) { /* diagnostics only */ }
    }

    /** The saved notes about pages that could not be used, as text to copy. */
    public static String diagnostics(Store store) {
        String raw = store.pref(DEBUG, "");
        if (raw.isEmpty()) return "No problems recorded.";
        StringBuilder sb = new StringBuilder();
        try {
            for (Object o : Json.list(Json.parse(raw))) {
                Map<String, Object> m = Json.map(o);
                sb.append("App ").append(Json.lng(m.get("app"), 0)).append(": ").append(Json.str(m.get("why"), "")).append(" (code ").append(Json.lng(m.get("code"), 0)).append(", ").append(Json.lng(m.get("len"), 0)).append(" characters)\n")
                  .append(Json.str(m.get("sample"), "")).append("\n\n");
            }
        } catch (RuntimeException e) { return "The notes could not be read."; }
        return sb.toString();
    }

    /** Your progress in each set of a game: achievements still locked are the ones in the game's missing list. Archived ones do not count against you. */
    public static List<Progress> progress(Store store, int appid) {
        Set<String> locked = new HashSet<>();
        for (Models.Missing m : store.missing(appid)) locked.add(m.name);
        List<Progress> out = new ArrayList<>();
        for (AchSet s : forGame(store, appid)) {
            Progress p = new Progress();
            p.name = s.name.isEmpty() ? "Base game" : s.name;
            p.dlcAppId = s.dlcAppId;
            p.archived = s.archived;
            p.all.addAll(s.names);
            p.retired.addAll(s.archivedNames);
            for (String n : s.names) {
                boolean gone = s.archivedNames.contains(n);
                boolean open = locked.contains(n);
                if (gone && open) continue;                         // can't be earned any more: not part of the total
                p.total++;
                if (open) p.locked.add(n); else p.collected++;
            }
            out.add(p);
        }
        return out;
    }
}
