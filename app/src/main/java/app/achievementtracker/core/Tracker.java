package app.achievementtracker.core;

import app.achievementtracker.core.Models.Ach;
import app.achievementtracker.core.Models.AchData;
import app.achievementtracker.core.Models.Event;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.Owned;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One update: refresh your game list, then re-check only the games that need it. */
public final class Tracker {
    public interface Progress { void step(int done, int total, String what); }

    public static final class Result {
        public int checked;
        public int remaining;
        public int games;
        public final List<String> errors = new ArrayList<>();
        public final List<Integer> failedIds = new ArrayList<>();      // games that could not be read this time
        public boolean rateLimited;
        public final List<String> removed = new ArrayList<>();        // games that are no longer in your Steam library, now taken out of the app
        public boolean removalSkipped;                                // Steam listed far fewer games than the app has, so nothing was taken out
        public final java.util.Set<Integer> playedIds = new java.util.LinkedHashSet<>();   // games whose Steam hours went up since the last update
        public int started;             // of those, games that had no hours before (Not started -> In progress)
        public double playedHours;      // Steam hours that went up since the last update (games already scanned before)
        public final List<Event> events = new ArrayList<>();
        public final List<Models.Unlock> newUnlocks = new ArrayList<>();      // which achievements were just unlocked, per game
    }

    /** Bump this to make the next update read every game again (achievements, percentages, sets). */
    public static final String FULL_PULL = "3";

    /**
     * The first update after a version that needs more data marks every game as due, so the whole library is read again
     * once. Unlock alerts still work, because games keep their earlier check time.
     */
    public static void markFullPull(Store store) {
        if (FULL_PULL.equals(store.pref("full_pull", ""))) return;
        for (Game g : store.games()) { g.checkedHours = -1; store.saveGame(g); }
        store.setPref("full_pull", FULL_PULL);
    }

    /** Once: games that have sets are re-read so every earned achievement can be kept for their set lists. */
    public static void markEarnedPull(Store store) {
        if ("1".equals(store.pref("earned_pull", ""))) return;
        for (Game g : store.games()) if (Sets.has(store, g.appid) && g.total > 0) { g.checkedHours = -1; store.saveGame(g); }
        store.setPref("earned_pull", "1");
    }

    /** Games are re-checked at least this often even if the hours did not change. */
    public static final long RECHECK_SEC = 14 * 86400L;

    private int setFails;
    private final SteamClient steam;
    private final Store store;

    private static final java.util.regex.Pattern TRIAL = java.util.regex.Pattern.compile("(?i)\\b(playtest|demo|beta)\\b");

    /** True for a demo or a playtest, which have no real achievements: a whole word "demo", "playtest" or "beta" in the name. */
    public static boolean isTrial(String name) { return name != null && TRIAL.matcher(name).find(); }

    /** True when demos and playtests are being left out (the default). */
    public static boolean skipTrials(Store s) { return !"0".equals(s.pref("skip_trials", "1")); }

    /** A demo or playtest that was added earlier and never scanned is hidden from the Steam list instead of staying as an empty card. */
    private void leaveOut(Game g) {
        if (g != null && g.checkedAt == 0) ListHidden.set(store, "steam_hidden", g.appid, true);
    }

    public Tracker(SteamClient steam, Store store) {
        this.steam = steam;
        this.store = store;
    }

    public static final class LibraryResult {
        public int added, alreadyThere;
    }

    /** Adds every game you own that is not in the app yet (name, hours, last played). Achievements are filled in by the next update. */
    /** Adds one game by its AppID (for games from Family Sharing). A game you own is added as normal; one you do not own is marked Shared. Returns the game's name. */
    public String addByAppId(int appid, long nowMs) throws SteamException {
        if (appid <= 0) throw new SteamException("That is not a valid AppID.", 0);
        Game g = store.game(appid);
        if (g != null) return g.name.isEmpty() ? "App " + appid : g.name;
        String name = "";
        double hours = 0;
        long played = 0;
        boolean owns = false;
        for (Owned o : steam.ownedGames(steam.resolveId())) if (o.appid == appid) { owns = true; name = o.name; hours = Math.round(o.minutes / 6.0) / 10.0; played = o.lastPlayed; break; }
        if (name.isEmpty()) {
            try { StoreInfo i = StoreInfo.fetch(steam.http(), store, appid, nowMs); if (i != null) name = i.name; } catch (ApiException e) { /* the name is filled in on a later update */ }
        }
        g = new Game(appid);
        g.name = name.isEmpty() ? "App " + appid : name;
        g.hours = hours;
        g.lastPlayed = played;
        store.saveGame(g);
        if (!owns) Shared.add(store, appid);
        return g.name;
    }

