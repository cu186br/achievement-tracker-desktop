package app.achievementtracker.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What the Steam Store page says about a game: description, screenshots, genres, release date, price. Read once and kept for a few days. */
public final class StoreInfo {
    public int appid;
    public String name = "", desc = "", header = "", release = "", website = "", platforms = "", price = "", priceWas = "", ageText = "";
    public boolean comingSoon, free;
    /** Whether the game has Steam trading cards (the store's "Steam Trading Cards" category); only meaningful when cardsKnown. */
    public boolean cards, cardsKnown;
    public int discount, metascore = -1;
    public long fetchedMs;
    /** The store country the details were read for (prices and names differ per country). */
    public String country = "";
    public final List<String> developers = new ArrayList<>(), publishers = new ArrayList<>(), genres = new ArrayList<>(), categories = new ArrayList<>();
    public final List<String[]> shots = new ArrayList<>();        // {thumbnail, full size}

    private static final long KEEP_MS = 3L * 86400000L;

    /** Removes tags and decodes the few entities Steam uses. */
    static String plain(String html) {
        if (html == null) return "";
        String t = html.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("<[^>]*>", "");
        return t.replace("&quot;", "\"").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&#39;", "'").replace("&nbsp;", " ").replace("&reg;", "(R)").replace("&trade;", "(TM)").trim();
    }

    private static List<String> strings(Object list) {
        List<String> out = new ArrayList<>();
        for (Object o : Json.list(list)) { String t = plain(Json.str(o, "")); if (!t.isEmpty()) out.add(t); }
        return out;
    }

    private static List<String> descriptions(Object list) {
        List<String> out = new ArrayList<>();
        for (Object o : Json.list(list)) { String t = plain(Json.str(Json.map(o).get("description"), "")); if (!t.isEmpty()) out.add(t); }
        return out;
    }

    /** From the "data" part of the store's answer. */
    static StoreInfo fromData(int appid, Map<String, Object> d, long nowMs) {
        StoreInfo i = new StoreInfo();
        i.appid = appid;
        i.fetchedMs = nowMs;
        i.name = plain(Json.str(d.get("name"), ""));
        i.desc = plain(Json.str(d.get("short_description"), ""));
        i.header = Json.str(d.get("header_image"), "");
        i.website = Json.str(d.get("website"), "");
        i.free = Json.bool(d.get("is_free"), false);
        i.developers.addAll(strings(d.get("developers")));
        i.publishers.addAll(strings(d.get("publishers")));
        i.genres.addAll(descriptions(d.get("genres")));
        List<Object> rawCats = Json.list(d.get("categories"));
        i.cardsKnown = !rawCats.isEmpty();
        for (Object o : rawCats) if (Json.lng(Json.map(o).get("id"), 0) == 29) i.cards = true;
        List<String> cats = descriptions(d.get("categories"));
        for (int k = 0; k < cats.size() && k < 8; k++) i.categories.add(cats.get(k));
        Map<String, Object> rd = Json.map(d.get("release_date"));
        i.release = Json.str(rd.get("date"), "");
        i.comingSoon = Json.bool(rd.get("coming_soon"), false);
        Map<String, Object> pl = Json.map(d.get("platforms"));
        StringBuilder p = new StringBuilder();
        if (Json.bool(pl.get("windows"), false)) p.append("Windows");
        if (Json.bool(pl.get("mac"), false)) p.append(p.length() > 0 ? ", " : "").append("macOS");
        if (Json.bool(pl.get("linux"), false)) p.append(p.length() > 0 ? ", " : "").append("Linux");
        i.platforms = p.toString();
        Map<String, Object> mc = Json.map(d.get("metacritic"));
        i.metascore = mc.isEmpty() ? -1 : (int) Json.lng(mc.get("score"), -1);
        Map<String, Object> po = Json.map(d.get("price_overview"));
        if (!po.isEmpty()) {
            i.price = Json.str(po.get("final_formatted"), "");
            i.discount = (int) Json.lng(po.get("discount_percent"), 0);
            i.priceWas = i.discount > 0 ? Json.str(po.get("initial_formatted"), "") : "";
        }
        for (Object o : Json.list(d.get("screenshots"))) {
            Map<String, Object> m = Json.map(o);
            String full = Json.str(m.get("path_full"), ""), th = Json.str(m.get("path_thumbnail"), "");
            if (!full.isEmpty()) i.shots.add(new String[]{th.isEmpty() ? full : th, full});
        }
        return i;
    }

