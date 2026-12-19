package app.achievementtracker.core;

/** The Steam game being played right now, and the time spent in each one while this program is open. Kept in preferences. */
public final class NowPlaying {
    private NowPlaying() { }

    public static int app(Store s) { try { return Integer.parseInt(s.pref("np_app", "0")); } catch (NumberFormatException e) { return 0; } }
    public static String name(Store s) { return s.pref("np_name", ""); }
    public static long since(Store s) { try { return Long.parseLong(s.pref("np_since", "0")); } catch (NumberFormatException e) { return 0; } }

    /** Seconds this program has watched you play a game. */
    public static long seconds(Store s, int appid) { try { return Long.parseLong(s.pref("np_time_" + appid, "0")); } catch (NumberFormatException e) { return 0; } }

    /** The game's name out of a store page answer ({"440":{"success":true,"data":{"name":"Team Fortress 2",...}}}), "" if there is none. */
    public static String parseStoreName(String json, int appid) {
        if (json == null) return "";
        int at = json.indexOf("\"" + appid + "\"");
        if (at < 0 || !json.substring(at).matches("(?s)^\"\\d+\"\\s*:\\s*\\{\\s*\"success\"\\s*:\\s*true.*")) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json.substring(at));
        if (!m.find()) return "";
        return m.group(1).replace("\\\"", "\"").replace("\\/", "/").replace("\\u2122", "\u2122").replace("\\u00ae", "\u00ae").replace("\\\\", "\\").trim();
    }

    /** The game's name out of a Steam appmanifest_N.acf file ("name"  "Portal 2"), "" if there is none. */
    public static String parseManifestName(String acf) {
        if (acf == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"name\"\\s+\"([^\"]*)\"").matcher(acf);
        return m.find() ? m.group(1).trim() : "";
    }

    /** A name worked out earlier for a game that is not in your list (for example one shared with you by family sharing). */
    public static String learned(Store s, int appid) { return s.pref("np_known_" + appid, ""); }
    public static void learn(Store s, int appid, String name) { if (name != null && !name.isEmpty()) s.setPref("np_known_" + appid, name); }

    /** A name for the game: the one in your list, else the one Steam gave, else the number. */
    public static String title(Store s, int appid, String given) {
        Models.Game g = s.game(appid);
        if (g != null && g.name != null && !g.name.isEmpty()) return g.name;
        if (given != null && !given.isEmpty() && !given.matches("App \\d+")) return given;
        String k = learned(s, appid);
        return k.isEmpty() ? "App " + appid : k;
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
