package app.achievementtracker.desktop;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * Real Windows notifications. The tray balloon Java offers is filed under "Java" by Windows, so the program never shows up in
 * Settings > System > Notifications and cannot be switched on there. A toast sent under the program's own name (registered here
 * once, for the current user only) shows up there as "Achievement Tracker".
 */
final class Toast {
    private Toast() { }

    static final String ID = "AchievementTracker";
    private static boolean registered;

    static boolean supported() { return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win"); }

    /** Registers the program's name and picture with Windows (current user only, no administrator needed). */
    private static synchronized void register() throws Exception {
        if (registered) return;
        Path dir = Paths.get(System.getProperty("user.home"), ".achievement-tracker");
        Files.createDirectories(dir);
        Path icon = dir.resolve("icon.png");
        try (java.io.InputStream in = Toast.class.getResourceAsStream("/icon256.png")) { if (in != null) Files.copy(in, icon, java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
        String key = "HKCU\\Software\\Classes\\AppUserModelId\\" + ID;
        run(8, "reg", "add", key, "/v", "DisplayName", "/t", "REG_SZ", "/d", "Achievement Tracker", "/f");
        if (Files.exists(icon)) run(8, "reg", "add", key, "/v", "IconUri", "/t", "REG_SZ", "/d", icon.toAbsolutePath().toString(), "/f");
        registered = true;
    }

    private static String run(int seconds, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        byte[] out = p.getInputStream().readAllBytes();
        if (!p.waitFor(seconds, TimeUnit.SECONDS)) { p.destroyForcibly(); throw new Exception(cmd[0] + " took too long"); }
        if (p.exitValue() != 0) throw new Exception(cmd[0] + " failed: " + new String(out, StandardCharsets.UTF_8).trim());
        return new String(out, StandardCharsets.UTF_8);
    }

    private static String xml(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }

    static boolean linux() { return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux"); }

    /** Linux: the desktop's own notification service, through notify-send (libnotify). */
    private static String showLinux(String title, String body) {
        try {
            Path dir = Paths.get(System.getProperty("user.home"), ".achievement-tracker");
            Files.createDirectories(dir);
            Path icon = dir.resolve("icon.png");
            try (java.io.InputStream in = Toast.class.getResourceAsStream("/icon256.png")) { if (in != null && !Files.exists(icon)) Files.copy(in, icon); }
            run(8, "notify-send", "-a", "Achievement Tracker", "-i", icon.toAbsolutePath().toString(), title, body);
            return "";
        } catch (Exception e) { return String.valueOf(e.getMessage() == null ? e : e.getMessage()); }
    }

    /** Shows a notification. Returns "" when Windows accepted it, otherwise why not (the caller then falls back to the tray balloon). */
    static String show(String title, String body) {
        if (linux()) return showLinux(title, body);
        if (!supported()) return "not Windows";
        try {
            register();
            String toast = "<toast><visual><binding template=\"ToastGeneric\"><text>" + xml(title) + "</text><text>" + xml(body) + "</text></binding></visual></toast>";
            String script =
                "[Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null\n"
              + "[Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] | Out-Null\n"
              + "$x = New-Object Windows.Data.Xml.Dom.XmlDocument\n"
              + "$x.LoadXml('" + toast.replace("'", "''") + "')\n"
              + "$t = New-Object Windows.UI.Notifications.ToastNotification($x)\n"
              + "[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('" + ID + "').Show($t)\n";
            String enc = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            run(15, "powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-EncodedCommand", enc);
            return "";
        } catch (Exception e) { return String.valueOf(e.getMessage() == null ? e : e.getMessage()); }
    }
}