    // ---- keeping it -----------------------------------------------------------------------------

    private Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("a", appid); m.put("n", name); m.put("d", desc); m.put("h", header); m.put("r", release); m.put("w", website); m.put("p", platforms);
        m.put("pr", price); m.put("pw", priceWas); m.put("cs", comingSoon); m.put("f", free); m.put("di", discount); m.put("ms", metascore); m.put("t", fetchedMs); m.put("k", country); m.put("tc", cards); m.put("tk", cardsKnown);
        m.put("dv", new ArrayList<Object>(developers)); m.put("pb", new ArrayList<Object>(publishers)); m.put("g", new ArrayList<Object>(genres)); m.put("c", new ArrayList<Object>(categories));
        List<Object> s = new ArrayList<>();
        for (String[] x : shots) { List<Object> pr = new ArrayList<>(); pr.add(x[0]); pr.add(x[1]); s.add(pr); }
        m.put("s", s);
        return m;
    }

    private static StoreInfo fromMap(Map<String, Object> m) {
        StoreInfo i = new StoreInfo();
        i.appid = (int) Json.lng(m.get("a"), 0); i.name = Json.str(m.get("n"), ""); i.desc = Json.str(m.get("d"), ""); i.header = Json.str(m.get("h"), "");
        i.release = Json.str(m.get("r"), ""); i.website = Json.str(m.get("w"), ""); i.platforms = Json.str(m.get("p"), "");
        i.price = Json.str(m.get("pr"), ""); i.priceWas = Json.str(m.get("pw"), ""); i.comingSoon = Json.bool(m.get("cs"), false); i.free = Json.bool(m.get("f"), false);
        i.discount = (int) Json.lng(m.get("di"), 0); i.metascore = (int) Json.lng(m.get("ms"), -1); i.fetchedMs = Json.lng(m.get("t"), 0); i.country = Json.str(m.get("k"), ""); i.cards = Json.bool(m.get("tc"), false); i.cardsKnown = Json.bool(m.get("tk"), false);
        i.developers.addAll(strings(m.get("dv"))); i.publishers.addAll(strings(m.get("pb"))); i.genres.addAll(strings(m.get("g"))); i.categories.addAll(strings(m.get("c")));
        for (Object o : Json.list(m.get("s"))) { List<Object> p = Json.list(o); if (p.size() == 2) i.shots.add(new String[]{Json.str(p.get(0), ""), Json.str(p.get(1), "")}); }
        return i;
    }

    /** What was saved earlier (any age), or null. */
    public static StoreInfo cached(Store s, int appid) {
        String raw = s.pref("sinfo:" + appid, "");
        if (raw.isEmpty()) return null;
        try {
            StoreInfo i = fromMap(Json.map(Json.parse(raw)));
            return i.country.equals(Prices.country(s)) ? i : null;       // read for another store country: its prices are not yours
        } catch (RuntimeException e) { return null; }
    }

    public boolean fresh(long nowMs) { return nowMs - fetchedMs < KEEP_MS; }

    /** Reads the store page's details (and keeps them). Returns null when the store has no page for this game in your country. */
    public static StoreInfo fetch(Http http, Store s, int appid, long nowMs) throws ApiException {
        Http.Response r;
        try { r = http.get("https://store.steampowered.com/api/appdetails?appids=" + appid + "&cc=" + Prices.country(s) + "&l=english"); }
        catch (IOException e) { throw new ApiException("Could not reach the Steam store: " + e.getMessage(), 0); }
        if (r.code == 429) throw new ApiException("The Steam store says slow down. Try again in a minute.", 429);
        if (r.code != 200) throw new ApiException("The Steam store did not answer (code " + r.code + ").", r.code);
        Map<String, Object> entry;
        try { entry = Json.map(Json.map(Json.parse(r.body)).get(String.valueOf(appid))); } catch (IllegalArgumentException e) { throw new ApiException("The Steam store sent something unreadable.", 0); }
        if (!Json.bool(entry.get("success"), false)) return null;
        StoreInfo i = fromData(appid, Json.map(entry.get("data")), nowMs);
        i.country = Prices.country(s);
        s.setPref("sinfo:" + appid, Json.write(i.toMap()));
        return i;
    }
}
