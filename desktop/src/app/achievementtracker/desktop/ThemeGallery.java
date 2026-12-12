package app.achievementtracker.desktop;

import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.IntConsumer;

/** A wrapping grid of small cards, each a miniature of the program in one theme. Click one to choose it. */
final class ThemeGallery extends JComponent {

    /** What one card shows: a name, a line under it, and the colours and corner shape of the miniature. */
    static final class Item {
        final String name, sub;
        final int bg, side, card, text, muted, line, track, accent;
        final float radius;
        final boolean outlined;
        final String sideAt;           // left | right | top | bottom
        final boolean navInStart;      // the pages are in a Start menu, so there is no side menu
        Item(String name, String sub, int bg, int side, int card, int text, int muted, int line, int track, int accent, float radius, boolean outlined) {
            this(name, sub, bg, side, card, text, muted, line, track, accent, radius, outlined, "left", false);
        }
        Item(String name, String sub, int bg, int side, int card, int text, int muted, int line, int track, int accent, float radius, boolean outlined, String sideAt, boolean navInStart) {
            this.name = name; this.sub = sub; this.bg = bg; this.side = side; this.card = card; this.text = text; this.muted = muted;
            this.line = line; this.track = track; this.accent = accent; this.radius = radius; this.outlined = outlined;
            this.sideAt = sideAt == null ? "left" : sideAt; this.navInStart = navInStart;
        }

        /** A miniature of a built-in colour theme with the given accent. */
        static Item builtIn(String key, String[] custom, String accentHex) {
            ThemeMath.Theme t = ThemeMath.theme(key, custom, true);
            int side = ThemeMath.mix(t.bg, 0x000000, t.light ? 0.06 : 0.28);
            return new Item(ThemeMath.label(key), "", t.bg, side, t.card, t.text, t.muted, t.line, t.track, ThemeMath.accent(accentHex, t), 1f, false);
        }

        /** A miniature of a theme file: what it does not set comes from the built-in theme it is based on. */
        static Item of(Skin k, String accentHex) {
            ThemeMath.Theme t = ThemeMath.theme(k.base == null || k.base.isEmpty() ? "dark" : k.base, new String[]{"", "", ""}, true);
            int bg = k.bg != null ? k.bg : t.bg, card = k.card != null ? k.card : t.card, text = k.text != null ? k.text : t.text;
            boolean light = ThemeMath.lum(bg) > 0.5;
            int side = k.side != null ? k.side : ThemeMath.mix(bg, 0x000000, light ? 0.06 : 0.28);
            int acc = k.accent != null ? k.accent : ThemeMath.accent(accentHex, t);
            String sub = (k.builtIn ? "" : "Yours") + (k.builtIn || k.author == null || k.author.isEmpty() ? "" : "  ·  ") + (k.builtIn || k.author == null || k.author.isEmpty() ? "" : k.author);
            return new Item(k.name, sub, bg, side, card, text, k.muted != null ? k.muted : t.muted, k.line != null ? k.line : t.line, k.track != null ? k.track : t.track, acc,
                    k.radius, !k.frame.equals("none") && !k.frame.equals("round"), k.sideAt, k.navInStart);
        }
    }

    private final List<Item> items;
    private int selected, hover = -1, cols = 3;
    private final IntConsumer onPick;
    private static final int GAP = 12;

    ThemeGallery(List<Item> items, int selected, IntConsumer onPick) {
        this.items = items;
        this.selected = Math.max(0, Math.min(items.size() - 1, selected));
        this.onPick = onPick;
        setOpaque(false);
        setAlignmentX(LEFT_ALIGNMENT);
        setFocusable(false);
        MouseAdapter m = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { int i = at(e.getX(), e.getY()); if (i != hover) { hover = i; Cursors.set(e.getComponent(), Cursor.getPredefinedCursor(i >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR)); repaint(); } }
            @Override public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
            @Override public void mouseClicked(MouseEvent e) { int i = at(e.getX(), e.getY()); if (i >= 0) { ThemeGallery.this.selected = i; repaint(); if (onPick != null) onPick.accept(i); } }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
    }

    int selected() { return selected; }

    private int cardW() { return Math.round(190 * Look.scale / (20 / 13f) * 1.0f); }
    private int cardH() { return Math.round(cardW() * 0.72f); }

    private int colsFor(int width) { return width > 0 ? Math.max(1, (width + GAP) / (cardW() + GAP)) : 3; }

    private int heightFor(int c) { int rows = (items.size() + c - 1) / Math.max(1, c); return rows * (cardH() + GAP) - GAP; }

