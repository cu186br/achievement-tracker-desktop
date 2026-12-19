package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.List;

/**
 * Experience points and levels. Your XP is worked out from your data, so it can never get out of step:
 * 10 per Steam achievement, 100 per game finished, 1 per 2 hours played, 10 per RetroAchievements achievement
 * (+5 more in hardcore), 100 per retro game completed (+150 more when mastered), plus any bonus earned from
 * daily challenges and badges. Levels stop at 100; from there you can prestige, which starts the levels again
 * (a prestige star is added) while keeping everything you earned.
 */
public final class Xp {
    private Xp() { }

    public static final int MAX_LEVEL = 100;

    public static final class Profile {
        public long xp;                       // XP since your last prestige (all of it, if you never prestiged)
        public long total, base, bonus;       // all-time XP; the part worked out from your data; the part from challenges and badges
        public int level;                     // 1..MAX_LEVEL within the current prestige
        public int prestige;                  // how many times you have prestiged
        public int absLevel;                  // levels climbed in all, counting every prestige (for badges and alerts)
        public boolean maxed;                 // at MAX_LEVEL: ready to prestige
        public long levelStart, levelEnd;     // XP at the start of this level and at the start of the next
        public double frac;                   // 0..1 through this level
        public String title;
        public long toNext() { return maxed ? 0 : Math.max(0, levelEnd - xp); }
    }

    /** Total XP needed to reach a level: level 1 at 0, level 2 at 100, level 3 at 300, level 4 at 600, ... */
    public static long forLevel(int level) { return level <= 1 ? 0 : 50L * level * (level - 1); }

    /** The level for XP earned in this prestige, never above MAX_LEVEL. */
    public static int levelFor(long xp) {
        return Math.min(MAX_LEVEL, rawLevel(xp));
    }

    private static int rawLevel(long xp) {
        int l = Math.max(1, (int) ((1 + Math.sqrt(1 + 4.0 * Math.max(0, xp) / 50.0)) / 2));
        while (forLevel(l + 1) <= xp) l++;
        while (l > 1 && forLevel(l) > xp) l--;
        return l;
    }

    private static final int[] TITLE_AT = {1, 5, 10, 15, 20, 30, 40, 50, 75, 100};
    private static final String[] TITLES = {"Newcomer", "Rookie", "Collector", "Hunter", "Veteran", "Expert", "Master", "Legend", "Mythic", "Immortal"};

    /** Which title (0 for Newcomer up to 9 for Immortal) a level has. */
    public static int titleIndex(int level) {
        int t = 0;
        for (int i = 0; i < TITLE_AT.length; i++) if (level >= TITLE_AT[i]) t = i;
        return t;
    }

    public static String title(int level) {
        String t = TITLES[0];
        for (int i = 0; i < TITLE_AT.length; i++) if (level >= TITLE_AT[i]) t = TITLES[i];
        return t;
    }

    public static long base(Store store) {
        long xp = 0;
        List<Game> games = store.games();
        double hours = 0;
        for (Game g : games) {
            hours += g.hours;
            if (g.total > 0) xp += g.collected * 10L;
            if (g.done()) xp += 100;
        }
        xp += (long) (hours / 2);
        for (RetroGame g : store.retroGames()) {
            xp += g.collected * 10L + g.hardcore * 5L;
            if (g.mastered()) xp += 250;
            else if (g.done()) xp += 100;
        }
        return xp;
    }

    public static long bonus(Store store) {
        try { return Long.parseLong(store.pref("xp_bonus", "0")); } catch (NumberFormatException e) { return 0; }
    }

    public static void addBonus(Store store, long amount) { store.setPref("xp_bonus", String.valueOf(bonus(store) + amount)); }

    public static int prestige(Store store) {
        try { return Math.max(0, Integer.parseInt(store.pref("prestige", "0"))); } catch (NumberFormatException e) { return 0; }
    }

    private static long prestigeBase(Store store) {
        try { return Math.max(0, Long.parseLong(store.pref("prestige_base", "0"))); } catch (NumberFormatException e) { return 0; }
    }

    /** Bronze, Silver, Gold, Platinum, Diamond, then Mythic. Empty before the first prestige. */
    public static String prestigeName(int n) {
        if (n <= 0) return "";
        String[] names = {"Bronze", "Silver", "Gold", "Platinum", "Diamond"};
        return n <= names.length ? names[n - 1] : "Mythic";
    }

    public static boolean canPrestige(Store store) { return profile(store).maxed; }

    /** Starts the next prestige: your level goes back to 1, everything you have earned stays. Returns the new prestige, or -1 if not at the top yet. */
    public static int prestigeNow(Store store) {
        Profile p = profile(store);
        if (!p.maxed) return -1;
        store.setPref("prestige_base", String.valueOf(p.total));
        store.setPref("prestige", String.valueOf(p.prestige + 1));
        return p.prestige + 1;
    }

    public static Profile profile(Store store) {
        Profile p = new Profile();
        p.base = base(store);
        p.bonus = bonus(store);
        p.total = p.base + p.bonus;
        p.prestige = prestige(store);
        long since = prestigeBase(store);
        p.xp = Math.max(0, p.total - since);
        p.level = levelFor(p.xp);
        p.maxed = p.level >= MAX_LEVEL;
        p.absLevel = p.prestige * MAX_LEVEL + p.level;
        p.levelStart = forLevel(p.level);
        p.levelEnd = p.maxed ? p.levelStart : forLevel(p.level + 1);
        p.frac = p.maxed ? 1.0 : (double) (p.xp - p.levelStart) / (p.levelEnd - p.levelStart);
        p.title = title(p.level);
        return p;
    }
}
