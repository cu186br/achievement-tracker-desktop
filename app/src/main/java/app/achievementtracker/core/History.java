package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.List;

/** One saved total per day, for the progress chart and "this week". Days are whole days since 1970. */
public final class History {
    private History() { }

    public static final class Point {
        public final long day;
        public final long value;
        public Point(long day, long value) { this.day = day; this.value = value; }
    }

    private static final String KEY = "history";
    private static final int MAX = 800;

    public static long epochDay(long nowMs, long zoneOffsetMs) { return Math.floorDiv(nowMs + zoneOffsetMs, 86400000L); }

    public static List<Point> list(Store store) {
        List<Point> out = new ArrayList<>();
        try {
            for (Object x : Json.list(Json.parse(store.pref(KEY, "[]")))) {
                List<Object> p = Json.list(x);
                if (p.size() == 2) out.add(new Point(Json.lng(p.get(0), 0), Json.lng(p.get(1), 0)));
            }
        } catch (IllegalArgumentException e) { out.clear(); }
        return out;
    }

    /** Saves today's total, replacing an earlier value from the same day. */
    public static void record(Store store, long day, long value) {
        List<Point> l = list(store);
        if (!l.isEmpty() && l.get(l.size() - 1).day == day) l.remove(l.size() - 1);
        l.add(new Point(day, value));
        while (l.size() > MAX) l.remove(0);
        List<Object> raw = new ArrayList<>();
        for (Point p : l) { List<Object> pair = new ArrayList<>(); pair.add(p.day); pair.add(p.value); raw.add(pair); }
        store.setPref(KEY, Json.write(raw));
    }

    /** Replaces the whole saved list. */
    public static void save(Store store, List<Point> l) {
        while (l.size() > MAX) l.remove(0);
        List<Object> raw = new ArrayList<>();
        for (Point p : l) { List<Object> pair = new ArrayList<>(); pair.add(p.day); pair.add(p.value); raw.add(pair); }
        store.setPref(KEY, Json.write(raw));
    }

    /** Achievements gained over the last 7 days, or null when there is no saved total that old. */
    public static Long weekDelta(List<Point> h, long today, long current) {
        Point base = null;
        for (Point p : h) if (p.day <= today - 7) base = p;
        return base == null ? null : Long.valueOf(current - base.value);
    }

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    public static String label(long epochDay) {
        long z = epochDay + 719468;
        long era = Math.floorDiv(z, 146097);
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        long d = doy - (153 * mp + 2) / 5 + 1;
        long m = mp < 10 ? mp + 3 : mp - 9;
        return MONTHS[(int) m - 1] + " " + d;
    }
}
