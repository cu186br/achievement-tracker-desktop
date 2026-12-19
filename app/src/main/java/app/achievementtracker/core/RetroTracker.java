package app.achievementtracker.core;

import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One RetroAchievements update: refresh your game list, then look closer only at games that changed. */
public final class RetroTracker {
    public static final class Result {
        public int games, checked, remaining;
        public int unlocks, masteries;          // new since the last time, for notifications later
        public final List<String> errors = new ArrayList<>();
        public final List<Models.Unlock> newUnlocks = new ArrayList<>();
        public final List<RetroGame> completed = new ArrayList<>();   // newly at every achievement (softcore or hardcore)
        public final List<RetroGame> mastered = new ArrayList<>();    // newly at every achievement in hardcore
    }

    private final RaClient ra;
    private final Store store;

    public RetroTracker(RaClient ra, Store store) {
        this.ra = ra;
        this.store = store;
    }

    /** Refreshes the RetroAchievements games: reads the completion list, then fetches the details of the games that changed (at most budget of them). */
    public Result update(long nowSec, int budget, Tracker.Progress progress) throws RaException {
        Result res = new Result();
        List<RetroGame> fresh = ra.completion();
        Map<Integer, RetroGame> have = new HashMap<>();
        for (RetroGame g : store.retroGames()) have.put(g.id, g);

        List<RetroGame> todo = new ArrayList<>();
        for (RetroGame f : fresh) {
            RetroGame g = have.get(f.id);
            if (g == null) g = new RetroGame(f.id);
            g.title = f.title; g.console = f.console; g.icon = f.icon;
            g.total = f.total; g.collected = f.collected; g.hardcore = f.hardcore; g.lastAward = f.lastAward;
            store.saveRetro(g);
            boolean due = g.checkedAt == 0 || g.collected != g.checkedCollected || g.hardcore != g.checkedHardcore || nowSec - g.checkedAt > Tracker.RECHECK_SEC;
            if (due) todo.add(g);
        }
        res.games = fresh.size();
        Collections.sort(todo, new Comparator<RetroGame>() {
            @Override public int compare(RetroGame a, RetroGame b) { return a.lastAward == b.lastAward ? 0 : (a.lastAward > b.lastAward ? -1 : 1); }
        });

        long lastRun = 0;                                    // when the last RetroAchievements update ran; 0 = the very first one (an import, nothing counts as new)
        try { lastRun = Long.parseLong(store.pref("lastRetroUpdate", "0")); } catch (NumberFormatException e) { /* first run */ }
        int n = Math.min(budget, todo.size());
        for (int k = 0; k < n; k++) {
            RetroGame g = todo.get(k);
            if (progress != null) progress.step(k, n, g.title);
            try {
                int before = g.checkedCollected;
                boolean seen = g.checkedAt > 0 && before >= 0;
                boolean wasDone = g.total > 0 && before >= g.total;
                boolean wasMastered = g.checkedHardcore >= 0 && g.checkedHardcore >= g.total && g.total > 0;
                List<Models.Missing> beforeMiss = store.missing(-g.id);
                RaClient.Detail d = ra.game(g.id);
                if (!d.banner.isEmpty()) g.banner = d.banner;
                if (!d.icon.isEmpty()) g.icon = d.icon;
                g.pts = d.pts; g.ptsTotal = d.ptsTotal; g.ptsHc = d.ptsHc; g.ptsTrue = d.trueEarned; g.ptsTrueTotal = d.trueTotal;
                store.saveMissing(-g.id, d.missing);
                if (!d.earnedRare.isEmpty()) Rarity.save(store, -g.id, d.earnedRare);
                g.checkedAt = nowSec;
                g.checkedCollected = g.collected;
                g.checkedHardcore = g.hardcore;
                store.saveRetro(g);
                if (seen && g.collected > before) {
                    res.unlocks += g.collected - before;
                    List<String> names = new ArrayList<>();
                    java.util.Set<String> still = new java.util.HashSet<>();
                    for (Models.Missing m : d.missing) still.add(m.name);
                    List<String> descs = new ArrayList<>();
                    for (Models.Missing m : beforeMiss) if (!still.contains(m.name)) { names.add(m.name); descs.add(m.desc); }
                    Models.Unlock u = new Models.Unlock("ra", g.id, g.title, g.collected - before, g.collected, g.total, names);
                    u.descs.addAll(descs);
                    u.hardcore = g.hardcore;
                    u.before = before;
                    u.lastPlayed = g.lastAward;
                    if (!g.icon.isEmpty()) u.image = RaClient.mediaUrl(g.icon); else if (!g.banner.isEmpty()) u.image = RaClient.mediaUrl(g.banner);   // the game icon, not a screenshot
                    res.newUnlocks.add(u);
                }
                if (!seen && lastRun > 0) {              // a game the app had not looked at yet (you started it since the last update): count what was earned since then
                    int newCount = 0;
                    for (long[] e : d.earnedAt) if (e[0] >= lastRun - 120) newCount++;
                    if (newCount > 0) {
                        res.unlocks += newCount;
                        Models.Unlock u = new Models.Unlock("ra", g.id, g.title, newCount, g.collected, g.total, new ArrayList<String>());
                        u.hardcore = g.hardcore;
                        u.before = Math.max(0, g.collected - newCount);
                        u.lastPlayed = g.lastAward;
                        if (!g.icon.isEmpty()) u.image = RaClient.mediaUrl(g.icon); else if (!g.banner.isEmpty()) u.image = RaClient.mediaUrl(g.banner);   // the game icon, not a screenshot
                        res.newUnlocks.add(u);
                    }
                }
                if (seen && !wasMastered && g.mastered()) { res.masteries++; res.mastered.add(g); }
                if (seen && !wasDone && g.collected >= g.total && g.total > 0) res.completed.add(g);
                res.checked++;
            } catch (RaException e) {
                res.errors.add(g.title + ": " + e.getMessage());
                if (e.rateLimited()) break;
            }
        }
        res.remaining = todo.size() - res.checked;
        if (res.remaining <= 0 || res.checked == 0 || !res.errors.isEmpty()) {                   // once everything that changed has been looked at (the update may run several passes)
            fillBanners();
            summarise();
        }
        if (res.remaining <= 0 || res.checked == 0 || !res.errors.isEmpty()) store.setPref("lastRetroUpdate", String.valueOf(nowSec));       // only when the whole scan is done, so a second pass still knows where the first began
        return res;
    }

