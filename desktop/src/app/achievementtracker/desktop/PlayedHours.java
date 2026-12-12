package app.achievementtracker.desktop;

import app.achievementtracker.core.*;
import app.achievementtracker.core.Models.*;
import java.awt.Component;

/**
 * Lets you type in the hours you already played where no tracker can count them: a Family Sharing game (Steam does not report those for you)
 * and a RetroAchievements game (the site keeps no play time). Used by the list's right-click menu and by the game's info sheet.
 */
final class PlayedHours {
    private PlayedHours() { }

    /** True for the games this can be used on: a Steam game you only borrow, or any RetroAchievements game. */
    static boolean allowed(Store store, String kind, int key) {
        return kind.equals("retro") || kind.equals("steam") && Shared.is(store, key);
    }

    /** The hours now on record for the game. */
    static double current(Store store, String kind, int key) {
        if (kind.equals("retro")) return ManualHours.retro(store, key);
        Game g = store.game(key);
        return g == null ? 0 : g.hours;
    }

    /** Asks for the hours and stores them. Returns true when something was saved, so the caller can redraw. */
    static boolean edit(Component parent, Store store, String kind, int key, String name) {
        double now = current(store, kind, key);
        String initial = now > 0 ? (now == Math.rint(now) ? String.valueOf((long) now) : String.format(java.util.Locale.ROOT, "%.1f", now)) : "";
        String t = Sheet.ask(parent, "Played hours", "How many hours have you played " + name + "? You can type 12, 12.5, 12h 30m or 12:30. Type 0 to clear them.", initial, "Save");
        if (t == null) return false;
        double h = ManualHours.parse(t);
        if (h < 0) { Sheet.confirm(parent, "That is not a number of hours. Nothing was changed.", "OK", "OK"); return false; }
        if (kind.equals("retro")) ManualHours.setRetro(store, key, h);
        else {
            Game g = store.game(key);
            if (g == null) return false;
            g.hours = Math.round(h * 10) / 10.0;
            store.saveGame(g);
        }
        return true;
    }
}
