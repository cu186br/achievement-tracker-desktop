package app.achievementtracker.desktop;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;

/** Opens a game's store page in the Steam app when Steam is installed, and in the browser when it is not. */
final class SteamLink {
    private SteamLink() { }

    private static Boolean installed;

    static synchronized boolean steamInstalled() {
        if (installed == null) installed = detect();
        return installed;
    }

    /** True when the registry key exists and has a value. */
    private static boolean regHas(String... args) {
        try {
            String[] cmd = new String[args.length + 2];
            cmd[0] = "reg"; cmd[1] = "query";
            System.arraycopy(args, 0, cmd, 2, args.length);
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            try (java.io.InputStream in = p.getInputStream()) { while ((n = in.read(buf)) > 0) out.write(buf, 0, n); }
            return p.waitFor() == 0 && out.toString().contains("REG_");
        } catch (Exception e) { return false; }
    }

    private static boolean detect() {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            if (os.contains("win")) {
                if (regHas("HKEY_CLASSES_ROOT\\steam\\shell\\open\\command", "/ve")) return true;       // the steam:// address is registered
                if (regHas("HKEY_CURRENT_USER\\Software\\Valve\\Steam", "/v", "SteamPath")) return true;
                if (regHas("HKEY_LOCAL_MACHINE\\SOFTWARE\\WOW6432Node\\Valve\\Steam", "/v", "InstallPath")) return true;
                if (regHas("HKEY_LOCAL_MACHINE\\SOFTWARE\\Valve\\Steam", "/v", "InstallPath")) return true;
                for (String var : new String[]{"ProgramFiles(x86)", "ProgramFiles"}) {
                    String base = System.getenv(var);
                    if (base != null && new File(base, "Steam\\steam.exe").exists()) return true;
                }
                return new File("C:\\Steam\\steam.exe").exists();
            }
            String home = System.getProperty("user.home", "");
            if (os.contains("mac")) return new File("/Applications/Steam.app").exists() || new File(home, "Applications/Steam.app").exists();
            return new File(home, ".steam").isDirectory() || new File(home, ".local/share/Steam").isDirectory() || new File("/usr/bin/steam").exists();
        } catch (Exception e) { return false; }
    }

    private static void browse(String url) {
        try { Desktop.getDesktop().browse(new URI(url)); } catch (Exception e) { /* no browser available */ }
    }

    /** The community hub of one game, inside Steam when it is installed. */
    static void openCommunity(int appid) {
        launch("steam://openurl/https://steamcommunity.com/app/" + appid, "https://steamcommunity.com/app/" + appid);
    }

    /** Any web page, inside Steam when it is installed (its own browser), and in the normal browser when it is not. */
    static void openPage(String url) {
        launch("steam://openurl/" + url, url);
    }

    /** The store page of one game. */
    static void openStore(int appid) {
        launch("steam://store/" + appid, "https://store.steampowered.com/app/" + appid);
    }

    /** Starts the game through Steam (Steam opens if it is not running). Says so when Steam is not installed. */
    static void play(java.awt.Component parent, int appid) {
        if (!steamInstalled()) { Sheet.message(parent, "Steam does not seem to be installed on this computer, so the game cannot be started from here."); return; }
        launch("steam://rungameid/" + appid, "https://store.steampowered.com/app/" + appid);
        // Out of the way for the game: close an open game window and minimise this program
        Sheet.closeAll();
        java.awt.Window w = parent == null ? null : javax.swing.SwingUtilities.getWindowAncestor(parent);
        if (parent instanceof java.awt.Window) w = (java.awt.Window) parent;
        if (w instanceof java.awt.Frame) ((java.awt.Frame) w).setState(java.awt.Frame.ICONIFIED);
    }

    private static void launch(String link, String fallback) {
        if (steamInstalled()) {
            try {
                String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
                if (os.contains("win")) { new ProcessBuilder("cmd", "/c", "start", "", link).start(); return; }       // works for any address type
                if (os.contains("mac")) { new ProcessBuilder("open", link).start(); return; }
                new ProcessBuilder("xdg-open", link).start();
                return;
            } catch (Exception e) { /* fall back to the browser */ }
        }
        browse(fallback);
    }
}
