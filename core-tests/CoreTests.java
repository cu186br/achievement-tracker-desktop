import app.achievementtracker.core.*;
import app.achievementtracker.core.Models.*;
import java.io.IOException;
import java.util.*;

public class CoreTests {
    static int pass = 0, fail = 0;
    static void check(boolean ok, String name) { if (ok) pass++; else { fail++; System.out.println("FAIL: " + name); } }

    /** A fake Steam. Routes by substring; records every address asked for. */
    static class Fake implements Http {
        final List<String> urls = new ArrayList<>();
        final Map<String, Response> routes = new LinkedHashMap<>();
        int rateLimitAfter = -1;
        public Response get(String url) throws IOException {
            urls.add(url);
            if (rateLimitAfter >= 0 && urls.size() > rateLimitAfter) return new Response(429, "");
            for (Map.Entry<String, Response> e : routes.entrySet()) if (url.contains(e.getKey())) return e.getValue();
            return new Response(404, "");
        }
        public Response post(String url, String body) throws IOException { return get(url); }
        public Response send(String method, String url, java.util.Map<String, String> headers, String contentType, String body) throws IOException { sent.add(new String[]{method, url, body == null ? "" : body, headers == null ? "" : String.valueOf(headers.get("Authorization"))}); return get(url); }
        final List<String[]> sent = new ArrayList<>();
    }

    static String owned(String... games) { return "{\"response\":{\"games\":[" + String.join(",", games) + "]}}"; }
    static String g(int id, String name, int min, long last) { return "{\"appid\":" + id + ",\"name\":\"" + name + "\",\"playtime_forever\":" + min + ",\"rtime_last_played\":" + last + "}"; }
    static String ach(String api, boolean got) { return "{\"apiname\":\"" + api + "\",\"name\":\"N" + api + "\",\"description\":\"D\",\"achieved\":" + (got ? 1 : 0) + ",\"unlocktime\":" + (got ? 100 : 0) + "}"; }
    static String achs(String... a) { return "{\"playerstats\":{\"achievements\":[" + String.join(",", a) + "]}}"; }

    public static void main(String[] a) throws Exception {
        json();
        steamParsing();
        tracker();
        wishlist();
        status();
        buyAndInsights();
        retro();
        google();
        scriptLink();
        alerts();
        grid();
        features();
        extras();
        storeInfo();
        roleNames();
        appUpdate();
        backfill();
        priceHook();
        priceLabel();
        favourites();
        achPins();
        raPoints();
        recentGames();
        rarity();
        hideNoAchievements();
        sortByShare();
        accentsAndHardcore();
        countrySwitch();
        System.out.println(pass + " passed, " + fail + " failed");
        System.exit(fail == 0 ? 0 : 1);
    }

    static void countrySwitch() {
        MemoryStore st = new MemoryStore();
        st.setPref("price_cc", "ca");
        st.setPref("prices", "{\"620\":[299,1499,80,299,1,2,1000,\"CAD\",\"CDN$ 2.99\",\"CDN$ 14.99\"]}");
        st.setPref("prices_cc", "ca");
        check(Prices.load(st).size() == 1, "prices read for the same country");
        st.setPref("price_cc", "gb");
        check(Prices.load(st).isEmpty(), "prices from another country are dropped");
    }

    static void accentsAndHardcore() {
        check(ManualHours.parse("12") == 12 && ManualHours.parse("12,5") == 12.5 && ManualHours.parse("12h 30m") == 12.5 && ManualHours.parse("12:30") == 12.5 && ManualHours.parse("90m") == 1.5, "played hours are read in every style");
        check(ManualHours.parse("abc") < 0 && ManualHours.parse("-3") < 0 && ManualHours.parse("") < 0 && ManualHours.parse("0") == 0, "bad hours are refused, zero clears");
        { MemoryStore mh = new MemoryStore(); ManualHours.setRetro(mh, 5, 10.25); ManualHours.setRetro(mh, 7, 2); check(ManualHours.retro(mh, 5) == 10.3 || ManualHours.retro(mh, 5) == 10.2, "retro hours stored"); check(Math.abs(ManualHours.retroTotal(mh) - (ManualHours.retro(mh, 5) + 2)) < 1e-9, "retro hours total"); ManualHours.setRetro(mh, 5, 0); check(ManualHours.retro(mh, 5) == 0 && ManualHours.retro(mh, 7) == 2, "retro hours cleared one by one"); }
        check(GridData.fold("Pok\u00e9mon Red").equals("pokemon red"), "fold accents");
        java.util.List<RetroGame> rs = new java.util.ArrayList<>();
        RetroGame g = new RetroGame(1); g.title = "Pok\u00e9mon Red"; g.total = 20; g.collected = 10; g.hardcore = 5; rs.add(g);
        check(GridData.retro(rs).filtered("pokemon", "").rows.size() == 1, "search ignores accents");
        check(GridData.retro(rs).filtered("POKEMON", "").rows.size() == 1, "search ignores case");
        int pct = -1;
        GridData reg = GridData.retro(rs, false), hc = GridData.retro(rs, true);
        for (int i = 0; i < reg.cols.size(); i++) if (reg.cols.get(i).id.equals("pct")) pct = i;
        check(((Double) reg.rows.get(0).v[pct]) == 50.0 && ((Double) hc.rows.get(0).v[pct]) == 25.0, "hardcore percent");
    }

    static void sortByShare() {
        java.util.List<Models.Game> gs = new java.util.ArrayList<>();
        int[][] d = {{10, 100}, {9, 10}, {5, 5}, {3, 50}, {0, 0}};
        for (int i = 0; i < d.length; i++) { Models.Game g = new Models.Game(i + 1); g.name = "G" + i; g.collected = d[i][0]; g.total = d[i][1]; gs.add(g); }
        GridData gd = GridData.steam(gs, 0, 30);
        int c = -1;
        for (int i = 0; i < gd.cols.size(); i++) if (gd.cols.get(i).id.equals("got")) c = i;
        GridData up = gd.sorted(c, false);
        check(up.rows.get(0).key == 3 && up.rows.get(1).key == 2 && up.rows.get(2).key == 1, "collected sorts by share, 100% first");
        check(up.rows.get(up.rows.size() - 1).key == 5, "no-total game goes last");
        GridData dn = gd.sorted(c, true);
        check(dn.rows.get(0).key == 4 && dn.rows.get(1).key == 1, "collected sort ascending by share");
    }

    static void hideNoAchievements() {
        java.util.List<Models.Game> gs = new java.util.ArrayList<>();
        int[][] d = {{3, 10}, {0, 0}, {5, 5}};
        for (int i = 0; i < d.length; i++) { Models.Game g = new Models.Game(i + 1); g.name = "G" + i; g.collected = d[i][0]; g.total = d[i][1]; gs.add(g); }
        GridData gd = GridData.steam(gs, 0, 30);
        check(gd.rows.size() == 3 && gd.withAchievements().rows.size() == 2, "hide games with no achievements");
        check(GridData.buy(new java.util.ArrayList<Models.BuyItem>()).withAchievements().rows.isEmpty(), "other lists are left alone");
    }

    static void rarity() {
        MemoryStore st = new MemoryStore();
        java.util.List<Rarity.Own> l = new java.util.ArrayList<>();
        l.add(new Rarity.Own(5, "Common", "", 80, 1)); l.add(new Rarity.Own(5, "Rare", "kill it", 2.5, 2)); l.add(new Rarity.Own(5, "Mid", "", 30, 3));
        Rarity.save(st, 5, l);
        java.util.List<Rarity.Own> got = Rarity.forGame(st, 5);
        check(got.size() == 2 && got.get(0).name.equals("Rare") && got.get(0).pct == 2.5 && got.get(0).desc.equals("kill it"), "rarity keeps the rare ones, rarest first");
        Rarity.save(st, -9, java.util.Collections.singletonList(new Rarity.Own(-9, "Retro rare", "", 1.0, 0)));
        java.util.List<Rarity.Own> top = Rarity.rarest(st, 5);
        check(top.size() == 3 && top.get(0).name.equals("Retro rare") && top.get(1).name.equals("Rare"), "rarest across steam and retro");
        Rarity.save(st, 5, new java.util.ArrayList<Rarity.Own>());
        check(Rarity.forGame(st, 5).isEmpty() && Rarity.rarest(st, 5).size() == 1, "rarity cleared for a game");
        Rarity.save(st, 5, new java.util.ArrayList<Rarity.Own>(java.util.Arrays.asList(new Rarity.Own(5, "Rare", "kill it", 2.5, 2), new Rarity.Own(5, "Rarer", "", 0.5, 3))));
        check(AchShowcase.rarest(st, 2).size() == 2 && AchShowcase.rarest(st, 2).get(0).title.equals("Rarer") && AchShowcase.rarest(st, 2).get(0).type.equals("rare") && !AchShowcase.customRare(st), "rare card lists the rarest first");
        Rarity.Own common = new Rarity.Own(7, "Easy one", "do it", 85, 5), unk = new Rarity.Own(7, "Mystery", "", -1, 6);
        check(AchShowcase.add(st, "ach", common) && !AchShowcase.add(st, "ach", common) && AchShowcase.chosen(st).size() == 1 && AchShowcase.chosen(st).get(0).type.equals("ach"), "any earned achievement can be chosen, no duplicates");
        check(AchShowcase.chosen(st).get(0).subtitle.contains("85%"), "a chosen achievement keeps its own rate");
        AchShowcase.add(st, "ach", unk);
        check(AchShowcase.chosen(st).size() == 2 && !AchShowcase.chosen(st).get(1).subtitle.contains("%"), "an unknown rate shows no percent");
        AchShowcase.move(st, "ach", AchShowcase.keyOf(unk), -1);
        check(AchShowcase.chosen(st).get(0).title.equals("Mystery"), "achievement showcase reorders");
        for (int i = 0; i < 8; i++) AchShowcase.add(st, "ach", new Rarity.Own(7, "x" + i, "", 5, 0));
        check(AchShowcase.count(st, "ach") == AchShowcase.MAX, "achievement showcase holds at most six");
        AchShowcase.remove(st, "ach", AchShowcase.keyOf(common));
        check(AchShowcase.count(st, "ach") == AchShowcase.MAX - 1 && !AchShowcase.has(st, "ach", AchShowcase.keyOf(common)), "achievement showcase remove");
        AchShowcase.add(st, "rare", common);
        check(AchShowcase.customRare(st) && AchShowcase.rarest(st, 3).size() == 1 && AchShowcase.rarest(st, 3).get(0).title.equals("Easy one"), "rare card shows your choice when you pick");
        {
            Fake fe = new Fake();
            fe.routes.put("ResolveVanityURL", new Http.Response(200, "{\"response\":{\"success\":1,\"steamid\":\"76561190000000001\"}}"));
            fe.routes.put("steamid=76561190000000001&appid=77", new Http.Response(200, "{\"playerstats\":{\"achievements\":[{\"apiname\":\"A\",\"name\":\"Alpha\",\"description\":\"d\",\"achieved\":1,\"unlocktime\":99},{\"apiname\":\"B\",\"name\":\"Beta\",\"achieved\":0},{\"apiname\":\"C\",\"name\":\"Gamma\",\"achieved\":1,\"unlocktime\":50}]}}"));
            fe.routes.put("GetGlobalAchievementPercentagesForApp/v2/?gameid=77", new Http.Response(200, "{\"achievementpercentages\":{\"achievements\":[{\"name\":\"A\",\"percent\":40.5},{\"name\":\"C\",\"percent\":3.2}]}}"));
            fe.routes.put("GetSchemaForGame", new Http.Response(200, "{\"game\":{\"availableGameStats\":{\"achievements\":[{\"name\":\"A\",\"displayName\":\"Alpha\",\"icon\":\"http://media.steampowered.com/steamcommunity/public/images/apps/77/aaa111.jpg\"}]}}}"));
            fe.routes.put("/stats/77/?xml=1", new Http.Response(200, "<playerstats><achievements><achievement closed=\"1\"><apiname>C</apiname><name><![CDATA[Gamma]]></name><iconClosed><![CDATA[https://cdn.fastly.steamstatic.com/steamcommunity/public/images/apps/77/ccc333.png]]></iconClosed><iconOpen>x</iconOpen></achievement></achievements></playerstats>"));
            List<Rarity.Own> earnedList = new ArrayList<>();
            try { earnedList = AchShowcase.earnedOf(new SteamClient(fe, "k", "someprofile"), "someprofile", 77); } catch (Exception ex) { System.out.println("earnedOf: " + ex); }
            check(earnedList.size() == 2 && earnedList.get(0).name.equals("Gamma") && Math.abs(earnedList.get(0).pct - 3.2) < 1e-9 && earnedList.get(1).name.equals("Alpha"), "earned achievements load from Steam for a profile name, rarest first, unearned left out");
            check(earnedList.size() == 2 && earnedList.get(0).icon.equals("https://cdn.fastly.steamstatic.com/steamcommunity/public/images/apps/77/ccc333.png") && earnedList.get(1).icon.endsWith("/77/aaa111.jpg"), "achievement pictures come from the schema, or from the stats page when the schema leaves them out");
            AchShowcase.add(st, "ach", earnedList.get(0));
            check(AchShowcase.chosen(st).stream().anyMatch(i -> i.icon.endsWith("ccc333.png")), "a chosen achievement keeps its picture");
        }
        {
            MemoryStore ss = new MemoryStore();
            Game g1 = new Game(55); g1.name = "Old game"; g1.collected = 2; g1.total = 3; ss.saveGame(g1);
            Game g2 = new Game(56); g2.name = "Quiet game"; g2.collected = 0; g2.total = 3; ss.saveGame(g2);
            Fake fs = new Fake();
            fs.routes.put("steamid=76561190000000001&appid=55", new Http.Response(200, "{\"playerstats\":{\"achievements\":[{\"apiname\":\"A\",\"name\":\"Old rare\",\"achieved\":1,\"unlocktime\":5},{\"apiname\":\"B\",\"name\":\"Old common\",\"achieved\":1,\"unlocktime\":6},{\"apiname\":\"C\",\"name\":\"Todo\",\"achieved\":0}]}}"));
            fs.routes.put("GetGlobalAchievementPercentagesForApp/v2/?gameid=55", new Http.Response(200, "{\"achievementpercentages\":{\"achievements\":[{\"name\":\"A\",\"percent\":1.1},{\"name\":\"B\",\"percent\":90},{\"name\":\"C\",\"percent\":10}]}}"));
            int read = -1;
            try { read = Rarity.scanAll(new SteamClient(fs, "k", "76561190000000001"), ss, (d2, t2, w2) -> true); } catch (Exception ex) { System.out.println("scan: " + ex); }
            check(read == 1 && Rarity.forGame(ss, 55).size() == 1 && Rarity.forGame(ss, 55).get(0).name.equals("Old rare"), "scanning reads games not checked lately and keeps the rare ones");
            check(Rarity.unscanned(ss).isEmpty(), "a scanned game is not read again, and games with nothing earned are skipped");
            int before2 = fs.urls.size();
            try { Rarity.scanAll(new SteamClient(fs, "k", "76561190000000001"), ss, (d2, t2, w2) -> true); } catch (Exception ex) { /* none left */ }
            check(fs.urls.size() == before2, "nothing is asked again when everything was read");
        }
        {
            MemoryStore is = new MemoryStore();
            Rarity.save(is, 88, new ArrayList<Rarity.Own>(java.util.Arrays.asList(new Rarity.Own(88, "Shiny", "d", 1.5, 1), new Rarity.Own(88, "Plain", "d", 2.5, 1))));
            Fake fi = new Fake();
            fi.routes.put("ResolveVanityURL", new Http.Response(200, "{\"response\":{\"success\":1,\"steamid\":\"76561190000000001\"}}"));
            fi.routes.put("GetSchemaForGame", new Http.Response(200, "{\"game\":{\"availableGameStats\":{\"achievements\":[{\"name\":\"S\",\"displayName\":\"Shiny\",\"icon\":\"s1\"}]}}}"));
            fi.routes.put("/stats/88/?xml=1", new Http.Response(200, "<achievement><apiname>P</apiname><name>Plain</name><iconClosed>https://x/y/p9.jpg</iconClosed></achievement>"));
            int asked = AchShowcase.fillAllIcons(new SteamClient(fi, "k", "someprofile"), is, (d3, t3, w3) -> true);
            check(asked == 1 && AchShowcase.rarest(is, 2).get(0).icon.endsWith("/88/s1.jpg") && AchShowcase.rarest(is, 2).get(1).icon.endsWith("/88/p9.jpg"), "every kept rare achievement gets its picture, from the schema or the stats page");
            {
                MemoryStore ms = new MemoryStore();
                Rarity.save(ms, 77, new ArrayList<Rarity.Own>(java.util.Arrays.asList(new Rarity.Own(77, "  the  Big One ", "d", 1.0, 1))));
                Fake fm = new Fake();
                fm.routes.put("ResolveVanityURL", new Http.Response(200, "{\"response\":{\"success\":1,\"steamid\":\"76561190000000001\"}}"));
                fm.routes.put("GetSchemaForGame", new Http.Response(200, "{\"game\":{\"availableGameStats\":{\"achievements\":[{\"name\":\"B\",\"displayName\":\"The Big One\",\"icon\":\"b7\"}]}}}"));
                AchShowcase.fillAllIcons(new SteamClient(fm, "k", "someprofile"), ms, (d4, t4, w4) -> true);
                check(AchShowcase.rarest(ms, 1).get(0).icon.endsWith("/77/b7.jpg"), "a picture is found even when the name's case or spacing differs");
            }
            {
                MemoryStore gs = new MemoryStore();
                Rarity.save(gs, 66, new ArrayList<Rarity.Own>(java.util.Arrays.asList(new Rarity.Own(66, "Brick-by-Brick!", "d", 1.0, 1))));
                Fake fg2 = new Fake();
                fg2.routes.put("ResolveVanityURL", new Http.Response(200, "{\"response\":{\"success\":1,\"steamid\":\"76561190000000001\"}}"));
                fg2.routes.put("GetSchemaForGame", new Http.Response(200, "{\"game\":{\"availableGameStats\":{\"achievements\":[]}}}"));
                fg2.routes.put("/stats/66/achievements", new Http.Response(200, "<div class=\"achieveImgHolder\"><img src=\"https://cdn.fastly.steamstatic.com/steamcommunity/public/images/apps/66/q1.jpg\" width=\"64\" /></div><div class=\"achieveTxt\"><h3>Brick by Brick</h3><h5>d</h5></div>"));
                AchShowcase.fillAllIcons(new SteamClient(fg2, "k", "someprofile"), gs, (d5, t5, w5) -> true);
                check(AchShowcase.rarest(gs, 1).get(0).icon.endsWith("/66/q1.jpg"), "the game's public achievements page fills in pictures the other lists leave out");
            }
            {
                MemoryStore ps = new MemoryStore();
                Rarity.save(ps, 55, new ArrayList<Rarity.Own>(java.util.Arrays.asList(new Rarity.Own(55, "Tiny", "do it", 0.5, 1))));
                java.util.Map<String, Object> snap = Social.snapshot(ps, 0, 0);
                check(snap.containsKey("rare") && snap.containsKey("ach") && ((java.util.List<?>) snap.get("rare")).size() == 1, "friends are sent the rare and chosen achievement cards");
                ps.setPref("profile_hidden", "rare");
                check(!Social.snapshot(ps, 0, 0).containsKey("rare"), "a card you turned off is not shared");
            }
            int urls0 = fi.urls.size();
            check(AchShowcase.fillAllIcons(new SteamClient(fi, "k", "someprofile"), is, (d3, t3, w3) -> true) == 0 && fi.urls.size() == urls0, "pictures already known are not asked for again");
        }
        AchShowcase.clear(st, "rare");
        check(!AchShowcase.customRare(st) && AchShowcase.rarest(st, 3).get(0).title.equals("Rarer"), "rare card goes back to automatic");
        st.setPref("ach_show", "[\"5|Rare\"]");
        check(AchShowcase.chosen(st).size() == 1 && AchShowcase.chosen(st).get(0).title.equals("Rare"), "an older saved choice still loads");
    }

