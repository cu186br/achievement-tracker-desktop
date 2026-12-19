package app.achievementtracker.core;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Hours you played that no tracker could count: RetroAchievements games (the site keeps no play time) and Family Sharing games (Steam does not
 * report them for you). They are kept as one preference, "id=hours" pairs, so every kind of store saves them without a new field.
 */
public final class ManualHours {
    private ManualHours() { }

    private static final String KEY = "retro_hours";
    /** The most that can be typed, so a slip of the finger cannot put a silly number in the totals. */
    public static final double MAX = 100000;

    private static Map<Integer, Double> all(Store s) {
        Map<Integer, Double> out = new LinkedHashMap<>();
        for (String p : s.pref(KEY, "").split(",")) {
            int eq = p.indexOf('=');
            if (eq < 1) continue;
            try { out.put(Integer.parseInt(p.substring(0, eq).trim()), Double.parseDouble(p.substring(eq + 1).trim())); } catch (NumberFormatException e) { /* skip a damaged pair */ }
        }
        return out;
    }

    /** The hours set by hand for a RetroAchievements game (its site id), or 0 when none were set. */
    public static double retro(Store s, int id) {
        Double h = all(s).get(id);
        return h == null || h.isNaN() || h < 0 ? 0 : h;
    }

    /** Every RetroAchievements game's hours added up, for the totals. */
    public static double retroTotal(Store s) {
        double sum = 0;
        for (double h : all(s).values()) if (!Double.isNaN(h) && h > 0) sum += h;
        return sum;
    }

    /** Sets (or, with 0 or less, clears) the hours for a RetroAchievements game. */
    public static void setRetro(Store s, int id, double hours) {
        Map<Integer, Double> m = all(s);
        if (hours > 0) m.put(id, Math.min(MAX, Math.round(hours * 10) / 10.0)); else m.remove(id);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, Double> e : m.entrySet()) { if (sb.length() > 0) sb.append(','); sb.append(e.getKey()).append('=').append(String.format(Locale.ROOT, "%.1f", e.getValue())); }
        s.setPref(KEY, sb.toString());
    }

    /**
     * Reads hours typed by hand: "12", "12.5", "12,5", "12h", "12h 30m", "12:30" or "90m". Returns -1 when it is not a number of hours
     * (so 0 means "none" and can be typed to clear them).
     */
    public static double parse(String text) {
        if (text == null) return -1;
        String t = text.trim().toLowerCase(Locale.ROOT).replace(',', '.');
        if (t.isEmpty()) return -1;
        try {
            java.util.regex.Matcher c = java.util.regex.Pattern.compile("(\\d+):(\\d{1,2})").matcher(t);
            if (c.matches()) return check(Integer.parseInt(c.group(1)) + Integer.parseInt(c.group(2)) / 60.0);
            java.util.regex.Matcher hm = java.util.regex.Pattern.compile("(?:(\\d+(?:\\.\\d+)?)\\s*h(?:ours?|rs?)?)?\\s*(?:(\\d+)\\s*m(?:in(?:ute)?s?)?)?").matcher(t);
            if (hm.matches() && (hm.group(1) != null || hm.group(2) != null)) {
                return check((hm.group(1) == null ? 0 : Double.parseDouble(hm.group(1))) + (hm.group(2) == null ? 0 : Integer.parseInt(hm.group(2)) / 60.0));
            }
            return check(Double.parseDouble(t));
        } catch (NumberFormatException e) { return -1; }
    }

    private static double check(double h) { return Double.isNaN(h) || Double.isInfinite(h) || h < 0 || h > MAX ? -1 : h; }
}
