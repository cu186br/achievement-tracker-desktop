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
        public final String name, image;
        public final int index, copies;            // index: 1-based place in the set; copies: how many you own (0 = missing)
        public Card(String name, String image, int index, int copies) { this.name = name; this.image = image; this.index = index; this.copies = copies; }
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
    /** Where to look for one card on the market: its exact listing when its market name is known, otherwise a search for it among the game's cards. */
    public static String marketPage(int appid, String cardName, java.util.Map<String, String> marketNames) {
        String hash = marketNames == null ? null : marketNames.get(cardName);
        if (hash != null && !hash.isEmpty()) {
            try { return "https://steamcommunity.com/market/listings/753/" + java.net.URLEncoder.encode(hash, "UTF-8").replace("+", "%20"); } catch (java.io.UnsupportedEncodingException e) { /* UTF-8 is always there */ }
        }
        try {
            return "https://steamcommunity.com/market/search?appid=753&q=" + java.net.URLEncoder.encode(cardName, "UTF-8").replace("+", "%20")
                + "&category_753_Game%5B0%5D=tag_app_" + appid + "&category_753_item_class%5B0%5D=tag_item_class_2";
        } catch (java.io.UnsupportedEncodingException e) { return "https://steamcommunity.com/market/"; }
    }

    /** Inventory address (JSON) for the trading cards and other community items of a 17-digit Steam ID. */
    public static String inventoryJsonUrl(String steamId64, String startAssetId) {
        return "https://steamcommunity.com/inventory/" + steamId64 + "/753/6?l=english&count=2000" + (startAssetId == null || startAssetId.isEmpty() ? "" : "&start_assetid=" + startAssetId);
    }

    /** Card name (as the card page writes it) -> market name, for the normal cards of one game found in an inventory answer. Steam adds " (Trading Card)" to a card's market name when another item of the game has the same name. */
    public static java.util.Map<String, String> marketNames(String json, int appid) {
        java.util.Map<String, String> out = marketNamesByGame(json).get(appid);
        return out == null ? new java.util.LinkedHashMap<String, String>() : out;
    }

    /** The same for every game found in an inventory answer. */
    public static java.util.Map<Integer, java.util.Map<String, String>> marketNamesByGame(String json) {
        java.util.Map<Integer, java.util.Map<String, String>> out = new java.util.LinkedHashMap<>();
        if (json == null) return out;
        try {
            for (Object o : Json.list(Json.map(Json.parseShared(json)).get("descriptions"))) {
                java.util.Map<String, Object> d = Json.map(o);
                String hash = Json.str(d.get("market_hash_name"), ""), name = Json.str(d.get("name"), "");
                int dash = hash.indexOf('-');
                if (hash.isEmpty() || name.isEmpty() || dash <= 0 || !hash.substring(0, dash).matches("\\d{1,9}")) continue;
                boolean card = false, foil = false;
                for (Object t : Json.list(d.get("tags"))) {
                    String in = Json.str(Json.map(t).get("internal_name"), "");
                    if (in.equals("item_class_2")) card = true;
                    if (in.equals("cardborder_1")) foil = true;
                }
                if (!card || foil) continue;
                String plain = name.endsWith(" (Trading Card)") ? name.substring(0, name.length() - " (Trading Card)".length()) : name;
                int app = Integer.parseInt(hash.substring(0, dash));
                java.util.Map<String, String> m = out.get(app);
                if (m == null) { m = new java.util.LinkedHashMap<>(); out.put(app, m); }
                m.put(plain, hash);
            }
        } catch (RuntimeException e) { out.clear(); }
        return out;
    }

    /** The last asset id of an inventory answer that says there is more, or "" when that was the last page. */
    public static String inventoryNext(String json) {
        try {
            java.util.Map<String, Object> m = Json.map(Json.parseShared(json));
            return Json.lng(m.get("more_items"), 0) == 1 ? Json.str(m.get("last_assetid"), "") : "";
        } catch (RuntimeException e) { return ""; }
    }

    private static String namesKey(int appid) { return "cardmk_" + appid; }
    public static void saveMarketNames(Store s, int appid, java.util.Map<String, String> m) {
        java.util.Map<String, Object> o = new java.util.LinkedHashMap<>(m);
        s.setPref(namesKey(appid), Json.write(o));
    }
    public static java.util.Map<String, String> loadMarketNames(Store s, int appid) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        String raw = s.pref(namesKey(appid), "");
        if (raw.isEmpty()) return out;
        try { for (java.util.Map.Entry<String, Object> e : Json.map(Json.parseShared(raw)).entrySet()) out.put(e.getKey(), Json.str(e.getValue(), "")); } catch (RuntimeException e) { out.clear(); }
        return out;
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
            info.cards.add(new Card(name, img.startsWith("//") ? "https:" + img : img, idx, copies));
        }
        return info;
    }

    // ---- remembered for a day ---------------------------------------------------------------------

    private static String key(int appid) { return "cards3_" + appid; }

    public static void save(Store s, int appid, Info info) {
        List<Object> cards = new ArrayList<>();
        for (Card c : info.cards) { List<Object> r = new ArrayList<>(); r.add(c.name); r.add(c.image); r.add((long) c.index); r.add((long) c.copies); cards.add(r); }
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
                if (r.size() >= 4) info.cards.add(new Card(Json.str(r.get(0), ""), Json.str(r.get(1), ""), (int) Json.lng(r.get(2), 0), (int) Json.lng(r.get(3), 0)));
            }
            return info;
        } catch (RuntimeException e) { return null; }
    }

    public static boolean fresh(Info info, long now) { return info != null && now - info.fetched < KEEP_SECONDS; }

    public static void forget(Store s, int appid) { s.setPref(key(appid), ""); }
}
