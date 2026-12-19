package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Ideas for what to play next, worked out from what is already stored. */
public final class Insights {
    private Insights() { }

    public static final class QuickWin {
        public final Game game;
        public final Missing ach;
        QuickWin(Game game, Missing ach) { this.game = game; this.ach = ach; }
    }

    /** The easiest locked achievements across every game, most commonly earned first. Unknown percentages are skipped. */
    public static List<QuickWin> quickWins(Store store, int limit) {
        List<QuickWin> out = new ArrayList<>();
        for (Game g : store.games()) {
            if (g.total == 0 || g.done()) continue;
            for (Missing m : store.missing(g.appid)) if (m.pct >= 0) out.add(new QuickWin(g, m));
        }
        Collections.sort(out, new Comparator<QuickWin>() {
            public int compare(QuickWin a, QuickWin b) { return Double.compare(b.ach.pct, a.ach.pct); }
        });
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    /** Unfinished games with at most maxLeft achievements to go, fewest left first. */
    public static List<Game> almostThere(List<Game> games, int maxLeft, int limit) {
        List<Game> out = new ArrayList<>();
        for (Game g : games) if (g.total > 0 && !g.done() && g.total - g.collected <= maxLeft) out.add(g);
        Collections.sort(out, new Comparator<Game>() {
            public int compare(Game a, Game b) {
                int la = a.total - a.collected, lb = b.total - b.collected;
                if (la != lb) return la - lb;
                return Double.compare((double) b.collected / b.total, (double) a.collected / a.total);
            }
        });
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    /** Games with a known unlock time, newest first. */
    public static List<Game> recentUnlocks(List<Game> games, int limit) {
        List<Game> out = new ArrayList<>();
        for (Game g : games) if (g.lastUnlock > 0) out.add(g);
        Collections.sort(out, new Comparator<Game>() {
            public int compare(Game a, Game b) { return a.lastUnlock == b.lastUnlock ? 0 : (a.lastUnlock > b.lastUnlock ? -1 : 1); }
        });
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    public static List<Game> recentlyPlayed(List<Game> games, int limit) {
        List<Game> out = new ArrayList<>();
        for (Game g : games) if (g.lastPlayed > 0) out.add(g);
        Collections.sort(out, new Comparator<Game>() {
            public int compare(Game a, Game b) { return a.lastPlayed == b.lastPlayed ? 0 : (a.lastPlayed > b.lastPlayed ? -1 : 1); }
        });
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    /** One game in the Recently played strip: from Steam (last played) or RetroAchievements (last achievement earned). */
    public static final class Recent {
        public final boolean retro;
        public final int id;
        public final String name;
        public final int collected, total;
        public final long time;                 // unix seconds
        public final String icon, banner;       // RetroAchievements picture paths; empty for Steam
        Recent(boolean retro, int id, String name, int collected, int total, long time, String icon, String banner) {
            this.retro = retro; this.id = id; this.name = name; this.collected = collected; this.total = total; this.time = time; this.icon = icon; this.banner = banner;
        }
    }

    /** The newest games from both services together. A RetroAchievements game counts from the last achievement you earned in it, as RetroAchievements does not report play time. */
    public static List<Recent> recentGames(Store store, int limit) {
        List<Recent> out = new ArrayList<>();
        for (Game g : store.games()) if (g.lastPlayed > 0) out.add(new Recent(false, g.appid, g.name, g.collected, g.total, g.lastPlayed, "", ""));
        for (RetroGame g : store.retroGames()) if (g.lastAward > 0) out.add(new Recent(true, g.id, g.title, g.collected, g.total, g.lastAward, g.icon, g.banner));
        Collections.sort(out, new Comparator<Recent>() {
            public int compare(Recent a, Recent b) { return a.time == b.time ? 0 : (a.time > b.time ? -1 : 1); }
        });
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    public static final class Summary {
        public int games, done, collected, total;
        public double hours;
        public final java.util.Map<String, Integer> status = new java.util.LinkedHashMap<>();
    }

    public static Summary summary(List<Game> games, long nowSec, int idleDays) {
        Summary s = new Summary();
        for (String k : new String[]{"COMPLETED", "ACTIVE", "IDLE", "BACKLOG"}) s.status.put(k, 0);
        for (Game g : games) {
            s.games++;
            s.hours += g.hours;
            if (g.total > 0) { s.collected += g.collected; s.total += g.total; }
            if (g.done()) s.done++;
            String st = g.effectiveStatus(nowSec, idleDays);
            Integer n = s.status.get(st);
            s.status.put(st, n == null ? 1 : n + 1);
        }
        return s;
    }

    public static final class RetroSummary {
        public int games, collected, total, hardcore, mastered;
        public long pts = -1, ptsHc = -1;          // -1 until some game has been looked at closely
    }

    public static RetroSummary retroSummary(List<RetroGame> games) {
        RetroSummary s = new RetroSummary();
        for (RetroGame g : games) {
            s.games++;
            s.collected += g.collected; s.total += g.total; s.hardcore += g.hardcore;
            if (g.mastered()) s.mastered++;
            if (g.pts >= 0) s.pts = Math.max(0, s.pts) + g.pts;
            if (g.ptsHc >= 0) s.ptsHc = Math.max(0, s.ptsHc) + g.ptsHc;
        }
        return s;
    }
}
