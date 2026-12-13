package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Achievement statistics over everything the program knows. */
public final class Stats {
    private Stats() { }

    public static final String[] BUCKETS = {"0%", "1-24%", "25-49%", "50-74%", "75-99%", "100%"};

    public static final class Row {
        public final String name; public final double value; public final String note;
        Row(String name, double value, String note) { this.name = name; this.value = value; this.note = note; }
    }

    public static final class Result {
        public int steamGames, steamWithAch, steamDone;
        public long steamCollected, steamTotal;
        public double hours, achPerHour, avgCompletion, steamPct;
        public final int[] buckets = new int[6];
        public final List<Row> topHours = new ArrayList<>();
        public final List<Row> closest = new ArrayList<>();
        public int raGames, raDone, raMastered;
        public long raCollected, raTotal, raHardcore, raPoints;
        public long raPointsHc, raPointsSoft, raPointsRetro;               // the three point systems, from your games
        public long raAcctHc = -1, raAcctSoft = -1, raAcctRetro = -1;      // the same three as RetroAchievements counts them for your account, once known
        public double raPct, raHardcorePct;
        public final List<Row> consoles = new ArrayList<>();      // value = collected, note = "x of y (z%)"
        public final long[] perDay = new long[30];                 // achievements unlocked per day, oldest first, ending today
        public long last30, best30;
        public int activeDays30;
        public boolean hasHistory;
        public final int[] status = new int[4];                    // BACKLOG, ACTIVE, IDLE, COMPLETED
        public final List<Row> rarest = new ArrayList<>();         // achievements you still need that few players have
        public final List<Row> easiest = new ArrayList<>();        // achievements you still need that most players have
    }

    public static Result compute(Store store, long nowMs, long tzMs) { return compute(store, nowMs, tzMs, 30); }

    /** Works out everything the Stats page shows (buckets, rankings, daily gains, backlog counts) from the stored games. */
    public static Result compute(Store store, long nowMs, long tzMs, int idleDays) {
        Result r = new Result();
        List<Game> games = store.games();
        r.steamGames = games.size();
        double pctSum = 0;
        for (Game g : games) {
            r.hours += g.hours;
            if (g.total > 0) {
                r.steamWithAch++;
                r.steamCollected += g.collected;
                r.steamTotal += g.total;
                double p = g.collected * 100.0 / g.total;
                pctSum += p;
                r.buckets[g.collected == 0 ? 0 : g.done() ? 5 : p < 25 ? 1 : p < 50 ? 2 : p < 75 ? 3 : 4]++;
            }
            if (g.done()) r.steamDone++;
        }
        r.avgCompletion = r.steamWithAch == 0 ? 0 : pctSum / r.steamWithAch;
        r.steamPct = r.steamTotal == 0 ? 0 : r.steamCollected * 100.0 / r.steamTotal;
        r.achPerHour = r.hours <= 0 ? 0 : r.steamCollected / r.hours;
        List<Game> byHours = new ArrayList<>(games);
        Collections.sort(byHours, new Comparator<Game>() { public int compare(Game a, Game b) { return Double.compare(b.hours, a.hours); } });
        for (int i = 0; i < Math.min(10, byHours.size()); i++) r.topHours.add(new Row(byHours.get(i).name, byHours.get(i).hours, byHours.get(i).total > 0 ? byHours.get(i).collected + " / " + byHours.get(i).total : ""));
        for (Game g : Insights.almostThere(games, 5, 8)) r.closest.add(new Row(g.name, g.total - g.collected, g.collected + " / " + g.total));

        Map<String, long[]> byConsole = new LinkedHashMap<>();
        for (RetroGame g : store.retroGames()) {
            r.raGames++;
            r.raCollected += g.collected; r.raTotal += g.total; r.raHardcore += g.hardcore;
            if (g.done()) r.raDone++;
            if (g.mastered()) r.raMastered++;
            if (g.pts >= 0) r.raPoints += g.pts;
            if (g.ptsHc >= 0) r.raPointsHc += g.ptsHc;
            if (g.pts >= 0) r.raPointsSoft += g.pts - Math.max(0, g.ptsHc);
            if (g.ptsTrue >= 0) r.raPointsRetro += g.ptsTrue;
            String c = g.console.isEmpty() ? "Unknown" : g.console;
            long[] a = byConsole.get(c);
            if (a == null) { a = new long[3]; byConsole.put(c, a); }
            a[0] += g.collected; a[1] += g.total; a[2]++;
        }
        try { r.raAcctHc = Long.parseLong(store.pref("ra_pts_hc", "-1")); r.raAcctSoft = Long.parseLong(store.pref("ra_pts_sc", "-1")); r.raAcctRetro = Long.parseLong(store.pref("ra_pts_retro", "-1")); } catch (NumberFormatException e) { /* not known yet */ }
        if (RaPoints.known(store, store.retroGames())) r.raPoints = RaPoints.total(store, store.retroGames());      // the same number as the site, once it is known
        r.raPct = r.raTotal == 0 ? 0 : r.raCollected * 100.0 / r.raTotal;
        r.raHardcorePct = r.raCollected == 0 ? 0 : r.raHardcore * 100.0 / r.raCollected;
        List<Map.Entry<String, long[]>> ce = new ArrayList<>(byConsole.entrySet());
        Collections.sort(ce, new Comparator<Map.Entry<String, long[]>>() { public int compare(Map.Entry<String, long[]> a, Map.Entry<String, long[]> b) { return Long.compare(b.getValue()[0], a.getValue()[0]); } });
        for (int i = 0; i < Math.min(8, ce.size()); i++) {
            long[] a = ce.get(i).getValue();
            r.consoles.add(new Row(ce.get(i).getKey(), a[0], a[0] + " of " + a[1] + " (" + (a[1] == 0 ? 0 : Math.round(a[0] * 100.0 / a[1])) + "%), " + a[2] + " games"));
        }

        long nowSec = nowMs / 1000;
        String[] words = {"BACKLOG", "ACTIVE", "IDLE", "COMPLETED"};
        List<Row> allMissing = new ArrayList<>();
        for (Game g : games) {
            String st = g.effectiveStatus(nowSec, idleDays);
            for (int i = 0; i < 4; i++) if (words[i].equals(st)) r.status[i]++;
            if (g.total > 0 && !g.done()) {
                for (Models.Missing m : store.missing(g.appid)) if (m.pct > 0) allMissing.add(new Row(m.name, m.pct, g.name));       // 0.0% is left out: nobody has it
            }
        }
        Collections.sort(allMissing, new Comparator<Row>() { public int compare(Row a, Row b) { return Double.compare(a.value, b.value); } });
        for (int i = 0; i < Math.min(8, allMissing.size()); i++) r.rarest.add(allMissing.get(i));
        for (int i = allMissing.size() - 1; i >= Math.max(0, allMissing.size() - 8); i--) r.easiest.add(allMissing.get(i));

        // unlocks per day from the saved daily totals
        List<History.Point> h = History.list(store);
        long today = Math.floorDiv(nowMs + tzMs, 86400000L);
        r.hasHistory = h.size() >= 2;
        for (int i = 1; i < h.size(); i++) {
            long gain = h.get(i).value - h.get(i - 1).value;
            long daysBack = today - h.get(i).day;
            if (gain > 0 && daysBack >= 0 && daysBack < 30) r.perDay[(int) (29 - daysBack)] += gain;
        }
        for (long v : r.perDay) { r.last30 += v; r.best30 = Math.max(r.best30, v); if (v > 0) r.activeDays30++; }
        return r;
    }
}
