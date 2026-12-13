package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Your showcase: up to six things you are proud of (finished games, mastered retro games, badges) shown on your profile. */
public final class Showcase {
    private Showcase() { }

    public static final int MAX = 6;

    public static final class Item {
        public final String type, id;          // type: game | retro | badge
        public final String title, subtitle;
        public final String color;             // hex, for badges and accents
        public String image = "";
        public String desc = "";               // what the achievement asks for, for achievement tiles
        public String icon = "";               // the achievement's own picture, for achievement tiles
        Item(String type, String id, String title, String subtitle, String color) { this.type = type; this.id = id; this.title = title; this.subtitle = subtitle; this.color = color; }
        public String key() { return type + ":" + id; }
    }

    private static List<String> keys(Store s) {
        List<String> out = new ArrayList<>();
        try { for (Object o : Json.list(Json.parse(s.pref("showcase", "[]")))) out.add(Json.str(o, "")); } catch (IllegalArgumentException e) { out.clear(); }
        return out;
    }

    private static void write(Store s, List<String> k) { s.setPref("showcase", Json.write(new ArrayList<Object>(k))); }

    /** Turns a saved key like "game:123" into the item to show; returns null when the thing no longer exists. */
    private static Item resolve(Store store, String key, long nowMs, long tzMs) {
        int c = key.indexOf(':');
        if (c < 0) return null;
        String type = key.substring(0, c), id = key.substring(c + 1);
        try {
            if (type.equals("game")) {
                Game g = store.game(Integer.parseInt(id));
                if (g == null) return null;
                Item it = new Item("game", id, g.name, g.total > 0 ? g.collected + " / " + g.total + (g.done() ? " - 100%" : "") : "Steam", "#4cc9b0");
                it.image = SteamClient.bannerUrl(g.appid);
                return it;
            }
            if (type.equals("retro")) {
                RetroGame g = store.retroGame(Integer.parseInt(id));
                if (g == null) return null;
                Item it = new Item("retro", id, g.title, g.collected + " / " + g.total + (g.mastered() ? " - mastered" : g.done() ? " - 100%" : ""), "#f1c40f");
                if (!g.banner.isEmpty()) it.image = RaClient.mediaUrl(g.banner); else if (!g.icon.isEmpty()) it.image = RaClient.mediaUrl(g.icon);
                return it;
            }
            if (type.equals("badge")) {
                for (Badges.Badge b : Badges.all(store, nowMs, tzMs)) if (b.id.equals(id)) return new Item("badge", id, b.name, b.desc, b.color);
            }
        } catch (NumberFormatException e) { /* not a real id */ }
        return null;
    }

    /** What is in your showcase now. Things that no longer exist are skipped. */
    public static List<Item> items(Store store, long nowMs, long tzMs) {
        List<Item> out = new ArrayList<>();
        List<String> kept = new ArrayList<>();
        List<String> all = keys(store);
        for (String k : all) { Item it = resolve(store, k, nowMs, tzMs); if (it != null) { out.add(it); kept.add(k); } }
        if (kept.size() != all.size()) write(store, kept);              // free the slots of things that no longer exist
        return out;
    }

    public static boolean has(Store store, String key) { return keys(store).contains(key); }

    /** Adds an item; false when it is already there or the showcase is full. */
    public static boolean add(Store store, String key) {
        List<String> k = keys(store);
        if (k.contains(key) || k.size() >= MAX) return false;
        k.add(key);
        write(store, k);
        return true;
    }

    public static void remove(Store store, String key) {
        List<String> k = keys(store);
        k.remove(key);
        write(store, k);
    }

    /** Moves an item one place earlier (-1) or later (+1). */
    public static void move(Store store, String key, int by) {
        List<String> k = keys(store);
        int i = k.indexOf(key), j = i + by;
        if (i < 0 || j < 0 || j >= k.size()) return;
        k.set(i, k.get(j));
        k.set(j, key);
        write(store, k);
    }

    /** Things you could add: finished and mastered games and earned badges. */
    public static List<Item> candidates(Store store, long nowMs, long tzMs) {
        List<Item> out = new ArrayList<>();
        for (Badges.Badge b : Badges.all(store, nowMs, tzMs)) if (b.earned) out.add(new Item("badge", b.id, b.name, b.desc, b.color));
        for (RetroGame g : store.retroGames()) if (g.done()) { Item it = resolve(store, "retro:" + g.id, nowMs, tzMs); if (it != null) out.add(it); }
        List<Game> done = new ArrayList<>();
        for (Game g : store.games()) if (g.done()) done.add(g);
        java.util.Collections.sort(done, new java.util.Comparator<Game>() { public int compare(Game a, Game b) { return Double.compare(b.hours, a.hours); } });
        for (Game g : done) { if (out.size() > 400) break; Item it = resolve(store, "game:" + g.appid, nowMs, tzMs); if (it != null) out.add(it); }
        return out;
    }

    /** The name you typed, otherwise your Steam name, otherwise "Player". */
    public static String profileName(Store s) {
        String n = s.pref("profile_name", "").trim();
        if (n.isEmpty()) n = s.pref("steam_name", "").trim();
        return n.isEmpty() ? "Player" : n;
    }

    public static void setProfileName(Store s, String name) {
        name = name == null ? "" : name.trim();
        if (name.length() > 24) name = name.substring(0, 24);
        s.setPref("profile_name", name);
    }

    /** Map form for the tests. */
    static Map<String, Object> debug(Store s) { Map<String, Object> m = new LinkedHashMap<>(); m.put("keys", keys(s)); return m; }
}
