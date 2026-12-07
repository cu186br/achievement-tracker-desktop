package app.achievementtracker.core;

import app.achievementtracker.core.Models.AchData;
import app.achievementtracker.core.Models.Ach;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Rebuilds the "over time" history from the dates achievements were earned, so the charts start with your real past. */
public final class Backfill {
    private Backfill() { }

    public interface Progress { boolean step(int done, int total, String what); }      // return false to stop

    public static final class Result {
        public int steamGames, raGames, steamUnlocks, raUnlocks, days, errors;
        public boolean stopped;
        public String firstError = "";
    }

    /** What was earned, as unix seconds. Finished games count on the day of their last unlock. */
    public static final class Events {
        public final List<Long> steam = new ArrayList<>(), steamDone = new ArrayList<>();
        public final List<long[]> ra = new ArrayList<>();               // {seconds, points}
        public final List<Long> raDone = new ArrayList<>();
    }

    private static final class Got {
        final List<Long> steam = new ArrayList<>(), steamDone = new ArrayList<>(), raDone = new ArrayList<>();
        final List<long[]> ra = new ArrayList<>();
        List<Rarity.Own> own;
        int key;
        boolean ok;
        String error = "";
    }

    /**
     * Reads every earned date from Steam and RetroAchievements and rebuilds the history, and keeps how rare each earned achievement is.
     * Several games are read at once (4) to be much quicker on a big library; saving happens afterwards on this thread.
     */
    public static Result run(final SteamClient steam, final String steamId, final RaClient ra, Store s, long tzMs, final Progress p) {
        final Result res = new Result();
        List<Game> sg = new ArrayList<>();
        if (steam != null) for (Game g : s.games()) if (g.collected > 0 && g.total > 0) sg.add(g);
        List<RetroGame> rg = new ArrayList<>();
        if (ra != null) for (RetroGame g : s.retroGames()) if (g.collected > 0) rg.add(g);
        final int total = sg.size() + rg.size();
        final java.util.concurrent.atomic.AtomicInteger n = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        List<java.util.concurrent.Future<Got>> jobs = new ArrayList<>();
        for (final Game g : sg) jobs.add(pool.submit(new java.util.concurrent.Callable<Got>() {
            @Override public Got call() {
                Got r = new Got();
                if (stop.get()) return r;
                if (!p.step(n.getAndIncrement(), total, g.name)) { stop.set(true); return r; }
                try {
                    AchData d = steam.achievements(steamId, g.appid);
                    if (d == null) return r;
                    long last = 0;
                    for (Ach a : d.list) if (a.achieved && a.unlockTime > 0) { r.steam.add(a.unlockTime); last = Math.max(last, a.unlockTime); }
                    if (g.done() && last > 0) r.steamDone.add(last);
                    try {
                        Map<String, Double> pct = steam.globalPercentages(g.appid);
                        r.own = new ArrayList<>();
                        for (Ach a : d.list) if (a.achieved && pct.get(a.api) != null) r.own.add(new Rarity.Own(g.appid, a.name, a.desc, pct.get(a.api), a.unlockTime));
                        r.key = g.appid;
                    } catch (SteamException e) { /* the dates still count */ }
                    r.ok = true;
                } catch (SteamException e) { r.error = String.valueOf(e.getMessage()); }
                return r;
            }
        }));
        for (final RetroGame g : rg) jobs.add(pool.submit(new java.util.concurrent.Callable<Got>() {
            @Override public Got call() {
                Got r = new Got();
                if (stop.get()) return r;
                if (!p.step(n.getAndIncrement(), total, g.title)) { stop.set(true); return r; }
                try {
                    RaClient.Detail d = ra.game(g.id);
                    long last = 0;
                    for (long[] e : d.earnedAt) { r.ra.add(e); last = Math.max(last, e[0]); }
                    if (g.done() && last > 0) r.raDone.add(last);
                    r.own = d.earnedRare;
                    r.key = -g.id;
                    r.ok = true;
                } catch (RaException e) { r.error = String.valueOf(e.getMessage()); }
                return r;
            }
        }));
        pool.shutdown();
        Events ev = new Events();
        List<Got> all = new ArrayList<>();
        for (java.util.concurrent.Future<Got> f : jobs) {
            try { all.add(f.get()); } catch (Exception e) { Got bad = new Got(); bad.error = String.valueOf(e.getMessage()); all.add(bad); }
        }
        if (stop.get()) { res.stopped = true; return res; }
        for (Got r : all) {
            if (!r.ok) { if (!r.error.isEmpty()) { res.errors++; if (res.firstError.isEmpty()) res.firstError = r.error; } continue; }
            ev.steam.addAll(r.steam); ev.steamDone.addAll(r.steamDone); ev.ra.addAll(r.ra); ev.raDone.addAll(r.raDone);
            if (r.key > 0) res.steamGames++; else res.raGames++;
            if (r.own != null && r.key != 0) Rarity.save(s, r.key, r.own);
        }
        res.steamUnlocks = ev.steam.size();
        res.raUnlocks = ev.ra.size();
        res.days = apply(s, ev, tzMs);
        return res;
    }

