package app.achievementtracker.core;

import app.achievementtracker.core.Models.Ach;
import app.achievementtracker.core.Models.AchData;
import app.achievementtracker.core.Models.Owned;
import app.achievementtracker.core.Models.WishItem;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The official Steam Web API, nothing else. */
public final class SteamClient {
    private static final String API = "https://api.steampowered.com/";
    private final Http http;
    private final String key;
    private final String steamId;

    public SteamClient(Http http, String key, String steamId) {
        this.http = http;
        this.key = key == null ? "" : key.trim();
        this.steamId = steamId == null ? "" : steamId.trim();
    }

    /** The connection, for pages that are not part of the Web API. */
    public Http http() { return http; }

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8"); } catch (UnsupportedEncodingException e) { return s; }
    }

    private Object get(String url, String what) throws SteamException {
        Http.Response r;
        try { r = http.get(url); } catch (IOException e) { throw new SteamException("Could not reach Steam (" + what + "): " + e.getMessage(), 0); }
        if (r.code == 429) throw new SteamException("Steam says too many requests. Try again in a few minutes.", 429);
        if (r.code == 401 || r.code == 403) throw new SteamException("Steam refused the request (" + what + "). Check your API key, and that your Steam profile's Game details are public.", r.code);
        if (r.code >= 500) throw new SteamException("Steam had a problem (" + what + ", code " + r.code + "). Try again later.", r.code);
        try { return Json.parse(r.body); } catch (IllegalArgumentException e) {
            if (r.code >= 400) throw new SteamException("Steam returned an error (" + what + ", code " + r.code + ").", r.code);
            throw new SteamException("Steam sent something unreadable (" + what + ").", r.code);
        }
    }

    public static boolean isSteamId(String s) { return s != null && s.matches("\\d{17}"); }

    /** Turns a profile name (vanity URL) into the 17-digit Steam ID. A 17-digit ID is returned as is. */
    private String resolved;        // a profile name is looked up once per client, not for every game

    public String resolveId() throws SteamException {
        if (isSteamId(steamId)) return steamId;
        if (resolved != null) return resolved;
        Object o = get(API + "ISteamUser/ResolveVanityURL/v1/?key=" + enc(key) + "&vanityurl=" + enc(steamId), "profile name");
        if (Json.lng(Json.path(o, "response", "success"), 0) != 1) throw new SteamException("Steam could not find a profile called \"" + steamId + "\". Use the 17-digit Steam ID or your exact profile name.", 0);
        resolved = Json.str(Json.path(o, "response", "steamid"), "");
        return resolved;
    }

    /** Your public Steam profile: display name, picture, profile link, level and when the account was made. */
    public static final class Profile {
        public String name = "", avatar = "", url = "";
        public int level = -1;
        public long since;         // unix seconds, 0 = hidden
    }

    /** The game you are playing right now according to Steam, as {appid, name}; null when none (or your game details are private). */
    public Object[] currentGame() throws SteamException {
        String id = resolveId();
        Object o = get(API + "ISteamUser/GetPlayerSummaries/v2/?key=" + enc(key) + "&steamids=" + enc(id), "what you are playing");
        List<Object> players = Json.list(Json.path(o, "response", "players"));
        if (players.isEmpty()) return null;
        Map<String, Object> m = Json.map(players.get(0));
        long app = Json.lng(m.get("gameid"), 0);
        return app > 0 ? new Object[]{(int) app, Json.str(m.get("gameextrainfo"), "")} : null;
    }

    public Profile profile(String id) throws SteamException {
        Object o = get(API + "ISteamUser/GetPlayerSummaries/v2/?key=" + enc(key) + "&steamids=" + enc(id), "your profile");
        List<Object> players = Json.list(Json.path(o, "response", "players"));
        if (players.isEmpty()) throw new SteamException("Steam returned no profile for that ID.", 0);
        Map<String, Object> m = Json.map(players.get(0));
        Profile p = new Profile();
        p.name = Json.str(m.get("personaname"), "");
        p.avatar = Json.str(m.get("avatarfull"), "");
        p.url = Json.str(m.get("profileurl"), "");
        p.since = Json.lng(m.get("timecreated"), 0);
        try {
            Object l = get(API + "IPlayerService/GetSteamLevel/v1/?key=" + enc(key) + "&steamid=" + enc(id), "your Steam level");
            p.level = (int) Json.lng(Json.path(l, "response", "player_level"), -1);
        } catch (SteamException e) { /* the level is optional */ }
        return p;
    }

    /** Saves your Steam name and picture so the profile can show them. */
    public static void saveProfile(Store store, Profile p) {
        store.setPref("steam_name", p.name);
        store.setPref("steam_avatar", p.avatar);
        store.setPref("steam_url", p.url);
        store.setPref("steam_level", p.level >= 0 ? String.valueOf(p.level) : "");
        store.setPref("steam_since", p.since > 0 ? String.valueOf(p.since) : "");
    }

    public List<Owned> ownedGames(String id) throws SteamException {
        Object o = get(API + "IPlayerService/GetOwnedGames/v1/?key=" + enc(key) + "&steamid=" + enc(id) + "&include_appinfo=1&include_played_free_games=1&include_free_sub=1&skip_unvetted_apps=false", "your games");   // Steam leaves out unvetted apps unless told not to
        Object games = Json.path(o, "response", "games");
        if (!(games instanceof List)) throw new SteamException("Steam returned no games. Set your Steam profile's Game details to Public, and check the key and Steam ID.", 0);
        List<Owned> out = new ArrayList<>();
        for (Object x : Json.list(games)) {
            Map<String, Object> m = Json.map(x);
            Owned g = new Owned();
            g.appid = (int) Json.lng(m.get("appid"), 0);
            if (g.appid <= 0) continue;
            g.name = Json.str(m.get("name"), "App " + g.appid);
            g.minutes = (int) Json.lng(m.get("playtime_forever"), 0);
            g.lastPlayed = Json.lng(m.get("rtime_last_played"), 0);
            out.add(g);
        }
        return out;
    }

    /** Your achievements in one game, or null when the game has none. */
    public AchData achievements(String id, int appid) throws SteamException {
        Object o = get(API + "ISteamUserStats/GetPlayerAchievements/v1/?key=" + enc(key) + "&steamid=" + enc(id) + "&appid=" + appid + "&l=english", "achievements for " + appid);
        Map<String, Object> ps = Json.map(Json.path(o, "playerstats"));
        List<Object> list = Json.list(ps.get("achievements"));
        if (list.isEmpty()) return null;
        AchData d = new AchData();
        for (Object x : list) {
            Map<String, Object> m = Json.map(x);
            Ach a = new Ach();
            a.api = Json.str(m.get("apiname"), "");
            a.name = Json.str(m.get("name"), a.api);
            a.desc = Json.str(m.get("description"), "");
            a.achieved = Json.lng(m.get("achieved"), 0) == 1;
            a.unlockTime = Json.lng(m.get("unlocktime"), 0);
            d.list.add(a);
        }
        return d;
    }

    /**
     * Asked when Steam answers 500 for a game's achievements (it does that for many games that simply have none).
     * TRUE = the game has achievements, FALSE = it has none, null = could not tell. First the public percentages list, then the store page's categories.
     */
    public Boolean hasAchievements(int appid) {
        try {
            Object o = get(API + "ISteamUserStats/GetGlobalAchievementPercentagesForApp/v2/?gameid=" + appid, "player percentages for " + appid);
            return !Json.list(Json.path(o, "achievementpercentages", "achievements")).isEmpty();
        } catch (SteamException e) { /* try the store page */ }
        try {
            Http.Response r = http.get("https://store.steampowered.com/api/appdetails?appids=" + appid + "&filters=categories");
            if (r.code != 200) return null;
            Object o = Json.parse(r.body);
            Object data = Json.path(o, String.valueOf(appid), "data");
            if (data == null || Json.map(data).isEmpty()) return null;
            for (Object c : Json.list(Json.map(data).get("categories"))) if (Json.lng(Json.map(c).get("id"), 0) == 22) return true;
            return false;
        } catch (Exception e) { return null; }
    }

    /** The share of all players who have each achievement, by internal name. */
    public Map<String, Double> globalPercentages(int appid) throws SteamException {
        Object o = get(API + "ISteamUserStats/GetGlobalAchievementPercentagesForApp/v2/?gameid=" + appid, "player percentages for " + appid);
        Map<String, Double> out = new HashMap<>();
        for (Object x : Json.list(Json.path(o, "achievementpercentages", "achievements"))) {
            Map<String, Object> m = Json.map(x);
            out.put(Json.str(m.get("name"), ""), Json.dbl(m.get("percent"), -1));
        }
        return out;
    }

    /** One achievement as the game describes it: its shown name and details, whether it is hidden, and its picture. */
    public static final class SchemaAch {
        public String api = "", name = "", desc = "", icon = "";
        public boolean hidden;
    }

    /** Every achievement of a game in the game's own order, with the hidden flag and the description when Steam gives one. */
    public List<SchemaAch> schema(int appid) throws SteamException {
        Object o = get(API + "ISteamUserStats/GetSchemaForGame/v2/?key=" + enc(key) + "&appid=" + appid + "&l=english", "achievement details for " + appid);
        List<SchemaAch> out = new ArrayList<>();
        for (Object x : Json.list(Json.path(o, "game", "availableGameStats", "achievements"))) {
            Map<String, Object> m = Json.map(x);
            SchemaAch a = new SchemaAch();
            a.api = Json.str(m.get("name"), "");
            a.name = Json.str(m.get("displayName"), a.api);
            a.desc = Json.str(m.get("description"), "");
            a.icon = iconUrl(appid, Json.str(m.get("icon"), ""));
            a.hidden = Json.lng(m.get("hidden"), 0) == 1;
            out.add(a);
        }
        return out;
    }

    /** The picture of each achievement of a game, as a web address, by internal name and by shown name. Empty when Steam does not say. */
    public Map<String, String> achievementIcons(int appid) throws SteamException {
        Object o = get(API + "ISteamUserStats/GetSchemaForGame/v2/?key=" + enc(key) + "&appid=" + appid + "&l=english", "achievement pictures for " + appid);
        Map<String, String> out = new HashMap<>();
        for (Object x : Json.list(Json.path(o, "game", "availableGameStats", "achievements"))) {
            Map<String, Object> m = Json.map(x);
            String icon = iconUrl(appid, Json.str(m.get("icon"), ""));
            if (icon.isEmpty()) continue;
            String api = Json.str(m.get("name"), ""), shown = Json.str(m.get("displayName"), "");
            if (!api.isEmpty()) out.put(api, icon);
            if (!shown.isEmpty()) out.put(shown, icon);
        }
        return out;
    }

    /** Steam gives the picture as a bare file name or as an address; this is the https address of it on Steam's image servers (the file's own ending is kept, ".jpg" when it has none). */
    static String iconUrl(int appid, String icon) {
        if (icon == null || icon.trim().isEmpty()) return "";
        String file = icon.trim().substring(icon.trim().lastIndexOf('/') + 1);
        if (file.isEmpty()) return "";
        if (file.indexOf('.') < 0) file += ".jpg";
        return "https://cdn.fastly.steamstatic.com/steamcommunity/public/images/apps/" + appid + "/" + file;
    }

    private static String tag(String block, String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<" + name + ">\\s*(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?\\s*</" + name + ">", java.util.regex.Pattern.DOTALL).matcher(block);
        return m.find() ? m.group(1).trim() : "";
    }

    /**
     * A second place to read achievement pictures: your public stats page. Some games leave their pictures out of the schema but have them here.
     * Keyed by internal name and by shown name; the picture is the earned (coloured) one. Empty when the page cannot be read.
     */
    /** The game's public achievements page (no profile needed): the last place to look for pictures the other two lists leave out. */
    public Map<String, String> globalIcons(int appid) {
        Map<String, String> out = new HashMap<>();
        try {
            Http.Response r = http.get("https://steamcommunity.com/stats/" + appid + "/achievements?l=english");
            if (r.code != 200 || r.body == null) return out;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<img[^>]+src=\"([^\"]+)\"[^>]*>.*?<h3>(.*?)</h3>", java.util.regex.Pattern.DOTALL).matcher(r.body);
            while (m.find()) {
                String icon = iconUrl(appid, m.group(1).replace("&amp;", "&"));
                String name = m.group(2).replaceAll("<[^>]*>", "").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'").trim();
                if (!icon.isEmpty() && !name.isEmpty() && m.group(1).contains("/apps/" + appid + "/")) out.put(name, icon);
            }
        } catch (IOException | RuntimeException e) { /* a bonus too */ }
        return out;
    }

    /** The description of each achievement from the game's public achievements page, by shown name. Empty when the page cannot be read. */
    public Map<String, String> globalDescriptions(int appid) {
        Map<String, String> out = new HashMap<>();
        try {
            Http.Response r = http.get("https://steamcommunity.com/stats/" + appid + "/achievements?l=english");
            if (r.code != 200 || r.body == null) return out;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<h3>(.*?)</h3>\\s*<h5>(.*?)</h5>", java.util.regex.Pattern.DOTALL).matcher(r.body);
            while (m.find()) {
                String name = clean(m.group(1)), desc = clean(m.group(2));
                if (!name.isEmpty() && !desc.isEmpty()) out.put(name, desc);
            }
        } catch (IOException | RuntimeException e) { /* a bonus */ }
        return out;
    }

    private static String clean(String t) {
        return t.replaceAll("<[^>]*>", "").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">").trim();
    }

    public Map<String, String> communityIcons(String sid, int appid) {
        Map<String, String> out = new HashMap<>();
        try {
            Http.Response r = http.get("https://steamcommunity.com/profiles/" + enc(sid) + "/stats/" + appid + "/?xml=1&l=english");
            if (r.code != 200 || r.body == null) return out;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<achievement[ >].*?</achievement>", java.util.regex.Pattern.DOTALL).matcher(r.body);
            while (m.find()) {
                String block = m.group();
                String icon = iconUrl(appid, tag(block, "iconClosed"));
                if (icon.isEmpty()) continue;
                String api = tag(block, "apiname"), shown = tag(block, "name");
                if (!api.isEmpty()) out.put(api, icon);
                if (!shown.isEmpty()) out.put(shown, icon);
            }
        } catch (IOException | RuntimeException e) { /* the page is a bonus; no pictures is fine */ }
        return out;
    }

    /** Your wishlist, in your priority order. */
    public List<WishItem> wishlist(String id) throws SteamException {
        Object o = get(API + "IWishlistService/GetWishlist/v1/?steamid=" + enc(id), "your wishlist");
        List<WishItem> out = new ArrayList<>();
        for (Object x : Json.list(Json.path(o, "response", "items"))) {
            Map<String, Object> m = Json.map(x);
            WishItem w = new WishItem();
            w.appid = (int) Json.lng(m.get("appid"), 0);
            if (w.appid <= 0) continue;
            w.priority = (int) Json.lng(m.get("priority"), 0);
            w.added = Json.lng(m.get("date_added"), 0);
            out.add(w);
        }
        Collections.sort(out, new Comparator<WishItem>() {
            @Override public int compare(WishItem a, WishItem b) {
                long pa = a.priority > 0 ? a.priority : 1000000000L, pb = b.priority > 0 ? b.priority : 1000000000L;
                if (pa != pb) return pa < pb ? -1 : 1;
                return a.added == b.added ? 0 : (a.added > b.added ? -1 : 1);
            }
        });
        return out;
    }

    /** Store names for app ids, 40 per request so the web address stays short. */
    public Map<Integer, String> storeNames(List<Integer> ids) throws SteamException {
        Map<Integer, String> out = new HashMap<>();
        for (int i = 0; i < ids.size(); i += 40) {
            List<Object> want = new ArrayList<>();
            for (int k = i; k < Math.min(ids.size(), i + 40); k++) { Map<String, Object> m = new LinkedHashMap<>(); m.put("appid", ids.get(k)); want.add(m); }
            Map<String, Object> input = new LinkedHashMap<>();
            input.put("ids", want);
            Map<String, Object> ctx = new LinkedHashMap<>();
            ctx.put("language", "english"); ctx.put("country_code", "US");
            input.put("context", ctx);
            input.put("data_request", new LinkedHashMap<String, Object>());
            Object o = get(API + "IStoreBrowseService/GetItems/v1/?key=" + enc(key) + "&input_json=" + enc(Json.write(input)), "game names");
            for (Object x : Json.list(Json.path(o, "response", "store_items"))) {
                Map<String, Object> m = Json.map(x);
                int id = (int) Json.lng(m.get("appid") != null ? m.get("appid") : m.get("id"), 0);
                String name = Json.str(m.get("name"), "");
                if (id > 0 && !name.isEmpty()) out.put(id, name);
            }
        }
        return out;
    }

    /** The store's own banner address, for newer games whose banner is not at the usual place. Null if none. */
    public String headerImage(int appid) throws SteamException {
        Object o = get("https://store.steampowered.com/api/appdetails?appids=" + appid + "&filters=basic", "banner for " + appid);
        String url = Json.str(Json.path(o, String.valueOf(appid), "data", "header_image"), "");
        return url.isEmpty() ? null : url;
    }

    public static String bannerUrl(int appid) { return "https://cdn.akamai.steamstatic.com/steam/apps/" + appid + "/header.jpg"; }

    /** Banner pictures to try in order: some games have no standard header image at the usual address. */
    public static String[] bannerUrls(int appid) {
        String a = "https://cdn.akamai.steamstatic.com/steam/apps/" + appid + "/";
        return new String[]{a + "header.jpg", a + "capsule_616x353.jpg", a + "library_hero.jpg", a + "capsule_467x181.jpg", a + "capsule_231x87.jpg",
            "https://cdn.cloudflare.steamstatic.com/steam/apps/" + appid + "/header.jpg"};
    }

    public static String storeUrl(int appid) { return "https://store.steampowered.com/app/" + appid + "/"; }
}
