package app.achievementtracker.desktop;

import app.achievementtracker.core.Json;

import java.io.*;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * Discord Rich Presence: shows what you are doing under your name in Discord. It talks to the Discord app running on this
 * computer over its local pipe (a named pipe on Windows, a Unix socket elsewhere), so no account, token or internet access is
 * involved. Needs a free "application" made at discord.com/developers (its Application ID is the client id).
 */
final class Presence {
    /** What to show. A null line is left out. */
    static final class Activity {
        String details, state, largeImage = "", largeText = "Achievement Tracker";
        long startSec;
        @Override public boolean equals(Object o) {
            if (!(o instanceof Activity)) return false;
            Activity a = (Activity) o;
            return Objects.equals(details, a.details) && Objects.equals(state, a.state) && largeImage.equals(a.largeImage) && largeText.equals(a.largeText) && startSec == a.startSec;
        }
        @Override public int hashCode() { return Objects.hash(details, state, largeImage, largeText, startSec); }
    }

    /** The program's own Discord application and picture, used unless you enter your own. An application id is public, not a secret. */
    static final String DEFAULT_CLIENT = "1578171388743917659";
    static final String DEFAULT_IMAGE = "56232308-741d-40a1-ab57-b3136a467649";

    private static final Presence INSTANCE = new Presence();
    static Presence get() { return INSTANCE; }

    private volatile Thread worker;
    private volatile boolean running;
    private volatile String clientId = "";
    private volatile Activity wanted;
    private volatile String status = "Off";

    String status() { return status; }

    /** Turns it on, off, or points it at another application id. Call whenever the settings or the activity change. */
    synchronized void configure(boolean on, String client, Activity activity) {
        client = client == null || client.trim().isEmpty() ? DEFAULT_CLIENT : client.trim();
        wanted = activity;
        if (!on || !client.matches("\\d{15,25}")) {
            status = !on ? "Off" : client.isEmpty() ? "Enter the Application ID first" : "The Application ID should be a long number";
            stop();
            return;
        }
        if (running && client.equals(clientId)) return;
        stop();
        clientId = client;
        running = true;
        status = "Looking for Discord...";
        Thread t = new Thread(this::loop, "discord-presence");
        t.setDaemon(true);
        worker = t;
        t.start();
    }

    synchronized void stop() {
        running = false;
        Thread t = worker;
        worker = null;
        if (t != null) t.interrupt();
    }

    // ---- connection ----------------------------------------------------------------------------

    private interface Pipe extends Closeable { InputStream in(); OutputStream out(); }