    /** Writes the history. Days you already have a real snapshot for are kept as they are; earlier days are filled in. Returns the days added. */
    public static int apply(Store s, Events ev, long tzMs) {
        long cut = 0;                                    // an earlier fill-in is replaced, real snapshots are kept
        try { cut = Long.parseLong(s.pref("trend_bf", "0")); } catch (NumberFormatException e) { cut = 0; }
        List<Trend.Point> old = new ArrayList<>();
        for (Trend.Point q : Trend.list(s)) if (q.day > cut) old.add(q);
        long firstReal = old.isEmpty() ? Long.MAX_VALUE : old.get(0).day;
        TreeSet<Long> days = new TreeSet<>();
        for (long t : ev.steam) days.add(day(t, tzMs));
        for (long t : ev.steamDone) days.add(day(t, tzMs));
        for (long[] e : ev.ra) days.add(day(e[0], tzMs));
        for (long t : ev.raDone) days.add(day(t, tzMs));
        List<Trend.Point> out = new ArrayList<>();
        for (long d : days) {
            if (d >= firstReal) break;
            long st = 0, sd = 0, r = 0, rd = 0, pts = 0;
            for (long t : ev.steam) if (day(t, tzMs) <= d) st++;
            for (long t : ev.steamDone) if (day(t, tzMs) <= d) sd++;
            for (long[] e : ev.ra) if (day(e[0], tzMs) <= d) { r++; pts += e[1]; }
            for (long t : ev.raDone) if (day(t, tzMs) <= d) rd++;
            if (!old.isEmpty()) {                          // never above what the first real snapshot says
                Trend.Point f = old.get(0);
                if (f.steam > 0) st = Math.min(st, f.steam);
                if (f.done > 0) sd = Math.min(sd, f.done);
                if (f.ra > 0) r = Math.min(r, f.ra);
                if (f.raDone > 0) rd = Math.min(rd, f.raDone);
                if (f.pts > 0) pts = Math.min(pts, f.pts);
            }
            out.add(new Trend.Point(d, st, sd, 0, r, rd, pts));
        }
        fillHistory(s, ev, tzMs);
        if (out.isEmpty()) return 0;
        int added = out.size();
        s.setPref("trend_bf", String.valueOf(out.get(out.size() - 1).day));
        out.addAll(old);
        Trend.save(s, out);
        return added;
    }

    /** The one-number Steam history behind "per day", the weekly gain and the recaps. */
    private static void fillHistory(Store s, Events ev, long tzMs) {
        long cut = 0;
        try { cut = Long.parseLong(s.pref("hist_bf", "0")); } catch (NumberFormatException e) { cut = 0; }
        List<History.Point> old = new ArrayList<>();
        for (History.Point q : History.list(s)) if (q.day > cut) old.add(q);
        long firstReal = old.isEmpty() ? Long.MAX_VALUE : old.get(0).day;
        TreeSet<Long> days = new TreeSet<>();
        for (long t : ev.steam) days.add(day(t, tzMs));
        List<History.Point> out = new ArrayList<>();
        for (long d : days) {
            if (d >= firstReal) break;
            long st = 0;
            for (long t : ev.steam) if (day(t, tzMs) <= d) st++;
            if (!old.isEmpty() && old.get(0).value > 0) st = Math.min(st, old.get(0).value);
            out.add(new History.Point(d, st));
        }
        if (out.isEmpty()) return;
        s.setPref("hist_bf", String.valueOf(out.get(out.size() - 1).day));
        out.addAll(old);
        History.save(s, out);
    }

    private static long day(long sec, long tzMs) { return History.epochDay(sec * 1000L, tzMs); }
}
