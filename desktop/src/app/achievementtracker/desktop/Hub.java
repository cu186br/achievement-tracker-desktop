package app.achievementtracker.desktop;

import app.achievementtracker.core.Json;
import app.achievementtracker.core.Showcase;
import app.achievementtracker.core.Social;
import app.achievementtracker.core.Store;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The connection to the friends server: your account, friends, shared profile, direct messages and the party. The server
 * keeps an inbox of events for you (messages, invites); sync() collects them. Messages written while the server or a
 * friend is out of reach are kept and sent later. Chats are also saved on this computer.
 */
final class Hub {
    static final class HubException extends Exception { HubException(String m) { super(m); } }

    static final class Friend { String id = "", name = "", code = "", avatar = "", playing = ""; long seen; }

    static final class View { Map<String, Object> profile; boolean live; long at; }

    /** One chat line. In a direct chat `mine` says who wrote it; in a party `id`/`name` do. */
    static final class Msg {
        boolean mine, sent = true, read = true, sys;
        String id = "", name = "", text = "";
        long at, n;
    }

    static final class Member { String id = "", name = ""; }

    static final class Party {
        String id = "", name = "", hostId = "";
        boolean mine, ended;
        long seq;
        final List<Member> members = new ArrayList<>();
        final List<Msg> msgs = new ArrayList<>();
    }

    static final class Invite { String pid = "", hostId = "", hostName = "", name = ""; }

    /** Told (on a background thread) when something arrives, so the screen can redraw and say so. kind: dm, party, invite. */
    interface Listener { void changed(String what, String who, String text); }

    private static final int MAX_TEXT = 500, MAX_DM = 200, MAX_PARTY = 300;

    private final Store store;
    private final List<Friend> friends = new ArrayList<>(), incoming = new ArrayList<>(), outgoing = new ArrayList<>();
    private final Map<String, List<Msg>> dms = new LinkedHashMap<>();
    private final List<Invite> invites = new ArrayList<>();
    private Party party;
    private volatile Map<String, Object> snapshot = new LinkedHashMap<>();
    private String pushed = "";
    private volatile Listener listener;
    private volatile int version;
    private volatile boolean online;
    private volatile boolean tried;                  // true once the server has been asked at least once
    private ScheduledExecutorService timer;

    Hub(Store store) {
        this.store = store;
        loadChat();
    }

    void setListener(Listener l) { listener = l; }
    int version() { return version; }
    private void fire(String what, String who, String text) { version++; Listener l = listener; if (l != null) { try { l.changed(what, who, text); } catch (RuntimeException e) { /* the screen is optional */ } } }

    // ---- account --------------------------------------------------------------------------------

    boolean registered() { return Social.registered(store); }
    String code() { return store.pref("soc_code", ""); }
    String url() { return Social.url(store); }
    synchronized String id() { return store.pref("soc_id", ""); }
    /** True when the last contact with the server worked. */
    boolean online() { return online; }

    /** True when the server was asked and could not be reached (so the pages can say "temporarily offline"). */
    boolean unreachable() { return tried && !online; }

    private static String clip(String s, int n) { s = s == null ? "" : s.replaceAll("[\\p{Cntrl}]", " ").trim(); return s.length() > n ? s.substring(0, n) : s; }
    private static Map<String, Object> one(String k, Object v) { Map<String, Object> m = new LinkedHashMap<>(); m.put(k, v); return m; }

    /** Creates your account on the server. */
    void register(String serverUrl, String name) throws HubException {
        String u = serverUrl.trim().replaceAll("/+$", "");
        if (u.isEmpty()) throw new HubException("Enter the server address first.");
        if (!u.startsWith("http")) u = "http://" + u;
        store.setPref("soc_url", u);
        Map<String, Object> r = call("POST", "/register", one("name", name), false);
        store.setPref("soc_id", Json.str(r.get("id"), ""));
        store.setPref("soc_secret", Json.str(r.get("secret"), ""));
        store.setPref("soc_code", Json.str(r.get("code"), ""));
        store.setPref("soc_on", "1");
        store.setPref("soc_since", "0");
        synchronized (this) { dms.clear(); invites.clear(); party = null; friends.clear(); incoming.clear(); outgoing.clear(); saveChat(); }
        pushed = "";
    }

    private String steamNonce = "";