    /** Opens Discord pipe number n (a named pipe on Windows, a socket file on Linux and Mac), or returns null when Discord is not there. */
    private static Pipe open(int n) {
        try {
            String name = "discord-ipc-" + n;
            if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) {
                final RandomAccessFile f = new RandomAccessFile("\\\\?\\pipe\\" + name, "rw");
                return new Pipe() {
                    public InputStream in() { return new InputStream() { public int read() throws IOException { return f.read(); } public int read(byte[] b, int o, int l) throws IOException { return f.read(b, o, l); } }; }
                    public OutputStream out() { return new OutputStream() { public void write(int b) throws IOException { f.write(b); } public void write(byte[] b, int o, int l) throws IOException { f.write(b, o, l); } }; }
                    public void close() throws IOException { f.close(); }
                };
            }
            List<String> dirs = new ArrayList<>();
            String over = System.getProperty("at.discordipc");
            if (over != null) dirs.add(over);
            for (String e : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) { String v = System.getenv(e); if (v != null && !v.isEmpty()) dirs.add(v); }
            dirs.add("/tmp");
            String xdg = System.getenv("XDG_RUNTIME_DIR");
            if (xdg != null) { dirs.add(xdg + "/app/com.discordapp.Discord"); dirs.add(xdg + "/snap.discord"); }
            for (String d : dirs) {
                Path p = Paths.get(d, name);
                if (!Files.exists(p)) continue;
                try {
                    final SocketChannel ch = SocketChannel.open(StandardProtocolFamily.UNIX);
                    ch.connect(UnixDomainSocketAddress.of(p));
                    return new Pipe() {
                        public InputStream in() { return Channels.newInputStream(ch); }
                        public OutputStream out() { return Channels.newOutputStream(ch); }
                        public void close() throws IOException { ch.close(); }
                    };
                } catch (IOException e) { /* try the next place */ }
            }
        } catch (IOException | RuntimeException e) { /* no such pipe */ }
        return null;
    }

    private static void frame(OutputStream o, int op, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer h = ByteBuffer.allocate(8 + b.length).order(ByteOrder.LITTLE_ENDIAN);
        h.putInt(op).putInt(b.length).put(b);
        o.write(h.array());
        o.flush();
    }

    private static Map<String, Object> readFrame(InputStream in) throws IOException {
        byte[] h = in.readNBytes(8);
        if (h.length < 8) throw new EOFException("Discord closed the connection");
        ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
        int op = b.getInt(), len = b.getInt();
        if (len < 0 || len > 1_000_000) throw new IOException("bad frame");
        byte[] body = in.readNBytes(len);
        Map<String, Object> m;
        try { m = Json.map(Json.parse(new String(body, StandardCharsets.UTF_8))); } catch (RuntimeException e) { m = new LinkedHashMap<>(); }
        m.put("_op", (long) op);
        return m;
    }

    /** Builds the JSON that tells Discord what to show (null clears the status). */
    static String activityJson(Activity a, long pid) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("pid", pid);
        if (a != null) {
            Map<String, Object> act = new LinkedHashMap<>();
            if (a.details != null) act.put("details", clip(a.details));
            if (a.state != null) act.put("state", clip(a.state));
            if (a.startSec > 0) act.put("timestamps", Collections.<String, Object>singletonMap("start", a.startSec));
            if (!a.largeImage.isEmpty()) {
                Map<String, Object> as = new LinkedHashMap<>();
                as.put("large_image", a.largeImage);
                as.put("large_text", clip(a.largeText));
                act.put("assets", as);
            }
            act.put("instance", false);
            args.put("activity", act);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cmd", "SET_ACTIVITY");
        m.put("args", args);
        m.put("nonce", UUID.randomUUID().toString());
        return Json.write(m);
    }

    /** Discord wants 2 to 128 characters per line. */
    private static String clip(String s) {
        s = s == null ? "" : s.replaceAll("[\\p{Cntrl}]", " ").trim();
        if (s.length() < 2) s = s + "  ";
        return s.length() > 128 ? s.substring(0, 127) + "…" : s;
    }

    /** The background loop: keeps a connection to Discord, sends the status when it changes and clears it when asked. */
    private void loop() {
        final long pid = ProcessHandle.current().pid();
        final String my = clientId;
        Pipe pipe = null;
        Activity sent = null;
        boolean cleared = false;
        long lastSend = 0;
        try {
            while (running && my.equals(clientId)) {
                try {
                    if (pipe == null) {
                        for (int i = 0; i < 10 && pipe == null; i++) pipe = open(i);
                        if (pipe == null) { status = "Discord is not running"; Thread.sleep(15000); continue; }
                        frame(pipe.out(), 0, Json.write(new LinkedHashMap<String, Object>() {{ put("v", 1L); put("client_id", my); }}));
                        Map<String, Object> r = readFrame(pipe.in());
                        if (!"READY".equals(Json.str(r.get("evt"), ""))) { status = "Discord refused the Application ID"; closeQuietly(pipe); pipe = null; Thread.sleep(30000); continue; }
                        status = "Connected to Discord";
                        sent = null; cleared = false; lastSend = 0;
                    }
                    Activity a = wanted;
                    long now = System.currentTimeMillis();
                    if (now - lastSend >= 15000 && (a == null ? !cleared : !a.equals(sent))) {
                        frame(pipe.out(), 1, activityJson(a, pid));
                        readFrame(pipe.in());
                        sent = a; cleared = a == null; lastSend = now;
                    }
                    Thread.sleep(2000);
                } catch (InterruptedException e) { break; }
                catch (IOException e) { closeQuietly(pipe); pipe = null; status = "Lost the connection to Discord, trying again..."; try { Thread.sleep(10000); } catch (InterruptedException x) { break; } }
            }
            if (pipe != null) {                                  // turned off: take the presence away
                try { frame(pipe.out(), 1, activityJson(null, pid)); readFrame(pipe.in()); } catch (IOException e) { /* Discord is gone anyway */ }
            }
        } finally {
            closeQuietly(pipe);
            if (my.equals(clientId) && !running) status = "Off";
        }
    }

    private static void closeQuietly(Closeable c) { if (c != null) { try { c.close(); } catch (IOException e) { /* gone */ } } }
}
