package app.achievementtracker.core;

import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;

import java.util.List;

/** Where the app keeps its data. The desktop app uses FileStore; the tests use memory. */
public interface Store {
    List<Game> games();

    Game game(int appid);

    void saveGame(Game g);

    /** Removes a game and its missing-achievement list (the game left your Steam library). */
    void deleteGame(int appid);

    /** Missing achievements. RetroAchievements games are kept under the negative of their game id. */
    List<Missing> missing(int appid);

    void saveMissing(int appid, List<Missing> list);

    String pref(String key, String def);

    void setPref(String key, String value);

    /** The buy list, in priority order. */
    List<BuyItem> buy();

    void saveBuy(BuyItem item);

    void deleteBuy(int appid);

    List<RetroGame> retroGames();

    RetroGame retroGame(int id);

    void saveRetro(RetroGame g);
}
