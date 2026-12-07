package app.achievementtracker.core;

import app.achievementtracker.core.Models.Event;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What is worth telling you about after an update: games finished, RetroAchievements games mastered, and goals passed.
 * The same alerts go to the phone and to Discord; the app decides which kinds go where.
 * Pass settled=true only when no games are left to check, so totals that are still growing never announce goals.
 */
public final class Alerts {
    private Alerts() { }

    public static final String COMPLETE = "complete", MASTERY = "mastery", MILESTONE = "milestone", UNLOCK = "unlock", CHALLENGE = "challenge", BADGE = "badge", LEVEL = "level",
        RARE = "rare", WEEKLY = "weekly", FAILURE = "failure", SALE = "sale";
    /** Every kind of post, in the order the settings list them, with the name shown there. */
    public static final String[][] KINDS = {
        {COMPLETE, "Game finished"}, {MASTERY, "Retro game mastered"}, {MILESTONE, "Goal reached"}, {BADGE, "Badge earned"}, {LEVEL, "Level up"},
        {CHALLENGE, "Daily challenge"}, {UNLOCK, "Last played (new achievements)"}, {RARE, "Rare achievement"}, {WEEKLY, "Weekly summary"}, {SALE, "Game on sale"}, {FAILURE, "Update problem"}};
    private static final int GREEN = 0x57F287, GOLD = 0xF1C40F, PURPLE = 0x9B59B6;
    private static final String TROPHY = "🏆", STAR = "⭐", DIAMOND = "💎";

    public static final class Alert {
        public final String kind, title, text;
        public final int color;
        public final List<String[]> fields = new ArrayList<>();
        public String image = "", url = "", footer = "", timestamp = "";
        public boolean thumb;           // show the picture small in the corner instead of large
        public String summary = "";      // one line used instead of the fields in short posts
        public final java.util.List<Boolean> wide = new java.util.ArrayList<>();      // per field: true = full width (not side by side)
        /** Values a custom title can use: {game} {done} {total} {pct} {name} {console}. */
        public final java.util.Map<String, String> vars = new LinkedHashMap<>();
        /** The words for a notification or report line: the text, or for posts that only have fields, the one-line summary. */
        public String body() { return text == null || text.isEmpty() ? summary : text; }
        public Alert var(String k, String v) { vars.put(k, v); return this; }
        public Alert(String kind, String title, String text, int color) { this.kind = kind; this.title = title; this.text = text; this.color = color; }
        public Alert field(String name, String value) { fields.add(new String[]{name, value}); wide.add(Boolean.FALSE); return this; }
        public Alert field(String name, String value, boolean full) { fields.add(new String[]{name, value}); wide.add(Boolean.valueOf(full)); return this; }
    }

    private static String num(long v) { return String.format(Locale.US, "%,d", v); }

    /** The Steam goals and RetroAchievements goals, each with the number you are at now. */
    private static final class Metric {
        final String id, label, what;
        final long[] levels;
        final long value;
        Metric(String id, String label, String what, long[] levels, long value) { this.id = id; this.label = label; this.what = what; this.levels = levels; this.value = value; }
    }

    private static List<Metric> metrics(Store store, int idleDays) {
        List<Metric> out = new ArrayList<>();
        List<Game> games = store.games();
        if (!games.isEmpty()) {
            Insights.Summary s = Insights.summary(games, System.currentTimeMillis() / 1000, idleDays);
            out.add(new Metric("steam_ach", "Steam achievements", "achievements on Steam", Milestones.ACHIEVEMENTS, s.collected));
            out.add(new Metric("steam_done", "Steam games completed", "games completed on Steam", Milestones.COMPLETED, s.done));
            out.add(new Metric("steam_hours", "Hours played", "hours played on Steam", Milestones.HOURS, (long) s.hours));
        }
        List<RetroGame> rg = store.retroGames();
        if (!rg.isEmpty()) {
            Insights.RetroSummary r = Insights.retroSummary(rg);
            out.add(new Metric("ra_mastered", "Games mastered", "games mastered on RetroAchievements", Milestones.MASTERED, r.mastered));
            if (RaPoints.known(store, rg)) out.add(new Metric("ra_points", "RetroAchievements points", "RetroAchievements points", Milestones.POINTS, RaPoints.total(store, rg)));
        }
        return out;
    }