    public LibraryResult importLibrary() throws SteamException {
        LibraryResult r = new LibraryResult();
        Map<Integer, Game> have = new HashMap<>();
        for (Game g : store.games()) have.put(g.appid, g);
        boolean skip = skipTrials(store);
        for (Owned o : steam.ownedGames(steam.resolveId())) {
            Game g = have.get(o.appid);
            if (skip && isTrial(o.name)) { leaveOut(g); continue; }
            if (g != null) { r.alreadyThere++; continue; }
            g = new Game(o.appid);
            g.name = o.name;
            g.hours = Math.round(o.minutes / 6.0) / 10.0;
            g.lastPlayed = o.lastPlayed;
            store.saveGame(g);
            r.added++;
        }
        return r;
    }

    /** How many games an update would have something to do for: ones not in the app yet, never checked, or played since the last check. One quick request, nothing is saved. */
    public int pendingCount() throws SteamException {
        Map<Integer, Game> have = new HashMap<>();
        for (Game g : store.games()) have.put(g.appid, g);
        boolean skipT = skipTrials(store);
        int n = 0;
        List<Owned> owned = steam.ownedGames(steam.resolveId());
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (Owned o : owned) {
            ids.add(o.appid);
            if (skipT && isTrial(o.name)) continue;
            Game g = have.get(o.appid);
            if (g == null || g.checkedAt == 0 || Math.round(o.minutes / 6.0) / 10.0 != g.checkedHours) n++;
        }
        if (!owned.isEmpty()) for (Game g : have.values()) if (!ids.contains(g.appid)) n++;                 // games that left your library
        if (!FULL_PULL.equals(store.pref("full_pull", "")) && !have.isEmpty()) n = Math.max(n, have.size());     // the one-time full read is waiting
        return n;
    }

    /** Takes games that are no longer in your Steam library out of the app, with their achievements. */
    private void removeGone(List<Owned> owned, Map<Integer, Game> have, Result res) {
        if (owned.isEmpty() || have.isEmpty()) return;                     // an empty answer usually means a private profile, not an empty library
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (Owned o : owned) ids.add(o.appid);
        List<Game> gone = new ArrayList<>();
        for (Game g : have.values()) if (!ids.contains(g.appid) && !Shared.is(store, g.appid)) gone.add(g);
        if (gone.isEmpty()) return;
        if (have.size() >= 10 && gone.size() > have.size() / 2) { res.removalSkipped = true; return; }
        Collections.sort(gone, new Comparator<Game>() { @Override public int compare(Game a, Game b) { return a.name.compareToIgnoreCase(b.name); } });
        for (Game g : gone) {
            res.removed.add(g.name.isEmpty() ? "App " + g.appid : g.name);
            store.deleteGame(g.appid);
            Rarity.forget(store, g.appid);
            Earned.forget(store, g.appid);
            HiddenReveal.forget(store, g.appid);
            TradingCards.forget(store, g.appid);
            store.setPref("sets_" + g.appid, "");
            have.remove(g.appid);
        }
    }

    public Result update(long nowSec, int budget, Progress progress) throws SteamException {
        return update(nowSec, budget, progress, java.util.Collections.<Integer>emptySet());
    }

