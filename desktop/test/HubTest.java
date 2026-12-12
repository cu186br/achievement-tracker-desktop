package app.achievementtracker.desktop;

import app.achievementtracker.core.*;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.server.SocialServer;
import java.nio.file.*;
import java.util.*;

/** Starts the friends server and runs three people through it: accounts, friends, sharing, messages, parties. */
public class HubTest {
    static int passed, failed;
    static void check(boolean ok, String what) { if (ok) passed++; else { failed++; System.out.println("FAIL: " + what); } }

    static Hub make(String name, String url) throws Exception {
        MemoryStore s = new MemoryStore();
        Showcase.setProfileName(s, name);
        Hub h = new Hub(s);
        h.register(url, name);
        return h;
    }

    public static void main(String[] a) throws Exception {
        Path data = Files.createTempDirectory("hub").resolve("d.json");
        SocialServer.main(new String[]{"18820", data.toString()});
        String url = "http://127.0.0.1:18820";
        Hub ann = make("Ann", url), bob = make("Bob", url), cy = make("Cy", url);
        MemoryStore as = (MemoryStore) store(ann);
        Game g = new Game(1); g.name = "Hades"; g.total = 20; g.collected = 20; g.hours = 30; as.saveGame(g);
        check(ann.registered() && ann.code().length() == 8 && !ann.code().equals(bob.code()), "accounts and friend codes");
        long now = System.currentTimeMillis();
        as.setPref("steam_avatar", "https://avatars.steamstatic.com/abc_full.jpg");
        ann.setSnapshot(Social.snapshot(as, now, 0)); bob.setSnapshot(Social.snapshot(store(bob), now, 0));
        ann.sync(); bob.sync();
        try { ann.add("ZZZZZZZZ"); check(false, "unknown code"); } catch (Hub.HubException e) { check(e.getMessage().contains("friend code"), "unknown code refused"); }
        try { ann.add(ann.code()); check(false, "own code"); } catch (Hub.HubException e) { check(e.getMessage().contains("own"), "own code refused"); }
        final List<String> bobEv = new ArrayList<>(), annEv = new ArrayList<>();
        bob.setListener((w, who, tx) -> bobEv.add(w + ":" + who));
        ann.setListener((w, who, tx) -> annEv.add(w + ":" + who));
        ann.add(" " + bob.code().toLowerCase() + " ");
        bob.sync();
        check(bob.incoming().size() == 1 && bob.incoming().get(0).name.equals("Ann") && ann.waiting().size() == 1 && bob.friends().isEmpty(), "request shows for both");
        check(bobEv.contains("request:Ann"), "a friend request raises a notice");
        bob.sync();
        check(bobEv.stream().filter(x -> x.startsWith("request")).count() == 1, "the same request is not announced twice");
        try { bob.view(ann.waiting().isEmpty() ? "" : bob.incoming().get(0).id); check(false, "view before accept"); } catch (Hub.HubException e) { check(true, "cannot view before accepting"); }
        bob.accept(bob.incoming().get(0).id);
        ann.sync();
        check(ann.friends().size() == 1 && bob.friends().size() == 1 && ann.friends().get(0).name.equals("Bob"), "friends both ways");
        check(annEv.contains("online:Bob"), "a friend coming online raises a notice");
        bob.sync();
        check("https://avatars.steamstatic.com/abc_full.jpg".equals(bob.friends().get(0).avatar), "a friend's picture address comes with the list");
        Hub.View v = bob.view(ann.id());
        check(v.live && "Ann".equals(Json.str(v.profile.get("name"), "")) && v.profile.containsKey("overview") && v.profile.containsKey("badges") && v.profile.containsKey("goals") && v.profile.containsKey("showcase"), "friend profile has all four parts");
        check(Json.lng(Json.map(Json.map(v.profile.get("overview")).get("stats")).get("done"), -1) == 1, "stats are shared");
        store(ann).setPref("soc_share_badges", "0"); store(ann).setPref("soc_share_goals", "0");
        ann.setSnapshot(Social.snapshot(as, now, 0)); ann.sync();
        check(!bob.view(ann.id()).profile.containsKey("badges") && bob.view(ann.id()).profile.containsKey("overview"), "only chosen parts are shared");
        check(bob.friends().get(0).seen > 0, "last seen is tracked");

        // direct messages, including to someone who is not looking right now
        check(bob.sendDm(ann.id(), "hello Ann"), "message sent");
        check(ann.dm(bob.id()).isEmpty(), "not there until Ann looks");
        ann.sync();
        check(ann.dm(bob.id()).size() == 1 && !ann.dm(bob.id()).get(0).mine && ann.unread(bob.id()) == 1 && ann.dm(bob.id()).get(0).text.equals("hello Ann"), "Ann receives it, unread");
        ann.markRead(bob.id());
        check(ann.unread(bob.id()) == 0, "marked read");
        ann.sync();
        check(ann.dm(bob.id()).size() == 1, "polling again does not duplicate");
        check(ann.sendDm(bob.id(), "hi Bob"), "and the other way");
        bob.sync();
        check(bob.dm(ann.id()).size() == 2 && bob.dm(ann.id()).get(1).text.equals("hi Bob") && !bob.dm(ann.id()).get(1).mine, "Bob gets the reply");
        try { cy.sendDm(ann.id(), "psst"); } catch (Hub.HubException e) { /* queued locally */ }
        cy.flushOutbox();
        ann.sync();
        check(ann.dm(cy.id()).isEmpty(), "a stranger cannot message");

        // a party
        ann.createParty("Raid night");
        check(ann.party() != null && ann.party().mine && ann.party().members.size() == 1, "party created");
        try { ann.createParty("two"); check(false, "second party"); } catch (Hub.HubException e) { check(true, "one party at a time"); }
        ann.invite(bob.id());
        bob.sync();
        check(bob.invites().size() == 1 && bob.invites().get(0).name.equals("Raid night") && bob.invites().get(0).hostName.equals("Ann"), "invite arrives");
        try { ann.invite(cy.id()); check(false, "invite stranger"); } catch (Hub.HubException e) { check(true, "only friends can be invited"); }
        bob.acceptInvite(bob.invites().get(0).pid);
        check(bob.party() != null && !bob.party().mine && bob.party().members.size() == 2 && bob.invites().isEmpty(), "member joins");
        bob.sendParty("ready!");
        ann.sendParty("let's go");
        ann.sync(); bob.sync();
        boolean annSees = false, bobSees = false, bobMine = false;
        for (Hub.Msg m : ann.party().msgs) if (m.text.equals("ready!") && m.name.equals("Bob") && !m.mine) annSees = true;
        for (Hub.Msg m : bob.party().msgs) { if (m.text.equals("let's go") && m.name.equals("Ann") && !m.mine) bobSees = true; if (m.text.equals("ready!") && m.mine) bobMine = true; }
        check(annSees && bobSees && bobMine, "both see the whole conversation");
        boolean joined = false; for (Hub.Msg m : ann.party().msgs) if (m.sys && m.text.contains("Bob joined")) joined = true;
        check(joined, "join notice appears");
        bob.leaveParty();
        ann.sync();
        check(bob.party() == null && ann.party().members.size() == 1, "member leaves");
        ann.invite(bob.id()); bob.sync(); bob.acceptInvite(bob.invites().get(0).pid);
        ann.leaveParty();
        bob.sync();
        check(ann.party() == null && bob.party() != null && bob.party().ended, "host ends the party for everyone");
        bob.leaveParty();
        check(bob.party() == null, "member clears the ended party");

        // survives a restart
        Hub bob2 = new Hub(store(bob));
        check(bob2.dm(ann.id()).size() == 2, "chats are kept on this computer");
        // wrong secret
        MemoryStore bad = new MemoryStore(); bad.setPref("soc_url", url); bad.setPref("soc_id", "x"); bad.setPref("soc_secret", "y"); bad.setPref("soc_on", "1");
        Hub hb = new Hub(bad);
        try { hb.add("ABCDEFGH"); check(false, "bad secret"); } catch (Hub.HubException e) { check(e.getMessage().contains("Not signed in"), "wrong secret refused"); }
        // removing
        bob.remove(ann.id());
        ann.sync();
        check(bob.friends().isEmpty() && ann.friends().isEmpty(), "removing a friend works both ways");
        // server down: messages are kept
        ann.add(bob.code()); bob.sync(); bob.accept(bob.incoming().get(0).id); ann.sync();
        SocialServer.stop();
        check(!ann.sendDm(bob.id(), "are you there?"), "server down: message kept, not delivered");
        SocialServer.main(new String[]{"18820", data.toString()});
        ann.flushOutbox();
        bob.sync();
        check(bob.dm(ann.id()).get(bob.dm(ann.id()).size() - 1).text.equals("are you there?") && ann.dm(bob.id()).get(ann.dm(bob.id()).size() - 1).sent, "kept message goes through when the server is back");
        String code0 = cy.code(), id0 = cy.id();
        cy.disconnect();
        check(!Social.on(store(cy)) && Social.registered(store(cy)) && cy.friends().isEmpty(), "disconnect keeps the saved account");
        cy.reconnect(); cy.sync();
        check(Social.on(store(cy)) && cy.code().equals(code0) && cy.id().equals(id0), "reconnect gives the same friend code and id");
        cy.signOut();
        check(!Social.registered(store(cy)), "forget removes the account from this computer");
        // ---- Steam sign-in: a fake Steam answers the server's "is this genuine?" question
        final boolean[] genuine = {true};
        com.sun.net.httpserver.HttpServer fake = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 18821), 0);
        fake.createContext("/openid", ex -> { byte[] b = ("ns:http://specs.openid.net/auth/2.0\nis_valid:" + genuine[0] + "\n").getBytes(); ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close(); });
        fake.start();
        System.setProperty("at.steamopenid", "http://127.0.0.1:18821/openid");
        Hub dee = signInSteam(url, "Dee", "76561190000000001", true);
        check(dee != null && dee.registered() && "1".equals(store(dee).pref("soc_steam", "")), "sign in with Steam makes an account");
        String deeCode = dee.code(), deeId = dee.id();
        Hub dee2 = signInSteam(url, "Someone else", "76561190000000001", true);
        check(dee2 != null && dee2.code().equals(deeCode) && dee2.id().equals(deeId), "signing in again from a new computer gives the same account and friend code");
        dee.sync();
        check(dee.online(), "the first computer stays signed in after another signs in");
        Hub eve = signInSteam(url, "Eve", "76561190000000002", true);
        check(eve != null && !eve.code().equals(deeCode), "a different Steam account gets its own friend code");
        genuine[0] = false;
        check(signInSteam(url, "Mallory", "76561190000000003", false) == null, "a sign-in Steam does not confirm is refused");
        genuine[0] = true;
        Hub old = make("Old", url);
        String oldCode = old.code();
        try { linkWith(old, "76561190000000001"); check(false, "linking a Steam id that already has an account"); } catch (Hub.HubException e) { check(e.getMessage().contains("already has"), "linking a Steam id that already has an account is refused"); }
        linkWith(old, "76561190000000009");
        check("1".equals(store(old).pref("soc_steam", "")) && old.code().equals(oldCode), "an old account can be linked to Steam and keeps its friend code");
        Hub old2 = signInSteam(url, "Old", "76561190000000009", true);
        check(old2 != null && old2.code().equals(oldCode), "the linked old account comes back by signing in with Steam");
        fake.stop(0);
        SocialServer.stop();
        System.out.println(passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    /** Plays the browser and Steam: starts the sign-in, follows the server's redirect, and sends the "Steam says it was them" page back. */
    static String doBrowser(String startUrl, String steamId) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(startUrl).openConnection();
        c.setInstanceFollowRedirects(false);
        String loc = c.getHeaderField("Location");
        String rt = java.net.URLDecoder.decode(loc.substring(loc.indexOf("openid.return_to=") + 17, loc.indexOf("&", loc.indexOf("openid.return_to="))), "UTF-8");
        String back = rt + "&openid.ns=" + java.net.URLEncoder.encode("http://specs.openid.net/auth/2.0", "UTF-8") + "&openid.mode=id_res&openid.return_to=" + java.net.URLEncoder.encode(rt, "UTF-8")
            + "&openid.claimed_id=" + java.net.URLEncoder.encode("https://steamcommunity.com/openid/id/" + steamId, "UTF-8") + "&openid.sig=abc&openid.signed=mode";
        java.net.HttpURLConnection r = (java.net.HttpURLConnection) new java.net.URL(back).openConnection();
        return String.valueOf(r.getResponseCode());
    }

    static Hub signInSteam(String url, String name, String steamId, boolean expect) throws Exception {
        MemoryStore s = new MemoryStore();
        Hub h = new Hub(s);
        String start = h.steamStart(url);
        String code = doBrowser(start, steamId);
        if (!expect) { check(code.equals("400"), "Steam page refused: " + code); return null; }
        h.steamFinish(name);
        return h;
    }

    static void linkWith(Hub h, String steamId) throws Exception {
        String start = h.steamStart(store(h).pref("soc_url", ""));
        doBrowser(start, steamId);
        h.steamLinkFinish();
    }

    static Store store(Hub h) throws Exception {
        java.lang.reflect.Field f = Hub.class.getDeclaredField("store"); f.setAccessible(true);
        return (Store) f.get(h);
    }
}
