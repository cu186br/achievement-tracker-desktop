package app.achievementtracker.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Store prices for the games on your buy list, from the Steam Store (the same prices the store page shows, no key needed).
 * Every price seen is remembered, so the lowest one the program has seen can be flagged. Steam does not publish a game's
 * all-time low, so "lowest seen" starts counting from the first time the program saw the game.
 */
public final class Prices {
    private Prices() { }

    private static final String KEY = "prices";

    public static final class Info {
        public int appid;
        public long cur = -1, init = -1;        // cents; -1 = no price known (free, unreleased or not sold here)
        public int disc;                        // percent off right now
        public long low = -1;                   // lowest price seen, cents
        public long lowDay;                     // the day it was seen (days since 1970)
        public int obs;                         // how many times a price was read
        public long checkedMs;
        public String currency = "", shown = "", initShown = "";

        public boolean known() { return cur >= 0; }
        public boolean onSale() { return known() && disc > 0; }
        /** At the lowest price seen, after at least two readings (the first reading is trivially the lowest). */
        public boolean atLow() { return known() && obs >= 2 && cur <= low; }
        public double price() { return cur / 100.0; }
        /** The price with its currency code first, like "CAD 19.99", whatever symbol Steam's own text uses ("CDN$", "$", a euro sign after the number...). */
        public String label() { return tag(currency, shown); }
        public String initLabel() { return tag(currency, initShown); }
    }

    /** Currency code, then the number part of Steam's formatted price; the text as it is when there is no number or no code. */
    public static String tag(String currency, String formatted) {
        if (formatted == null || formatted.isEmpty() || currency == null || currency.isEmpty()) return formatted == null ? "" : formatted;
        StringBuilder n = new StringBuilder();
        for (int k = 0; k < formatted.length(); k++) {
            char c = formatted.charAt(k);
            if ((c >= '0' && c <= '9') || c == '.' || c == ',') n.append(c);
            else if ((c == ' ' || c == '\u00a0' || c == '\u202f') && n.length() > 0 && k + 1 < formatted.length() && Character.isDigit(formatted.charAt(k + 1))) n.append(' ');
        }
        String num = n.toString().trim();
        return num.isEmpty() ? formatted : currency + " " + num;
    }

    /** What changed in a refresh and is worth telling you about. */
    public static final class Change {
        public final int appid;
        public final Info info;
        public final boolean newSale, newLow;
        Change(int appid, Info info, boolean newSale, boolean newLow) { this.appid = appid; this.info = info; this.newSale = newSale; this.newLow = newLow; }
    }

    public static Map<Integer, Info> load(Store s) {
        Map<Integer, Info> out = new LinkedHashMap<>();
        String was = s.pref("prices_cc", "");
        if (!was.isEmpty() && !was.equals(country(s))) return out;        // read for another store country: different currency, start again
        try {
            for (Map.Entry<String, Object> e : Json.map(Json.parse(s.pref(KEY, "{}"))).entrySet()) {
                List<Object> a = Json.list(e.getValue());
                if (a.size() < 10) continue;
                Info i = new Info();
                i.appid = Integer.parseInt(e.getKey());
                i.cur = Json.lng(a.get(0), -1); i.init = Json.lng(a.get(1), -1); i.disc = (int) Json.lng(a.get(2), 0);
                i.low = Json.lng(a.get(3), -1); i.lowDay = Json.lng(a.get(4), 0); i.obs = (int) Json.lng(a.get(5), 0); i.checkedMs = Json.lng(a.get(6), 0);
                i.currency = Json.str(a.get(7), ""); i.shown = Json.str(a.get(8), ""); i.initShown = Json.str(a.get(9), "");
                out.put(i.appid, i);
            }
        } catch (IllegalArgumentException e) { out.clear(); }
        return out;
    }

    private static void save(Store s, Map<Integer, Info> all) {
        Map<String, Object> raw = new LinkedHashMap<>();
        for (Info i : all.values()) {
            List<Object> a = new ArrayList<>();
            a.add(i.cur); a.add(i.init); a.add(i.disc); a.add(i.low); a.add(i.lowDay); a.add(i.obs); a.add(i.checkedMs); a.add(i.currency); a.add(i.shown); a.add(i.initShown);
            raw.put(String.valueOf(i.appid), a);
        }
        s.setPref(KEY, Json.write(raw));
        s.setPref("prices_cc", country(s));
    }