    /**
     * Builds the alerts for an update. Goals are remembered in the store, so each is announced once. The first time
     * it runs it only notes where you are, so installing the app does not announce goals you passed long ago.
     */
    public static List<Alert> build(Store store, List<Event> steamEvents, List<RetroGame> raCompleted, List<RetroGame> raMastered, boolean settled, int idleDays) {
        List<Alert> out = new ArrayList<>();
        int done = 0, total = 0;
        for (Game g : store.games()) { total++; if (g.done()) done++; }
        for (Event e : steamEvents) {
            if (!Event.COMPLETE.equals(e.kind)) continue;
            Game g = e.game;
            Alert a = new Alert(COMPLETE, TROPHY + " 100% complete: " + g.name, "You unlocked all " + g.total + " achievements in **" + g.name + "**!", GREEN)
                .field("Hours played", String.format(Locale.US, "%.1f", g.hours))
                .field("Completed games", done + " of " + total)
                .var("game", g.name).var("name", g.name).var("done", String.valueOf(g.total)).var("total", String.valueOf(g.total)).var("pct", "100");
            a.image = SteamClient.bannerUrl(g.appid);
            a.url = SteamClient.storeUrl(g.appid);
            out.add(a);
        }
        List<Integer> masteredIds = new ArrayList<>();
        for (RetroGame g : raMastered) {
            masteredIds.add(g.id);
            Alert a = new Alert(MASTERY, STAR + " Mastered: " + g.title, "You earned every achievement in **" + g.title + "** on hardcore!", GOLD)
                .field("Console", g.console.isEmpty() ? "-" : g.console)
                .field("Achievements", g.total + "")
                .var("game", g.title).var("name", g.title).var("console", g.console).var("done", String.valueOf(g.total)).var("total", String.valueOf(g.total)).var("pct", "100");
            if (!g.banner.isEmpty()) a.image = RaClient.mediaUrl(g.banner);
            else if (!g.icon.isEmpty()) a.image = RaClient.mediaUrl(g.icon);
            out.add(a);
        }
        for (RetroGame g : raCompleted) {
            if (masteredIds.contains(g.id)) continue;
            Alert a = new Alert(COMPLETE, TROPHY + " Completed: " + g.title, "You earned all " + g.total + " achievements in **" + g.title + "**.", GREEN)
                .field("Console", g.console.isEmpty() ? "-" : g.console)
                .field("Hardcore", g.hardcore + " of " + g.total)
                .var("game", g.title).var("name", g.title).var("console", g.console).var("done", String.valueOf(g.total)).var("total", String.valueOf(g.total)).var("pct", "100");
            if (!g.banner.isEmpty()) a.image = RaClient.mediaUrl(g.banner);
            else if (!g.icon.isEmpty()) a.image = RaClient.mediaUrl(g.icon);
            out.add(a);
        }
        if (settled) out.addAll(milestones(store, idleDays));       // while games are still being checked the totals are not final
        return out;
    }

    static List<Alert> milestones(Store store, int idleDays) {
        List<Alert> out = new ArrayList<>();
        Map<String, Object> state = new LinkedHashMap<>();
        Object parsed = null;
        try { parsed = Json.parse(store.pref("ms_state", "{}")); } catch (IllegalArgumentException e) { /* start again */ }
        Map<String, Object> old = Json.map(parsed);
        state.putAll(old);
        for (Metric m : metrics(store, idleDays)) {
            long[] reached = Milestones.reached(m.value, m.levels);
            long top = reached.length == 0 ? 0 : reached[reached.length - 1];
            Object seenObj = old.get(m.id);
            long seen = seenObj == null ? -1 : Json.lng(seenObj, 0);
            state.put(m.id, top);
            if (seen < 0) continue;                              // a goal type seen for the first time only notes where you are
            if (top > seen) {
                long next = Milestones.next(m.value, m.levels);
                Alert a = new Alert(MILESTONE, TROPHY + " Goal reached: " + num(top) + " " + m.label.toLowerCase(Locale.ROOT),
                    "You have reached **" + num(top) + " " + m.what + "**!", PURPLE)
                    .field("Now", num(m.value))
                    .field("Next goal", next < 0 ? "All goals reached" : num(next))
                    .var("name", m.label).var("done", num(m.value)).var("total", next < 0 ? "" : num(next)).var("pct", next < 0 ? "100" : String.valueOf(m.value * 100 / next));
                out.add(a);
            }
        }
        store.setPref("ms_state", Json.write(state));
        return out;
    }

