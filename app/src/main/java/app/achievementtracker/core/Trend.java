package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.List;

/** One saved snapshot of your totals per day, so charts can show how everything grew over time. */
public final class Trend {
    private Trend() { }

    /** Series you can chart. */
    public static final String[][] SERIES = {{"steam", "Steam achievements"}, {"done", "Games finished"}, {"hours", "Hours played"}, {"ra", "Retro achievements"}, {"pts", "Retro points"}};

    public static final class Point {
        public final long day;
        public final long steam, done, hoursTenths, ra, raDone, pts;
        public Point(long day, long steam, long done, long hoursTenths, long ra, long raDone, long pts) {
            this.day = day; this.steam = steam; this.done = done; this.hoursTenths = hoursTenths; this.ra = ra; this.raDone = raDone; this.pts = pts;
        }
        public double value(String series) {
            switch (series) {
                case "done": return done + raDone;
                case "hours": return hoursTenths / 10.0;
                case "ra": return ra;
                case "pts": return pts;
                default: return steam;
            }
        }
    }

    private static final String KEY = "trend";
    private static final int MAX = 1500;

    public static List<Point> list(Store s) {
        List<Point> out = new ArrayList<>();
        try {
            for (Object x : Json.list(Json.parse(s.pref(KEY, "[]")))) {
                List<Object> p = Json.list(x);
                if (p.size() == 7) out.add(new Point(Json.lng(p.get(0), 0), Json.lng(p.get(1), 0), Json.lng(p.get(2), 0), Json.lng(p.get(3), 0), Json.lng(p.get(4), 0), Json.lng(p.get(5), 0), Json.lng(p.get(6), 0)));
            }
        } catch (IllegalArgumentException e) { out.clear(); }
        if (out.isEmpty()) {                       // the older one-number history gives the Steam line a head start
            for (History.Point h : History.list(s)) out.add(new Point(h.day, h.value, 0, 0, 0, 0, 0));
        }
        return out;
    }

    /** Saves today's totals, replacing an earlier snapshot from the same day. */
    public static void record(Store s, long nowMs, long tzMs) {
        long steam = 0, done = 0, ra = 0, raDone = 0, pts = 0;
        double hours = 0;
        boolean any = false;
        for (Game g : s.games()) { any = true; hours += g.hours; if (g.total > 0) steam += g.collected; if (g.done()) done++; }
        for (RetroGame g : s.retroGames()) { any = true; ra += g.collected; if (g.done()) raDone++; }
        pts = RaPoints.total(s, s.retroGames());
        if (!any) return;
        long day = History.epochDay(nowMs, tzMs);
        List<Point> l = list(s);
        if (!l.isEmpty() && l.get(l.size() - 1).day == day) l.remove(l.size() - 1);
        l.add(new Point(day, steam, done, Math.round(hours * 10), ra, raDone, pts));
        while (l.size() > MAX) l.remove(0);
        List<Object> raw = new ArrayList<>();
        for (Point p : l) { List<Object> r = new ArrayList<>(); r.add(p.day); r.add(p.steam); r.add(p.done); r.add(p.hoursTenths); r.add(p.ra); r.add(p.raDone); r.add(p.pts); raw.add(r); }
        s.setPref(KEY, Json.write(raw));
    }

    /** Replaces the whole saved history (used when it is rebuilt from earned dates). */
    public static void save(Store s, List<Point> l) {
        while (l.size() > MAX) l.remove(0);
        List<Object> raw = new ArrayList<>();
        for (Point p : l) { List<Object> r = new ArrayList<>(); r.add(p.day); r.add(p.steam); r.add(p.done); r.add(p.hoursTenths); r.add(p.ra); r.add(p.raDone); r.add(p.pts); raw.add(r); }
        s.setPref(KEY, Json.write(raw));
    }
}
