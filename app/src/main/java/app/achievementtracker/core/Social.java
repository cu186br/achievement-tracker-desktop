package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Friends: what you share with friends (the part that does not need the network). The connection to the friends server
 * is in the desktop program (Hub).
 */
public final class Social {
    private Social() { }

    // ---- settings -------------------------------------------------------------------------------

    public static String url(Store s) { return s.pref("soc_url", "").trim().replaceAll("/+$", ""); }
    public static boolean registered(Store s) { return !s.pref("soc_id", "").isEmpty() && !s.pref("soc_secret", "").isEmpty() && !url(s).isEmpty(); }
    public static boolean on(Store s) { return registered(s) && "1".equals(s.pref("soc_on", "0")); }

    /** What you share: any of overview, badges, goals, showcase (each on by default). */
    public static boolean shares(Store s, String part) { return !"0".equals(s.pref("soc_share_" + part, "1")); }
    
    // ---- what is shared -------------------------------------------------------------------------

    /** Your profile as the friends will see it. */
    public static Map<String, Object> snapshot(Store s, long nowMs, long tzMs) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", Showcase.profileName(s));
        m.put("at", nowMs / 1000);
        if (shares(s, "overview")) {
            Xp.Profile p = Xp.profile(s);
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("level", (long) p.level); o.put("prestige", (long) p.prestige); o.put("title", p.title); o.put("xp", p.xp); o.put("total", p.total);
            Map<String, Object> stats = new LinkedHashMap<>();
            for (Map.Entry<String, Long> e : Metrics.compute(s, nowMs, tzMs).entrySet()) stats.put(e.getKey(), e.getValue());
            o.put("stats", stats);
            String av = s.pref("steam_avatar", "");
            if (av.startsWith("https://")) o.put("avatar", av);
            m.put("overview", o);
        }
        if (shares(s, "playing") && NowPlaying.app(s) > 0) {
            Map<String, Object> pl = new LinkedHashMap<>();
            pl.put("app", (long) NowPlaying.app(s)); pl.put("name", NowPlaying.name(s)); pl.put("since", NowPlaying.since(s));
            m.put("playing", pl);
        }
        if (shares(s, "badges")) {
            List<Object> l = new ArrayList<>();
            for (Badges.Badge b : Badges.all(s, nowMs, tzMs)) {
                Map<String, Object> x = new LinkedHashMap<>();
                x.put("name", b.name); x.put("desc", b.desc); x.put("color", b.color); x.put("earned", b.earned); x.put("value", b.value); x.put("at", b.at);
                l.add(x);
            }
            m.put("badges", l);
        }
        if (shares(s, "goals")) {
            List<Object> l = new ArrayList<>();
            for (Extras.Goal g : Extras.goals(s)) {
                Map<String, Object> x = new LinkedHashMap<>();
                x.put("title", Extras.title(s, g)); x.put("target", g.target); x.put("progress", Math.min(g.target, Extras.progress(s, g, nowMs, tzMs)));
                l.add(x);
            }
            m.put("goals", l);
        }
        if (shares(s, "showcase")) {
            List<Object> l = new ArrayList<>();
            for (Showcase.Item it : Showcase.items(s, nowMs, tzMs)) {
                Map<String, Object> x = new LinkedHashMap<>();
                x.put("type", it.type); x.put("title", it.title); x.put("subtitle", it.subtitle); x.put("color", it.color);
                if (it.image.startsWith("https://")) x.put("image", it.image);
                l.add(x);
            }
            m.put("showcase", l);
            java.util.Set<String> off = new java.util.HashSet<>();
            for (String id : s.pref("profile_hidden", "").split(",")) off.add(id.trim());
            if (!off.contains("rare")) m.put("rare", achievements(AchShowcase.rarest(s, 3)));              // the achievement cards, when they are on your profile
            if (!off.contains("achshow")) m.put("ach", achievements(AchShowcase.chosen(s)));
        }
        return m;
    }

    private static List<Object> achievements(List<Showcase.Item> items) {
        List<Object> l = new ArrayList<>();
        for (Showcase.Item it : items) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("title", it.title); x.put("subtitle", it.subtitle); x.put("desc", it.desc);
            if (it.icon.startsWith("https://")) x.put("icon", it.icon);
            l.add(x);
        }
        return l;
    }
}
