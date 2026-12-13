package app.achievementtracker.core;

/** The Steam game being played right now, and the time spent in each one while this program is open. Kept in preferences. */
public final class NowPlaying {
    private NowPlaying() { }

    public static int app(Store s) { try { return Integer.parseInt(s.pref("np_app", "0")); } catch (NumberFormatException e) { return 0; } }
    public static String name(Store s) { return s.pref("np_name", ""); }
    public static long since(Store s) { try { return Long.parseLong(s.pref("np_since", "0")); } catch (NumberFormatException e) { return 0; } }

    /** Seconds this program has watched you play a game. */
    public static long seconds(Store s, int appid) { try { return Long.parseLong(s.pref("np_time_" + appid, "0")); } catch (NumberFormatException e) { return 0; } }

    /** A name for the game: the one in your list, else the one Steam gave, else the number. */
    public static String title(Store s, int appid, String given) {
        Models.Game g = s.game(appid);
        if (g != null && g.name != null && !g.name.isEmpty()) return g.name;
        return given != null && !given.isEmpty() ? given : "App " + appid;
    }

    /**
     * Records what is running (appid 0 = nothing). The seconds since the last check go to the game that was running.
     * Returns true when the game changed (started, stopped or switched).
     */
    public static boolean tick(Store s, int appid, String name, long elapsedSec, long nowSec) {
        int cur = app(s);
        if (cur > 0 && elapsedSec > 0 && appid == cur) s.setPref("np_time_" + cur, String.valueOf(seconds(s, cur) + Math.min(elapsedSec, 120)));
        if (appid == cur) return false;
        if (cur > 0 && elapsedSec > 0) s.setPref("np_time_" + cur, String.valueOf(seconds(s, cur) + Math.min(elapsedSec, 120) / 2));   // the last stretch before it closed, roughly half a check
        s.setPref("np_app", String.valueOf(Math.max(0, appid)));
        s.setPref("np_name", appid > 0 ? title(s, appid, name) : "");
        s.setPref("np_since", appid > 0 ? String.valueOf(nowSec) : "0");
        return true;
    }

    /** Reads the running game's number out of the text `reg query` prints (a hexadecimal value such as 0x1b8), 0 if none. */
    public static int parseRegistry(String text) {
        if (text == null) return 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("RunningAppID\\s+REG_DWORD\\s+0x([0-9a-fA-F]+)").matcher(text);
        if (!m.find()) return 0;
        try { return (int) Long.parseLong(m.group(1), 16); } catch (NumberFormatException e) { return 0; }
    }

    /** Linux: Steam keeps the same value in ~/.steam/registry.vdf as  "RunningAppID"  "440". Returns the number, or -1 when the file has no such line. */
    public static int parseVdf(String text) {
        if (text == null) return -1;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"RunningAppID\"\\s+\"(\\d+)\"").matcher(text);
        if (!m.find()) return -1;
        try { return (int) Long.parseLong(m.group(1)); } catch (NumberFormatException e) { return -1; }
    }

    public static boolean registryHasValue(String text) { return text != null && text.contains("RunningAppID"); }
}
