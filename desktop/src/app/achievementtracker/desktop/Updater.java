package app.achievementtracker.desktop;

import app.achievementtracker.core.Alerts;
import app.achievementtracker.core.ApiException;
import app.achievementtracker.core.Discord;
import app.achievementtracker.core.Models.Event;
import app.achievementtracker.core.Models.RetroGame;
import app.achievementtracker.core.RaClient;
import app.achievementtracker.core.RetroTracker;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.Tracker;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** One full update. Unlike the phone there is no per-run cap: it keeps going until every game is checked. */
final class Updater {
    private Updater() { }

    /** A played game not played for this long counts as IDLE. Set in Settings (days, weeks or months; 0 = never). */
    static int idleDays(app.achievementtracker.core.Store s) {
        long n;
        try { n = Long.parseLong(s.pref("idle_amount", "1")); } catch (NumberFormatException e) { n = 1; }
        String unit = s.pref("idle_unit", "months");
        if (n <= 0) return Integer.MAX_VALUE / 4;
        return (int) Math.min(36500, n * (unit.equals("days") ? 1 : unit.equals("weeks") ? 7 : 30));
    }

    static boolean steamSet(Store s) { return !s.pref("key", "").isEmpty() && !s.pref("steam", "").isEmpty(); }

    static boolean retroSet(Store s) { return !s.pref("ra_user", "").isEmpty() && !s.pref("ra_key", "").isEmpty(); }

    /** Saves today's Steam achievement total for the progress chart and statistics. */
    static void record(Store store, long nowMs, long tzMs) {
        long total = 0;
        boolean any = false;
        for (app.achievementtracker.core.Models.Game g : store.games()) { any = true; if (g.total > 0) total += g.collected; }
        if (any) app.achievementtracker.core.History.record(store, app.achievementtracker.core.History.epochDay(nowMs, tzMs), total);
        app.achievementtracker.core.Trend.record(store, nowMs, tzMs);
    }

    /** Reads the Steam Store prices for the buy list and remembers them. Returns what is new (sales, lowest prices). */
    static List<app.achievementtracker.core.Prices.Change> checkPrices(Store store, long nowMs, long tzMs) throws ApiException {
        List<Integer> ids = new ArrayList<>();
        for (app.achievementtracker.core.Models.BuyItem b : store.buy()) if (b.appid > 0) ids.add(b.appid);
        return app.achievementtracker.core.Prices.refresh(new DesktopHttp(), store, ids, nowMs, tzMs);
    }

    static boolean on(Store s, String key) { return !"0".equals(s.pref(key, "1")); }

    /** Result: the message to show, plus the alerts that were produced (already sent). */
    static final class Outcome {
        String message = "";
        final List<Alerts.Alert> alerts = new ArrayList<>();
        final List<String> removed = new ArrayList<>();         // games that left your Steam library and were taken out of the app
        final List<String> failures = new ArrayList<>();        // every game that could not be scanned, as "Name: reason"
    }

    /** Reads your Steam name and picture for the profile. Returns an error text, or "" when it worked. */
    static String refreshProfile(Store store) {
        if (!steamSet(store)) return "Add your Steam key and ID first.";
        try {
            SteamClient sc = new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", ""));
            String sid = sc.resolveId();
            SteamClient.saveProfile(store, sc.profile(sid));
            store.setPref("steam_id", sid);
            return "";
        } catch (ApiException e) { return e.getMessage(); }
        catch (RuntimeException e) { return String.valueOf(e); }
    }

