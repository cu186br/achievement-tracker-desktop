package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Daily, weekly and monthly challenges. The set for each period is chosen from the date (so it is the same on every
 * device), each challenge has an XP reward that is added once when you finish it, and each category lets you skip
 * one challenge per period. Progress counts what the updates see you do in that period, so importing a big library
 * never completes anything by itself. Only daily challenges count towards the streak.
 */
public final class Challenges {
    private Challenges() { }

    public static final String DAY = "d", WEEK = "w", MONTH = "m";

    public static final class Challenge {
        public String id, kind, title, period = DAY;
        /** For "pick" challenges: the achievement to unlock (in game gameId). */
        public String ach = "";
        /** Target: a count, or for "play" challenges the minutes to play. */
        public int target, progress, xp, gameId;
        public boolean done;

        /** "2 / 5", or "1.5 / 3 h" for play challenges. */
        public String progressText() {
            if (!kind.equals("play")) return progress + " / " + target;
            return hoursText(progress) + " / " + hoursText(target) + " h";
        }
        private static String hoursText(int minutes) {
            double h = minutes / 60.0;
            return h == Math.floor(h) ? String.valueOf((int) h) : String.format(java.util.Locale.US, "%.1f", h);
        }
    }

    public static final class State {
        /** Today's challenges. */
        public final List<Challenge> list = new ArrayList<>();
        public final List<Challenge> weekly = new ArrayList<>();
        public final List<Challenge> monthly = new ArrayList<>();
        /** Everything finished by this call (all periods). Only filled by today(). */
        public final List<Challenge> newlyDone = new ArrayList<>();
        public int streak;
        public long day;
        public boolean canSkipDay, canSkipWeek, canSkipMonth;
        public int daysLeftWeek, daysLeftMonth;
        /** True when every challenge in the category is finished (the bonus is then due or already paid). */
        public boolean allDoneDay, allDoneWeek, allDoneMonth;

        public boolean allDone(String period) { return period.equals(WEEK) ? allDoneWeek : period.equals(MONTH) ? allDoneMonth : allDoneDay; }

        public List<Challenge> of(String period) { return period.equals(WEEK) ? weekly : period.equals(MONTH) ? monthly : list; }
        public boolean canSkip(String period) { return period.equals(WEEK) ? canSkipWeek : period.equals(MONTH) ? canSkipMonth : canSkipDay; }
    }

    /** Extra XP for finishing every challenge in a category. */
    public static int bonusXp(String period) { return period.equals(WEEK) ? 300 : period.equals(MONTH) ? 800 : 100; }

    private static String bonusKey(String p) { return "ch_bonus" + (p.equals(DAY) ? "" : "_" + p); }

    private static long dayOf(long nowMs, long tzMs) { return Math.floorDiv(nowMs + tzMs, 86400000L); }

    /** The number that identifies the current day, week (Monday to Sunday) or month. */
    private static long keyOf(String period, long day) {
        if (period.equals(DAY)) return day;
        if (period.equals(WEEK)) return Math.floorDiv(day + 3, 7);
        java.time.LocalDate d = java.time.LocalDate.ofEpochDay(day);
        return d.getYear() * 12L + d.getMonthValue() - 1;
    }

    private static int daysLeft(String period, long day) {
        if (period.equals(WEEK)) return (int) (7 - Math.floorMod(day + 3, 7L));
        java.time.LocalDate d = java.time.LocalDate.ofEpochDay(day);
        return d.lengthOfMonth() - d.getDayOfMonth() + 1;
    }

    // ---- stored state ---------------------------------------------------------------------------

    private static String suffix(String period) { return period.equals(DAY) ? "" : "_" + period; }
    private static String setKey(String p) { return "ch_set" + suffix(p); }
    private static String progKey(String p) { return "ch_prog" + suffix(p); }
    private static String keyKey(String p) { return p.equals(DAY) ? "ch_day" : "ch_key" + suffix(p); }
    private static String skipKey(String p) { return "ch_skip" + suffix(p); }

    private static Map<String, Object> map(Store s, String key) {
        try { return Json.map(Json.parse(s.pref(key, "{}"))); } catch (IllegalArgumentException e) { return new LinkedHashMap<>(); }
    }

    private static long num(Map<String, Object> m, String k) { return Json.lng(m.get(k), 0); }

