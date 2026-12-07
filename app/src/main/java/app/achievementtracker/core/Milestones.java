package app.achievementtracker.core;

/** The goals shown on the Overview. */
public final class Milestones {
    private Milestones() { }

    public static final long[] ACHIEVEMENTS = {100, 250, 500, 1000, 2500, 5000, 10000, 25000};
    public static final long[] COMPLETED = {1, 5, 10, 25, 50, 100, 250, 500};
    public static final long[] MASTERED = {1, 5, 10, 25, 50, 100};
    public static final long[] POINTS = {1000, 5000, 10000, 25000, 50000, 100000};
    public static final long[] HOURS = {100, 500, 1000, 2500, 5000, 10000};

    /** The goals already reached, smallest first. */
    public static long[] reached(long v, long[] th) {
        int n = 0;
        for (long t : th) if (v >= t) n++;
        long[] out = new long[n];
        for (int i = 0; i < n; i++) out[i] = th[i];
        return out;
    }

    /** The next goal, or -1 when every goal is reached. */
    public static long next(long v, long[] th) {
        for (long t : th) if (v < t) return t;
        return -1;
    }
}
