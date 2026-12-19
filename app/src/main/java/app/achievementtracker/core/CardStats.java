package app.achievementtracker.core;

import app.achievementtracker.core.Models.Game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Your trading cards across the whole library, worked out from the card lists already read for each game (TradingCards).
 * Nothing here asks Steam for anything: {@link #toRead} says which games still have to be read, and the app reads them slowly.
 */
public final class CardStats {
    private CardStats() {}

    /** One game that has cards, with what you hold of them. */
    public static final class Row {
        public int appid;
        public String name = "";
        public double hours;
        public long lastPlayed;                                            // unix seconds, 0 = never
        public TradingCards.Info info;
        public int owned, total, missing, spares;                         // spares: copies beyond the first of each card
        public final List<TradingCards.Card> missingCards = new ArrayList<>();
        public final List<TradingCards.Card> spareCards = new ArrayList<>();
        public boolean complete() { return total > 0 && missing == 0; }
    }

    /** Every game whose card list has been read and has cards. */
    public static List<Row> rows(Store s) {
        List<Row> out = new ArrayList<>();
        for (Game g : s.games()) {
            TradingCards.Info info = TradingCards.load(s, g.appid);
            if (info == null || !info.has()) continue;
            Row r = new Row();
            r.appid = g.appid; r.name = g.name; r.hours = g.hours; r.lastPlayed = g.lastPlayed; r.info = info;
            r.total = info.cards.size();
            for (TradingCards.Card c : info.cards) {
                if (c.owned()) { r.owned++; if (c.copies > 1) { r.spares += c.copies - 1; r.spareCards.add(c); } }
                else { r.missing++; r.missingCards.add(c); }
            }
            out.add(r);
        }
        return out;
    }

    /** Games with card drops still to come, the most first. */
    public static List<Row> dropsLeft(List<Row> rows) {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (r.info.drops > 0) out.add(r);
        Collections.sort(out, (a, b) -> b.info.drops != a.info.drops ? b.info.drops - a.info.drops : a.name.compareToIgnoreCase(b.name));
        return out;
    }

    /** Sets that are not finished but are missing at most {@code most} cards, the nearest to done first. */
    public static List<Row> closeToDone(List<Row> rows, int most) {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (r.missing > 0 && r.missing <= most) out.add(r);
        Collections.sort(out, (a, b) -> a.missing != b.missing ? a.missing - b.missing : a.name.compareToIgnoreCase(b.name));
        return out;
    }

    /** Games where you hold more than one copy of some card, the most spare copies first. */
    public static List<Row> withSpares(List<Row> rows) {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (r.spares > 0) out.add(r);
        Collections.sort(out, (a, b) -> a.spares != b.spares ? b.spares - a.spares : a.name.compareToIgnoreCase(b.name));
        return out;
    }

    /** Games with any card missing, the fewest missing first (the easiest to finish). */
    public static List<Row> withMissing(List<Row> rows) {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (r.missing > 0) out.add(r);
        Collections.sort(out, (a, b) -> a.missing != b.missing ? a.missing - b.missing : a.name.compareToIgnoreCase(b.name));
        return out;
    }

    /** {games with cards, cards owned, cards in all those sets, finished sets, spare copies, drops still to come}. */
    public static int[] summary(List<Row> rows) {
        int owned = 0, total = 0, done = 0, spares = 0, drops = 0;
        for (Row r : rows) { owned += r.owned; total += r.total; if (r.complete()) done++; spares += r.spares; if (r.info.drops > 0) drops += r.info.drops; }
        return new int[]{rows.size(), owned, total, done, spares, drops};
    }

    /** The games whose card list still has to be read: not read yet or older than a day, and not known to have no cards. The most played first. */
    public static List<Integer> toRead(Store s, long now) {
        List<Game> gs = new ArrayList<>();
        for (Game g : s.games()) {
            StoreInfo si = StoreInfo.cached(s, g.appid);
            if (si != null && si.cardsKnown && !si.cards) continue;
            TradingCards.Info info = TradingCards.load(s, g.appid);
            if (info != null && !info.has()) continue;                       // read before and there are none
            if (info != null && TradingCards.fresh(info, now)) continue;
            gs.add(g);
        }
        Collections.sort(gs, (a, b) -> Double.compare(b.hours, a.hours));
        List<Integer> out = new ArrayList<>();
        for (Game g : gs) out.add(g.appid);
        return out;
    }
}