    /** Which settings group an alert kind belongs to: complete, milestone, unlock or progress. */
    public static String group(String kind) {
        if (kind.equals(MILESTONE)) return "milestone";
        if (kind.equals(UNLOCK)) return "unlock";
        if (kind.equals(RARE)) return "rare";
        if (kind.equals(WEEKLY)) return "weekly";
        if (kind.equals(SALE)) return "sale";
        if (kind.equals(FAILURE)) return "failure";
        if (kind.equals(CHALLENGE) || kind.equals(BADGE) || kind.equals(LEVEL)) return "progress";
        return "complete";
    }

    /** Whether alerts of this kind are on for a channel: "n" (this device) or "dc" (Discord). Per-achievement unlock posts are off for Discord until you ask. */
    public static boolean enabled(Store store, String channel, String kind) {
        String g = group(kind);
        String def = (channel.equals("dc") && g.equals("unlock")) || g.equals("rare") || g.equals("weekly") || g.equals("failure") || g.equals("sale") ? "0" : "1";
        return !"0".equals(store.pref(channel + "_" + g, def));
    }

    private static final int STEAM_BLUE = 0x1B2838, RA_GOLD = 0xE8B400;

    private static String esc(String t) { return t.replaceAll("([\\\\*_~`|>])", "\\\\$1"); }

    /** Shortens to one line of at most n characters. */
    private static String clip(String t, int n) {
        String s = t == null ? "" : t.replaceAll("\\s+", " ").trim();
        return s.length() > n ? s.substring(0, n - 1) + "\u2026" : s;
    }