    /** Like update, but games in `skip` (ones that already failed during this scan) are left out. */
    public Result update(long nowSec, int budget, Progress progress, java.util.Set<Integer> skip) throws SteamException {
        Result res = new Result();
        String id = steam.resolveId();
        List<Owned> owned = steam.ownedGames(id);
        markFullPull(store);
        markEarnedPull(store);
        Map<Integer, Game> have = new HashMap<>();
        for (Game g : store.games()) have.put(g.appid, g);
        removeGone(owned, have, res);

        List<Game> todo = new ArrayList<>();
        boolean skipT = skipTrials(store);
        for (Owned o : owned) {
            Game g = have.get(o.appid);
            if (skipT && isTrial(o.name)) { leaveOut(g); continue; }      // demos and playtests are not added or scanned
            if (g == null) g = new Game(o.appid);
            double newHours = Math.round(o.minutes / 6.0) / 10.0;
            if (g.checkedAt != 0 && newHours > g.hours) { res.playedHours += Math.min(24, newHours - g.hours); res.playedIds.add(g.appid); if (g.hours <= 0) res.started++; }
            if (g.checkedAt == 0 && newHours <= 0 && have.get(o.appid) == null) { java.util.Set<Integer> un = Lifetime.ids(store, "unplayed"); if (un.add(o.appid)) Lifetime.saveIds(store, "unplayed", un); }
            g.name = o.name;
            g.hours = newHours;
            g.lastPlayed = o.lastPlayed;
            store.saveGame(g);
            boolean due = g.checkedAt == 0 || g.hours != g.checkedHours || nowSec - g.checkedAt > RECHECK_SEC;
            if (due && !skip.contains(g.appid)) todo.add(g);
        }
        for (int sid : Shared.all(store)) {                                   // family-shared games are not in the owned list, so they are looked after here
            boolean ownedToo = false;
            for (Owned o : owned) if (o.appid == sid) { ownedToo = true; break; }
            if (ownedToo) { Shared.remove(store, sid); continue; }          // you bought it since: it is an ordinary game now
            Game g = have.get(sid);
            if (g == null) continue;
            boolean due = g.checkedAt == 0 || nowSec - g.checkedAt > RECHECK_SEC;
            if (due && !skip.contains(g.appid)) todo.add(g);
        }
        res.games = owned.size();
        Collections.sort(todo, new Comparator<Game>() {
            @Override public int compare(Game a, Game b) { return a.lastPlayed == b.lastPlayed ? 0 : (a.lastPlayed > b.lastPlayed ? -1 : 1); }
        });

        int n = Math.min(budget, todo.size());
        for (int k = 0; k < n; k++) {
            Game g = todo.get(k);
            if (progress != null) progress.step(k, n, g.name);
            try {
                check(id, g, nowSec, res);
                res.checked++;
            } catch (SteamException e) {
                res.errors.add(g.name + ": " + e.getMessage());
                res.failedIds.add(g.appid);
                if (e.rateLimited()) { res.rateLimited = true; break; }
            }
        }
        sweepSets(nowSec, have.values());
        res.remaining = todo.size() - res.checked - res.failedIds.size();
        store.setPref("lastUpdate", String.valueOf(nowSec));
        return res;
    }

    /** Most games whose sets are read in one update outside of a game's own check, so a big library fills in over a few updates. */
    private static final int SETS_PER_UPDATE = 60;

    /**
     * Reads the sets of games that are due for it, whether or not the game itself was checked this time. (A game checked while the page
     * could not be read would otherwise wait for its next check, which can be weeks away.)
     */
    private void sweepSets(long nowSec, java.util.Collection<Game> games) {
        if ("0".equals(store.pref("sets_on", "1"))) return;
        if (!"2".equals(store.pref("sets_parse", ""))) {            // the page reader was fixed: games it could not read before get a fresh look
            for (Game g : games) if (!Sets.has(store, g.appid)) Sets.forget(store, g.appid);
            store.setPref("sets_parse", "2"); store.setPref("sets_debug", "");
        }
        int fails = 0, done = 0;
        for (Game g : games) {
            if (done >= SETS_PER_UPDATE || fails >= 3) break;
            if (g.total <= 0 || !Sets.due(store, g.appid, nowSec)) continue;
            done++;
            if (Sets.read(steam.http(), store, g.appid, nowSec) == Sets.Outcome.FAILED) fails++; else fails = 0;
            if (Sets.has(store, g.appid) && g.collected > 0 && Earned.forGame(store, g.appid).isEmpty()) { g.checkedHours = -1; store.saveGame(g); }      // read its earned achievements on the next check
        }
    }

