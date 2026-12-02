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
 * The Achievement Tracker friends server. One file, no libraries: java -cp ... SocialServer [port] [data.json]
 * Keeps accounts (name, friend code, hashed secret), friend links and the profile each person chose to publish.
 * It speaks plain HTTP; put it behind a reverse proxy (Caddy, nginx) for HTTPS when it is on the internet.
 */
public final class SocialServer {
    static final class User { String id, name, code, secretHash, profile = "{}"; long seen; }

    static final Map<String, User> users = new LinkedHashMap<>();
    static final Map<String, Set<String>> friends = new HashMap<>();
    static final Set<String> requests = new LinkedHashSet<>();      // "from>to"
    static Path file;
    static final SecureRandom RNG = new SecureRandom();
    static final Map<String, long[]> limits = new HashMap<>();      // ip+bucket -> {window start, count}
    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public static void main(String[] a) throws Exception {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 8787;
        file = Paths.get(a.length > 1 ? a[1] : "social-data.json");
        load();
        HttpServer s = HttpServer.create(new InetSocketAddress(port), 0);
        s.createContext("/", SocialServer::handle);
        s.setExecutor(Executors.newFixedThreadPool(8));
        s.start();
        System.out.println("Friends server listening on port " + port + ", data in " + file.toAbsolutePath());
    }

    // ---- storage --------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    static synchronized void load() throws IOException {
        if (!Files.exists(file)) return;
        Map<String, Object> m = Json.map(Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
        for (Object o : Json.list(m.get("users"))) {
            Map<String, Object> u = Json.map(o);
            User x = new User();
            x.id = Json.str(u.get("id"), ""); x.name = Json.str(u.get("name"), ""); x.code = Json.str(u.get("code"), "");
            x.secretHash = Json.str(u.get("secret"), ""); x.profile = Json.str(u.get("profile"), "{}"); x.seen = Json.lng(u.get("seen"), 0);
            users.put(x.id, x);
        }
        for (Object o : Json.list(m.get("friends"))) {
            List<Object> p = Json.list(o);
            if (p.size() == 2) link(p.get(0).toString(), p.get(1).toString());
        }
        for (Object o : Json.list(m.get("requests"))) requests.add(o.toString());
    }