    /** Always worked out from the width it has now, so the space it asks for matches what it draws. */
    @Override public Dimension getPreferredSize() {
        int w = getWidth() > 0 ? getWidth() : getParent() != null ? getParent().getWidth() : 0;
        int c = colsFor(w);
        return new Dimension(Math.max(w, 3 * cardW() + 2 * GAP), heightFor(c));
    }

    @Override public Dimension getMinimumSize() { return getPreferredSize(); }

    @Override public void setBounds(int x, int y, int w, int h) {
        super.setBounds(x, y, w, h);
        if (w > 0) {
            cols = colsFor(w);
            if (h != heightFor(cols)) SwingUtilities.invokeLater(() -> { if (getParent() != null && getHeight() != heightFor(colsFor(getWidth()))) revalidate(); });
        }
    }

    private int at(int px, int py) {
        int cw = cardW(), ch = cardH();
        int slack = Math.max(0, getWidth() - (cols * cw + (cols - 1) * GAP)) / (cols > 0 ? cols : 1);
        int w = cw + slack;
        int col = px / (w + GAP), row = py / (ch + GAP);
        if (col >= cols || px % (w + GAP) > w || py % (ch + GAP) > ch) return -1;
        int i = row * cols + col;
        return i < items.size() ? i : -1;
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        g.clipRect(0, 0, getWidth(), getHeight());      // never draw outside this component, even when painted into a picture with no clip
        int cw = cardW(), ch = cardH();
        int slack = Math.max(0, getWidth() - (cols * cw + (cols - 1) * GAP)) / cols;       // the cards share any spare width
        int w = cw + slack;
        for (int i = 0; i < items.size(); i++) {
            int x = (i % cols) * (w + GAP), y = (i / cols) * (ch + GAP);
            paintItem(g, items.get(i), x, y, w, ch, i == selected, i == hover);
        }
        g.dispose();
    }

