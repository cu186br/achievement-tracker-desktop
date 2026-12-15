package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A game's Steam trading cards, read from the public "gamecards" page of your profile: each card with its picture, whether you own it and how many
 * copies, plus how many drops are left. The page has no official API, so the reader is forgiving about its layout and the result is kept for a day.
 */
public final class TradingCards {
    private TradingCards() { }

    public static final long KEEP_SECONDS = 24 * 3600;

    public static final class Card {
        public final String name, image, art;      // image: the card as listed; art: the large picture Steam shows when you click the card ("" when the page did not give one)
        public final int index, copies;            // index: 1-based place in the set; copies: how many you own (0 = missing)
        public Card(String name, String image, int index, int copies) { this(name, image, "", index, copies); }
        public Card(String name, String image, String art, int index, int copies) { this.name = name; this.image = image; this.art = art == null ? "" : art; this.index = index; this.copies = copies; }
        public boolean owned() { return copies > 0; }
    }

    public static final class Info {
        public final List<Card> cards = new ArrayList<>();
        public int drops = -1;                      // card drops still to come, -1 = the page did not say
        public int series = 1;
        public long fetched;                        // unix seconds
        public boolean has() { return !cards.isEmpty(); }
        public int owned() { int n = 0; for (Card c : cards) if (c.owned()) n++; return n; }
    }

