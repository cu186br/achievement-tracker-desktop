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
    static final class User { String id, name, code, secretHash, steamId = "", older = "", profile = "{}", avatarSrc, avatar = "", playing = ""; long seen, seq; final List<Map<String, Object>> events = new ArrayList<>(); }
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
    /** Steam sign-ins in progress: a secret nonce the app holds -> the page address Steam sends the browser back to, and who signed in. */
    static final class Pending { String returnTo, steamId = ""; long made; }
    static final Map<String, Pending> pending = new HashMap<>();
    static final long PENDING_MS = 10 * 60 * 1000L;
    static final int MAX_DEVICES = 6;
    /** Where Steam's OpenID sign-in lives (a system property lets the tests point it at a fake). */
    static String steamOpenId() { return System.getProperty("at.steamopenid", "https://steamcommunity.com/openid/login"); }

    public static void main(String[] a) throws Exception {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 8787;
        file = Paths.get(a.length > 1 ? a[1] : "social-data.json");
        load();
        http = HttpServer.create(new InetSocketAddress(port), 0);
        http.createContext("/", SocialServer::handle);
        http.setExecutor(Executors.newFixedThreadPool(8));
        http.start();
        System.out.println("Friends server listening on port " + port + ", data in " + file.toAbsolutePath());
    }

    public static void stop() { if (http != null) { http.stop(0); http = null; } }

    // ---- storage --------------------------------------------------------------------------------

    static synchronized void load() throws IOException {
        if (!Files.exists(file)) return;
        Map<String, Object> m = Json.map(Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
        for (Object o : Json.list(m.get("users"))) {
            Map<String, Object> u = Json.map(o);
            User x = new User();
            x.id = Json.str(u.get("id"), ""); x.name = Json.str(u.get("name"), ""); x.code = Json.str(u.get("code"), "");
            x.secretHash = Json.str(u.get("secret"), ""); x.steamId = Json.str(u.get("steam"), ""); x.older = Json.str(u.get("older"), ""); x.profile = Json.str(u.get("profile"), "{}"); x.seen = Json.lng(u.get("seen"), 0); x.seq = Json.lng(u.get("seq"), 0);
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
            u.put("id", x.id); u.put("name", x.name); u.put("code", x.code); u.put("secret", x.secretHash); u.put("steam", x.steamId); u.put("older", x.older); u.put("profile", x.profile); u.put("seen", x.seen); u.put("seq", x.seq); u.put("events", new ArrayList<Object>(x.events));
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
        if (u == null) return null;
        byte[] h = hash(sec).getBytes(StandardCharsets.UTF_8);
        if (MessageDigest.isEqual(u.secretHash.getBytes(StandardCharsets.UTF_8), h)) return u;
        for (String o : u.older.split(",")) if (!o.isEmpty() && MessageDigest.isEqual(o.getBytes(StandardCharsets.UTF_8), h)) return u;
        return null;
    }

    /** Gives an account a new device secret and keeps the newest few older ones, so other computers stay signed in. */
    static String addDevice(User u) {
        String secret = random(24);
        List<String> keep = new ArrayList<>();
        if (!u.secretHash.isEmpty()) keep.add(u.secretHash);
        for (String o : u.older.split(",")) if (!o.isEmpty()) keep.add(o);
        while (keep.size() > MAX_DEVICES - 1) keep.remove(keep.size() - 1);
        u.older = String.join(",", keep);
        u.secretHash = hash(secret);
        return secret;
    }

    // ---- sign in with Steam (OpenID) --------------------------------------------------------------

    static String enc(String v) { try { return java.net.URLEncoder.encode(v, "UTF-8"); } catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); } }

    /** The address people use to reach this server, as the browser sees it (it comes through the tunnel or proxy). */
    static String baseOf(HttpExchange x) {
        String host = x.getRequestHeaders().getFirst("Host");
        if (host == null || host.isEmpty() || !host.matches("[A-Za-z0-9.:\\-\\[\\]]+")) host = "localhost";
        String proto = x.getRequestHeaders().getFirst("X-Forwarded-Proto");
        if (proto == null || !(proto.equals("https") || proto.equals("http"))) proto = "http";
        return proto + "://" + host;
    }

    static void html(HttpExchange x, int code, String title, String text) throws IOException {
        String page = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><title>" + title + "</title>"
            + "<body style='font-family:system-ui,sans-serif;background:#10141a;color:#e8eef5;display:grid;place-items:center;height:100vh;margin:0'>"
            + "<div style='max-width:420px;padding:28px;text-align:center'><h2 style='margin:0 0 12px'>" + title + "</h2><p style='color:#a8b3c2'>" + text + "</p></div>";
        byte[] b = page.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        x.sendResponseHeaders(code, b.length);
        x.getResponseBody().write(b);
        x.close();
    }

    static void expirePending() { long now = System.currentTimeMillis(); pending.values().removeIf(p -> now - p.made > PENDING_MS); }

    /** Asks Steam whether the sign-in answer is genuine and returns the 17-digit Steam id, or "". */
    static String verifySteam(Map<String, String> q, String expectedReturn) {
        try {
            if (!"id_res".equals(q.get("openid.mode")) || !expectedReturn.equals(q.get("openid.return_to"))) return "";
            String claimed = q.getOrDefault("openid.claimed_id", "");
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^https?://steamcommunity\\.com/openid/id/(\\d{17})$").matcher(claimed);
            if (!m.matches()) return "";
            StringBuilder post = new StringBuilder();
            for (Map.Entry<String, String> e : q.entrySet()) {
                if (!e.getKey().startsWith("openid.")) continue;
                String v = e.getKey().equals("openid.mode") ? "check_authentication" : e.getValue();
                if (post.length() > 0) post.append('&');
                post.append(enc(e.getKey())).append('=').append(enc(v));
            }
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(steamOpenId()).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(12000);
            c.setRequestMethod("POST"); c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            c.getOutputStream().write(post.toString().getBytes(StandardCharsets.UTF_8));
            if (c.getResponseCode() != 200) return "";
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            InputStream in = c.getInputStream();
            byte[] buf = new byte[2048];
            int n;
            while ((n = in.read(buf)) > 0 && o.size() < 8192) o.write(buf, 0, n);
            return new String(o.toByteArray(), StandardCharsets.UTF_8).contains("is_valid:true") ? m.group(1) : "";
        } catch (IOException | RuntimeException e) { return ""; }
    }

    static Map<String, String> allQuery(HttpExchange x) {
        Map<String, String> q = new LinkedHashMap<>();
        String raw = x.getRequestURI().getRawQuery();
        if (raw == null) return q;
        for (String kv : raw.split("&")) {
            int i = kv.indexOf('=');
            try { q.put(java.net.URLDecoder.decode(i < 0 ? kv : kv.substring(0, i), "UTF-8"), i < 0 ? "" : java.net.URLDecoder.decode(kv.substring(i + 1), "UTF-8")); } catch (Exception e) { /* skip */ }
        }
        return q;
    }

    /** A friend's entry: the same, plus the picture address from their shared overview (read again only when their profile changes). */
    static Map<String, Object> pubFriend(User u) {
        Map<String, Object> m = pub(u);
        if (u.profile != u.avatarSrc) {
            u.avatarSrc = u.profile;
            try { u.avatar = Json.str(Json.map(Json.map(Json.parse(u.profile)).get("overview")).get("avatar"), ""); } catch (RuntimeException e) { u.avatar = ""; }
            if (!u.avatar.startsWith("https://") || u.avatar.length() > 300) u.avatar = "";
            try { u.playing = Json.str(Json.map(Json.map(Json.parse(u.profile)).get("playing")).get("name"), ""); } catch (RuntimeException e) { u.playing = ""; }
            if (u.playing.length() > 80) u.playing = u.playing.substring(0, 80);
        }
        if (!u.playing.isEmpty() && System.currentTimeMillis() / 1000 - u.seen < 600) m.put("playing", u.playing);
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
            if (path.equals("/auth/start") && method.equals("GET")) {
                String nonce = query(x, "nonce");
                if (!nonce.matches("[0-9a-f]{32}")) { html(x, 400, "Something is wrong", "This link is not valid. Start again from the app."); return; }
                if (limited(x, "auth", 30, 3600000)) { html(x, 429, "Too many tries", "Wait a little and start again."); return; }
                String back = baseOf(x) + "/auth/return?nonce=" + nonce;
                synchronized (SocialServer.class) {
                    expirePending();
                    if (pending.size() > 2000) pending.clear();
                    Pending pd = new Pending(); pd.returnTo = back; pd.made = System.currentTimeMillis();
                    pending.put(nonce, pd);
                }
                String id = "http://specs.openid.net/auth/2.0/identifier_select";
                String url = steamOpenId() + "?openid.ns=" + enc("http://specs.openid.net/auth/2.0") + "&openid.mode=checkid_setup&openid.return_to=" + enc(back)
                    + "&openid.realm=" + enc(baseOf(x)) + "&openid.identity=" + enc(id) + "&openid.claimed_id=" + enc(id);
                x.getResponseHeaders().set("Location", url);
                x.sendResponseHeaders(302, -1);
                x.close();
                return;
            }
            if (path.equals("/auth/return") && method.equals("GET")) {
                Map<String, String> q = allQuery(x);
                String nonce = q.getOrDefault("nonce", "");
                Pending pd;
                synchronized (SocialServer.class) { expirePending(); pd = pending.get(nonce); }
                if (pd == null) { html(x, 400, "That took too long", "This sign-in has expired. Start again from the app."); return; }
                String sid = verifySteam(q, pd.returnTo);
                if (sid.isEmpty()) { html(x, 400, "Steam did not confirm it", "The sign-in could not be checked. Close this tab and try again from the app."); return; }
                synchronized (SocialServer.class) { pd.steamId = sid; }
                html(x, 200, "You are signed in with Steam", "You can close this tab and go back to Achievement Tracker.");
                return;
            }
            if (path.equals("/auth/claim") && method.equals("POST")) {
                if (limited(x, "claim", 120, 3600000)) { send(x, 429, err("Too many tries. Wait a little.")); return; }
                Map<String, Object> b = body(x);
                String nonce = Json.str(b.get("nonce"), "");
                synchronized (SocialServer.class) {
                    expirePending();
                    Pending pd = pending.get(nonce);
                    if (pd == null) { send(x, 404, err("This sign-in has expired. Start again.")); return; }
                    if (pd.steamId.isEmpty()) { send(x, 202, Collections.<String, Object>singletonMap("pending", true)); return; }
                    pending.remove(nonce);
                    User u = null;
                    for (User c : users.values()) if (pd.steamId.equals(c.steamId)) u = c;
                    boolean existing = u != null;
                    if (u == null) {
                        u = new User();
                        u.id = random(8); u.steamId = pd.steamId;
                        u.name = clean(Json.str(b.get("name"), ""), 24); if (u.name.isEmpty()) u.name = "Player";
                        u.code = newCode(); u.secretHash = "";
                        users.put(u.id, u);
                    }
                    u.seen = System.currentTimeMillis() / 1000;
                    String secret = addDevice(u);
                    save();
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("id", u.id); r.put("secret", secret); r.put("code", u.code); r.put("name", u.name); r.put("existing", existing); r.put("steam", true);
                    send(x, 200, r);
                }
                return;
            }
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
                if (path.equals("/auth/link") && method.equals("POST")) {
                    expirePending();
                    Pending pd = pending.get(Json.str(b.get("nonce"), ""));
                    if (pd == null) { send(x, 404, err("This sign-in has expired. Start again.")); return; }
                    if (pd.steamId.isEmpty()) { send(x, 202, Collections.<String, Object>singletonMap("pending", true)); return; }
                    for (User c : users.values()) if (pd.steamId.equals(c.steamId) && c != me) { pending.remove(Json.str(b.get("nonce"), "")); send(x, 409, err("That Steam account already has a friends account. Sign in with Steam to use it instead.")); return; }
                    pending.remove(Json.str(b.get("nonce"), ""));
                    me.steamId = pd.steamId;
                    save();
                    send(x, 200, Collections.<String, Object>singletonMap("steam", true));
                } else if (path.equals("/me") && method.equals("GET")) {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("id", me.id); r.put("code", me.code); r.put("name", me.name); r.put("steam", !me.steamId.isEmpty());
                    send(x, 200, r);
                } else if (path.equals("/profile") && method.equals("POST")) {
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
