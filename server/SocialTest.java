import app.achievementtracker.core.*;
import app.achievementtracker.core.Models.Game;
import java.nio.file.*;
import java.util.*;

/** Starts the friends server and runs two players through it. */
public class SocialTest {
    static int passed, failed;
    static void check(boolean ok, String what) { if (ok) passed++; else { failed++; System.out.println("FAIL: " + what); } }

    public static void main(String[] a) throws Exception {
        Path data = Files.createTempDirectory("soc").resolve("d.json");
        SocialServer.main(new String[]{"18787", data.toString()});
        MemoryStore p1 = new MemoryStore(), p2 = new MemoryStore(), p3 = new MemoryStore();
        String url = "http://127.0.0.1:18787";
        Game g = new Game(1); g.name = "Hades"; g.total = 20; g.collected = 20; g.hours = 30; p1.saveGame(g);
        Showcase.setProfileName(p1, "Ann"); Showcase.setProfileName(p2, "Bob");
        check(!Social.registered(p1), "not registered at first");
        Social.register(p1, url, "Ann"); Social.register(p2, url, "Bob"); Social.register(p3, url, "Cy");
        check(Social.registered(p1) && Social.code(p1).length() == 8 && !Social.code(p1).equals(Social.code(p2)), "friend codes are issued");
        long now = System.currentTimeMillis();
        Social.publish(p1, now, 0); Social.publish(p2, now, 0);
        try { Social.request(p1, "ZZZZZZZZ"); check(false, "unknown code"); } catch (Social.SocialException e) { check(e.getMessage().contains("friend code"), "unknown code is refused"); }
        try { Social.request(p1, Social.code(p1)); check(false, "own code"); } catch (Social.SocialException e) { check(e.getMessage().contains("own"), "own code is refused"); }
        Social.request(p1, " " + Social.code(p2).toLowerCase() + " ");
        Social.Lists l2 = Social.lists(p2), l1 = Social.lists(p1);
        check(l2.incoming.size() == 1 && l2.incoming.get(0).name.equals("Ann") && l1.outgoing.size() == 1 && l2.friends.isEmpty(), "request shows for both");
        try { Social.view(p2, l2.incoming.get(0).id); check(false, "view before friends"); } catch (Social.SocialException e) { check(true, "cannot view before accepting"); }
        Social.accept(p2, l2.incoming.get(0).id);
        l1 = Social.lists(p1); l2 = Social.lists(p2);
        check(l1.friends.size() == 1 && l2.friends.size() == 1 && l1.friends.get(0).name.equals("Bob") && l2.incoming.isEmpty(), "accepted: friends both ways");
        Map<String, Object> prof = Social.view(p2, l2.friends.get(0).id);
        check("Ann".equals(Json.str(prof.get("name"), "")) && Json.map(prof.get("overview")).containsKey("stats") && prof.containsKey("badges") && prof.containsKey("goals") && prof.containsKey("showcase"), "friend profile has all four parts");
        check(Json.lng(Json.map(Json.map(prof.get("overview")).get("stats")).get("done"), -1) == 1, "stats are shared");
        p1.setPref("soc_share_badges", "0"); p1.setPref("soc_share_goals", "0");
        Social.publish(p1, now, 0);
        prof = Social.view(p2, l2.friends.get(0).id);
        check(!prof.containsKey("badges") && !prof.containsKey("goals") && prof.containsKey("overview"), "only chosen parts are shared");
        Social.request(p3, Social.code(p1));
        Social.Lists l3 = Social.lists(p1);
        Social.decline(p1, l3.incoming.get(0).id);
        check(Social.lists(p1).incoming.isEmpty() && Social.lists(p3).friends.isEmpty(), "decline removes the request");
        try { Social.view(p3, l1.friends.get(0).id); check(false, "stranger"); } catch (Social.SocialException e) { check(true, "strangers cannot view"); }
        // asking each other at once makes them friends
        Social.request(p3, Social.code(p2)); Social.request(p2, Social.code(p3));
        check(Social.lists(p2).friends.size() == 2, "mutual requests become friends");
        Social.remove(p1, l1.friends.get(0).id);
        check(Social.lists(p1).friends.isEmpty() && Social.lists(p2).friends.size() == 1, "removing a friend works both ways");
        MemoryStore bad = new MemoryStore(); bad.setPref("soc_url", url); bad.setPref("soc_id", "x"); bad.setPref("soc_secret", "y");
        try { Social.lists(bad); check(false, "bad secret"); } catch (Social.SocialException e) { check(e.getMessage().contains("Not signed in"), "wrong secret is refused"); }
        Social.signOut(p1);
        check(!Social.registered(p1), "sign out");
        System.out.println(passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
