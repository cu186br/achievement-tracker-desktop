package app.achievementtracker.desktop;

import app.achievementtracker.core.GridData;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;
import app.achievementtracker.core.RaClient;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Your games as banner cards in a grid. It is built on a JList, which only draws the cards you can see,
 * so a list of any size stays quick. Steam cards show the status as a small coloured dot and collected / total
 * in the top right; To buy cards show the title and the app id.
 */
final class CardList extends JPanel {
    private final String kind;               // steam | buy
    private final Store store;
    private final IntConsumer onOpen;
    private GridData view;
    private final JList<GridData.Row> list = new JList<GridData.Row>() {
        @Override public String getToolTipText(MouseEvent e) { return statusTip(e.getPoint()); }
        @Override public JToolTip createToolTip() { return new StatusTip(); }
    };

    /** The status pop-up: a coloured dot, the status in bold and what it means in a softer line. Text is "STATUS|meaning". */
    private final class StatusTip extends JToolTip {
        StatusTip() { setOpaque(false); setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14)); }

        private String[] parts() {
            String t = getTipText() == null ? "" : getTipText();
            int i = t.indexOf('|');
            return i < 0 ? new String[]{t, ""} : new String[]{t.substring(0, i), t.substring(i + 1)};
        }

        @Override public Dimension getPreferredSize() {
            String[] p = parts();
            FontMetrics a = getFontMetrics(Look.f(13, true)), b = getFontMetrics(Look.f(11, false));
            Insets in = getInsets();
            int w = 20 + a.stringWidth(p[0]);
            if (!p[1].isEmpty()) w = Math.max(w, b.stringWidth(p[1]));
            int h = a.getHeight() + (p[1].isEmpty() ? 0 : b.getHeight() + 3);
            return new Dimension(w + in.left + in.right, h + in.top + in.bottom);
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g.setColor(Look.c(ThemeMath.mix(Look.card, Look.text, 0.06)));
            g.fill(new Look.RR(0, 0, w, h, 12, 12));
            g.setColor(Look.c(ThemeMath.mix(Look.card, Look.text, 0.28)));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Look.RR(0.5f, 0.5f, w - 1, h - 1, 12, 12));
            String[] p = parts();
            Insets in = getInsets();
            String hex = statusColours.get(p[0].toUpperCase(java.util.Locale.ROOT));
            g.setFont(Look.f(13, true));
            FontMetrics a = g.getFontMetrics();
            int y = in.top + a.getAscent();
            if (hex != null) { g.setColor(Look.c(hex)); g.fillOval(in.left, y - 10, 10, 10); }
            g.setColor(Look.c(Look.text));
            g.drawString(p[0], in.left + 18, y);
            if (!p[1].isEmpty()) {
                g.setFont(Look.f(11, false));
                g.setColor(Look.c(Look.muted));
                g.drawString(p[1], in.left, y + 3 + g.getFontMetrics().getHeight());
            }
            g.dispose();
        }
    }

    /** Hovering the coloured status dot on a Steam card spells the status out. */
    private String statusTip(Point p) {
        if (!kind.equals("steam") || view == null || statusCol < 0) return null;
        int i = list.locationToIndex(p);
        Rectangle b = i < 0 ? null : list.getCellBounds(i, i);
        if (b == null || i >= view.rows.size()) return null;
        int lx = p.x - (b.x + GAP / 2), ly = p.y - (b.y + GAP / 2);          // inside the card
        if (lx < 6 || lx > 36 || ly < 6 || ly > 36) return null;
        String st = view.text(view.rows.get(i), statusCol).toUpperCase(java.util.Locale.ROOT);
        if (!statusColours.containsKey(st)) return null;
        String what = st.equals("BACKLOG") ? "not started yet" : st.equals("ACTIVE") ? "played recently" : st.equals("IDLE") ? "not played for a while" : st.equals("COMPLETED") ? "every achievement collected" : "";
        return st.charAt(0) + st.substring(1).toLowerCase(java.util.Locale.ROOT) + "|" + (what.isEmpty() ? "" : what.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + what.substring(1));
    }
    private final JScrollPane scroll;
    private int statusCol = -1, nameCol = -1;
    private int sortShown = -1;
    /** The column the list is sorted by; its value is shown on each card (Hours, Last played ...). -1 for none. */
    void setSortColumn(int c) { if (c != sortShown) { sortShown = c; CARDS.clear(); repaint(); } }
    private Map<String, String> statusColours;
    private java.util.Map<Integer, app.achievementtracker.core.Prices.Info> prices = new java.util.HashMap<>();
    private int cardW = 270, cardH = 126, minW = 270;
    private int GAP = 12;
    private static final java.time.format.DateTimeFormatter DONE_DAY = java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy");
    private boolean compact;
    private Runnable onChange;
    private java.util.Set<Integer> pins = new java.util.HashSet<>();
    private java.util.Set<Integer> favs = new java.util.HashSet<>();
    void setOnChange(Runnable r) { onChange = r; }
    void setOnPin(Runnable r) { sheet.onPin = r; }
    private boolean listMode, sheetMode;
    private final JPanel deck = new JPanel(new CardLayout());
    private final SheetView sheet;
    private final javax.swing.Timer repaintSoon;
    /** Called from a loader thread: schedules one redraw per ~90 ms window (never pushed back), on the UI thread. */
    private void pictureArrived() {
        if (!repaintSoon.isRunning()) javax.swing.SwingUtilities.invokeLater(() -> { if (!repaintSoon.isRunning()) repaintSoon.start(); });
    }

    CardList(String kind, Store store, IntConsumer onOpen) {
        super(new BorderLayout());
        this.kind = kind;
        this.store = store;
        this.onOpen = onOpen;
        setOpaque(false);
        try { minW = Integer.parseInt(store.pref("card_w", "270")); } catch (NumberFormatException e) { minW = 270; }
        listMode = "list".equals(store.pref("view_mode", "grid"));
        sheetMode = "sheet".equals(store.pref("view_mode", "grid"));
        list.setBackground(Look.c(Look.bg));
        list.setOpaque(true);
        list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        list.setVisibleRowCount(-1);
        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.setCellRenderer(new Cell());
        list.setFocusable(true);
        list.setToolTipText("");
        scroll = Look.scroll(list);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sheet = new SheetView(kind, store, onOpen);
        deck.setOpaque(false);
        deck.add(scroll, "cards");
        deck.add(sheet, "sheet");
        add(deck, BorderLayout.CENTER);
        ((CardLayout) deck.getLayout()).show(deck, sheetMode ? "sheet" : "cards");
        repaintSoon = new javax.swing.Timer(90, e -> list.repaint());      // pictures arrive one by one; redraw in bunches
        repaintSoon.setRepeats(false);
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { fit(); }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() != 2 || onOpen == null) return;
                int i = list.locationToIndex(e.getPoint());
                if (i >= 0 && list.getCellBounds(i, i).contains(e.getPoint())) onOpen.accept(view.rows.get(i).key);
            }
        });
        MouseAdapter follow = new MouseAdapter() {
            private void at(Point p) {
                int i = list.locationToIndex(p);
                if (i >= 0 && !list.getCellBounds(i, i).contains(p)) i = -1;
                if (view != null && i >= view.rows.size()) i = -1;
                if (i == hoverIdx) return;
                int old = hoverIdx;
                hoverIdx = i;
                if (old >= 0) { Rectangle r = list.getCellBounds(old, old); if (r != null) list.repaint(r); }
                if (i >= 0) { Rectangle r = list.getCellBounds(i, i); if (r != null) list.repaint(r); }
                if (old >= 0 != i >= 0) list.repaint();          // the selected cards light up or go dark as the mouse leaves or enters the cards
            }
            @Override public void mouseMoved(MouseEvent e) { at(e.getPoint()); }
            @Override public void mouseDragged(MouseEvent e) { at(e.getPoint()); }
            @Override public void mouseExited(MouseEvent e) { at(new Point(-1, -1)); }
        };
        list.addMouseMotionListener(follow);
        list.addMouseListener(follow);
        list.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { popup(e); }
            @Override public void mouseReleased(MouseEvent e) { popup(e); }
        });
        list.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER && onOpen != null && list.getSelectedIndex() >= 0) onOpen.accept(view.rows.get(list.getSelectedIndex()).key);
            }
        });
    }

    /** Keeps your place in the list while the rows change (a search, a sort, an update). */
    void load(GridData data) {
        Point pos = scroll.getViewport().getViewPosition();
        CARDS.clear();
        view = data;
        sheet.load(data);
        statusColours = Look.statusColours(store);
        pins = app.achievementtracker.core.Extras.pins(store);
        favs = kind.equals("buy") ? new java.util.HashSet<Integer>() : app.achievementtracker.core.Favourites.keys(store, kind);
        if (kind.equals("buy")) prices = app.achievementtracker.core.Prices.load(store);
        statusCol = nameCol = -1;
        for (int i = 0; i < data.cols.size(); i++) {
            if (data.cols.get(i).id.equals("status")) statusCol = i;
            if (data.cols.get(i).id.equals("name")) nameCol = i;
        }
        list.setModel(new AbstractListModel<GridData.Row>() {
            public int getSize() { return view.rows.size(); }
            public GridData.Row getElementAt(int i) { return view.rows.get(i); }
        });
        fit();
        SwingUtilities.invokeLater(() -> { scroll.getViewport().setViewPosition(pos); scroll.getViewport().revalidate(); scroll.repaint(); });
        java.util.List<String> urls = new java.util.ArrayList<>();       // load every picture in the background, in list order
        for (GridData.Row r : data.rows) {
            if (kind.equals("retro")) {
                RetroGame g = store.retroGame(r.key);
                if (g != null) { if (!listMode) urls.add(!g.banner.isEmpty() ? RaClient.mediaUrl(g.banner) : RaClient.mediaUrl(g.icon)); urls.add(RaClient.mediaUrl(g.icon)); }
            } else if (r.key > 0) urls.add(SteamClient.bannerUrls(r.key)[0]);
        }
        Images.prefetch(urls);
    }

    /** grid | list | sheet. */
    void setViewMode(String mode) {
        listMode = "list".equals(mode);
        sheetMode = "sheet".equals(mode);
        ((CardLayout) deck.getLayout()).show(deck, sheetMode ? "sheet" : "cards");
        fit();
    }

    /** How wide cards try to be (the grid fits as many as it can). */
    void setMinWidth(int px) {
        minW = Math.max(150, Math.min(600, px));
        fit();
    }

    private int hoverIdx = -1;

    /** Finished card pictures by game, newest used last; emptied whenever anything that changes how a card looks changes. */
    private int maxCards = 300;       // kept to about 48 MB of pictures, however big the cards are
    private final java.util.Map<Integer, BufferedImage> CARDS = new java.util.LinkedHashMap<Integer, BufferedImage>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<Integer, BufferedImage> e) { return size() > maxCards; }
    };

    /** The rows you selected (their keys). */
    int[] selectedKeys() {
        int[] idx = list.getSelectedIndices();
        int[] out = new int[idx.length];
        for (int i = 0; i < idx.length; i++) out[i] = view.rows.get(idx[i]).key;
        return out;
    }

    /** A small red heart on a dark disc, for favourites. */
    private static void heart(Graphics2D g, int cx, int cy, int r) {
        g.setColor(new Color(0, 0, 0, 120));
        g.fillOval(cx - r - 3, cy - r - 3, 2 * r + 6, 2 * r + 6);
        java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
        double s = r * 1.05;
        p.moveTo(cx, cy + s * 0.85);
        p.curveTo(cx - s * 1.25, cy + s * 0.05, cx - s * 0.95, cy - s * 0.95, cx, cy - s * 0.35);
        p.curveTo(cx + s * 0.95, cy - s * 0.95, cx + s * 1.25, cy + s * 0.05, cx, cy + s * 0.85);
        p.closePath();
        g.setColor(new Color(Look.sem(0xff5d73)));
        g.fill(p);
    }

    private static void star(Graphics2D g, int cx, int cy, int r) {
        Polygon p = new Polygon();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5, rr = i % 2 == 0 ? r : r * 0.42;
            p.addPoint((int) Math.round(cx + Math.cos(a) * rr), (int) Math.round(cy + Math.sin(a) * rr));
        }
        g.setColor(new Color(0, 0, 0, 120));
        g.fillOval(cx - r - 3, cy - r - 3, 2 * r + 6, 2 * r + 6);
        g.setColor(new Color(Look.sem(0xffd54a)));
        g.fillPolygon(p);
    }

    /** The right-click menu of a game: open its details, play it (Steam or the emulator), open its pages online, favourites and pins. */
    private void popup(MouseEvent e) {
        if (!e.isPopupTrigger() || view == null) return;
        int i = list.locationToIndex(e.getPoint());
        if (i < 0 || !list.getCellBounds(i, i).contains(e.getPoint())) return;
        if (!list.isSelectedIndex(i)) list.setSelectedIndex(i);
        final GridData.Row row = view.rows.get(i);
        String nm = nameCol >= 0 && nameCol < row.v.length && row.v[nameCol] != null ? String.valueOf(row.v[nameCol]) : "";
        final String name = nm;
        JPopupMenu m = Look.popup();
        if (onOpen != null) menu(m, kind.equals("buy") ? "Store overview" : "Open details", x -> onOpen.accept(row.key));
        if (kind.equals("retro")) menu(m, "Open on RetroAchievements", x -> browse("https://retroachievements.org/game/" + row.key));
        if (kind.equals("retro")) {
            final app.achievementtracker.core.Models.RetroGame pg = store.retroGame(row.key);
            menu(m, Emu.running(row.key) ? "Running in the emulator" : "Play in emulator", x -> Emu.play(Sheet.frameOf(this), store, row.key, name, pg == null ? "" : pg.console, onChange));
        }
        else {
            menu(m, "Play in Steam", x -> SteamLink.play(this, row.key));
            Look.menuSeparator(m);
            menu(m, "Open Steam store page", x -> SteamLink.openStore(row.key));
            menu(m, "Open Steam community page", x -> SteamLink.openCommunity(row.key));
        }
        if (!kind.equals("buy")) {
            Look.menuSeparator(m);
            menu(m, app.achievementtracker.core.Favourites.is(store, kind, row.key) ? "Remove from favourites" : "Add to favourites", x -> { app.achievementtracker.core.Favourites.toggle(store, kind, row.key); if (onChange != null) onChange.run(); });
        }
        if (!kind.equals("retro")) {
            if (kind.equals("buy")) {                               // pinning is only for the To buy list; the library tabs use favourites instead
                Look.menuSeparator(m);
                menu(m, pins.contains(row.key) ? "Unpin" : "Pin to the top", x -> { app.achievementtracker.core.Extras.togglePin(store, row.key); if (onChange != null) onChange.run(); });
            }
        }
        if (PlayedHours.allowed(store, kind, row.key)) {
            Look.menuSeparator(m);
            menu(m, "Set played hours...", x -> { if (PlayedHours.edit(this, store, kind, row.key, name) && onChange != null) onChange.run(); });
        }
        Look.menuSeparator(m);
        menu(m, "Copy name", x -> copy(name));
        if (!kind.equals("retro")) menu(m, "Copy app id", x -> copy(String.valueOf(row.key)));
        if (kind.equals("steam")) {
            Look.menuSeparator(m);
            final boolean steamHid = app.achievementtracker.core.ListHidden.get(store, "steam_hidden").contains(row.key);
            menu(m, steamHid ? "Unhide from the Steam list" : "Hide from the Steam list", x -> { app.achievementtracker.core.ListHidden.set(store, "steam_hidden", row.key, !steamHid); if (onChange != null) onChange.run(); });
        }
        if (kind.equals("buy")) {
            Look.menuSeparator(m);
            final boolean isHidden = app.achievementtracker.core.BuyHidden.get(store).contains(row.key);
            menu(m, isHidden ? "Unhide (sale posts on again)" : "Hide (no sale posts)", x -> { app.achievementtracker.core.BuyHidden.set(store, row.key, !isHidden); if (onChange != null) onChange.run(); });
            final int[] gone = selectedKeys();                  // every selected game goes, not just the one clicked
            menu(m, gone.length > 1 ? "Remove " + gone.length + " selected from To buy" : "Remove from To buy", x -> {
                if (!Sheet.confirm(this, gone.length > 1 ? "Remove " + gone.length + " games from your To buy list?" : "Remove " + name + " from your To buy list?", "Remove", "Remove")) return;
                for (int key : gone) store.deleteBuy(key);
                if (onChange != null) onChange.run();
            });
        }
        if (kind.equals("steam") && app.achievementtracker.core.Shared.is(store, row.key)) {
            Look.menuSeparator(m);
            menu(m, "Remove this shared game", x -> {
                if (!Sheet.confirm(this, "Remove " + name + " from the app? It is a shared game, so it is only in the app because you added it.", "Remove", "Remove")) return;
                store.deleteGame(row.key);
                app.achievementtracker.core.Shared.remove(store, row.key);
                app.achievementtracker.core.Earned.forget(store, row.key);
                if (onChange != null) onChange.run();
            });
        }
        m.show(list, e.getX(), e.getY());
    }

    /** "  (60%)" after the count when the setting is on. Rounded down, so a game that is not finished never reads 100%. */
    private String pct(int got, int total) {
        if (total <= 0 || "0".equals(store.pref("card_pct", "1"))) return "";
        return "  \u00b7  " + (int) Math.floor(100.0 * got / total) + "%";
    }

    private static void menu(JPopupMenu m, String t, java.awt.event.ActionListener l) {
        Look.menuItem(m, t, l);
    }

    private static void copy(String t) {
        try { java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(t), null); } catch (Exception ex) { /* no clipboard */ }
    }

    private static void browse(String url) {
        try { java.awt.Desktop.getDesktop().browse(new java.net.URI(url)); } catch (Exception ex) { /* no browser */ }
    }

    private void fit() {
        CARDS.clear();
        compact = "1".equals(store.pref("compact", "0"));
        GAP = compact ? 6 : 12;
        int w = scroll.getViewport().getWidth();
        if (w <= 0) w = 900;
        int mw = compact ? Math.round(minW * 0.72f) : minW;          // compact cards are narrower, so more of them fit on a row
        int cols = listMode ? 1 : Math.max(1, (w - GAP) / (mw + GAP));
        cardW = (w - GAP) / cols - GAP;
        cardH = listMode ? Math.round((compact ? 50 : 68) * Look.scale) : Math.round(cardW / (compact ? 2.6f : 2.14f));                // the shape of a Steam banner
        maxCards = (int) Math.max(40, Math.min(600, 48_000_000L / Math.max(1, 4L * (cardW + GAP) * (cardH + GAP))));
        list.setFixedCellWidth(cardW + GAP);
        list.setFixedCellHeight(cardH + GAP);
        list.revalidate();
        list.repaint();
    }

    @Override public String getToolTipText() { return null; }

    // ---- one card -------------------------------------------------------------------------------

    private final class Cell extends JComponent implements ListCellRenderer<GridData.Row> {
        GridData.Row row;
        boolean selected;

        boolean hover;

        @Override public Component getListCellRendererComponent(JList<? extends GridData.Row> l, GridData.Row r, int i, boolean sel, boolean foc) {
            row = r;
            selected = sel;
            hover = i == hoverIdx;
            return this;
        }

        /** The card under the mouse is lit; with the mouse away from the cards, the selected ones are. */
        private boolean lit() { return hoverIdx >= 0 ? hover : selected; }

        @Override public Dimension getPreferredSize() { return new Dimension(cardW + GAP, cardH + GAP); }

        /**
         * A card is drawn into a picture once and that picture is what scrolling draws (scaling a banner, gradients and text for every card on
         * every frame is what made the list stutter). Only the highlight is drawn live. A card whose pictures are still loading is not kept.
         */
        @Override protected void paintComponent(Graphics g0) {
            if (row == null) return;
            int cw = cardW + GAP, ch = cardH + GAP;
            BufferedImage c = CARDS.get(row.key);
            if (c == null || c.getWidth() != cw || c.getHeight() != ch) {
                boolean clear = Look.seeThroughCards();                 // a theme picture behind the cards: the gaps between them stay see-through
                c = new BufferedImage(cw, ch, clear ? BufferedImage.TYPE_INT_ARGB_PRE : BufferedImage.TYPE_INT_RGB);
                Graphics2D cg = c.createGraphics();
                if (!clear) { cg.setColor(Look.c(Look.bg)); cg.fillRect(0, 0, cw, ch); }
                missing = false;
                Graphics2D base = (Graphics2D) cg.create();          // paintBase moves the origin to the card; the frame below must start from the cell corner again
                paintBase(base);
                base.dispose();
                Look.cardFrame(cg, GAP / 2 + 1, GAP / 2 + 1, cardW - 2, cardH - 2);
                cg.dispose();
                if (!missing) CARDS.put(row.key, c);
            }
            if (Look.skin != null && Look.skin.gameOpacity < 1f) {
                Graphics2D ga = (Graphics2D) g0.create();
                ga.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Look.skin.gameOpacity));
                ga.drawImage(c, 0, 0, null);
                ga.dispose();
            } else g0.drawImage(c, 0, 0, null);
            if (lit()) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.setColor(Look.c(Look.acc));
                g.setStroke(new BasicStroke(3f));
                int x = GAP / 2 + 1, y = GAP / 2 + 1;
                g.draw(new Look.RR(x + 1.5f, y + 1.5f, cardW - 2 - 3, cardH - 2 - 3, 16, 16));
                g.dispose();
            }
        }

        private boolean missing;        // a picture this card needs has not arrived yet

        private BufferedImage need(BufferedImage img, boolean settled) { if (img == null && !settled) missing = true; return img; }
        private BufferedImage need(BufferedImage img, String url) { return need(img, Images.settled(url)); }

        /**
         * The picture side of a grid card, drawn once into the card cache (see paintComponent): banner, then the kind-specific texts and badges,
         * then the finished border. The origin is moved to the card inside the cell.
         */
        private void paintBase(Graphics2D g) {
            Look.aa(g);
            int x = GAP / 2 + 1, y = GAP / 2 + 1, w = cardW - 2, h = cardH - 2;
            g.translate(x, y);
            Shape shape = new Look.RR(0, 0, w, h, 16, 16);
            String title = nameCol >= 0 ? view.text(row, nameCol) : "";
            boolean retro = kind.equals("retro");
            Game sg = kind.equals("steam") ? store.game(row.key) : null;
            RetroGame rg = retro ? store.retroGame(row.key) : null;
            String bannerUrl = row.key > 0 && !retro ? SteamClient.bannerUrl(row.key) : "";
            String iconUrl = "";
            if (rg != null) {
                bannerUrl = !rg.banner.isEmpty() ? RaClient.mediaUrl(rg.banner) : RaClient.mediaUrl(rg.icon);   // the first in-game screenshot, or the icon until it is known
                iconUrl = RaClient.mediaUrl(rg.icon);
            }

            if (listMode) {
                paintRow(g, w, h, title, sg, rg, bannerUrl, iconUrl);
                return;
            }
            paintBanner(g, shape, w, h, title, retro, bannerUrl);

            g.setColor(Color.WHITE);
            if (retro) paintRetroCard(g, w, h, title, rg, iconUrl);
            else paintStoreCard(g, w, h, title, sg);

            paintFinished(g, w, h, sg, rg);
        }

        /** The card style: the game banner (or a fallback) with a dark fade at the bottom for the text, drawn clipped to the rounded card. */
        private void paintBanner(Graphics2D g, Shape shape, int w, int h, String title, boolean retro, String bannerUrl) {
            g.setColor(Look.c(Look.card));
            g.fill(shape);
            BufferedImage img = row.key > 0 && !retro ? Images.first(SteamClient.bannerUrls(row.key), row.key, CardList.this::pictureArrived) : Images.get(bannerUrl, CardList.this::pictureArrived);
            need(img, row.key > 0 && !retro ? Images.settledFirst(SteamClient.bannerUrls(row.key), row.key) : Images.settled(bannerUrl));
            Graphics2D gi = (Graphics2D) g.create();
            gi.clip(shape);
            if (img != null) Images.cover(gi, img, 0, 0, w, h);
            else if (Look.skin != null && Look.skin.cardFallback != null) Images.cover(gi, Look.skin.cardFallback, 0, 0, w, h);
            else {
                gi.setPaint(new GradientPaint(0, 0, Look.c(ThemeMath.mix(Look.card, Look.acc, 0.20)), w, h, Look.c(Look.card)));
                gi.fillRect(0, 0, w, h);
                gi.setFont(Look.f(h * 0.42f / Look.scale, true));
                gi.setColor(new Color(255, 255, 255, 26));
                String ini = title.isEmpty() ? "?" : title.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
                FontMetrics fm = gi.getFontMetrics();
                gi.drawString(ini, (w - fm.stringWidth(ini)) / 2, h / 2 + fm.getAscent() / 2 - 6);
            }
            gi.setPaint(new GradientPaint(0, h * 0.35f, new Color(0, 0, 0, 0), 0, h, new Color(0, 0, 0, 225)));
            gi.fillRect(0, 0, w, h);
            gi.dispose();
        }

        /** RetroAchievements card: the game icon bottom left with the title and console beside it, then the playing and progress badges. */
        private void paintRetroCard(Graphics2D g, int w, int h, String title, RetroGame rg, String iconUrl) {
        // the game's icon sits bottom left, with the title and console beside it
        int isz = Math.max(36, Math.round(h * 0.34f));
        int ix = 12, iy = h - 12 - isz;
        Shape ish = new Look.RR(ix, iy, isz, isz, 10, 10);
        g.setColor(new Color(0, 0, 0, 140));
        g.fill(new Look.RR(ix - 2, iy - 2, isz + 4, isz + 4, 12, 12));
        BufferedImage icon = need(Images.get(iconUrl, CardList.this::pictureArrived), iconUrl);
        if (icon != null) { Graphics2D gc = (Graphics2D) g.create(); gc.clip(ish); Images.cover(gc, icon, ix, iy, isz, isz); gc.dispose(); }
        else { g.setColor(Look.c(ThemeMath.mix(Look.card, Look.acc, 0.3))); g.fill(ish); }
        g.setColor(new Color(255, 255, 255, 90));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(ish);
        int tx = ix + isz + 12;
        g.setFont(Look.f(15, true));
        g.setColor(Color.WHITE);
        drawTitle(g, title, tx, iy + isz - (rg != null && !rg.console.isEmpty() ? 16 : 0) - 2, w - tx - 12 - doneReserve(g, rg != null ? doneText(null, rg) : ""));
        if (rg != null && !rg.console.isEmpty()) {
            g.setFont(Look.f(11, false));
            g.setColor(new Color(225, 230, 235, 225));
            g.drawString(rg.console, tx, iy + isz - 2);
        }
        if (Emu.running(row.key)) {
            String pn = "\u25B6 Playing now";
            g.setFont(Look.safe(Look.f(11, true), pn));
            FontMetrics pf = g.getFontMetrics();
            g.setColor(new Color(0, 0, 0, 160));
            g.fill(new Look.RR(10, 10, pf.stringWidth(pn) + 16, pf.getHeight() + 4, 16, 16));
            g.setColor(Look.c(Look.acc));
            g.drawString(pn, 18, 10 + 2 + pf.getAscent());
        }
        if (rg != null && rg.total > 0) {
            boolean hc = "1".equals(store.pref("ra_hc", "0"));
            String ratio = (rg.mastered() ? "\u2605 " : "") + (hc ? rg.hardcore : rg.collected) + " / " + rg.total;
            pill(g, ratio + pct(hc ? rg.hardcore : rg.collected, rg.total), w, hc ? rg.mastered() : rg.done());
        }
        }

        /** Steam and wish-list cards: title bottom left, pins, status dot, progress pill, sort value, price and the game number. */
        private void paintStoreCard(Graphics2D g, int w, int h, String title, Game sg) {
        g.setFont(Look.f(15, true));
        int reserve = kind.equals("buy") ? 70 : 20;
        if (sg != null) reserve = Math.max(reserve, doneReserve(g, doneText(sg, null)) + 8);
        drawTitle(g, title, 14, h - 14, w - 14 - reserve);
        if (kind.equals("steam")) {
            boolean np = app.achievementtracker.core.NowPlaying.app(store) == row.key, sh = app.achievementtracker.core.Shared.is(store, row.key);
            if (np || sh) {
                String tag = (np ? "\u25B6 Playing now" : "") + (np && sh ? "  \u00b7  " : "") + (sh ? "Shared" : "");
                g.setFont(Look.safe(Look.f(11, true), tag));
                g.setColor(Look.c(Look.acc));
                g.drawString(tag, 14, h - 34);
            }
        }
        if (!kind.equals("retro")) {
            int px = kind.equals("steam") ? 50 : 22;
            if (kind.equals("buy") && pins.contains(row.key)) { star(g, px, 21, 9); px += 26; }
            if (favs.contains(row.key)) heart(g, px, 21, 9);
        }
        if (kind.equals("steam")) {
            // status: a small coloured dot, top left
            String st = statusCol >= 0 ? view.text(row, statusCol).toUpperCase(java.util.Locale.ROOT) : "";
            String hex = statusColours.get(st);
            if (hex != null) {
                g.setColor(new Color(0, 0, 0, 120));
                g.fillOval(9, 9, 24, 24);
                g.setColor(Look.c(hex));
                g.fillOval(14, 14, 14, 14);
            }
            // collected / total, top right
            if (sg != null && sg.total > 0) pill(g, sg.collected + " / " + sg.total + pct(sg.collected, sg.total), w, sg.done());
            String sv = sortValue(row);
            if (!sv.isEmpty()) {
                g.setFont(Look.f(12, true));
                FontMetrics sf = g.getFontMetrics();
                int pw = sf.stringWidth(sv) + 18, ph = sf.getHeight() + 6;
                g.setColor(new Color(0, 0, 0, 150));
                g.fill(new Look.RR(w - pw - 10, 10 + ph + 6, pw, ph, ph, ph));
                g.setColor(Color.WHITE);   // always white: it sits on a dark chip over a picture, whatever the theme's accent is
                g.drawString(sv, w - pw - 10 + 9, 10 + ph + 6 + 3 + sf.getAscent());
            }
        } else if (kind.equals("buy") && prices.get(row.key) != null && prices.get(row.key).known()) {
            app.achievementtracker.core.Prices.Info pi = prices.get(row.key);
            pill(g, pi.label(), w, pi.onSale());
            g.setFont(Look.f(12, true));
            FontMetrics pf = g.getFontMetrics();
            int ph2 = pf.getHeight() + 6;
            if (pi.onSale()) {
                String off = "-" + pi.disc + "%";
                int pw = pf.stringWidth(off) + 18;
                g.setColor(new Color(Look.sem(0x2e9e5b)));
                g.fill(new Look.RR(w - pw - 10, 10 + ph2 + 6, pw, ph2, ph2, ph2));
                g.setColor(Color.WHITE);
                g.drawString(off, w - pw - 10 + 9, 10 + ph2 + 6 + 3 + pf.getAscent());
            }
            g.setFont(Look.f(10, true));
            String foot = pi.atLow() ? "LOWEST SEEN" : pi.obs >= 2 && pi.low >= 0 ? String.format(java.util.Locale.US, "low %s %.2f", pi.currency, pi.low / 100.0) : "";
            if (!foot.isEmpty()) {
                FontMetrics fm = g.getFontMetrics();
                g.setColor(pi.atLow() ? new Color(Look.sem(0x7bd88f)) : new Color(230, 235, 240, 220));
                g.drawString(foot, w - 12 - fm.stringWidth(foot), h - 14);
            }
        } else if (row.key > 0) {
            g.setFont(Look.f(10, false));
            g.setColor(new Color(230, 235, 240, 220));
            String id = String.valueOf(row.key);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(id, w - 12 - fm.stringWidth(id), h - 14);
        }
        }

        /** Finished games get a border and the day they were finished, bottom right. */
        private void paintFinished(Graphics2D g, int w, int h, Game sg, RetroGame rg) {
            boolean finished = sg != null ? sg.done() : rg != null && rg.done();
            if (finished) {
                doneBorder(g, w, h, rg != null && rg.mastered() ? 2 : 1);
                String dt = doneText(sg, rg);
                if (!dt.isEmpty()) {
                    g.setFont(Look.f(11, true));
                    FontMetrics df = g.getFontMetrics();
                    int cw = df.stringWidth(dt) + 16, ch = df.getHeight() + 4;
                    g.setColor(new Color(0, 0, 0, 150));
                    g.fill(new Look.RR(w - cw - 10, h - ch - 10, cw, ch, ch, ch));
                    g.setColor(Look.c(Look.acc));
                    g.drawString(dt, w - cw - 10 + 8, h - 10 - ch + 2 + df.getAscent());
                }
            }
        }


        /** "Dec 5, 2026": the day a finished game was finished (its newest unlock), or nothing when that is not known. */
        private String doneText(Game sg, RetroGame rg) {
            long t = sg != null && sg.done() ? app.achievementtracker.core.Earned.completedAt(store, sg) : rg != null && rg.done() ? rg.lastAward : 0;
            return t <= 0 ? "" : DONE_DAY.format(java.time.Instant.ofEpochSecond(t).atZone(java.time.ZoneId.systemDefault()));
        }

        /** Width to keep free for that date, so the title does not run under it. */
        private int doneReserve(Graphics2D g, String text) {
            if (text.isEmpty()) return 0;
            Font keep = g.getFont();
            g.setFont(Look.f(11, true));
            int w = g.getFontMetrics().stringWidth(text) + 26;
            g.setFont(keep);
            return w;
        }

        /** The list style: a small banner, the title, the status and collected / total with a thin bar. */
        private void paintRow(Graphics2D g, int w, int h, String title, Game sg, RetroGame rg, String bannerUrl, String iconUrl) {
            Shape shape = new Look.RR(0, 0, w, h, 16, 16);
            g.setColor(Look.c(Look.card));
            g.fill(shape);
            int pad = 8;
            boolean square = rg != null && !iconUrl.isEmpty();                  // RetroAchievements rows show the game's square icon, not the banner
            int bw = square ? h - pad : Math.round(h * 2.14f);
            Shape pic = new Look.RR(pad, pad, bw - pad, h - pad * 2, 10, 10);
            boolean steamish = kind.equals("steam") || kind.equals("buy");
            BufferedImage img = steamish ? (row.key > 0 ? Images.first(SteamClient.bannerUrls(row.key), row.key, CardList.this::pictureArrived) : null) : Images.get(square ? iconUrl : bannerUrl, CardList.this::pictureArrived);
            need(img, steamish ? row.key <= 0 || Images.settledFirst(SteamClient.bannerUrls(row.key), row.key) : Images.settled(square ? iconUrl : bannerUrl));
            Graphics2D gi = (Graphics2D) g.create();
            gi.clip(pic);
            if (img != null) Images.cover(gi, img, pad, pad, bw - pad, h - pad * 2);
            else if (Look.skin != null && Look.skin.cardFallback != null) Images.cover(gi, Look.skin.cardFallback, pad, pad, bw - pad, h - pad * 2);
            else { gi.setColor(Look.c(ThemeMath.mix(Look.card, Look.acc, 0.25))); gi.fillRect(pad, pad, bw - pad, h - pad * 2); }
            gi.dispose();
            int tx = pad + bw + 12;
            String line2 = "";
            String ratio = "";
            double frac = 0;
            boolean full = false;
            if (sg != null) {
                String st = statusCol >= 0 ? view.text(row, statusCol) : "";
                line2 = st.isEmpty() ? "" : st.charAt(0) + st.substring(1).toLowerCase(java.util.Locale.ROOT);
                String hex = statusColours.get(st.toUpperCase(java.util.Locale.ROOT));
                if (hex != null) { g.setColor(Look.c(hex)); g.fillOval(tx, h / 2 + 8, 11, 11); }
                if (!line2.isEmpty()) tx += 0;
                if (sg.total > 0) { ratio = sg.collected + " / " + sg.total + pct(sg.collected, sg.total); frac = sg.collected / (double) sg.total; full = sg.done(); }
            } else if (rg != null) {
                line2 = rg.console;
                if (rg.total > 0) {
                    boolean hc = "1".equals(store.pref("ra_hc", "0"));
                    int got = hc ? rg.hardcore : rg.collected;
                    ratio = (rg.mastered() ? "\u2605 " : "") + got + " / " + rg.total + pct(got, rg.total); frac = got / (double) rg.total; full = hc ? rg.mastered() : rg.done();
                }
            } else if (kind.equals("buy") && prices.get(row.key) != null && prices.get(row.key).known()) {
                app.achievementtracker.core.Prices.Info pi = prices.get(row.key);
                line2 = pi.label() + (pi.onSale() ? "  \u2022  -" + pi.disc + "% (was " + pi.initLabel() + ")" : "") + (pi.atLow() ? "  \u2022  lowest seen" : "");
            } else if (row.key > 0) line2 = "App id " + row.key;
            boolean dot = sg != null && statusColours.get(line2.toUpperCase(java.util.Locale.ROOT)) != null;
            String dn = doneText(sg, rg);
            if (!dn.isEmpty()) line2 = line2.isEmpty() ? "Completed " + dn : line2 + "  \u2022  Completed " + dn;
            String sv2 = sortValue(row);
            if (!sv2.isEmpty()) line2 = line2.isEmpty() ? sv2 : line2 + "  \u2022  " + sv2;
            g.setFont(Look.f(15, true));
            g.setColor(Look.c(Look.text));
            FontMetrics fm = g.getFontMetrics();
            int right = 150;
            String t = title;
            boolean cut = false;
            while (t.length() > 3 && fm.stringWidth(t + (cut ? "\u2026" : "")) > w - tx - right - 16) { t = t.substring(0, t.length() - 1); cut = true; }
            g.drawString(cut ? t + "\u2026" : t, tx, h / 2 - 3);
            if (kind.equals("steam") && app.achievementtracker.core.Shared.is(store, row.key)) Look.flag(g, tx + fm.stringWidth(cut ? t + "\u2026" : t) + 12, h / 2 - 3, 13);
            g.setFont(Look.f(12, false));
            g.setColor(Look.c(Look.muted));
            g.drawString(line2, tx + (dot ? 17 : 0), h / 2 + 17);
            if (!ratio.isEmpty()) {
                g.setFont(Look.f(13, true));
                g.setColor(full ? Look.c(Look.acc) : Look.c(Look.text));
                FontMetrics f2 = g.getFontMetrics();
                g.drawString(ratio, w - 16 - f2.stringWidth(ratio), h / 2 - 3);
                if (favs.contains(row.key)) heart(g, w - 16 - f2.stringWidth(ratio) - 18, h / 2 - 8, 7);
                int bx = w - 16 - 110, by = h / 2 + 8;
                g.setColor(Look.c(Look.track));
                g.fill(new Look.RR(bx, by, 110, 7, 7, 7));
                g.setColor(Look.c(Look.acc));
                g.fill(new Look.RR(bx, by, Math.max(7, (float) (110 * frac)), 7, 7, 7));
            }
            boolean finished = sg != null ? sg.done() : rg != null && rg.done();
            if (finished) doneBorder(g, w, h, rg != null && rg.mastered() ? 2 : 1);
        }

        /** collected / total in a dark pill, top right. */
        private String sortValue(GridData.Row row) {
            if (sortShown < 0 || sortShown >= view.cols.size() || sortShown == nameCol || sortShown == statusCol) return "";
            String sid = view.cols.get(sortShown).id;
            if (sid.equals("got") || sid.equals("hc") || sid.equals("total") || sid.equals("pct")) return "";      // the count pill already says this
            String t = view.text(row, sortShown);
            if (t == null || t.isEmpty()) return "";
            String title = view.cols.get(sortShown).title;
            if (sid.equals("sets")) return t + (t.equals("1") ? " set" : " sets");
            return title.toLowerCase(java.util.Locale.ROOT).contains("hour") ? t + " h" : t;
        }

        private void pill(Graphics2D g, String ratio, int w, boolean full) {
            g.setFont(Look.safe(Look.f(12, true), ratio));
            FontMetrics fm = g.getFontMetrics();
            int pw = fm.stringWidth(ratio) + 18, ph = fm.getHeight() + 6;
            g.setColor(new Color(0, 0, 0, 150));
            g.fill(new Look.RR(w - pw - 10, 10, pw, ph, ph, ph));
            g.setColor(full ? Look.c(Look.acc) : Color.WHITE);
            g.drawString(ratio, w - pw - 10 + 9, 10 + 3 + fm.getAscent());
        }

        /** A glowing border: level 1 = finished, 2 = mastered (always gold). */
        private void doneBorder(Graphics2D g, int w, int h, int level) {
            String style = store.pref("done_border", "gold");
            if (style.equals("none")) return;
            if (level == 2) style = "gold";
            Paint paint;
            Color glow;
            if (style.equals("rainbow")) {
                paint = new LinearGradientPaint(0, 0, w, h, new float[]{0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f},
                    new Color[]{new Color(255, 107, 107), new Color(255, 217, 102), new Color(123, 216, 143), new Color(79, 195, 247), new Color(199, 146, 234), new Color(255, 107, 107)});
                glow = new Color(199, 146, 234);
            } else if (style.equals("accent")) {
                Color a = Look.c(Look.acc);
                paint = new GradientPaint(0, 0, a.brighter(), w, h, a.darker());
                glow = a;
            } else {
                paint = new GradientPaint(0, 0, new Color(255, 232, 150), w, h, new Color(214, 150, 30));
                glow = new Color(240, 190, 60);
            }
            for (int i = 4; i >= 1; i--) {
                g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 16 + (5 - i) * 7));
                g.setStroke(new BasicStroke(2.2f * i + 2f));
                g.draw(new Look.RR(0, 0, w, h, 16, 16));
            }
            g.setPaint(paint);
            g.setStroke(new BasicStroke(2.6f));
            g.draw(new Look.RR(1.3f, 1.3f, w - 2.6f, h - 2.6f, 15, 15));
            g.setColor(new Color(255, 255, 255, 70));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Look.RR(4.5f, 4.5f, w - 9, h - 9, 12, 12));
            g.setStroke(new BasicStroke(1f));
        }

        /** Draws the title bottom-aligned over at most two lines; returns the lines used. */
        private int drawTitle(Graphics2D g, String s, int x, int bottom, int maxW) {
            FontMetrics fm = g.getFontMetrics();
            String[] words = s.split(" ");
            java.util.List<String> out = new java.util.ArrayList<>();
            StringBuilder cur = new StringBuilder();
            for (String wd : words) {
                String t = cur.length() == 0 ? wd : cur + " " + wd;
                if (fm.stringWidth(t) > maxW && cur.length() > 0) { out.add(cur.toString()); cur = new StringBuilder(wd); }
                else cur = new StringBuilder(t);
            }
            out.add(cur.toString());
            if (out.size() > 2) {
                String last = out.get(1) + " " + String.join(" ", out.subList(2, out.size()));
                out = new java.util.ArrayList<>(out.subList(0, 1));
                out.add(last);
            }
            for (int i = 0; i < out.size(); i++) {
                String t = out.get(i);
                boolean cut = false;
                while (t.length() > 3 && fm.stringWidth(t + (cut ? "…" : "")) > maxW) { t = t.substring(0, t.length() - 1); cut = true; }
                int ly = bottom - (out.size() - 1 - i) * (fm.getHeight() - 1);
                g.drawString(cut ? t + "…" : t, x, ly);
            }
            return out.size();
        }
    }
}
