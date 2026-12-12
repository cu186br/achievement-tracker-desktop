package app.achievementtracker.desktop;

import app.achievementtracker.core.AppUpdate;
import app.achievementtracker.core.Http;
import app.achievementtracker.core.Store;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.*;
import java.util.zip.ZipFile;

/** Updating the program itself: look at the feed, download the new jar, swap it in and restart. */
final class AppUpdater {
    private AppUpdater() { }

    static String current() {
        try (InputStream in = AppUpdater.class.getResourceAsStream("/version.txt")) {
            if (in != null) return new String(in.readAllBytes(), "UTF-8").trim();
        } catch (IOException e) { /* unknown */ }
        return "0.0.0";
    }

    /** The update link: the one typed in Settings, else the one built into the program. */
    static String feed(Store s) {
        String f = s.pref("update_feed", "").trim();
        if (!f.isEmpty()) return f;
        try (InputStream in = AppUpdater.class.getResourceAsStream("/feed.txt")) {
            if (in != null) return new String(in.readAllBytes(), "UTF-8").trim();
        } catch (IOException e) { /* none */ }
        return "";
    }

    /** The newer version, or null when this one is up to date. Throws with a readable message when the feed cannot be read. */
    static AppUpdate.Info check(Store s, String feed) throws IOException {
        if (feed.isEmpty()) throw new IOException("No update link is set. Paste it in Settings > About and updates.");
        if (!feed.startsWith("https://")) throw new IOException("The update link must start with https://");
        // A changing ending makes GitHub's cache (about five minutes) hand out the newest file every time.
        Http.Response r = new DesktopHttp().get(feed + (feed.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis());
        if (r.code != 200) throw new IOException("The update link answered " + r.code + ".");
        AppUpdate.Info i = AppUpdate.parse(r.body);
        if (i == null) throw new IOException("The update link did not contain a version and a jar link.");
        return AppUpdate.newer(i.version, current()) ? i : null;
    }

    /** What changed in every version between this one and the newest, read from CHANGELOG.md next to the release folder. Empty when it cannot be read. */
    static java.util.List<String> missed(String feed, AppUpdate.Info newest) {
        try {
            String tail = "release/latest.json";
            int i = feed.indexOf("?");
            String f = i < 0 ? feed : feed.substring(0, i);
            if (!f.endsWith(tail)) return new java.util.ArrayList<>();
            Http.Response r = new DesktopHttp().get(f.substring(0, f.length() - tail.length()) + "CHANGELOG.md?t=" + System.currentTimeMillis());
            if (r.code != 200) return new java.util.ArrayList<>();
            return AppUpdate.missed(r.body, current(), newest.version);
        } catch (Exception e) { return new java.util.ArrayList<>(); }
    }

    /** The jar the program is running from, or null when it is not running from a jar (for example from a build folder). */
    static File jar() {
        try {
            File f = new File(AppUpdater.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return f.isFile() && f.getName().endsWith(".jar") ? f : null;
        } catch (Exception e) { return null; }
    }

    static boolean canReplace() {
        File j = jar();
        return j != null && Files.isWritable(j.toPath()) && Files.isWritable(j.getParentFile().toPath());
    }

    interface Progress { void at(int percent); }

    /** The jar and the feed's checksum disagree, usually because GitHub is still handing out an older copy of one of them. */
    static final class ChecksumException extends IOException {
        ChecksumException() { super("The download did not match its checksum, so it was thrown away."); }
    }

    /** Downloads next to the current jar and checks it. Returns the new file. */
    static File download(AppUpdate.Info info, Progress p) throws IOException {
        File jar = jar();
        if (jar == null) throw new IOException("This copy is not running from a jar file.");
        File out = new File(jar.getParentFile(), jar.getName() + ".new");
        // GitHub keeps files for about five minutes: a changing ending makes it hand out the current jar, the same trick the feed uses.
        HttpURLConnection c = (HttpURLConnection) java.net.URI.create(info.jar + (info.jar.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis()).toURL().openConnection();
        c.setRequestProperty("Cache-Control", "no-cache");
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "AchievementTracker-Desktop/" + current());
        try {
            if (c.getResponseCode() != 200) throw new IOException("The download answered " + c.getResponseCode() + ".");
            long total = c.getContentLengthLong(), got = 0;
            if (total > 300L * 1024 * 1024) throw new IOException("The download is far bigger than expected.");
            ByteArrayOutputStream mem = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    mem.write(buf, 0, n);
                    got += n;
                    if (got > 300L * 1024 * 1024) throw new IOException("The download is far bigger than expected.");
                    if (p != null && total > 0) p.at((int) (got * 100 / total));
                }
            }
            byte[] data = mem.toByteArray();
            if (!info.sha256.isEmpty() && !info.sha256.equals(AppUpdate.sha256(data))) throw new ChecksumException();
            Files.write(out.toPath(), data);
            try (ZipFile z = new ZipFile(out)) {
                if (z.getEntry("app/achievementtracker/desktop/DesktopApp.class") == null) throw new IOException("The download is not this program.");
            } catch (IOException e) {
                Files.deleteIfExists(out.toPath());
                throw e instanceof java.util.zip.ZipException ? new IOException("The download is not a valid jar.") : e;
            }
            return out;
        } finally {
            c.disconnect();
        }
    }

