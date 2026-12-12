package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Decides who sees the Developer tools. Two steps. The 17-digit Steam ID (the one you typed in Settings, or the one the program found
 * from your profile name) is hashed; only when that hash is in devusers.txt does Settings show a password box. Entering the right
 * password there turns the Developer tools menu on for that computer. Only hashes are
 * kept, so the list does not give the names away. This keeps the menu from casual users; it is not protection against someone
 * who edits the program.
 */
final class DevAccess {
    private DevAccess() { }

    static String hash(String name) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(name.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    private static Set<String> allowedHashes() {
        Set<String> out = new HashSet<>();
        try (InputStream in = DevAccess.class.getResourceAsStream("/devusers.txt")) {
            if (in == null) return out;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                line = line.trim().toLowerCase(Locale.ROOT);
                if (line.length() == 64 && line.matches("[0-9a-f]+")) out.add(line);
            }
        } catch (Exception e) { /* nobody is allowed */ }
        return out;
    }

    /** The password, stored only as a hash. */
    private static final String PASSWORD_HASH = hash("at-dev|devmode");

    /** This account's 17-digit Steam ID: what was typed in Settings if it is one, otherwise the one found from the profile name. */
    static String steamId(Store s) {
        String typed = fromText(s.pref("steam", ""));
        if (!typed.isEmpty()) return typed;
        String found = s.pref("steam_id", "").trim();
        return found.matches("\\d{17}") ? found : "";
    }

    /** A 17-digit ID from what was typed: the bare number, or a steamcommunity.com/profiles/... link. "" if there is none. */
    static String fromText(String text) {
        if (text == null) return "";
        String t = text.trim();
        if (t.matches("\\d{17}")) return t;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/profiles/(\\d{17})").matcher(t);
        return m.find() ? m.group(1) : "";
    }

    /** What to give Steam to look the ID up: the profile name, taken out of a steamcommunity.com/id/... link if one was pasted. */
    static String vanityOf(String text) {
        String t = text == null ? "" : text.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/id/([^/?#\\s]+)").matcher(t);
        return m.find() ? m.group(1) : t;
    }

    /**
     * On startup: when no 17-digit ID is typed, asks Steam for it in the background and remembers it, so the check
     * works from the first launch and does not wait for an update. Calls done on the Swing thread if the ID changed.
     */
    static void lookUp(final Store s, final Runnable done) {
        if (!fromText(s.pref("steam", "")).isEmpty()) return;
        final String name = vanityOf(s.pref("steam", ""));
        final String key = s.pref("key", "").trim();
        if (name.isEmpty() || key.isEmpty()) return;
        Thread th = new Thread(() -> {
            try {
                String id = new app.achievementtracker.core.SteamClient(new DesktopHttp(), key, name).resolveId();
                if (id != null && id.matches("\\d{17}") && !id.equals(s.pref("steam_id", ""))) {
                    s.setPref("steam_id", id);
                    if (done != null) javax.swing.SwingUtilities.invokeLater(done);
                }
            } catch (Exception e) { /* offline or a wrong name: the saved ID, if any, stays in use */ }
        }, "dev-id-lookup");
        th.setDaemon(true);
        th.start();
    }

    /** True when the Steam ID is on the list: this is what shows the password box in Settings. */
    static boolean idAllowed(Store s) {
        String id = steamId(s);
        return !id.isEmpty() && allowedHashes().contains(hash(id));
    }

    private static String token(Store s) { return hash(steamId(s) + "|" + PASSWORD_HASH); }

    /** True when the name is on the list and the password has been entered on this computer. */
    static boolean allowed(Store s) { return idAllowed(s) && token(s).equals(s.pref("dev_ok", "")); }

    /** Checks the password; on success remembers it for this Steam ID. */
    static boolean unlock(Store s, String password) {
        if (!idAllowed(s) || !hash("at-dev|" + password).equals(PASSWORD_HASH)) return false;
        s.setPref("dev_ok", token(s));
        return true;
    }

    static void lock(Store s) { s.setPref("dev_ok", ""); }
}
