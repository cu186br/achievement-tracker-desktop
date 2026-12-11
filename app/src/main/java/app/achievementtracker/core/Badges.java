package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Badges: a set that comes with the program, plus your own, each earned when a number reaches its goal. */
public final class Badges {
    private Badges() { }

    public static final int XP_BUILTIN = 50, XP_CUSTOM = 25;

    public static final class Badge {
        public String id, name, icon, color, metric, desc = "";
        public long at;
        public boolean custom, earned;
        public long value;
        public double frac() { return at <= 0 ? 1 : Math.min(1.0, (double) value / at); }
    }

    private static Badge b(String id, String name, String icon, String color, String metric, long at, String desc) {
        Badge x = new Badge();
        x.id = id; x.name = name; x.icon = icon; x.color = color; x.metric = metric; x.at = at; x.desc = desc;
        return x;
    }

    private static final String[] TONES = {"#4cc9b0", "#7aa2ff", "#c792ea", "#f2b84b", "#f78fb3", "#ff8a65", "#ff7a90", "#f1c40f"};

    private static String short_(long v) {
        if (v >= 1000 && v % 1000 == 0) return (v / 1000) + "K";
        if (v >= 1000 && v % 500 == 0) return (v / 1000) + "." + ((v % 1000) / 100) + "K";
        return String.valueOf(v);
    }

    private static String full(long v) { return String.format(java.util.Locale.US, "%,d", v); }

    /** One badge for each goal on a ladder; the ladders are the same ones the Google Sheet and the Overview use. */
    private static void ladder(List<Badge> l, String prefix, String metric, long[] goals, String[] names, String suffix, String verb) {
        for (int i = 0; i < goals.length; i++) {
            long g = goals[i];
            l.add(b(prefix + g, names[Math.min(i, names.length - 1)], short_(g) + suffix, TONES[i % TONES.length], metric, g, verb.replace("{n}", full(g))));
        }
    }