    static Outcome run(Store store, Consumer<String> progress) {
        Outcome out = new Outcome();
        List<String> notes = new ArrayList<>();
        List<String> quiet = new ArrayList<>();       // failed games: sent in the Discord warning and shown in the pop-up list, not in the status line
        List<Event> events = new ArrayList<>();
        List<RetroGame> completed = new ArrayList<>(), mastered = new ArrayList<>();
        List<app.achievementtracker.core.Models.Unlock> unlocks = new ArrayList<>();
        boolean settled = true;
        double playedHours = 0;
        java.util.Set<Integer> playedIds = new java.util.LinkedHashSet<>();
        int startedGames = 0;
        if (steamSet(store)) {
            refreshProfile(store);          // best effort: the name is only for the profile page
            try {
                Tracker t = new Tracker(new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", "")), store);
                int pass = 0;
                java.util.Set<Integer> skip = new java.util.HashSet<>();
                while (true) {
                    pass++;
                    final int p = pass;
                    Tracker.Result r = t.update(System.currentTimeMillis() / 1000, 200, (d, n, what) -> progress.accept("Steam (pass " + p + ") " + (d + 1) + " of " + n + ": " + what));
                    events.addAll(r.events);
                    playedHours += r.playedHours;
                    playedIds.addAll(r.playedIds);
                    startedGames += r.started;
                    unlocks.addAll(r.newUnlocks);
                    skip.addAll(r.failedIds);              // a game that failed is not tried again in this scan, and does not stop the others
                    out.failures.addAll(r.errors);
                    out.removed.addAll(r.removed);
                    if (r.removalSkipped) notes.add("Steam listed far fewer games than the app has, so no games were removed.");
                    if (r.rateLimited) { settled = false; notes.add("Steam is limiting requests; the rest will be checked next time."); break; }
                    if (r.remaining == 0) break;
                    if (r.checked == 0 && r.errors.isEmpty()) { settled = false; break; }
                }
                if (!out.failures.isEmpty()) { settled = false; quiet.add(out.failures.size() + " Steam game" + (out.failures.size() == 1 ? "" : "s") + " could not be scanned (" + out.failures.get(0) + ")."); }
            } catch (ApiException e) { settled = false; notes.add("Steam: " + e.getMessage()); }
            catch (RuntimeException e) { settled = false; notes.add("Steam: something went wrong: " + e); }
        }
        if (retroSet(store)) {
            try {
                RetroTracker t = new RetroTracker(new RaClient(new DesktopHttp(), store.pref("ra_user", ""), store.pref("ra_key", "")), store);
                int pass = 0;
                while (true) {
                    pass++;
                    final int p = pass;
                    RetroTracker.Result r = t.update(System.currentTimeMillis() / 1000, 100, (d, n, what) -> progress.accept("Retro (pass " + p + ") " + (d + 1) + " of " + n + ": " + what));
                    unlocks.addAll(r.newUnlocks);
                    completed.addAll(r.completed);
                    mastered.addAll(r.mastered);
                    if (!r.errors.isEmpty()) { settled = false; out.failures.addAll(r.errors); quiet.add(r.errors.size() + " RetroAchievements game" + (r.errors.size() == 1 ? "" : "s") + " could not be scanned (" + r.errors.get(0) + ")."); break; }
                    if (r.remaining == 0) break;
                    if (r.checked == 0) { settled = false; break; }
                }
            } catch (ApiException e) { settled = false; notes.add("RetroAchievements: " + e.getMessage()); }
            catch (RuntimeException e) { settled = false; notes.add("RetroAchievements: something went wrong: " + e); }
        }
        try {
            long now = System.currentTimeMillis();
            long tz = java.util.TimeZone.getDefault().getOffset(now);
            record(store, now, tz);
            if (playedHours > 0) app.achievementtracker.core.Challenges.recordPlay(store, now, tz, Math.round(playedHours * 3600));
            if (!playedIds.isEmpty()) app.achievementtracker.core.Challenges.recordPlayed(store, now, tz, playedIds, startedGames);
            out.alerts.addAll(Alerts.buildAll(store, events, unlocks, completed, mastered, settled, idleDays(store), now, tz));
            if (app.achievementtracker.core.Prices.due(store, now)) {
                try { out.alerts.addAll(Alerts.sales(store, checkPrices(store, now, tz))); }
                catch (ApiException e) { notes.add("Prices: " + e.getMessage()); }
            }
            StringBuilder trouble = new StringBuilder();
            for (String n : notes) { if (trouble.length() > 0) trouble.append(' '); trouble.append(n); }
            for (String n : quiet) { if (trouble.length() > 0) trouble.append(' '); trouble.append(n); }
            Alerts.Alert warn = Alerts.failure(store, trouble.toString(), now);
            if (warn != null) out.alerts.add(warn);
            for (Alerts.Alert a : out.alerts) {
                String hook = Discord.hookFor(store, a.kind);
                if (hook.isEmpty() || !Alerts.enabled(store, "dc", a.kind)) continue;
                try { Discord.send(new DesktopHttp(), hook, store, a); }
                catch (ApiException e) { notes.add("Discord: " + e.getMessage()); break; }
            }
        } catch (RuntimeException e) { notes.add("Alerts: something went wrong: " + e); }
        StringBuilder sb = new StringBuilder();
        for (String n : notes) { if (sb.length() > 0) sb.append(' '); sb.append(n); }
        out.message = sb.toString();
        return out;
    }
}
