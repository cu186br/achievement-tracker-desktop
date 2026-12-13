package app.achievementtracker.core;

import java.util.ArrayList;
import java.util.List;

/** Plain data the rest of the app passes around. */
public final class Models {
    private Models() { }

    /** A game on the Steam list. */
    public static final class Game {
        public int appid;
        public String name = "";
        public double hours;
        public long lastPlayed;          // unix seconds, 0 = never
        public int collected;
        public int total;
        public boolean noStats;          // Steam has no achievements for this game
        public String status = "";       // BACKLOG, ACTIVE, IDLE, COMPLETED; empty = worked out automatically
        public long checkedAt;           // unix seconds of the last achievement check, 0 = never
        public double checkedHours;      // hours when it was last checked
        public long lastUnlock;          // unix seconds of your newest unlock, 0 = unknown

        public Game() { }
        public Game(int appid) { this.appid = appid; }

        public boolean done() { return total > 0 && collected >= total; }

        /** Your own status if set, otherwise worked out from what is known. */
        public String effectiveStatus(long nowSec, int idleDays) {
            if (!status.isEmpty()) return status;
            if (done()) return "COMPLETED";
            if (hours <= 0 && lastPlayed == 0) return "BACKLOG";
            if (lastPlayed > 0 && nowSec - lastPlayed <= idleDays * 86400L) return "ACTIVE";
            return "IDLE";
        }
    }

    /** An achievement you still need. */
    public static final class Missing {
        public final String name;
        public final String desc;
        public final double pct;         // share of players who have it, -1 if unknown
        public final int points;         // RetroAchievements points, 0 for Steam
        public Missing(String name, String desc, double pct) { this(name, desc, pct, 0); }
        public Missing(String name, String desc, double pct, int points) { this.name = name; this.desc = desc; this.pct = pct; this.points = points; }
    }

    /** One achievement as Steam reports it. */
    public static final class Ach {
        public String api = "";
        public String name = "";
        public String desc = "";
        public boolean achieved;
        public long unlockTime;
    }

    public static final class AchData {
        public final List<Ach> list = new ArrayList<>();
        public int total() { return list.size(); }
        public int collected() { int n = 0; for (Ach a : list) if (a.achieved) n++; return n; }
        public long lastUnlock() { long t = 0; for (Ach a : list) if (a.achieved && a.unlockTime > t) t = a.unlockTime; return t; }
    }

    public static final class Owned {
        public int appid;
        public String name = "";
        public int minutes;
        public long lastPlayed;
    }

    public static final class WishItem {
        public int appid;
        public int priority;
        public long added;
    }

    /** Something worth telling you about after an update. */
    public static final class Event {
        public static final String UNLOCK = "unlock";
        public static final String COMPLETE = "complete";
        public final String kind;
        public final Game game;
        public final int delta;
        public Event(String kind, Game game, int delta) { this.kind = kind; this.game = game; this.delta = delta; }
    }

    /** Achievements newly unlocked in one game since the last update. */
    public static final class Unlock {
        public final String source;            // "steam" or "ra"
        public final int id;                   // appid or retro game id
        public final String title;
        public final int delta, collected, total;
        public final java.util.List<String> names;
        public String image = "";
        public final java.util.List<String> descs = new java.util.ArrayList<>();      // what each name in `names` says it needs, same order
        public double hours = -1;               // Steam total hours, -1 = unknown
        public int hardcore = -1;               // RetroAchievements hardcore count, -1 = not RetroAchievements
        public int before;                      // how many you had at the previous update
        public long lastPlayed;                 // unix seconds, 0 = unknown
        /** Share of players (percent) who have each newly unlocked achievement, by name; only the ones known. */
        public final java.util.Map<String, Double> pcts = new java.util.LinkedHashMap<>();
        /** When each newly unlocked achievement was earned (unix seconds), by name; only the ones Steam gave a time for. */
        public final java.util.Map<String, Long> times = new java.util.LinkedHashMap<>();
        public Unlock(String source, int id, String title, int delta, int collected, int total, java.util.List<String> names) {
            this.source = source; this.id = id; this.title = title; this.delta = delta; this.collected = collected; this.total = total; this.names = names;
        }
    }

    /** A game on your buy list. */
    public static final class BuyItem {
        public int appid;
        public String name = "";
        public int priority;             // 1 = top of your list
        public BuyItem() { }
        public BuyItem(int appid, String name, int priority) { this.appid = appid; this.name = name; this.priority = priority; }

        /** A stand-in id for a game added by name only (negative, so it never clashes with a real app id). */
        public static int manualId(String name) { return -(Math.abs(name.toLowerCase(java.util.Locale.ROOT).hashCode() % 1000000000) + 1); }
    }

    /** A RetroAchievements game. */
    public static final class RetroGame {
        public int id;
        public String title = "";
        public String console = "";
        public String icon = "";          // path on media.retroachievements.org
        public String banner = "";        // in-game screenshot path
        public int total, collected, hardcore;
        public int pts = -1, ptsTotal = -1, ptsHc = -1;      // -1 = not looked up yet. pts: every achievement you have; ptsHc: those earned in hardcore; softcore = pts - ptsHc
        public int ptsTrue = -1, ptsTrueTotal = -1;          // RetroPoints (rarity-weighted, hardcore only): what you have, and the most the game offers
        public long lastAward;            // unix seconds, 0 = unknown
        public long checkedAt;
        public int checkedCollected = -1, checkedHardcore = -1;
        public RetroGame() { }
        public RetroGame(int id) { this.id = id; }
        public boolean done() { return total > 0 && collected >= total; }
        public boolean mastered() { return total > 0 && hardcore >= total; }
    }
}