    /** The two-letter store country (it decides the currency); "us" if it is not set sensibly. */
    public static String country(Store s) {
        String c = s.pref("price_cc", "ca").trim().toLowerCase(java.util.Locale.ROOT);
        return c.matches("[a-z]{2}") ? c : "us";
    }

    /**
     * Reads the current price of each game and remembers it. Returns what is new: sales that just started and new lowest prices.
     * Games added by name only (no app id) are skipped. Throws when Steam refuses (for example too many requests).
     */
    public static List<Change> refresh(Http http, Store s, List<Integer> appids, long nowMs, long tzMs) throws ApiException {
        Map<Integer, Info> all = load(s);
        List<Change> changes = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        for (int a : appids) if (a > 0 && !ids.contains(a)) ids.add(a);
        long day = History.epochDay(nowMs, tzMs);
        String cc = country(s);
        for (int from = 0; from < ids.size(); from += 40) {
            List<Integer> part = ids.subList(from, Math.min(ids.size(), from + 40));
            StringBuilder q = new StringBuilder();
            for (int a : part) { if (q.length() > 0) q.append(','); q.append(a); }
            Http.Response r;
            try { r = http.get("https://store.steampowered.com/api/appdetails?appids=" + q + "&filters=price_overview&cc=" + cc); }
            catch (IOException e) { throw new ApiException("Could not reach the Steam store: " + e.getMessage(), 0); }
            if (r.code == 429) throw new ApiException("The Steam store says slow down. Prices will be checked again later.", 429);
            if (r.code != 200) throw new ApiException("The Steam store did not answer (code " + r.code + ").", r.code);
            Map<String, Object> root;
            try { root = Json.map(Json.parse(r.body)); } catch (IllegalArgumentException e) { throw new ApiException("The Steam store sent something unreadable.", 0); }
            for (int appid : part) {
                Map<String, Object> entry = Json.map(root.get(String.valueOf(appid)));
                Info i = all.get(appid);
                if (i == null) { i = new Info(); i.appid = appid; }
                Map<String, Object> po = Json.map(Json.path(entry.get("data"), "price_overview"));
                boolean had = i.onSale();
                long was = i.low;
                if (po.isEmpty()) {                       // free, unreleased, or not sold in this country
                    i.cur = -1; i.init = -1; i.disc = 0; i.shown = ""; i.initShown = ""; i.checkedMs = nowMs;
                    all.put(appid, i);
                    continue;
                }
                i.cur = Json.lng(po.get("final"), -1);
                i.init = Json.lng(po.get("initial"), i.cur);
                i.disc = (int) Json.lng(po.get("discount_percent"), 0);
                i.currency = Json.str(po.get("currency"), "");
                i.shown = Json.str(po.get("final_formatted"), "");
                i.initShown = Json.str(po.get("initial_formatted"), "");
                if (i.initShown.isEmpty()) i.initShown = i.shown;
                i.checkedMs = nowMs;
                i.obs++;
                boolean newLow = false;
                if (i.low < 0 || i.cur < i.low) { newLow = i.low >= 0 && i.obs >= 2; i.low = i.cur; i.lowDay = day; }
                all.put(appid, i);
                boolean newSale = i.onSale() && !had && i.obs >= 2;
                if (newSale || newLow) changes.add(new Change(appid, i, newSale, newLow));
            }
        }
        save(s, all);
        s.setPref("prices_at", String.valueOf(nowMs));
        return changes;
    }

    /** True when the prices have not been read for this long (default 6 hours). */
    public static boolean due(Store s, long nowMs) {
        if ("0".equals(s.pref("price_on", "1"))) return false;
        long at;
        try { at = Long.parseLong(s.pref("prices_at", "0")); } catch (NumberFormatException e) { at = 0; }
        return nowMs - at > 6L * 3600 * 1000;
    }
}
