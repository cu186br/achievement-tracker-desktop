package app.achievementtracker.core;

import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A store that lives in memory. Used by the tests. */
public final class MemoryStore implements Store {
    private final Map<Integer, Game> games = new LinkedHashMap<>();
    private final Map<Integer, List<Missing>> missing = new HashMap<>();
    private final Map<Integer, BuyItem> buy = new LinkedHashMap<>();
    private final Map<Integer, RetroGame> retro = new LinkedHashMap<>();
    private final Map<String, String> prefs = new HashMap<>();

    @Override public List<Game> games() { return new ArrayList<>(games.values()); }
    @Override public Game game(int appid) { return games.get(appid); }
    @Override public void saveGame(Game g) { games.put(g.appid, g); }
    @Override public void deleteGame(int appid) { games.remove(appid); missing.remove(appid); }
    @Override public List<Missing> missing(int appid) { List<Missing> m = missing.get(appid); return m == null ? new ArrayList<Missing>() : m; }
    @Override public void saveMissing(int appid, List<Missing> list) { missing.put(appid, new ArrayList<>(list)); }
    @Override public String pref(String key, String def) { String v = prefs.get(key); return v == null ? def : v; }
    @Override public void setPref(String key, String value) { prefs.put(key, value); }

    @Override public List<BuyItem> buy() {
        List<BuyItem> l = new ArrayList<>(buy.values());
        java.util.Collections.sort(l, new java.util.Comparator<BuyItem>() { public int compare(BuyItem a, BuyItem b) { return a.priority - b.priority; } });
        return l;
    }
    @Override public void saveBuy(BuyItem item) { buy.put(item.appid, item); }
    @Override public void deleteBuy(int appid) { buy.remove(appid); }

    @Override public List<RetroGame> retroGames() { return new ArrayList<>(retro.values()); }
    @Override public RetroGame retroGame(int id) { return retro.get(id); }
    @Override public void saveRetro(RetroGame g) { retro.put(g.id, g); }
}
