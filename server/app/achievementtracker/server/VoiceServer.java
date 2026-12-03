package app.achievementtracker.server;

import app.achievementtracker.core.Json;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Voice chat for the friends server: a small WebSocket server (its own port, next to the HTTP one) that passes each person's
 * voice to the others in the same room. A room is a party, or a call between two friends. The server never records or
 * decodes anything: it adds one byte (who is talking) to every audio frame and forwards it.
 *
 * Messages: the first text message signs in {"id","secret","kind":"party"|"call","with":friendId}. After that, binary
 * messages are audio (client to server: the frame; server to client: slot byte + frame), and text messages are small JSON:
 * {"t":"state","muted":b,"deaf":b} from you, and {"t":"hello","slot":n} / {"t":"members","list":[...]} / {"t":"error","text":s} from the server.
 */
final class VoiceServer {
    private VoiceServer() { }

    static final int MAX_PARTY = 8, MAX_FRAME = 2000, MAX_FRAMES_PER_SEC = 120;
    static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    static final int MAX_CONNECTIONS = 300;
    static final java.util.concurrent.atomic.AtomicInteger connections = new java.util.concurrent.atomic.AtomicInteger();
    static ServerSocket listener;
    static final ExecutorService POOL = Executors.newCachedThreadPool(r -> { Thread t = new Thread(r, "voice"); t.setDaemon(true); return t; });
    static final Map<String, Room> rooms = new HashMap<>();

    static final class Room {
        final String key; final boolean call; String callee = ""; boolean answered; long ringedAt;
        final Map<Integer, Session> slots = new LinkedHashMap<>();
        Room(String key, boolean call) { this.key = key; this.call = call; }
    }

    static final class Session {
        Socket socket; OutputStream out; String id = "", name = ""; Room room; int slot; boolean muted, deaf, open = true;
        long windowStart, frames;
        final BlockingQueue<byte[]> queue = new ArrayBlockingQueue<>(120);
        void close() { open = false; try { socket.close(); } catch (IOException e) { /* gone */ } queue.offer(new byte[0]); }
    }

    static void start(int port) throws IOException {
        listener = new ServerSocket(port);
        Thread t = new Thread(() -> {
            while (listener != null && !listener.isClosed()) {
                try {
                    final Socket s = listener.accept();
                    if (connections.incrementAndGet() > MAX_CONNECTIONS) { connections.decrementAndGet(); try { s.close(); } catch (IOException e) { /* gone */ } continue; }      // a flood of idle connections cannot use up the server
                    POOL.execute(() -> { try { serve(s); } finally { connections.decrementAndGet(); } });
                }
                catch (IOException e) { if (listener == null || listener.isClosed()) return; }
            }
        }, "voice-accept");
        t.setDaemon(true);
        t.start();
        System.out.println("Voice chat listening on port " + port);
    }

    static void stop() {
        try { if (listener != null) listener.close(); } catch (IOException e) { /* closing */ }
        listener = null;
        synchronized (VoiceServer.class) {
            for (Room r : new ArrayList<>(rooms.values())) for (Session s : new ArrayList<>(r.slots.values())) s.close();
            rooms.clear();
        }
    }

    // ---- the connection ---------------------------------------------------------------------------

