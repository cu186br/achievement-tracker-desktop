package app.achievementtracker.desktop;

import app.achievementtracker.core.Badges;
import app.achievementtracker.core.Challenges;
import app.achievementtracker.core.Showcase;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;
import app.achievementtracker.core.Xp;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** The home page: your level, today's challenges, your showcase and your badges. */
final class ProfilePanel extends JPanel {
    private final Ctx ctx;

    ProfilePanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    void rebuild() {
        // The page is rebuilt after every change. The scroll area is kept and only its content is swapped, so nothing
        // jumps to the top and back (that was the flicker when clicking a button low on the page).
        JScrollPane old = null;
        for (Component c : getComponents()) if (c instanceof JScrollPane) old = (JScrollPane) c;
        final int back = old == null ? 0 : old.getVerticalScrollBar().getValue();
        for (Component c : getComponents()) if (c != old) remove(c);
        JPanel col = new JPanel(new BorderLayout());
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));
        JPanel stack = new JPanel(new BorderLayout());
        stack.setOpaque(false);
        stack.add(canvas(), BorderLayout.NORTH);
        col.add(stack, BorderLayout.NORTH);
        JPanel bar = new JPanel(new BorderLayout(14, 0));                 // the hint gives way when the window is narrow; the buttons always stay on one line
        bar.setOpaque(false);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        controls.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(6, 0, 14, 0));       // room between the buttons and the first card
        JLabel hint = Look.label("Drag a card to move it, pull any edge or corner to resize it", 11, Look.muted, false);
        hint.setHorizontalAlignment(SwingConstants.RIGHT);
        hint.setMinimumSize(new Dimension(0, 0));
        bar.add(hint, BorderLayout.CENTER);
        final JComboBox<String> layout = new JComboBox<>(new String[]{"Layout: current", "Standard", "Stacked", "Showcase on top"});
        Look.style(layout);
        layout.setPreferredSize(new Dimension(Math.round(170 * Look.scale), Math.round(36 * Look.scale)));
        layout.addActionListener(e -> { if (layout.getSelectedIndex() > 0) { applyLayout(layout.getSelectedIndex()); ctx.changed(); } });
        controls.add(layout);
        controls.add(Look.button("Reset layout", false, e -> {
            for (String id : IDS) clear(id);
            ctx.changed();
        }));
        controls.add(Look.button("Manage cards", true, e -> manageCards()));
        bar.add(controls, BorderLayout.EAST);
        add(bar, BorderLayout.NORTH);
        final JScrollPane sp;
        if (old != null) { sp = old; sp.setViewportView(wrapTop(col)); }
        else { sp = Look.scroll(wrapTop(col)); add(sp, BorderLayout.CENTER); }
        Look.seeThrough(this);   // the rebuilt page gets the same see-through gaps as a freshly opened one (otherwise dark boxes show behind the cards)
        validate();
        sp.getVerticalScrollBar().setValue(back);
        repaint();
        if (back > 0) SwingUtilities.invokeLater(() -> { sp.validate(); sp.getVerticalScrollBar().setValue(back); });
    }

    /** Puts a column at the top of a scroll area and keeps it exactly as wide as the window, so nothing is cut off at the side. */
    static JComponent wrapTop(JComponent c) {
        JPanel p = new TopPanel();
        p.setBackground(Look.c(Look.bg));
        p.add(c, BorderLayout.NORTH);
        return p;
    }

    /** Like wrapTop, but see-through: for a list that scrolls inside a card. */
    static JComponent wrapClear(JComponent c) {
        JPanel p = new TopPanel();
        p.setOpaque(false);
        p.add(c, BorderLayout.NORTH);
        return p;
    }

    private static final class TopPanel extends JPanel implements Scrollable {
        TopPanel() { super(new BorderLayout()); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(40, r.height - 40); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    // ---- hero (the main card: drag it by its body, resize it by any edge or corner) ----------

    private static final int EDGE = 10, GAPC = 14;
    private static final String[] IDS = {"recent", "hero", "challenges", "showcase", "rare", "achshow", "badges", "goals"};
    /** Every card on this page and the name shown when choosing which to display. */
    private static final String[][] CARDS = {{"recent", "Recently played"}, {"hero", "Your level and profile"}, {"challenges", "Daily challenges"}, {"showcase", "Showcase"}, {"rare", "Rarest achievements"}, {"achshow", "Achievement showcase"}, {"badges", "Badges"}, {"goals", "Goals"}};

    private java.util.Set<String> hidden() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String id : ctx.store().pref("profile_hidden", "").split(",")) if (!id.trim().isEmpty()) out.add(id.trim());
        return out;
    }

    private static final int SPACER_H = 60;

    /** Empty cards you can add (as many as you like) to space the others out. */
    private java.util.List<String> spacers() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String id : ctx.store().pref("profile_spacers", "").split(",")) if (id.trim().startsWith("spacer")) out.add(id.trim());
        return out;
    }

    private void saveSpacers(java.util.List<String> l) { ctx.store().setPref("profile_spacers", String.join(",", l)); }

    /** An empty card: only a faint dashed outline (no text) so it can be found, moved and resized. */
    private static JComponent spacerCard() {
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.setColor(Look.c(Look.line));
                g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[]{5f, 5f}, 0f));
                g.draw(new Look.RR(1, 1, getWidth() - 3, getHeight() - 3, 14, 14));
                g.dispose();
            }
        };
        p.setOpaque(false);
        return p;
    }

    private void saveHidden(java.util.Set<String> h) { ctx.store().setPref("profile_hidden", String.join(",", h)); }

    /** Choose which cards the Profile page shows. */
    private void manageCards() {
        final Sheet sh = new Sheet(ctx.frame(), "Manage cards");
        final java.util.Set<String> hid = hidden();
        final java.util.Map<String, JCheckBox> boxes = new java.util.LinkedHashMap<>();
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        for (String[] c : CARDS) {
            JCheckBox b = new JCheckBox(c[1], !hid.contains(c[0]));
            b.setOpaque(false);
            b.setFont(Look.f(14, false));
            b.setForeground(Look.c(Look.text));
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
            boxes.put(c[0], b);
            list.add(b);
        }
        final java.util.List<String> sp = spacers();
        final java.util.List<String> spOrig = new java.util.ArrayList<>(sp);
        final JLabel spLabel = Look.label(" ", 13, Look.text, false);
        final Runnable spShow = () -> spLabel.setText(sp.size() == 1 ? "1 spacer" : sp.size() + " spacers");
        spShow.run();
        JPanel spRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        spRow.setOpaque(false);
        spRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        spRow.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        spRow.add(spLabel);
        spRow.add(Look.button("Add a spacer", false, e -> {
            int n = 0;
            for (String x : sp) try { n = Math.max(n, Integer.parseInt(x.substring(6))); } catch (NumberFormatException ex) { /* ignore */ }
            sp.add("spacer" + (n + 1)); spShow.run();
        }));
        spRow.add(Look.button("Remove last", false, e -> { if (!sp.isEmpty()) sp.remove(sp.size() - 1); spShow.run(); }));
        list.add(spRow);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        JComponent intro = Look.wrapped("Tick the cards you want on your Profile page. A card you switch back on appears below the others. Spacers are empty cards you can move and resize to space the others out.", 12, Look.muted);
        intro.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(intro, BorderLayout.NORTH);
        top.add(list, BorderLayout.CENTER);
        root.add(top, BorderLayout.NORTH);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        bb.add(Look.button("Cancel", false, e -> sh.dispose()));
        bb.add(Look.button("Show all", false, e -> { for (JCheckBox b : boxes.values()) b.setSelected(true); }));
        bb.add(Look.button("Done", true, e -> {
            java.util.Set<String> now = new java.util.LinkedHashSet<>();
            for (java.util.Map.Entry<String, JCheckBox> en : boxes.entrySet()) if (!en.getValue().isSelected()) now.add(en.getKey());
            // a card that was hidden and is switched on again goes below everything that is showing
            int bottom = 0;
            if (shown != null) for (Floating f : shown.values()) bottom = Math.max(bottom, f.getY() + f.getHeight());
            int y = bottom == 0 ? 0 : bottom + GAPC;
            for (String id : hid) {
                if (now.contains(id)) continue;
                int est = id.equals("recent") ? recentH() : id.equals("hero") ? Math.round(210 * Math.max(1f, Look.scale)) : id.equals("goals") ? goalsH() : id.equals("badges") ? 420 : cardH(id);
                clear(id);
                ctx.store().setPref(id + "_x", "0"); ctx.store().setPref(id + "_w", "5000"); ctx.store().setPref(id + "_y", String.valueOf(y));
                y += est + GAPC;
            }
            for (String id : sp) {                 // a new spacer starts at the bottom
                if (spOrig.contains(id)) continue;
                clear(id);
                ctx.store().setPref(id + "_x", "0"); ctx.store().setPref(id + "_w", "5000"); ctx.store().setPref(id + "_y", String.valueOf(y));
                y += SPACER_H + GAPC;
            }
            for (String id : spOrig) if (!sp.contains(id)) clear(id);
            saveSpacers(sp);
            saveHidden(now);
            sh.dispose();
            ctx.changed();
        }));
        root.add(bb, BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(Math.round(460 * Look.scale), Math.round(500 * Look.scale));
        sh.setVisible(true);
    }

    /** The standard height of the Recently played card. */
    private static int recentH() { return Math.round(112 * Look.scale) + 114; }

    private JComponent recentCard() {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.add(HighlightsPanel.recentStrip(ctx), BorderLayout.CENTER);
        return c;
    }

    private int pref(String key, int def) {
        try { return Integer.parseInt(ctx.store().pref(key, "")); } catch (NumberFormatException e) { return def; }
    }

    /** One card on the page: you can drag it by its body and resize it by any edge or corner. */
    private static final class Floating extends JPanel {
        final String id;
        final int minW, minH;
        Floating(String id, JComponent content, int minW, int minH) {
            super(new BorderLayout());
            this.id = id; this.minW = minW; this.minH = minH;
            setOpaque(false);
            add(content, BorderLayout.CENTER);
        }
        @Override protected void paintChildren(Graphics g) {
            super.paintChildren(g);
            Graphics2D g2 = (Graphics2D) g.create();
            Look.aa(g2);
            g2.setColor(Look.c(Look.line));
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int x = getWidth() - 9, y = getHeight() - 9;
            g2.drawLine(x - 8, y, x, y - 8);
            g2.drawLine(x - 4, y, x, y - 4);
            g2.dispose();
        }
    }

    private static final int SNAP = 28;      // how close (in pixels) a card has to be to a line before it jumps onto it

    /** Pulls the card you are moving or resizing into line with the page edges and the other cards when it is close (a small magnetic snap). */
    private static void snap(Rectangle b, int mode, String id, int cw, java.util.Collection<Rectangle> others) {
        java.util.List<Integer> xs = new java.util.ArrayList<>(), ys = new java.util.ArrayList<>();
        xs.add(0); xs.add(cw);
        ys.add(0);
        for (Rectangle o : others) {
            xs.add(o.x); xs.add(o.x + o.width); xs.add(o.x - GAPC); xs.add(o.x + o.width + GAPC);
            ys.add(o.y); ys.add(o.y + o.height); ys.add(o.y - GAPC); ys.add(o.y + o.height + GAPC);
        }
        if (mode == 1) {
            b.x = near(b.x, b.x + b.width, xs, b.x, b.width, true);
            b.y = near(b.y, b.y + b.height, ys, b.y, b.height, true);
        } else {
            if ((mode & 2) != 0) b.width = Math.max(1, near(b.x + b.width, b.x + b.width, xs, b.x + b.width, 0, false) - b.x);
            if ((mode & 4) != 0) b.height = Math.max(1, near(b.y + b.height, b.y + b.height, ys, b.y + b.height, 0, false) - b.y);
            if ((mode & 8) != 0) { int right = b.x + b.width; b.x = near(b.x, b.x, xs, b.x, 0, false); b.width = Math.max(1, right - b.x); }
            if ((mode & 16) != 0) { int bottom = b.y + b.height; b.y = near(b.y, b.y, ys, b.y, 0, false); b.height = Math.max(1, bottom - b.y); }
        }
    }

    /** The start (or, for a resize, the end) position pulled to the closest line within the snap distance. */
    private static int near(int start, int end, java.util.List<Integer> lines, int pos, int size, boolean move) {
        int best = pos, bestD = SNAP + 1;
        for (int l : lines) {
            int d = Math.abs(l - start);
            if (d < bestD) { bestD = d; best = move ? l : l; }
            if (move) {
                int d2 = Math.abs(l - end);
                if (d2 < bestD) { bestD = d2; best = l - size; }
            }
        }
        return best;
    }

    /** The profile page: four cards in free positions. Until you move or resize one it sits in its standard place and follows the window width. */
    private JComponent canvas() {
        final java.util.Map<String, Floating> cards = new java.util.LinkedHashMap<>();
        shown = cards;
        fillCards(cards);
        final java.util.List<java.util.function.Supplier<java.util.Map<String, Rectangle>>> resolver = new java.util.ArrayList<>();
        final Rectangle[] live = {null};          // where the held card is right now (null when none is held)
        final String[] liveId = {null};           // which card is held
        final Board canvas = new Board(cards, live, liveId);
        resolver.add(() -> canvas.resolve(Math.max(600, canvas.getWidth())));
        canvas.setOpaque(false);
        for (Floating f : cards.values()) canvas.add(f);

        final CardMenu popup = new CardMenu(cards);
        for (final Floating card : cards.values()) attach(card, new CardDrag(card, canvas, cards, live, liveId, resolver, popup));
        return canvas;
    }

    /** Puts the cards that are not hidden into the map, in the order they are laid out by default, each with its smallest size. */
    private void fillCards(java.util.Map<String, Floating> cards) {
        final java.util.Set<String> off = hidden();
        if (!off.contains("recent")) cards.put("recent", new Floating("recent", recentCard(), 320, recentH() - 20));
        if (!off.contains("hero")) cards.put("hero", new Floating("hero", hero(), 520, Math.round(200 * Math.max(1f, Look.scale))));
        if (!off.contains("challenges")) { JComponent chc = challengesCard(); cards.put("challenges", new Floating("challenges", chc, Math.max(320, chMinW), 150)); }
        if (!off.contains("showcase")) cards.put("showcase", new Floating("showcase", showcaseCard(), 320, 150));
        if (!off.contains("rare")) cards.put("rare", new Floating("rare", rareCard(), 320, 150));
        if (!off.contains("achshow")) cards.put("achshow", new Floating("achshow", achCard(), 320, 150));
        if (!off.contains("badges")) cards.put("badges", new Floating("badges", BadgesPanel.card(ctx), 320, 150));
        if (!off.contains("goals")) cards.put("goals", new Floating("goals", goalsCard(), 320, 150));
        for (String sid : spacers()) cards.put(sid, new Floating(sid, spacerCard(), 80, 24));
    }

    /**
     * The area the cards float on. It decides where every card sits: the standard stacked places, the places you moved cards to (kept as a share of
     * the page width), the squeezing and pushing aside while one card is held, and the bouncy spring that carries the others into place.
     */
    private final class Board extends JPanel {
        final java.util.Map<String, Floating> cards;
        final Rectangle[] live;
        final String[] liveId;
        int liveMode;                 // how the held card is being resized (2 right edge, 8 left edge); 0 when moving

        Board(java.util.Map<String, Floating> cards, Rectangle[] live, String[] liveId) {
            super(null);
            this.cards = cards;
            this.live = live;
            this.liveId = liveId;
        }

        final java.util.Map<String, Integer> heights = new java.util.HashMap<>();
        final java.util.Map<Integer, java.util.Map<String, Rectangle>> defCache = new java.util.HashMap<>();

        /** Where each shown card sits until you move it: stacked from the top, with no gap where a hidden card would have been. */
        java.util.Map<String, Rectangle> defaults(int cw) {
            java.util.Map<String, Rectangle> got = defCache.get(cw);
            if (got != null) return got;
            java.util.Map<String, Rectangle> out = new java.util.HashMap<>();
            int y = 0, half = (cw - GAPC) / 2, rw = cw - half - GAPC;
            if (cards.containsKey("recent")) { int rh = fit("recent", cw); rh = Math.max(rh, recentH()); out.put("recent", new Rectangle(0, y, cw, rh)); y += rh + GAPC; }
            if (cards.containsKey("hero")) {
                Floating hf = cards.get("hero");
                int hh = Math.max(hf.minH, fit("hero", cw));
                out.put("hero", new Rectangle(0, y, cw, hh)); y += hh + GAPC;
            }
            boolean c = cards.containsKey("challenges"), s = cards.containsKey("showcase");
            int rowH = rowH();
            // the two cards of a row are always the same height: the tallest of what either needs at its width, so the bottoms line up
            if (c) rowH = Math.max(rowH, fit("challenges", c && s ? half : cw));
            if (s) rowH = Math.max(rowH, fit("showcase", c && s ? rw : cw));
            if (c && s) { out.put("challenges", new Rectangle(0, y, half, rowH)); out.put("showcase", new Rectangle(half + GAPC, y, rw, rowH)); }
            else if (c) out.put("challenges", new Rectangle(0, y, cw, rowH));
            else if (s) out.put("showcase", new Rectangle(0, y, cw, rowH));
            if (c || s) y += rowH + GAPC;
            boolean r1 = cards.containsKey("rare"), r2 = cards.containsKey("achshow");
            int achH = achH();
            if (r1) achH = Math.max(achH, fit("rare", r1 && r2 ? half : cw));
            if (r2) achH = Math.max(achH, fit("achshow", r1 && r2 ? rw : cw));
            if (r1 && r2) { out.put("rare", new Rectangle(0, y, half, achH)); out.put("achshow", new Rectangle(half + GAPC, y, rw, achH)); }
            else if (r1) out.put("rare", new Rectangle(0, y, cw, achH));
            else if (r2) out.put("achshow", new Rectangle(0, y, cw, achH));
            if (r1 || r2) y += achH + GAPC;
            if (cards.containsKey("badges")) { out.put("badges", new Rectangle(0, y, cw, -1)); y += autoHeight(cards.get("badges"), cw) + GAPC; }
            if (cards.containsKey("goals")) { int gh = Math.max(goalsH(), fit("goals", cw)); out.put("goals", new Rectangle(0, y, cw, gh)); y += gh + GAPC; }
            for (String id : cards.keySet()) if (id.startsWith("spacer")) { out.put(id, new Rectangle(0, y, cw, SPACER_H)); y += SPACER_H + GAPC; }
            defCache.put(cw, out);
            return out;
        }

        /** The least height at which everything on the card is visible at this width (measured once per width). */
        int fit(String id, int w) {
            Floating f = cards.get(id);
            if (id.startsWith("spacer")) return f.minH;
            if (id.equals("badges")) return Math.max(f.minH, 240);         // this card scrolls its badges, so it may be made much shorter than all of them
            return Math.max(f.minH, heights.computeIfAbsent("fit:" + id + "@" + w, k -> autoHeight(f, w)));
        }

        /** The rectangle of one card: its saved place if it has one (scaled to this page width), else its standard place. */
        Rectangle rect(String id, int cw) {
            Floating f = cards.get(id);
            if (id.equals(liveId[0]) && live[0] != null) return live[0];
            Rectangle d = defaults(cw).get(id);
            int dx = d.x, dy = d.y, dw = d.width, dh = d.height;
            // a card you placed keeps its place and share of the page when the window changes size: its saved x and width were measured at the page width it was placed at
            int refW = pref(id + "_cw", 0), sw = pref(id + "_w", dw), sx = pref(id + "_x", dx);
            if (refW > 0 && refW != cw && sw < 4000) { sw = Math.round(sw * (float) cw / refW); sx = Math.round(sx * (float) cw / refW); }
            int w = Math.max(f.minW, Math.min(sw, cw));
            int x = Math.max(0, Math.min(sx, cw - w));
            int y = Math.max(0, pref(id + "_y", dy));
            int h = pref(id + "_h", dh);
            if (h <= 0) { final int ww = w; h = heights.computeIfAbsent(id + "@" + w, k -> autoHeight(f, ww)); }   // measured once per width: measuring on every tick made dragging lag
            return new Rectangle(x, y, w, Math.max(fit(id, w), h));
        }
        // how the held card is being resized (2 right edge, 8 left edge); 0 when moving
        final java.util.Map<String, double[]> st = new java.util.HashMap<>();   // x, y, vx, vy of each card while it springs
        javax.swing.Timer spring;

        /** Where every card wants to be: the held card is fixed, the others get out of its way (and each other's). */
        java.util.Map<String, Rectangle> resolve(int cw) {
            java.util.Map<String, Rectangle> out = new java.util.LinkedHashMap<>();
            java.util.List<String> order = new java.util.ArrayList<>(cards.keySet());
            final java.util.Map<String, Rectangle> base = new java.util.HashMap<>();
            for (String id : order) base.put(id, rect(id, cw));
            if (liveId[0] != null && (liveMode & 10) != 0) {          // a card pulled sideways into its neighbours squeezes them (never taller): they only drop below if they would get too narrow
                Rectangle lv = base.get(liveId[0]);
                for (String id : order) {
                    if (id.equals(liveId[0])) continue;
                    Rectangle o = base.get(id);
                    if (!(o.y < lv.y + lv.height && lv.y < o.y + o.height)) continue;
                    int minw = cards.get(id).minW;
                    if ((liveMode & 2) != 0 && o.x + o.width / 2 > lv.x && o.x < lv.x + lv.width + GAPC) {
                        int nx = lv.x + lv.width + GAPC, nw = o.x + o.width - nx;
                        if (nw >= minw) { o.x = nx; o.width = nw; }
                    } else if ((liveMode & 8) != 0 && o.x + o.width / 2 < lv.x + lv.width && o.x + o.width > lv.x - GAPC) {
                        int nw = lv.x - GAPC - o.x;
                        if (nw >= minw) o.width = nw;
                    }
                }
            }
            java.util.List<Rectangle> placed = new java.util.ArrayList<>();
            if (liveId[0] != null) { out.put(liveId[0], base.get(liveId[0])); placed.add(base.get(liveId[0])); order.remove(liveId[0]); }
            java.util.Collections.sort(order, (p, q) -> base.get(p).y != base.get(q).y ? Integer.compare(base.get(p).y, base.get(q).y) : Integer.compare(base.get(p).x, base.get(q).x));
            for (String id : order) {
                Rectangle r = new Rectangle(base.get(id));
                boolean moved = true;
                for (int guard = 0; moved && guard < 40; guard++) {
                    moved = false;
                    for (Rectangle o : placed) {
                        Rectangle g = new Rectangle(o);
                        g.grow(GAPC / 2, GAPC / 2);
                        if (!g.intersects(r)) continue;
                        // a card in the way always moves down, below the one that is blocking it: the same result every time, so nothing flips back and forth
                        r.y = o.y + o.height + GAPC;
                        moved = true;
                    }
                }
                out.put(id, r);
                placed.add(r);
            }
            if (liveId[0] == null) {          // nothing is held: every card rises to just under the card above it, so a change in sizes (a new theme, bigger text) never leaves gaps
                java.util.List<String> ids = new java.util.ArrayList<>(out.keySet());
                java.util.Collections.sort(ids, (p, q) -> out.get(p).y != out.get(q).y ? Integer.compare(out.get(p).y, out.get(q).y) : Integer.compare(out.get(p).x, out.get(q).x));
                java.util.List<Rectangle> above = new java.util.ArrayList<>();
                for (String id : ids) {
                    Rectangle r = out.get(id);
                    int top = 0;
                    for (Rectangle o : above) if (o.x < r.x + r.width && r.x < o.x + o.width) top = Math.max(top, o.y + o.height + GAPC);
                    if (top < r.y) r.y = top;
                    above.add(r);
                }
            }
            return out;
        }

        /** The page is as tall as the lowest card. */
        @Override public Dimension getPreferredSize() {
            int cw = Math.max(600, getWidth() > 0 ? getWidth() : 1000), bottom = 0;
            for (Rectangle r : resolve(cw).values()) bottom = Math.max(bottom, r.y + r.height);
            // while a card is held the page keeps its height, so the scroll bar does not shrink until it is let go
            if (liveId[0] == null) { frozenH = 0; frozenBase = 0; }
            else { if (frozenBase == 0) frozenBase = getHeight(); frozenH = Math.max(frozenBase, bottom + 6); return new Dimension(100, frozenH); }
            return new Dimension(100, bottom + 6);
        }
        int frozenH, frozenBase;

        /** Cards that are not held glide to their places with the spring (see step); with animations off they jump there. */
        @Override public void doLayout() {
            int cw = Math.max(600, getWidth());
            java.util.Map<String, Rectangle> t = resolve(cw);
            for (java.util.Map.Entry<String, Floating> e : cards.entrySet()) {
                Rectangle r = t.get(e.getKey());
                double[] p = st.get(e.getKey());
                if (p == null || e.getKey().equals(liveId[0]) || Look.animOff()) {
                    st.put(e.getKey(), new double[]{r.x, r.y, 0, 0});
                    e.getValue().setBounds(r);
                } else e.getValue().setBounds((int) Math.round(p[0]), (int) Math.round(p[1]), r.width, r.height);
            }
            if (spring == null) {
                spring = new javax.swing.Timer(15, ev -> step());
                spring.setRepeats(true);
            }
            if (!spring.isRunning()) spring.start();
        }

        /** One tick of a bouncy spring pulling each free card to its target. */
        void step() {
            int cw = Math.max(600, getWidth());
            java.util.Map<String, Rectangle> t = resolve(cw);
            boolean busy = false;
            for (java.util.Map.Entry<String, Floating> e : cards.entrySet()) {
                Rectangle r = t.get(e.getKey());
                double[] p = st.get(e.getKey());
                if (p == null || e.getKey().equals(liveId[0])) continue;
                double dx = r.x - p[0], dy = r.y - p[1];
                // a bouncy spring: overshoots a little and settles
                p[2] = (p[2] + dx * 0.30) * 0.60;
                p[3] = (p[3] + dy * 0.30) * 0.60;
                p[0] += p[2];
                p[1] += p[3];
                if (Math.abs(dx) < 0.5 && Math.abs(dy) < 0.5 && Math.abs(p[2]) < 0.3 && Math.abs(p[3]) < 0.3) { p[0] = r.x; p[1] = r.y; p[2] = 0; p[3] = 0; }
                else busy = true;
                e.getValue().setBounds((int) Math.round(p[0]), (int) Math.round(p[1]), r.width, r.height);
            }
            if (!busy && spring != null) spring.stop();
        }
    }

    /** The right-click menu of a card (hide, reset, manage). One menu is shared by all cards; it remembers which card it was opened on. */
    private final class CardMenu {
        final JPopupMenu menu = Look.popup();
        final String[] menuId = {null};
        final JMenuItem hideItem, removeItem;

        CardMenu(java.util.Map<String, Floating> cards) {
            hideItem = Look.menuItem(menu, "Hide this card", e -> { if (menuId[0] != null) { java.util.Set<String> h = hidden(); h.add(menuId[0]); saveHidden(h); ctx.changed(); } });
            removeItem = Look.menuItem(menu, "Remove this spacer", e -> {
                if (menuId[0] == null) return;
                java.util.List<String> l = spacers(); l.remove(menuId[0]); saveSpacers(l); clear(menuId[0]); ctx.changed();
            });
            Look.menuItem(menu, "Reset this card", e -> { if (menuId[0] != null) clear(menuId[0]); ctx.changed(); });
            Look.menuSeparator(menu);
            Look.menuItem(menu, "Manage cards...", e -> manageCards());
            Look.menuItem(menu, "Reset all cards", e -> { for (String id : cards.keySet()) clear(id); ctx.changed(); });
        }

        /** Opens the menu for a card; spacers get "Remove this spacer" in place of "Hide this card". */
        void show(MouseEvent e, Floating card) {
            menuId[0] = card.id;
            hideItem.setVisible(!card.id.startsWith("spacer"));
            removeItem.setVisible(card.id.startsWith("spacer"));
            menu.show(e.getComponent(), e.getX(), e.getY());
        }
    }

    /** Moves and resizes one card with the mouse: grab the middle to move it, an edge or corner to resize it. Opens the card menu on right-click. */
    private final class CardDrag extends MouseAdapter {
        final Floating card;
        final Board canvas;
        final java.util.Map<String, Floating> cards;
        final Rectangle[] live;
        final String[] liveId;
        final java.util.List<java.util.function.Supplier<java.util.Map<String, Rectangle>>> resolver;
        final CardMenu popup;

        CardDrag(Floating card, Board canvas, java.util.Map<String, Floating> cards, Rectangle[] live, String[] liveId,
                 java.util.List<java.util.function.Supplier<java.util.Map<String, Rectangle>>> resolver, CardMenu popup) {
            this.card = card;
            this.canvas = canvas;
            this.cards = cards;
            this.live = live;
            this.liveId = liveId;
            this.resolver = resolver;
            this.popup = popup;
        }

        int mode;                 // 0 none, 1 move, 2 right, 4 bottom, 8 left, 16 top (add them up for corners)
        Point start;
        Rectangle startBounds;

        int zone(MouseEvent e) {
            Point p = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), card);
            int z = 0;
            int sx = Look.skin == null ? 0 : Look.skin.shadowDx, sy = Look.skin == null ? 0 : Look.skin.shadowDy;        // a theme's shadow is not part of the card you see
            if (p.x >= card.getWidth() - sx - EDGE) z |= 2; else if (p.x < EDGE) z |= 8;
            if (p.y >= card.getHeight() - sy - EDGE) z |= 4; else if (p.y < EDGE) z |= 16;
            return z == 0 ? 1 : z;
        }

        @Override public void mouseMoved(MouseEvent e) {
            int z = zone(e);
            int cur = z == 1 ? Cursor.MOVE_CURSOR : z == 2 ? Cursor.E_RESIZE_CURSOR : z == 4 ? Cursor.S_RESIZE_CURSOR : z == 8 ? Cursor.W_RESIZE_CURSOR : z == 16 ? Cursor.N_RESIZE_CURSOR
                : z == 6 ? Cursor.SE_RESIZE_CURSOR : z == 10 ? Cursor.SW_RESIZE_CURSOR : z == 18 ? Cursor.NE_RESIZE_CURSOR : Cursor.NW_RESIZE_CURSOR;
            Cursors.set(card, Cursors.of(cur));
        }

        /** Right-click opens the card menu; a left press remembers where the card was and how low it may be dragged. */
        @Override public void mousePressed(MouseEvent e) {
            if (e.isPopupTrigger()) { popup.show(e, card); return; }
            if (!SwingUtilities.isLeftMouseButton(e)) return;
            mode = zone(e);
            start = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), canvas);
            startBounds = card.getBounds();
            floorFix = 0;                                  // the lowest the card may go: just under the lowest other card as laid out right now (before anything is pushed)
            for (String oid : cards.keySet()) if (!oid.equals(card.id)) { Rectangle o = canvas.rect(oid, Math.max(600, canvas.getWidth())); floorFix = Math.max(floorFix, o.y + o.height + GAPC); }
            canvas.setComponentZOrder(card, 0);          // the card you hold is on top
        }

        private Point lastScreen;
        private int floorFix;
        private javax.swing.Timer scroller;

        /** While dragging: follow the pointer, and near the top or bottom edge of the page keep scrolling it. */
        @Override public void mouseDragged(MouseEvent e) {
            if (mode == 0 || start == null) return;
            lastScreen = e.getLocationOnScreen();
            dragTo(SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), canvas));
            if (mode == 1 && scroller == null) {                       // near the top or bottom edge the page scrolls by itself, so a card can be carried past a tall one
                scroller = new javax.swing.Timer(16, t -> {
                    JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, canvas);
                    if (sp == null || lastScreen == null || mode == 0) return;
                    Point vp = new Point(lastScreen);
                    SwingUtilities.convertPointFromScreen(vp, sp.getViewport());
                    int h = sp.getViewport().getHeight(), zone = Math.max(40, h / 8), step = 0;
                    if (vp.y < zone) step = -Math.max(4, (zone - vp.y) / 3);
                    else if (vp.y > h - zone) step = Math.max(4, (vp.y - (h - zone)) / 3);
                    if (step == 0) return;
                    Point pos = sp.getViewport().getViewPosition();
                    int maxY = Math.max(0, canvas.getHeight() - h);
                    int ny = Math.max(0, Math.min(maxY, pos.y + step));
                    if (ny == pos.y) return;
                    sp.getViewport().setViewPosition(new Point(pos.x, ny));
                    Point cp = new Point(lastScreen);
                    SwingUtilities.convertPointFromScreen(cp, canvas);
                    dragTo(cp);
                });
                scroller.start();
            }
        }

        /** Works out the new bounds of the held card for the pointer position: move or resize, snap to its neighbours, never smaller than its text needs. */
        private void dragTo(Point now) {
            int dx = now.x - start.x, dy = now.y - start.y, cw = Math.max(600, canvas.getWidth());
            Rectangle b = new Rectangle(startBounds);
            if (mode == 1) {
                b.x = Math.max(0, Math.min(cw - b.width, startBounds.x + dx));
                b.y = Math.max(0, startBounds.y + dy);
            } else {
                int right = startBounds.x + startBounds.width, bottom = startBounds.y + startBounds.height;
                if ((mode & 2) != 0) b.width = Math.max(card.minW, Math.min(cw - b.x, startBounds.width + dx));
                if ((mode & 8) != 0) { b.x = Math.max(0, Math.min(right - card.minW, startBounds.x + dx)); b.width = right - b.x; }
                if ((mode & 4) != 0) b.height = Math.max(card.minH, Math.min(1200, startBounds.height + dy));
                if ((mode & 16) != 0) { b.y = Math.max(0, Math.min(bottom - card.minH, startBounds.y + dy)); b.height = bottom - b.y; }
            }
            java.util.List<Rectangle> others = new java.util.ArrayList<>();
            for (String oid : cards.keySet()) if (!oid.equals(card.id)) others.add(canvas.rect(oid, cw));
            snap(b, mode, card.id, cw, others);
            if (mode != 1) {                                 // never smaller than the card's own text needs
                int right = startBounds.x + startBounds.width, bottom = startBounds.y + startBounds.height;
                if (b.width < card.minW) { b.width = card.minW; if ((mode & 8) != 0) b.x = right - b.width; }
                int need = canvas.fit(card.id, b.width);
                if (b.height < need) { b.height = need; if ((mode & 16) != 0) b.y = bottom - b.height; }
            }
            b.x = Math.max(0, Math.min(cw - b.width, b.x));
            b.y = Math.max(0, b.y);
            if (mode == 1) {
                // once the middle of the held card is below the middle of another card it sits under that card instead of pushing it down, so a tall card can be passed
                for (int guard = 0, moved = 1; moved == 1 && guard < 40; guard++) {
                    moved = 0;
                    for (Rectangle o : others) {
                        Rectangle gr = new Rectangle(o);
                        gr.grow(GAPC / 2, GAPC / 2);
                        if (gr.intersects(b) && o.y + o.height / 2 <= b.y + b.height / 2 && b.y < o.y + o.height + GAPC) { b.y = o.y + o.height + GAPC; moved = 1; }
                    }
                }
                b.y = Math.min(b.y, floorFix);                  // and never lower than just under the lowest other card
            }
            live[0] = b;
            liveId[0] = card.id;
            canvas.liveMode = mode == 1 ? 0 : mode;
            canvas.revalidate();
        }

        /** Letting go saves where every card sits (and the widths of cards that were squeezed) as a share of the page width. */
        @Override public void mouseReleased(MouseEvent e) {
            if (e.isPopupTrigger()) { popup.show(e, card); return; }
            if (mode == 0) return;
            int m = mode;
            mode = 0;
            if (scroller != null) { scroller.stop(); scroller = null; }
            Rectangle b = live[0] != null && card.id.equals(liveId[0]) ? live[0] : card.getBounds();
            java.util.Map<String, Rectangle> landed = resolver.get(0).get();      // with the held card still fixed
            live[0] = null;
            liveId[0] = null;
            canvas.liveMode = 0;
            if (b.equals(startBounds)) return;                 // a plain click
            // everything rises to the nearest place above it: the top of the page or just under the card above
            java.util.Map<String, Rectangle> fin = new java.util.LinkedHashMap<>();
            for (java.util.Map.Entry<String, Rectangle> o : landed.entrySet()) fin.put(o.getKey(), new Rectangle(o.getValue()));
            fin.put(card.id, new Rectangle(b));
            java.util.List<String> byY = new java.util.ArrayList<>(fin.keySet());
            java.util.Collections.sort(byY, (p1, p2) -> fin.get(p1).y != fin.get(p2).y ? Integer.compare(fin.get(p1).y, fin.get(p2).y) : Integer.compare(fin.get(p1).x, fin.get(p2).x));
            java.util.List<Rectangle> above = new java.util.ArrayList<>();
            for (String id : byY) {
                Rectangle r = fin.get(id);
                int top = 0;
                for (Rectangle o : above) if (o.x < r.x + r.width && r.x < o.x + o.width) top = Math.max(top, o.y + o.height + GAPC);
                if (top < r.y) r.y = top;
                above.add(r);
            }
            final int refNow = Math.max(600, canvas.getWidth());
            for (java.util.Map.Entry<String, Rectangle> o : fin.entrySet()) {
                ctx.store().setPref(o.getKey() + "_cw", String.valueOf(refNow));
                ctx.store().setPref(o.getKey() + "_x", String.valueOf(o.getValue().x));
                ctx.store().setPref(o.getKey() + "_y", String.valueOf(o.getValue().y));
            }
            if ((m & 10) != 0) {
                ctx.store().setPref(card.id + "_w", String.valueOf(b.width));
                for (java.util.Map.Entry<String, Rectangle> o : fin.entrySet())            // neighbours that were squeezed keep their new width
                    if (!o.getKey().equals(card.id) && o.getValue().width != canvas.rect(o.getKey(), refNow).width) ctx.store().setPref(o.getKey() + "_w", String.valueOf(o.getValue().width));
            }
            if ((m & 20) != 0) ctx.store().setPref(card.id + "_h", String.valueOf(b.height));
            ctx.changed();
        }
    }

    /** The height a card needs at a given width. */
    private static int autoHeight(Floating f, int w) {
        f.setSize(w, 4000);
        f.validate();
        return f.getPreferredSize().height;
    }

    /** Presets: 1 standard, 2 everything in one column, 3 the showcase right under your level. */
    private void applyLayout(int which) {
        for (String id : IDS) clear(id);
        if (which == 1) return;
        Store s = ctx.store();
        String[] order = which == 2 ? IDS : new String[]{"recent", "hero", "showcase", "challenges", "rare", "achshow", "badges", "goals"};
        java.util.Set<String> off = hidden();
        int y = 0;
        for (String id : order) {
            if (off.contains(id)) continue;
            int h = id.equals("recent") ? recentH() : id.equals("hero") ? Math.round(210 * Math.max(1f, Look.scale)) : id.equals("badges") ? -1 : id.equals("goals") ? goalsH() : cardH(id);
            s.setPref(id + "_x", "0"); s.setPref(id + "_w", "5000"); s.setPref(id + "_y", String.valueOf(y));
            if (h > 0) { s.setPref(id + "_h", String.valueOf(h)); y += h + 16; }
        }
    }

    private void clear(String id) {
        for (String k : new String[]{"_x", "_y", "_w", "_h", "_cw"}) ctx.store().setPref(id + k, "");
    }

    /** Listens on the card and on everything inside it (except buttons and text boxes), so you can grab it anywhere. */
    private static void attach(Component c, MouseAdapter l) {
        if (c instanceof AbstractButton || c instanceof javax.swing.text.JTextComponent || c instanceof JScrollBar || c instanceof JSlider) return;     // a scroll bar inside a card is for scrolling, not for moving the card
        c.addMouseListener(l);
        c.addMouseMotionListener(l);
        if (c instanceof Container) for (Component k : ((Container) c).getComponents()) attach(k, l);
    }

    private JComponent hero() {
        final Store s = ctx.store();
        final Xp.Profile p = Xp.profile(s);
        Challenges.State ch = Challenges.peek(s, ctx.now(), ctx.tz());
        Look.Card card = new Look.Card(new BorderLayout(18, 0), 18);
        JPanel ring = new JPanel(new GridBagLayout());
        ring.setOpaque(false);
        ring.add(new LevelRing(p, Math.round(Look.ringSize * Math.max(1f, Look.scale))));
        if (Look.ringOn) card.add(ring, BorderLayout.WEST);

        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JPanel nameRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        nameRow.setOpaque(false);
        final String avatarUrl = s.pref("steam_avatar", "");
        if (!avatarUrl.isEmpty()) nameRow.add(new Avatar(avatarUrl, Math.round(Look.picSize * Math.max(1f, Look.scale))));
        nameRow.add(Look.label(Showcase.profileName(s), Look.nameSize, Look.text, true));
        nameRow.add(new TitleIcon(Xp.titleIndex(p.level), Math.max(28, Look.nameSize), true));
        JLabel sub = Look.label((p.prestige > 0 ? "\u2605 " + Xp.prestigeName(p.prestige) + " " + p.prestige + "  \u2022  " : "") + p.title + "  \u2022  Level " + p.level, 14, p.prestige > 0 ? Look.prestigeColour(p.prestige) : Look.acc, true);
        Look.Bar bar = new Look.Bar(p.frac, 10);
        JLabel nums = Look.count(Look.num(p.xp) + " XP   \u2022   " + (p.maxed ? "level 100 reached: you can prestige" : Look.num(p.toNext()) + " XP to level " + (p.level + 1)), 12, Look.muted, false);
        StringBuilder facts = new StringBuilder();
        if (!s.pref("steam_level", "").isEmpty()) facts.append("Steam level ").append(s.pref("steam_level", ""));
        try {
            long since = Long.parseLong(s.pref("steam_since", ""));
            if (facts.length() > 0) facts.append("   \u2022   ");
            facts.append("On Steam since ").append(java.time.Instant.ofEpochSecond(since).atZone(java.time.ZoneId.systemDefault()).getYear());
        } catch (NumberFormatException e) { /* hidden or not read yet */ }
        if (!s.pref("ra_user", "").isEmpty()) { if (facts.length() > 0) facts.append("   \u2022   "); facts.append("RetroAchievements: ").append(s.pref("ra_user", "")); }
        JLabel factsLabel = Look.label(facts.length() == 0 ? " " : facts.toString(), 12, Look.muted, false);
        // everything being played right now: the Steam game and every emulator game started from the app; Settings > Profile look can narrow it
        final java.util.List<String> nowLines = new java.util.ArrayList<>();
        String nowShow = s.pref("now_show", "all");
        int npId = app.achievementtracker.core.NowPlaying.app(s);
        if (npId > 0 && !nowShow.equals("emu")) {
            long mins = app.achievementtracker.core.NowPlaying.since(s) > 0 ? Math.max(0, (ctx.now() / 1000 - app.achievementtracker.core.NowPlaying.since(s)) / 60) : 0;
            nowLines.add("\u25B6 Playing now: " + app.achievementtracker.core.NowPlaying.title(s, npId, app.achievementtracker.core.NowPlaying.name(s)) + (mins > 0 ? "  (" + Emu.duration(mins * 60) + ")" : ""));
        }
        if (!nowShow.equals("steam")) {
            for (app.achievementtracker.core.Models.RetroGame rg : s.retroGames()) if (Emu.running(rg.id)) {
                long secs = Emu.runningSeconds(rg.id);
                nowLines.add("\u25B6 Playing now: " + rg.title + " (" + (rg.console == null || rg.console.isEmpty() ? "" : rg.console + " ") + "emulator)" + (secs >= 60 ? "  (" + Emu.duration(secs) + ")" : ""));
            }
        }
        final java.util.List<JLabel> nowLabels = new java.util.ArrayList<>();
        for (String line : nowLines) { JLabel l = Look.label(line, 13, Look.acc, true); l.setAlignmentX(LEFT_ALIGNMENT); nowLabels.add(l); }
        for (JComponent c : new JComponent[]{nameRow, sub, bar, nums, factsLabel}) c.setAlignmentX(LEFT_ALIGNMENT);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
        mid.add(Box.createVerticalGlue());
        mid.add(nameRow);
        mid.add(Box.createVerticalStrut(2));
        mid.add(sub);
        for (JLabel l : nowLabels) { mid.add(Box.createVerticalStrut(2)); mid.add(l); }
        mid.add(Box.createVerticalStrut(10));
        mid.add(bar);
        mid.add(Box.createVerticalStrut(6));
        mid.add(nums);
        mid.add(Box.createVerticalStrut(4));
        mid.add(factsLabel);
        mid.add(Box.createVerticalGlue());
        card.add(mid, BorderLayout.CENTER);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        JLabel st = Look.count(ch.streak + (ch.streak == 1 ? " day" : " days"), 22, ch.streak > 0 ? Look.acc : Look.muted, true);
        JLabel stl = Look.label("challenge streak", 12, Look.muted, false);
        JLabel base = Look.label(Look.num(p.base) + " earned + " + Look.num(p.bonus) + " bonus", 11, Look.muted, false);
        st.setAlignmentX(RIGHT_ALIGNMENT); stl.setAlignmentX(RIGHT_ALIGNMENT); base.setAlignmentX(RIGHT_ALIGNMENT);
        right.add(Box.createVerticalGlue());
        right.add(st); right.add(stl); right.add(Box.createVerticalStrut(8)); right.add(base);
        right.add(Box.createVerticalGlue());
        if (p.prestige > 0) {
            JPanel east = new JPanel(new BorderLayout(10, 0));
            east.setOpaque(false);
            east.add(new TrophyShowcase(p.prestige, 124), BorderLayout.WEST);
            east.add(right, BorderLayout.CENTER);
            card.add(east, BorderLayout.EAST);
        } else card.add(right, BorderLayout.EAST);
        return card;
    }

    /** Your prestige trophy, large, on a soft glow in the tier's colour. */
    static final class TrophyShowcase extends JComponent {
        private final int tier, size;
        TrophyShowcase(int tier, int size) { this.tier = tier; this.size = size; setOpaque(false); }
        @Override public Dimension getPreferredSize() { int s = Math.round(size * Look.scale); return new Dimension(s, s); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            int w = getWidth(), h = getHeight(), s = Math.min(w, h);
            Color tint = Look.c(Look.prestigeColour(tier));
            g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Float(w / 2f, h / 2f), s * 0.62f, new float[]{0f, 1f},
                new Color[]{new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 80), new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0)}));
            g.fillRect(0, 0, w, h);
            java.awt.image.BufferedImage img = Look.trophy(tier);
            if (img != null) g.drawImage(img, (w - s) / 2, (h - s) / 2, s, s, null);
            else { g.setColor(tint); g.setFont(Look.f(s * 0.5f / Look.scale, true)); String st = "\u2605"; g.drawString(st, (w - g.getFontMetrics().stringWidth(st)) / 2, (h + g.getFontMetrics().getAscent()) / 2 - 4); }
            g.dispose();
        }
    }

    /** Your Steam picture in a circle. */
    static final class Avatar extends JComponent {
        private final String url;
        private final int size;
        Avatar(String url, int size) { this.url = url; this.size = size; setOpaque(false); }
        @Override public Dimension getPreferredSize() { return new Dimension(size, size); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            java.awt.image.BufferedImage img = Images.getSaved(url, () -> SwingUtilities.invokeLater(this::repaint));
            Shape circle = new java.awt.geom.Ellipse2D.Float(0, 0, size, size);
            g.setColor(Look.c(Look.track));
            g.fill(circle);
            if (img != null) { Graphics2D gp = (Graphics2D) g.create(); gp.clip(circle); Images.cover(gp, img, 0, 0, size, size); gp.dispose(); }
            g.setColor(Look.c(Look.line));
            g.draw(new java.awt.geom.Ellipse2D.Float(0.5f, 0.5f, size - 1, size - 1));
            g.dispose();
        }
    }

    /** The level number inside a ring that fills as you earn XP. */
    static final class LevelRing extends JComponent {
        final Xp.Profile p;
        final int size;
        LevelRing(Xp.Profile p, int size) { this.p = p; this.size = size; }
        @Override public Dimension getPreferredSize() { return new Dimension(size, size); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int t = Math.min(Look.ringThick, size / 3), d = size - t;
            double k = size / 104.0;
            int style = Look.ringStyle;
            double sweep = 360 * Math.max(0.02, p.frac * Look.intro);
            int skinFill = Look.skin == null ? -1 : Look.ringColour(Look.skin.ringFill), skinTrack = Look.skin == null ? -1 : Look.ringColour(Look.skin.ringTrack);
            int trackCol = Look.ringTrack >= 0 ? Look.ringTrack : skinTrack >= 0 ? skinTrack : Look.track, fillCol = Look.ringFill >= 0 ? Look.ringFill : skinFill >= 0 ? skinFill : Look.acc;
            int segs = Look.skin == null ? 40 : Look.skin.ringSegments;
            boolean glow = Look.skin != null && Look.skin.ringGlow;
            if (style >= 3) {
                Rings.paint(g, style, size, t, Math.max(0.02, p.frac * Look.intro), fillCol, trackCol, segs, glow);
            } else if (style == 2) {                                    // segmented: forty small arcs, the earned ones filled
                int n = segs;
                g.setStroke(new BasicStroke(t, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
                for (int i = 0; i < n; i++) {
                    boolean on = (i + 0.5) * 360.0 / n <= sweep || (i == 0 && p.frac > 0);
                    g.setColor(Look.c(on ? fillCol : trackCol));
                    g.draw(new Arc2D.Double(t / 2.0, t / 2.0, d, d, 90 - i * 360.0 / n, -360.0 / n * 0.72, Arc2D.OPEN));
                }
            } else {
                g.setStroke(new BasicStroke(t, style == 1 ? BasicStroke.CAP_BUTT : BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(Look.c(trackCol));
                g.drawOval(t / 2, t / 2, d, d);
                if (glow) { g.setColor(new Color((Look.c(fillCol).getRGB() & 0xffffff) | 0x32000000, true)); g.setStroke(new BasicStroke(t * 2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(new Arc2D.Double(t / 2.0, t / 2.0, d, d, 90, -sweep, Arc2D.OPEN)); g.setStroke(new BasicStroke(t, style == 1 ? BasicStroke.CAP_BUTT : BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); }
                g.setColor(Look.c(fillCol));
                g.draw(new Arc2D.Double(t / 2.0, t / 2.0, d, d, 90, -sweep, Arc2D.OPEN));
            }
            // centre the whole block (LEVEL, the number and any prestige star) in the ring, using the real glyph heights
            java.awt.font.FontRenderContext frc = g.getFontRenderContext();
            Font small = Look.f(Math.max(8f, (float) (11 * k)), false), big = Look.f((float) (34 * k), true);
            String s = String.valueOf(Math.max(1, (int) Math.round(p.level * Look.intro)));
            String st = p.prestige > 0 ? "\u2605" + p.prestige : null;
            Font starF = Look.safe(Look.f(Math.max(8f, (float) (12 * k)), true), st == null ? "0" : st);
            double lh = new java.awt.font.TextLayout("LEVEL", small, frc).getBounds().getHeight();
            double nh = new java.awt.font.TextLayout("0", big, frc).getBounds().getHeight();
            double sh = st == null ? 0 : new java.awt.font.TextLayout("0", starF, frc).getBounds().getHeight();
            double gap1 = 7 * k, gap2 = st == null ? 0 : 7 * k;
            double block = lh + gap1 + nh + gap2 + sh;
            double top = (size - block) / 2.0;
            g.setFont(small);
            g.setColor(Look.c(Look.muted));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("LEVEL", (size - fm.stringWidth("LEVEL")) / 2f, (float) (top + lh));
            g.setFont(big);
            g.setColor(Look.c(Look.text));
            fm = g.getFontMetrics();
            g.drawString(s, (size - fm.stringWidth(s)) / 2f, (float) (top + lh + gap1 + nh));
            if (st != null) {
                g.setFont(starF);
                g.setColor(Look.c(Look.prestigeColour(p.prestige)));
                fm = g.getFontMetrics();
                g.drawString(st, (size - fm.stringWidth(st)) / 2f, (float) (top + block));
            }
            g.dispose();
        }
    }

    // ---- goals ------------------------------------------------------------------------------------

    /** The goals you have set, each with its progress bar. Set and remove them on the Highlights page, or add one here. */
    /** Height of the Daily challenges and Showcase row. */
    private static int achH() { return Math.round(380 * Math.max(1f, Look.scale)); }

    private static int cardH(String id) { return id.equals("rare") || id.equals("achshow") ? achH() : rowH(); }

    private static int rowH() { return Math.round(310 * Math.max(1f, Look.scale)); }

    private java.util.Map<String, Floating> shown;

    private int goalsH() {
        int n = app.achievementtracker.core.Extras.goals(ctx.store()).size();
        return Math.round((96 + (n == 0 ? 40 : n * 50)) * Math.max(1f, Look.scale));
    }

    private JComponent goalsCard() {
        final Store s = ctx.store();
        java.util.List<app.achievementtracker.core.Extras.Goal> goals = app.achievementtracker.core.Extras.goals(s);
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 16);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Look.label("Goals", 16, Look.text, true), BorderLayout.WEST);
        int done = 0;
        for (app.achievementtracker.core.Extras.Goal g : goals) if (app.achievementtracker.core.Extras.progress(s, g, ctx.now(), ctx.tz()) >= g.target) done++;
        head.add(Look.label(goals.isEmpty() ? "none set" : done + " of " + goals.size() + " reached", 12, Look.muted, false), BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        if (goals.isEmpty()) {
            JComponent hint = Look.wrapped("Set a target, like 5,000 achievements or 20 games finished, and watch the bar fill here.", 12, Look.muted);
            hint.setAlignmentX(LEFT_ALIGNMENT);
            rows.add(hint);
        }
        for (app.achievementtracker.core.Extras.Goal g : goals) {
            long p = app.achievementtracker.core.Extras.progress(s, g, ctx.now(), ctx.tz());
            boolean ok = p >= g.target;
            JPanel r = new JPanel(new BorderLayout(10, 4));
            r.setOpaque(false);
            r.setAlignmentX(LEFT_ALIGNMENT);
            r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            top.add(new Look.Marquee((ok ? "\u2713  " : "") + app.achievementtracker.core.Extras.title(s, g), 13, ok ? Look.acc : Look.text, true), BorderLayout.CENTER);
            top.add(Look.label(Look.num(Math.min(p, g.target * 100)) + " / " + Look.num(g.target), 12, Look.muted, false), BorderLayout.EAST);
            r.add(top, BorderLayout.NORTH);
            r.add(new Look.Bar(Math.min(1.0, (double) p / g.target), 8), BorderLayout.CENTER);
            rows.add(r);
            rows.add(Box.createVerticalStrut(8));
        }
        card.add(Look.scrollCapped(wrapClear(rows), 4000), BorderLayout.CENTER);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        bb.add(Look.button("Edit goals", false, e -> HighlightsPanel.manageGoals(ctx)));
        bb.add(Look.button("Add a goal", false, e -> HighlightsPanel.addGoal(ctx)));
        card.add(bb, BorderLayout.SOUTH);
        return card;
    }

    // ---- daily challenges -----------------------------------------------------------------------

    private static String challengeTab = Challenges.DAY;
    private int chMinW;

    private JComponent challengesCard() {
        final Challenges.State st = Challenges.peek(ctx.store(), ctx.now(), ctx.tz());
        final String period = challengeTab;
        final List<Challenges.Challenge> list = st.of(period);
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 16);
        JPanel head = new JPanel(new BorderLayout(0, 8));
        head.setOpaque(false);
        JPanel title = new JPanel(new BorderLayout(8, 0));
        title.setOpaque(false);
        title.add(Look.label("Challenges", 16, Look.text, true), BorderLayout.WEST);
        title.add(Look.button("Refresh", false, e -> ctx.updateNow()), BorderLayout.EAST);
        head.add(title, BorderLayout.NORTH);
        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tabs.setOpaque(false);
        String[][] names = {{Challenges.DAY, "Daily"}, {Challenges.WEEK, "Weekly"}, {Challenges.MONTH, "Monthly"}};
        for (final String[] n : names) {
            int d = 0;
            for (Challenges.Challenge c : st.of(n[0])) if (c.done) d++;
            tabs.add(Look.button(n[1] + " " + d + "/" + st.of(n[0]).size(), n[0].equals(period), e -> { challengeTab = n[0]; rebuild(); }));
        }
        head.add(tabs, BorderLayout.CENTER);
        chMinW = tabs.getPreferredSize().width + 2 * 16 + 6;        // the card never gets narrower than its three buttons
        card.add(head, BorderLayout.NORTH);
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        for (final Challenges.Challenge c : list) {
            JPanel r = new JPanel(new BorderLayout(10, 4));
            r.setOpaque(false);
            r.setAlignmentX(LEFT_ALIGNMENT);
            r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            JComponent t = new Look.Marquee((c.done ? "✓  " : "") + c.title, 13, c.done ? Look.acc : Look.text, true);
            if ("pick".equals(c.kind) && !c.ach.isEmpty() && c.gameId > 0) {             // "Unlock X in game Y": click to see that game and achievement
                t.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                t.setToolTipText("Open " + c.ach + " in its game");
                t.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) { GameInfo.show(ctx, c.gameId, "steam", c.ach); }
                });
            }
            JLabel xp = Look.label("+" + c.xp + " XP", 12, c.done ? Look.acc : Look.muted, true);
            JPanel top = new JPanel(new BorderLayout(8, 0));
            top.setOpaque(false);
            top.add(t, BorderLayout.CENTER);
            JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            east.setOpaque(false);
            east.add(xp);
            if (!c.done && st.canSkip(period)) {
                JLabel sk = Look.label("Skip", 12, Look.acc, true);
                sk.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                sk.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        String what = period.equals(Challenges.DAY) ? "today" : period.equals(Challenges.WEEK) ? "this week" : "this month";
                        if (!Sheet.confirm(ctx.frame(), "Swap \"" + c.title + "\" for a different challenge?\n\nYou get one skip " + what + " in this category.", "Skip challenge", "Skip")) return;
                        Challenges.skip(ctx.store(), period, c.id, ctx.now(), ctx.tz());
                        rebuild();
                    }
                });
                east.add(sk);
            }
            top.add(east, BorderLayout.EAST);
            Look.Bar bar = new Look.Bar(c.target == 0 ? 1 : (double) c.progress / c.target, 8);
            JLabel pr = Look.label(c.progressText(), 11, Look.muted, false);
            pr.setHorizontalAlignment(SwingConstants.RIGHT);
            pr.setPreferredSize(new Dimension(Math.round(70 * Look.scale), pr.getPreferredSize().height));
            JPanel barBox = new JPanel(new GridBagLayout());
            barBox.setOpaque(false);
            GridBagConstraints gc = new GridBagConstraints();
            gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1;
            barBox.add(bar, gc);
            JPanel bot = new JPanel(new BorderLayout(8, 0));
            bot.setOpaque(false);
            bot.add(barBox, BorderLayout.CENTER);
            bot.add(pr, BorderLayout.EAST);
            r.add(top, BorderLayout.NORTH);
            r.add(bot, BorderLayout.CENTER);
            rows.add(r);
            rows.add(Box.createVerticalStrut(10));
        }
        card.add(Look.scrollCapped(wrapClear(rows), 4000), BorderLayout.CENTER);
        String foot = period.equals(Challenges.DAY) ? "New every day." : period.equals(Challenges.WEEK)
            ? "New every Monday (" + st.daysLeftWeek + (st.daysLeftWeek == 1 ? " day" : " days") + " left)."
            : "New on the 1st (" + st.daysLeftMonth + (st.daysLeftMonth == 1 ? " day" : " days") + " left).";
        foot += st.canSkip(period) ? " One skip left." : " Skip used.";
        foot += st.allDone(period) ? " Bonus +" + Challenges.bonusXp(period) + " XP earned!" : " Finish all for +" + Challenges.bonusXp(period) + " XP.";
        card.add(new Look.Marquee(foot, 11, Look.muted, false), BorderLayout.SOUTH);
        return card;
    }

    // ---- showcase -------------------------------------------------------------------------------

    private JComponent showcaseCard() {
        final List<Showcase.Item> items = Showcase.items(ctx.store(), ctx.now(), ctx.tz());
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 16);
        JPanel head = new JPanel(new BorderLayout(8, 0));
        head.setOpaque(false);
        head.add(Look.label("Showcase", 16, Look.text, true), BorderLayout.WEST);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btns.setOpaque(false);
        btns.add(Look.button("Edit", false, e -> Dialogs.showcase(ctx)));
        head.add(btns, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(2, 3, 8, 8));
        grid.setOpaque(false);
        for (int i = 0; i < Showcase.MAX; i++) grid.add(i < items.size() ? tile(items.get(i)) : emptyTile());
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    /** Your rarest earned achievements, picked for you: the fewest players have them. */
    private JComponent rareCard() {
        final java.util.List<Showcase.Item> items = app.achievementtracker.core.AchShowcase.rarest(ctx.store(), 3);
        pullAllOnce();
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 16);
        JPanel head = new JPanel(new BorderLayout(8, 0));
        head.setOpaque(false);
        head.add(Look.label("Rarest achievements", 16, Look.text, true), BorderLayout.WEST);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btns.setOpaque(false);
        btns.add(Look.button("Choose", false, e -> Dialogs.achShowcase(ctx, "rare")));
        head.add(btns, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        if (items.isEmpty()) {
            JPanel none = new JPanel(new GridBagLayout());
            none.setOpaque(false);
            Look.centreIn(none, Look.wrappedCentered("They show up here as your games are checked. Press Update now, or Fill from earned dates in Statistics.", 12, Look.muted));
            card.add(none, BorderLayout.CENTER);
            return card;
        }
        JPanel grid = new JPanel(new GridLayout(3, 1, 8, 8));
        grid.setOpaque(false);
        for (int i = 0; i < 3; i++) grid.add(i < items.size() ? tile(items.get(i), () -> shown.get("rare").repaint()) : new JPanel() {{ setOpaque(false); }});
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private static boolean scanTried;
    private static final java.util.concurrent.atomic.AtomicBoolean SCANNING = new java.util.concurrent.atomic.AtomicBoolean();

    /**
     * Pulls everything the achievement cards need, once per run, in the background with progress in the bottom left:
     * first the rarity of games not read yet (older ones), then the picture of every achievement that has none.
     */
    private void pullAllOnce() {
        final Store s = ctx.store();
        if (s.pref("key", "").isEmpty() || s.pref("steam", "").isEmpty()) return;
        if (scanTried || !SCANNING.compareAndSet(false, true)) return;
        scanTried = true;                                                    // once per run: a rate limit must not make the cards ask again and again
        Thread t = new Thread(() -> {
            try {
                app.achievementtracker.core.SteamClient steam = new app.achievementtracker.core.SteamClient(new DesktopHttp(), s.pref("key", ""), s.pref("steam", ""));
                int n = 0;
                try { app.achievementtracker.core.AchShowcase.fillAllIcons(steam, s, (d0, t0, w0) -> true); } catch (RuntimeException e) { /* tried again below */ }
                SwingUtilities.invokeLater(ctx::changed);                       // games already checked (active, completed) get their pictures straight away
                if (!app.achievementtracker.core.AchShowcase.customRare(s) && !app.achievementtracker.core.Rarity.unscanned(s).isEmpty()) {
                    n = app.achievementtracker.core.Rarity.scanAll(steam, s, (done, total, game) -> {
                        if (done % 5 == 0) { final String line = "Reading rare achievements: " + done + " of " + total + " games"; SwingUtilities.invokeLater(() -> ctx.say(line)); }
                        return true;
                    });
                    SwingUtilities.invokeLater(ctx::changed);
                }
                int g = app.achievementtracker.core.AchShowcase.fillAllIcons(steam, s, (done, total, game) -> {
                    if (done % 5 == 0) { final String line = "Loading achievement pictures: " + done + " of " + total + " games"; SwingUtilities.invokeLater(() -> ctx.say(line)); }
                    return true;
                });
                final int fn = n, fg = g;
                SwingUtilities.invokeLater(() -> { ctx.say(fn > 0 || fg > 0 ? "Achievement data updated." : ""); ctx.changed(); });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> ctx.say("Could not load achievement data: " + e.getMessage()));
            } finally { SCANNING.set(false); }
        }, "ach-pull");
        t.setDaemon(true);
        t.start();
    }

    /** Up to six achievements you chose yourself. */
    private JComponent achCard() {
        final java.util.List<Showcase.Item> items = app.achievementtracker.core.AchShowcase.chosen(ctx.store());
        pullAllOnce();
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 16);
        JPanel head = new JPanel(new BorderLayout(8, 0));
        head.setOpaque(false);
        head.add(Look.label("Achievement showcase", 16, Look.text, true), BorderLayout.WEST);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btns.setOpaque(false);
        btns.add(Look.button("Choose", false, e -> Dialogs.achShowcase(ctx)));
        head.add(btns, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(3, 2, 8, 8));
        grid.setOpaque(false);
        for (int i = 0; i < app.achievementtracker.core.AchShowcase.MAX; i++) grid.add(i < items.size() ? tile(items.get(i)) : emptyAch());
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JComponent emptyAch() {
        JComponent c = emptyTile();
        for (java.awt.event.MouseListener l : c.getMouseListeners()) c.removeMouseListener(l);
        c.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { Dialogs.achShowcase(ctx); } });
        return c;
    }

    private JComponent emptyTile() {
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.setColor(Look.c(Look.line));
                g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{4, 4}, 0));
                g.draw(new Look.RR(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 12, 12));
                g.setFont(Look.f(11, false));
                g.setColor(Look.c(Look.muted));
                FontMetrics fm = g.getFontMetrics();
                String s = "+  Add";
                g.drawString(s, (getWidth() - fm.stringWidth(s)) / 2, getHeight() / 2 + fm.getAscent() / 2);
                g.dispose();
            }
        };
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { Dialogs.showcase(ctx); } });
        return c;
    }

    static JComponent tile(final Showcase.Item it) {
        return tile(it, null);
    }

    /** A showcase tile with the game's banner behind the text. `redraw` is called when the picture finishes downloading. */
    static JComponent tile(final Showcase.Item it, final Runnable redraw) {
        final JComponent[] self = new JComponent[1];
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                Color col = Look.c(it.color);
                Shape clip = new Look.RR(0, 0, getWidth(), getHeight(), 12, 12);
                g.setColor(Look.c(ThemeMath.mix(Look.card, col.getRGB() & 0xFFFFFF, 0.16)));
                g.fill(clip);
                java.awt.image.BufferedImage img = it.image.isEmpty() ? null : Images.banner(it.image, () -> SwingUtilities.invokeLater(() -> { if (self[0] != null) self[0].repaint(); if (redraw != null) redraw.run(); }));
                boolean pic = img != null;
                if (pic) {
                    Graphics2D gi = (Graphics2D) g.create();
                    gi.clip(clip);
                    Images.cover(gi, img, 0, 0, getWidth(), getHeight());
                    gi.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 120), 0, getHeight(), new Color(0, 0, 0, 215)));
                    gi.fillRect(0, 0, getWidth(), getHeight());
                    gi.dispose();
                }
                g.setColor(col);
                g.fill(new Look.RR(0, 0, 5, getHeight(), 5, 5));
                int tx = 14;                                                       // where the text starts; an achievement's own picture goes first
                if (it.icon.startsWith("https://")) {
                    java.awt.image.BufferedImage ic = Images.get(it.icon, () -> SwingUtilities.invokeLater(() -> { if (self[0] != null) self[0].repaint(); if (redraw != null) redraw.run(); }));
                    int sz = Math.max(28, Math.min(getHeight() - 20, Math.round(64 * Math.max(1f, Look.scale * 0.8f))));
                    int iy = (getHeight() - sz) / 2;
                    Graphics2D gi = (Graphics2D) g.create();
                    gi.clip(new Look.RR(14, iy, sz, sz, 10, 10));
                    if (ic != null) gi.drawImage(ic, 14, iy, sz, sz, null);
                    else { gi.setColor(new Color(255, 255, 255, 30)); gi.fillRect(14, iy, sz, sz); }
                    gi.dispose();
                    g.setColor(new Color(255, 255, 255, 70));
                    g.draw(new Look.RR(14.5f, iy + 0.5f, sz - 1, sz - 1, 10, 10));
                    tx = 14 + sz + 10;
                }
                g.setFont(Look.f(10, true));
                g.setColor(col);
                String kind = it.type.equals("badge") ? "BADGE" : it.type.equals("retro") ? "RETRO" : it.type.equals("ach") ? "ACHIEVEMENT" : it.type.equals("rare") ? "RARE" : "STEAM";
                g.drawString(kind, tx, 20);
                g.setFont(Look.f(13, true));
                g.setColor(pic ? Color.WHITE : Look.c(Look.text));
                boolean hasDesc = !it.desc.isEmpty();
                drawWrapped(g, it.title, tx, 40, getWidth() - tx - 10, hasDesc ? 1 : 2);
                g.setFont(Look.f(11, false));
                if (hasDesc) {                                                      // what the achievement asks for, in the room between the name and the rarity line
                    int lh = g.getFontMetrics().getHeight(), first = 40 + 17, room = (getHeight() - 12 - lh - first) / lh + 1;
                    g.setColor(pic ? new Color(205, 212, 220) : Look.c(Look.muted));
                    if (room >= 1) drawWrapped(g, it.desc, tx, first, getWidth() - tx - 10, Math.min(3, room));
                }
                g.setColor(pic ? new Color(225, 230, 235) : Look.c(Look.muted));
                FontMetrics fm = g.getFontMetrics();
                String sub = it.subtitle;
                while (sub.length() > 3 && fm.stringWidth(sub) > getWidth() - tx - 10) sub = sub.substring(0, sub.length() - 2);
                g.drawString(sub.length() < it.subtitle.length() ? sub + "\u2026" : sub, tx, getHeight() - 12);
                g.dispose();
            }
        };
        self[0] = c;
        c.setToolTipText(it.title + (it.desc.isEmpty() ? "" : " - " + it.desc) + " - " + it.subtitle);
        return c;
    }

    /** Draws text over at most `lines` lines inside a width. */
    static void drawWrapped(Graphics2D g, String s, int x, int y, int w, int lines) {
        FontMetrics fm = g.getFontMetrics();
        String[] words = s.split(" ");
        StringBuilder line = new StringBuilder();
        int n = 0;
        for (int i = 0; i < words.length; i++) {
            String tryLine = line.length() == 0 ? words[i] : line + " " + words[i];
            if (fm.stringWidth(tryLine) > w && line.length() > 0) {
                if (n == lines - 1) { String last = line + "…"; g.drawString(last, x, y + n * fm.getHeight()); return; }
                g.drawString(line.toString(), x, y + n * fm.getHeight());
                n++;
                line = new StringBuilder(words[i]);
            } else line = new StringBuilder(tryLine);
        }
        String last = line.toString();
        while (last.length() > 3 && fm.stringWidth(last) > w) last = last.substring(0, last.length() - 2) + "…";
        g.drawString(last, x, y + n * fm.getHeight());
    }
}