    /** The built-in badge list: a first badge plus ladders of badges for achievements, finished games, hours, mastered sets and so on. */
    private static List<Badge> builtins() {
        List<Badge> l = new ArrayList<>();
        l.add(b("first10", "Getting Started", "10", "#4cc9b0", "ach", 10, "Unlock 10 achievements"));
        ladder(l, "ach", "ach", Milestones.ACHIEVEMENTS, new String[]{"Hundred Club", "Quarter Thousand", "Five Hundred", "Thousand Strong", "Two and a Half Thousand", "Grind Legend", "Ten Thousand", "Achievement Machine"}, "", "Unlock {n} achievements");
        ladder(l, "done", "done", Milestones.COMPLETED, new String[]{"Finisher", "High Five", "Completionist", "Quarter Century", "Platinum Collector", "Centurion", "Hall of Fame", "Perfect Library"}, "", "Finish {n} games");
        ladder(l, "hours", "hours", Milestones.HOURS, new String[]{"Time Well Spent", "Committed", "Dedicated", "No Days Off", "Second Job", "Ten Thousand Hours"}, "h", "Play for {n} hours");
        ladder(l, "mast", "ra_mastered", Milestones.MASTERED, new String[]{"Master of One", "Retro Specialist", "Retro Master", "Retro Champion", "Retro Hall of Fame", "Retro Legend"}, "", "Master {n} RetroAchievements games");
        ladder(l, "pts", "ra_points", Milestones.POINTS, new String[]{"Point Collector", "Point Hoarder", "Point Tycoon", "Point Baron", "Point Mogul", "Point Legend"}, "", "Earn {n} RetroAchievements points");
        ladder(l, "games", "games", new long[]{10, 50, 100, 250, 500, 1000}, new String[]{"Collector", "Growing Library", "Big Library", "Huge Library", "Steam Hoarder", "Digital Dragon"}, "", "Own {n} Steam games");
        ladder(l, "lvl", "level", new long[]{5, 10, 15, 20, 25, 30, 40, 50, 75, 100}, new String[]{"Level 5", "Level 10", "Level 15", "Level 20", "Level 25", "Level 30", "Level 40", "Halfway There", "Level 75", "Maxed Out"}, "", "Reach level {n}");
        l.add(b("pres1", "Prestige", "\u2605", "#f1c40f", "prestige", 1, "Prestige for the first time"));
        l.add(b("pres3", "Triple Prestige", "\u26053", "#f2b84b", "prestige", 3, "Prestige 3 times"));
        l.add(b("pres5", "Five Star", "\u26055", "#78dcd7", "prestige", 5, "Prestige 5 times"));
        l.add(b("pres10", "Mythic Climber", "\u260510", "#d282ff", "prestige", 10, "Prestige 10 times"));
        ladder(l, "streak", "streak", new long[]{3, 7, 14, 30, 60, 100, 365}, new String[]{"On a Roll", "Week Warrior", "Fortnight", "Unstoppable", "Two Months Strong", "Hundred Days", "A Full Year"}, "d", "Finish a daily challenge {n} days in a row");
        ladder(l, "rare5", "rare5", new long[]{10, 50, 100}, new String[]{"Rare Hunter", "Rare Collector", "Rarity Legend"}, "", "Unlock {n} achievements that under 5% of players have");
        ladder(l, "ultra", "ultra", new long[]{1, 5, 10}, new String[]{"Ultra Rare", "Needle in a Haystack", "One in a Million"}, "", "Unlock {n} achievements that under 1% of players have");
        ladder(l, "night", "night", new long[]{1, 10, 50}, new String[]{"Night Owl", "Nocturnal", "Insomniac"}, "", "Unlock {n} achievements between midnight and 4am");
        ladder(l, "early", "early", new long[]{1, 10, 50}, new String[]{"Early Bird", "Dawn Patrol", "Sunrise Hunter"}, "", "Unlock {n} achievements between 4am and 7am");
        ladder(l, "marathon", "marathon", new long[]{20, 50}, new String[]{"Marathon", "Ultra Marathon"}, "", "Unlock {n} achievements in one day");
        ladder(l, "comeback", "comeback", new long[]{1, 5, 10}, new String[]{"Comeback", "Second Wind", "Never Forgotten"}, "", "Finish {n} games you had not touched for a year");
        ladder(l, "buster", "buster", new long[]{10, 25}, new String[]{"Backlog Buster", "Backlog Slayer"}, "", "Finish {n} games that were unplayed when you added them");
        ladder(l, "sets", "sets_done", new long[]{5, 25}, new String[]{"Set Collector", "Set Master"}, "", "Complete {n} achievement sets");
        ladder(l, "consoles", "consoles", new long[]{5, 10}, new String[]{"Console Hopper", "Every System"}, "", "Master games on {n} different consoles");
        ladder(l, "friends", "friends", new long[]{1, 5, 10}, new String[]{"Player Two", "Squad", "Whole Lobby"}, "", "Have {n} friends in the app");
        ladder(l, "chdone", "chdone", new long[]{50, 250}, new String[]{"Challenger", "Challenge Veteran"}, "", "Finish {n} daily challenges");
        return l;
    }

    // ---- your own badges ------------------------------------------------------------------------

    public static List<Badge> custom(Store store) {
        List<Badge> out = new ArrayList<>();
        try {
            for (Object o : Json.list(Json.parse(store.pref("badges_custom", "[]")))) {
                Map<String, Object> m = Json.map(o);
                Badge x = b(Json.str(m.get("id"), ""), Json.str(m.get("name"), ""), Json.str(m.get("icon"), ""), Json.str(m.get("color"), "#4cc9b0"),
                    Json.str(m.get("metric"), "ach"), Json.lng(m.get("at"), 1), Json.str(m.get("desc"), ""));
                x.custom = true;
                out.add(x);
            }
        } catch (IllegalArgumentException e) { out.clear(); }
        return out;
    }