    /** Checks one Steam game against the server, stores its new achievements and records what changed in res. */
    private void check(String id, Game g, long nowSec, Result res) throws SteamException {
        int prevCollected = g.collected;
        boolean wasChecked = g.checkedAt > 0;
        final long prevChecked = g.checkedAt;
        boolean wasDone = g.done();
        final long prevUnlock = g.lastUnlock;
        List<Missing> before = store.missing(g.appid);
        Map<String, Double> pctNow = new HashMap<>();
        AchData d;
        try { d = steam.achievements(id, g.appid); }
        catch (SteamException e) {
            // Steam answers 500 for many games that just have no achievements: if they really have none, that is not a failure.
            if (e.code < 500 || !Boolean.FALSE.equals(steam.hasAchievements(g.appid))) throw e;
            d = null;
        }
        if (d == null) {
            g.noStats = true; g.collected = 0; g.total = 0;
            store.saveMissing(g.appid, new ArrayList<Missing>());
        } else {
            g.noStats = false;
            g.collected = d.collected();
            g.total = d.total();
            g.lastUnlock = d.lastUnlock();
            Map<String, Double> pct = new HashMap<>();
            pctNow = pct;
            if (g.total > 0) {
                try { pct = steam.globalPercentages(g.appid); pctNow = pct; } catch (SteamException e) { if (e.rateLimited()) throw e; }
                List<Rarity.Own> own = new ArrayList<>();
                for (Ach a : d.list) if (a.achieved && pct.get(a.api) != null) own.add(new Rarity.Own(g.appid, a.name, a.desc, pct.get(a.api), a.unlockTime));
                if (!pct.isEmpty()) Rarity.save(store, g.appid, own);
            }
            if (g.collected < g.total) {
                List<Missing> miss = new ArrayList<>();
                for (Ach a : d.list) if (!a.achieved) {
                    Double p = pct.get(a.api);
                    miss.add(new Missing(a.name, a.desc, p == null ? -1 : p));
                }
                Collections.sort(miss, new Comparator<Missing>() {
                    @Override public int compare(Missing a, Missing b) { return Double.compare(b.pct, a.pct); }
                });
                store.saveMissing(g.appid, miss);
            } else {
                store.saveMissing(g.appid, new ArrayList<Missing>());
            }
        }
        g.checkedAt = nowSec;
        g.checkedHours = g.hours;
        store.saveGame(g);
        if (g.total > 0 && !"0".equals(store.pref("sets_on", "1")) && setFails < 3 && Sets.due(store, g.appid, nowSec)) {
            Sets.Outcome so = Sets.read(steam.http(), store, g.appid, nowSec);      // only a failed request counts against the run; a page we cannot read is noted and retried in a few days
            if (so == Sets.Outcome.FAILED) setFails++; else setFails = 0;      // the page is unofficial: give up for this run after a few failures
        }
        if (d != null && g.total > 0) {
            // games with sets keep every earned achievement (for the set lists); a finished game with no unlock times remembers when it was first seen finished
            if (Sets.has(store, g.appid)) {
                List<Rarity.Own> all = new ArrayList<>();
                for (Ach a : d.list) if (a.achieved) { Double p = pctNow.get(a.api); all.add(new Rarity.Own(g.appid, a.name, a.desc, p == null ? -1 : p, a.unlockTime)); }
                Earned.save(store, g.appid, all);
            }
            if (g.done() && g.lastUnlock <= 0) { if (Earned.seen(store, g.appid) <= 0) Earned.setSeen(store, g.appid, nowSec); }
            else if (!g.done()) Earned.setSeen(store, g.appid, 0);
        }
        if (wasChecked && g.collected > prevCollected) {
            res.events.add(new Event(Event.UNLOCK, g, g.collected - prevCollected));
            List<String> names = new ArrayList<>();
            java.util.Set<String> still = new java.util.HashSet<>();
            for (Missing m : store.missing(g.appid)) still.add(m.name);
            Map<String, Double> gone = new java.util.LinkedHashMap<>();
            List<String> descs = new ArrayList<>();
            for (Missing m : before) if (!still.contains(m.name)) { names.add(m.name); descs.add(m.desc); if (m.pct >= 0) gone.put(m.name, m.pct); }
            Models.Unlock u = new Models.Unlock("steam", g.appid, g.name, g.collected - prevCollected, g.collected, g.total, names);
            if (d != null) {                                        // fill gaps from Steam's own list: a missing description, or a name the old list did not have
                Map<String, String> fresh = new HashMap<>();
                for (Ach a : d.list) if (a.achieved) fresh.put(a.name, a.desc);
                for (int i = 0; i < descs.size(); i++) if ((descs.get(i) == null || descs.get(i).isEmpty()) && fresh.get(names.get(i)) != null) descs.set(i, fresh.get(names.get(i)));
                if (names.isEmpty()) for (Ach a : d.list) if (a.achieved && a.unlockTime > prevChecked && prevChecked > 0) { names.add(a.name); descs.add(a.desc); }
            }
            u.descs.addAll(descs);
            u.hours = g.hours;
            u.before = prevCollected;
            u.lastPlayed = g.lastPlayed;
            u.image = SteamClient.bannerUrl(g.appid);
            u.pcts.putAll(gone);
            if (d != null) for (Ach a : d.list) if (a.achieved && a.unlockTime > 0 && u.names.contains(a.name)) u.times.put(a.name, a.unlockTime);
            res.newUnlocks.add(u);
        }
        if (wasChecked && !wasDone && g.done()) {
            res.events.add(new Event(Event.COMPLETE, g, 0));
            if (prevUnlock > 0 && nowSec - prevUnlock > 365L * 86400) Lifetime.add(store, "comeback", 1);            // finished a game that sat untouched for a year
            java.util.Set<Integer> un = Lifetime.ids(store, "unplayed");
            if (un.remove(g.appid)) { Lifetime.saveIds(store, "unplayed", un); Lifetime.add(store, "buster", 1); }   // a game that had never been played when it was added
        }
    }
}