    /**
     * Starts a small helper (a copy of the new jar run by Java itself, so no batch file or shell is involved) that waits for this
     * program to exit, swaps the jar and starts the program again. It writes ~/.achievement-tracker/update.log.
     */
    static void swapAfterExit(File fresh) throws IOException {
        File jar = jar();
        String launcher = ProcessHandle.current().info().command().orElse("");
        String lname = new File(launcher).getName().toLowerCase(java.util.Locale.ROOT);
        boolean viaJava = launcher.isEmpty() || lname.startsWith("java");
        File helper = File.createTempFile("at-update", ".jar");
        Files.copy(fresh.toPath(), helper.toPath(), StandardCopyOption.REPLACE_EXISTING);
        helper.deleteOnExit();
        java.util.List<String> cmd = new java.util.ArrayList<>();
        cmd.add(javaCmd());
        cmd.add("-cp"); cmd.add(helper.getPath());
        cmd.add(AppUpdater.class.getName());
        cmd.add("--swap");
        cmd.add(String.valueOf(ProcessHandle.current().pid()));
        cmd.add(fresh.getPath()); cmd.add(jar.getPath());
        cmd.add(viaJava ? "" : launcher);
        cmd.add(helper.getPath());
        new ProcessBuilder(cmd).directory(jar.getParentFile()).start();
    }

    /** Starts the program again after this one exits (a helper copy of the jar waits for the exit, then runs the same launcher). */
    static void relaunchAfterExit() throws IOException {
        File jar = jar();
        if (jar == null) throw new IOException("not running from a program file");
        String launcher = ProcessHandle.current().info().command().orElse("");
        boolean viaJava = launcher.isEmpty() || new File(launcher).getName().toLowerCase(java.util.Locale.ROOT).startsWith("java");
        File helper = File.createTempFile("at-restart", ".jar");
        Files.copy(jar.toPath(), helper.toPath(), StandardCopyOption.REPLACE_EXISTING);
        helper.deleteOnExit();
        java.util.List<String> cmd = new java.util.ArrayList<>();
        cmd.add(javaCmd());
        cmd.add("-cp"); cmd.add(helper.getPath());
        cmd.add(AppUpdater.class.getName());
        cmd.add("--relaunch");
        cmd.add(String.valueOf(ProcessHandle.current().pid()));
        cmd.add(jar.getPath());
        cmd.add(viaJava ? "" : launcher);
        new ProcessBuilder(cmd).directory(jar.getParentFile()).start();
    }

    private static void log(String m) {
        try {
            Path p = Paths.get(System.getProperty("user.home"), ".achievement-tracker", "update.log");
            Files.createDirectories(p.getParent());
            Files.write(p, (new java.util.Date() + "  " + m + "\n").getBytes("UTF-8"), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) { /* nothing to do */ }
    }

    /** Entry point of the helper process: --swap pid fresh jar launcher helperJar. */
    public static void main(String[] a) {
        if (a.length >= 4 && a[0].equals("--relaunch")) {
            try {
                java.util.Optional<ProcessHandle> ph = ProcessHandle.of(Long.parseLong(a[1]));
                if (ph.isPresent()) ph.get().onExit().get(60, java.util.concurrent.TimeUnit.SECONDS);
                File jar = new File(a[2]);
                java.util.List<String> cmd = new java.util.ArrayList<>();
                if (!a[3].isEmpty()) cmd.add(a[3]); else { cmd.add(javaCmd()); cmd.add("-jar"); cmd.add(jar.getPath()); }
                new ProcessBuilder(cmd).directory(jar.getParentFile()).start();
                log("restarted " + cmd);
            } catch (Exception e) { log("restart failed: " + e); }
            return;
        }
        if (a.length < 6 || !a[0].equals("--swap")) return;
        File fresh = new File(a[2]), jar = new File(a[3]), launcher = a[4].isEmpty() ? null : new File(a[4]);
        log("update helper started, waiting for the program to close");
        try {
            java.util.Optional<ProcessHandle> ph = ProcessHandle.of(Long.parseLong(a[1]));
            if (ph.isPresent()) try { ph.get().onExit().get(60, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception e) { log("wait: " + e); }
        } catch (Exception e) { log("wait: " + e); }
        boolean ok = false;
        for (int i = 0; i < 60 && !ok; i++) {
            try {
                try { Files.move(fresh.toPath(), jar.toPath(), StandardCopyOption.REPLACE_EXISTING); }
                catch (IOException e) { Files.copy(fresh.toPath(), jar.toPath(), StandardCopyOption.REPLACE_EXISTING); Files.deleteIfExists(fresh.toPath()); }
                ok = true;
            } catch (Exception e) {
                if (i % 10 == 0) log("swap try " + i + ": " + e);
                try { Thread.sleep(500); } catch (InterruptedException ie) { break; }
            }
        }
        log(ok ? "jar replaced" : "could not replace the jar; starting the old one");
        try {
            java.util.List<String> cmd = new java.util.ArrayList<>();
            if (launcher != null) cmd.add(launcher.getPath()); else { cmd.add(javaCmd()); cmd.add("-jar"); cmd.add(jar.getPath()); }
            new ProcessBuilder(cmd).directory(jar.getParentFile()).start();
            log("started " + cmd);
        } catch (Exception e) { log("could not start: " + e); }
        try { Thread.sleep(1500); } catch (InterruptedException e) { /* done */ }
        new File(a[5]).deleteOnExit();
    }

    private static String javaCmd() {
        String bin = System.getProperty("java.home") + File.separator + "bin" + File.separator;
        File w = new File(bin + "javaw.exe");
        return w.exists() ? w.getPath() : bin + "java";
    }
    private static String q(String s) { return "\"" + s + "\""; }
    private static String sq(String s) { return "'" + s.replace("'", "'\\''") + "'"; }
}