    private static void writeCustom(Store store, List<Badge> list) {
        List<Object> raw = new ArrayList<>();
        for (Badge x : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", x.id); m.put("name", x.name); m.put("icon", x.icon); m.put("color", x.color); m.put("metric", x.metric); m.put("at", x.at); m.put("desc", x.desc);
            raw.add(m);
        }
        store.setPref("badges_custom", Json.write(raw));
    }

    /** Cleans a badge's fields: a name, a 1 to 3 character icon, a valid colour, a known number to measure and a goal of at least 1. */
    public static Badge clean(Badge x) {
        x.name = x.name == null ? "" : x.name.trim();
        if (x.name.length() > 30) x.name = x.name.substring(0, 30);
        x.icon = x.icon == null ? "" : x.icon.trim();
        if (x.icon.isEmpty() && !x.name.isEmpty()) x.icon = x.name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        if (x.icon.length() > 3) x.icon = x.icon.substring(0, 3);
        if (!ThemeMath.isHex(x.color)) x.color = "#4cc9b0";
        boolean known = false;
        for (String[] l : Metrics.LABELS) if (l[0].equals(x.metric)) known = true;
        if (!known) x.metric = "ach";
        if (x.at < 1) x.at = 1;
        if (x.desc == null) x.desc = "";
        if (x.desc.length() > 80) x.desc = x.desc.substring(0, 80);
        x.custom = true;
        return x;
    }

    /** Saves a badge of your own (new when the id is empty or unknown). Returns it, or null when it has no name. */
    public static Badge saveCustom(Store store, Badge x) {
        clean(x);
        if (x.name.isEmpty()) return null;
        List<Badge> list = custom(store);
        if (x.id == null || x.id.isEmpty()) x.id = "c" + System.currentTimeMillis();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(x.id)) { list.set(i, x); replaced = true; }
        if (!replaced) list.add(x);
        writeCustom(store, list);
        return x;
    }

    public static void deleteCustom(Store store, String id) {
        List<Badge> list = custom(store);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id.equals(id)) list.remove(i);
        writeCustom(store, list);
    }

    // ---- earning --------------------------------------------------------------------------------

    /** Every badge, built in and yours, with how far you are. */
    public static List<Badge> all(Store store, long nowMs, long tzMs) {
        Map<String, Long> m = Metrics.compute(store, nowMs, tzMs);
        List<Badge> out = new ArrayList<>(builtins());
        out.addAll(custom(store));
        for (Badge x : out) {
            Long v = m.get(x.metric);
            x.value = v == null ? 0 : v;
            x.earned = x.value >= x.at;
        }
        return out;
    }

    /**
     * Badges earned since the last call. Each pays a one-time XP reward. The first call only notes what you
     * already have, so nothing is paid out for things earned before this feature existed.
     */
    public static List<Badge> newlyEarned(Store store, long nowMs, long tzMs) {
        List<Badge> all = all(store, nowMs, tzMs);
        boolean first = store.pref("badges_seen", "").isEmpty();
        boolean moved = !first && !"2".equals(store.pref("badges_ladder", ""));      // the goals now follow the sheet's ladders: note what you already have without announcing it
        store.setPref("badges_ladder", "2");
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        if (!first) {
            try { for (Object o : Json.list(Json.parse(store.pref("badges_seen", "[]")))) seen.add(Json.str(o, "")); } catch (IllegalArgumentException e) { /* start again */ }
        }
        List<Badge> fresh = new ArrayList<>();
        for (Badge x : all) {
            if (!x.earned) continue;
            if (seen.add(x.id) && !first && !moved) { fresh.add(x); Xp.addBonus(store, x.custom ? XP_CUSTOM : XP_BUILTIN); }
        }
        store.setPref("badges_seen", Json.write(new ArrayList<Object>(seen)));
        return fresh;
    }
}
