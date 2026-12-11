package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Pinned games, tags, goals and the weekly / yearly recaps. Everything is kept in preferences, so it is saved with the rest. */
public final class Extras {
    private Extras() { }

    // ---- pins -----------------------------------------------------------------------------------

    public static Set<Integer> pins(Store s) {
        Set<Integer> out = new LinkedHashSet<>();
        try { for (Object o : Json.list(Json.parse(s.pref("pins", "[]")))) out.add((int) Json.lng(o, 0)); } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    /** Pins or unpins; returns true when it is pinned now. */
    public static boolean togglePin(Store s, int appid) {
        Set<Integer> p = pins(s);
        boolean now = !p.remove(appid);
        if (now) p.add(appid);
        List<Object> raw = new ArrayList<>();
        for (int x : p) raw.add((long) x);
        s.setPref("pins", Json.write(raw));
        return now;
    }

    // ---- tags -----------------------------------------------------------------------------------

    /** Lower-case, no '#', no commas. */
    public static String cleanTag(String t) { return t == null ? "" : t.replace("#", "").replace(",", " ").trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "-"); }

    public static List<String> tags(Store s, int appid) {
        List<String> out = new ArrayList<>();
        String v = s.pref("tags:" + appid, "");
        for (String t : v.split(",")) { t = cleanTag(t); if (!t.isEmpty() && !out.contains(t)) out.add(t); }
        return out;
    }

    /** Saves a comma-separated list of tags for one game. */
    public static void setTags(Store s, int appid, String text) {
        List<String> out = new ArrayList<>();
        for (String t : (text == null ? "" : text).split(",")) { t = cleanTag(t); if (!t.isEmpty() && !out.contains(t)) out.add(t); }
        StringBuilder sb = new StringBuilder();
        for (String t : out) { if (sb.length() > 0) sb.append(','); sb.append(t); }
        s.setPref("tags:" + appid, sb.toString());
    }

    /** Every tag in use with how many games carry it, in name order. */
    public static Map<String, Integer> allTags(Store s) {
        Map<String, Integer> out = new TreeMap<>();
        for (Game g : s.games()) for (String t : tags(s, g.appid)) out.put(t, out.containsKey(t) ? out.get(t) + 1 : 1);
        for (Models.BuyItem b : s.buy()) if (!s.games().contains(s.game(b.appid))) for (String t : tags(s, b.appid)) out.put(t, out.containsKey(t) ? out.get(t) + 1 : 1);
        return out;
    }

    public static Set<Integer> withTag(Store s, String tag) {
        String t = cleanTag(tag);
        Set<Integer> out = new LinkedHashSet<>();
        for (Game g : s.games()) if (tags(s, g.appid).contains(t)) out.add(g.appid);
        for (Models.BuyItem b : s.buy()) if (tags(s, b.appid).contains(t)) out.add(b.appid);
        return out;
    }

    // ---- goals ----------------------------------------------------------------------------------

    public static final String[][] GOAL_TYPES = {
        {"ach", "Total achievements"}, {"done", "Games finished"}, {"hours", "Hours played"}, {"week", "Achievements in a week"},
        {"month", "Achievements in the last 30 days"}, {"games", "Steam games owned"}, {"avg", "Average completion (%)"}, {"level", "Reach a level"},
        {"streak", "Challenge streak (days)"}, {"ra", "Retro achievements"}, {"pts", "Retro points"}, {"ramaster", "Retro games mastered"}};

    /** What a goal for one game can count. */
    public static final String[][] GAME_TYPES = {{"ach", "Achievements"}, {"hours", "Hours played"}, {"pct", "Completion (%)"}};

