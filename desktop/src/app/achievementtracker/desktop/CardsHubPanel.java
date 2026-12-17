package app.achievementtracker.desktop;

import app.achievementtracker.core.CardStats;
import app.achievementtracker.core.Http;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.ThemeMath;
import app.achievementtracker.core.TradingCards;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The Trading cards page: a collection book. Each page is one set (a game's cards, the ones you own in colour and the missing ones faded), two pages are open
 * at a time, and the arrow in the bottom corner of the right page turns forward (the left page's turns back). Views: all sets, only the sets close to done
 * (missing at most two cards), and spare copies (only games where you hold a card twice or more, with a badge showing how many spares). "Read my games"
 * reads the games not read yet, slowly (one every second or two) so Steam does not turn the app away, and it can be stopped at any time.
 */
final class CardsHubPanel extends JPanel {
    private static final String[] SIZES = {"2 x 3", "3 x 3", "4 x 3", "4 x 4"};          // rows x cards per row on a binder page
    private static final String[] SIZE_KEYS = {"2x3", "3x3", "4x3", "4x4"};
    private int rows = 3, cols = 3, perPage = 9, cap = 80;              // the page size; taller pages get smaller cards so they stay readable
    private final JComponent sizeLabel = Look.label("Page size", 12, Look.muted, false);
    private final JComboBox<String> sizeBox = new JComboBox<>(SIZES);
    private final Ctx ctx;
    private String view = "all";
    private boolean spareOnly, collectedOnly;
    private int spread, spreads = 1;
    private final JTextField search = Look.field("", 18, false);
    private final JCheckBox spareBox = new JCheckBox("Spare copies only");
    private final JCheckBox collectedBox = new JCheckBox("Collected only");
    private final JComboBox<String> viewBox = new JComboBox<>(new String[]{"Binder", "List", "Array"});
    private final JComboBox<String> sortBox = new JComboBox<>(new String[]{"Recently played", "Name", "Hours played"});
    private final JComboBox<String> dirBox = new JComboBox<>(new String[]{"Descending", "Ascending"});
    private BufferedImage flipFrom;                     // the book as it was before a page was turned, for the slide
    private int flipDir;
    private JComponent lastBook;
    private String mode = "binder";                       // binder, list or array
    private boolean setting;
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
        mode = ctx.store().pref("cards_mode", "binder");
        if (!mode.equals("list") && !mode.equals("array")) mode = "binder";
        Look.style(viewBox);
        viewBox.setToolTipText("How the cards are shown");
        viewBox.setSelectedIndex(mode.equals("list") ? 1 : mode.equals("array") ? 2 : 0);
        viewBox.addActionListener(e -> {
            if (setting) return;
            mode = viewBox.getSelectedIndex() == 1 ? "list" : viewBox.getSelectedIndex() == 2 ? "array" : "binder";
            ctx.store().setPref("cards_mode", mode);
            spread = 0;
            rebuild();
        });
        applySize(ctx.store().pref("cards_grid", "3x3"));
        Look.style(sizeBox);
        sizeBox.setToolTipText("Rows \u00d7 cards per row on each binder page");
        sizeBox.setSelectedIndex(java.util.Arrays.asList(SIZE_KEYS).indexOf(rows + "x" + cols));
        sizeBox.addActionListener(e -> {
            if (setting) return;
            String key = SIZE_KEYS[Math.max(0, sizeBox.getSelectedIndex())];
            ctx.store().setPref("cards_grid", key);
            applySize(key);
            spread = 0;
            rebuild();
        });
        Look.style(sortBox);
        Look.style(dirBox);
        for (JComboBox<String> bx : java.util.Arrays.asList(viewBox, sizeBox, sortBox, dirBox)) {      // wide enough for the longest choice, so none is cut short
            int w = 0;
            FontMetrics fm = bx.getFontMetrics(bx.getFont());
            for (int i = 0; i < bx.getItemCount(); i++) w = Math.max(w, fm.stringWidth(bx.getItemAt(i)));
            bx.setPreferredSize(new Dimension(w + Math.round(52 * Look.scale), Math.round(34 * Look.scale)));
        }
        sortBox.setToolTipText("What the games are ordered by");
        dirBox.setToolTipText("Descending: the most recent, the most hours or Z to A first. Ascending: the other way round.");
        try {
            sortBox.setSelectedIndex(Math.max(0, Math.min(2, Integer.parseInt(ctx.store().pref("cards_sortkey", "0")))));
            dirBox.setSelectedIndex("1".equals(ctx.store().pref("cards_sortdir", "0")) ? 1 : 0);
        } catch (NumberFormatException e) { sortBox.setSelectedIndex(0); }
        sortBox.addActionListener(e -> {
            if (setting) return;
            setting = true;
            dirBox.setSelectedIndex(sortBox.getSelectedIndex() == 1 ? 1 : 0);      // a name reads best A to Z; dates and hours most first
            setting = false;
            ctx.store().setPref("cards_sortkey", String.valueOf(sortBox.getSelectedIndex()));
            ctx.store().setPref("cards_sortdir", String.valueOf(dirBox.getSelectedIndex()));
            spread = 0;
            rebuild();
        });
        dirBox.addActionListener(e -> {
            if (setting) return;
            ctx.store().setPref("cards_sortdir", String.valueOf(dirBox.getSelectedIndex()));
            spread = 0;
            rebuild();
        });
        spareBox.setOpaque(false);
        spareBox.setFocusPainted(false);
        spareBox.setFont(Look.f(13, false));
        spareBox.setForeground(Look.c(Look.text));
        spareBox.setToolTipText("Only the cards you hold more than once");
        spareBox.addActionListener(e -> { spareOnly = spareBox.isSelected(); spread = 0; rebuild(); });
        collectedBox.setOpaque(false);
        collectedBox.setFocusPainted(false);
        collectedBox.setFont(Look.f(13, false));
        collectedBox.setForeground(Look.c(Look.text));
        collectedBox.setToolTipText("Hide the cards you do not have yet");
        collectedBox.addActionListener(e -> { collectedOnly = collectedBox.isSelected(); spread = 0; rebuild(); });
        for (int cond : new int[]{JComponent.WHEN_IN_FOCUSED_WINDOW, JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT}) {   // Left and Right turn the page
            getInputMap(cond).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0), "bookBack");
            getInputMap(cond).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "bookNext");
        }
        getActionMap().put("bookBack", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { turnKey(-1); } });
        getActionMap().put("bookNext", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { turnKey(1); } });
        rebuild();
    }

    private long lastWheel;
    private double wheelSum;

    /** The mouse wheel over the book turns the page (down goes forward). Over the rest of the page, or by the scroll bar, it still scrolls. */
    private void wheel(JComponent book, java.awt.event.MouseWheelEvent e) {
        long now = System.currentTimeMillis();
        wheelSum += e.getPreciseWheelRotation();
        if (now - lastWheel < 180) { wheelSum = 0; return; }           // one page per flick, not a spin through the whole book
        if (Math.abs(wheelSum) < 1) return;                            // a touchpad sends many small steps
        int d = wheelSum > 0 ? 1 : -1;
        wheelSum = 0;
        lastWheel = now;
        turnTo(spread + d);
    }

    /** Opens the book at another pair of pages, sliding from the old pages to the new ones. */
    private void turnTo(int to) {
        to = Math.max(0, Math.min(spreads - 1, to));
        if (to == spread) return;
        flipFrom = null;
        if (!Look.animOff() && lastBook != null && lastBook.getWidth() > 0 && lastBook.getHeight() > 0 && lastBook.isShowing()) {
            flipFrom = new BufferedImage(lastBook.getWidth(), lastBook.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = flipFrom.createGraphics();
            lastBook.paint(g);
            g.dispose();
        }
        flipDir = to > spread ? 1 : -1;
        spread = to;
        rebuild();
    }

    /** Turns the page from the keyboard, unless the arrow was meant for a text box. */
    private void turnKey(int d) {
        if (KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent) return;
        if (!mode.equals("binder")) return;
        turnTo(spread + d);
    }

    private List<Leaf> leaves(List<CardStats.Row> rows) {
        List<Leaf> out = new ArrayList<>();
        String q = search.getText().trim().toLowerCase();
        List<CardStats.Row> ordered = new ArrayList<>(rows);
        final int key = sortBox.getSelectedIndex(), dir = dirBox.getSelectedIndex() == 1 ? 1 : -1;     // 1 = ascending
        ordered.sort((x, y) -> {
            int c = key == 1 ? x.name.compareToIgnoreCase(y.name) : key == 2 ? Double.compare(x.hours, y.hours) : Long.compare(x.lastPlayed, y.lastPlayed);
            if (c == 0) return x.name.compareToIgnoreCase(y.name) * (key == 1 ? 1 : dir);
            return c * dir;
        });
        for (CardStats.Row r : ordered) {
            if (view.equals("close") && r.missing > 2) continue;
            if (spareOnly && r.spares == 0) continue;
            List<TradingCards.Card> cards = new ArrayList<>();
            boolean byName = q.isEmpty() || r.name.toLowerCase().contains(q);   // a card was searched for: only the cards that match are kept
            for (TradingCards.Card c : r.info.cards) {
                if (spareOnly && c.copies < 2) continue;
                if (collectedOnly && c.copies < 1) continue;
                if (!byName && !c.name.toLowerCase().contains(q)) continue;
                cards.add(c);
            }
            if (cards.isEmpty()) continue;
            int parts = Math.max(1, (cards.size() + perPage - 1) / perPage);
            for (int p = 0; p < parts; p++) {
                Leaf l = new Leaf();
                l.row = r;
                l.part = p;
                l.parts = parts;
                l.cards = cards.subList(p * perPage, Math.min(cards.size(), (p + 1) * perPage));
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

        // every control in one flowing bar: on a wide window they sit in two rows, on a narrow one they wrap instead of being cut off
        JPanel bar = new JPanel(new BadgesPanel.WrapLayout(FlowLayout.LEFT, 8, 6));
        bar.setOpaque(false);
        String[][] defs = {{"all", "All sets"}, {"close", "Close to done"}};
        for (final String[] d : defs) bar.add(Look.button(d[1], view.equals(d[0]), e -> { view = d[0]; spread = 0; rebuild(); }));
        bar.add(group(Look.label("View", 12, Look.muted, false), viewBox));
        JPanel sizeGroup = group(sizeLabel, sizeBox);
        sizeGroup.setVisible(mode.equals("binder"));        // the page size only matters in the binder; a hidden group takes no room
        bar.add(sizeGroup);
        bar.add(group(Look.label("Search", 12, Look.muted, false), search));
        bar.add(group(Look.label("Sort", 12, Look.muted, false), sortBox, dirBox));
        bar.add(group(collectedBox, spareBox));
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(bar, BorderLayout.CENTER);

        JComponent book;
        if (mode.equals("list")) book = listView(s, pages, rows.isEmpty());
        else if (mode.equals("array")) book = arrayView(s, pages, rows.isEmpty());
        else {
            JPanel two = new JPanel(new GridLayout(1, 2, 0, 0));
            two.setOpaque(false);
            final int a = spread * 2;
            two.add(page(s, a < pages.size() ? pages.get(a) : null, a + 1, spread > 0 ? -1 : 0, rows.isEmpty()));
            two.add(page(s, a + 1 < pages.size() ? pages.get(a + 1) : null, a + 2, spread < spreads - 1 ? 1 : 0, false));
            two.addMouseWheelListener(e -> wheel(two, e));
            Flip fl = new Flip(two, flipFrom, flipDir);
            flipFrom = null;
            lastBook = fl;
            book = fl;
        }
        if (!mode.equals("binder")) { lastBook = null; flipFrom = null; }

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
            JPanel grid = new BookGrid(perPage, cols, 0, cap);
            grid.setOpaque(false);
            for (TradingCards.Card c : l.cards) grid.add(CardsTab.cell(c, r.appid, names, false, cap));
            while (grid.getComponentCount() < perPage) grid.add(new Silhouette(cap));      // empty slots, so every page is full
            pg.add(ProfilePanel.wrapClear(grid), BorderLayout.CENTER);
        } else {
            String msg = nothingRead ? "Nothing read yet. Use Read my games: it goes through your Steam games one by one."
                : !search.getText().trim().isEmpty() ? "Nothing matches your search." : spareOnly ? "No more spare copies." : collectedOnly ? "No more collected cards." : view.equals("close") ? "No more sets close to done." : "No more sets.";
            pg.add(Look.wrapped(msg, 13, Look.muted), BorderLayout.CENTER);
        }
        JPanel foot = new JPanel(new BorderLayout());
        foot.setOpaque(false);
        JLabel num = (JLabel) Look.label(String.valueOf(number), 12, Look.muted, false);
        num.setHorizontalAlignment(SwingConstants.CENTER);
        foot.add(num, BorderLayout.CENTER);
        if (turn != 0) {
            JComponent arrow = new Arrow(turn < 0, () -> turnTo(spread + turn));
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

    /** A label and its control kept together, so a wrapping toolbar never separates them. */
    private static JPanel group(JComponent... parts) {
        JPanel g = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        g.setOpaque(false);
        for (JComponent c : parts) g.add(c);
        return g;
    }

    /** Sets rows, cols, perPage and the card size from a saved size ("2x3", "3x3", "4x3", "4x4"); anything else is 3x3. */
    private void applySize(String key) {
        if ("2x3".equals(key)) { rows = 2; cols = 3; cap = 110; }
        else if ("4x3".equals(key)) { rows = 4; cols = 3; cap = 64; }
        else if ("4x4".equals(key)) { rows = 4; cols = 4; cap = 64; }
        else { rows = 3; cols = 3; cap = 80; }
        perPage = rows * cols;
    }

    /** An empty slot on a binder page: the outline of a card with nothing in it. */
    private static final class Silhouette extends JComponent {
        private final int cap;
        Silhouette(int cap) { this.cap = cap; }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int w = getWidth(), cw = Math.min(w - 8, Math.round(cap * Look.scale)), cx = (w - cw) / 2, ph = Math.round(cw * 1.3f);
            Shape clip = new Look.RR(cx, 0, cw, ph, 8, 8);
            g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.6)));
            g.fill(clip);
            g.setColor(Look.c(ThemeMath.mix(Look.card, Look.line, 0.35)));          // the card's picture and name bar, barely there
            int in = Math.round(8 * Look.scale);
            g.fill(new Look.RR(cx + in, in, cw - 2 * in, Math.round(ph * 0.62f), 4, 4));
            g.fill(new Look.RR(cx + in, in + Math.round(ph * 0.62f) + in / 2, cw - 2 * in, Math.round(ph * 0.12f), 4, 4));
            g.setColor(Look.c(ThemeMath.mix(Look.card, Look.line, 0.6)));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
            g.draw(clip);
            g.dispose();
        }
    }

    /** The cards of one page: cols to a row, each row as tall as a card needs at the width the page has. */
    private static final class BookGrid extends JPanel {
        private final int rows, cols, extra, cap;
        private int lastW;
        BookGrid(int cards, int cols, int extra, int cap) {
            super(new GridLayout(0, cols, 8, 8));
            this.cap = cap;
            this.cols = cols;
            this.extra = extra;
            rows = Math.max(1, (cards + cols - 1) / cols);
            addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override public void componentResized(java.awt.event.ComponentEvent e) { if (getWidth() != lastW) { lastW = getWidth(); revalidate(); } }
            });
        }
        @Override public Dimension getPreferredSize() {
            int w = getWidth() > 0 ? getWidth() : Math.round(520 * Look.scale);
            int col = (w - 8 * (cols - 1)) / cols, cw = Math.min(col - 8, Math.round(cap * Look.scale));
            int cell = Math.round(cw * 1.3f) + Math.round(34 * Look.scale) + Math.round(28 * Look.scale) + extra;
            return new Dimension(w, rows * cell + (rows - 1) * 8);
        }
        @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }
    }

    /** The List view: a row for each game with its counts, a progress bar and tags. A click on a row opens the game's set in the binder. */
    private JComponent listView(final Store s, List<Leaf> pages, boolean nothingRead) {
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < pages.size(); i++) {
            final Leaf l = pages.get(i);
            if (!seen.add(l.row.appid)) continue;
            final int at = i;
            final CardStats.Row r = l.row;
            Look.Card tile = new Look.Card(new BorderLayout(14, 0), 12);
            tile.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            JLabel name = (JLabel) Look.label(r.name.isEmpty() ? "Game " + r.appid : r.name, 14, Look.text, true);
            name.setPreferredSize(new Dimension(Math.round(260 * Look.scale), name.getPreferredSize().height));
            tile.add(name, BorderLayout.WEST);
            final double done = r.total == 0 ? 0 : r.owned / (double) r.total;
            JComponent bar = new JComponent() {
                @Override public Dimension getPreferredSize() { return new Dimension(Math.round(160 * Look.scale), Math.round(10 * Look.scale)); }
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    int h = Math.round(8 * Look.scale), y = (getHeight() - h) / 2;
                    g.setColor(Look.c(ThemeMath.mix(Look.card, Look.line, 0.6)));
                    g.fill(new Look.RR(0, y, getWidth(), h, h, h));
                    g.setColor(Look.c(Look.acc));
                    if (done > 0) g.fill(new Look.RR(0, y, Math.max(h, (int) Math.round(getWidth() * done)), h, h, h));
                    g.dispose();
                }
            };
            JPanel mid = new JPanel(new BorderLayout(12, 0));
            mid.setOpaque(false);
            mid.add(Look.label(r.owned + " of " + r.total + " cards", 12, Look.muted, false), BorderLayout.WEST);
            mid.add(bar, BorderLayout.CENTER);
            tile.add(mid, BorderLayout.CENTER);
            JPanel tags = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            tags.setOpaque(false);
            tags.add(Look.label(r.missing > 0 ? r.missing + " missing" : "complete", 12, Look.muted, false));
            if (r.spares > 0) tags.add(Look.label("+" + r.spares + " spare", 12, Look.acc, true));
            if (r.info.drops > 0) tags.add(Look.label(r.info.drops + (r.info.drops == 1 ? " drop left" : " drops left"), 12, Look.muted, false));
            tile.add(tags, BorderLayout.EAST);
            tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            java.awt.event.MouseAdapter open = new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    spread = at / 2;
                    setting = true;
                    viewBox.setSelectedIndex(0);
                    setting = false;
                    mode = "binder";
                    ctx.store().setPref("cards_mode", mode);
                    rebuild();
                }
            };
            for (Component c : new Component[]{tile, name, mid, tags}) c.addMouseListener(open);
            JPanel row = new JPanel(new BorderLayout());
            row.setOpaque(false);
            row.setAlignmentX(LEFT_ALIGNMENT);
            row.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
            row.add(tile, BorderLayout.CENTER);
            list.add(row);
        }
        if (pages.isEmpty()) list.add(Look.wrapped(nothingRead ? "Nothing read yet. Use Read my games: it goes through your Steam games one by one." : !search.getText().trim().isEmpty() ? "Nothing matches your search." : spareOnly ? "No spare copies." : "No sets here.", 13, Look.muted));
        return list;
    }

    /** The Array view: every card of every game in one grid, the game's name under each card. */
    private JComponent arrayView(final Store s, List<Leaf> pages, boolean nothingRead) {
        final int cols = 6;
        int n = 0;
        for (Leaf l : pages) n += l.cards.size();
        if (n == 0) return Look.wrapped(nothingRead ? "Nothing read yet. Use Read my games: it goes through your Steam games one by one." : !search.getText().trim().isEmpty() ? "Nothing matches your search." : spareOnly ? "No spare copies." : "No cards here.", 13, Look.muted);
        JPanel grid = new BookGrid(n, cols, Math.round(20 * Look.scale), 120);
        grid.setOpaque(false);
        for (Leaf l : pages) {
            java.util.Map<String, String> names = TradingCards.loadMarketNames(s, l.row.appid);
            for (TradingCards.Card c : l.cards) {
                JPanel cell = new JPanel(new BorderLayout(0, 0));
                cell.setOpaque(false);
                cell.add(CardsTab.cell(c, l.row.appid, names, false), BorderLayout.CENTER);
                JLabel gl = (JLabel) Look.label(l.row.name, 11, Look.muted, false);
                gl.setHorizontalAlignment(SwingConstants.CENTER);
                gl.setToolTipText(l.row.name);
                cell.add(gl, BorderLayout.SOUTH);
                grid.add(cell);
            }
        }
        while (grid.getComponentCount() % cols != 0) { JPanel pad = new JPanel(); pad.setOpaque(false); grid.add(pad); }
        return grid;
    }

    /** The page-turn button in a bottom corner. It is drawn like the theme's buttons (round or square, flat, bevelled, outlined...), with an arrow in the theme's button colour. */
    private static final class Arrow extends JComponent {
        private final boolean back;
        private boolean hover, down;
        Arrow(boolean back, final Runnable go) {
            this.back = back;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(back ? "Previous page" : "Next page");
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (SwingUtilities.isLeftMouseButton(e)) go.run(); }
                @Override public void mousePressed(java.awt.event.MouseEvent e) { down = true; repaint(); }
                @Override public void mouseReleased(java.awt.event.MouseEvent e) { down = false; repaint(); }
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(java.awt.event.MouseEvent e) { hover = false; down = false; repaint(); }
            });
        }
        @Override public Dimension getPreferredSize() { int d = Math.round(36 * Look.scale); return new Dimension(d + 8, d); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int bw = Math.round(36 * Look.scale), bh = Math.min(bw, getHeight()), bx = (getWidth() - bw) / 2, by = (getHeight() - bh) / 2;
            Graphics2D b = (Graphics2D) g.create(bx, by, bw, bh);
            Look.buttonBody(b, bw, bh, Look.chip, down, hover && Look.motionOn("hover"), true);
            b.dispose();
            String st = Look.skin == null ? "flat" : Look.skin.buttons;
            boolean inverted = ("text".equals(st) || "outline".equals(st)) && (hover || down);
            int fg = ("text".equals(st) || "outline".equals(st)) ? (inverted ? Look.bg : (Look.onChip >= 0 ? Look.onChip : Look.text)) : (Look.onChip >= 0 ? Look.onChip : Look.text);
            if ("outline".equals(st) && inverted) fg = Look.text;
            g.setColor(Look.c(fg));
            g.setStroke(new BasicStroke(Math.max(2f, 2f * Look.scale), BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
            float cx = bx + bw / 2f, cy = by + bh / 2f, h = bh * 0.2f, w = bh * 0.12f, dir = back ? -1 : 1;
            g.draw(new java.awt.geom.Path2D.Float() {{ moveTo(cx - dir * w, cy - h); lineTo(cx + dir * w, cy); lineTo(cx - dir * w, cy + h); }});
            g.dispose();
        }
    }

    /** The two open pages. When the page has just been turned it slides the old pages out and the new ones in. */
    private static final class Flip extends JPanel {
        private final BufferedImage from;
        private final int dir;
        private float t;
        private boolean running;
        Flip(JComponent book, BufferedImage from, int dir) {
            super(new BorderLayout());
            setOpaque(false);
            add(book, BorderLayout.CENTER);
            this.from = from;
            this.dir = dir;
            running = from != null;
        }
        @Override public void addNotify() {
            super.addNotify();
            if (!running) return;
            final long t0 = System.currentTimeMillis();
            new Timer(15, e -> {
                float u = Math.min(1f, (System.currentTimeMillis() - t0) / 260f);
                t = 1 - (1 - u) * (1 - u) * (1 - u);                                // eased out
                if (u >= 1f) { running = false; ((Timer) e.getSource()).stop(); }
                repaint();
            }).start();
        }
        @Override public void paint(Graphics g0) {
            if (!running || from == null) { super.paint(g0); return; }
            Graphics2D g = (Graphics2D) g0.create();
            int w = getWidth(), h = getHeight();
            g.clipRect(0, 0, w, h);
            g.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, 1f - t)));
            g.drawImage(from, -dir * Math.round(w * t), 0, null);                 // the old pages leave
            g.setComposite(AlphaComposite.SrcOver);
            g.translate(dir * Math.round(w * (1 - t)), 0);                        // the new ones come in from the side the page was turned towards
            super.paint(g);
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