    static void achPins() {
        MemoryStore st = new MemoryStore();
        Models.Game g = new Models.Game(10); g.name = "Celeste"; st.saveGame(g);
        List<Models.Missing> m = new ArrayList<>(); m.add(new Models.Missing("Summit", "Reach the top", 4.2)); m.add(new Models.Missing("Collector", "Find items", 9.0));
        st.saveMissing(10, m);
        check(AchPins.list(st).isEmpty(), "no achievement pins at first");
        check(AchPins.toggle(st, 10, "Summit") && AchPins.has(st, 10, "Summit"), "achievement pinned");
        check(AchPins.list(st).size() == 1 && AchPins.list(st).get(0).ach.pct == 4.2, "pin lists its details");
        Extras.Goal pg = Extras.goals(st).get(0);
        check(pg.isPin() && Extras.title(st, pg).equals("Earn \u201cSummit\u201d in Celeste") && Extras.progress(st, pg, 0, 0) == 0, "a pin is a goal that starts at 0");
        st.saveMissing(10, new ArrayList<>(m.subList(1, 2)));
        check(AchPins.list(st).isEmpty() && Extras.progress(st, pg, 0, 0) == 1, "the pin goal completes once the achievement is earned");
        check(!AchPins.toggle(st, 10, "Summit"), "toggle again unpins");
    }

    static void raPoints() {
        MemoryStore st = new MemoryStore();
        RetroGame a = new RetroGame(1); a.pts = 15; a.ptsHc = 10; st.saveRetro(a);
        RetroGame b = new RetroGame(2); st.saveRetro(b);             // not looked at yet: pts stays -1
        check(RaPoints.known(st, st.retroGames()) && RaPoints.total(st, st.retroGames()) == 15 && RaPoints.hardcore(st, st.retroGames()) == 10 && RaPoints.softcore(st, st.retroGames()) == 5, "retro points from the games; an unchecked game counts nothing");
        st.setPref("ra_pts_hc", "1200"); st.setPref("ra_pts_sc", "300");
        check(RaPoints.total(st, st.retroGames()) == 1500, "the account totals win once known");
        MemoryStore t = new MemoryStore();
        t.saveRetro(new RetroGame(3));
        check(!RaPoints.known(t, t.retroGames()) && RaPoints.total(t, t.retroGames()) == 0, "nothing known is zero, not minus one");
        Trend.record(t, 5000000000L, 0);
        Trend.record(st, 5000000000L, 0);
        check(Trend.list(st).get(0).pts == 1500, "the history keeps the same number: " + Trend.list(st).get(0).pts);
    }

    static void recentGames() {
        MemoryStore st = new MemoryStore();
        Models.Game g = new Models.Game(1); g.name = "Steam one"; g.lastPlayed = 1000; st.saveGame(g);
        RetroGame r = new RetroGame(2); r.title = "Retro one"; r.lastAward = 2000; r.collected = 3; r.total = 9; st.saveRetro(r);
        RetroGame none = new RetroGame(3); none.title = "Never earned"; st.saveRetro(none);
        List<Insights.Recent> l = Insights.recentGames(st, 12);
        check(l.size() == 2 && l.get(0).retro && l.get(0).name.equals("Retro one") && !l.get(1).retro, "recently played mixes Steam and Retro by newest first");
        check(Insights.recentGames(st, 1).size() == 1, "recently played respects the limit");
    }

    static void favourites() {
        MemoryStore st = new MemoryStore();
        check(Favourites.keys(st, "steam").isEmpty(), "favourites start empty");
        check(Favourites.toggle(st, "steam", 620) && Favourites.is(st, "steam", 620), "favourite added");
        Favourites.toggle(st, "retro", 620);
        check(Favourites.keys(st, "retro").contains(620) && Favourites.keys(st, "steam").size() == 1, "steam and retro are separate");
        check(!Favourites.toggle(st, "steam", 620) && !Favourites.is(st, "steam", 620), "favourite removed");
    }

    static void priceLabel() {
        check(Prices.tag("CAD", "CDN$ 19.99").equals("CAD 19.99"), "price label cdn");
        check(Prices.tag("EUR", "19,99\u20ac").equals("EUR 19,99"), "price label euro after");
        check(Prices.tag("JPY", "\u00a5 1,980").equals("JPY 1,980"), "price label yen");
        check(Prices.tag("BRL", "R$ 1.299,00").equals("BRL 1.299,00"), "price label real");
        check(Prices.tag("USD", "Free").equals("Free") && Prices.tag("", "$5.00").equals("$5.00"), "price label free or no code");
    }

    static void priceHook() {
        MemoryStore st = new MemoryStore();
        st.setPref("dc_url", "https://discord.com/api/webhooks/1/main");
        check(Discord.hookFor(st, Alerts.SALE).endsWith("/main"), "price post uses main webhook when none set");
        st.setPref("dc_url_sale", " https://discord.com/api/webhooks/2/prices ");
        check(Discord.hookFor(st, Alerts.SALE).endsWith("/prices"), "price post uses its own webhook");
        check(Discord.hookFor(st, Alerts.UNLOCK).endsWith("/main"), "other posts keep the main webhook");
    }

    static void backfill() {
        MemoryStore st = new MemoryStore();
        Backfill.Events ev = new Backfill.Events();
        long d0 = 19000L * 86400;                       // a day in 2022
        ev.steam.add(d0 + 100); ev.steam.add(d0 + 200); ev.steam.add(d0 + 3 * 86400 + 5);
        ev.steamDone.add(d0 + 3 * 86400 + 5);
        ev.ra.add(new long[]{d0 + 86400 * 2, 10}); ev.ra.add(new long[]{d0 + 86400 * 3, 5});
        int added = Backfill.apply(st, ev, 0);
        java.util.List<Trend.Point> l = Trend.list(st);
        check(added == 3 && l.size() == 3, "backfill days " + l.size());
        check(l.get(0).day == 19000 && l.get(0).steam == 2 && l.get(0).ra == 0, "backfill first day");
        check(l.get(1).day == 19002 && l.get(1).steam == 2 && l.get(1).ra == 1 && l.get(1).pts == 10, "backfill ra day");
        check(l.get(2).steam == 3 && l.get(2).done == 1 && l.get(2).ra == 2 && l.get(2).pts == 15, "backfill totals");
        // a real snapshot on a later day is kept; running again replaces the fill-in rather than doubling it
        Trend.save(st, new java.util.ArrayList<>(l));
        st.setPref("trend_bf", "19003");
        Trend.Point real = new Trend.Point(19010, 5, 1, 123, 2, 0, 15);
        java.util.List<Trend.Point> w = new java.util.ArrayList<>(l); w.add(real); Trend.save(st, w);
        added = Backfill.apply(st, ev, 0);
        l = Trend.list(st);
        check(added == 3 && l.size() == 4 && l.get(3).day == 19010 && l.get(3).hoursTenths == 123, "backfill twice keeps real snapshot");
        check(Backfill.apply(new MemoryStore(), new Backfill.Events(), 0) == 0, "backfill nothing");
        java.util.List<History.Point> hh = History.list(st);
        check(hh.size() == 2 && hh.get(1).value == 3, "backfill steam history " + hh.size());
        MemoryStore s2 = new MemoryStore();
        History.record(s2, 19002, 2);
        Backfill.apply(s2, ev, 0);
        check(History.list(s2).get(History.list(s2).size() - 1).value == 2 && History.list(s2).get(0).value <= 2, "backfill capped at first real total");
    }

    static void appUpdate() {
        String clog = "# Changelog\n\n## 1.1.0\n- a\n\n### 1.2.0\n- **b** thing\n- c\n\n### 1.3.0\n- d\n\n### 1.4.0\n- e\n";
        java.util.List<String> miss = AppUpdate.missed(clog, "1.1.0", "1.3.0");
        check(miss.size() == 2, "missed counts versions after current up to latest");
        check(miss.get(0).startsWith("Version 1.3.0") && miss.get(1).startsWith("Version 1.2.0"), "missed newest first");
        check(miss.get(1).contains("b thing") && !miss.get(1).contains("**"), "missed keeps the bullets, drops bold marks");
        check(AppUpdate.missed(clog, "1.4.0", "1.4.0").isEmpty() && AppUpdate.missed(null, "1.0", "2.0").isEmpty(), "missed empty when up to date or no file");
        check(AppUpdate.newer("1.1.0", "1.0.0"), "update newer minor");
        check(AppUpdate.newer("v1.0.10", "1.0.9"), "update numeric not text");
        check(!AppUpdate.newer("1.0", "1.0.0"), "update same version");
        check(!AppUpdate.newer("0.9.9", "1.0.0"), "update older");
        AppUpdate.Info i = AppUpdate.parse("{\"version\":\"1.2.0\",\"jar\":\"https://x.test/a.jar\",\"sha256\":\"AB12\",\"notes\":\"hi\"}");
        check(i != null && i.version.equals("1.2.0") && i.sha256.equals("ab12") && i.notes.equals("hi"), "update parse");
        check(AppUpdate.parse("{\"version\":\"1.2.0\",\"jar\":\"http://x.test/a.jar\"}") == null, "update needs https");
        check(AppUpdate.parse("nonsense") == null, "update junk feed");
        check(AppUpdate.sha256("abc".getBytes()).startsWith("ba7816bf"), "sha256");
    }

    static void roleNames() throws Exception {
        Fake f = new Fake();
        f.routes.put("/guilds/77/roles", new Http.Response(200, "[{\"id\":\"111\",\"name\":\"Achievement Hunters\"},{\"id\":\"222\",\"name\":\"Mods\"}]"));
        MemoryStore st = new MemoryStore();
        StringBuilder bad = new StringBuilder();
        check(Discord.mentions(f, st, "555", bad).equals("<@&555>") && bad.length() == 0, "role id passes through");
        check(Discord.mentions(f, st, "<@&5> 6", bad).equals("<@&5> <@&6>"), "pasted mention and ids");
        check(Discord.mentions(f, st, "everyone", bad).equals("@everyone") && Discord.mentions(f, st, "@here", bad).equals("@here"), "everyone and here");
        Discord.mentions(f, st, "Mods", bad);
        check(bad.toString().contains("bot token") && f.sent.isEmpty(), "name without a bot explains what to add: " + bad);
        st.setPref("dc_bot", "TOKEN"); st.setPref("dc_guild", "77");
        bad.setLength(0);
        check(Discord.mentions(f, st, "@achievement hunters, MODS", bad).equals("<@&111> <@&222>") && bad.length() == 0, "names found, any case: " + bad);
        check(f.sent.size() == 1 && f.sent.get(0)[3].equals("Bot TOKEN") && f.sent.get(0)[0].equals("GET"), "one lookup, with the bot token");
        Discord.mentions(f, st, "Mods", bad);
        check(f.sent.size() == 1, "names are remembered");
        bad.setLength(0);
        check(Discord.mentions(f, st, "Nobody", bad).isEmpty() && bad.toString().contains("no role called"), "unknown role named in the message");
        Fake no = new Fake(); no.routes.put("/guilds/77/roles", new Http.Response(401, ""));
        MemoryStore st2 = new MemoryStore(); st2.setPref("dc_bot", "x"); st2.setPref("dc_guild", "77"); bad.setLength(0);
        Discord.mentions(no, st2, "Mods", bad);
        check(bad.toString().contains("did not accept the bot token"), "bad token explained");
        check(Discord.refreshRoles(f, st) == 2, "refresh counts roles");
    }

    static void storeInfo() throws Exception {
        String body = "{\"620\":{\"success\":true,\"data\":{\"name\":\"Portal 2\",\"is_free\":false,\"short_description\":\"The <b>sequel</b> &amp; more.\",\"header_image\":\"https://x/h.jpg\","
            + "\"developers\":[\"Valve\"],\"publishers\":[\"Valve\"],\"genres\":[{\"id\":\"1\",\"description\":\"Action\"},{\"id\":\"2\",\"description\":\"Adventure\"}],"
            + "\"categories\":[{\"description\":\"Single-player\"}],\"release_date\":{\"coming_soon\":false,\"date\":\"18 Apr, 2011\"},\"platforms\":{\"windows\":true,\"mac\":true,\"linux\":false},"
            + "\"metacritic\":{\"score\":95},\"price_overview\":{\"final_formatted\":\"CDN$ 2.99\",\"initial_formatted\":\"CDN$ 14.99\",\"discount_percent\":80},"
            + "\"screenshots\":[{\"path_thumbnail\":\"https://x/t1.jpg\",\"path_full\":\"https://x/f1.jpg\"},{\"path_thumbnail\":\"https://x/t2.jpg\",\"path_full\":\"https://x/f2.jpg\"}]}}}";
        Fake f = new Fake();
        f.routes.put("appdetails?appids=620", new Http.Response(200, body));
        MemoryStore st = new MemoryStore();
        StoreInfo i = StoreInfo.fetch(f, st, 620, 1000);
        check(i != null && i.name.equals("Portal 2") && i.desc.equals("The sequel & more."), "store info text cleaned: " + (i == null ? "null" : i.desc));
        check(i.genres.toString().equals("[Action, Adventure]") && i.developers.get(0).equals("Valve") && i.release.equals("18 Apr, 2011") && i.platforms.equals("Windows, macOS"), "store info fields");
        check(StoreInfo.cached(st, 620) != null, "store info cached for the same country");
        st.setPref("price_cc", "us");
        check(StoreInfo.cached(st, 620) == null, "store info for another country is not reused");
        st.setPref("price_cc", "ca");
        check(i.metascore == 95 && i.discount == 80 && i.price.equals("CDN$ 2.99") && i.priceWas.equals("CDN$ 14.99") && i.shots.size() == 2 && i.shots.get(1)[1].equals("https://x/f2.jpg"), "store info price, score, screenshots");
        check(f.urls.get(0).contains("cc=ca"), "store info uses the store country");
        StoreInfo c = StoreInfo.cached(st, 620);
        check(c != null && c.shots.size() == 2 && c.genres.size() == 2 && c.fresh(2000) && !c.fresh(1000 + 4L * 86400000L), "store info kept and ages");
        f.routes.clear();
        f.routes.put("appdetails?appids=7", new Http.Response(200, "{\"7\":{\"success\":false}}"));
        check(StoreInfo.fetch(f, st, 7, 1) == null, "no store page gives null");
    }

    static void extras() {
        MemoryStore st = new MemoryStore();
        long now = 1_700_000_000_000L, tz = 0;
        long nowSec = now / 1000;
        Game a = new Game(1); a.name = "Alpha"; a.total = 10; a.collected = 10; a.hours = 5; a.lastUnlock = nowSec - 86400; a.lastPlayed = nowSec - 86400; st.saveGame(a);
        Game b = new Game(2); b.name = "Beta"; b.total = 10; b.collected = 4; b.hours = 20; b.lastUnlock = nowSec - 40 * 86400L; b.lastPlayed = nowSec - 2 * 86400L; st.saveGame(b);
        check(Extras.pins(st).isEmpty(), "no pins at first");
        check(Extras.togglePin(st, 2) && Extras.pins(st).contains(2), "pin");
        check(!Extras.togglePin(st, 2) && Extras.pins(st).isEmpty(), "unpin");
        Extras.setTags(st, 1, " #RPG, Co-op ,rpg,, ");
        check(Extras.tags(st, 1).toString().equals("[rpg, co-op]"), "tags cleaned: " + Extras.tags(st, 1));
        Extras.setTags(st, 2, "rpg");
        check(Extras.allTags(st).get("rpg") == 2 && Extras.allTags(st).get("co-op") == 1, "tag counts");
        check(Extras.withTag(st, "#RPG").size() == 2 && Extras.withTag(st, "co-op").contains(1), "games with a tag");
        List<Extras.Goal> gl = new ArrayList<>();
        gl.add(new Extras.Goal("ach", 100)); gl.add(new Extras.Goal("done", 2)); gl.add(new Extras.Goal("hours", 50));
        Extras.saveGoals(st, gl);
        check(Extras.goals(st).size() == 3 && Extras.goals(st).get(1).target == 2, "goals saved");
        check(Extras.progress(st, Extras.goals(st).get(0), now, tz) == 14 && Extras.progress(st, Extras.goals(st).get(1), now, tz) == 1 && Extras.progress(st, Extras.goals(st).get(2), now, tz) == 25, "goal progress");
        {
            app.achievementtracker.core.Models.Game g1 = null;
            for (app.achievementtracker.core.Models.Game x : st.games()) if (x.appid == 1) g1 = x;
            List<Extras.Goal> one = new ArrayList<>(Extras.goals(st));
            one.add(new Extras.Goal("ach", 5, 1)); one.add(new Extras.Goal("hours", 9, 1));
            Extras.saveGoals(st, one);
            List<Extras.Goal> back = Extras.goals(st);
            check(back.size() == 5 && back.get(3).appid == 1 && back.get(0).appid == 0, "game goal saved");
            check(g1 != null && Extras.progress(st, back.get(3), now, tz) == g1.collected && Extras.progress(st, back.get(4), now, tz) == Math.round(g1.hours), "game goal progress");
            check(g1 != null && Extras.title(st, back.get(3)).equals("Achievements in " + g1.name), "game goal title");
            check(Extras.progress(st, new Extras.Goal("pct", 100, 1), now, tz) == (g1.total > 0 ? Math.round(100.0 * g1.collected / g1.total) : 0), "game completion goal");
            for (String[] t : Extras.GOAL_TYPES) check(Extras.progress(st, new Extras.Goal(t[0], 1), now, tz) >= 0, "goal type " + t[0]);
            Extras.saveGoals(st, gl);
        }
        {
            app.achievementtracker.core.ListHidden.set(st, "steam_hidden", 1, true);
            check(app.achievementtracker.core.ListHidden.get(st, "steam_hidden").contains(1) && !app.achievementtracker.core.ListHidden.get(st, "other").contains(1), "list hidden saved per key");
            GridData all = GridData.steam(st.games(), now / 1000, 30);
            check(all.withoutHidden(app.achievementtracker.core.ListHidden.get(st, "steam_hidden"), false).rows.size() == all.rows.size() - 1, "hidden game left out");
            GridData shown = all.withoutHidden(app.achievementtracker.core.ListHidden.get(st, "steam_hidden"), true);
            boolean mark = false;
            for (GridData.Row r : shown.rows) if (r.key == 1 && String.valueOf(r.v[shown.indexOf("name")]).endsWith("(hidden)")) mark = true;
            check(shown.rows.size() == 1 && mark, "only the hidden games are shown, marked");
            app.achievementtracker.core.ListHidden.set(st, "steam_hidden", 1, false);
            check(app.achievementtracker.core.ListHidden.get(st, "steam_hidden").isEmpty(), "unhide");
        }
        History.record(st, History.epochDay(now, tz) - 8, 6);
        Extras.Recap w = Extras.week(st, now, tz);
        check(w.gained != null && w.gained == 8 && w.gamesUnlocked == 1 && w.gamesFinished == 1 && w.gamesPlayed == 2, "weekly recap: " + w.gained + "/" + w.gamesUnlocked + "/" + w.gamesPlayed);
        check(w.mostHours.get(0).appid == 2, "most hours first");
        check(Extras.year(st, now, tz).title.startsWith("Your 20"), "year recap title");
        GridData g = GridData.steam(st.games(), nowSec, 30);
        check(g.pinnedFirst(new java.util.HashSet<Integer>(java.util.Arrays.asList(2))).rows.get(0).key == 2, "pinned rows first");
        check(g.onlyKeys(new java.util.HashSet<Integer>(java.util.Arrays.asList(1))).rows.size() == 1, "only keys");
    }