    public static final class Goal {
        public final String type;
        public final long target;
        public final int appid;                  // 0 = all games, otherwise the one Steam game the goal is about
        public final String name;                // a "pin" goal: the one achievement to earn (appid is then the Steam appid, or minus the Retro game id)
        public Goal(String type, long target) { this(type, target, 0); }
        public Goal(String type, long target, int appid) { this(type, target, appid, ""); }
        public Goal(String type, long target, int appid, String name) { this.type = type; this.target = target; this.appid = appid; this.name = name == null ? "" : name; }
        public boolean isPin() { return type.equals("pin"); }
        public String title() {
            if (isPin()) return name; for (String[] t : GOAL_TYPES) if (t[0].equals(type)) return t[1]; return type; }
    }

    /** The goal's heading; a goal for one game names the game. */
    public static String title(Store s, Goal g) {
        if (g.isPin()) {
            String game = "";
            if (g.appid > 0) { Game x = s.game(g.appid); if (x != null) game = x.name; } else { Models.RetroGame x = s.retroGame(-g.appid); if (x != null) game = x.title; }
            return "Earn \u201c" + g.name + "\u201d" + (game.isEmpty() ? "" : " in " + game);
        }
        if (g.appid == 0) return g.title();
        String name = "game " + g.appid;
        Game found = null;
        for (Game x : s.games()) if (x.appid == g.appid) found = x;
        if (found != null) name = found.name;
        return (g.type.equals("hours") ? "Hours in " : g.type.equals("pct") ? "Completion of " : "Achievements in ") + name;
    }

