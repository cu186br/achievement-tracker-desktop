package app.achievementtracker.core;

import app.achievementtracker.core.Models.RetroGame;

import java.util.List;

/**
 * One answer to "how many RetroAchievements points do I have". The totals RetroAchievements keeps for your account (hardcore and
 * softcore, saved at the end of every update) are used when known, so the number matches the site. Until then it is the sum over
 * the games the app has looked at closely; a game it has not looked at yet counts as nothing, never as minus one.
 */
public final class RaPoints {
    private RaPoints() { }

    private static long pref(Store s, String key) {
        try { return Long.parseLong(s.pref(key, "-1")); } catch (NumberFormatException e) { return -1; }
    }

    public static long hardcore(Store s, List<RetroGame> games) {
        long acct = pref(s, "ra_pts_hc");
        if (acct >= 0) return acct;
        long sum = 0;
        for (RetroGame g : games) if (g.ptsHc > 0) sum += g.ptsHc;
        return sum;
    }

    public static long softcore(Store s, List<RetroGame> games) {
        long acct = pref(s, "ra_pts_sc");
        if (acct >= 0) return acct;
        long sum = 0;
        for (RetroGame g : games) if (g.pts > 0) sum += g.pts - Math.max(0, g.ptsHc);
        return sum;
    }

    /** Hardcore plus softcore: every point you have earned. */
    public static long total(Store s, List<RetroGame> games) { return hardcore(s, games) + softcore(s, games); }

    /** True once at least one game's points, or the account totals, are known. */
    public static boolean known(Store s, List<RetroGame> games) {
        if (pref(s, "ra_pts_hc") >= 0 || pref(s, "ra_pts_sc") >= 0) return true;
        for (RetroGame g : games) if (g.pts >= 0) return true;
        return false;
    }
}