    /** Starts a Steam sign-in: returns the address to open in the browser. Steam checks who you are; this program never sees your Steam password. */
    synchronized String steamStart(String serverUrl) throws HubException {
        String u = serverUrl.trim().replaceAll("/+$", "");
        if (u.isEmpty()) throw new HubException("Enter the server address first.");
        if (!u.startsWith("http")) u = "http://" + u;
        store.setPref("soc_url", u);
        byte[] r = new byte[16];
        new java.security.SecureRandom().nextBytes(r);
        StringBuilder n = new StringBuilder();
        for (byte b : r) n.append(String.format("%02x", b));
        steamNonce = n.toString();
        return u + "/auth/start?nonce=" + steamNonce;
    }

    /** Waits (up to five minutes) for the Steam sign-in in the browser, then connects with the account for that Steam id: the same friend code and friends as before, or a new one the first time. */
    void steamFinish(String name) throws HubException {
        String nonce;
        synchronized (this) { nonce = steamNonce; }
        if (nonce.isEmpty()) throw new HubException("Start the Steam sign-in first.");
        long end = System.currentTimeMillis() + 5 * 60 * 1000L;
        Map<String, Object> r = null;
        while (System.currentTimeMillis() < end) {
            Map<String, Object> o = call("POST", "/auth/claim", mapOf("nonce", nonce, "name", name), false);
            if (!Boolean.TRUE.equals(o.get("pending"))) { r = o; break; }
            try { Thread.sleep(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new HubException("Cancelled."); }
        }
        if (r == null) throw new HubException("The Steam sign-in was not finished in time. Try again.");
        synchronized (this) { steamNonce = ""; }
        String newId = Json.str(r.get("id"), "");
        boolean sameAccount = newId.equals(store.pref("soc_id", ""));
        store.setPref("soc_id", newId);
        store.setPref("soc_secret", Json.str(r.get("secret"), ""));
        store.setPref("soc_code", Json.str(r.get("code"), ""));
        store.setPref("soc_steam", "1");
        store.setPref("soc_on", "1");
        if (!sameAccount) {
            store.setPref("soc_since", "0");
            synchronized (this) { dms.clear(); invites.clear(); party = null; friends.clear(); incoming.clear(); outgoing.clear(); saveChat(); }
        }
        String nm = Json.str(r.get("name"), "");
        if (!nm.isEmpty()) Showcase.setProfileName(store, nm);
        pushed = "";
    }

    /** Ties the account you are using to your Steam id, so it can be got back on any computer. */
    void steamLinkFinish() throws HubException {
        String nonce;
        synchronized (this) { nonce = steamNonce; }
        if (nonce.isEmpty()) throw new HubException("Start the Steam sign-in first.");
        long end = System.currentTimeMillis() + 5 * 60 * 1000L;
        while (System.currentTimeMillis() < end) {
            Map<String, Object> o = post("/auth/link", one("nonce", nonce));
            if (!Boolean.TRUE.equals(o.get("pending"))) { synchronized (this) { steamNonce = ""; } store.setPref("soc_steam", "1"); version++; return; }
            try { Thread.sleep(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new HubException("Cancelled."); }
        }
        throw new HubException("The Steam sign-in was not finished in time. Try again.");
    }

    private static Map<String, Object> mapOf(String k1, Object v1, String k2, Object v2) { Map<String, Object> m = new LinkedHashMap<>(); m.put(k1, v1); m.put(k2, v2); return m; }

    /** Disconnects but keeps the account's ID and secret here, so reconnecting gives the same friend code and friends. */
    void disconnect() {
        stop();
        store.setPref("soc_on", "0");
        synchronized (this) { friends.clear(); incoming.clear(); outgoing.clear(); }
        version++;
    }

    /** Turns the saved account back on. */
    void reconnect() throws HubException {
        if (!Social.registered(store)) throw new HubException("There is no saved account to reconnect to.");
        store.setPref("soc_on", "1");
        pushed = "";
    }

    /** Forgets this account on this computer (the server keeps it, but it can no longer be used from here). */
    void signOut() {
        stop();
        store.setPref("soc_id", ""); store.setPref("soc_secret", ""); store.setPref("soc_code", ""); store.setPref("soc_on", "0"); store.setPref("soc_steam", "");
        synchronized (this) { friends.clear(); incoming.clear(); outgoing.clear(); }
        version++;
    }

    // ---- network --------------------------------------------------------------------------------

    /** Sends one request to the friends server and returns its JSON answer; marks the server as offline when it cannot be reached. */
    private Map<String, Object> call(String method, String path, Object body, boolean auth) throws HubException {
        String base = url();
        if (base.isEmpty()) throw new HubException("Enter the server address first.");
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) java.net.URI.create(base + path).toURL().openConnection();
            c.setConnectTimeout(6000); c.setReadTimeout(15000);
            c.setRequestMethod(method);
            c.setRequestProperty("Content-Type", "application/json");
            if (auth) { c.setRequestProperty("X-Id", store.pref("soc_id", "")); c.setRequestProperty("X-Secret", store.pref("soc_secret", "")); }
            if (body != null) { c.setDoOutput(true); try (OutputStream o = c.getOutputStream()) { o.write(Json.write(body).getBytes(StandardCharsets.UTF_8)); } }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            Map<String, Object> out = new LinkedHashMap<>();
            if (in != null) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) { o.write(buf, 0, n); if (o.size() > 3_000_000) break; }
                try { out = Json.map(Json.parse(new String(o.toByteArray(), StandardCharsets.UTF_8))); } catch (RuntimeException e) { /* empty */ }
            }
            if (!online || !tried) { online = true; tried = true; version++; }      // the pages redraw when this changes
            if (code >= 400) throw new HubException(Json.str(out.get("error"), "The server answered " + code + "."));
            return out;
        } catch (IOException | IllegalArgumentException e) {
            if (online || !tried) { online = false; tried = true; version++; }
            throw new HubException("Could not reach the server (" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()) + ").");
        } finally { if (c != null) c.disconnect(); }
    }

    private Map<String, Object> post(String path, Object body) throws HubException { return call("POST", path, body, true); }

    /** Collects what is new (friends, requests, messages, invites, the party) and sends your shared profile if it changed. */
    void sync() {
        if (!registered()) return;
        try {
            String snap = Json.write(snapshot);
            if (!snap.equals("{}") && !snap.equals(pushed)) { call("POST", "/profile", snapshot, true); pushed = snap; }
        } catch (HubException e) { return; }
        flushOutbox();
        try { poll(); } catch (HubException e) { /* offline: next time */ }
    }

    private final Object pollLock = new Object();

    private void poll() throws HubException {
        synchronized (pollLock) { pollOnce(); }
    }

    private final Set<String> onlineIds = new HashSet<>();             // friends who were online at the last poll
    private final Map<String, Long> toldOnline = new HashMap<>();   // when each was last announced, so a flickering connection is not announced again and again
    private boolean polled;

    /** Asks the server for everything new since the last time (friends, requests, messages, party) and stores the answer. */
    private void pollOnce() throws HubException {
        long since = 0;
        try { since = Long.parseLong(store.pref("soc_since", "0")); } catch (NumberFormatException e) { /* 0 */ }
        Map<String, Object> r = call("GET", "/poll?since=" + since, null, true);
        List<String[]> notes = new ArrayList<>();
        synchronized (this) {
            friends.clear(); incoming.clear(); outgoing.clear();
            for (Object o : Json.list(r.get("friends"))) friends.add(person(o));
            store.setPref("soc_friends", String.valueOf(friends.size()));
            for (Object o : Json.list(r.get("incoming"))) incoming.add(person(o));
            for (Object o : Json.list(r.get("outgoing"))) outgoing.add(person(o));
            long nowS = System.currentTimeMillis() / 1000;
            Set<String> nowOn = new HashSet<>();
            for (Friend f : friends) {
                if (f.seen > 0 && nowS - f.seen < 90) {
                    nowOn.add(f.id);
                    Long told = toldOnline.get(f.id);
                    if (polled && !onlineIds.contains(f.id) && (told == null || nowS - told > 600)) { toldOnline.put(f.id, nowS); notes.add(new String[]{"online", f.name, ""}); }
                }
            }
            onlineIds.clear(); onlineIds.addAll(nowOn);
            Set<String> told = new LinkedHashSet<>(Arrays.asList(store.pref("soc_req_told", "").split(",")));      // requests already announced, kept across restarts
            Set<String> still = new LinkedHashSet<>();
            for (Friend f : incoming) { still.add(f.id); if (!told.contains(f.id)) notes.add(new String[]{"request", f.name, ""}); }
            store.setPref("soc_req_told", String.join(",", still));
            polled = true;
            invites.clear();
            for (Object o : Json.list(r.get("invites"))) {
                Map<String, Object> m = Json.map(o);
                Invite i = new Invite();
                i.pid = Json.str(m.get("pid"), ""); i.name = Json.str(m.get("name"), ""); i.hostId = Json.str(m.get("hostId"), ""); i.hostName = Json.str(m.get("hostName"), "");
                invites.add(i);
            }
            Map<String, Object> pv = Json.map(r.get("party"));
            if (pv.isEmpty()) { if (party != null) party.ended = true; }
            else {
                String pid = Json.str(pv.get("id"), "");
                if (party == null || !party.id.equals(pid)) { party = new Party(); party.id = pid; }
                party.name = Json.str(pv.get("name"), ""); party.hostId = Json.str(pv.get("host"), ""); party.mine = party.hostId.equals(id()); party.ended = false;
                party.members.clear();
                for (Object o : Json.list(pv.get("members"))) { Map<String, Object> m = Json.map(o); Member mb = new Member(); mb.id = Json.str(m.get("id"), ""); mb.name = Json.str(m.get("name"), ""); party.members.add(mb); }
            }
            long top = since;
            for (Object o : Json.list(r.get("events"))) {
                Map<String, Object> e = Json.map(o);
                long seq = Json.lng(e.get("seq"), 0);
                if (seq <= since) continue;
                top = Math.max(top, seq);
                String k = Json.str(e.get("k"), ""), text = Json.str(e.get("text"), ""), name = Json.str(e.get("name"), ""), from = Json.str(e.get("from"), "");
                long at = Json.lng(e.get("at"), 0);
                if (k.equals("dm")) {
                    Msg g = new Msg(); g.text = text; g.at = at; g.read = false; g.name = name;
                    addDm(from, g);
                    notes.add(new String[]{"dm", name, text});
                } else if (k.equals("invite")) {
                    notes.add(new String[]{"invite", Json.str(e.get("fromName"), ""), Json.str(e.get("name"), "")});
                } else if ((k.equals("pmsg") || k.equals("psys")) && party != null && party.id.equals(Json.str(e.get("pid"), ""))) {
                    Msg g = new Msg(); g.text = text; g.at = at; g.n = seq; g.sys = k.equals("psys");
                    if (!g.sys) { g.id = from; g.name = name; g.mine = from.equals(id()); }
                    party.msgs.add(g);
                    while (party.msgs.size() > MAX_PARTY) party.msgs.remove(0);
                    if (!g.sys && !g.mine) notes.add(new String[]{"party", name, text});
                } else if (k.equals("pend") && party != null && party.id.equals(Json.str(e.get("pid"), ""))) {
                    Msg g = new Msg(); g.text = text; g.at = at; g.sys = true; party.msgs.add(g); party.ended = true;
                }
            }
            store.setPref("soc_since", String.valueOf(top));
            saveChat();
        }
        version++;
        for (String[] n : notes) fire(n[0], n[1], n[2]);
    }

    private static Friend person(Object o) {
        Map<String, Object> m = Json.map(o);
        Friend f = new Friend();
        f.id = Json.str(m.get("id"), ""); f.name = Json.str(m.get("name"), ""); f.code = Json.str(m.get("code"), ""); f.seen = Json.lng(m.get("seen"), 0); f.avatar = Json.str(m.get("avatar"), ""); f.playing = Json.str(m.get("playing"), "");
        return f;
    }

    /** Starts collecting in the background every few seconds. */
    synchronized void start() {
        if (timer != null || !registered()) return;
        timer = Executors.newSingleThreadScheduledExecutor(r -> { Thread t = new Thread(r, "friends-sync"); t.setDaemon(true); return t; });
        timer.scheduleWithFixedDelay(() -> { try { sync(); } catch (RuntimeException e) { /* keep going */ } }, 0, 8, TimeUnit.SECONDS);
    }

    synchronized void stop() { if (timer != null) { timer.shutdownNow(); timer = null; } }

    boolean running() { return timer != null; }

    /** The profile friends get when they ask; sent to the server by the next sync. Build it on the screen thread. */
    void setSnapshot(Map<String, Object> s) { snapshot = s; }

    // ---- friends --------------------------------------------------------------------------------

    synchronized List<Friend> friends() { return new ArrayList<>(friends); }
    synchronized List<Friend> waiting() { return new ArrayList<>(outgoing); }
    synchronized List<Friend> incoming() { return new ArrayList<>(incoming); }

    void add(String code) throws HubException { post("/friends/request", one("code", code.trim().toUpperCase(java.util.Locale.ROOT).replace(" ", ""))); refreshNow(); }
    void accept(String id) throws HubException { post("/friends/accept", one("id", id)); refreshNow(); }
    void decline(String id) throws HubException { post("/friends/decline", one("id", id)); refreshNow(); }
    void remove(String id) throws HubException { post("/friends/remove", one("id", id)); store.setPref("soc_cache_" + id, ""); refreshNow(); }

    /** Looks at the server again straight away (after you did something). */
    void refreshNow() { try { poll(); } catch (HubException e) { /* offline */ } }

    /** A friend's shared profile. If the server is out of reach, the last one fetched (live = false). */
    View view(String id) throws HubException {
        View v = new View();
        try {
            Map<String, Object> r = call("GET", "/friend?id=" + id, null, true);
            v.profile = Json.map(r.get("profile")); v.live = true; v.at = Json.lng(r.get("seen"), System.currentTimeMillis() / 1000);
            Map<String, Object> keep = new LinkedHashMap<>();
            keep.put("at", v.at); keep.put("p", v.profile);
            store.setPref("soc_cache_" + id, Json.write(keep));
            return v;
        } catch (HubException e) {
            if (online) throw e;                      // the server answered with a refusal: not friends
            String cached = store.pref("soc_cache_" + id, "");
            if (!cached.isEmpty()) {
                try {
                    Map<String, Object> m = Json.map(Json.parse(cached));
                    v.profile = Json.map(m.get("p")); v.at = Json.lng(m.get("at"), 0); v.live = false;
                    return v;
                } catch (RuntimeException ignored) { /* no cache */ }
            }
            throw e;
        }
    }

    // ---- chat storage ---------------------------------------------------------------------------

    private static Msg msgFrom(Map<String, Object> m) {
        Msg g = new Msg();
        g.mine = Json.bool(m.get("m"), false); g.sent = Json.bool(m.get("s"), true); g.read = Json.bool(m.get("r"), true); g.sys = Json.bool(m.get("y"), false);
        g.id = Json.str(m.get("i"), ""); g.name = Json.str(m.get("a"), ""); g.text = Json.str(m.get("t"), ""); g.at = Json.lng(m.get("at"), 0); g.n = Json.lng(m.get("n"), 0);
        return g;
    }

    private static Map<String, Object> msgTo(Msg g) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("m", g.mine); m.put("s", g.sent); m.put("r", g.read); m.put("y", g.sys); m.put("i", g.id); m.put("a", g.name); m.put("t", g.text); m.put("at", g.at); m.put("n", g.n);
        return m;
    }

    private synchronized void loadChat() {
        dms.clear(); invites.clear(); party = null;
        try {
            for (Map.Entry<String, Object> e : Json.map(Json.parse(store.pref("soc_dms", "{}"))).entrySet()) {
                List<Msg> l = new ArrayList<>();
                for (Object o : Json.list(e.getValue())) l.add(msgFrom(Json.map(o)));
                dms.put(e.getKey(), l);
            }
            Map<String, Object> p = Json.map(Json.parse(store.pref("soc_party", "{}")));
            if (!Json.str(p.get("id"), "").isEmpty()) {
                Party q = new Party();
                q.id = Json.str(p.get("id"), ""); q.name = Json.str(p.get("name"), ""); q.hostId = Json.str(p.get("host"), ""); q.mine = Json.bool(p.get("mine"), false); q.ended = Json.bool(p.get("ended"), false);
                for (Object o : Json.list(p.get("members"))) { Map<String, Object> m = Json.map(o); Member mb = new Member(); mb.id = Json.str(m.get("id"), ""); mb.name = Json.str(m.get("name"), ""); q.members.add(mb); }
                for (Object o : Json.list(p.get("msgs"))) q.msgs.add(msgFrom(Json.map(o)));
                party = q;
            }
        } catch (RuntimeException e) { dms.clear(); party = null; }
    }

    private synchronized void saveChat() {
        Map<String, Object> all = new LinkedHashMap<>();
        for (Map.Entry<String, List<Msg>> e : dms.entrySet()) { List<Object> l = new ArrayList<>(); for (Msg g : e.getValue()) l.add(msgTo(g)); all.put(e.getKey(), l); }
        store.setPref("soc_dms", Json.write(all));
        if (party == null) { store.setPref("soc_party", "{}"); return; }
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id", party.id); p.put("name", party.name); p.put("host", party.hostId); p.put("mine", party.mine); p.put("ended", party.ended);
        List<Object> ml = new ArrayList<>(), mg = new ArrayList<>();
        for (Member m : party.members) { Map<String, Object> x = new LinkedHashMap<>(); x.put("id", m.id); x.put("name", m.name); ml.add(x); }
        for (Msg g : party.msgs) mg.add(msgTo(g));
        p.put("members", ml); p.put("msgs", mg);
        store.setPref("soc_party", Json.write(p));
    }

    private void addDm(String friendId, Msg g) {
        List<Msg> l = dms.computeIfAbsent(friendId, k -> new ArrayList<>());
        l.add(g);
        while (l.size() > MAX_DM) l.remove(0);
    }

    // ---- direct messages ------------------------------------------------------------------------

    synchronized List<Msg> dm(String friendId) { return new ArrayList<>(dms.getOrDefault(friendId, new ArrayList<Msg>())); }
    synchronized int unread(String friendId) { int n = 0; for (Msg g : dms.getOrDefault(friendId, new ArrayList<Msg>())) if (!g.mine && !g.read) n++; return n; }
    synchronized void markRead(String friendId) {
        boolean any = false;
        for (Msg g : dms.getOrDefault(friendId, new ArrayList<Msg>())) if (!g.read) { g.read = true; any = true; }
        if (any) { saveChat(); version++; }
    }

    /** Writes a message and sends it. If the server cannot be reached it is kept and sent later; returns true when delivered. */
    boolean sendDm(String friendId, String text) throws HubException {
        text = clip(text, MAX_TEXT);
        if (text.isEmpty()) return true;
        synchronized (this) {
            Msg g = new Msg(); g.mine = true; g.sent = false; g.text = text; g.at = System.currentTimeMillis() / 1000;
            addDm(friendId, g);
            saveChat();
            version++;
        }
        flushOutbox();
        synchronized (this) { for (Msg g : dms.get(friendId)) if (g.mine && !g.sent) return false; }
        return true;
    }

    /** Sends every message that was written while the server was out of reach. */
    void flushOutbox() {
        List<String> ids;
        synchronized (this) { ids = new ArrayList<>(dms.keySet()); }
        for (String id : ids) {
            while (true) {
                Msg next = null;
                synchronized (this) { for (Msg g : dms.get(id)) if (g.mine && !g.sent) { next = g; break; } }
                if (next == null) break;
                Map<String, Object> b = one("to", id); b.put("text", next.text);
                try { post("/dm", b); }
                catch (HubException e) { if (!online) break; synchronized (this) { dms.get(id).remove(next); saveChat(); version++; } continue; }   // refused (no longer friends): drop it
                synchronized (this) { next.sent = true; saveChat(); version++; }
            }
        }
    }

    // ---- parties --------------------------------------------------------------------------------

    synchronized Party party() { return party; }
    synchronized List<Invite> invites() { return new ArrayList<>(invites); }

    void createParty(String name) throws HubException {
        post("/party/create", one("name", clip(name, 30)));
        synchronized (this) { party = null; }
        refreshNow();
    }

    void invite(String friendId) throws HubException { post("/party/invite", one("id", friendId)); refreshNow(); }

    void acceptInvite(String pid) throws HubException {
        post("/party/join", one("pid", pid));
        synchronized (this) { party = null; }
        refreshNow();
    }

    void declineInvite(String pid) { try { post("/party/decline", one("pid", pid)); } catch (HubException e) { /* offline */ } refreshNow(); }

    void sendParty(String text) throws HubException {
        text = clip(text, MAX_TEXT);
        if (text.isEmpty()) return;
        post("/party/msg", one("text", text));
        refreshNow();
    }

    /** Leaves the party (the host ending it ends it for everyone). */
    void leaveParty() {
        try { post("/party/leave", new LinkedHashMap<String, Object>()); } catch (HubException e) { /* already gone or offline */ }
        synchronized (this) { party = null; saveChat(); version++; }
        refreshNow();
    }
}
