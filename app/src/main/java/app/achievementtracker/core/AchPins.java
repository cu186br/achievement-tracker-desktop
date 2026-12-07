package app.achievementtracker.core;

import app.achievementtracker.core.Models.Missing;

import java.util.ArrayList;
import java.util.List;

/**
 * Achievements you have not earned yet that you pinned from the Sheet view. They show on the Goals card until you earn them
 * (a pin disappears by itself once the achievement leaves the missing list). A pin is "key|name"; key is the Steam appid, or minus the RetroAchievements game id.
 */
public final class AchPins {
    private AchPins() { }

    public static final class Pin {
        public final int key;
        public final String game;
        public final Missing ach;
        Pin(int key, String game, Missing ach) { this.key = key; this.game = game; this.ach = ach; }
    }

    private static int indexOf(List<Extras.Goal> goals, int key, String name) {
        for (int i = 0; i < goals.size(); i++) if (goals.get(i).isPin() && goals.get(i).appid == key && goals.get(i).name.equals(name)) return i;
        return -1;
    }

    public static boolean has(Store s, int key, String name) { return indexOf(Extras.goals(s), key, name) >= 0; }

    /** Pins (adds a goal to earn it) or unpins (removes that goal); true when it is pinned now. */
    public static boolean toggle(Store s, int key, String name) {
        List<Extras.Goal> goals = Extras.goals(s);
        int i = indexOf(goals, key, name);
        if (i >= 0) goals.remove(i); else goals.add(new Extras.Goal("pin", 1, key, name));
        Extras.saveGoals(s, goals);
        return i < 0;
    }

    /** The pinned achievements that are still missing. */
    public static List<Pin> list(Store s) {
        List<Pin> out = new ArrayList<>();
        for (Extras.Goal g : Extras.goals(s)) {
            if (!g.isPin()) continue;
            for (Missing m : s.missing(g.appid)) if (m.name.equals(g.name)) { out.add(new Pin(g.appid, "", m)); break; }
        }
        return out;
    }
}
