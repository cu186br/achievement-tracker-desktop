package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.LinkedHashMap;
import java.util.Map;

/** The numbers that badges, challenges and statistics are measured against. */
public final class Metrics {
    private Metrics() { }

    public static final String[][] LABELS = {
        {"ach", "Achievements (all)"}, {"steam_ach", "Steam achievements"}, {"ra_ach", "RetroAchievements achievements"},
        {"done", "Games finished (all)"}, {"steam_done", "Steam games finished"}, {"ra_mastered", "Retro games mastered"},
        {"hours", "Hours played"}, {"games", "Steam games owned"}, {"ra_points", "RetroAchievements points"},
        {"level", "Level (counting prestiges)"}, {"prestige", "Prestige"}, {"streak", "Daily challenge streak (days)"}};

    public static String label(String id) {
        for (String[] l : LABELS) if (l[0].equals(id)) return l[1];
        return id;
    }

    public static Map<String, Long> compute(Store store, long nowMs, long tzMs) {
        Map<String, Long> m = new LinkedHashMap<>();
        long steamAch = 0, steamDone = 0, games = 0;
        double hours = 0;
        for (Game g : store.games()) {
            games++;
            hours += g.hours;
            if (g.total > 0) steamAch += g.collected;
            if (g.done()) steamDone++;
        }
        long raAch = 0, raDone = 0, raMast = 0, raPts = 0;
        for (RetroGame g : store.retroGames()) {
            raAch += g.collected;
            if (g.done()) raDone++;
            if (g.mastered()) raMast++;
        }
        raPts = RaPoints.total(store, store.retroGames());
        m.put("steam_ach", steamAch);
        m.put("ra_ach", raAch);
        m.put("ach", steamAch + raAch);
        m.put("steam_done", steamDone);
        m.put("done", steamDone + raDone);
        m.put("ra_mastered", raMast);
        hours += OtherGames.totalSeconds(store) / 3600.0;       // games from outside Steam count too
        m.put("hours", (long) hours);
        m.put("games", games);
        m.put("ra_points", raPts);
        Xp.Profile xp = Xp.profile(store);
        m.put("level", (long) xp.absLevel);
        m.put("prestige", (long) xp.prestige);
        m.put("streak", (long) Challenges.streak(store, nowMs, tzMs));
        return m;
    }
}
