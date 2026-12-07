package app.achievementtracker.core;

import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** The official RetroAchievements Web API. */
public final class RaClient {
    private static final String API = "https://retroachievements.org/API/";
    public static final String MEDIA = "https://media.retroachievements.org";

    private final Http http;
    private final String user;
    private final String key;
    /** How many games to ask for per request (the service allows up to 500). */
    public int pageSize = 500;
    /** Pause before a retry after the site was briefly down (tests set it to 0). */
    public long retryMs = 2500;

    public RaClient(Http http, String user, String key) {
        this.http = http;
        this.user = user == null ? "" : user.trim();
        this.key = key == null ? "" : key.trim();
    }

    private Object get(String url, String what) throws RaException {
        Http.Response r = null;
        for (int attempt = 0; attempt < 3; attempt++) {          // the site (or the service in front of it) is sometimes briefly down: 502 to 504 and 520 to 527 get two more tries
            try { r = http.get(url); } catch (IOException e) { throw new RaException("Could not reach RetroAchievements (" + what + "): " + e.getMessage(), 0); }
            boolean down = r.code == 502 || r.code == 503 || r.code == 504 || (r.code >= 520 && r.code <= 527);
            if (!down || attempt == 2) break;
            try { Thread.sleep(retryMs * (attempt + 1)); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
        }
        if (r.code == 429) throw new RaException("RetroAchievements says too many requests. Try again in a few minutes.", 429);
        if (r.code == 401 || r.code == 403) throw new RaException("RetroAchievements refused the request. Check your username and Web API key.", r.code);
        if (r.code == 404) throw new RaException("RetroAchievements could not find that (" + what + ").", 404);
        if (r.code >= 520 && r.code <= 527) throw new RaException("RetroAchievements' website is down right now (" + what + ", code " + r.code + "). This is on their side, not yours: try again in a little while.", r.code);
        if (r.code >= 500) throw new RaException("RetroAchievements had a problem (" + what + ", code " + r.code + "). Try again later.", r.code);
        try { return Json.parse(r.body); } catch (IllegalArgumentException e) {
            throw new RaException("RetroAchievements sent something unreadable (" + what + ").", r.code);
        }
    }

    public static String mediaUrl(String path) {
        if (path == null || path.isEmpty()) return "";
        return path.startsWith("http") ? path : MEDIA + (path.startsWith("/") ? "" : "/") + path;
    }

    /** Every game you have progress in, with your counts. Points and missing lists need game(). */
    public List<RetroGame> completion() throws RaException {
        List<RetroGame> out = new ArrayList<>();
        int offset = 0;
        while (true) {
            Object o = get(API + "API_GetUserCompletionProgress.php?u=" + SteamClient.enc(user) + "&y=" + SteamClient.enc(key) + "&c=" + pageSize + "&o=" + offset, "your games");
            Map<String, Object> m = Json.map(o);
            List<Object> results = Json.list(m.get("Results"));
            if (!(m.get("Results") instanceof List)) throw new RaException("RetroAchievements returned no game list. Check your username and Web API key.", 0);
            for (Object x : results) {
                Map<String, Object> r = Json.map(x);
                RetroGame g = new RetroGame((int) Json.lng(r.get("GameID"), 0));
                if (g.id <= 0) continue;
                g.title = Json.str(r.get("Title"), "Game " + g.id);
                g.console = Json.str(r.get("ConsoleName"), "");
                g.icon = Json.str(r.get("ImageIcon"), "");
                g.total = (int) Json.lng(r.get("MaxPossible"), 0);
                g.collected = (int) Json.lng(r.get("NumAwarded"), 0);
                g.hardcore = (int) Json.lng(r.get("NumAwardedHardcore"), 0);
                g.lastAward = Dates.parse(Json.str(r.get("MostRecentAwardedDate"), ""));
                out.add(g);
            }
            offset += results.size();
            long total = Json.lng(m.get("Total"), 0);
            if (results.isEmpty() || offset >= total) break;
        }
        return out;
    }

    /** Your Want to Play list as games with no progress yet. Total is the number of achievements the game has. */
    public List<RetroGame> wantToPlay() throws RaException {
        List<RetroGame> out = new ArrayList<>();
        int offset = 0;
        while (true) {
            Object o = get(API + "API_GetUserWantToPlayList.php?u=" + SteamClient.enc(user) + "&y=" + SteamClient.enc(key) + "&c=" + pageSize + "&o=" + offset, "your Want to Play list");
            Map<String, Object> m = Json.map(o);
            if (!(m.get("Results") instanceof List)) throw new RaException("RetroAchievements returned no list. Check your username and Web API key.", 0);
            List<Object> results = Json.list(m.get("Results"));
            for (Object x : results) {
                Map<String, Object> r = Json.map(x);
                RetroGame g = new RetroGame((int) Json.lng(r.get("ID"), 0));
                if (g.id <= 0) continue;
                g.title = Json.str(r.get("Title"), "Game " + g.id);
                g.console = Json.str(r.get("ConsoleName"), "");
                g.icon = Json.str(r.get("ImageIcon"), "");
                g.total = (int) Json.lng(r.get("AchievementsPublished"), 0);
                g.ptsTotal = (int) Json.lng(r.get("PointsTotal"), -1);
                out.add(g);
            }
            offset += results.size();
            if (results.isEmpty() || offset >= Json.lng(m.get("Total"), 0)) break;
        }
        return out;
    }

    /** A cheap check that the username and key work: asks for one game and returns how many you have. */
    public int ping() throws RaException {
        Object o = get(API + "API_GetUserCompletionProgress.php?u=" + SteamClient.enc(user) + "&y=" + SteamClient.enc(key) + "&c=1&o=0", "your games");
        Map<String, Object> m = Json.map(o);
        if (!(m.get("Results") instanceof List)) throw new RaException("RetroAchievements returned no game list. Check your username and Web API key.", 0);
        return (int) Json.lng(m.get("Total"), 0);
    }

    public static final class Detail {
        public String banner = "", icon = "";
        public int total, earned, earnedHc;
        public int pts, ptsTotal, ptsHc;
        public int trueTotal, trueEarned;                           // RetroPoints: what the game offers, and what you earned in hardcore
        public final List<Missing> missing = new ArrayList<>();
        public final List<Rarity.Own> earnedRare = new ArrayList<>();      // earned achievements with how many players have them
        public final List<long[]> earnedAt = new ArrayList<>();      // {unix seconds, points} for each achievement you have
    }

    /** One game in detail: points, picture paths and the achievements you still need, easiest first. */
    public Detail game(int id) throws RaException {
        Object o = get(API + "API_GetGameInfoAndUserProgress.php?u=" + SteamClient.enc(user) + "&y=" + SteamClient.enc(key) + "&g=" + id, "game " + id);
        Map<String, Object> m = Json.map(o);
        if (m.get("Title") == null) throw new RaException("RetroAchievements has no game " + id + ".", 404);
        Detail d = new Detail();
        d.banner = Json.str(m.get("ImageIngame"), "");
        d.icon = Json.str(m.get("ImageIcon"), "");
        long players = Json.lng(m.get("NumDistinctPlayers"), 0);
        if (players <= 0) players = Json.lng(m.get("NumDistinctPlayersCasual"), 0);
        for (Object x : Json.map(m.get("Achievements")).values()) {
            Map<String, Object> a = Json.map(x);
            int pts = (int) Json.lng(a.get("Points"), 0);
            d.total++;
            d.ptsTotal += pts;
            int tr = (int) Json.lng(a.get("TrueRatio"), 0);
            d.trueTotal += tr;
            boolean got = !Json.str(a.get("DateEarned"), "").isEmpty();
            boolean hc = !Json.str(a.get("DateEarnedHardcore"), "").isEmpty();
            if (got) {
                d.earned++; d.pts += pts;
                long t = Dates.parse(Json.str(a.get("DateEarned"), ""));
                if (t > 0) d.earnedAt.add(new long[]{t, pts});
                if (players > 0) d.earnedRare.add(new Rarity.Own(-id, Json.str(a.get("Title"), "Achievement"), Json.str(a.get("Description"), ""), 100.0 * Json.dbl(a.get("NumAwarded"), 0) / players, t));
            }
            if (hc) { d.earnedHc++; d.ptsHc += pts; d.trueEarned += tr; }
            if (!got) {
                double pct = players > 0 ? 100.0 * Json.dbl(a.get("NumAwarded"), 0) / players : -1;
                d.missing.add(new Missing(Json.str(a.get("Title"), "Achievement"), Json.str(a.get("Description"), ""), pct, pts));
            }
        }
        Collections.sort(d.missing, new Comparator<Missing>() {
            @Override public int compare(Missing a, Missing b) { return Double.compare(b.pct, a.pct); }
        });
        return d;
    }

    /** The three point totals of your account, as RetroAchievements counts them. -1 when it did not say. */
    public static final class Summary { public long hardcore = -1, softcore = -1, retro = -1; }

    public Summary summary() throws RaException {
        Map<String, Object> m = Json.map(get(API + "API_GetUserSummary.php?u=" + SteamClient.enc(user) + "&y=" + SteamClient.enc(key) + "&g=0&a=0", "your points"));
        Summary s = new Summary();
        if (m.get("TotalPoints") != null) s.hardcore = Json.lng(m.get("TotalPoints"), -1);
        if (m.get("TotalSoftcorePoints") != null) s.softcore = Json.lng(m.get("TotalSoftcorePoints"), -1);
        if (m.get("TotalTruePoints") != null) s.retro = Json.lng(m.get("TotalTruePoints"), -1);
        return s;
    }

    /** A game's pictures without your progress (a light request): {in-game screenshot, icon}; empty strings when there are none. */
    public String[] images(int id) throws RaException {
        Map<String, Object> m = Json.map(get(API + "API_GetGame.php?z=" + SteamClient.enc(user) + "&y=" + SteamClient.enc(key) + "&i=" + id, "game " + id));
        return new String[]{Json.str(m.get("ImageIngame"), ""), Json.str(m.get("ImageIcon"), "")};
    }
}