    private static void serve(Socket s) {
        Session me = new Session();
        me.socket = s;
        try {
            s.setSoTimeout(15000);
            s.setTcpNoDelay(true);
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream(), 8192));
            me.out = s.getOutputStream();
            if (!handshake(in, me.out)) { s.close(); return; }
            s.setSoTimeout(60000);                         // the app pings about every 15 seconds
            String first = null;
            Frame f = readFrame(in);
            if (f != null && f.op == 1) first = new String(f.data, StandardCharsets.UTF_8);
            if (first == null || !signIn(me, first)) { sendText(me.out, "{\"t\":\"error\",\"text\":\"Could not join the voice chat.\"}"); s.close(); return; }
            final Session mine = me;
            POOL.execute(() -> writer(mine));
            while (me.open) {
                Frame g = readFrame(in);
                if (g == null || g.op == 8) break;
                if (g.op == 9) { enqueueControl(me, 10, g.data); continue; }
                if (g.op == 1) text(me, new String(g.data, StandardCharsets.UTF_8));
                else if (g.op == 2) audio(me, g.data);
            }
        } catch (IOException | RuntimeException e) { /* the connection ended */ }
        finally { leave(me); me.close(); }
    }

    private static boolean handshake(DataInputStream in, OutputStream out) throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int last = 0;
        while (true) {
            int b = in.read();
            if (b < 0 || head.size() > 16384) return false;
            head.write(b);
            last = (last << 8 | b) & 0xFFFFFFFF;
            if (last == 0x0D0A0D0A) break;
        }
        String key = "", upgrade = "";
        for (String line : new String(head.toByteArray(), StandardCharsets.ISO_8859_1).split("\r\n")) {
            int c = line.indexOf(':');
            if (c <= 0) continue;
            String k = line.substring(0, c).trim().toLowerCase(), v = line.substring(c + 1).trim();
            if (k.equals("sec-websocket-key")) key = v;
            if (k.equals("upgrade")) upgrade = v.toLowerCase();
        }
        if (key.isEmpty() || !upgrade.contains("websocket")) {
            out.write("HTTP/1.1 426 Upgrade Required\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            return false;
        }
        try {
            String accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.ISO_8859_1)));
            out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
        } catch (java.security.NoSuchAlgorithmException e) { return false; }
        return true;
    }

    // ---- WebSocket frames --------------------------------------------------------------------------

    static final class Frame { int op; byte[] data; }

    /** One whole message from the client (fragments are joined), or null when the connection ended. */
    private static Frame readFrame(DataInputStream in) throws IOException {
        Frame whole = null;
        ByteArrayOutputStream parts = new ByteArrayOutputStream();
        while (true) {
            int b0 = in.read();
            if (b0 < 0) return null;
            int b1 = in.read();
            if (b1 < 0) return null;
            boolean fin = (b0 & 0x80) != 0;
            int op = b0 & 0x0F;
            boolean masked = (b1 & 0x80) != 0;
            long len = b1 & 0x7F;
            if (len == 126) len = in.readUnsignedShort();
            else if (len == 127) len = in.readLong();
            if (!masked || len < 0 || len > 65536) return null;           // clients must mask; nothing here is big
            byte[] mask = new byte[4];
            in.readFully(mask);
            byte[] data = new byte[(int) len];
            in.readFully(data);
            for (int i = 0; i < data.length; i++) data[i] ^= mask[i & 3];
            if (op >= 8) { Frame c = new Frame(); c.op = op; c.data = data; return c; }       // control frames are never fragmented
            if (op != 0) { whole = new Frame(); whole.op = op; parts.reset(); }
            if (whole == null) return null;
            parts.write(data);
            if (parts.size() > 65536) return null;
            if (fin) { whole.data = parts.toByteArray(); return whole; }
        }
    }

    private static byte[] frame(int op, byte[] data) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(data.length + 10);
        o.write(0x80 | op);
        if (data.length < 126) o.write(data.length);
        else if (data.length < 65536) { o.write(126); o.write(data.length >> 8); o.write(data.length & 0xFF); }
        else { o.write(127); for (int i = 7; i >= 0; i--) o.write((int) (((long) data.length >> (8 * i)) & 0xFF)); }
        o.write(data, 0, data.length);
        return o.toByteArray();
    }

    private static void sendText(OutputStream out, String s) throws IOException { synchronized (out) { out.write(frame(1, s.getBytes(StandardCharsets.UTF_8))); out.flush(); } }

    private static void enqueueControl(Session s, int op, byte[] data) { s.queue.offer(frame(op, data)); }

    private static void enqueueText(Session s, String text) { s.queue.offer(frame(1, text.getBytes(StandardCharsets.UTF_8))); }

    /** Sends what is queued for one person, so one slow connection never holds up the others. */
    private static void writer(Session s) {
        try {
            while (s.open) {
                byte[] b = s.queue.poll(30, TimeUnit.SECONDS);
                if (b == null) continue;
                if (b.length == 0) break;
                synchronized (s.out) { s.out.write(b); s.out.flush(); }
            }
        } catch (IOException | InterruptedException e) { /* closed */ }
        s.close();
    }

    // ---- rooms -------------------------------------------------------------------------------------

    private static boolean signIn(Session me, String first) {
        Map<String, Object> m;
        try { m = Json.map(Json.parse(first)); } catch (RuntimeException e) { return false; }
        String id = Json.str(m.get("id"), ""), secret = Json.str(m.get("secret"), ""), kind = Json.str(m.get("kind"), ""), with = Json.str(m.get("with"), "");
        synchronized (SocialServer.class) {
            SocialServer.User u = SocialServer.users.get(id);
            if (u == null || !MessageDigest.isEqual(u.secretHash.getBytes(StandardCharsets.UTF_8), SocialServer.hash(secret).getBytes(StandardCharsets.UTF_8))) return false;
            me.id = u.id; me.name = u.name;
            String key;
            boolean call = kind.equals("call");
            if (call) {
                if (!SocialServer.users.containsKey(with) || !SocialServer.friendsWith(id, with)) return false;
                key = "c:" + (id.compareTo(with) < 0 ? id + "+" + with : with + "+" + id);
            } else {
                String pid = SocialServer.inParty.get(id);
                if (pid == null) return false;
                key = "p:" + pid;
            }
            synchronized (VoiceServer.class) {
                Room r = rooms.get(key);
                if (r == null) { r = new Room(key, call); rooms.put(key, r); }
                if (r.slots.size() >= (call ? 2 : MAX_PARTY)) return false;
                for (Session o : r.slots.values()) if (o.id.equals(id)) o.close();          // the same person joining again replaces the old connection
                int slot = 1;
                while (r.slots.containsKey(slot)) slot++;
                me.slot = slot; me.room = r;
                r.slots.put(slot, me);
                if (call) {
                    boolean other = false;
                    for (Session o : r.slots.values()) if (!o.id.equals(id)) other = true;
                    if (other) r.answered = true;
                    else if (System.currentTimeMillis() - r.ringedAt > 30000) {            // the other person is not here: ring them
                        r.ringedAt = System.currentTimeMillis(); r.callee = with; r.answered = false;
                        SocialServer.push(SocialServer.users.get(with), "call", SocialServer.ev("from", id, "name", u.name));
                    }
                }
                enqueueText(me, "{\"t\":\"hello\",\"slot\":" + slot + "}");
                broadcastMembers(r);
            }
        }
        return true;
    }

    private static void broadcastMembers(Room r) {
        List<Object> l = new ArrayList<>();
        for (Session s : r.slots.values()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("slot", (long) s.slot); x.put("id", s.id); x.put("name", s.name); x.put("muted", s.muted); x.put("deaf", s.deaf);
            l.add(x);
        }
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("t", "members"); msg.put("list", l);
        String text = Json.write(msg);
        for (Session s : r.slots.values()) enqueueText(s, text);
    }

    private static void text(Session me, String t) {
        Map<String, Object> m;
        try { m = Json.map(Json.parse(t)); } catch (RuntimeException e) { return; }
        if (Json.str(m.get("t"), "").equals("state")) {
            synchronized (VoiceServer.class) {
                me.muted = Boolean.TRUE.equals(m.get("muted")); me.deaf = Boolean.TRUE.equals(m.get("deaf"));
                if (me.room != null) broadcastMembers(me.room);
            }
        }
    }

    private static void audio(Session me, byte[] data) {
        if (data.length == 0 || data.length > MAX_FRAME || me.room == null) return;
        long now = System.currentTimeMillis();
        if (now - me.windowStart > 1000) { me.windowStart = now; me.frames = 0; }
        if (++me.frames > MAX_FRAMES_PER_SEC) return;
        byte[] out = new byte[data.length + 1];
        out[0] = (byte) me.slot;
        System.arraycopy(data, 0, out, 1, data.length);
        byte[] fr = frame(2, out);
        synchronized (VoiceServer.class) {
            for (Session o : me.room.slots.values()) if (o != me && !o.deaf) o.queue.offer(fr);
        }
    }

    private static void leave(Session me) {
        Room r = me.room;
        if (r == null) return;
        String missedFor = "";
        synchronized (VoiceServer.class) {
            if (r.slots.get(me.slot) == me) r.slots.remove(me.slot);
            if (r.slots.isEmpty()) {
                if (rooms.get(r.key) == r) rooms.remove(r.key);
                if (r.call && !r.answered && !r.callee.isEmpty()) missedFor = r.callee;           // hung up before they picked up
            } else broadcastMembers(r);
        }
        if (!missedFor.isEmpty()) {                              // never take the account lock while holding the room lock (sign-in takes them the other way round)
            synchronized (SocialServer.class) {
                SocialServer.User to = SocialServer.users.get(missedFor);
                if (to != null) SocialServer.push(to, "callend", SocialServer.ev("from", me.id, "name", me.name));
            }
        }
        me.room = null;
    }
}