    static synchronized void save() {
        List<Object> us = new ArrayList<>();
        for (User x : users.values()) {
            Map<String, Object> u = new LinkedHashMap<>();
            u.put("id", x.id); u.put("name", x.name); u.put("code", x.code); u.put("secret", x.secretHash); u.put("profile", x.profile); u.put("seen", x.seen);
            us.add(u);
        }
        List<Object> fs = new ArrayList<>();
        for (Map.Entry<String, Set<String>> e : friends.entrySet()) for (String o : e.getValue()) if (e.getKey().compareTo(o) < 0) fs.add(Arrays.asList(e.getKey(), o));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("users", us); m.put("friends", fs); m.put("requests", new ArrayList<Object>(requests));
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, Json.write(m).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) { System.err.println("Could not save: " + e); }
    }

    static void link(String a, String b) { friends.computeIfAbsent(a, k -> new LinkedHashSet<>()).add(b); friends.computeIfAbsent(b, k -> new LinkedHashSet<>()).add(a); }
    static boolean friendsWith(String a, String b) { return friends.getOrDefault(a, Collections.emptySet()).contains(b); }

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

    static String clean(String name) {
        String n = name == null ? "" : name.replaceAll("[\\p{Cntrl}]", " ").trim();
        if (n.length() > 24) n = n.substring(0, 24);
        return n.isEmpty() ? "Player" : n;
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

    static Map<String, Object> err(String m) { Map<String, Object> r = new LinkedHashMap<>(); r.put("error", m); return r; }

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

    static Map<String, Object> pub(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id); m.put("name", u.name); m.put("code", u.code); m.put("seen", u.seen);
        return m;
    }

    // ---- requests -------------------------------------------------------------------------------

    static void handle(HttpExchange x) throws IOException {
        try {
            String path = x.getRequestURI().getPath(), method = x.getRequestMethod();
            if (limited(x, "all", 240, 60000)) { send(x, 429, err("Too many requests. Wait a minute.")); return; }
            if (path.equals("/") ) { send(x, 200, Collections.singletonMap("server", "achievement-tracker-friends")); return; }
            if (path.equals("/register") && method.equals("POST")) {
                if (limited(x, "reg", 10, 3600000)) { send(x, 429, err("Too many sign-ups from this address.")); return; }
                Map<String, Object> b = body(x);
                User u = new User();
                u.id = random(8); u.name = clean(Json.str(b.get("name"), "")); String secret = random(24); u.secretHash = hash(secret);
                synchronized (SocialServer.class) { u.code = newCode(); users.put(u.id, u); save(); }
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("id", u.id); r.put("secret", secret); r.put("code", u.code);
                send(x, 200, r);
                return;
            }
            User me = auth(x);
            if (me == null) { send(x, 401, err("Not signed in on this server.")); return; }
            Map<String, Object> b = method.equals("POST") ? body(x) : new LinkedHashMap<String, Object>();
            synchronized (SocialServer.class) {
                if (path.equals("/profile") && method.equals("POST")) {
                    String text = Json.write(b);
                    if (text.length() > 100000) { send(x, 413, err("The profile is too big.")); return; }
                    me.profile = text; me.name = clean(Json.str(b.get("name"), me.name)); me.seen = System.currentTimeMillis() / 1000;
                    save();
                    send(x, 200, Collections.singletonMap("ok", true));
                } else if (path.equals("/friends") && method.equals("GET")) {
                    me.seen = System.currentTimeMillis() / 1000;
                    Map<String, Object> r = new LinkedHashMap<>();
                    List<Object> fl = new ArrayList<>(), in = new ArrayList<>(), out = new ArrayList<>();
                    for (String id : friends.getOrDefault(me.id, Collections.<String>emptySet())) if (users.containsKey(id)) fl.add(pub(users.get(id)));
                    for (String q : requests) {
                        String[] p = q.split(">");
                        if (p[1].equals(me.id) && users.containsKey(p[0])) in.add(pub(users.get(p[0])));
                        if (p[0].equals(me.id) && users.containsKey(p[1])) out.add(pub(users.get(p[1])));
                    }
                    r.put("friends", fl); r.put("incoming", in); r.put("outgoing", out);
                    send(x, 200, r);
                } else if (path.equals("/friends/request") && method.equals("POST")) {
                    if (limited(x, "req", 30, 3600000)) { send(x, 429, err("Too many friend requests. Try later.")); return; }
                    String code = Json.str(b.get("code"), "").trim().toUpperCase();
                    User t = null;
                    for (User u : users.values()) if (u.code.equals(code)) t = u;
                    if (t == null) { send(x, 404, err("No one has that friend code.")); return; }
                    if (t.id.equals(me.id)) { send(x, 400, err("That is your own code.")); return; }
                    if (friendsWith(me.id, t.id)) { send(x, 400, err("You are already friends.")); return; }
                    if (requests.contains(t.id + ">" + me.id)) { requests.remove(t.id + ">" + me.id); link(me.id, t.id); }     // they had asked you already
                    else requests.add(me.id + ">" + t.id);
                    save();
                    send(x, 200, Collections.singletonMap("ok", true));
                } else if (path.equals("/friends/accept") && method.equals("POST")) {
                    String id = Json.str(b.get("id"), "");
                    if (!requests.remove(id + ">" + me.id)) { send(x, 404, err("That request is gone.")); return; }
                    link(me.id, id); save();
                    send(x, 200, Collections.singletonMap("ok", true));
                } else if (path.equals("/friends/decline") && method.equals("POST")) {
                    String id = Json.str(b.get("id"), "");
                    requests.remove(id + ">" + me.id); requests.remove(me.id + ">" + id); save();
                    send(x, 200, Collections.singletonMap("ok", true));
                } else if (path.equals("/friends/remove") && method.equals("POST")) {
                    String id = Json.str(b.get("id"), "");
                    Set<String> a = friends.get(me.id), c = friends.get(id);
                    if (a != null) a.remove(id);
                    if (c != null) c.remove(me.id);
                    save();
                    send(x, 200, Collections.singletonMap("ok", true));
                } else if (path.equals("/friend") && method.equals("GET")) {
                    String q = x.getRequestURI().getQuery(), id = q != null && q.startsWith("id=") ? q.substring(3) : "";
                    if (!friendsWith(me.id, id) || !users.containsKey(id)) { send(x, 403, err("You are not friends with that person.")); return; }
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("profile", Json.parse(users.get(id).profile));
                    send(x, 200, r);
                } else send(x, 404, err("Unknown request."));
            }
        } catch (RuntimeException | IOException e) {
            try { send(x, 400, err("Bad request.")); } catch (IOException ignored) { /* closed */ }
        }
    }
}