    static void json() {
        Object o = Json.parse("{\"a\":[1,2.5,\"x\\n\\u00e9\",true,null],\"b\":{\"c\":-3}}");
        check(Json.lng(Json.path(o, "b", "c"), 0) == -3, "json nested int");
        check(Json.list(Json.map(o).get("a")).size() == 5, "json array size");
        check("x\né".equals(Json.list(Json.map(o).get("a")).get(2)), "json escapes");
        Object back = Json.parse(Json.write(o));
        check(Json.write(back).equals(Json.write(o)), "json roundtrip");
        boolean threw = false;
        try { Json.parse("{bad"); } catch (IllegalArgumentException e) { threw = true; }
        check(threw, "json bad input throws");
    }

    static void steamParsing() throws Exception {
        Fake f = new Fake();
        f.routes.put("ResolveVanityURL", new Http.Response(200, "{\"response\":{\"success\":1,\"steamid\":\"76561198000000001\"}}"));
        check("76561198000000001".equals(new SteamClient(f, "K", "bob").resolveId()), "vanity resolves");
        check("76561198000000002".equals(new SteamClient(f, "K", "76561198000000002").resolveId()), "numeric id passes through");
        Fake f2 = new Fake();
        f2.routes.put("ResolveVanityURL", new Http.Response(200, "{\"response\":{\"success\":42}}"));
        try { new SteamClient(f2, "K", "nobody").resolveId(); check(false, "unknown vanity throws"); } catch (SteamException e) { check(e.getMessage().contains("nobody"), "unknown vanity message"); }

        Fake fu = new Fake();
        fu.routes.put("GetOwnedGames", new Http.Response(200, owned(g(5, "Five", 0, 0))));
        new SteamClient(fu, "K", "76561198000000001").ownedGames("76561198000000001");
        check(fu.urls.get(0).contains("skip_unvetted_apps=false") && fu.urls.get(0).contains("include_free_sub=1"), "library request asks for unvetted apps and free subs");
        Fake f3 = new Fake();
        f3.routes.put("GetOwnedGames", new Http.Response(200, "{\"response\":{}}"));
        try { new SteamClient(f3, "K", "76561198000000001").ownedGames("76561198000000001"); check(false, "private profile throws"); } catch (SteamException e) { check(e.getMessage().contains("Public"), "private profile message"); }

        Fake f4 = new Fake();
        f4.routes.put("GetPlayerAchievements", new Http.Response(400, "{\"playerstats\":{\"error\":\"Requested app has no stats\",\"success\":false}}"));
        check(new SteamClient(f4, "K", "1").achievements("1", 5) == null, "no stats gives null");
        Fake f5 = new Fake();
        f5.routes.put("GetPlayerAchievements", new Http.Response(403, ""));
        try { new SteamClient(f5, "K", "1").achievements("1", 5); check(false, "403 throws"); } catch (SteamException e) { check(e.code == 403, "403 code"); }
        Fake f6 = new Fake();
        f6.routes.put("GetPlayerAchievements", new Http.Response(200, achs(ach("A", true), ach("B", false))));
        AchData d = new SteamClient(f6, "K", "1").achievements("1", 5);
        check(d.total() == 2 && d.collected() == 1, "achievement counts");
    }

    static void tracker() throws Exception {
        String sid = "76561198000000001";
        Fake f = new Fake();
        f.routes.put("GetOwnedGames", new Http.Response(200, owned(g(10, "One", 60, 2000), g(20, "Two", 0, 0), g(30, "Three", 120, 3000))));
        f.routes.put("appid=10&", new Http.Response(200, achs(ach("A", true), ach("B", false), ach("C", false))));
        f.routes.put("appid=20&", new Http.Response(400, "{\"playerstats\":{\"error\":\"Requested app has no stats\"}}"));
        f.routes.put("appid=30&", new Http.Response(200, achs(ach("A", true))));
        f.routes.put("gameid=10", new Http.Response(200, "{\"achievementpercentages\":{\"achievements\":[{\"name\":\"B\",\"percent\":\"12.5\"},{\"name\":\"C\",\"percent\":40.0}]}}"));
        MemoryStore st = new MemoryStore();
        check(new Tracker(new SteamClient(f, "K", sid), st).pendingCount() == 3, "a fresh library has everything pending");
        Tracker t = new Tracker(new SteamClient(f, "K", sid), st);
        Tracker.Result r = t.update(10000, 50, null);
        check(r.games == 3 && r.checked == 3 && r.remaining == 0, "first update checks all");
        check(r.events.isEmpty(), "no events on first sight");
        Game one = st.game(10);
        check(one.collected == 1 && one.total == 3 && one.hours == 1.0, "game one stored");
        check(st.game(20).noStats, "no stats flagged");
        check(st.game(30).done(), "game three complete");
        List<Missing> m = st.missing(10);
        check(m.size() == 2 && m.get(0).name.equals("NC") && m.get(0).pct == 40.0, "missing sorted easiest first");

        // A game that leaves your Steam library is taken out of the app; a full read happens once; sets are read from the page
        MemoryStore stx = new MemoryStore();
        new Tracker(new SteamClient(f, "K", sid), stx).update(10000, 50, null);
        check(Tracker.FULL_PULL.equals(stx.pref("full_pull", "")), "the first update marks the one-time full read as done");
        stx.setPref("full_pull", "");
        check(new Tracker(new SteamClient(f, "K", sid), stx).pendingCount() == 3, "a waiting full read shows as pending");
        Tracker.Result rf = new Tracker(new SteamClient(f, "K", sid), stx).update(10100, 50, null);
        check(rf.checked == 3 && Tracker.FULL_PULL.equals(stx.pref("full_pull", "")) && rf.events.isEmpty(), "the full read checks every game again without false unlock alerts");
        check(new Tracker(new SteamClient(f, "K", sid), stx).pendingCount() == 0, "nothing pending afterwards");
        stx.saveMissing(20, java.util.Collections.<Missing>emptyList());
        Fake fl = new Fake();
        fl.routes.putAll(f.routes);
        fl.routes.put("GetOwnedGames", new Http.Response(200, owned(g(10, "One", 60, 2000), g(30, "Three", 120, 3000))));
        check(new Tracker(new SteamClient(fl, "K", sid), stx).pendingCount() == 1, "a game that left the library counts as something to update");
        Tracker.Result rl = new Tracker(new SteamClient(fl, "K", sid), stx).update(10200, 50, null);
        check(rl.removed.size() == 1 && rl.removed.get(0).equals("Two") && stx.game(20) == null && stx.missing(20).isEmpty() && stx.games().size() == 2, "a game no longer owned is removed with its achievements");
        Rarity.save(stx, 30, java.util.Arrays.asList(new Rarity.Own(30, "R", "d", 1.0, 5)));
        Fake fe = new Fake();
        fe.routes.putAll(f.routes);
        fe.routes.put("GetOwnedGames", new Http.Response(200, owned(g(10, "One", 60, 2000))));
        Tracker.Result rk = new Tracker(new SteamClient(fe, "K", sid), stx).update(10300, 50, null);
        check(rk.removed.size() == 1 && Rarity.forGame(stx, 30).isEmpty(), "its kept rarity data goes too");
        MemoryStore sm = new MemoryStore();
        for (int i = 1; i <= 12; i++) { Game x = new Game(i); x.name = "G" + i; sm.saveGame(x); }
        Fake few = new Fake();
        few.routes.put("GetOwnedGames", new Http.Response(200, owned(g(1, "G1", 0, 0))));
        Tracker.Result rs2 = new Tracker(new SteamClient(few, "K", sid), sm).update(10, 0, null);
        check(rs2.removalSkipped && rs2.removed.isEmpty() && sm.games().size() == 12, "if Steam lists far fewer games, nothing is removed");
        String pageJson = "{\"groups\":[{\"id\":0,\"name\":\"\",\"archived\":false,\"dlcappid\":null,\"achievements\":[{\"name\":\"First\",\"api_name\":\"A1\",\"archived\":false},{\"name\":\"Old [event]\",\"api_name\":\"A2\",\"archived\":true}]},{\"id\":7,\"name\":\"Expansion\",\"archived\":false,\"dlcappid\":12345,\"achievements\":[{\"name\":\"Deep\",\"api_name\":\"D1\"}]}]}";
        for (String variant : new String[]{"<script>x=" + pageJson + "</script>", "<div data-q=\"" + pageJson.replace("\"", "&quot;") + "\">", "<script>\"" + pageJson.replace("\"", "\\\"") + "\"</script>"}) {
            List<Sets.AchSet> got = Sets.parse(variant);
            check(got != null && got.size() == 2 && got.get(1).name.equals("Expansion") && got.get(1).dlcAppId == 12345 && got.get(0).archivedNames.contains("Old [event]") && got.get(0).names.size() == 2, "sets are read from the page data: " + variant.substring(0, 12));
        }
        String nested = "{\"groups\":[{\"id\":0,\"name\":\"\",\"dlcappid\":0,\"achievements\":[{\"name\":\"Say \\\"Hi\\\" \\u2019\",\"description\":\"x\"},{\"name\":\"Plain\"}]},{\"id\":3,\"name\":\"Pack\",\"dlcappid\":99,\"achievements\":[{\"name\":\"Extra\"}]}]}";
        String inString = "},\\\"queryKey\\\":1,{\\\"state\\\":{\\\"data\\\":" + nested.replace("\\", "\\\\").replace("\"", "\\\"");
        List<Sets.AchSet> nest = Sets.parse(inString);
        check(nest != null && nest.size() == 2 && nest.get(0).names.size() == 2 && nest.get(1).dlcAppId == 99, "sets are read when the page data is a quoted string holding quotes of its own");
        List<Sets.AchSet> plain = Sets.parse("{\"groups\":[{\"id\":0,\"name\":\"\",\"achievements\":[{\"name\":\"A\"}]}]}");
        List<Sets.AchSet> odd = Sets.parse("{\"groups\":[{\"id\":1,\"name\":\"Empty\"},{\"id\":2,\"name\":\"Y\",\"achievements\":[{\"name\":\"A\"},5]}]}");
        check(odd != null && odd.size() == 1 && odd.get(0).names.size() == 1, "a set with nothing listed is skipped and odd entries ignored");
        MemoryStore es = new MemoryStore();
        Emulators.set(es, 5, new Emulators.Setup("C:\\Emu\\ra.exe", "D:\\Roms\\My Game.nes", "-L core \"two words\" -f"));
        check(Emulators.has(es, 5) && !Emulators.has(es, 6) && Emulators.last(es).equals("C:\\Emu\\ra.exe"), "an emulator setup is kept per game");
        check(Emulators.command(Emulators.get(es, 5)).toString().equals("[C:\\Emu\\ra.exe, -L, core, two words, -f, D:\\Roms\\My Game.nes]"), "the launch command keeps the ROM path whole and honours quotes");
        check(Emulators.match("SNES").equals("SNES/Super Famicom") && Emulators.match("Genesis/Mega Drive").equals("Genesis/Mega Drive") && Emulators.match("Nintendo 64").equals("Nintendo 64") && Emulators.match("Nonsense").isEmpty(), "a game's console is matched to the listed console");
        Emulators.setExeFor(es, "Nintendo 64", "C:\\Emu\\n64.exe");
        Emulators.setRom(es, 9, "D:\\Roms\\Game.z64");
        check(Emulators.resolve(es, 9, "Nintendo 64").exe.equals("C:\\Emu\\n64.exe") && Emulators.resolve(es, 9, "Nintendo 64").rom.equals("D:\\Roms\\Game.z64") && Emulators.resolve(es, 9, "SNES").exe.isEmpty(), "a game uses its console's emulator and its own ROM");
        Emulators.addSeconds(es, 9, 90); Emulators.addSeconds(es, 9, 30);
        check(Emulators.seconds(es, 9) == 120, "emulator time adds up");
        check(NowPlaying.parseVdf("\t\t\t\t\"RunningAppID\"\t\t\"1794680\"\n") == 1794680 && NowPlaying.parseVdf("\"RunningAppID\"\t\t\"0\"") == 0 && NowPlaying.parseVdf("nothing") == -1, "the running game is read from Steam's registry.vdf on Linux");
        check(NowPlaying.parseRegistry("    RunningAppID    REG_DWORD    0x1b8\r\n") == 440 && NowPlaying.parseRegistry("    RunningAppID    REG_DWORD    0x0") == 0 && NowPlaying.parseRegistry("nothing") == 0, "the running game is read from the Steam registry text");
        check(NowPlaying.tick(es, 440, "Team Fortress 2", 10, 1000) && NowPlaying.app(es) == 440 && !NowPlaying.tick(es, 440, "", 20, 1020) && NowPlaying.seconds(es, 440) == 20, "a started game is noticed and its time counted");
        check(Social.snapshot(es, 1000_000, 0).containsKey("playing"), "friends are told which game is running");
        check(NowPlaying.tick(es, 0, "", 20, 1040) && NowPlaying.app(es) == 0 && !Social.snapshot(es, 1000_000, 0).containsKey("playing"), "a closed game is noticed and no longer shared");
        check(Shared.parseAppId("440") == 440 && Shared.parseAppId("https://store.steampowered.com/app/1245620/ELDEN_RING/") == 1245620 && Shared.parseAppId("abc") == 0 && Shared.parseAppId("") == 0, "an AppID is read from digits or a store link");
        Shared.add(es, 440); Shared.add(es, 440); Shared.add(es, 730);
        check(Shared.all(es).size() == 2 && Shared.is(es, 730), "shared games are kept once each");
        Shared.remove(es, 730);
        check(!Shared.is(es, 730) && Shared.is(es, 440), "a shared game can be removed from the list");
        Lifetime.day(es, 100, 12); Lifetime.day(es, 100, 9); Lifetime.day(es, 101, 3);
        check(Lifetime.get(es, "marathon") == 21, "the busiest day is kept as the marathon record");
        Lifetime.add(es, "rare5", 3);
        java.util.Map<String, Long> mm = Metrics.compute(es, 1000_000, 0);
        check(mm.get("rare5") == 3 && mm.containsKey("sets_done") && mm.containsKey("consoles") && mm.containsKey("friends") && mm.containsKey("chdone"), "the new badge numbers are measured");
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Badges.Badge bd : Badges.all(es, 1000_000, 0)) ids.add(bd.id);
        check(ids.contains("rare5100") && ids.contains("night1") && ids.contains("early1") && ids.contains("marathon20") && ids.contains("comeback1") && ids.contains("buster10") && ids.contains("sets5") && ids.contains("consoles5") && ids.contains("friends1") && ids.contains("chdone250"), "the new badges exist");
        Challenges.recordPlayed(es, 1000_000, 0, java.util.Arrays.asList(10, 20, 10), 2);
        Challenges.recordPlay(es, 1000_000, 0, 600);
        check(Challenges.peek(es, 1000_000, 0).weekly.size() == 4, "weekly challenges still come out after the new kinds");
        java.util.Set<String> kinds = new java.util.HashSet<>();
        for (int wk = 0; wk < 60; wk++) {
            MemoryStore ws = new MemoryStore();
            long when = (20000L + wk * 7L) * 86400000L;
            Challenges.recordPlayed(ws, when, 0, java.util.Arrays.asList(1, 2, 3), 2);
            for (Challenges.Challenge ch : Challenges.peek(ws, when, 0).weekly) kinds.add(ch.kind);
        }
        check(kinds.contains("played") && kinds.contains("started") && kinds.contains("days") && kinds.contains("xp"), "the new weekly challenges come up: " + kinds);
        Emulators.clear(es, 5);
        check(!Emulators.has(es, 5), "an emulator setup can be cleared");
        Earned.save(es, 99, java.util.Arrays.asList(new Rarity.Own(99, "A", "does a", 12.5, 50), new Rarity.Own(99, "B", "", -1, 0)));
        check(Earned.forGame(es, 99).size() == 2 && Earned.forGame(es, 99).get("A").pct == 12.5 && Earned.forGame(es, 99).get("B").pct < 0, "earned achievements are kept with rarity and time");
        Earned.setSeen(es, 99, 777);
        check(Earned.seen(es, 99) == 777, "first-seen-finished time is kept");
        check(plain != null && plain.isEmpty() && Sets.parse("nothing here") == null && Sets.parse("{\"groups\":[1,2]}") == null, "a game with no sets reads as empty; unreadable pages as unknown");
        MemoryStore ss = new MemoryStore();
        Fake fp = new Fake();
        fp.routes.put("steamcommunity.com/achievements/77", new Http.Response(200, "<script>" + pageJson + "</script>"));
        check(Sets.due(ss, 77, 100) && Sets.refresh(fp, ss, 77, 100) && !Sets.due(ss, 77, 200) && Sets.has(ss, 77) && Sets.due(ss, 77, 100 + 31 * 86400L), "sets are kept and read again after a month");
        ss.saveMissing(77, new ArrayList<>(java.util.Arrays.asList(new Missing("Deep", "", 5), new Missing("Old [event]", "", 3))));
        List<Sets.Progress> sp = Sets.progress(ss, 77);
        check(sp.size() == 2 && sp.get(0).total == 1 && sp.get(0).collected == 1 && sp.get(1).total == 1 && sp.get(1).collected == 0 && sp.get(1).dlcAppId == 12345, "set progress ignores archived achievements you never got");
        check(Sets.archived(ss, 77).contains("Old [event]") && !Challenges.rollable("Deep", "", 0.0), "archived achievements are known");

