package app.achievementtracker.core;

import java.util.LinkedHashSet;
import java.util.Set;

/** Games you can play through Steam Family Sharing. Steam does not list them in your library, so they are added by AppID and kept here. */
public final class Shared {
    private Shared() { }

    public static Set<Integer> all(Store s) {
        Set<Integer> out = new LinkedHashSet<>();
        for (String p : s.pref("shared_games", "").split(",")) {
            try { if (!p.trim().isEmpty()) out.add(Integer.parseInt(p.trim())); } catch (NumberFormatException e) { /* skip */ }
        }
        return out;
    }

    public static boolean is(Store s, int appid) { return all(s).contains(appid); }

    private static void save(Store s, Set<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int id : ids) { if (sb.length() > 0) sb.append(','); sb.append(id); }
        s.setPref("shared_games", sb.toString());
    }

    public static void add(Store s, int appid) { Set<Integer> a = all(s); if (a.add(appid)) save(s, a); }

    public static void remove(Store s, int appid) { Set<Integer> a = all(s); if (a.remove(appid)) save(s, a); }

    /** Reads an AppID typed by hand: digits, or a Steam store link that contains /app/<digits>. 0 if it is neither. */
    public static int parseAppId(String text) {
        if (text == null) return 0;
        String t = text.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/app/(\\d{1,9})").matcher(t);
        if (m.find()) return Integer.parseInt(m.group(1));
        if (t.matches("\\d{1,9}")) return Integer.parseInt(t);
        return 0;
    }
}