    private void summarise() {
        try {
            RaClient.Summary sm = ra.summary();                     // the three totals of your account, as the site counts them
            if (sm.hardcore >= 0) store.setPref("ra_pts_hc", String.valueOf(sm.hardcore));
            if (sm.softcore >= 0) store.setPref("ra_pts_sc", String.valueOf(sm.softcore));
            if (sm.retro >= 0) store.setPref("ra_pts_retro", String.valueOf(sm.retro));
            store.setPref("ra_pts_err", "");
        } catch (RaException | RuntimeException e) { store.setPref("ra_pts_err", String.valueOf(e.getMessage())); }          // the per-game totals still show, and Statistics says why the site totals are missing
    }

    /**
     * Cards use the game's in-game screenshot. Games the closer look has not reached yet only have the icon, so the screenshot is asked
     * for with a light request, a good number per update, until every game has one.
     */
    private void fillBanners() {
        java.util.Set<String> tried = new java.util.HashSet<>(java.util.Arrays.asList(store.pref("ra_banner_tried", "").split(",")));       // a game that has none is not asked about again
        int left = 150;
        for (RetroGame g : store.retroGames()) {
            if (left <= 0) break;
            if (!g.banner.isEmpty() || tried.contains(String.valueOf(g.id))) continue;
            left--;
            try {
                String[] im = ra.images(g.id);
                tried.add(String.valueOf(g.id));
                if (!im[0].isEmpty()) { g.banner = im[0]; if (!im[1].isEmpty()) g.icon = im[1]; store.saveRetro(g); }
            } catch (RaException e) {
                if (e.rateLimited()) break;
            } catch (RuntimeException e) { /* try again next time */ }
        }
        StringBuilder sb = new StringBuilder();
        for (String t : tried) if (!t.isEmpty()) sb.append(sb.length() > 0 ? "," : "").append(t);
        store.setPref("ra_banner_tried", sb.toString());
    }

    public static final class WantResult {
        public int added, alreadyThere;
    }

    /** Adds your Want to Play games that are not in the app yet. The next update fills in their points and pictures. */
    public WantResult importWantToPlay() throws RaException {
        WantResult r = new WantResult();
        Map<Integer, RetroGame> have = new HashMap<>();
        for (RetroGame g : store.retroGames()) have.put(g.id, g);
        for (RetroGame w : ra.wantToPlay()) {
            if (have.containsKey(w.id)) { r.alreadyThere++; continue; }
            w.pts = -1;                 // not looked up yet, so the next update checks it
            store.saveRetro(w);
            r.added++;
        }
        return r;
    }
}
