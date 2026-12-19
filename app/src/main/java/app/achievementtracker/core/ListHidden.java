package app.achievementtracker.core;

import java.util.LinkedHashSet;
import java.util.Set;

/** Games you chose to hide from a list, kept as a comma separated list of app ids in one setting. */
public final class ListHidden {
    private ListHidden() { }

    public static Set<Integer> get(Store s, String key) {
        Set<Integer> out = new LinkedHashSet<>();
        for (String p : s.pref(key, "").split(",")) {
            try { if (!p.trim().isEmpty()) out.add(Integer.parseInt(p.trim())); } catch (NumberFormatException e) { /* skip */ }
        }
        return out;
    }

    public static void set(Store s, String key, int appid, boolean hide) {
        Set<Integer> h = get(s, key);
        if (hide) h.add(appid); else h.remove(appid);
        StringBuilder sb = new StringBuilder();
        for (int id : h) sb.append(sb.length() == 0 ? "" : ",").append(id);
        s.setPref(key, sb.toString());
    }
}
