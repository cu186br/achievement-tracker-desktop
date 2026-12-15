package app.achievementtracker.desktop;

import app.achievementtracker.core.CardStats;
import app.achievementtracker.core.Http;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.TradingCards;

import javax.swing.*;
import java.awt.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Trading cards page (under Library): your cards across every game. Games with drops still to come, sets that are close to done, spare copies to trade
 * and the cards you are missing, each with a button to its market page. It is worked out from the card list of each game; "Read my games" reads the ones not
 * read yet, slowly (one every second or two) so Steam does not turn the app away, and it can be stopped at any time.
 */
final class CardsHubPanel extends JPanel {
    private final Ctx ctx;
    private String view = "drops";
    private final Set<Integer> open = new HashSet<>();
    private volatile boolean reading;
    private volatile String progress = "";

    CardsHubPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    void rebuild() {
        removeAll();
        final Store s = ctx.store();
        final List<CardStats.Row> rows = CardStats.rows(s);
        int[] sm = CardStats.summary(rows);
        final int left = CardStats.toRead(s, ctx.now()).size();

        JPanel col = new JPanel(new BorderLayout(0, 12));
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));

        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        String line = rows.isEmpty() ? "Read your games to see your cards here."
            : sm[1] + " of " + sm[2] + " cards  \u00B7  " + sm[3] + " sets done  \u00B7  " + sm[4] + " spare  \u00B7  " + sm[5] + " drops to come";
        head.add(Look.label(line, 13, Look.muted, false), BorderLayout.CENTER);
        JPanel acts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acts.setOpaque(false);
        if (!progress.isEmpty()) acts.add(Look.label(progress, 12, Look.muted, false));
        if (reading) acts.add(Look.button("Stop", false, e -> { reading = false; }));
        else acts.add(Look.button(left > 0 ? "Read my games (" + left + ")" : "Read again", true, e -> startReading()));
        head.add(acts, BorderLayout.EAST);

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        String[][] defs = {{"drops", "Drops left " + CardStats.dropsLeft(rows).size()}, {"close", "Close to done " + CardStats.closeToDone(rows, 2).size()},
            {"spare", "Spare copies " + CardStats.withSpares(rows).size()}, {"missing", "Missing cards " + CardStats.withMissing(rows).size()}};
        for (final String[] d : defs) chips.add(Look.button(d[1], view.equals(d[0]), e -> { view = d[0]; rebuild(); }));
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(chips, BorderLayout.CENTER);

        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        List<CardStats.Row> shown = view.equals("drops") ? CardStats.dropsLeft(rows) : view.equals("close") ? CardStats.closeToDone(rows, 2)
            : view.equals("spare") ? CardStats.withSpares(rows) : CardStats.withMissing(rows);
        for (CardStats.Row r : shown) list.add(tile(s, r));
        if (shown.isEmpty()) list.add(Look.wrapped(rows.isEmpty() ? "Nothing read yet. Use Read my games: it goes through your Steam games one by one." : view.equals("drops") ? "No card drops are waiting in the games read so far." : view.equals("close") ? "No set is within two cards of done." : view.equals("spare") ? "You do not hold spare copies of any card." : "No card is missing.", 13, Look.muted));
        col.add(top, BorderLayout.NORTH);
        col.add(list, BorderLayout.CENTER);
        JPanel hold = new JPanel(new BorderLayout());
        hold.setOpaque(false);
        hold.add(col, BorderLayout.NORTH);
        add(Look.scroll(ProfilePanel.wrapTop(hold)), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /** One game: its name (click to open it), what is true of it for this view, and where useful its cards. */
    private JComponent tile(final Store s, final CardStats.Row r) {
        Look.Card tile = new Look.Card(new BorderLayout(0, 8), 14);
        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        JLabel name = (JLabel) Look.label(r.name.isEmpty() ? "Game " + r.appid : r.name, 14, Look.text, true);
        name.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        name.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { GameInfo.show(ctx, r.appid, "steam"); } });
        top.add(name, BorderLayout.CENTER);
        String facts = r.owned + " of " + r.total + " cards";
        if (view.equals("drops")) facts = r.info.drops + (r.info.drops == 1 ? " drop left" : " drops left") + "  \u00B7  " + facts;
        else if (view.equals("close") || view.equals("missing")) facts = r.missing + " missing  \u00B7  " + facts;
        else facts = r.spares + (r.spares == 1 ? " spare copy" : " spare copies") + "  \u00B7  " + facts;
        top.add(Look.label(facts, 12, Look.muted, false), BorderLayout.EAST);
        tile.add(top, BorderLayout.NORTH);
        JPanel body = new JPanel(new GridLayout(0, 3, 6, 6));
        body.setOpaque(false);
        boolean show = false;
        if (view.equals("close") || (view.equals("missing") && open.contains(r.appid))) {
            java.util.Map<String, String> names = TradingCards.loadMarketNames(s, r.appid);
            for (final TradingCards.Card c : r.missingCards) body.add(Look.button(c.name, false, e -> SteamLink.openPage(TradingCards.marketPage(r.appid, c.name, names))));
            show = true;
        } else if (view.equals("spare")) {
            StringBuilder sb = new StringBuilder();
            for (TradingCards.Card c : r.spareCards) sb.append(sb.length() > 0 ? ",  " : "").append(c.name).append(" \u00D7").append(c.copies);
            tile.add(Look.wrapped(sb.toString(), 12, Look.muted), BorderLayout.CENTER);
        } else if (view.equals("missing")) {
            JPanel more = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            more.setOpaque(false);
            more.add(Look.button("Show the missing cards", false, e -> { open.add(r.appid); rebuild(); }));
            tile.add(more, BorderLayout.CENTER);
        }
        if (show) {
            JPanel wrap = new JPanel(new BorderLayout(0, 6));
            wrap.setOpaque(false);
            wrap.add(body, BorderLayout.NORTH);
            tile.add(wrap, BorderLayout.CENTER);
        }
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        row.add(tile, BorderLayout.CENTER);
        return row;
    }

    /** Reads the games not read yet on a background thread: first your inventory (the exact market names), then each game's card page, one at a time. */
    private void startReading() {
        if (reading) return;
        reading = true;
        progress = "Starting...";
        rebuild();
        final Store s = ctx.store();
        final String id = s.pref("steam", "");
        new Thread(() -> {
            String stop = "";
            try {
                try {                                          // every card's market name, from your inventory (it must be public)
                    SteamClient sc = new SteamClient(new DesktopHttp(), s.pref("key", ""), id);
                    String sid = sc.resolveId(), next = "";
                    java.util.Map<Integer, java.util.Map<String, String>> all = new java.util.LinkedHashMap<>();
                    for (int page = 0; page < 12 && reading; page++) {
                        Http.Response inv = new DesktopHttp().get(TradingCards.inventoryJsonUrl(sid, next));
                        if (inv.code != 200) break;
                        for (java.util.Map.Entry<Integer, java.util.Map<String, String>> e : TradingCards.marketNamesByGame(inv.body).entrySet()) {
                            java.util.Map<String, String> m = all.get(e.getKey());
                            if (m == null) all.put(e.getKey(), e.getValue()); else m.putAll(e.getValue());
                        }
                        next = TradingCards.inventoryNext(inv.body);
                        if (next.isEmpty()) break;
                        Thread.sleep(1500);
                    }
                    for (java.util.Map.Entry<Integer, java.util.Map<String, String>> e : all.entrySet()) TradingCards.saveMarketNames(s, e.getKey(), e.getValue());
                } catch (InterruptedException e) { throw e; } catch (Exception e) { /* the buttons then search instead */ }
                List<Integer> todo = CardStats.toRead(s, System.currentTimeMillis() / 1000);
                int n = 0;
                for (int appid : todo) {
                    if (!reading) break;
                    n++;
                    final String p = "Reading " + n + " of " + todo.size() + "...";
                    SwingUtilities.invokeLater(() -> { progress = p; });
                    Http.Response r = new DesktopHttp().get(TradingCards.pageUrl(id, appid));
                    if (r.code == 429 || r.code == 403) { stop = "Steam asked the app to slow down. Try again later."; break; }
                    if (r.code == 200) {
                        TradingCards.save(s, appid, TradingCards.parse(r.body, System.currentTimeMillis() / 1000));
                        if (n % 5 == 0) SwingUtilities.invokeLater(this::rebuild);
                    }
                    Thread.sleep(1500);
                }
            } catch (InterruptedException e) { /* stopped */ } catch (Exception e) { stop = "Could not read: " + e.getMessage(); }
            final String why = stop;
            SwingUtilities.invokeLater(() -> {
                reading = false;
                progress = why;
                ctx.changed();
            });
        }, "cards-read").start();
    }
}