        // A long run of new achievements is listed in full, over several fields.
        java.util.List<String> nm = new java.util.ArrayList<>(), ds = new java.util.ArrayList<>();
        for (int i = 1; i <= 40; i++) { nm.add("Achievement number " + i); ds.add("Do the thing number " + i + " a few times in a row"); }
        java.util.List<String> chunks = Alerts.achChunks(nm, ds, 0);
        boolean small = true; int listed = 0;
        for (String ch : chunks) { if (ch.length() > 1024) small = false; for (String ln : ch.split("\n")) if (ln.contains("Achievement number")) listed++; }
        check(small && listed == 40 && chunks.size() > 1 && !String.join("", chunks).contains("more"), "all 40 new achievements are listed, in fields that fit Discord");
        for (int i = 41; i <= 120; i++) { nm.add("Achievement number " + i); ds.add("Do the thing number " + i + " a few times in a row"); }
        java.util.List<String> big = Alerts.achChunks(nm, ds, 0);
        int bl = 0; for (String ch : big) bl += ch.length();
        check(bl < 4700 && String.join("", big).contains("more"), "a huge run is cut short with a count so the post still fits");

        // Non-Steam games: stored, matched by program name, counted while running, and added to the hours.
        MemoryStore so = new MemoryStore();
        OtherGames.Entry og = OtherGames.add(so, " Hades II ", "C:\\Games\\Hades II\\Hades2.EXE", 3, 1000);
        check(OtherGames.all(so).size() == 1 && og.exe.equals("hades2.exe") && og.name.equals("Hades II") && og.seconds == 3 * 3600, "an other game is stored with its program name and starting hours");
        long hBefore = Metrics.compute(so, 5000_000L, 0L).get("hours");
        OtherGames.remove(so, og.id);
        check(Metrics.compute(so, 5000_000L, 0L).get("hours") == hBefore - 3 && OtherGames.totalSeconds(so) == 0, "removing an other game takes its hours out of the total");
        og = OtherGames.add(so, " Hades II ", "C:\\Games\\Hades II\\Hades2.EXE", 3, 1000);
        OtherGames.add(so, "By hand", "", 0, 1001);
        check(OtherGames.matches("hades2.exe", "/home/x/Hades2") && OtherGames.matches("Hades2", "C:\\a\\hades2.exe") && !OtherGames.matches("hades2.exe", "hades.exe") && !OtherGames.matches("", "x"), "programs match by file name, ignoring .exe and capitals");
        java.util.Set<String> pl = OtherGames.tick(so, java.util.Arrays.asList("C:\\Windows\\explorer.exe", "C:\\Games\\Hades II\\Hades2.exe"), 20, 2000);
        check(pl.size() == 1 && OtherGames.all(so).get(0).seconds == 3 * 3600 + 20 && OtherGames.all(so).get(0).lastPlayed == 2000, "time is added to a running game");
        check(OtherGames.tick(so, java.util.Arrays.asList("explorer.exe"), 20, 2100).isEmpty() && OtherGames.totalSeconds(so) == 3 * 3600 + 20, "nothing is added when it is not running");
        check(Metrics.compute(so, 0, 0).get("hours") == 3, "other games count in the hours total");
        OtherGames.remove(so, og.id);
        check(OtherGames.all(so).size() == 1, "an other game can be removed");

        // Demos and playtests are left out.
        check(Tracker.isTrial("Foo Demo") && Tracker.isTrial("Bar: Playtest") && Tracker.isTrial("demo derby") && Tracker.isTrial("Foo Beta") && !Tracker.isTrial("Betamax") && !Tracker.isTrial("Demon Souls") && !Tracker.isTrial("Demolition Inc"), "demo and playtest names are recognised by whole word");
        Fake f6 = new Fake();
        f6.routes.put("GetOwnedGames", new Http.Response(200, owned(g(10, "One", 60, 2000), g(40, "Four Playtest", 0, 0), g(50, "Five Demo", 0, 0))));
        f6.routes.put("appid=10&", new Http.Response(200, achs(ach("A", true))));
        f6.routes.put("gameid=10", new Http.Response(200, "{\"achievementpercentages\":{\"achievements\":[]}}"));
        MemoryStore st6 = new MemoryStore();
        Tracker.Result r6 = new Tracker(new SteamClient(f6, "K", sid), st6).update(10000, 50, null);
        check(st6.games().size() == 1 && r6.checked == 1 && r6.errors.isEmpty(), "demos and playtests are not added");
        st6.setPref("skip_trials", "0");
        new Tracker(new SteamClient(f6, "K", sid), st6).importLibrary();
        check(st6.games().size() == 3, "they are added when the setting is off");

        // A game that answers 500 is reported, does not stop the others, and is left out when skipped.
        f.routes.put("appid=30&", new Http.Response(500, "oops"));
        MemoryStore st5 = new MemoryStore();
        Tracker t5 = new Tracker(new SteamClient(f, "K", sid), st5);
        Tracker.Result r5 = t5.update(10000, 50, null);
        check(r5.checked == 2 && r5.failedIds.size() == 1 && r5.failedIds.get(0) == 30 && r5.errors.size() == 1 && r5.errors.get(0).startsWith("Three") && r5.remaining == 0, "a failing game is listed and the rest are still checked");
        r5 = t5.update(10001, 50, null, new java.util.HashSet<Integer>(java.util.Arrays.asList(30)));
        check(r5.errors.isEmpty() && r5.failedIds.isEmpty(), "a skipped game is not tried again");
        // ...unless Steam's own lists say the game has no achievements at all: then it is just a game without any.
        f.routes.put("gameid=30", new Http.Response(200, "{\"achievementpercentages\":{\"achievements\":[]}}"));
        MemoryStore st7 = new MemoryStore();
        Tracker.Result r7 = new Tracker(new SteamClient(f, "K", sid), st7).update(10000, 50, null);
        check(r7.errors.isEmpty() && r7.checked == 3 && st7.game(30).noStats, "a 500 for a game with no achievements is not a failure");
        f.routes.remove("gameid=30");
        f.routes.put("appid=30&", new Http.Response(200, achs(ach("A", true))));

        // Importing the library adds games without checking achievements, and never twice.
        MemoryStore lib = new MemoryStore();
        Tracker lt = new Tracker(new SteamClient(f, "K", sid), lib);
        Tracker.LibraryResult lr = lt.importLibrary();
        check(lr.added == 3 && lr.alreadyThere == 0 && lib.games().size() == 3, "library import adds every game");
        check(lib.game(10).checkedAt == 0 && lib.game(10).hours == 1.0 && lib.game(10).name.equals("One"), "library import keeps name and hours but does not check");
        lr = lt.importLibrary();
        check(lr.added == 0 && lr.alreadyThere == 3, "library import twice adds nothing");

        // Nothing changed: nothing re-checked.
        f.urls.clear();
        r = t.update(10100, 50, null);
        check(r.checked == 0, "unchanged games are skipped");
        boolean asked = false; for (String u : f.urls) if (u.contains("GetPlayerAchievements")) asked = true;
        check(!asked, "no achievement requests when nothing changed");

        // Game one is played and unlocks one; game three is still complete.
        f.routes.put("GetOwnedGames", new Http.Response(200, owned(g(10, "One", 90, 9000), g(20, "Two", 0, 0), g(30, "Three", 120, 3000))));
        f.routes.put("appid=10&", new Http.Response(200, achs(ach("A", true), ach("B", true), ach("C", true))));
        r = t.update(20000, 50, null);
        check(r.checked == 1, "only changed game re-checked");
        check(r.events.size() == 2 && r.events.get(0).kind.equals(Event.UNLOCK) && r.events.get(0).delta == 2 && r.events.get(1).kind.equals(Event.COMPLETE), "unlock and complete events");
        check(st.missing(10).isEmpty(), "missing cleared when complete");
        check(r.newUnlocks.size() == 1 && r.newUnlocks.get(0).names.equals(Arrays.asList("NC", "NB")) && r.newUnlocks.get(0).delta == 2 && r.newUnlocks.get(0).collected == 3, "unlock names come from what left the missing list: " + r.newUnlocks.get(0).names);

        // Stale recheck after 14 days.
        r = t.update(20000 + Tracker.RECHECK_SEC + 5, 50, null);
        check(r.checked == 3, "stale games re-checked");
        check(r.events.isEmpty(), "no events when nothing new");

        // Budget and ordering: recent first.
        MemoryStore st2 = new MemoryStore();
        Fake f2 = new Fake();
        f2.routes.putAll(f.routes);
        f2.routes.put("GetOwnedGames", new Http.Response(200, owned(g(10, "One", 60, 2000), g(30, "Three", 120, 3000))));
        f2.routes.put("appid=10&", new Http.Response(200, achs(ach("A", true))));
        Tracker t2 = new Tracker(new SteamClient(f2, "K", sid), st2);
        r = t2.update(1, 1, null);
        check(r.checked == 1 && r.remaining == 1, "budget limits checks");
        check(st2.game(30).checkedAt > 0 && st2.game(10).checkedAt == 0, "most recently played checked first");

