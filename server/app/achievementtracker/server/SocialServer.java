package app.achievementtracker.server;

import app.achievementtracker.core.Json;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * The Achievement Tracker friends server: accounts with friend codes, friend links, shared profiles, direct messages and
 * parties with chat. One file, no libraries: sh server/run.sh [port] [data.json]. Every person has an inbox of events
 * (messages, invites) that the app collects by polling, so a message to someone offline simply waits for them.
 * It speaks plain HTTP; put it behind a reverse proxy (Caddy, nginx) for HTTPS when it is on the internet.
 */
public final class SocialServer {
    static final class User { String id, name, code, secretHash, profile = "{}", avatarSrc, avatar = ""; long seen, seq; final List<Map<String, Object>> events = new ArrayList<>(); }
    static final class Party { String id, name, host; final List<String> members = new ArrayList<>(), invited = new ArrayList<>(); }

    static final Map<String, User> users = new LinkedHashMap<>();
    static final Map<String, Set<String>> friends = new HashMap<>();
    static final Set<String> requests = new LinkedHashSet<>();          // "from>to"
    static final Map<String, Party> parties = new LinkedHashMap<>();
    static final Map<String, String> inParty = new HashMap<>();         // user id -> party id
    static Path file;
    static final SecureRandom RNG = new SecureRandom();
    static final Map<String, long[]> limits = new HashMap<>();
    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    static final int MAX_TEXT = 500, MAX_EVENTS = 400;
    static final long KEEP_SEC = 14L * 86400;
    static HttpServer http;

    public static void main(String[] a) throws Exception {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 8787;
        file = Paths.get(a.length > 1 ? a[1] : "social-data.json");
        load();
        http = HttpServer.create(new InetSocketAddress(port), 0);
        http.createContext("/", SocialServer::handle);
        http.setExecutor(Executors.newFixedThreadPool(8));
        http.start();
        VoiceServer.start(port + 1);                 // voice chat: its own port next to this one
        System.out.println("Friends server listening on port " + port + ", data in " + file.toAbsolutePath());
    }

    public static void stop() { if (http != null) { http.stop(0); http = null; } VoiceServer.stop(); }

    // ---- storage --------------------------------------------------------------------------------