    private static List<Challenge> readSet(Store s, String period) {
        List<Challenge> out = new ArrayList<>();
        try {
            for (Object o : Json.list(Json.parse(s.pref(setKey(period), "[]")))) {
                Map<String, Object> m = Json.map(o);
                Challenge c = new Challenge();
                c.id = Json.str(m.get("id"), ""); c.kind = Json.str(m.get("k"), ""); c.title = Json.str(m.get("t"), "");
                c.target = (int) num(m, "n"); c.xp = (int) num(m, "x"); c.gameId = (int) num(m, "g");
                c.done = Json.bool(m.get("d"), false);
                c.ach = Json.str(m.get("a"), "");
                c.period = period;
                out.add(c);
            }
        } catch (IllegalArgumentException e) { out.clear(); }
        return out;
    }

    private static void writeSet(Store s, String period, List<Challenge> set) {
        List<Object> raw = new ArrayList<>();
        for (Challenge c : set) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id); m.put("k", c.kind); m.put("t", c.title); m.put("n", c.target); m.put("x", c.xp); m.put("g", c.gameId); m.put("d", c.done); if (!c.ach.isEmpty()) m.put("a", c.ach);
            raw.add(m);
        }
        s.setPref(setKey(period), Json.write(raw));
    }

    // ---- choosing the challenges ----------------------------------------------------------------

    private static int pick(long key, int salt, int n) { return (int) Math.floorMod(key * 2654435761L + salt * 40503L + (salt / 101) * 7919L, (long) n); }

    private static Challenge make(String period, long key, String kind, String title, int target, int xp, int gameId) {
        Challenge c = new Challenge();
        c.id = period + key + ":" + kind + ":" + gameId + ":" + target;
        c.kind = kind; c.title = title; c.target = target; c.xp = xp; c.gameId = gameId; c.period = period;
        return c;
    }


    // ---- which achievements may be picked for a challenge -----------------------------------------

    private static final java.util.regex.Pattern NOT_ROLLABLE = java.util.regex.Pattern.compile(
        // "do X in X hours / minutes / days"
        "\\b(in|within|under|inside)\\s+(of\\s+)?(the\\s+)?(first\\s+|last\\s+)?(\\d+([.,]\\d+)?|an?|one|two|three|four|five|ten|fifteen|twenty|thirty)\\s*(hours?|hrs?|minutes?|mins?|seconds?|secs?|days?|weeks?)\\b"
        // "play for X hours", "X hours of play", "total play time"
        + "|\\b(play(ed|ing)?|spend|spent)\\b[^.]{0,40}\\b\\d+([.,]\\d+)?\\s*(hours?|hrs?|days?)\\b"
        + "|\\b\\d+([.,]\\d+)?\\s*(hours?|hrs?)\\s+(of\\s+)?(play|gameplay|playtime|play\\s*time)\\b"
        + "|\\b(total\\s+)?play\\s*time\\b"
        // daily rewards, logins and streaks of days
        + "|\\bdaily\\s+(reward|rewards|login|log-in|bonus|challenge|challenges|mission|missions|quest|quests|gift|gifts)\\b"
        + "|\\b(log|logged|login|sign|signed)\\s*(in|-in)\\b[^.]{0,40}\\b(days?|times)\\b"
        + "|\\b\\d+\\s*(consecutive\\s+|straight\\s+)?days?\\b"
        + "|\\b(days?|weeks?|months?)\\s+in\\s+a\\s+row\\b"
        // finishing the whole game
        + "|\\b(beat|finish|complete|clear|conquer|win)\\s+(the\\s+)?(entire\\s+|whole\\s+|full\\s+)?(game|campaign|story|main\\s+story)\\b"
        + "|\\b(100\\s*%|all\\s+achievements|every\\s+achievement)\\b",
        java.util.regex.Pattern.CASE_INSENSITIVE);

    /**
     * True when an achievement may be picked for a challenge. Achievements that ask for time ("in 2 hours", "play for 10
     * hours"), daily rewards or logins, streaks of days, or finishing the whole game are left out, and so are ones nobody
     * has (0.0%), because a challenge has to be something you can do today.
     */
    public static boolean rollable(String name, String desc, double pct) {
        if (pct == 0.0) return false;
        String t = (name == null ? "" : name) + " . " + (desc == null ? "" : desc);
        return !NOT_ROLLABLE.matcher(t).find();
    }

    /** Games that still have achievements to unlock, in a steady order. */
    private static List<Game> chasable(Store store) {
        List<Game> out = new ArrayList<>();
        for (Game g : store.games()) if (g.total > g.collected) out.add(g);
        out.sort(java.util.Comparator.comparingInt(g -> g.appid));
        return out;
    }

    /** A game and one of its unearned achievements, chosen from the date. Null when nothing qualifies. */
    private static Challenge pickAchievement(Store store, String period, long key, int salt, int xp) {
        List<Game> games = chasable(store);
        if (games.isEmpty()) return null;
        int start = pick(key, 20 + salt, games.size());
        for (int i = 0; i < games.size(); i++) {
            Game g = games.get((start + i) % games.size());
            List<Models.Missing> ok = new ArrayList<>();
            java.util.Set<String> gone = Sets.archived(store, g.appid);
            for (Models.Missing m : store.missing(g.appid)) if (rollable(m.name, m.desc, m.pct) && !gone.contains(m.name)) ok.add(m);
            if (ok.isEmpty()) continue;
            Models.Missing m = ok.get(pick(key, 21 + salt, ok.size()));
            Challenge c = make(period, key, "pick", "Unlock \"" + m.name + "\" in " + g.name, 1, xp, g.appid);
            c.ach = m.name;
            c.id = c.id + ":" + Integer.toHexString(m.name.hashCode());
            return c;
        }
        return null;
    }

    private static String hours(int h) { return h + (h == 1 ? " hour" : " hours"); }

    /**
     * One challenge for a slot. Variant 0 is the normal pick; skipping asks for higher variants until one comes
     * out that is different from what you had.
     */
    private static Challenge slot(Store store, String period, long key, int slot, int v) {
        boolean steam = !store.games().isEmpty(), ra = !store.retroGames().isEmpty();
        int s = v * 101;
        if (period.equals(DAY)) {
            switch (slot) {
                case 0: {
                    int n = v == 0 ? 1 : 1 + pick(key, s, 3);
                    return make(period, key, "any", n == 1 ? "Unlock an achievement today" : "Unlock " + n + " achievements today", n, 20 * n, 0);
                }
                case 1: {
                    if (steam && ra && pick(key, 1 + s, 2) == 1) {
                        int n = 2 + pick(key, 2 + s, 3);
                        return make(period, key, "ra", "Unlock " + n + " RetroAchievements achievements", n, n * 20, 0);
                    } else if (steam) {
                        int n = 2 + pick(key, 2 + s, 4);
                        return make(period, key, "steam", "Unlock " + n + " Steam achievements", n, n * 15, 0);
                    } else if (ra) {
                        int n = 2 + pick(key, 2 + s, 3);
                        return make(period, key, "ra", "Unlock " + n + " RetroAchievements achievements", n, n * 20, 0);
                    }
                    int n = 3 + pick(key, 2 + s, 3);
                    return make(period, key, "steam", "Unlock " + n + " achievements", n, n * 15, 0);
                }
                case 2: {
                    Challenge c = pickAchievement(store, period, key, s, 60);
                    if (c != null) return c;
                    return make(period, key, "rare", "Unlock a rare achievement (under 10%)", 1, 80, 0);
                }
                default: {
                    int kind = pick(key, 5 + s, 4);
                    if (kind == 2) return make(period, key, "rare", "Unlock a rare achievement (under 10%)", 1, 80, 0);
                    if (kind == 3) { int n = 2 + pick(key, 10 + s, 2); return make(period, key, "games", "Unlock achievements in " + n + " different games", n, 25 * n, 0); }
                    int h = 1 + pick(key, 5 + s, 5);
                    return make(period, key, "play", "Play for " + hours(h), h * 60, 25 * h, 0);
                }
            }
        }
        boolean week = period.equals(WEEK);
        switch (slot) {
            case 0: {
                int n = week ? 10 + 5 * pick(key, 6 + s, 5) : 40 + 10 * pick(key, 6 + s, 7);
                return make(period, key, "any", "Unlock " + n + " achievements " + (week ? "this week" : "this month"), n, n * (week ? 10 : 8), 0);
            }
            case 1: {
                int h = week ? 5 + pick(key, 7 + s, 11) : 20 + 5 * pick(key, 7 + s, 7);
                return make(period, key, "play", "Play for " + hours(h) + (week ? " this week" : " this month"), h * 60, h * (week ? 20 : 15), 0);
            }
            case 2: {
                if (week) {
                    if (v % 2 == 1) { int n = 8 + 2 * pick(key, 8 + s, 7); return make(period, key, steam ? "steam" : "any", "Unlock " + n + (steam ? " Steam" : "") + " achievements", n, n * 12, 0); }
                    List<Game> near = Insights.almostThere(store.games(), 3, 12);
                    if (!near.isEmpty() && pick(key, 3 + s, 2) == 0) {
                        Game g = near.get(pick(key, 4 + s, near.size()));
                        return make(period, key, "game", "Finish " + g.name + " (" + (g.total - g.collected) + " left)", 1, 250, g.appid);
                    }
                    return make(period, key, "finish", "Finish any game (100%)", 1, 250, 0);
                }
                int n = 1 + pick(key, 9 + s, 3);
                return make(period, key, "finish", n == 1 ? "Finish a game (100%) this month" : "Finish " + n + " games (100%) this month", n, 300 + 100 * n, 0);
            }
            default: {
                int kind = pick(key, 11 + s, week ? 7 : 3);
                if (week) {
                    if (kind == 3) { int n = 3 + pick(key, 13 + s, 2); return make(period, key, "played", "Play " + n + " different games this week", n, n * 30, 0); }
                    if (kind == 4) { int n = 2 + pick(key, 13 + s, 2); return make(period, key, "started", "Start " + n + " games you have not played yet", n, n * 60, 0); }
                    if (kind == 5) { int n = 4 + pick(key, 13 + s, 2); return make(period, key, "days", "Be active on " + n + " different days this week", n, n * 30, 0); }
                    if (kind == 6) { int n = 500 + 250 * pick(key, 13 + s, 3); return make(period, key, "xp", "Earn " + n + " XP this week", n, n / 5, 0); }
                    if (kind > 2) kind = 0;
                    if (kind == 0) { int n = 2 + pick(key, 12 + s, 3); return make(period, key, "rare", "Unlock " + n + " rare achievements (under 10%) this week", n, n * 70, 0); }
                    if (kind == 1) { int n = 4 + pick(key, 12 + s, 4); return make(period, key, "games", "Unlock achievements in " + n + " different games this week", n, n * 30, 0); }
                    if (ra) { int n = 3 + pick(key, 12 + s, 6); return make(period, key, "ra", "Unlock " + n + " RetroAchievements achievements this week", n, n * 20, 0); }
                    int n = 3 + pick(key, 12 + s, 4); return make(period, key, "games", "Unlock achievements in " + n + " different games this week", n, n * 30, 0);
                }
                if (kind == 0) { int n = 6 + 2 * pick(key, 12 + s, 5); return make(period, key, "rare", "Unlock " + n + " rare achievements (under 10%) this month", n, n * 60, 0); }
                if (kind == 1) { int n = 10 + 2 * pick(key, 12 + s, 6); return make(period, key, "games", "Unlock achievements in " + n + " different games this month", n, n * 25, 0); }
                if (ra) { int n = 15 + 5 * pick(key, 12 + s, 5); return make(period, key, "ra", "Unlock " + n + " RetroAchievements achievements this month", n, n * 15, 0); }
                int n = 12 + 2 * pick(key, 12 + s, 6); return make(period, key, "games", "Unlock achievements in " + n + " different games this month", n, n * 25, 0);
            }
        }
    }

    private static int slots(String period) { return 4; }

    private static List<Challenge> choose(Store store, String period, long key) {
        List<Challenge> set = new ArrayList<>();
        for (int i = 0; i < slots(period); i++) set.add(slot(store, period, key, i, 0));
        return set;
    }

    // ---- progress -------------------------------------------------------------------------------

    /** How far a challenge is: the matching counter from prog, capped at the challenge target. */
    private static int progressOf(Store store, Challenge c, Map<String, Object> prog) {
        long steam = num(prog, "steam"), ra = num(prog, "ra"), finished = num(prog, "finished"), play = num(prog, "play"), rare = num(prog, "rare"), games = num(prog, "games");
        switch (c.kind) {
            case "any": return (int) Math.min(c.target, steam + ra);
            case "steam": return (int) Math.min(c.target, steam);
            case "ra": return (int) Math.min(c.target, ra);
            case "finish": return (int) Math.min(c.target, finished);
            case "play": return (int) Math.min(c.target, play / 60);
            case "rare": return (int) Math.min(c.target, rare);
            case "games": return (int) Math.min(c.target, games);
            case "pick": {
                for (Models.Missing m : store.missing(c.gameId)) if (m.name.equals(c.ach)) return 0;
                Game g = store.game(c.gameId);
                return g != null ? 1 : 0;
            }
            case "game": { Game g = store.game(c.gameId); return g != null && g.done() ? 1 : 0; }
            case "played": return Math.min(c.target, Json.list(prog.get("playedIds")).size());
            case "started": return (int) Math.min(c.target, num(prog, "started"));
            case "days": return Math.min(c.target, Json.list(prog.get("act")).size());
            case "xp": return (int) Math.max(0, Math.min(c.target, Xp.profile(store).total - num(prog, "xp0")));
            default: return 0;
        }
    }

    private static final String[] PERIODS = {DAY, WEEK, MONTH};

    private static void rollover(Store store, long day) {
        for (String p : PERIODS) {
            String key = String.valueOf(keyOf(p, day));
            if (store.pref(keyKey(p), "").equals(key)) continue;
            store.setPref(keyKey(p), key);
            Map<String, Object> fresh = new LinkedHashMap<>();
            fresh.put("xp0", Xp.profile(store).total);                                  // what "earn this much XP" is measured from
            store.setPref(progKey(p), Json.write(fresh));
            writeSet(store, p, choose(store, p, keyOf(p, day)));
        }
    }

    private static void add(Store store, long day, String field, long amount) {
        rollover(store, day);
        boolean active = amount > 0 && (field.equals("steam") || field.equals("ra") || field.equals("play") || field.equals("finished"));
        for (String p : PERIODS) {
            Map<String, Object> prog = map(store, progKey(p));
            prog.put(field, num(prog, field) + amount);
            if (active) {                                                        // the days this period you did something
                List<Object> act = new ArrayList<>(Json.list(prog.get("act")));
                boolean has = false;
                for (Object o : act) if (Json.lng(o, -1) == day) has = true;
                if (!has) act.add(day);
                prog.put("act", act);
            }
            store.setPref(progKey(p), Json.write(prog));
        }
    }

    /** Notes which games had their hours go up (the different games you played) and how many were started for the first time. Call after an update. */
    public static void recordPlayed(Store store, long nowMs, long tzMs, java.util.Collection<Integer> games, int started) {
        long day = dayOf(nowMs, tzMs);
        rollover(store, day);
        for (String p : PERIODS) {
            Map<String, Object> prog = map(store, progKey(p));
            List<Object> ids = new ArrayList<>(Json.list(prog.get("playedIds")));
            for (int g : games) { boolean has = false; for (Object o : ids) if (Json.lng(o, -1) == g) has = true; if (!has) ids.add((long) g); }
            prog.put("playedIds", ids);
            prog.put("started", num(prog, "started") + started);
            store.setPref(progKey(p), Json.write(prog));
        }
    }

    /** Adds what an update saw you do. Call after every update. */
    public static void record(Store store, long nowMs, long tzMs, int steamUnlocks, int raUnlocks, int finished) {
        record(store, nowMs, tzMs, steamUnlocks, raUnlocks, finished, 0, 0);
    }

    /** As above, also counting rare unlocks (under 10% of players) and the number of different games you unlocked in. */
    public static void record(Store store, long nowMs, long tzMs, int steamUnlocks, int raUnlocks, int finished, int rare, int games) {
        long day = dayOf(nowMs, tzMs);
        add(store, day, "rare", rare);
        add(store, day, "games", games);
        add(store, day, "steam", steamUnlocks);
        add(store, day, "ra", raUnlocks);
        add(store, day, "finished", finished);
    }

    /** Adds time played (from Steam hours that went up, or from a non-Steam game that was running). */
    public static void recordPlay(Store store, long nowMs, long tzMs, long seconds) {
        if (seconds <= 0) return;
        add(store, dayOf(nowMs, tzMs), "play", seconds);
    }

    // ---- skipping -------------------------------------------------------------------------------

    /** Forgets this period's challenges, progress, skip and bonus so the next look rolls them again (Developer tools). Streak and XP already paid are left alone. */
    public static void reset(Store store, String period) {
        for (String k : new String[]{setKey(period), progKey(period), keyKey(period), skipKey(period), bonusKey(period)}) store.setPref(k, "");
    }

    /**
     * Swaps one unfinished challenge for a different one. Each category (daily, weekly, monthly) allows one skip
     * per period. The new challenge is never one you could already finish with the progress you have.
     */
    public static boolean skip(Store store, String period, String id, long nowMs, long tzMs) {
        long day = dayOf(nowMs, tzMs);
        rollover(store, day);
        long key = keyOf(period, day);
        if (store.pref(skipKey(period), "").equals(String.valueOf(key))) return false;
        List<Challenge> set = readSet(store, period);
        Map<String, Object> prog = map(store, progKey(period));
        for (int i = 0; i < set.size(); i++) {
            Challenge old = set.get(i);
            if (!old.id.equals(id)) continue;
            if (old.done || progressOf(store, old, prog) >= old.target) return false;
            Challenge repl = null;
            for (int v = 1; v <= 40 && repl == null; v++) {
                Challenge c = slot(store, period, key, i, v);
                boolean same = false;
                for (Challenge o : set) if (o.id.equals(c.id) || o.title.equals(c.title)) same = true;
                if (!same && progressOf(store, c, prog) < c.target) repl = c;
            }
            if (repl == null) return false;
            set.set(i, repl);
            writeSet(store, period, set);
            store.setPref(skipKey(period), String.valueOf(key));
            return true;
        }
        return false;
    }

    // ---- reading --------------------------------------------------------------------------------

    /** Today's challenges with their progress, without paying anything out (safe to call whenever a screen is drawn). */
    public static State peek(Store store, long nowMs, long tzMs) { return state(store, nowMs, tzMs, false); }

    /** Today's challenges. Newly finished ones are paid out (once) and listed in newlyDone. Call after each update. */
    public static State today(Store store, long nowMs, long tzMs) { return state(store, nowMs, tzMs, true); }

    /** Builds today's state of all challenge periods (rolling over to a new day first); pay says whether finished challenges pay out their XP now. */
    private static State state(Store store, long nowMs, long tzMs, boolean pay) {
        long day = dayOf(nowMs, tzMs);
        rollover(store, day);
        State st = new State();
        st.day = day;
        for (String p : PERIODS) {
            Map<String, Object> prog = map(store, progKey(p));
            List<Challenge> set = readSet(store, p);
            boolean changed = false;
            for (Challenge c : set) {
                c.progress = progressOf(store, c, prog);
                if (!pay) { if (c.progress >= c.target) c.done = true; }
                else if (!c.done && c.progress >= c.target) {
                    c.done = true;
                    changed = true;
                    Xp.addBonus(store, c.xp);
                    st.newlyDone.add(c);
                    if (p.equals(DAY)) {
                        Lifetime.add(store, "chdone", 1);
                        long last = Long.parseLong(store.pref("ch_last", "-1"));
                        int streak = (int) Long.parseLong(store.pref("ch_streak", "0"));
                        if (last != day) { streak = last == day - 1 ? streak + 1 : 1; store.setPref("ch_streak", String.valueOf(streak)); store.setPref("ch_last", String.valueOf(day)); }
                    }
                }
                if (c.done) c.progress = c.target;
                st.of(p).add(c);
            }
            if (changed) writeSet(store, p, set);
            boolean all = !set.isEmpty();
            for (Challenge c : set) if (!c.done) all = false;
            if (p.equals(DAY)) st.allDoneDay = all; else if (p.equals(WEEK)) st.allDoneWeek = all; else st.allDoneMonth = all;
            String bk = String.valueOf(keyOf(p, day));
            if (pay && all && !store.pref(bonusKey(p), "").equals(bk)) {
                store.setPref(bonusKey(p), bk);
                Xp.addBonus(store, bonusXp(p));
                Challenge b = new Challenge();
                b.id = p + bk + ":bonus"; b.kind = "bonus"; b.period = p; b.xp = bonusXp(p); b.done = true; b.target = b.progress = 1;
                b.title = "All " + (p.equals(DAY) ? "daily" : p.equals(WEEK) ? "weekly" : "monthly") + " challenges";
                st.newlyDone.add(b);
            }
            boolean free = !store.pref(skipKey(p), "").equals(String.valueOf(keyOf(p, day)));
            if (p.equals(DAY)) st.canSkipDay = free; else if (p.equals(WEEK)) st.canSkipWeek = free; else st.canSkipMonth = free;
        }
        st.daysLeftWeek = daysLeft(WEEK, day);
        st.daysLeftMonth = daysLeft(MONTH, day);
        st.streak = streak(store, nowMs, tzMs);
        return st;
    }

    /** Days in a row with at least one challenge finished, counting today or yesterday as still alive. */
    public static int streak(Store store, long nowMs, long tzMs) {
        long day = dayOf(nowMs, tzMs);
        long last;
        try { last = Long.parseLong(store.pref("ch_last", "-1")); } catch (NumberFormatException e) { return 0; }
        if (last < day - 1) return 0;
        try { return (int) Long.parseLong(store.pref("ch_streak", "0")); } catch (NumberFormatException e) { return 0; }
    }
}