        // Rate limit stops the run.
        MemoryStore st3 = new MemoryStore();
        Fake f3 = new Fake();
        f3.routes.putAll(f.routes);
        f3.rateLimitAfter = 3;   // resolve skipped (numeric id); owned=1, then 2 ok, 3rd limited
        Tracker t3 = new Tracker(new SteamClient(f3, "K", sid), st3);
        f3.routes.put("GetOwnedGames", new Http.Response(200, owned(g(10, "One", 60, 3), g(30, "Three", 120, 2), g(20, "Two", 5, 1))));
        r = t3.update(1, 50, null);
        check(!r.errors.isEmpty() && r.remaining > 0, "rate limit stops and reports");
        check(f3.urls.size() <= 5, "no more requests after a 429");
    }

    static void wishlist() throws Exception {
        Fake f = new Fake();
        StringBuilder sb = new StringBuilder("{\"response\":{\"items\":[");
        for (int i = 0; i < 260; i++) { if (i > 0) sb.append(','); sb.append("{\"appid\":").append(1000000 + i).append(",\"priority\":").append(260 - i).append(",\"date_added\":5}"); }
        sb.append("]}}");
        f.routes.put("GetWishlist", new Http.Response(200, sb.toString()));
        SteamClient c = new SteamClient(f, "K", "76561198000000001");
        List<WishItem> w = c.wishlist("76561198000000001");
        check(w.size() == 260 && w.get(0).priority == 1, "wishlist sorted by priority");
        f.routes.put("GetItems", new Http.Response(200, "{\"response\":{\"store_items\":[{\"appid\":1000000,\"name\":\"Alpha\"}]}}"));
        List<Integer> ids = new ArrayList<>(); for (WishItem x : w) ids.add(x.appid);
        Map<Integer, String> names = c.storeNames(ids);
        check("Alpha".equals(names.get(1000000)), "store name parsed");
        int batches = 0, longest = 0;
        for (String u : f.urls) if (u.contains("GetItems")) { batches++; longest = Math.max(longest, u.length()); }
        check(batches == 7, "260 games in 7 batches of 40");
        check(longest < 2048, "every address under 2048 characters (" + longest + ")");
    }

    static void status() {
        Game x = new Game(1); x.hours = 0;
        check(x.effectiveStatus(1000, 30).equals("BACKLOG"), "backlog");
        x.hours = 2; x.lastPlayed = 900;
        check(x.effectiveStatus(1000, 30).equals("ACTIVE"), "active");
        x.lastPlayed = 1000 - 40 * 86400L;
        check(x.effectiveStatus(1000, 30).equals("IDLE"), "idle");
        x.total = 5; x.collected = 5;
        check(x.effectiveStatus(1000, 30).equals("COMPLETED"), "completed");
        x.status = "BACKLOG";
        check(x.effectiveStatus(1000, 30).equals("BACKLOG"), "own status wins");
    }

    static void buyAndInsights() throws Exception {
        String sid = "76561198000000001";
        Fake f = new Fake();
        f.routes.put("GetWishlist", new Http.Response(200, "{\"response\":{\"items\":[{\"appid\":10,\"priority\":1},{\"appid\":50,\"priority\":2},{\"appid\":60,\"priority\":3},{\"appid\":70,\"priority\":0}]}}"));
        f.routes.put("GetItems", new Http.Response(200, "{\"response\":{\"store_items\":[{\"appid\":50,\"name\":\"Fifty\"},{\"appid\":60,\"name\":\"Sixty\"}]}}"));
        MemoryStore st = new MemoryStore();
        st.saveGame(new Game(10));
        st.saveBuy(new BuyItem(60, "Sixty", 1));
        Wishlist.Result r = Wishlist.importInto(new SteamClient(f, "K", sid), st);
        check(r.owned == 1 && r.alreadyThere == 1 && r.added == 2, "wishlist counts " + r.owned + "/" + r.alreadyThere + "/" + r.added);
        List<BuyItem> b = st.buy();
        check(b.size() == 3 && b.get(0).appid == 60 && b.get(1).name.equals("Fifty") && b.get(2).name.equals("App 70"), "buy list order and fallback name");
        Fake fh = new Fake();
        fh.routes.put("appdetails", new Http.Response(200, "{\"77\":{\"success\":true,\"data\":{\"header_image\":\"https://x/h.jpg?t=1\"}}}"));
        check("https://x/h.jpg?t=1".equals(new SteamClient(fh, "K", sid).headerImage(77)), "header image from store");
        Fake fn = new Fake();
        fn.routes.put("appdetails", new Http.Response(200, "{\"78\":{\"success\":false}}"));
        check(new SteamClient(fn, "K", sid).headerImage(78) == null, "no header image gives null");
        Wishlist.Result again = Wishlist.importInto(new SteamClient(f, "K", sid), st);
        check(again.added == 0 && st.buy().size() == 3, "second import adds nothing");
        st.saveBuy(new BuyItem(999, "Dropped", 9)); st.saveBuy(new BuyItem(BuyItem.manualId("Typed in"), "Typed in", 10));
        Wishlist.Result gone = Wishlist.importInto(new SteamClient(f, "K", sid), st);
        check(gone.gone.size() == 1 && gone.gone.get(0).appid == 999 && st.buy().size() == 5, "off-wishlist game is offered, nothing removed yet");
        check(Wishlist.removeGone(st, gone) == 1 && st.buy().size() == 4, "removing drops only the off-wishlist game and keeps typed-in ones");
        Fake fe = new Fake();
        fe.routes.put("GetWishlist", new Http.Response(200, "{\"response\":{}}"));
        check(Wishlist.importInto(new SteamClient(fe, "K", sid), st).gone.isEmpty(), "an empty wishlist never offers to remove everything");

        MemoryStore s2 = new MemoryStore();
        Game a = new Game(1); a.name = "A"; a.collected = 9; a.total = 10;
        Game c = new Game(2); c.name = "B"; c.collected = 18; c.total = 20;
        Game d = new Game(3); d.name = "C"; d.collected = 1; d.total = 10;
        Game e = new Game(4); e.name = "D"; e.collected = 5; e.total = 5;
        for (Game x : new Game[]{a, c, d, e}) s2.saveGame(x);
        s2.saveMissing(1, java.util.Arrays.asList(new Missing("a1", "", 30)));
        s2.saveMissing(2, java.util.Arrays.asList(new Missing("b1", "", 70), new Missing("b2", "", 5)));
        s2.saveMissing(3, java.util.Arrays.asList(new Missing("c1", "", -1)));
        List<Insights.QuickWin> q = Insights.quickWins(s2, 10);
        check(q.size() == 3 && q.get(0).ach.name.equals("b1") && q.get(2).ach.name.equals("b2"), "quick wins across games, unknown skipped");
        check(Insights.quickWins(s2, 1).size() == 1, "quick wins limit");
        List<Game> al = Insights.almostThere(s2.games(), 2, 10);
        check(al.size() == 2 && al.get(0).appid == 1 && al.get(1).appid == 2, "almost there: at most 2 left, fewest first");
        check(Insights.almostThere(s2.games(), 1, 10).size() == 1, "almost there threshold");
        a.lastUnlock = 500; c.lastUnlock = 900; a.lastPlayed = 10; c.lastPlayed = 5;
        List<Game> ru = Insights.recentUnlocks(s2.games(), 5);
        check(ru.size() == 2 && ru.get(0).appid == 2, "recent unlocks newest first");
        check(Insights.recentlyPlayed(s2.games(), 5).get(0).appid == 1, "recently played");
        Insights.Summary sm = Insights.summary(s2.games(), 100, 30);
        check(sm.games == 4 && sm.done == 1 && sm.collected == 33 && sm.total == 45 && sm.status.get("COMPLETED") == 1, "summary");
        theme();
    }

    static void theme() {
        check(ThemeMath.isHex("#a1B2c3") && !ThemeMath.isHex("a1b2c3") && !ThemeMath.isHex("#12345"), "hex check");
        ThemeMath.Theme d = ThemeMath.theme("dark", null, true);
        check(d.bg == 0x0f1419 && d.card == 0x18202a && !d.light, "dark theme exact");
        check(ThemeMath.theme("auto", null, false).light && !ThemeMath.theme("auto", null, true).light, "auto follows phone");
        for (String k : ThemeMath.KEYS) {
            ThemeMath.Theme t = ThemeMath.theme(k, null, true);
            check(ThemeMath.ratio(t.text, t.bg) >= 4.5 && ThemeMath.ratio(t.text, t.card) >= 4.5, "text readable in " + k);
            check(ThemeMath.ratio(t.muted, t.card) >= 4.0, "muted readable in " + k);
        }
        ThemeMath.Theme pr = ThemeMath.theme("paper", null, true);
        check(pr.light && pr.text != 0x2b2417 || pr.light, "paper is a light theme");
        ThemeMath.Theme bad = ThemeMath.theme("custom", new String[]{"#000000", "#000000", "#010101"}, true);
        check(ThemeMath.ratio(bad.text, bad.bg) >= 4.5, "custom text forced readable");
        ThemeMath.Theme lt = ThemeMath.theme("light", null, true);
        int acc = ThemeMath.accent("#f2b84b", lt);
        check(ThemeMath.ratio(acc, lt.bg) >= 4.5, "accent made readable on a light page");
        check(ThemeMath.accent("#4cc9b0", d) == 0x4cc9b0, "teal accent unchanged on dark");
        check(ThemeMath.onAccent(0x4cc9b0) == 0x0b1117, "dark text on teal");

        MemoryStore st = new MemoryStore();
        History.record(st, 100, 10); History.record(st, 100, 12); History.record(st, 105, 20); History.record(st, 110, 30);
        List<History.Point> h = History.list(st);
        check(h.size() == 3 && h.get(0).value == 12, "history replaces same day");
        check(History.weekDelta(h, 110, 30) == 18, "week delta uses latest point 7+ days back");
        check(History.weekDelta(h, 103, 30) == null, "no week delta without old data");
        check("Nov 22".equals(History.label(20414)), "day label " + History.label(20414));
        check(History.epochDay(86400000L * 5 + 1000, 0) == 5 && History.epochDay(1000, -5000) == -1, "epoch day");
        check(Milestones.reached(30, Milestones.COMPLETED).length == 4 && Milestones.next(30, Milestones.COMPLETED) == 50 && Milestones.next(999999, Milestones.HOURS) == -1, "milestones");
    }

    static String rGame(int id, String title, int max, int got, int hc, String date) {
        return "{\"GameID\":" + id + ",\"Title\":\"" + title + "\",\"ImageIcon\":\"/Images/0" + id + ".png\",\"ConsoleName\":\"Game Boy\",\"MaxPossible\":" + max + ",\"NumAwarded\":" + got + ",\"NumAwardedHardcore\":" + hc + ",\"MostRecentAwardedDate\":" + (date == null ? "null" : "\"" + date + "\"") + "}";
    }

    static String rDetail(String... achs) {
        return "{\"ID\":1,\"Title\":\"T\",\"ImageIcon\":\"/Images/i.png\",\"ImageIngame\":\"/Images/s.png\",\"NumDistinctPlayers\":200,\"Achievements\":{" + String.join(",", achs) + "}}";
    }

    static String rAch(int id, int pts, int awarded, boolean got, boolean hc) {
        return "\"" + id + "\":{\"ID\":" + id + ",\"Title\":\"A" + id + "\",\"Description\":\"D" + id + "\",\"Points\":" + pts + ",\"NumAwarded\":" + awarded + (got ? ",\"DateEarned\":\"2022-07-26 23:56:15\"" : "") + (hc ? ",\"DateEarnedHardcore\":\"2022-07-26 23:56:15\"" : "") + "}";
    }

    static void retro() throws Exception {
        check(Dates.parse("1970-01-02T00:00:00+00:00") == 86400, "date iso");
        check(Dates.parse("1970-01-01 01:00:00") == 3600, "date space");
        check(Dates.parse("1970-01-01T05:00:00-05:00") == 36000, "date offset");
        check(Dates.parse(null) == 0 && Dates.parse("nope") == 0, "date junk");
        check(Dates.parse("2022-07-26T23:56:15+00:00") == 1658879775L, "date real " + Dates.parse("2022-07-26T23:56:15+00:00"));

        Fake f = new Fake();
        f.routes.put("API_GetUserCompletionProgress", new Http.Response(200, "{\"Count\":2,\"Total\":3,\"Results\":[" + rGame(1, "One", 10, 5, 3, "2022-07-26T23:56:15+00:00") + "," + rGame(2, "Two", 4, 4, 4, null) + "]}"));
        RaClient ra = new RaClient(f, "bob", "KEY");
        ra.pageSize = 2;
        f.routes.clear();
        f.routes.put("o=0", new Http.Response(200, "{\"Count\":2,\"Total\":3,\"Results\":[" + rGame(1, "One", 10, 5, 3, "2022-07-26T23:56:15+00:00") + "," + rGame(2, "Two", 4, 4, 4, null) + "]}"));
        f.routes.put("o=2", new Http.Response(200, "{\"Count\":1,\"Total\":3,\"Results\":[" + rGame(3, "Three", 8, 0, 0, null) + "]}"));
        List<RetroGame> list = ra.completion();
        check(list.size() == 3 && list.get(0).title.equals("One") && list.get(0).hardcore == 3 && list.get(0).lastAward > 0, "retro completion pages");
        check(f.urls.size() == 2 && f.urls.get(0).contains("u=bob") && f.urls.get(0).contains("y=KEY"), "retro request has user and key");

        Fake fp = new Fake();
        fp.routes.put("c=1&o=0", new Http.Response(200, "{\"Total\":42,\"Results\":[]}"));
        check(new RaClient(fp, "bob", "k").ping() == 42, "retro ping");
        Fake fw = new Fake();
        fw.routes.put("o=0", new Http.Response(200, "{\"Count\":2,\"Total\":3,\"Results\":[{\"ID\":7,\"Title\":\"Seven\",\"ImageIcon\":\"/Images/7.png\",\"ConsoleName\":\"SNES\",\"PointsTotal\":300,\"AchievementsPublished\":40},{\"ID\":1,\"Title\":\"One\",\"ConsoleName\":\"Game Boy\",\"AchievementsPublished\":4}]}"));
        fw.routes.put("o=2", new Http.Response(200, "{\"Count\":1,\"Total\":3,\"Results\":[{\"ID\":9,\"Title\":\"Nine\",\"ConsoleName\":\"NES\",\"AchievementsPublished\":12}]}"));
        RaClient rw = new RaClient(fw, "bob", "k");
        rw.pageSize = 2;
        List<RetroGame> want = rw.wantToPlay();
        check(want.size() == 3 && want.get(0).total == 40 && want.get(0).ptsTotal == 300 && want.get(0).console.equals("SNES"), "want to play list pages and fields");
        MemoryStore sw = new MemoryStore();
        RetroGame existing = new RetroGame(1); existing.title = "One"; existing.collected = 2; sw.saveRetro(existing);
        RetroTracker.WantResult wr = new RetroTracker(rw, sw).importWantToPlay();
        check(wr.added == 2 && wr.alreadyThere == 1 && sw.retroGame(7).checkedAt == 0 && sw.retroGame(1).collected == 2, "want to play import skips games already there");
        check(new RetroTracker(rw, sw).importWantToPlay().added == 0, "want to play import twice adds nothing");
        Fake fe = new Fake();
        fe.routes.put("API_", new Http.Response(401, ""));
        try { new RaClient(fe, "bob", "bad").completion(); check(false, "retro 401 throws"); } catch (RaException e) { check(e.getMessage().contains("API key"), "retro 401 message"); }
        Fake fe2 = new Fake();
        fe2.routes.put("API_", new Http.Response(200, "{\"message\":\"x\"}"));
        try { new RaClient(fe2, "bob", "k").completion(); check(false, "retro no results throws"); } catch (RaException e) { check(true, "retro no results"); }

        Fake fd = new Fake();
        fd.routes.put("API_GetGameInfoAndUserProgress", new Http.Response(200, rDetail(rAch(1, 5, 100, true, true), rAch(2, 10, 20, false, false), rAch(3, 25, 100, true, false), rAch(4, 3, 150, false, false))));
        RaClient.Detail d = new RaClient(fd, "bob", "k").game(1);
        check(d.total == 4 && d.earned == 2 && d.earnedHc == 1 && d.pts == 30 && d.ptsHc == 5 && d.ptsTotal == 43, "retro detail points");
        check(d.missing.size() == 2 && d.missing.get(0).name.equals("A4") && d.missing.get(0).pct == 75.0 && d.missing.get(0).points == 3, "retro missing easiest first");
        check(d.banner.equals("/Images/s.png") && RaClient.mediaUrl(d.banner).equals("https://media.retroachievements.org/Images/s.png"), "retro media url");

        {
            Fake fx = new Fake();
            fx.routes.put("API_GetGameInfoAndUserProgress", new Http.Response(200, rDetail(rAch(1, 5, 100, true, true).replace("\"Points\":5", "\"Points\":5,\"TrueRatio\":40"), rAch(2, 10, 20, true, false).replace("\"Points\":10", "\"Points\":10,\"TrueRatio\":90"), rAch(3, 25, 100, false, false).replace("\"Points\":25", "\"Points\":25,\"TrueRatio\":60"))));
            RaClient.Detail dx = new RaClient(fx, "bob", "k").game(1);
            check(dx.trueTotal == 190 && dx.trueEarned == 40, "retropoints: what the game offers, and only what you earned in hardcore");
            Fake fs = new Fake();
            fs.routes.put("API_GetUserSummary", new Http.Response(200, "{\"TotalPoints\":1200,\"TotalSoftcorePoints\":300,\"TotalTruePoints\":5400}"));
            fs.routes.put("API_GetGame.php", new Http.Response(200, "{\"ImageIngame\":\"/Images/in.png\",\"ImageIcon\":\"/Images/ic.png\"}"));
            RaClient.Summary sm = new RaClient(fs, "bob", "k").summary();
            check(sm.hardcore == 1200 && sm.softcore == 300 && sm.retro == 5400, "the three account point totals");
            check(new RaClient(fs, "bob", "k").images(7)[0].equals("/Images/in.png"), "a game's in-game picture without its progress");
            MemoryStore bs = new MemoryStore();
            RetroGame bg = new RetroGame(7); bg.title = "No banner yet"; bg.icon = "/Images/old.png"; bs.saveRetro(bg);
            fs.routes.put("API_GetUserCompletionProgress", new Http.Response(200, "{\"Total\":1,\"Results\":[" + rGame(7, "No banner yet", 4, 0, 0, null) + "]}"));
            fs.routes.put("&g=7", new Http.Response(500, "x"));
            new RetroTracker(new RaClient(fs, "bob", "k"), bs).update(1, 0, null);
            check(bs.retroGame(7).banner.equals("/Images/in.png") && bs.pref("ra_pts_hc", "").equals("1200"), "games without a banner get their in-game picture, and the account totals are kept");
        }
        Fake ft = new Fake();
        ft.routes.put("o=0", new Http.Response(200, "{\"Total\":3,\"Results\":[" + rGame(1, "One", 4, 2, 1, "2022-07-26T23:56:15+00:00") + "," + rGame(2, "Two", 4, 4, 4, "2022-07-25T00:00:00+00:00") + "," + rGame(3, "Three", 8, 0, 0, null) + "]}"));
        ft.routes.put("&g=1", new Http.Response(200, rDetail(rAch(1, 5, 100, true, true), rAch(2, 10, 20, true, false), rAch(3, 25, 100, false, false), rAch(4, 3, 150, false, false))));
        ft.routes.put("&g=2", new Http.Response(200, rDetail(rAch(1, 5, 100, true, true))));
        ft.routes.put("&g=3", new Http.Response(200, rDetail(rAch(1, 5, 100, false, false))));
        MemoryStore st = new MemoryStore();
        RetroTracker rt = new RetroTracker(new RaClient(ft, "bob", "k"), st);
        RetroTracker.Result rr = rt.update(5000000000L, 2, null);
        check(rr.games == 3 && rr.checked == 2 && rr.remaining == 1, "retro budget " + rr.checked + "/" + rr.remaining);
        check(st.retroGame(1).checkedAt > 0 && st.retroGame(2).checkedAt > 0 && st.retroGame(3).checkedAt == 0, "retro newest award checked first");
        check(st.retroGame(1).pts == 15 && st.retroGame(1).ptsTotal == 43 && st.retroGame(1).banner.equals("/Images/s.png"), "retro points stored");
        check(st.missing(-1).size() == 2 && st.missing(1).isEmpty(), "retro missing stored under negative id");
        rr = rt.update(5000000100L, 5, null);
        check(rr.checked == 1 && rr.remaining == 0, "only the unchecked game is checked next");
        Insights.RetroSummary rs = Insights.retroSummary(st.retroGames());
        check(rs.games == 3 && rs.collected == 6 && rs.total == 16 && rs.hardcore == 5 && rs.mastered == 1 && rs.pts >= 0, "retro summary");

        // a new unlock is reported, an unchanged game is not re-checked
        ft.routes.put("o=0", new Http.Response(200, "{\"Total\":3,\"Results\":[" + rGame(1, "One", 4, 3, 1, "2022-08-01T00:00:00+00:00") + "," + rGame(2, "Two", 4, 4, 4, "2022-07-25T00:00:00+00:00") + "," + rGame(3, "Three", 8, 0, 0, null) + "]}"));
        rr = rt.update(5000000200L, 5, null);
        check(rr.checked == 1 && rr.unlocks == 1, "retro unlock counted");
        {
            long nowMs = 5000000200L * 1000L;
            Alerts.buildAll(st, new ArrayList<Event>(), rr.newUnlocks, rr.completed, rr.mastered, true, 14, nowMs, 0);
            check(st.pref("ch_prog", "").contains("\"ra\":1"), "a retro unlock moves the daily challenge progress: " + st.pref("ch_prog", ""));
        }
        {   // a game the app had not seen yet, started since the last update, still counts what you earned since then
            Fake fn = new Fake();
            fn.routes.put("o=0", new Http.Response(200, "{\"Total\":1,\"Results\":[" + rGame(9, "Brand new", 4, 1, 0, "2022-07-26T23:56:15+00:00") + "]}"));
            fn.routes.put("&g=9", new Http.Response(200, rDetail(rAch(1, 5, 100, true, false), rAch(2, 5, 100, false, false))));
            MemoryStore sn = new MemoryStore();
            sn.setPref("lastRetroUpdate", "1658879000");
            RetroTracker.Result rn = new RetroTracker(new RaClient(fn, "bob", "k"), sn).update(1658880000L, 5, null);
            check(rn.unlocks == 1 && rn.newUnlocks.size() == 1, "a new game's fresh unlock is counted: " + rn.unlocks);
            MemoryStore s0 = new MemoryStore();
            RetroTracker.Result r0 = new RetroTracker(new RaClient(fn, "bob", "k"), s0).update(1658880000L, 5, null);
            check(r0.unlocks == 0, "the very first update counts nothing as new");
        }
        Fake fl = new Fake();
        fl.routes.putAll(ft.routes);
        fl.rateLimitAfter = 1;
        MemoryStore st2 = new MemoryStore();
        RetroTracker.Result r429 = new RetroTracker(new RaClient(fl, "bob", "k"), st2).update(1, 5, null);
        check(!r429.errors.isEmpty() && r429.remaining > 0, "retro rate limit stops");
    }

    static String serviceJson() throws Exception {
        java.security.KeyPairGenerator kg = java.security.KeyPairGenerator.getInstance("RSA");
        kg.initialize(2048);
        java.security.KeyPair kp = kg.generateKeyPair();
        keyPair = kp;
        String b64 = java.util.Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(kp.getPrivate().getEncoded());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "service_account");
        m.put("client_email", "tracker@proj.iam.gserviceaccount.com");
        m.put("private_key", "-----BEGIN PRIVATE KEY-----\n" + b64 + "\n-----END PRIVATE KEY-----\n");
        m.put("token_uri", "https://oauth2.googleapis.com/token");
        return Json.write(m);
    }
    static java.security.KeyPair keyPair;

    static List<Object> row(Object... v) { return new ArrayList<>(Arrays.asList(v)); }

    static String grid(List<List<Object>> g) { return Json.write(java.util.Collections.singletonMap("values", g)); }


    static void grid() throws Exception {
        List<Game> gs = new ArrayList<>();
        Game a = new Game(1); a.name = "Zed, the \"game\""; a.hours = 12.34; a.collected = 5; a.total = 10; a.lastPlayed = 1700000000L; gs.add(a);
        Game b = new Game(2); b.name = "alpha"; b.hours = 100; b.collected = 10; b.total = 10; gs.add(b);
        Game c = new Game(3); c.name = "Beta"; c.hours = 0; gs.add(c);                         // no achievements: blank cells
        GridData g = GridData.steam(gs, 1700000100L, 30);
        check(g.rows.size() == 3 && g.cols.size() == 9, "grid has every game and column");
        check(GridData.day(1700000000L).equals("2023-11-14") && GridData.day(0).equals("1970-01-01") && GridData.day(951782400L).equals("2000-02-29"), "dates show as yyyy-mm-dd");
        GridData byName = g.sorted(0, true);
        check(byName.rows.get(0).key == 2 && byName.rows.get(1).key == 3 && byName.rows.get(2).key == 1, "A to Z ignores case");
        GridData byPct = g.sorted(g.indexOf("pct"), false);
        check(byPct.rows.get(0).key == 2 && byPct.rows.get(1).key == 1 && byPct.rows.get(2).key == 3, "highest percent first, blank last");
        check(g.sorted(g.indexOf("pct"), true).rows.get(2).key == 3, "blank stays last when ascending");
        check(g.sorted(g.indexOf("hours"), false).rows.get(0).key == 2, "numbers sort as numbers");
        check(g.filtered("ALP", "").rows.size() == 1 && g.filtered("", "COMPLETED").rows.size() == 1 && g.filtered("", "All").rows.size() == 3, "search and status filter");
        check(g.filtered("2023-11", "").rows.size() == 1, "search also looks at shown dates");
        String[] t = g.totals();
        check(t[0].equals("3 games") && t[g.indexOf("hours")].equals("112.3") && t[g.indexOf("got")].equals("15") && t[g.indexOf("pct")].equals("75%"), "totals row: " + java.util.Arrays.toString(t));
        String csv = g.csv();
        check(csv.startsWith("Game,Status,Hours,Collected,Total,Done,Left,Last played,Last unlock\r\n") && csv.contains("\"Zed, the \"\"game\"\"\""), "csv header and quoting");
        check(csv.contains(",12.3,5,10,50,5,2023-11-14,"), "csv uses plain numbers and dates: " + csv.split("\r\n")[1]);
        // big: no limits
        List<Game> many = new ArrayList<>();
        for (int i = 0; i < 20000; i++) { Game x = new Game(i + 10); x.name = "G" + i; x.hours = i % 97; x.collected = i % 5; x.total = 5; many.add(x); }
        GridData big = GridData.steam(many, 1700000000L, 30).sorted(2, false);
        check(big.rows.size() == 20000 && big.csv().length() > 400000, "20,000 rows sort and export");
        List<RetroGame> rg = new ArrayList<>();
        RetroGame r = new RetroGame(5); r.title = "Sonic"; r.console = "MD"; r.collected = 3; r.hardcore = 1; r.total = 12; r.pts = 40; rg.add(r);
        GridData rt = GridData.retro(rg);
        check(rt.text(rt.rows.get(0), rt.indexOf("pct")).equals("25%") && rt.text(rt.rows.get(0), rt.indexOf("ptsSc")).equals("40") && rt.text(rt.rows.get(0), rt.indexOf("ptsTotal")).isEmpty(), "retro cells");
        List<Models.BuyItem> bl = new ArrayList<>(); bl.add(new Models.BuyItem(77, "Hades", 1)); bl.add(new Models.BuyItem(Models.BuyItem.manualId("Manual"), "Manual", 2));
        GridData by = GridData.buy(bl);
        check(by.totals()[1].equals("2 games") && by.text(by.rows.get(0), 2).equals("77") && by.rows.size() == 2, "buy list grid");
    }

    static final long DAY = 86400000L;

    static void features() throws Exception {
        // ---- Steam name and picture
        Fake pf = new Fake();
        pf.routes.put("GetPlayerSummaries", new Http.Response(200, "{\"response\":{\"players\":[{\"personaname\":\"Ace\",\"avatarfull\":\"https://x/a.jpg\",\"profileurl\":\"https://steamcommunity.com/id/ace/\",\"timecreated\":1300000000}]}}"));
        pf.routes.put("GetSteamLevel", new Http.Response(200, "{\"response\":{\"player_level\":42}}"));
        SteamClient.Profile prof = new SteamClient(pf, "K", "76561198000000001").profile("76561198000000001");
        MemoryStore ps = new MemoryStore();
        check(Showcase.profileName(ps).equals("Player"), "profile name defaults to Player");
        SteamClient.saveProfile(ps, prof);
        check(prof.name.equals("Ace") && prof.level == 42 && prof.since == 1300000000L && Showcase.profileName(ps).equals("Ace"), "Steam name is used for the profile");
        Showcase.setProfileName(ps, "Mine");
        check(Showcase.profileName(ps).equals("Mine"), "a name you typed wins over the Steam name");
        // ---- level cap and prestige
        check(Xp.levelFor(Xp.forLevel(100)) == 100 && Xp.levelFor(Xp.forLevel(100) * 5) == 100, "levels stop at 100");
        MemoryStore pst = new MemoryStore();
        for (int i = 0; i < 40; i++) { Game pg = new Game(5000 + i); pg.name = "G" + i; pg.total = 100; pg.collected = 100; pg.hours = 50; pst.saveGame(pg); }   // 40,000 + 4,000 + 1,000 XP
        check(Xp.profile(pst).level < Xp.MAX_LEVEL && !Xp.canPrestige(pst) && Xp.prestigeNow(pst) == -1, "cannot prestige before level 100");
        Xp.addBonus(pst, 500000);
        Xp.Profile top = Xp.profile(pst);
        check(top.maxed && top.level == 100 && top.frac == 1.0 && top.toNext() == 0 && top.prestige == 0 && top.absLevel == 100, "maxed at 100");
        long totalBefore = top.total;
        check(Xp.prestigeNow(pst) == 1, "prestige works at the top");
        Xp.Profile fresh = Xp.profile(pst);
        check(fresh.level == 1 && fresh.xp == 0 && fresh.prestige == 1 && fresh.absLevel == 101 && fresh.total == totalBefore && !fresh.maxed, "prestige restarts the levels and keeps total XP");
        Xp.addBonus(pst, 100);
        check(Xp.profile(pst).level == 2 && Xp.profile(pst).absLevel == 102, "levels climb again after prestige");
        check(Xp.prestigeName(0).isEmpty() && Xp.prestigeName(1).equals("Bronze") && Xp.prestigeName(5).equals("Diamond") && Xp.prestigeName(9).equals("Mythic"), "prestige names");
        boolean lvlBadge = false;
        for (Badges.Badge bg : Badges.all(pst, 0, 0)) if (bg.id.equals("lvl100") && bg.earned) lvlBadge = true;
        check(lvlBadge, "level badges count prestige levels, so they stay earned");

        // ---- XP and levels
        check(Xp.forLevel(1) == 0 && Xp.forLevel(2) == 100 && Xp.forLevel(3) == 300 && Xp.forLevel(4) == 600, "level thresholds");
        boolean lv = true;
        for (long xp = 0; xp < 400000; xp += 37) { int l = Xp.levelFor(xp); if (!(Xp.forLevel(l) <= xp && xp < Xp.forLevel(l + 1))) lv = false; }
        check(lv && Xp.levelFor(99) == 1 && Xp.levelFor(100) == 2 && Xp.levelFor(-5) == 1, "levelFor matches the thresholds everywhere");
        check(Xp.title(1).equals("Newcomer") && Xp.title(10).equals("Collector") && Xp.title(500).equals("Immortal"), "titles");
        MemoryStore st = new MemoryStore();
        Game a = new Game(1); a.name = "Alpha"; a.hours = 21; a.collected = 10; a.total = 10; a.checkedAt = 1; st.saveGame(a);
        Game b = new Game(2); b.name = "Beta"; b.hours = 4; b.collected = 8; b.total = 10; b.checkedAt = 1; st.saveGame(b);
        Models.RetroGame r1 = new Models.RetroGame(7); r1.title = "Sonic"; r1.console = "MD"; r1.total = 10; r1.collected = 10; r1.hardcore = 10; r1.pts = 100; st.saveRetro(r1);
        Models.RetroGame r2 = new Models.RetroGame(8); r2.title = "Zelda"; r2.console = "NES"; r2.total = 20; r2.collected = 5; r2.hardcore = 2; r2.pts = 20; st.saveRetro(r2);
        // steam: 18*10 + 100 + 25/2=12 -> 292 ; retro: 10*10+50+250 = 400, 5*10+10 = 60 -> 460
        check(Xp.base(st) == 292 + 460, "base XP: " + Xp.base(st));
        Xp.addBonus(st, 48);
        Xp.Profile p = Xp.profile(st);
        check(p.xp == 800 && p.level == 4 && p.levelStart == 600 && p.levelEnd == 1000, "profile level for 800 XP: " + p.level);
        check(p.level == Xp.levelFor(800) && p.frac >= 0 && p.frac < 1 && p.toNext() == p.levelEnd - 800, "profile numbers fit together");

        long now = 1700000000000L, tz = 0;
        // ---- daily challenges
        Challenges.State s0 = Challenges.peek(st, now, tz);
        check(s0.list.size() == 4 && s0.list.get(0).kind.equals("any") && s0.streak == 0, "four daily challenges, none done");
        Challenges.State again = Challenges.peek(st, now + 3600000, tz);
        check(again.list.get(1).id.equals(s0.list.get(1).id) && again.list.get(2).id.equals(s0.list.get(2).id), "same challenges all day");
        Challenges.State tomorrow = Challenges.peek(st, now + DAY, tz);
        check(tomorrow.day == s0.day + 1 && tomorrow.list.get(0).id.contains(":any:") && !tomorrow.list.get(0).id.equals(s0.list.get(0).id), "new day, new set");
        Challenges.peek(st, now, tz);
        Challenges.record(st, now, tz, 1, 0, 0);
        long before = Xp.bonus(st);
        Challenges.State paid = Challenges.today(st, now, tz);
        check(paid.newlyDone.size() >= 1 && paid.newlyDone.get(0).kind.equals("any") && Xp.bonus(st) == before + 20 && paid.streak == 1, "finishing a challenge pays XP once and starts a streak");
        Challenges.State twice = Challenges.today(st, now, tz);
        check(twice.newlyDone.isEmpty() && Xp.bonus(st) == before + 20, "not paid twice");
        check(Challenges.peek(st, now, tz).list.get(0).done && Challenges.peek(st, now, tz).list.get(0).progress == 1, "shown as done");
        Challenges.record(st, now + DAY, tz, 3, 0, 0); Challenges.today(st, now + DAY, tz);
        check(Challenges.streak(st, now + DAY, tz) == 2, "streak grows on consecutive days");
        check(Challenges.streak(st, now + 2 * DAY, tz) == 2 && Challenges.streak(st, now + 3 * DAY, tz) == 0, "streak survives one quiet day, then ends");
        // play-time, weekly and monthly challenges and skipping
        Challenges.State pc = Challenges.peek(st, now, tz);
        Challenges.Challenge play = null;
        for (int d = 0; d < 40 && play == null; d++) { Challenges.Challenge c = Challenges.peek(st, now + d * DAY, tz).list.get(3); if (c.kind.equals("play")) play = c; }
        check(play != null && play.target >= 60 && play.target <= 300 && play.target % 60 == 0, "daily play challenge is 1-5 hours");
        check(pc.weekly.size() == 4 && pc.monthly.size() == 4 && pc.weekly.get(1).kind.equals("play") && pc.monthly.get(1).kind.equals("play"), "weekly and monthly sets");
        check(pc.weekly.get(1).target >= 300 && pc.weekly.get(1).target <= 900 && pc.monthly.get(1).target >= 1200 && pc.monthly.get(1).target <= 3000, "weekly 5-15h, monthly 20-50h");
        long pnow = now + 40 * DAY;
        while (!Challenges.peek(st, pnow, tz).list.get(3).kind.equals("play") || !Challenges.peek(st, pnow + 39 * DAY, tz).list.get(3).kind.equals("play")) pnow += DAY;
        Challenges.peek(st, pnow, tz);
        Challenges.recordPlay(st, pnow, tz, 3600 * 2 + 1800);
        Challenges.State p1 = Challenges.peek(st, pnow, tz);
        check(p1.list.get(3).progress == Math.min(p1.list.get(3).target, 150) && p1.weekly.get(1).progress == 150 && p1.monthly.get(1).progress == 150, "play time counts in every period: " + p1.list.get(3).progress);
        check(p1.list.get(3).progressText().contains("/") && p1.list.get(3).progressText().endsWith(" h"), "play progress is shown in hours");
        long total = 0;
        for (int d = 1; d < 40; d++) { Challenges.recordPlay(st, pnow + d * DAY, tz, 3600); }
        check(Challenges.peek(st, pnow + 39 * DAY, tz).list.get(3).progress == 60 && Challenges.peek(st, pnow + 40 * DAY, tz).list.get(3).progress == 0, "a new day starts with no play time");
        // skipping: one per category per period
        Challenges.State k0 = Challenges.peek(st, now + 100 * DAY, tz);
        check(k0.canSkipDay && k0.canSkipWeek && k0.canSkipMonth, "skips are available at first");
        String oldId = k0.list.get(1).id;
        check(Challenges.skip(st, Challenges.DAY, oldId, now + 100 * DAY, tz), "a challenge can be skipped");
        Challenges.State k1 = Challenges.peek(st, now + 100 * DAY, tz);
        check(!k1.list.get(1).id.equals(oldId) && k1.list.size() == 4 && !k1.canSkipDay && k1.canSkipWeek, "skipped challenge is replaced; daily skip used");
        check(!Challenges.skip(st, Challenges.DAY, k1.list.get(2).id, now + 100 * DAY, tz), "only one daily skip per day");
        boolean wsk = Challenges.skip(st, Challenges.WEEK, k1.weekly.get(2).id, now + 100 * DAY, tz), msk = Challenges.skip(st, Challenges.MONTH, k1.monthly.get(2).id, now + 100 * DAY, tz);
        check(wsk && msk, "weekly and monthly skips are separate: " + wsk + " " + msk + " " + k1.weekly.get(2).title + " | " + k1.monthly.get(2).title);
        check(!Challenges.skip(st, Challenges.WEEK, Challenges.peek(st, now + 100 * DAY, tz).weekly.get(0).id, now + 100 * DAY, tz), "one weekly skip");
        check(Challenges.peek(st, now + 101 * DAY, tz).canSkipDay, "the daily skip comes back the next day");
        // a finished challenge cannot be skipped, and a skip never hands out an instant win
        Challenges.record(st, now + 102 * DAY, tz, 1, 0, 0);
        Challenges.State k2 = Challenges.peek(st, now + 102 * DAY, tz);
        check(!Challenges.skip(st, Challenges.DAY, k2.list.get(0).id, now + 102 * DAY, tz), "finished challenges cannot be skipped");
        check(Challenges.skip(st, Challenges.DAY, k2.list.get(1).id, now + 102 * DAY, tz) && !Challenges.peek(st, now + 102 * DAY, tz).list.get(1).done, "replacement is not already done");
        // weekly challenge pays once and does not touch the daily streak
        Challenges.record(st, now + 200 * DAY, tz, 40, 0, 0);
        long xb0 = Xp.bonus(st);
        Challenges.State wp = Challenges.today(st, now + 200 * DAY, tz);
        boolean wkDone = false; for (Challenges.Challenge c : wp.newlyDone) if (c.period.equals(Challenges.WEEK)) wkDone = true;
        check(wkDone && Xp.bonus(st) > xb0, "weekly challenge is paid");
        // bonus for finishing a whole category
        long bd = now + 300 * DAY;
        while (Challenges.peek(st, bd, tz).weekly.get(2).kind.equals("game")) bd += 7 * DAY;
        Challenges.peek(st, bd, tz);
        Challenges.record(st, bd, tz, 60, 50, 5, 20, 20);
        Challenges.recordPlay(st, bd, tz, 3600 * 60);
        long xb1 = Xp.bonus(st);
        Challenges.State bs0 = Challenges.today(st, bd, tz);
        long gained = Xp.bonus(st) - xb1, sum = 0; boolean bonusSeen = false;
        for (Challenges.Challenge c : bs0.newlyDone) { sum += c.xp; if (c.kind.equals("bonus")) bonusSeen = true; }
        check(bs0.allDoneWeek && bonusSeen && gained == sum, "all-done bonus is paid with the challenges: " + gained + " vs " + sum);
        long xb2 = Xp.bonus(st);
        Challenges.today(st, bd, tz);
        check(Xp.bonus(st) == xb2, "bonus is paid once");
        // the "finish a named game" challenge uses a game that is nearly done
        long gameDay = -1;
        for (int d = 0; d < 400 && gameDay < 0; d++) for (Challenges.Challenge c : Challenges.peek(st, now + (20 + d) * DAY, tz).weekly) if (c.kind.equals("game") && c.gameId == 2 && c.title.contains("Beta (2 left)")) gameDay = 20 + d;
        check(gameDay >= 0, "a nearly finished game is offered as a challenge");
        Challenges.peek(st, now + gameDay * DAY, tz);
        b.collected = 10; st.saveGame(b);
        boolean gameDone = false;
        for (Challenges.Challenge c : Challenges.peek(st, now + gameDay * DAY, tz).weekly) if (c.kind.equals("game") && c.done) gameDone = true;
        check(gameDone, "that challenge completes when the game is finished");

        // ---- which achievements can be picked, and the "unlock one random achievement" daily
        check(!Challenges.rollable("Speedy", "Finish the level in 2 hours", 10) && !Challenges.rollable("Dedicated", "Play for 50 hours", 10)
            && !Challenges.rollable("Regular", "Collect 30 daily rewards", 10) && !Challenges.rollable("Loyal", "Log in 7 days in a row", 10)
            && !Challenges.rollable("The End", "Beat the game", 10) && !Challenges.rollable("Ghost", "Nobody has this", 0.0)
            && !Challenges.rollable("Quick", "Win a match within 10 minutes", 4), "time, daily-reward, streak, finish-the-game and 0.0% achievements are not rolled");
        check(Challenges.rollable("Pacifist", "Finish a level without being seen", 12) && Challenges.rollable("Collector", "Collect 10 coins", 30) && Challenges.rollable("Mystery", "", -1), "ordinary achievements can be rolled");
        MemoryStore pks = new MemoryStore();
        Game pkg = new Game(5); pkg.name = "Picky"; pkg.collected = 1; pkg.total = 4; pkg.checkedAt = 1; pks.saveGame(pkg);
        List<Models.Missing> pkm = new ArrayList<>();
        pkm.add(new Models.Missing("Marathon", "Play for 20 hours", 8)); pkm.add(new Models.Missing("Rush", "Finish in 1 hour", 5)); pkm.add(new Models.Missing("Ghost", "Nobody", 0.0)); pkm.add(new Models.Missing("Explorer", "Visit every room", 20));
        pks.saveMissing(5, pkm);
        boolean allExplorer = true;
        for (int d = 0; d < 30; d++) { Challenges.Challenge c = Challenges.peek(pks, now + d * DAY, tz).list.get(2); if (!(c.kind.equals("pick") && c.ach.equals("Explorer") && c.gameId == 5)) allExplorer = false; }
        check(allExplorer, "the daily pick only ever chooses an achievement that can be rolled");
        long pkd = now + 10 * DAY;
        Challenges.Challenge pkc = Challenges.peek(pks, pkd, tz).list.get(2);
        check(pkc.title.contains("Explorer") && pkc.title.contains("Picky") && !pkc.done, "pick challenge names the achievement and the game");
        pks.saveMissing(5, new ArrayList<>(pkm.subList(0, 3)));
        Challenges.State pkdone = Challenges.today(pks, pkd, tz);
        check(pkdone.list.get(2).done, "pick challenge completes when that achievement is unlocked");
        check(Challenges.peek(new MemoryStore(), now, tz).list.get(2).kind.equals("rare"), "with no game to pick from, a rare-achievement challenge is offered instead");
        Challenges.record(st, now + 500 * DAY, tz, 3, 0, 0, 2, 2);
        Challenges.State rs = Challenges.peek(st, now + 500 * DAY, tz);
        boolean rareOk = true; for (Challenges.Challenge c : rs.list) if (c.kind.equals("rare") && c.progress != 1) rareOk = false; else if (c.kind.equals("games") && c.progress != Math.min(2, c.target)) rareOk = false;
        check(rareOk, "rare and different-games challenges count what an update saw");
        boolean noFinishDaily = true;
        for (int d = 0; d < 200; d++) for (Challenges.Challenge c : Challenges.peek(st, now + d * DAY, tz).list) if (c.kind.equals("finish") || c.kind.equals("game")) noFinishDaily = false;
        check(noFinishDaily, "finishing a game is no longer a daily challenge");

        // ---- badges
        MemoryStore bs = new MemoryStore();
        Game g1 = new Game(1); g1.name = "G"; g1.collected = 12; g1.total = 20; g1.hours = 2; bs.saveGame(g1);
        check(Badges.newlyEarned(bs, now, tz).isEmpty(), "first look only notes what you already have");
        g1.collected = 20; bs.saveGame(g1);
        long xb = Xp.bonus(bs);
        List<Badges.Badge> got = Badges.newlyEarned(bs, now, tz);
        boolean f10 = false, fin = false;
        for (Badges.Badge x : got) { if (x.id.equals("first10")) f10 = true; if (x.id.equals("done1")) fin = true; }
        check(fin && Xp.bonus(bs) > xb, "a built-in badge is earned and pays XP: " + got.size());
        check(Badges.newlyEarned(bs, now, tz).isEmpty(), "badges are earned once");
        Badges.Badge mine = new Badges.Badge(); mine.name = "  Twenty!  "; mine.color = "nope"; mine.metric = "bogus"; mine.at = 0; mine.icon = "";
        Badges.Badge saved = Badges.saveCustom(bs, mine);
        check(saved != null && saved.name.equals("Twenty!") && saved.icon.equals("T") && saved.color.equals("#4cc9b0") && saved.metric.equals("ach") && saved.at == 1 && saved.custom, "custom badge fields are cleaned");
        check(Badges.custom(bs).size() == 1 && Badges.saveCustom(bs, new Badges.Badge()) == null, "custom badge saved; unnamed one refused");
        mine.id = saved.id; mine.name = "Renamed"; mine.at = 5; mine.metric = "ach";
        Badges.saveCustom(bs, mine);
        check(Badges.custom(bs).size() == 1 && Badges.custom(bs).get(0).name.equals("Renamed") && Badges.custom(bs).get(0).at == 5, "editing replaces, not duplicates");
        boolean earnedCustom = false;
        for (Badges.Badge x : Badges.newlyEarned(bs, now, tz)) if (x.custom) earnedCustom = true;
        check(earnedCustom, "your own badge can be earned (20 achievements >= 5)");
        Badges.deleteCustom(bs, saved.id);
        check(Badges.custom(bs).isEmpty(), "custom badge deleted");

        // ---- badges follow the sheet's ladders; Discord extras
        {
            java.util.Set<String> ids = new java.util.HashSet<>();
            for (Badges.Badge x : Badges.all(new MemoryStore(), now, tz)) ids.add(x.id);
            boolean ladders = true;
            for (long g : Milestones.ACHIEVEMENTS) ladders &= ids.contains("ach" + g);
            for (long g : Milestones.HOURS) ladders &= ids.contains("hours" + g);
            for (long g : Milestones.MASTERED) ladders &= ids.contains("mast" + g);
            for (long g : Milestones.POINTS) ladders &= ids.contains("pts" + g);
            for (long g : Milestones.COMPLETED) ladders &= ids.contains("done" + g);
            check(ladders, "every sheet goal has a badge");
            MemoryStore ms = new MemoryStore();
            ms.setPref("badges_seen", "[\"first10\"]");
            check(Badges.newlyEarned(ms, now, tz).isEmpty() && "2".equals(ms.pref("badges_ladder", "")), "moving to the new ladders announces nothing");
            Alerts.Alert t = Alerts.sample(Alerts.COMPLETE);
            check(Discord.fill("{game} done {done}/{total} {pct}% {console}!", t).equals("Sample Game done 42/42 100% !"), "title template fills the values");
            check(Discord.fill("{nothing}", t).equals("{nothing}") && Discord.fill("{console}", t).equals(t.title), "unknown token stays; empty result falls back to the title");
            for (String[] k : Alerts.KINDS) check(Alerts.sample(k[0]).kind.equals(k[0]) && !Alerts.sample(k[0]).title.isEmpty(), "sample post: " + k[0]);
            MemoryStore fs = new MemoryStore();
            check(Alerts.failure(fs, "Steam is down", 1000L) == null, "failure warnings are off until switched on");
            fs.setPref("dc_failure", "1");
            check(Alerts.failure(fs, "Steam is down", 100000000L) != null && Alerts.failure(fs, "Steam is down", 100002000L) == null && Alerts.failure(fs, "again", 100000000L + 7L * 3600 * 1000) != null, "failure warning is limited to one per six hours");
            MemoryStore wk = new MemoryStore();
            check(Alerts.weekly(wk, now, tz) == null, "weekly summary is off until switched on");
            long today = History.epochDay(now, tz);
            wk.setPref("dc_weekly", "1");
            wk.setPref("dc_weekly_day", Alerts.weekdays()[(int) Math.floorMod(today + 4, 7L)]);
            wk.setPref("trend", "[[" + (today - 7) + ",100,2,100,10,0,50],[" + today + ",130,3,215,19,1,170]]");
            Alerts.Alert wa = Alerts.weekly(wk, now, tz);
            check(wa != null && wa.fields.get(0)[1].equals("+30") && wa.fields.get(1)[1].equals("+2") && wa.fields.get(2)[1].equals("+11.5") && wa.fields.get(3)[1].equals("+9") && wa.fields.get(4)[1].equals("+120"), "weekly summary adds up the week");
            check(Alerts.weekly(wk, now, tz) == null, "weekly summary is sent once a day");
            MemoryStore rs2 = new MemoryStore();
            check(Alerts.enabled(rs2, "dc", Alerts.RARE) == false, "rare posts are off by default");
        }

        // ---- store prices
        {
            MemoryStore ps2 = new MemoryStore();
            ps2.saveBuy(new Models.BuyItem(10, "Alpha", 1)); ps2.saveBuy(new Models.BuyItem(20, "Beta", 2)); ps2.saveBuy(new Models.BuyItem(Models.BuyItem.manualId("Manual"), "Manual", 3));
            Fake fp = new Fake();
            fp.routes.put("appids=10,20", new Http.Response(200, "{\"10\":{\"success\":true,\"data\":{\"price_overview\":{\"currency\":\"CAD\",\"initial\":2000,\"final\":2000,\"discount_percent\":0,\"final_formatted\":\"CDN$ 20.00\",\"initial_formatted\":\"\"}}},\"20\":{\"success\":true,\"data\":[]}}"));
            List<Prices.Change> c1 = Prices.refresh(fp, ps2, java.util.Arrays.asList(10, 20, Models.BuyItem.manualId("Manual")), now, tz);
            Map<Integer, Prices.Info> pr1 = Prices.load(ps2);
            check(c1.isEmpty() && pr1.get(10).cur == 2000 && pr1.get(10).known() && !pr1.get(20).known() && !pr1.containsKey(Models.BuyItem.manualId("Manual")), "first price reading is stored, quietly");
            check(fp.urls.get(0).contains("cc=ca") && fp.urls.get(0).contains("filters=price_overview"), "price request uses the store country");
            check(!pr1.get(10).atLow(), "one reading is not yet a lowest price");
            Fake f2 = new Fake();
            f2.routes.put("appids=10,20", new Http.Response(200, "{\"10\":{\"success\":true,\"data\":{\"price_overview\":{\"currency\":\"CAD\",\"initial\":2000,\"final\":1000,\"discount_percent\":50,\"final_formatted\":\"CDN$ 10.00\",\"initial_formatted\":\"CDN$ 20.00\"}}},\"20\":{\"success\":true,\"data\":[]}}"));
            List<Prices.Change> c2 = Prices.refresh(f2, ps2, java.util.Arrays.asList(10, 20), now + 1000, tz);
            check(c2.size() == 1 && c2.get(0).newSale && c2.get(0).newLow && Prices.load(ps2).get(10).atLow() && Prices.load(ps2).get(10).low == 1000, "a sale and a new low are noticed");
            List<Alerts.Alert> sl = Alerts.sales(ps2, c2);
            check(sl.isEmpty(), "sale posts are off until switched on");
            ps2.setPref("dc_sale", "1");
            sl = Alerts.sales(ps2, c2);
            check(sl.size() == 1 && sl.get(0).title.contains("Alpha") && sl.get(0).title.contains("50%"), "sale post names the game and discount");
            BuyHidden.set(ps2, 10, true);
            check(Alerts.sales(ps2, c2).isEmpty() && BuyHidden.get(ps2).contains(10), "a hidden buy-list game posts no sale");
            GridData hid = GridData.buy(ps2.buy(), Prices.load(ps2), BuyHidden.get(ps2), false), hidShown = GridData.buy(ps2.buy(), Prices.load(ps2), BuyHidden.get(ps2), true);
            check(hid.rows.size() == ps2.buy().size() - 1 && hidShown.rows.size() == 1 && hidShown.text(hidShown.rows.get(0), 1).contains("hidden"), "hidden games are left out of the list, or are the only ones shown");
            BuyHidden.set(ps2, 10, false);
            check(Alerts.sales(ps2, c2).size() == 1 && BuyHidden.get(ps2).isEmpty(), "unhiding brings sale posts back");
            Fake f3 = new Fake();
            f3.routes.put("appids=10,20", new Http.Response(200, "{\"10\":{\"success\":true,\"data\":{\"price_overview\":{\"currency\":\"CAD\",\"initial\":2000,\"final\":1500,\"discount_percent\":25,\"final_formatted\":\"CDN$ 15.00\",\"initial_formatted\":\"CDN$ 20.00\"}}},\"20\":{\"success\":true,\"data\":[]}}"));
            List<Prices.Change> c3 = Prices.refresh(f3, ps2, java.util.Arrays.asList(10, 20), now + 2000, tz);
            check(c3.isEmpty() && Prices.load(ps2).get(10).low == 1000 && !Prices.load(ps2).get(10).atLow(), "a smaller sale that is not the lowest is not announced");
            GridData gb = GridData.buy(ps2.buy(), Prices.load(ps2));
            check(gb.cols.size() == 6 && gb.text(gb.rows.get(0), 3).equals("CAD 15.00") && gb.text(gb.rows.get(0), 4).equals("25%") && gb.text(gb.rows.get(0), 5).equals("CAD 10.00"), "buy list shows price, discount and lowest seen with the currency");
            boolean limited = false;
            Fake f4 = new Fake(); f4.rateLimitAfter = 0;
            try { Prices.refresh(f4, ps2, java.util.Arrays.asList(10), now, tz); } catch (ApiException e) { limited = e.getMessage().contains("slow down"); }
            check(limited, "the store asking us to slow down is reported");
            check(!Prices.due(ps2, now + 60_000) && Prices.due(ps2, now + 7L * 3600 * 1000 + 3000000L), "prices are re-read every six hours or so");
        }

        // ---- showcase
        check(Showcase.add(st, "game:1") && Showcase.add(st, "retro:7") && !Showcase.add(st, "game:1"), "showcase adds once");
        for (int i = 0; i < 10; i++) Showcase.add(st, "game:" + (100 + i));
        check(Showcase.items(st, now, tz).size() == 2, "items that do not exist are skipped");
        Showcase.add(st, "badge:done1");
        List<Showcase.Item> items = Showcase.items(st, now, tz);
        check(items.size() == 3 && items.get(0).title.equals("Alpha") && items.get(0).subtitle.contains("100%") && items.get(1).subtitle.contains("mastered"), "showcase items resolve with details");
        Showcase.move(st, "badge:done1", -1);
        check(Showcase.items(st, now, tz).get(1).type.equals("badge"), "items can be moved");
        Showcase.remove(st, "game:1");
        check(!Showcase.has(st, "game:1"), "item removed");
        boolean cands = false; for (Showcase.Item c : Showcase.candidates(st, now, tz)) if (c.key().equals("game:1")) cands = true;
        check(cands, "finished games are offered");
        Showcase.setProfileName(st, "  Ace  ");
        check(Showcase.profileName(st).equals("Ace") && Showcase.profileName(new MemoryStore()).equals("Player"), "profile name");

        // ---- statistics
        long today = Math.floorDiv(now, DAY);
        History.record(st, today - 3, 100); History.record(st, today - 1, 110); History.record(st, today, 125);
        Stats.Result sr = Stats.compute(st, now, tz);
        check(sr.steamGames == 2 && sr.steamCollected == 20 && sr.steamTotal == 20 && sr.steamDone == 2 && sr.buckets[5] == 2, "steam stats");
        check(Math.abs(sr.hours - 25) < 1e-9 && Math.abs(sr.achPerHour - 0.8) < 1e-9, "hours and achievements per hour");
        check(sr.raGames == 2 && sr.raCollected == 15 && sr.raMastered == 1 && sr.raPoints == 120 && sr.consoles.size() == 2, "retro stats and consoles");
        check(sr.hasHistory && sr.perDay[29] == 15 && sr.perDay[28] == 10 && sr.last30 == 25 && sr.best30 == 15 && sr.activeDays30 == 2, "daily unlocks from history: " + sr.last30);
        check(sr.topHours.get(0).name.equals("Alpha") && Stats.compute(new MemoryStore(), now, tz).steamGames == 0, "top games by hours; empty store is fine");

        // ---- all the alerts together
        MemoryStore as = new MemoryStore();
        Game q = new Game(5); q.name = "Quest"; q.collected = 9; q.total = 10; q.hours = 3; q.checkedAt = 1; as.saveGame(q);
        List<Models.Event> none = new ArrayList<>();
        List<Alerts.Alert> first = Alerts.buildAll(as, none, new ArrayList<Models.Unlock>(), new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), true, 30, now, tz);
        check(first.isEmpty(), "quiet first run: " + first.size());
        q.collected = 10; as.saveGame(q);
        List<Models.Event> ev = new ArrayList<>(); ev.add(new Models.Event(Models.Event.COMPLETE, q, 0));
        List<Models.Unlock> uk = new ArrayList<>(); uk.add(new Models.Unlock("steam", 5, "Quest", 1, 10, 10, Arrays.asList("Last One")));
        List<Alerts.Alert> alerts = Alerts.buildAll(as, ev, uk, new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), true, 30, now, tz);
        java.util.Set<String> kinds = new java.util.HashSet<>(); for (Alerts.Alert x : alerts) kinds.add(x.kind);
        check(kinds.contains(Alerts.COMPLETE) && kinds.contains(Alerts.UNLOCK) && kinds.contains(Alerts.CHALLENGE) && kinds.contains(Alerts.BADGE), "finished game, unlock, challenge and badge alerts: " + kinds);
        Alerts.Alert ua = null; for (Alerts.Alert x : alerts) if (x.kind.equals(Alerts.UNLOCK)) ua = x;
        check(ua != null && ua.title.equals("\uD83C\uDFAE Last played: Quest") && ua.fields.get(ua.fields.size() - 1)[1].contains("Last One") && ua.color == 0x1B2838 && ua.body().contains("10 / 10"), "unlock post is the Last played card: " + (ua == null ? "none" : ua.title));
        Models.Unlock lu = new Models.Unlock("ra", 9, "Sonic", 3, 20, 40, Arrays.asList("A", "B")); lu.descs.add("do a"); lu.hardcore = 5; lu.lastPlayed = 1700000000L;
        Alerts.Alert la = Alerts.lastPlayed(lu);
        check(la.color == 0xE8B400 && la.footer.equals("RetroAchievements") && la.thumb && la.timestamp.equals("2023-11-14T22:13:20Z") && la.fields.get(0)[0].equals("Achievements") && la.fields.get(1)[0].equals("Hardcore") && la.fields.get(la.fields.size() - 1)[1].contains("and 1 more") && la.fields.get(la.fields.size() - 1)[1].contains("do a"), "retro last played card: " + la.timestamp + " " + la.fields.get(la.fields.size() - 1)[1]);
        Models.Unlock ru2 = new Models.Unlock("steam", 5, "Quest", 1, 10, 10, Arrays.asList("Last One")); ru2.descs.add("Beat the final boss"); ru2.pcts.put("Last One", 1.5);
        List<Models.Unlock> ul = new ArrayList<>(); ul.add(ru2);
        Alerts.Alert rareA = null; for (Alerts.Alert x : Alerts.buildAll(as, new ArrayList<Models.Event>(), ul, new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), true, 30, now, tz)) if (x.kind.equals(Alerts.RARE)) rareA = x;
        check(rareA != null && rareA.text.contains("Beat the final boss") && rareA.text.contains("1.5%"), "rare post includes the description");
        check(Alerts.enabled(as, "n", Alerts.UNLOCK) && !Alerts.enabled(as, "dc", Alerts.UNLOCK) && Alerts.enabled(as, "dc", Alerts.BADGE), "unlock posts are off for Discord by default only");
        as.setPref("n_unlock", "0");
        check(!Alerts.enabled(as, "n", Alerts.UNLOCK) && Alerts.group(Alerts.LEVEL).equals("progress") && Alerts.group(Alerts.MASTERY).equals("complete"), "switches");
        for (int i = 0; i < 30; i++) { Game x = new Game(100 + i); x.name = "X" + i; x.collected = 30; x.total = 30; as.saveGame(x); }
        boolean lvlUp = false;
        for (Alerts.Alert x : Alerts.buildAll(as, none, new ArrayList<Models.Unlock>(), new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), true, 30, now, tz)) if (x.kind.equals(Alerts.LEVEL)) lvlUp = true;
        check(lvlUp, "level-up alert when XP jumps");
    }

    static void alerts() throws Exception {
        MemoryStore st = new MemoryStore();
        // 100 achievements across games, so the 100 goal is reached once totals settle
        Game a = new Game(10); a.name = "Alpha"; a.hours = 120; a.collected = 60; a.total = 60; a.checkedAt = 1; st.saveGame(a);
        Game b = new Game(11); b.name = "Beta"; b.hours = 5; b.collected = 30; b.total = 40; b.checkedAt = 1; st.saveGame(b);
        List<Models.Event> ev = new ArrayList<>();
        ev.add(new Models.Event(Models.Event.COMPLETE, a, 0));
        ev.add(new Models.Event(Models.Event.UNLOCK, b, 3));
        List<Alerts.Alert> first = Alerts.build(st, ev, new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), true, 30);
        check(first.size() == 1 && first.get(0).kind.equals(Alerts.COMPLETE) && first.get(0).title.contains("Alpha"), "first run: the completion is announced, goals are only noted");
        check(first.get(0).image.contains("/10/header.jpg") && first.get(0).fields.size() == 2, "completion alert has a banner and facts");
        check(!st.pref("ms_state", "").isEmpty(), "goals noted in the store");
        // pass the 100-hours goal already seen, the 250 achievements goal, and completed 1 -> still 1
        b.collected = 40; st.saveGame(b);
        for (int i = 0; i < 3; i++) { Game c = new Game(20 + i); c.name = "C" + i; c.collected = 60; c.total = 60; c.hours = 1; st.saveGame(c); }
        List<Alerts.Alert> next = Alerts.build(st, new ArrayList<Models.Event>(), new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), true, 30);
        boolean ach = false, done = false;
        for (Alerts.Alert x : next) { if (x.title.contains("steam achievements")) ach = true; if (x.title.contains("games completed")) done = true; }
        check(ach && done && next.size() == 2, "passing 250 achievements and 5 completed games announces each goal once: " + next.size());
        check(Alerts.build(st, new ArrayList<Models.Event>(), new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), true, 30).isEmpty(), "goals are not announced twice");
        // not settled: nothing is announced or noted
        MemoryStore st2 = new MemoryStore(); st2.saveGame(a);
        Alerts.build(st2, new ArrayList<Models.Event>(), new ArrayList<Models.RetroGame>(), new ArrayList<Models.RetroGame>(), false, 30);
        check(st2.pref("ms_state", "").isEmpty(), "unsettled update does not touch the goals");
        // retro
        Models.RetroGame m = new Models.RetroGame(7); m.title = "Sonic"; m.console = "MD"; m.total = 20; m.collected = 20; m.hardcore = 20;
        Models.RetroGame c2 = new Models.RetroGame(8); c2.title = "Zelda"; c2.console = "NES"; c2.total = 10; c2.collected = 10; c2.hardcore = 4;
        List<Models.RetroGame> comp = new ArrayList<>(); comp.add(m); comp.add(c2);
        List<Models.RetroGame> mas = new ArrayList<>(); mas.add(m);
        List<Alerts.Alert> ra = Alerts.build(new MemoryStore(), new ArrayList<Models.Event>(), comp, mas, false, 30);
        check(ra.size() == 2 && ra.get(0).kind.equals(Alerts.MASTERY) && ra.get(1).title.contains("Zelda"), "mastered games are not also announced as completed");

        // Discord
        Fake f = new Fake();
        f.routes.put("discord.com/api/webhooks", new Http.Response(204, ""));
        String hook = "https://discord.com/api/webhooks/123456/abc-DEF_9";
        check(Discord.looksLikeWebhook(hook) && !Discord.looksLikeWebhook("https://example.com/x"), "webhook link check");
        Discord.send(f, hook, "Tracker", first.get(0));
        String body = f.sent.get(0)[2];
        check(body.contains("\"username\":\"Tracker\"") && body.contains("\"embeds\"") && body.contains("100% complete") && body.contains("\"inline\":true"), "Discord body has sender, embed and fields");
        MemoryStore look = new MemoryStore();
        look.setPref("dc_name", "Bot"); look.setPref("dl_hours", "0"); look.setPref("dl_color_complete", "#112233"); look.setPref("dl_avatar", "https://example.com/a.png"); look.setPref("dl_role", "555");
        Discord.send(f, hook, look, first.get(0));
        String lb = f.sent.get(f.sent.size() - 1)[2];
        check(lb.contains("\"username\":\"Bot\"") && !lb.contains("Hours played") && lb.contains("\"color\":" + 0x112233) && lb.contains("avatar_url") && lb.contains("<@&555>"), "Discord look: name, hidden field, colour, picture, role mention");
        look.setPref("dl_compact", "1");
        Discord.send(f, hook, look, first.get(0));
        check(!f.sent.get(f.sent.size() - 1)[2].contains("\"fields\""), "Discord look: short posts have no fields");
        check(f.sent.get(f.sent.size() - 1)[2].contains("\"image\""), "Discord look: the banner stays on a 100% post even with short posts");
        look.setPref("dl_banner", "0");
        Discord.send(f, hook, look, first.get(0));
        check(!f.sent.get(f.sent.size() - 1)[2].contains("\"image\""), "Discord look: the banner switch turns the picture off");
        try { Discord.send(f, "https://example.com/x", "", first.get(0)); check(false, "bad webhook"); } catch (ApiException e) { check(e.getMessage().contains("webhook"), "bad webhook refused"); }
        Fake gone = new Fake(); gone.routes.put("webhooks", new Http.Response(404, ""));
        try { Discord.send(gone, hook, "", first.get(0)); check(false, "gone"); } catch (ApiException e) { check(e.getMessage().contains("does not exist"), "deleted webhook explained"); }
        Fake slow = new Fake(); slow.routes.put("webhooks", new Http.Response(429, ""));
        try { Discord.send(slow, hook, "", first.get(0)); check(false, "429"); } catch (ApiException e) { check(e.rateLimited(), "rate limit passed on"); }
    }

    /** The sheet's own script link: a tiny in-memory script that answers like doPost does. */
    static void scriptLink() throws Exception {
        final Map<String, List<List<Object>>> tabs = new LinkedHashMap<>();
        List<List<Object>> steam = new ArrayList<>();
        steam.add(row("GAME LIST", "APPID", "HOURS PLAYED", "COLLECTED ACHIES", "TOTAL ACHIES", "LAST PLAYED", "BACKLOG STATUS"));
        steam.add(row("Alpha", 10L, 5.5, 3L, 10L, 45000.5, "ACTIVE"));
        steam.add(row("Beta", 20L, 0L, 4L, 8L, "", "COMPLETED"));
        tabs.put("STEAM", steam);
        final List<String> actions = new ArrayList<>();
        Http script = new Fake() {
            @Override public Response send(String m, String url, Map<String, String> h, String ct, String body) {
                Map<String, Object> b = Json.map(Json.parse(body));
                actions.add(Json.str(b.get("action"), "") + "|" + ct);
                if (!"sesame".equals(Json.str(b.get("code"), ""))) return new Response(200, "{\"ok\":false,\"error\":\"Wrong code.\"}");
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("ok", true);
                String act = Json.str(b.get("action"), "");
                if (act.equals("tabs")) {
                    List<Object> l = new ArrayList<>();
                    int id = 1;
                    for (Map.Entry<String, List<List<Object>>> e : tabs.entrySet()) {
                        Map<String, Object> t = new LinkedHashMap<>();
                        t.put("title", e.getKey()); t.put("sheetId", id++); t.put("rows", e.getValue().size() + 5);
                        l.add(t);
                    }
                    out.put("tabs", l);
                } else if (act.equals("statusColours")) {
                    Map<String, Object> col = new LinkedHashMap<>();
                    col.put("BACKLOG", "#F4CCCC"); col.put("ACTIVE", "#d9ead3"); col.put("IDLE", "nonsense");
                    out.put("colours", col);
                } else if (act.equals("read")) {
                    out.put("values", tabs.get(Json.str(b.get("tab"), "")));
                } else if (act.equals("write")) {
                    for (Object w : Json.list(b.get("writes"))) {
                        Map<String, Object> wm = Json.map(w);
                        List<List<Object>> g = tabs.get(Json.str(wm.get("tab"), ""));
                        String a1 = Json.str(wm.get("a1"), "");
                        int i = 0; while (i < a1.length() && Character.isLetter(a1.charAt(i))) i++;
                        int col = 0; for (int k = 0; k < i; k++) col = col * 26 + (a1.charAt(k) - 'A' + 1);
                        int rowNo = Integer.parseInt(a1.substring(i).split(":")[0]);
                        int r = rowNo - 1;
                        for (Object vr : Json.list(wm.get("values"))) {
                            while (g.size() <= r) g.add(new ArrayList<Object>());
                            List<Object> rowL = g.get(r++);
                            int c = col - 1;
                            for (Object v : Json.list(vr)) { while (rowL.size() <= c) rowL.add(""); rowL.set(c++, v); }
                        }
                    }
                }
                return new Response(200, Json.write(out));
            }
        };
        ScriptClient sc = new ScriptClient(script, "https://script.google.com/macros/s/X/exec", "sesame");
        Map<String, String> sheetCol = sc.statusColours();
        check(sheetCol.size() == 2 && sheetCol.get("BACKLOG").equals("#f4cccc") && sheetCol.get("ACTIVE").equals("#d9ead3"), "status colours come from the sheet, bad ones dropped");
        check(sc.tabs().size() == 1 && sc.tabs().get(0).title.equals("STEAM") && sc.tabs().get(0).rows == 8, "script link lists tabs");
        check(actions.get(0).endsWith("|text/plain;charset=utf-8"), "script link posts plain text (no preflight)");
        check(sc.read("STEAM").size() == 3, "script link reads a tab");
        try { new ScriptClient(script, "u", "nope").tabs(); check(false, "wrong code"); } catch (GoogleException e) { check(e.getMessage().contains("Wrong code"), "wrong code message passes through"); }
        Http html = new Fake() { @Override public Response send(String m, String u, Map<String, String> h, String c, String b) { return new Response(200, "<html>Sign in</html>"); } };
        try { new ScriptClient(html, "u", "c").tabs(); check(false, "sign-in page"); } catch (GoogleException e) { check(e.getMessage().contains("Anyone"), "sign-in page explains the deployment"); }

        MemoryStore st = new MemoryStore();
        SheetSync sync = new SheetSync(sc, st, "STEAM", "", 30);
        SheetSync.Result pr = sync.pull();
        check(st.game(10) != null && "ACTIVE".equals(st.game(10).status), "pull through the script link brings statuses");
        Game a = st.game(10); a.status = "COMPLETED"; st.saveGame(a);
        sync.push();
        int sc2 = steam.get(0).indexOf("BACKLOG STATUS");
        check("COMPLETED".equals(steam.get(1).get(sc2)), "push through the script link writes the status");

        // RETRO rows: game id first, then the name
        List<List<Object>> ra = new ArrayList<>();
        ra.add(row("GAME LIST", "CONSOLE", "GAME ID", "COLLECTED ACHIES", "HARDCORE ACHIES", "TOTAL ACHIES"));
        ra.add(row("Sonic", "MD", 5L, 3L, 1L, 30L));
        ra.add(row("Mario Kart", "SNES", "", 7L, 2L, 40L));
        ra.add(row("Mystery", "NES", "", 1L, 0L, 9L));
        tabs.put("RETRO", ra);
        MemoryStore st2 = new MemoryStore();
        Models.RetroGame mk = new Models.RetroGame(99); mk.title = "mario kart!"; st2.saveRetro(mk);
        SheetSync.Result rr = new SheetSync(sc, st2, "STEAM", "RETRO", 30).pull();
        check(st2.retroGame(5) != null && st2.retroGame(5).collected == 3 && rr.retroAdded == 1, "retro row with an id is added by id");
        check(st2.retroGame(99).collected == 7 && st2.retroGame(99).total == 40, "retro row without an id fills the app game with the same name");
        check(rr.notes.toString().contains("1 retro rows have no GAME ID"), "unmatched name is reported");
    }

    static void google() throws Exception {
        // base64
        java.util.Random rnd = new java.util.Random(1);
        boolean b64ok = true;
        for (int n = 0; n < 40; n++) {
            byte[] b = new byte[n]; rnd.nextBytes(b);
            String expect = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            if (!app.achievementtracker.core.Base64.encodeUrl(b).equals(expect) || !Arrays.equals(app.achievementtracker.core.Base64.decode(expect), b)) b64ok = false;
        }
        check(b64ok, "own base64 matches the standard one");

        // service account and token
        ServiceAccount sa = ServiceAccount.parse(serviceJson());
        check(sa.email.equals("tracker@proj.iam.gserviceaccount.com"), "service account email");
        String[] parts = sa.jwt(1000).split("\\.");
        check(parts.length == 3, "jwt has three parts");
        java.security.Signature v = java.security.Signature.getInstance("SHA256withRSA");
        v.initVerify(keyPair.getPublic());
        v.update((parts[0] + "." + parts[1]).getBytes("UTF-8"));
        check(v.verify(app.achievementtracker.core.Base64.decode(parts[2])), "jwt signature verifies with the public key");
        Map<String, Object> claim = Json.map(Json.parse(new String(app.achievementtracker.core.Base64.decode(parts[1]), "UTF-8")));
        check("tracker@proj.iam.gserviceaccount.com".equals(claim.get("iss")) && String.valueOf(claim.get("scope")).endsWith("/auth/spreadsheets") && Json.lng(claim.get("exp"), 0) - Json.lng(claim.get("iat"), 0) == 3600, "jwt claims");
        try { ServiceAccount.parse("{}"); check(false, "empty key file rejected"); } catch (GoogleException e) { check(true, "empty key file rejected"); }
        try { ServiceAccount.parse("nonsense"); check(false, "junk key file rejected"); } catch (GoogleException e) { check(true, "junk key file rejected"); }

        Fake fa = new Fake();
        fa.routes.put("oauth2", new Http.Response(200, "{\"access_token\":\"tok\",\"expires_in\":3600}"));
        GoogleAuth auth = new GoogleAuth(fa, sa);
        check("tok".equals(auth.token()) && "tok".equals(auth.token()) && fa.sent.size() == 1, "token fetched once and reused");
        check(fa.sent.get(0)[2].contains("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer") && fa.sent.get(0)[2].contains("assertion=" + parts[0].substring(0, 10)), "token request is a form with the jwt");
        Fake fb = new Fake();
        fb.routes.put("oauth2", new Http.Response(400, "{\"error\":\"invalid_grant\",\"error_description\":\"Invalid JWT Signature.\"}"));
        try { new GoogleAuth(fb, sa).token(); check(false, "bad key throws"); } catch (GoogleException e) { check(e.getMessage().contains("Invalid JWT"), "bad key message"); }

        check(SheetsClient.idFrom("https://docs.google.com/spreadsheets/d/1AbC_dEf-9/edit#gid=0").equals("1AbC_dEf-9") && SheetsClient.idFrom(" 1AbC ").equals("1AbC"), "sheet id from link or id");
        check(SheetsClient.colLetters(0).equals("A") && SheetsClient.colLetters(25).equals("Z") && SheetsClient.colLetters(26).equals("AA") && SheetsClient.colLetters(27).equals("AB"), "column letters");

        // errors
        for (int[] c : new int[][]{{403}, {404}}) {
            Fake fe = new Fake();
            fe.routes.put("oauth2", new Http.Response(200, "{\"access_token\":\"tok\"}"));
            fe.routes.put("sheets.googleapis", new Http.Response(c[0], "{\"error\":{\"message\":\"nope\"}}"));
            try { new SheetsClient(fe, new GoogleAuth(fe, sa), "ID").tabs(); check(false, "sheets " + c[0]); } catch (GoogleException e) { check(e.getMessage().contains("tracker@proj"), "sheets " + c[0] + " names the account to share with"); }
        }
        Fake fo = new Fake();
        fo.routes.put("oauth2", new Http.Response(200, "{\"access_token\":\"tok\"}"));
        fo.routes.put("sheets.googleapis", new Http.Response(403, "{\"error\":{\"message\":\"Google Sheets API has not been used in project 1 before or it is disabled.\"}}"));
        try { new SheetsClient(fo, new GoogleAuth(fo, sa), "ID").tabs(); check(false, "api off"); } catch (GoogleException e) { check(e.getMessage().contains("Enable"), "api switched off message"); }

        // a pretend spreadsheet
        Fake f = new Fake();
        f.routes.put("oauth2", new Http.Response(200, "{\"access_token\":\"tok\",\"expires_in\":3600}"));
        f.routes.put("sheets.properties", new Http.Response(200, "{\"sheets\":[{\"properties\":{\"sheetId\":11,\"title\":\"STEAM\",\"gridProperties\":{\"rowCount\":6}}},{\"properties\":{\"sheetId\":12,\"title\":\"RETRO\",\"gridProperties\":{\"rowCount\":50}}}]}"));
        List<List<Object>> steam = new ArrayList<>();
        steam.add(row("GAME LIST", "APPID", "HOURS PLAYED", "COLLECTED ACHIES", "TOTAL ACHIES", "LAST PLAYED", "BACKLOG STATUS", "GAMES TO BUY", "BUY APPID"));
        steam.add(row("Alpha", 10L, 5.5, 3L, 10L, 45000.5, "ACTIVE", "Wish One", 555L));
        steam.add(row("Beta (shared)", 20L, 0L, 4L, 8L, "", "COMPLETED"));
        steam.add(row("Gamma", "", 1L, 1L, 2L));
        steam.add(row("Totals", "", 6L));
        steam.add(row("", "", "", "", "", "", "", "Wish Two"));
        f.routes.put("values/%27STEAM%27", new Http.Response(200, grid(steam)));
        List<List<Object>> retroG = new ArrayList<>();
        retroG.add(row("GAME LIST", "CONSOLE", "GAME ID", "COLLECTED ACHIES", "HARDCORE ACHIES", "TOTAL ACHIES"));
        retroG.add(row("Mario", "SNES", 77L, 5L, 2L, 20L));
        retroG.add(row("No id", "NES", "", 1L, 1L, 2L));
        f.routes.put("values/%27RETRO%27", new Http.Response(200, grid(retroG)));
        f.routes.put("batchUpdate", new Http.Response(200, "{}"));

        MemoryStore st = new MemoryStore();
        Game a = new Game(10); a.name = "Alpha"; a.hours = 9; a.collected = 7; a.total = 10; a.lastPlayed = System.currentTimeMillis() / 1000; a.checkedAt = 100;
        st.saveGame(a);
        SheetSync sync = new SheetSync(new SheetsClient(f, new GoogleAuth(f, sa), "ID"), st, "steam", "retro", 30);
        SheetSync.Result pr = sync.pull();
        check(pr.gamesAdded == 1 && pr.gamesFilled == 0 && pr.statuses == 1, "pull counts: " + pr.summary("x"));
        check(st.game(10).collected == 7 && st.game(10).hours == 9, "pull keeps the app's own numbers for games it checked");
        check(st.game(10).status.isEmpty(), "pull leaves status automatic when the sheet agrees with it");
        Game b = st.game(20);
        check(b != null && b.name.equals("Beta (shared)") && b.total == 8 && b.collected == 4 && "COMPLETED".equals(b.status), "pull adds a sheet-only game with its numbers and status");
        check(st.game(0) == null && st.games().size() == 2, "rows without an app id are skipped, totals row stops the table");
        check(st.buy().size() == 2 && st.buy().get(0).appid == 555 && st.buy().get(0).name.equals("Wish One") && st.buy().get(1).appid < 0, "pull brings in the buy list, below the totals row too");
        check(st.retroGame(77) != null && st.retroGame(77).total == 20 && st.retroGame(77).hardcore == 2 && st.retroGame(77).console.equals("SNES") && st.retroGames().size() == 1, "pull brings in retro games with a game id");
        check(sync.pull().gamesAdded == 0 && st.buy().size() == 2, "pulling twice adds nothing twice");
        check(f.sent.get(f.sent.size() - 1)[3].equals("Bearer tok"), "requests carry the access token");

        // numbers from the sheet fill games the app has never checked
        MemoryStore st2 = new MemoryStore();
        Game c = new Game(10); c.name = "Alpha"; st2.saveGame(c);
        new SheetSync(new SheetsClient(f, new GoogleAuth(f, sa), "ID"), st2, "STEAM", "", 30).pull();
        check(st2.game(10).total == 10 && st2.game(10).collected == 3 && st2.game(10).hours == 5.5 && st2.game(10).lastPlayed == Math.round((45000.5 - 25569) * 86400), "pull fills an unchecked game, date serial converted");

        // push
        f.sent.clear();
        a.status = "IDLE";
        st.saveGame(a);
        st.saveBuy(new BuyItem(900, "Zed", 9));
        SheetSync.Result pu = sync.push();
        check(pu.statuses == 1 && pu.buyAdded == 1, "push counts: " + pu.statuses + "/" + pu.buyAdded);
        List<String[]> posts = new ArrayList<>();
        for (String[] s : f.sent) if (s[1].contains("batchUpdate")) posts.add(s);
        check(posts.size() == 2, "push grows the tab, then writes (" + posts.size() + " calls)");
        String grow = posts.get(0)[2], wrote = posts.get(1)[2];
        check(grow.contains("appendDimension") && grow.contains("\"length\":1"), "tab grown by the rows it needs: " + grow);
        check(wrote.contains("'STEAM'!G2") && wrote.contains("\"IDLE\"") && wrote.contains("'STEAM'!H7:H7") && wrote.contains("Zed") && wrote.contains("'STEAM'!I7:I7") && wrote.contains("900"), "push writes the status cell and appends to the buy column: " + wrote);
        check(!wrote.contains("Wish One"), "buy games already on the sheet are not written again");
        check(wrote.contains("\"valueInputOption\":\"RAW\""), "values written as plain text");

        // nothing to push
        f.sent.clear();
        MemoryStore st3 = new MemoryStore();
        SheetSync.Result none = new SheetSync(new SheetsClient(f, new GoogleAuth(f, sa), "ID"), st3, "STEAM", "", 30).push();
        boolean wrote3 = false; for (String[] s : f.sent) if (s[1].contains("batchUpdate")) wrote3 = true;
        check(none.statuses == 0 && none.buyAdded == 0 && !wrote3, "nothing to push means no write call");
        try { new SheetSync(new SheetsClient(f, new GoogleAuth(f, sa), "ID"), st3, "Missing", "", 30).pull(); check(false, "unknown tab"); } catch (GoogleException e) { check(e.getMessage().contains("STEAM, RETRO"), "unknown tab lists the tabs found"); }
    }
}