    private void paintItem(Graphics2D g, Item it, int x, int y, int w, int h, boolean sel, boolean hov) {
        int cr = Math.round(14 * Look.scale / (20 / 13f));
        int labelH = Math.round((it.sub.isEmpty() ? 38 : 62) * Look.scale / (20 / 13f));
        int pw = w, ph = h - labelH;
        float rr = Math.max(0f, Math.min(1.8f, it.radius)) * cr / 1f;
        Shape clip = new RoundRectangle2D.Float(x, y, pw, h, rr * 1.2f, rr * 1.2f);
        Shape old = g.getClip();
        g.clip(clip);
        // the label strip, in the theme's own card colour so every card reads on its own
        g.setColor(new Color(it.card));
        g.fillRect(x, y, pw, h);
        // the miniature
        g.setColor(new Color(it.bg));
        g.fillRect(x, y, pw, ph);
        int sw = Math.max(10, pw / 6), sb = Math.max(11, ph / 6);
        int ix = x + 8, iy = y + 8, iw = pw - 16, ih = ph - 14;       // where the cards go: what the menu leaves over
        g.setColor(new Color(it.side));
        boolean horiz = it.sideAt.equals("top") || it.sideAt.equals("bottom") || it.navInStart;
        if (it.navInStart) {                                          // no menu: a taskbar with a Start button
            g.fillRect(x, y + ph - sb, pw, sb);
            g.setColor(new Color(it.accent));
            g.fill(new RoundRectangle2D.Float(x + 4, y + ph - sb + 3, Math.max(14, pw / 6), sb - 6, 4, 4));
            ih = ph - sb - 14;
        } else if (it.sideAt.equals("radial")) {                       // a half circle at the bottom with chips around it
            int r = Math.max(8, ph / 6), mx = x + pw / 2, by = y + ph - 3;
            g.fill(new java.awt.geom.Arc2D.Float(mx - r, by - r, 2 * r, 2 * r, 0, 180, java.awt.geom.Arc2D.PIE));
            g.setColor(new Color(it.accent));
            for (int k = 0; k < 7; k++) {
                double a = Math.toRadians(168 - k * 26);
                int cxp = (int) (mx + (r + pw * 0.22) * Math.cos(a)), cyp = (int) (by - 4 - (r + 2) * Math.sin(a) * 1.25);
                g.setColor(new Color(k == 0 ? it.accent : it.muted));
                g.fill(new RoundRectangle2D.Float(cxp - 7, cyp - 2, 14, 5, 5, 5));
            }
            ih = ph - r - 20;
        } else if (it.sideAt.equals("top")) {
            g.fillRect(x, y, pw, sb);
            menuRow(g, it, x + 6, y + (sb - 4) / 2, pw - 12);
            iy = y + sb + 6; ih = ph - sb - 12;
        } else if (it.sideAt.equals("bottom")) {
            g.fillRect(x, y + ph - sb, pw, sb);
            menuRow(g, it, x + 6, y + ph - sb + (sb - 4) / 2, pw - 12);
            ih = ph - sb - 14;
        } else {
            boolean right = it.sideAt.equals("right");
            int sx = right ? x + pw - sw : x;
            g.fillRect(sx, y, sw, ph);
            g.setColor(new Color(it.accent));
            g.fill(new RoundRectangle2D.Float(sx + 5, y + 8, sw - 10, 5, 5, 5));
            g.setColor(new Color(it.muted));
            for (int k = 0; k < 3; k++) g.fill(new RoundRectangle2D.Float(sx + 5, y + 20 + k * 9, sw - 10, 4, 4, 4));
            if (right) iw = pw - sw - 16; else { ix = x + sw + 8; iw = pw - sw - 16; }
        }
        int cardRound = Math.round(Math.max(0f, it.radius) * 6);
        int c1h = Math.max(12, (ih - 14) / 2);
        for (int k = 0; k < 2; k++) {
            int cx = ix + k * (iw / 2 + 3), cwid = iw / 2 - 3, cy = iy;
            g.setColor(new Color(it.card));
            g.fill(new RoundRectangle2D.Float(cx, cy, cwid, c1h + 8, cardRound, cardRound));
            g.setColor(new Color(it.line));
            if (it.outlined) { g.setStroke(new BasicStroke(1.4f)); g.draw(new RoundRectangle2D.Float(cx, cy, cwid, c1h + 8, cardRound, cardRound)); }
            g.setColor(new Color(it.text));
            g.fill(new RoundRectangle2D.Float(cx + 6, cy + 7, Math.max(8, cwid * 0.55f), 4, 4, 4));
            g.setColor(new Color(it.track));
            g.fill(new RoundRectangle2D.Float(cx + 6, cy + c1h - 2, cwid - 12, 5, 5, 5));
            g.setColor(new Color(it.accent));
            g.fill(new RoundRectangle2D.Float(cx + 6, cy + c1h - 2, (cwid - 12) * (k == 0 ? 0.7f : 0.4f), 5, 5, 5));
        }
        int by = iy + c1h + 14, bh = iy + ih - by;
        if (bh >= 8) {
            g.setColor(new Color(it.card));
            g.fill(new RoundRectangle2D.Float(ix, by, iw, bh, cardRound, cardRound));
            g.setColor(new Color(it.muted));
            g.fill(new RoundRectangle2D.Float(ix + 6, by + 5, iw * 0.5f, 3, 3, 3));
        }
        // the name
        g.setFont(Look.f(13, true));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(it.text));
        g.drawString(fit(fm, it.name, pw - 20), x + 10, y + ph + fm.getAscent() + 5);
        if (!it.sub.isEmpty()) {
            g.setFont(Look.f(11, false));
            FontMetrics f2 = g.getFontMetrics();
            g.setColor(new Color(it.muted));
            g.drawString(fit(f2, it.sub, pw - 20), x + 10, y + ph + fm.getAscent() + 5 + f2.getHeight());
        }
        g.setClip(old);
        // the outline: the chosen one in the program's accent colour, the one under the pointer lighter
        boolean on = sel || hov;
        g.setStroke(new BasicStroke(sel ? 3f : 1.4f));
        g.setColor(sel ? Look.c(Look.acc) : on ? Look.c(Look.text) : Look.c(Look.line));
        float in = sel ? 1.5f : 0.7f;
        g.draw(new RoundRectangle2D.Float(x + in, y + in, pw - 2 * in, h - 2 * in, rr * 1.2f, rr * 1.2f));
        if (sel) {                                           // a tick in the corner
            int r = 9, cx = x + pw - r - 8, cy = y + 8 + r;
            g.setColor(Look.c(Look.acc));
            g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
            g.setColor(Look.c(Look.onAcc));
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(cx - 4, cy, cx - 1, cy + 3);
            g.drawLine(cx - 1, cy + 3, cx + 4, cy - 3);
        }
    }

    /** The menu as a row of small pills along the top or bottom edge: the chosen one in the accent colour. */
    private static void menuRow(Graphics2D g, Item it, int x, int y, int w) {
        g.setColor(new Color(it.accent));
        g.fill(new RoundRectangle2D.Float(x, y, 16, 4, 4, 4));
        g.setColor(new Color(it.muted));
        for (int k = 1; k < 5 && x + k * 22 + 16 < x + w; k++) g.fill(new RoundRectangle2D.Float(x + k * 22, y, 16, 4, 4, 4));
    }

    private static String fit(FontMetrics fm, String s, int w) {
        if (fm.stringWidth(s) <= w) return s;
        int n = s.length();
        while (n > 1 && fm.stringWidth(s.substring(0, n) + "…") > w) n--;
        return s.substring(0, n) + "…";
    }
}