    static synchronized void load() throws IOException {
        if (!Files.exists(file)) return;
        Map<String, Object> m = Json.map(Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
        for (Object o : Json.list(m.get("users"))) {
            Map<String, Object> u = Json.map(o);
            User x = new User();
            x.id = Json.str(u.get("id"), ""); x.name = Json.str(u.get("name"), ""); x.code = Json.str(u.get("code"), "");
            x.secretHash = Json.str(u.get("secret"), ""); x.profile = Json.str(u.get("profile"), "{}"); x.seen = Json.lng(u.get("seen"), 0); x.seq = Json.lng(u.get("seq"), 0);
            for (Object e : Json.list(u.get("events"))) x.events.add(Json.map(e));
            users.put(x.id, x);
        }
        for (Object o : Json.list(m.get("friends"))) { List<Object> p = Json.list(o); if (p.size() == 2) link(p.get(0).toString(), p.get(1).toString()); }
        for (Object o : Json.list(m.get("requests"))) requests.add(o.toString());
        for (Object o : Json.list(m.get("parties"))) {
            Map<String, Object> p = Json.map(o);
            Party q = new Party();
            q.id = Json.str(p.get("id"), ""); q.name = Json.str(p.get("name"), ""); q.host = Json.str(p.get("host"), "");
            for (Object x : Json.list(p.get("members"))) { q.members.add(x.toString()); inParty.put(x.toString(), q.id); }
            for (Object x : Json.list(p.get("invited"))) q.invited.add(x.toString());
            parties.put(q.id, q);
        }
    }

    static synchronized void save() {
        List<Object> us = new ArrayList<>();
        for (User x : users.values()) {
            Map<String, Object> u = new LinkedHashMap<>();
            u.put("id", x.id); u.put("name", x.name); u.put("code", x.code); u.put("secret", x.secretHash); u.put("profile", x.profile); u.put("seen", x.seen); u.put("seq", x.seq); u.put("events", new ArrayList<Object>(x.events));
            us.add(u);
        }
        List<Object> fs = new ArrayList<>(), ps = new ArrayList<>();
        for (Map.Entry<String, Set<String>> e : friends.entrySet()) for (String o : e.getValue()) if (e.getKey().compareTo(o) < 0) fs.add(Arrays.asList(e.getKey(), o));
        for (Party q : parties.values()) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("id", q.id); p.put("name", q.name); p.put("host", q.host); p.put("members", new ArrayList<Object>(q.members)); p.put("invited", new ArrayList<Object>(q.invited));
            ps.add(p);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("users", us); m.put("friends", fs); m.put("requests", new ArrayList<Object>(requests)); m.put("parties", ps);
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(m).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { System.err.println("Could not save: " + e); }
    }

    static void link(String a, String b) { friends.computeIfAbsent(a, k -> new LinkedHashSet<>()).add(b); friends.computeIfAbsent(b, k -> new LinkedHashSet<>()).add(a); }
    static boolean friendsWith(String a, String b) { return friends.getOrDefault(a, Collections.emptySet()).contains(b); }

    /** Puts an event in someone's inbox. */
    static void push(User to, String kind, Map<String, Object> fields) {
        Map<String, Object> e = new LinkedHashMap<>(fields);
        e.put("seq", ++to.seq); e.put("k", kind); e.put("at", System.currentTimeMillis() / 1000);
        to.events.add(e);
        long old = System.currentTimeMillis() / 1000 - KEEP_SEC;
        while (to.events.size() > MAX_EVENTS || !to.events.isEmpty() && Json.lng(to.events.get(0).get("at"), 0) < old) to.events.remove(0);
    }

    static Map<String, Object> ev(String... kv) { Map<String, Object> m = new LinkedHashMap<>(); for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]); return m; }

    // ---- helpers --------------------------------------------------------------------------------

    static String random(int bytes) { byte[] b = new byte[bytes]; RNG.nextBytes(b); StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }

    static String hash(String s) {
        try { byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)); StringBuilder b = new StringBuilder(); for (byte x : d) b.append(String.format("%02x", x)); return b.toString(); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    static String newCode() {
        while (true) {
            StringBuilder c = new StringBuilder();
            for (int i = 0; i < 8; i++) c.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
            boolean used = false;
            for (User u : users.values()) if (u.code.equals(c.toString())) used = true;
            if (!used) return c.toString();
        }
    }

    static String clean(String name, int max) {
        String n = name == null ? "" : name.replaceAll("[\\p{Cntrl}]", " ").trim();
        if (n.length() > max) n = n.substring(0, max);
        return n;
    }

    static boolean limited(HttpExchange x, String bucket, int max, long windowMs) {
        String ip = x.getRemoteAddress().getAddress().getHostAddress();
        String fwd = x.getRequestHeaders().getFirst("X-Forwarded-For");
        if (fwd != null && !fwd.isEmpty() && x.getRemoteAddress().getAddress().isLoopbackAddress()) ip = fwd.split(",")[0].trim();
        long now = System.currentTimeMillis();
        synchronized (limits) {
            if (limits.size() > 20000) limits.clear();
            long[] w = limits.computeIfAbsent(ip + "|" + bucket, k -> new long[]{now, 0});
            if (now - w[0] > windowMs) { w[0] = now; w[1] = 0; }
            return ++w[1] > max;
        }
    }

    static void send(HttpExchange x, int code, Object body) throws IOException {
        byte[] b = Json.write(body).getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        x.sendResponseHeaders(code, b.length);
        x.getResponseBody().write(b);
        x.close();
    }

    static Map<String, Object> err(String m) { return Collections.<String, Object>singletonMap("error", m); }
    static Map<String, Object> ok() { return Collections.<String, Object>singletonMap("ok", true); }

    static Map<String, Object> body(HttpExchange x) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        InputStream in = x.getRequestBody();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) { o.write(buf, 0, n); if (o.size() > 131072) throw new IOException("too large"); }
        String t = new String(o.toByteArray(), StandardCharsets.UTF_8);
        return t.isEmpty() ? new LinkedHashMap<String, Object>() : Json.map(Json.parse(t));
    }

    static User auth(HttpExchange x) {
        String id = x.getRequestHeaders().getFirst("X-Id"), sec = x.getRequestHeaders().getFirst("X-Secret");
        if (id == null || sec == null) return null;
        User u;
        synchronized (SocialServer.class) { u = users.get(id); }
        return u != null && MessageDigest.isEqual(u.secretHash.getBytes(StandardCharsets.UTF_8), hash(sec).getBytes(StandardCharsets.UTF_8)) ? u : null;
    }

    /** A friend's entry: the same, plus the picture address from their shared overview (read again only when their profile changes). */
    static Map<String, Object> pubFriend(User u) {
        Map<String, Object> m = pub(u);
        if (u.profile != u.avatarSrc) {
            u.avatarSrc = u.profile;
            try { u.avatar = Json.str(Json.map(Json.map(Json.parse(u.profile)).get("overview")).get("avatar"), ""); } catch (RuntimeException e) { u.avatar = ""; }
            if (!u.avatar.startsWith("https://") || u.avatar.length() > 300) u.avatar = "";
        }
        if (!u.avatar.isEmpty()) m.put("avatar", u.avatar);
        return m;
    }

    static Map<String, Object> pub(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id); m.put("name", u.name); m.put("code", u.code); m.put("seen", u.seen);
        return m;
    }

    static Map<String, Object> partyView(Party p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id); m.put("name", p.name); m.put("host", p.host);
        List<Object> ml = new ArrayList<>();
        for (String id : p.members) { User u = users.get(id); if (u != null) { Map<String, Object> y = new LinkedHashMap<>(); y.put("id", u.id); y.put("name", u.name); ml.add(y); } }
        m.put("members", ml);
        return m;
    }

    static String query(HttpExchange x, String key) {
        String q = x.getRequestURI().getQuery();
        if (q == null) return "";
        for (String kv : q.split("&")) if (kv.startsWith(key + "=")) return kv.substring(key.length() + 1);
        return "";
    }

    // ---- requests -------------------------------------------------------------------------------

    static void handle(HttpExchange x) throws IOException {
        try {
            String path = x.getRequestURI().getPath(), method = x.getRequestMethod();
            if (limited(x, "all", 600, 60000)) { send(x, 429, err("Too many requests. Wait a minute.")); return; }
            if (path.equals("/")) { send(x, 200, Collections.singletonMap("server", "achievement-tracker-friends")); return; }
            if (path.equals("/register") && method.equals("POST")) {
                if (limited(x, "reg", 10, 3600000)) { send(x, 429, err("Too many sign-ups from this address.")); return; }
                Map<String, Object> b = body(x);
                User u = new User();
                u.id = random(8); u.name = clean(Json.str(b.get("name"), ""), 24); if (u.name.isEmpty()) u.name = "Player";
                String secret = random(24); u.secretHash = hash(secret);
                synchronized (SocialServer.class) { u.code = newCode(); u.seen = System.currentTimeMillis() / 1000; users.put(u.id, u); save(); }
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("id", u.id); r.put("secret", secret); r.put("code", u.code);
                send(x, 200, r);
                return;
            }
            User me = auth(x);
            if (me == null) { send(x, 401, err("Not signed in on this server.")); return; }
            Map<String, Object> b = method.equals("POST") ? body(x) : new LinkedHashMap<String, Object>();
            if (path.startsWith("/dm") || path.startsWith("/party")) { if (limited(x, "msg", 120, 60000)) { send(x, 429, err("Slow down a little.")); return; } }
            synchronized (SocialServer.class) {
                long now = System.currentTimeMillis() / 1000;
                if (path.equals("/profile") && method.equals("POST")) {
                    String text = Json.write(b);
                    if (text.length() > 100000) { send(x, 413, err("The profile is too big.")); return; }
                    me.profile = text; me.seen = now;
                    String nm = clean(Json.str(b.get("name"), me.name), 24);
                    if (!nm.isEmpty()) me.name = nm;
                    save();
                    send(x, 200, ok());
                } else if (path.equals("/poll") && method.equals("GET")) {
                    me.seen = now;
                    long since = 0;
                    try { since = Long.parseLong(query(x, "since")); } catch (NumberFormatException e) { /* 0 */ }
                    Map<String, Object> r = new LinkedHashMap<>();
                    List<Object> fl = new ArrayList<>(), in = new ArrayList<>(), out = new ArrayList<>(), evs = new ArrayList<>(), inv = new ArrayList<>();
                    for (String id : friends.getOrDefault(me.id, Collections.<String>emptySet())) if (users.containsKey(id)) fl.add(pubFriend(users.get(id)));
                    for (String q : requests) {
                        String[] p = q.split(">");
                        if (p[1].equals(me.id) && users.containsKey(p[0])) in.add(pub(users.get(p[0])));
                        if (p[0].equals(me.id) && users.containsKey(p[1])) out.add(pub(users.get(p[1])));
                    }
                    for (Map<String, Object> e : me.events) if (Json.lng(e.get("seq"), 0) > since) evs.add(e);
                    for (Party p : parties.values()) if (p.invited.contains(me.id) && users.containsKey(p.host)) {
                        Map<String, Object> y = new LinkedHashMap<>();
                        y.put("pid", p.id); y.put("name", p.name); y.put("hostId", p.host); y.put("hostName", users.get(p.host).name);
                        inv.add(y);
                    }
                    r.put("friends", fl); r.put("incoming", in); r.put("outgoing", out); r.put("events", evs); r.put("invites", inv);
                    r.put("seq", me.seq);
                    String pid = inParty.get(me.id);
                    r.put("party", pid != null && parties.containsKey(pid) ? partyView(parties.get(pid)) : null);
                    send(x, 200, r);
                } else if (path.equals("/friends/request") && method.equals("POST")) {
                    if (limited(x, "req", 30, 3600000)) { send(x, 429, err("Too many friend requests. Try later.")); return; }
                    String code = Json.str(b.get("code"), "").trim().toUpperCase();
                    User t = null;
                    for (User u : users.values()) if (u.code.equals(code)) t = u;
                    if (t == null) { send(x, 404, err("No one has that friend code.")); return; }
                    if (t.id.equals(me.id)) { send(x, 400, err("That is your own code.")); return; }
                    if (friendsWith(me.id, t.id)) { send(x, 400, err("You are already friends.")); return; }
                    if (requests.contains(t.id + ">" + me.id)) { requests.remove(t.id + ">" + me.id); link(me.id, t.id); }
                    else requests.add(me.id + ">" + t.id);
                    save();
                    send(x, 200, ok());
                } else if (path.equals("/friends/accept") && method.equals("POST")) {
                    String id = Json.str(b.get("id"), "");
                    if (!requests.remove(id + ">" + me.id)) { send(x, 404, err("That request is gone.")); return; }
                    link(me.id, id); save();
                    send(x, 200, ok());
                } else if (path.equals("/friends/decline") && method.equals("POST")) {
                    String id = Json.str(b.get("id"), "");
                    requests.remove(id + ">" + me.id); requests.remove(me.id + ">" + id); save();
                    send(x, 200, ok());
                } else if (path.equals("/friends/remove") && method.equals("POST")) {
                    String id = Json.str(b.get("id"), "");
                    Set<String> a = friends.get(me.id), c = friends.get(id);
                    if (a != null) a.remove(id);
                    if (c != null) c.remove(me.id);
                    save();
                    send(x, 200, ok());
                } else if (path.equals("/friend") && method.equals("GET")) {
                    String id = query(x, "id");
                    if (!friendsWith(me.id, id) || !users.containsKey(id)) { send(x, 403, err("You are not friends with that person.")); return; }
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("profile", Json.parse(users.get(id).profile)); r.put("seen", users.get(id).seen);
                    send(x, 200, r);
                } else if (path.equals("/dm") && method.equals("POST")) {
                    String to = Json.str(b.get("to"), ""), text = clean(Json.str(b.get("text"), ""), MAX_TEXT);
                    if (text.isEmpty()) { send(x, 400, err("Empty message.")); return; }
                    if (!friendsWith(me.id, to) || !users.containsKey(to)) { send(x, 403, err("You are not friends with that person.")); return; }
                    push(users.get(to), "dm", ev("from", me.id, "name", me.name, "text", text));
                    save();
                    send(x, 200, ok());
                } else if (path.equals("/party/create") && method.equals("POST")) {
                    if (inParty.containsKey(me.id)) { send(x, 400, err("You are already in a party. Leave it first.")); return; }
                    Party p = new Party();
                    p.id = random(6); p.name = clean(Json.str(b.get("name"), ""), 30); if (p.name.isEmpty()) p.name = "Party"; p.host = me.id; p.members.add(me.id);
                    parties.put(p.id, p); inParty.put(me.id, p.id);
                    save();
                    send(x, 200, partyView(p));
                } else if (path.startsWith("/party")) {
                    String pid = inParty.get(me.id);
                    Party p = pid == null ? null : parties.get(pid);
                    if (path.equals("/party/join") && method.equals("POST")) {
                        Party t = parties.get(Json.str(b.get("pid"), ""));
                        if (t == null || !t.invited.contains(me.id)) { send(x, 403, err("The party no longer exists, or the invite ran out.")); return; }
                        if (p != null) { send(x, 400, err("You are already in a party. Leave it first.")); return; }
                        t.invited.remove(me.id); t.members.add(me.id); inParty.put(me.id, t.id);
                        for (String m : t.members) push(users.get(m), "psys", ev("pid", t.id, "text", me.name + " joined the party."));
                        save();
                        send(x, 200, partyView(t));
                    } else if (path.equals("/party/decline") && method.equals("POST")) {
                        Party t = parties.get(Json.str(b.get("pid"), ""));
                        if (t != null) t.invited.remove(me.id);
                        save();
                        send(x, 200, ok());
                    } else if (p == null) { send(x, 400, err("You are not in a party.")); }
                    else if (path.equals("/party/invite") && method.equals("POST")) {
                        String id = Json.str(b.get("id"), "");
                        if (!friendsWith(me.id, id) || !users.containsKey(id)) { send(x, 403, err("You can only invite friends.")); return; }
                        if (inParty.containsKey(id)) { send(x, 400, err("They are already in a party.")); return; }
                        if (!p.invited.contains(id)) p.invited.add(id);
                        push(users.get(id), "invite", ev("pid", p.id, "name", p.name, "from", me.id, "fromName", me.name));
                        for (String m : p.members) push(users.get(m), "psys", ev("pid", p.id, "text", me.name + " invited " + users.get(id).name + "."));
                        save();
                        send(x, 200, ok());
                    } else if (path.equals("/party/msg") && method.equals("POST")) {
                        String text = clean(Json.str(b.get("text"), ""), MAX_TEXT);
                        if (text.isEmpty()) { send(x, 400, err("Empty message.")); return; }
                        for (String m : p.members) push(users.get(m), "pmsg", ev("pid", p.id, "from", me.id, "name", me.name, "text", text));
                        save();
                        send(x, 200, ok());
                    } else if (path.equals("/party/leave") && method.equals("POST")) {
                        if (p.host.equals(me.id)) {
                            for (String m : p.members) { inParty.remove(m); if (!m.equals(me.id)) push(users.get(m), "pend", ev("pid", p.id, "text", "The host ended the party.")); }
                            parties.remove(p.id);
                        } else {
                            p.members.remove(me.id); inParty.remove(me.id);
                            for (String m : p.members) push(users.get(m), "psys", ev("pid", p.id, "text", me.name + " left the party."));
                        }
                        save();
                        send(x, 200, ok());
                    } else send(x, 404, err("Unknown request."));
                } else send(x, 404, err("Unknown request."));
            }
        } catch (RuntimeException | IOException e) {
            try { send(x, 400, err("Bad request.")); } catch (IOException ignored) { /* closed */ }
        }
    }
}
