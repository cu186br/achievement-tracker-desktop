package app.achievementtracker.core;

import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.WishItem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Copies your Steam wishlist into the buy list. */
public final class Wishlist {
    private Wishlist() { }

    public static final class Result {
        public int added;
        public int alreadyThere;
        public int owned;
        /** Games on your buy list (real Steam ids only, never ones you typed in by name) that are no longer on your wishlist. Not removed until you say so. */
        public final List<BuyItem> gone = new ArrayList<>();
    }

    /** Takes the games in result.gone off the buy list. */
    public static int removeGone(Store store, Result r) {
        for (BuyItem b : r.gone) store.deleteBuy(b.appid);
        return r.gone.size();
    }

    /** Adds wishlist games you do not own and have not already listed, keeping your Steam order. */
    public static Result importInto(SteamClient steam, Store store) throws SteamException {
        String id = steam.resolveId();
        List<WishItem> wish = steam.wishlist(id);
        Set<Integer> own = new HashSet<>();
        for (Game g : store.games()) own.add(g.appid);
        Set<Integer> have = new HashSet<>();
        int maxPriority = 0;
        for (BuyItem b : store.buy()) { have.add(b.appid); maxPriority = Math.max(maxPriority, b.priority); }

        Result r = new Result();
        if (!wish.isEmpty()) {                                              // an empty answer (a private list) must never look like "everything was removed"
            Set<Integer> onList = new HashSet<>();
            for (WishItem w : wish) onList.add(w.appid);
            for (BuyItem b : store.buy()) if (b.appid > 0 && !onList.contains(b.appid)) r.gone.add(b);
        }
        List<Integer> fresh = new ArrayList<>();
        for (WishItem w : wish) {
            if (own.contains(w.appid)) r.owned++;
            else if (have.contains(w.appid)) r.alreadyThere++;
            else fresh.add(w.appid);
        }
        Map<Integer, String> names = steam.storeNames(fresh);
        for (int appid : fresh) {
            String n = names.get(appid);
            store.saveBuy(new BuyItem(appid, n == null ? "App " + appid : n, ++maxPriority));
            r.added++;
        }
        return r;
    }
}