    private static final Pattern BLOCK = Pattern.compile("<div[^>]*class=\"[^\"]*badge_card_set_card[ \"][^\"]*\"[^>]*>");
    private static final Pattern CLASS = Pattern.compile("class=\"([^\"]*)\"");
    private static final Pattern IMG = Pattern.compile("<img[^>]+?src=\"([^\"]+)\"");
    private static final Pattern ENLARGE = Pattern.compile("ShowEnlargedImagePreview\\(\\s*(?:'|\"|&#39;|&quot;)([^'\"&]+?)(?:'|\"|&#39;|&quot;)");
    private static final Pattern FULLSIZE = Pattern.compile("^((?:https?:)?//[^/]+/economy/image/[^/?#]+)");
    private static final Pattern QTY = Pattern.compile("\\((\\d+)\\)");
    private static final Pattern OF = Pattern.compile("(\\d+)\\s+of\\s+(\\d+),\\s*Series\\s*(\\d+)");
    private static final Pattern DROPS = Pattern.compile("(\\d+)\\s+card\\s+drops?\\s+remaining", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAGS = Pattern.compile("<[^>]*>");

    /** Your profile's address from what is saved in Settings: a 17-digit ID or a profile name. */
    public static String profileBase(String idOrName) {
        String v = idOrName == null ? "" : idOrName.trim();
        return "https://steamcommunity.com/" + (v.matches("\\d{17}") ? "profiles/" : "id/") + v;
    }
    public static String pageUrl(String steamId, int appid) { return profileBase(steamId) + "/gamecards/" + appid + "/?l=english"; }
    /** One card's page on the Steam Community Market: the game's app id, a dash and the card's name (trading cards live in app 753). */
    public static String marketUrl(int appid, String cardName) {
        try { return "https://steamcommunity.com/market/listings/753/" + java.net.URLEncoder.encode(appid + "-" + cardName, "UTF-8").replace("+", "%20"); }
        catch (java.io.UnsupportedEncodingException e) { return "https://steamcommunity.com/market/"; }
    }
    public static String inventoryUrl(String steamId, int appid) { return profileBase(steamId) + "/inventory/#753_6"; }

    private static String text(String html) {
        return TAGS.matcher(html).replaceAll(" ").replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replaceAll("\\s+", " ").trim();
    }

    /** Reads the page. The result has no cards when the game has none or the page was not the card page. */
    public static Info parse(String html, long now) {
        Info info = new Info();
        info.fetched = now;
        if (html == null) return info;
        Matcher d = DROPS.matcher(html);
        if (d.find()) info.drops = Integer.parseInt(d.group(1));
        else if (html.toLowerCase(java.util.Locale.ROOT).contains("no card drops remaining")) info.drops = 0;
        Matcher m = BLOCK.matcher(html);
        List<int[]> at = new ArrayList<>();
        List<String> classes = new ArrayList<>();
        while (m.find()) {
            Matcher c = CLASS.matcher(m.group());
            classes.add(c.find() ? c.group(1) : "");
            at.add(new int[]{m.start(), m.end()});
        }
        for (int i = 0; i < at.size(); i++) {
            int end = i + 1 < at.size() ? at.get(i + 1)[0] : Math.min(html.length(), at.get(i)[1] + 4000);
            String block = html.substring(at.get(i)[0], end);
            String cls = " " + classes.get(i) + " ";
            boolean owned = cls.contains(" owned ") && !cls.contains(" unowned ");
            Matcher im = IMG.matcher(block);
            String img = "";
            while (im.find()) { String s = im.group(1); if (s.contains("economy/image") || s.contains("steamstatic") || s.contains("/image/")) { img = s; break; } if (img.isEmpty()) img = s; }
            Matcher en = ENLARGE.matcher(block);
            String art = en.find() ? en.group(1).trim() : "";
            if (art.isEmpty()) {                 // signed out, the page has no enlarge link: Steam serves the full-size file at the same picture address without the size on the end
                Matcher fi = FULLSIZE.matcher(img);
                if (fi.find()) art = fi.group(1);
            }
            String body = text(block);
            Matcher of = OF.matcher(body);
            int idx = i + 1;
            if (of.find()) { idx = Integer.parseInt(of.group(1)); info.series = Integer.parseInt(of.group(3)); }
            int copies = owned ? 1 : 0;
            Matcher q = QTY.matcher(body);
            if (q.find() && owned) copies = Math.max(1, Integer.parseInt(q.group(1)));
            String name = body;
            if (of.find(0)) name = name.substring(0, of.start()).trim();
            name = QTY.matcher(name).replaceAll("").trim();
            if (name.isEmpty()) name = "Card " + idx;
            if (name.length() > 80) name = name.substring(0, 80);
            info.cards.add(new Card(name, img.startsWith("//") ? "https:" + img : img, art.startsWith("//") ? "https:" + art : art, idx, copies));
        }
        return info;
    }

    // ---- the large pictures, from the Community Market's public search ---------------------------------

    /** The market search that lists a game's trading cards (it needs no sign-in and each result carries the card's large picture). Steam has answered the filter in different spellings, so more than one is offered, in the order to try. */
    public static List<String> marketSearchUrls(int appid) {
        String base = "https://steamcommunity.com/market/search/render/?norender=1&appid=753&count=100&start=0&query=&";
        List<String> u = new ArrayList<>();
        u.add(base + "category_753_Game%5B0%5D=tag_app_" + appid + "&category_753_item_class%5B0%5D=tag_item_class_2");
        u.add(base + "category_753_Game[]=tag_app_" + appid + "&category_753_item_class[]=tag_item_class_2");
        u.add(base + "category_753_Game%5B%5D=tag_app_" + appid + "&category_753_item_class%5B%5D=tag_item_class_2");
        return u;
    }
    public static String marketSearchUrl(int appid) { return marketSearchUrls(appid).get(0); }

    /** Card name -> address of its large picture, read from that search's answer. Empty when the answer is not what was expected. */
    public static java.util.Map<String, String> largeArt(String json, int appid) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        if (json == null) return out;
        try {
            for (Object o : Json.list(Json.map(Json.parseShared(json)).get("results"))) {
                java.util.Map<String, Object> r = Json.map(o);
                java.util.Map<String, Object> d = Json.map(r.get("asset_description"));
                String hash = Json.str(r.get("hash_name"), "");
                String icon = Json.str(d.get("icon_url_large"), "");
                if (icon.isEmpty()) icon = Json.str(d.get("icon_url"), "");
                if (hash.isEmpty() || icon.isEmpty()) continue;
                String pre = appid + "-";
                out.put(hash.startsWith(pre) ? hash.substring(pre.length()) : hash, "https://community.fastly.steamstatic.com/economy/image/" + icon);
            }
        } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    /** The same cards with the large pictures filled in where the market knew them. */
    public static Info withArt(Info info, java.util.Map<String, String> art) {
        if (info == null || art == null || art.isEmpty()) return info;
        Info n = new Info();
        n.drops = info.drops; n.series = info.series; n.fetched = info.fetched;
        for (Card c : info.cards) { String u = art.get(c.name); n.cards.add(u == null ? c : new Card(c.name, c.image, u, c.index, c.copies)); }
        return n;
    }

    // ---- remembered for a day ---------------------------------------------------------------------

    private static String key(int appid) { return "cards2_" + appid; }

    public static void save(Store s, int appid, Info info) {
        List<Object> cards = new ArrayList<>();
        for (Card c : info.cards) { List<Object> r = new ArrayList<>(); r.add(c.name); r.add(c.image); r.add((long) c.index); r.add((long) c.copies); r.add(c.art); cards.add(r); }
        List<Object> all = new ArrayList<>();
        all.add(info.fetched); all.add((long) info.drops); all.add((long) info.series); all.add(cards);
        s.setPref(key(appid), Json.write(all));
    }

    /** What was kept for a game, or null when nothing was. */
    public static Info load(Store s, int appid) {
        String raw = s.pref(key(appid), "");
        if (raw.isEmpty()) return null;
        try {
            List<Object> all = Json.list(Json.parseShared(raw));
            if (all.size() < 4) return null;
            Info info = new Info();
            info.fetched = Json.lng(all.get(0), 0); info.drops = (int) Json.lng(all.get(1), -1); info.series = (int) Json.lng(all.get(2), 1);
            for (Object x : Json.list(all.get(3))) {
                List<Object> r = Json.list(x);
                if (r.size() >= 4) info.cards.add(new Card(Json.str(r.get(0), ""), Json.str(r.get(1), ""), r.size() >= 5 ? Json.str(r.get(4), "") : "", (int) Json.lng(r.get(2), 0), (int) Json.lng(r.get(3), 0)));
            }
            return info;
        } catch (RuntimeException e) { return null; }
    }

    public static boolean fresh(Info info, long now) { return info != null && now - info.fetched < KEEP_SECONDS; }

    public static void forget(Store s, int appid) { s.setPref(key(appid), ""); }
}
