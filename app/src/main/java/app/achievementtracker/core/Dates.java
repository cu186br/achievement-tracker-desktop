package app.achievementtracker.core;

/** Reads the date formats RetroAchievements uses, without java.time (not available on older phones). */
public final class Dates {
    private Dates() { }

    /** "2022-07-26T23:56:15+00:00" or "2022-07-26 23:56:15" (taken as UTC) to unix seconds; 0 if it cannot be read. */
    public static long parse(String s) {
        if (s == null || s.length() < 19) return 0;
        try {
            long y = Long.parseLong(s.substring(0, 4)), m = Long.parseLong(s.substring(5, 7)), d = Long.parseLong(s.substring(8, 10));
            long h = Long.parseLong(s.substring(11, 13)), mi = Long.parseLong(s.substring(14, 16)), se = Long.parseLong(s.substring(17, 19));
            long offset = 0;
            if (s.length() >= 25 && (s.charAt(19) == '+' || s.charAt(19) == '-')) {
                long oh = Long.parseLong(s.substring(20, 22)), om = Long.parseLong(s.substring(23, 25));
                offset = (oh * 3600 + om * 60) * (s.charAt(19) == '-' ? -1 : 1);
            }
            return daysFromCivil(y, m, d) * 86400 + h * 3600 + mi * 60 + se - offset;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static long daysFromCivil(long y, long m, long d) {
        y -= m <= 2 ? 1 : 0;
        long era = Math.floorDiv(y, 400);
        long yoe = y - era * 400;
        long doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }
}
