package app.achievementtracker.desktop;

import app.achievementtracker.core.CardStats;
import app.achievementtracker.core.Http;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.ThemeMath;
import app.achievementtracker.core.TradingCards;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * The Trading cards page: a collection book. Each page is one set (a game's cards, the ones you own in colour and the missing ones faded), two pages are open
 * at a time, and the arrow in the bottom corner of the right page turns forward (the left page's turns back). Views: all sets, only the sets close to done
 * (missing at most two cards), and spare copies (only games where you hold a card twice or more, with a badge showing how many spares). "Read my games"
 * reads the games not read yet, slowly (one every second or two) so Steam does not turn the app away, and it can be stopped at any time.
 */
final class CardsHubPanel extends JPanel {
    private static final int PER_PAGE = 8, COLS = 4;
    private final Ctx ctx;
    private String view = "all";
    private boolean spareOnly;
    private int spread, spreads = 1;
    private final JTextField search = Look.field("", 18, false);
    private final JCheckBox spareBox = new JCheckBox("Spare copies only");
    private volatile boolean reading;
    private volatile String progress = "";

    /** One page of the book: a game and the cards on it (a long set carries on over the next page). */
    private static final class Leaf {
        CardStats.Row row;
        List<TradingCards.Card> cards;
        int part, parts;
    }

    CardsHubPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        search.setToolTipText("Find a game or a card by name");
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void go() { spread = 0; rebuild(); }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { go(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { go(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { go(); }
        });
        spareBox.setOpaque(false);
        spareBox.setFocusPainted(false);
        spareBox.setFont(Look.f(13, false));
        spareBox.setForeground(Look.c(Look.text));
        spareBox.setToolTipText("Only games where you hold a card more than once, and dim the cards you hold just once");
        spareBox.addActionListener(e -> { spareOnly = spareBox.isSelected(); spread = 0; rebuild(); });
        for (int cond : new int[]{JComponent.WHEN_IN_FOCUSED_WINDOW, JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT}) {   // Left and Right turn the page
            getInputMap(cond).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0), "bookBack");
            getInputMap(cond).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "bookNext");
        }
        getActionMap().put("bookBack", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { turnKey(-1); } });
        getActionMap().put("bookNext", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { turnKey(1); } });
        rebuild();
    }

    /** Turns the page from the keyboard, unless the arrow was meant for a text box. */
    private void turnKey(int d) {
        if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent) return;
        int to = Math.max(0, Math.min(spreads - 1, spread + d));
        if (to != spread) { spread = to; rebuild(); }
    }

    private List<Leaf> leaves(List<CardStats.Row> rows) {
        List<Leaf> out = new ArrayList<>();
        String q = search.getText().trim().toLowerCase();
        for (CardStats.Row r : rows) {
            if (view.equals("close") && r.missing > 2) continue;
            if (spareOnly && r.spares == 0) continue;
            List<TradingCards.Card> cards = r.info.cards;
            if (!q.isEmpty() && !r.name.toLowerCase().contains(q)) {      // a card was searched for: the page keeps only the cards that match
                cards = new ArrayList<>();
                for (TradingCards.Card c : r.info.cards) if (c.name.toLowerCase().contains(q)) cards.add(c);
                if (cards.isEmpty()) continue;
            }
            int parts = Math.max(1, (cards.size() + PER_PAGE - 1) / PER_PAGE);
            for (int p = 0; p < parts; p++) {
                Leaf l = new Leaf();
                l.row = r;
                l.part = p;
                l.parts = parts;
                l.cards = cards.subList(p * PER_PAGE, Math.min(cards.size(), (p + 1) * PER_PAGE));
                out.add(l);
            }
        }
        return out;
    }

    void rebuild() {
        removeAll();
        final Store s = ctx.store();
        final List<CardStats.Row> rows = CardStats.rows(s);
        int[] sm = CardStats.summary(rows);
        final int left = CardStats.toRead(s, ctx.now()).size();
        final List<Leaf> pages = leaves(rows);
        spreads = Math.max(1, (pages.size() + 1) / 2);
        final boolean typing = search.hasFocus();
        if (spread >= spreads) spread = spreads - 1;
        if (spread < 0) spread = 0;

        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        java.util.Set<Integer> shown = new java.util.HashSet<>();
        for (Leaf l : pages) shown.add(l.row.appid);
        int hidden = rows.size() - shown.size();
        String line = rows.isEmpty() ? "Read your games to fill the book."
            : sm[1] + " of " + sm[2] + " cards  \u00B7  " + sm[3] + " sets done  \u00B7  " + sm[4] + " spare  \u00B7  " + sm[5] + " drops to come"
              + (hidden > 0 ? "  \u00B7  " + hidden + " hidden" : "");
        head.add(Look.label(line, 13, Look.muted, false), BorderLayout.CENTER);
        JPanel acts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acts.setOpaque(false);
        if (!progress.isEmpty()) acts.add(Look.label(progress, 12, Look.muted, false));
        if (reading) acts.add(Look.button("Stop", false, e -> { reading = false; }));
        else acts.add(Look.button(left > 0 ? "Read my games (" + left + ")" : "Read again", false, e -> startReading()));
        head.add(acts, BorderLayout.EAST);

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        String[][] defs = {{"all", "All sets"}, {"close", "Close to done"}};
        for (final String[] d : defs) chips.add(Look.button(d[1], view.equals(d[0]), e -> { view = d[0]; spread = 0; rebuild(); }));
        chips.add(spareBox);
        JPanel find = new JPanel(new BorderLayout(6, 0));
        find.setOpaque(false);
        find.add(Look.label("Search", 12, Look.muted, false), BorderLayout.WEST);
        find.add(search, BorderLayout.CENTER);
        JPanel row2 = new JPanel(new BorderLayout(10, 0));
        row2.setOpaque(false);
        row2.add(chips, BorderLayout.CENTER);
        row2.add(find, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(row2, BorderLayout.CENTER);

        JPanel book = new JPanel(new GridLayout(1, 2, 0, 0));
        book.setOpaque(false);
        final int a = spread * 2;
        book.add(page(s, a < pages.size() ? pages.get(a) : null, a + 1, spread > 0 ? -1 : 0, rows.isEmpty()));
        book.add(page(s, a + 1 < pages.size() ? pages.get(a + 1) : null, a + 2, spread < spreads - 1 ? 1 : 0, false));

        JPanel col = new JPanel(new BorderLayout(0, 12));
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));
        col.add(top, BorderLayout.NORTH);
        col.add(book, BorderLayout.CENTER);
        JPanel hold = new JPanel(new BorderLayout());
        hold.setOpaque(false);
        hold.add(col, BorderLayout.NORTH);
        add(Look.scroll(ProfilePanel.wrapTop(hold)), BorderLayout.CENTER);
        revalidate();
        repaint();
        if (typing) SwingUtilities.invokeLater(() -> search.requestFocusInWindow());
    }

    /** One page. turn is -1 for a back arrow (bottom left), 1 for a forward arrow (bottom right), 0 for none. */
    private JComponent page(final Store s, final Leaf l, int number, final int turn, boolean nothingRead) {
        final boolean left = turn <= 0 && number % 2 == 1;
        Look.Card pg = new Look.Card(new BorderLayout(0, 8), 14);
        pg.setBorder(BorderFactory.createEmptyBorder(8, 10, 6, 10));
        if (l != null) {
            final CardStats.Row r = l.row;
            JPanel top = new JPanel(new BorderLayout(0, 2));
            top.setOpaque(false);
            JLabel name = (JLabel) Look.label((r.name.isEmpty() ? "Game " + r.appid : r.name) + (l.parts > 1 ? "  (" + (l.part + 1) + " of " + l.parts + ")" : ""), 15, Look.text, true);
            name.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            name.setToolTipText("Open the game");
            name.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { GameInfo.show(ctx, r.appid, "steam"); } });
            String sub = spareOnly ? r.spares + (r.spares == 1 ? " spare copy" : " spare copies") + " to trade"
                : r.owned + " of " + r.total + " cards" + (r.missing > 0 ? "  \u00B7  " + r.missing + " missing" : "  \u00B7  complete")
                  + (r.info.drops > 0 ? "  \u00B7  " + r.info.drops + (r.info.drops == 1 ? " drop left" : " drops left") : "");
            top.add(name, BorderLayout.NORTH);
            top.add(Look.label(sub, 12, Look.muted, false), BorderLayout.CENTER);
            pg.add(top, BorderLayout.NORTH);
            java.util.Map<String, String> names = TradingCards.loadMarketNames(s, r.appid);
            JPanel grid = new BookGrid(l.cards.size());
            grid.setOpaque(false);
            for (TradingCards.Card c : l.cards) grid.add(CardsTab.cell(c, r.appid, names, spareOnly));
            while (grid.getComponentCount() % COLS != 0) { JPanel pad = new JPanel(); pad.setOpaque(false); grid.add(pad); }
            pg.add(ProfilePanel.wrapClear(grid), BorderLayout.CENTER);
        } else {
            String msg = nothingRead ? "Nothing read yet. Use Read my games: it goes through your Steam games one by one."
                : !search.getText().trim().isEmpty() ? "Nothing matches your search." : spareOnly ? "No more spare copies." : view.equals("close") ? "No more sets close to done." : "No more sets.";
            pg.add(Look.wrapped(msg, 13, Look.muted), BorderLayout.CENTER);
        }
        JPanel foot = new JPanel(new BorderLayout());
        foot.setOpaque(false);
        JLabel num = (JLabel) Look.label(String.valueOf(number), 12, Look.muted, false);
        num.setHorizontalAlignment(SwingConstants.CENTER);
        foot.add(num, BorderLayout.CENTER);
        if (turn != 0) {
            JComponent arrow = new Arrow(turn < 0, () -> { spread += turn; rebuild(); });
            foot.add(arrow, turn < 0 ? BorderLayout.WEST : BorderLayout.EAST);
        } else {
            JPanel gap = new JPanel();
            gap.setOpaque(false);
            gap.setPreferredSize(new Dimension(Math.round(34 * Look.scale), Math.round(34 * Look.scale)));
            foot.add(gap, left ? BorderLayout.WEST : BorderLayout.EAST);
        }
        pg.add(foot, BorderLayout.SOUTH);
        return pg;
    }

    /** The cards of one page: COLS to a row, each row as tall as a card needs at the width the page has. */
    private static final class BookGrid extends JPanel {
        private final int rows;
        private int lastW;
        BookGrid(int cards) {
            super(new GridLayout(0, COLS, 8, 8));
            rows = Math.max(1, (cards + COLS - 1) / COLS);
            addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override public void componentResized(java.awt.event.ComponentEvent e) { if (getWidth() != lastW) { lastW = getWidth(); revalidate(); } }
            });
        }
        @Override public Dimension getPreferredSize() {
            int w = getWidth() > 0 ? getWidth() : Math.round(520 * Look.scale);
            int col = (w - 8 * (COLS - 1)) / COLS, cw = Math.min(col - 8, Math.round(120 * Look.scale));
            int cell = Math.round(cw * 1.3f) + Math.round(34 * Look.scale) + Math.round(28 * Look.scale);
            return new Dimension(w, rows * cell + (rows - 1) * 8);
        }
        @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }
    }

    /** The round page-turn button in a bottom corner. */
    private static final class Arrow extends JComponent {
        private final boolean back;
        private boolean hover;
        Arrow(boolean back, final Runnable go) {
            this.back = back;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(back ? "Previous page" : "Next page");
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) { go.run(); }
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(java.awt.event.MouseEvent e) { hover = false; repaint(); }
            });
        }
        @Override public Dimension getPreferredSize() { int d = Math.round(34 * Look.scale); return new Dimension(d, d); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int d = Math.min(getWidth(), getHeight()) - 2, x = (getWidth() - d) / 2, y = (getHeight() - d) / 2;
            g.setColor(Look.c(hover ? Look.acc : ThemeMath.mix(Look.card, Look.line, 0.5)));
            g.fillOval(x, y, d, d);
            g.setColor(hover ? Color.WHITE : Look.c(Look.text));
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            float cx = x + d / 2f, cy = y + d / 2f, h = d * 0.2f, w = d * 0.12f;
            float dir = back ? -1 : 1;
            g.draw(new java.awt.geom.Path2D.Float() {{ moveTo(cx - dir * w, cy - h); lineTo(cx + dir * w, cy); lineTo(cx - dir * w, cy + h); }});
            g.dispose();
        }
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
