package app.achievementtracker.core;

import java.util.LinkedHashSet;
import java.util.Set;

/** To buy games you chose to hide: they are left out of the list (unless shown) and never trigger a sale post. Kept as a list of app ids in one setting. */
public final class BuyHidden {
    private BuyHidden() { }

    private static final String KEY = "buy_hidden";

    public static Set<Integer> get(Store s) {
        Set<Integer> out = new LinkedHashSet<>();
        for (String p : s.pref(KEY, "").split(",")) {
            try { if (!p.trim().isEmpty()) out.add(Integer.parseInt(p.trim())); } catch (NumberFormatException e) { /* skip */ }
        }
        return out;
    }

    public static void set(Store s, int appid, boolean hide) {
        Set<Integer> h = get(s);
        if (hide) h.add(appid); else h.remove(appid);
        StringBuilder sb = new StringBuilder();
        for (int id : h) sb.append(sb.length() == 0 ? "" : ",").append(id);
        s.setPref(KEY, sb.toString());
    }
}