    public static List<Goal> goals(Store s) {
        List<Goal> out = new ArrayList<>();
        try {
            for (Object o : Json.list(Json.parse(s.pref("goals", "[]")))) {
                List<Object> p = Json.list(o);
                if (p.size() >= 2 && Json.lng(p.get(1), 0) > 0) out.add(new Goal(Json.str(p.get(0), ""), Json.lng(p.get(1), 0), p.size() > 2 ? (int) Json.lng(p.get(2), 0) : 0, p.size() > 3 ? Json.str(p.get(3), "") : ""));
            }
        } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    public static void saveGoals(Store s, List<Goal> goals) {
        List<Object> raw = new ArrayList<>();
        for (Goal g : goals) { List<Object> p = new ArrayList<>(); p.add(g.type); p.add(g.target); if (g.appid != 0 || !g.name.isEmpty()) p.add((long) g.appid); if (!g.name.isEmpty()) p.add(g.name); raw.add(p); }
        s.setPref("goals", Json.write(raw));
    }

    /** How far along a goal is right now. */
    public static long progress(Store s, Goal g, long nowMs, long tzMs) {
        if (g.isPin()) {                                     // earned once it is no longer on the missing list
            List<Models.Missing> ms = s.missing(g.appid);
            for (Models.Missing m : ms) if (m.name.equals(g.name)) return 0;
            if (!ms.isEmpty()) return 1;
            Game x = g.appid > 0 ? s.game(g.appid) : null;
            return x != null && x.total > 0 && x.collected >= x.total ? 1 : 0;
        }
        if (g.appid != 0) {
            for (Game x : s.games()) if (x.appid == g.appid) return g.type.equals("hours") ? Math.round(x.hours) : g.type.equals("pct") ? (x.total > 0 ? Math.round(100.0 * x.collected / x.total) : 0) : x.collected;
            return 0;
        }
        Stats.Result r = Stats.compute(s, nowMs, tzMs);
        if (g.type.equals("ach")) return r.steamCollected + r.raCollected;
        if (g.type.equals("done")) return r.steamDone + r.raDone;
        if (g.type.equals("hours")) return Math.round(r.hours);
        if (g.type.equals("month")) return r.last30;
        if (g.type.equals("games")) return r.steamGames;
        if (g.type.equals("avg")) return Math.round(r.avgCompletion);
        if (g.type.equals("level")) return Xp.levelFor(Xp.base(s) + Xp.bonus(s));
        if (g.type.equals("streak")) { try { return Long.parseLong(s.pref("ch_streak", "0")); } catch (NumberFormatException e) { return 0; } }
        if (g.type.equals("ra")) return r.raCollected;
        if (g.type.equals("pts")) return r.raPoints;
        if (g.type.equals("ramaster")) return r.raMastered;
        if (g.type.equals("week")) {
            Long d = History.weekDelta(History.list(s), History.epochDay(nowMs, tzMs), r.steamCollected);
            return d == null ? 0 : Math.max(0, d);
        }
        return 0;
    }

    // ---- recaps ---------------------------------------------------------------------------------

    public static final class Recap {
        public String title = "";
        public Long gained;                       // achievements gained, null when there is no older saved total
        public int gamesUnlocked, gamesPlayed, gamesFinished;
        public final List<Game> top = new ArrayList<>();      // most recently unlocked in the period
        public final List<Game> mostHours = new ArrayList<>();
        public double hours;
    }

    /** Builds a recap (achievements, games, hours) of the days since fromDay. */
    private static Recap recap(Store s, String title, long fromDay, long nowMs, long tzMs) {
        Recap r = new Recap();
        r.title = title;
        long today = History.epochDay(nowMs, tzMs);
        long fromSec = (fromDay * 86400L * 1000L - tzMs) / 1000L;
        long cur = 0;
        for (Game g : s.games()) if (g.total > 0) cur += g.collected;
        History.Point base = null;
        for (History.Point p : History.list(s)) if (p.day <= fromDay) base = p;
        r.gained = base == null ? null : Long.valueOf(cur - base.value);
        List<Game> games = new ArrayList<>(s.games());
        for (Game g : games) {
            if (g.lastUnlock >= fromSec && g.total > 0) { r.gamesUnlocked++; r.top.add(g); if (g.done()) r.gamesFinished++; }
            if (g.lastPlayed >= fromSec) { r.gamesPlayed++; }
        }
        java.util.Collections.sort(r.top, (a, b) -> Long.compare(b.lastUnlock, a.lastUnlock));
        while (r.top.size() > 5) r.top.remove(r.top.size() - 1);
        List<Game> byHours = new ArrayList<>(games);
        java.util.Collections.sort(byHours, (a, b) -> Double.compare(b.hours, a.hours));
        for (int i = 0; i < byHours.size() && i < 5; i++) if (byHours.get(i).hours > 0) r.mostHours.add(byHours.get(i));
        for (Game g : games) r.hours += g.hours;
        return r;
    }

    public static Recap week(Store s, long nowMs, long tzMs) { return recap(s, "The last 7 days", History.epochDay(nowMs, tzMs) - 7, nowMs, tzMs); }

    public static Recap year(Store s, long nowMs, long tzMs) {
        long today = History.epochDay(nowMs, tzMs);
        long start = java.time.LocalDate.ofEpochDay(today).withDayOfYear(1).toEpochDay();
        return recap(s, "Your " + java.time.LocalDate.ofEpochDay(today).getYear(), start, nowMs, tzMs);
    }

    /** The locked achievements with the lowest percentage (rarest first). Unknown percentages are skipped. */
    public static List<Insights.QuickWin> rarest(Store s, int limit) {
        List<Insights.QuickWin> all = Insights.quickWins(s, Integer.MAX_VALUE);
        List<Insights.QuickWin> out = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0 && out.size() < limit; i--) if (all.get(i).ach.pct > 0) out.add(all.get(i));
        return out;
    }

    /** Locked achievements that under 3% of players have (never 0.0%), in a steady mixed order so a card can cycle through them. */
    public static List<Insights.QuickWin> chasePool(Store s, double belowPct) {
        List<Insights.QuickWin> out = new ArrayList<>();
        for (Insights.QuickWin w : Insights.quickWins(s, Integer.MAX_VALUE)) if (w.ach.pct > 0 && w.ach.pct < belowPct && !Sets.archived(s, w.game.appid).contains(w.ach.name)) out.add(w);
        out.sort(java.util.Comparator.comparingInt((Insights.QuickWin w) -> (w.game.appid * 31 + w.ach.name.hashCode()) * 7919 % 10007).thenComparing(w -> w.ach.name));
        return out;
    }
}