    /**
     * The bullet list of new achievements, each with what it asks for, as chunks that each fit one Discord field (1024 characters).
     * Every achievement is listed; the chunks add up to about 4500 characters at most (an embed may hold 6000 in all), and only past that does it say "and N more".
     */
    public static List<String> achChunks(List<String> names, List<String> descs, int more) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        int total = 0, shown = 0;
        for (int i = 0; i < names.size(); i++) {
            String d = i < descs.size() ? descs.get(i) : "";
            String line = "\uD83C\uDFC5 **" + esc(clip(names.get(i), 100)) + "**" + (d == null || d.isEmpty() ? "" : " \u2014 " + esc(clip(d, 90)));
            if (total + line.length() + 1 > 4500) break;
            if (sb.length() + line.length() + 1 > 1000) { out.add(sb.toString()); sb.setLength(0); }
            if (sb.length() > 0) sb.append('\n');
            sb.append(line);
            total += line.length() + 1;
            shown++;
        }
        int left = names.size() - shown + Math.max(0, more);
        if (left > 0) { if (sb.length() > 0) sb.append('\n'); sb.append("\u2026and ").append(left).append(" more"); }
        if (sb.length() > 0) out.add(sb.toString());
        return out;
    }

    /** All the new achievements in one string (used where a single value is wanted). */
    static String achLines(List<String> names, List<String> descs, int more) {
        return String.join("\n", achChunks(names, descs, more));
    }

    /** The "Last played" post, laid out like the one the Google Sheet sends: hours, achievements, what is new since the last post and the new achievements. */
    public static Alert lastPlayed(Models.Unlock u) {
        boolean ra = u.source.equals("ra");
        String ach = u.total > 0 ? u.collected + " / " + u.total : "No achievements";
        Alert a = new Alert(UNLOCK, "\uD83C\uDFAE Last played: " + u.title, "", ra ? RA_GOLD : STEAM_BLUE);
        if (!ra && u.hours >= 0) a.field("Hours played", String.format(Locale.US, "%.1f h", u.hours));
        a.field("Achievements", ach);
        if (ra && u.hardcore >= 0) a.field("Hardcore", u.hardcore + " / " + u.total);
        a.field("New since last post", "+" + u.delta);
        if (!u.names.isEmpty()) {
            List<String> parts = achChunks(u.names, u.descs, u.delta - u.names.size());
            for (int i = 0; i < parts.size(); i++) a.field(i > 0 ? "\u200b" : u.delta > 1 ? "\uD83C\uDFC5 New achievements" : "\uD83C\uDFC5 New achievement", parts.get(i), true);
        }
        if (ra) { a.footer = "RetroAchievements"; a.thumb = true; }
        if (u.lastPlayed > 0) a.timestamp = isoTime(u.lastPlayed);
        a.summary = ach + " \u00b7 +" + u.delta + " new";
        return a;
    }

    private static String isoTime(long sec) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(sec * 1000L));
    }

    private static final String BOLT = "\u26A1", UP = "\u2B06";

    /**
     * Everything to announce after an update: finished games and goals, newly unlocked achievements, daily
     * challenges, badges and level-ups. This also moves the daily challenge progress and pays out XP.
     */
    public static List<Alert> buildAll(Store store, List<Event> events, List<Models.Unlock> unlocks, List<RetroGame> raCompleted, List<RetroGame> raMastered,
                                       boolean settled, int idleDays, long nowMs, long tzMs) {
        List<Alert> out = build(store, events, raCompleted, raMastered, settled, idleDays);
        int steamN = 0, raN = 0, rareN = 0, gamesN = 0;
        for (Models.Unlock u : unlocks) {
            if (u.source.equals("steam")) steamN += u.delta; else raN += u.delta;
            if (u.delta > 0) gamesN++;
            for (double pv : u.pcts.values()) if (pv >= 0 && pv < 10) rareN++;
            Alert a = lastPlayed(u);
            a.var("game", u.title).var("name", u.names.isEmpty() ? u.title : u.names.get(0)).var("done", String.valueOf(u.collected)).var("total", String.valueOf(u.total)).var("pct", u.total > 0 ? String.valueOf(u.collected * 100 / u.total) : "");
            a.image = u.image;
            out.add(a);
            double limit = 5;
            try { limit = Double.parseDouble(store.pref("dl_rare_pct", "5").trim()); } catch (NumberFormatException e) { /* the default */ }
            for (Map.Entry<String, Double> e : u.pcts.entrySet()) {
                if (e.getValue() > limit) continue;
                String pc = String.format(Locale.US, "%.1f", e.getValue());
                int at = u.names.indexOf(e.getKey());
                String why = at >= 0 && at < u.descs.size() && u.descs.get(at) != null && !u.descs.get(at).isEmpty() ? "\n" + esc(clip(u.descs.get(at), 300)) : "";
                Alert r = new Alert(RARE, DIAMOND + " Rare achievement: " + e.getKey(), "You unlocked **" + e.getKey() + "** in **" + u.title + "**." + why + "\nOnly " + pc + "% of players have it.", GOLD)
                    .field("Rarity", pc + "% of players").field("Game", u.title)
                    .var("game", u.title).var("name", e.getKey()).var("pct", pc).var("done", String.valueOf(u.collected)).var("total", String.valueOf(u.total));
                r.image = u.image;
                out.add(r);
            }
        }
        long dayNo = Math.floorDiv(nowMs + tzMs, 86400000L);
        for (Models.Unlock u : unlocks) {
            for (double pv : u.pcts.values()) { if (pv >= 0 && pv < 5) Lifetime.add(store, "rare5", 1); if (pv >= 0 && pv < 1) Lifetime.add(store, "ultra", 1); }
            for (long t : u.times.values()) {
                long hour = Math.floorMod(t * 1000L + tzMs, 86400000L) / 3600000L;
                if (hour < 4) Lifetime.add(store, "night", 1); else if (hour < 7) Lifetime.add(store, "early", 1);
            }
        }
        if (steamN + raN > 0) Lifetime.day(store, dayNo, steamN + raN);
        int finished = raCompleted.size();
        for (Event e : events) if (Event.COMPLETE.equals(e.kind)) finished++;
        Challenges.record(store, nowMs, tzMs, steamN, raN, finished, rareN, gamesN);
        Challenges.State st = Challenges.today(store, nowMs, tzMs);
        for (Challenges.Challenge c : st.newlyDone) {
            if (c.kind.equals("bonus")) {
                out.add(new Alert(CHALLENGE, BOLT + " Bonus: " + c.title + " complete", "You finished every " + (c.period.equals(Challenges.WEEK) ? "weekly" : c.period.equals(Challenges.MONTH) ? "monthly" : "daily") + " challenge.\n+" + c.xp + " bonus XP", GOLD).var("name", c.title));
                continue;
            }
            out.add(new Alert(CHALLENGE, BOLT + " " + (c.period.equals(Challenges.WEEK) ? "Weekly" : c.period.equals(Challenges.MONTH) ? "Monthly" : "Daily") + " challenge complete", "**" + c.title + "**\n+" + c.xp + " XP", GOLD)
                .field("Streak", st.streak + (st.streak == 1 ? " day" : " days")).var("name", c.title));
        }
        for (Badges.Badge b : Badges.newlyEarned(store, nowMs, tzMs)) {
            int rgb = ThemeMath.isHex(b.color) ? ThemeMath.parse(b.color) : PURPLE;
            out.add(new Alert(BADGE, TROPHY + " Badge earned: " + b.name, b.desc.isEmpty() ? "You earned a new badge." : b.desc + "\n+" + (b.custom ? Badges.XP_CUSTOM : Badges.XP_BUILTIN) + " XP", rgb)
                .field("Goal", num(b.at)).field("Now", num(b.value)).var("name", b.name).var("done", num(b.value)).var("total", num(b.at)).var("pct", "100"));
        }
        Xp.Profile p = Xp.profile(store);
        String seen = store.pref("lvl_seen", "");
        if (!seen.isEmpty() && p.absLevel > Integer.parseInt(seen)) {
            out.add(new Alert(LEVEL, UP + " Level up! You are level " + p.level + (p.prestige > 0 ? " (prestige " + p.prestige + ")" : ""), "You are now a **" + p.title + "**.", GREEN).field("XP", num(p.xp)).field("Next level", num(p.levelEnd)).var("name", p.title).var("done", String.valueOf(p.level)));
        }
        store.setPref("lvl_seen", String.valueOf(p.absLevel));
        Alert w = weekly(store, nowMs, tzMs);
        if (w != null) out.add(w);
        return out;
    }

    private static final String[] DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    public static String[] weekdays() { return DAYS.clone(); }

    /**
     * The weekly summary: what changed over the last seven days. It is made once, on the day you chose (or the next update
     * after a week has passed), and only when it is switched on for Discord or notifications.
     */
    public static Alert weekly(Store store, long nowMs, long tzMs) {
        if (!enabled(store, "dc", WEEKLY) && !enabled(store, "n", WEEKLY)) return null;
        long today = History.epochDay(nowMs, tzMs);
        long last = 0;
        try { last = Long.parseLong(store.pref("weekly_last", "0")); } catch (NumberFormatException e) { /* never sent */ }
        int want = 0;
        for (int i = 0; i < DAYS.length; i++) if (DAYS[i].equalsIgnoreCase(store.pref("dc_weekly_day", "Sunday").trim())) want = i;
        int dow = (int) Math.floorMod(today + 4, 7L);          // 1 January 1970 was a Thursday
        boolean due = (dow == want && last != today) || (last > 0 && today - last >= 8);
        if (!due) return null;
        List<Trend.Point> pts = Trend.list(store);
        if (pts.isEmpty()) return null;
        Trend.Point now = pts.get(pts.size() - 1), base = null;
        for (Trend.Point p : pts) if (p.day <= today - 7) base = p;
        if (base == null) { for (Trend.Point p : pts) if (p.day < now.day) { base = p; break; } }
        if (base == null) return null;                          // no earlier snapshot to compare with yet
        store.setPref("weekly_last", String.valueOf(today));
        long ach = now.steam - base.steam, fin = (now.done + now.raDone) - (base.done + base.raDone), ra = now.ra - base.ra, pt = now.pts - base.pts;
        double hrs = (now.hoursTenths - base.hoursTenths) / 10.0;
        long days = Math.max(1, now.day - base.day);
        Alert a = new Alert(WEEKLY, CAL + " Your week in review", "Here is what changed over the last " + days + (days == 1 ? " day" : " days") + ".", PURPLE)
            .field("Steam achievements", "+" + num(Math.max(0, ach)))
            .field("Games finished", "+" + num(Math.max(0, fin)))
            .field("Hours played", String.format(Locale.US, "+%.1f", Math.max(0, hrs)))
            .field("Retro achievements", "+" + num(Math.max(0, ra)))
            .field("Retro points", "+" + num(Math.max(0, pt)))
            .var("name", "Weekly summary").var("done", num(Math.max(0, ach + ra))).var("total", num(now.steam + now.ra)).var("pct", "");
        return a;
    }

    /** Posts for games on your buy list that just went on sale or hit the lowest price the program has seen. */
    public static List<Alert> sales(Store store, List<Prices.Change> changes) {
        List<Alert> out = new ArrayList<>();
        if (!enabled(store, "dc", SALE) && !enabled(store, "n", SALE)) return out;
        java.util.Set<Integer> hiddenBuy = BuyHidden.get(store);
        for (Prices.Change c : changes) {
            if (hiddenBuy.contains(c.appid)) continue;              // hidden games never post
            String name = "Game " + c.appid;
            for (Models.BuyItem b : store.buy()) if (b.appid == c.appid) name = b.name;
            Prices.Info i = c.info;
            String head = c.newSale ? "On sale: " + name + " (-" + i.disc + "%)" : "New lowest price: " + name;
            String text = "**" + name + "** is now **" + i.label() + "**" + (i.onSale() ? " (was " + i.initLabel() + ")." : ".")
                + (c.newLow ? " That is the lowest price seen so far." : "");
            Alert a = new Alert(SALE, TAG + " " + head, text, 0x57F287)
                .field("Price now", i.label()).field("Discount", i.disc + "%").field("Lowest seen", String.format(Locale.US, "%s %.2f", i.currency, i.low / 100.0))
                .var("game", name).var("name", name).var("pct", String.valueOf(i.disc)).var("done", i.label()).var("total", i.initLabel());
            a.image = SteamClient.bannerUrl(c.appid);
            a.url = SteamClient.storeUrl(c.appid);
            out.add(a);
        }
        return out;
    }

    private static final String TAG = "\uD83C\uDFF7\uFE0F";

    /** A warning that an update ran into trouble. At most one every six hours so a long outage does not flood the channel. */
    public static Alert failure(Store store, String problem, long nowMs) {
        if (problem == null || problem.trim().isEmpty()) return null;
        if (!enabled(store, "dc", FAILURE) && !enabled(store, "n", FAILURE)) return null;
        long last = 0;
        try { last = Long.parseLong(store.pref("failure_last", "0")); } catch (NumberFormatException e) { /* never */ }
        if (nowMs - last < 6L * 3600 * 1000) return null;
        store.setPref("failure_last", String.valueOf(nowMs));
        return new Alert(FAILURE, WARN + " Update problem", problem.trim(), 0xED4245).var("name", "Update problem");
    }

    private static final String CAL = "\uD83D\uDCC5", WARN = "\u26A0\uFE0F";

    /** A sample of each kind of post, for the test menu in settings. */
    public static Alert sample(String kind) {
        switch (kind) {
            case COMPLETE: return new Alert(COMPLETE, TROPHY + " 100% complete: Sample Game", "You unlocked all 42 achievements in **Sample Game**!", GREEN)
                .field("Hours played", "37.5").field("Completed games", "12 of 200").var("game", "Sample Game").var("name", "Sample Game").var("done", "42").var("total", "42").var("pct", "100");
            case MASTERY: return new Alert(MASTERY, STAR + " Mastered: Sample Quest", "You earned every achievement in **Sample Quest** on hardcore!", GOLD)
                .field("Console", "SNES").field("Achievements", "50").var("game", "Sample Quest").var("name", "Sample Quest").var("console", "SNES").var("done", "50").var("total", "50").var("pct", "100");
            case MILESTONE: return new Alert(MILESTONE, TROPHY + " Goal reached: 1,000 steam achievements", "You have reached **1,000 achievements on Steam**!", PURPLE)
                .field("Now", "1,012").field("Next goal", "2,500").var("name", "Steam achievements").var("done", "1,012").var("total", "2,500").var("pct", "40");
            case BADGE: return new Alert(BADGE, TROPHY + " Badge earned: Thousand Strong", "Unlock 1,000 achievements\n+50 XP", 0xF2B84B)
                .field("Goal", "1,000").field("Now", "1,012").var("name", "Thousand Strong").var("done", "1,012").var("total", "1,000").var("pct", "100");
            case LEVEL: return new Alert(LEVEL, UP + " Level up! You are level 35", "You are now a **Expert**.", GREEN)
                .field("XP", "57,378").field("Next level", "60,000").var("name", "Expert").var("done", "35");
            case CHALLENGE: return new Alert(CHALLENGE, BOLT + " Daily challenge complete", "**Unlock 3 achievements**\n+30 XP", GOLD)
                .field("Streak", "4 days").var("name", "Unlock 3 achievements");
            case UNLOCK: {
                Models.Unlock u = new Models.Unlock("steam", 0, "Sample Game", 2, 10, 42, java.util.Arrays.asList("First Steps", "Getting Warmed Up"));
                u.descs.add("Finish the tutorial"); u.descs.add("Win three matches in a row");
                u.hours = 12.5; u.before = 8; u.lastPlayed = System.currentTimeMillis() / 1000;
                return lastPlayed(u).var("game", "Sample Game").var("name", "First Steps").var("done", "10").var("total", "42").var("pct", "23");
            }
            case RARE: return new Alert(RARE, DIAMOND + " Rare achievement: Impossible Run", "You unlocked **Impossible Run** in **Sample Game**. Only 0.8% of players have it.", GOLD)
                .field("Rarity", "0.8% of players").field("Game", "Sample Game").var("game", "Sample Game").var("name", "Impossible Run").var("pct", "0.8").var("done", "41").var("total", "42");
            case WEEKLY: return new Alert(WEEKLY, CAL + " Your week in review", "Here is what changed over the last 7 days.", PURPLE)
                .field("Steam achievements", "+34").field("Games finished", "+2").field("Hours played", "+11.5").field("Retro achievements", "+9").field("Retro points", "+120").var("name", "Weekly summary").var("done", "43").var("total", "5,022");
            case SALE: return new Alert(SALE, TAG + " On sale: Sample Game (-50%)", "**Sample Game** is now **$9.99** (was $19.99). That is the lowest price seen so far.", 0x57F287)
                .field("Price now", "$9.99").field("Discount", "50%").field("Lowest seen", "USD 9.99").var("game", "Sample Game").var("name", "Sample Game").var("pct", "50").var("done", "$9.99").var("total", "$19.99");
            case FAILURE: return new Alert(FAILURE, WARN + " Update problem", "Steam: the service is not answering right now. The next update will try again.", 0xED4245).var("name", "Update problem");
            default: return test();
        }
    }

    /** A sample alert for the test buttons. */
    public static Alert test() {
        Alert a = new Alert(MILESTONE, TROPHY + " Test: Achievement Tracker is connected", "This is a test message. Your alerts will look like this.", PURPLE)
            .field("Now", "1").field("Next goal", "2");
        return a;
    }
}
