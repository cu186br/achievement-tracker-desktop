package app.achievementtracker.desktop;

import app.achievementtracker.core.Json;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;

/** A fake Discord on a Unix socket: checks the handshake, the activity, a change, and taking it away. */
public class PresenceTest {
    static int passed, failed;
    static void check(boolean ok, String what) { if (ok) passed++; else { failed++; System.out.println("FAIL: " + what); } }

    static Map<String, Object> read(InputStream in) throws IOException {
        byte[] h = in.readNBytes(8);
        ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
        int op = b.getInt(), len = b.getInt();
        Map<String, Object> m = Json.map(Json.parse(new String(in.readNBytes(len), "UTF-8")));
        m.put("_op", (long) op);
        return m;
    }
    static void write(OutputStream o, int op, String json) throws IOException {
        byte[] j = json.getBytes("UTF-8");
        ByteBuffer b = ByteBuffer.allocate(8 + j.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(op).putInt(j.length).put(j);
        o.write(b.array()); o.flush();
    }

    public static void main(String[] a) throws Exception {
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) { System.out.println("skipped on Windows"); return; }
        Path dir = Files.createTempDirectory("ipc");
        System.setProperty("at.discordipc", dir.toString());
        Path sock = dir.resolve("discord-ipc-0");
        ServerSocketChannel srv = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
        srv.bind(UnixDomainSocketAddress.of(sock));
        final List<Map<String, Object>> got = Collections.synchronizedList(new ArrayList<>());
        Thread t = new Thread(() -> {
            try (SocketChannel c = srv.accept()) {
                InputStream in = Channels.newInputStream(c); OutputStream out = Channels.newOutputStream(c);
                got.add(read(in));
                write(out, 1, "{\"cmd\":\"DISPATCH\",\"evt\":\"READY\",\"data\":{}}");
                while (true) { Map<String, Object> m = read(in); got.add(m); write(out, 1, "{\"cmd\":\"SET_ACTIVITY\",\"evt\":null}"); }
            } catch (IOException | RuntimeException e) { /* closed */ }
        });
        t.setDaemon(true); t.start();

        Presence.Activity act = new Presence.Activity();
        act.details = "Level 12 · Collector"; act.state = "600 achievements"; act.startSec = 1790000000L; act.largeImage = "logo";
        Presence.get().configure(true, "123456789012345678", act);
        for (int i = 0; i < 60 && got.size() < 2; i++) Thread.sleep(250);
        check(got.size() >= 2, "handshake and first activity arrive");
        check("123456789012345678".equals(Json.str(got.get(0).get("client_id"), "")) && got.get(0).get("_op").equals(0L), "handshake carries the application id");
        Map<String, Object> f = got.get(1);
        Map<String, Object> args = Json.map(f.get("args")), ac = Json.map(args.get("activity"));
        check("SET_ACTIVITY".equals(Json.str(f.get("cmd"), "")) && Json.str(ac.get("details"), "").startsWith("Level 12") && Json.str(ac.get("state"), "").equals("600 achievements"), "activity lines");
        check(Json.lng(Json.map(ac.get("timestamps")).get("start"), 0) == 1790000000L && "logo".equals(Json.str(Json.map(ac.get("assets")).get("large_image"), "")), "timestamp and picture");
        check("Connected to Discord".equals(Presence.get().status()), "status says connected");
        check(Presence.activityJson(null, 1).contains("SET_ACTIVITY") && !Presence.activityJson(null, 1).contains("\"activity\""), "no activity clears it");
        Presence.get().configure(true, "123456789012345678", act);
        Presence.get().configure(false, "123456789012345678", null);
        for (int i = 0; i < 40 && got.size() < 3; i++) Thread.sleep(250);
        check(got.size() >= 3 && !Json.map(got.get(got.size() - 1).get("args")).containsKey("activity"), "turning it off clears the presence");
        Presence.get().configure(true, "abc", act);
        check(Presence.get().status().contains("number"), "a bad application id is explained");
        System.out.println(passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
