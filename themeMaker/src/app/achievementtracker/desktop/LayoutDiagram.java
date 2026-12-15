package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;

/**
 * A picture of the program window cut into areas. Each part of the window is a small label sitting in the area where the theme puts it; drag a
 * label to another area, or to another place in the same area, to move it. The side menu areas follow where the theme puts the side menu.
 * Parts that must stay on screen (the menu and the More button) cannot be dropped in the Hidden area.
 */
final class LayoutDiagram extends JComponent {
    static final Map<String, String> NAMES = new LinkedHashMap<>();
    static final Map<String, String> AREAS = new LinkedHashMap<>();
    static {
        String[][] n = {{"title", "Page title"}, {"search-label", "Search label"}, {"search", "Search box"}, {"filter", "Filter"}, {"import", "Import"}, {"update", "Update"}, {"more", "More"},
            {"tabs", "Page tabs"}, {"brand", "Program name"}, {"nav", "Menu buttons"}, {"level", "Level card"}, {"status", "Status text"}, {"chips", "Status chips"}, {"app-update", "Update notice"}};
        for (String[] x : n) NAMES.put(x[0], x[1]);
        String[][] a = {{"header-left", "Top left"}, {"header-center", "Top middle"}, {"header-right", "Top right"}, {"header-below", "Under the top bar"}, {"sidebar-top", "Side menu: top"}, {"sidebar-bottom", "Side menu: bottom"},
            {"bottom-left", "Bottom left"}, {"bottom-center", "Bottom middle"}, {"bottom-right", "Bottom right"}, {"hidden", "Hidden"}};
        for (String[] x : a) AREAS.put(x[0], x[1]);
    }

    private final LayoutModel lm;
    private final String sidebar;
    private final Runnable onChange;
    private final Map<String, Rectangle> areas = new LinkedHashMap<>();
    private final Map<String, Rectangle> chips = new LinkedHashMap<>();
    private final Set<String> disabled = new HashSet<>();
    private String drag, over, note;
    private Point at = new Point(), grab = new Point();
    private int insert = -1;
    private javax.swing.Timer noteTimer;
    private static final int PAD = 8, CH = 24, GAP = 5;

    LayoutDiagram(LayoutModel lm, String sidebar, Runnable onChange) {
        this.lm = lm;
        this.sidebar = sidebar == null ? "left" : sidebar;
        this.onChange = onChange;
        MouseAdapter m = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                String c = chipAt(e.getPoint());
                if (c == null) return;
                drag = c;
                Rectangle r = chips.get(c);
                grab = new Point(e.getX() - r.x, e.getY() - r.y);
                at = e.getPoint();
                note = null;
                update(e.getPoint());
            }
            @Override public void mouseDragged(MouseEvent e) { if (drag == null) return; at = e.getPoint(); update(e.getPoint()); }
            @Override public void mouseReleased(MouseEvent e) {
                if (drag == null) return;
                String el = drag, region = areaAt(e.getPoint());
                int pos = insert;
                drag = null; over = null; insert = -1;
                if (region != null) {
                    if (drop(el, region, pos)) onChange.run();
                    else tell(NAMES.get(el) + " has to stay on screen, so it cannot be hidden.");
                }
                layoutAll();
                repaint();
            }
            @Override public void mouseMoved(MouseEvent e) { setCursor(Cursor.getPredefinedCursor(chipAt(e.getPoint()) != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR)); }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /** Moves a part; false when that is not allowed. Used by the mouse and by tests. */
    boolean drop(String element, String region, int position) {
        if (disabled.contains(region)) return false;
        return lm.move(element, region, position);
    }

    private void tell(String s) {
        note = s;
        if (noteTimer != null) noteTimer.stop();
        noteTimer = new javax.swing.Timer(2600, e -> { note = null; repaint(); });
        noteTimer.setRepeats(false);
        noteTimer.start();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(540, 520); }
    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
    @Override public Dimension getMinimumSize() { return new Dimension(380, 330); }
    @Override public String getToolTipText(MouseEvent e) { String c = chipAt(e.getPoint()); return c == null ? null : NAMES.get(c) + (Arrange.required(c) ? " (cannot be hidden)" : ""); }

    private String chipAt(Point p) {
        List<String> ks = new ArrayList<>(chips.keySet());
        Collections.reverse(ks);
        for (String k : ks) if (chips.get(k).contains(p)) return k;
        return null;
    }

    private String areaAt(Point p) {
        String best = null;
        for (Map.Entry<String, Rectangle> e : areas.entrySet()) if (e.getValue().contains(p)) best = e.getKey();
        return best;
    }

    private void update(Point p) {
        over = areaAt(p);
        insert = -1;
        if (over != null && !disabled.contains(over)) {
            int n = 0;
            for (String c : lm.in(over)) {
                if (c.equals(drag)) continue;
                Rectangle r = chips.get(c);
                if (r == null) { n++; continue; }
                boolean before = p.y > r.y + r.height || (p.y >= r.y && p.x > r.x + r.width / 2);
                if (before) n++;
            }
            insert = n;
        }
        repaint();
    }

    // ---- geometry ---------------------------------------------------------------------------------------------

    /** Works out where each area is and where each label sits in its area. */
    private void layoutAll() {
        areas.clear();
        chips.clear();
        disabled.clear();
        int w = getWidth(), h = getHeight();
        if (w < 50 || h < 50) return;
        int hiddenH = 52, noteH = 22;
        Rectangle win = new Rectangle(PAD, PAD, w - 2 * PAD, h - 2 * PAD - hiddenH - 8 - noteH);
        int headH = 128, belowH = 48, botH = 74;
        boolean radial = sidebar.equals("radial");
        boolean vertical = sidebar.equals("left") || sidebar.equals("right");
        boolean top = sidebar.equals("top");
        boolean bottom = sidebar.equals("bottom");
        boolean headerAtBottom = false;
        int x0 = win.x + 6, x1 = win.x + win.width - 6, y0 = win.y + 6, y1 = win.y + win.height - 6;
        int sideW = vertical ? Math.round(win.width * 0.26f) : 0;
        int bandH = top || bottom ? 64 : 0;
        int cx0 = x0 + (sidebar.equals("left") ? sideW + 6 : 0), cx1 = x1 - (sidebar.equals("right") ? sideW + 6 : 0);
        int cy0 = y0, cy1 = y1;
        if (top) cy0 += bandH + 6;
        if (bottom) cy1 -= bandH + 6;
        if (vertical) {
            int sx = sidebar.equals("left") ? x0 : x1 - sideW;
            int half = (y1 - y0 - 6) / 2;
            areas.put("sidebar-top", new Rectangle(sx, y0, sideW, half));
            areas.put("sidebar-bottom", new Rectangle(sx, y0 + half + 6, sideW, y1 - y0 - half - 6));
        } else if (top || bottom) {
            int by = top ? y0 : y1 - bandH;
            int half = (x1 - x0 - 6) / 2;
            areas.put("sidebar-top", new Rectangle(x0, by, half, bandH));
            areas.put("sidebar-bottom", new Rectangle(x0 + half + 6, by, x1 - x0 - half - 6, bandH));
        } else {
            int half = (y1 - y0 - 6) / 2;
            areas.put("sidebar-top", new Rectangle(x0, y0, Math.round(win.width * 0.2f), half));
            areas.put("sidebar-bottom", new Rectangle(x0, y0 + half + 6, Math.round(win.width * 0.2f), y1 - y0 - half - 6));
            disabled.add("sidebar-top");
            disabled.add("sidebar-bottom");
            cx0 = x0 + Math.round(win.width * 0.2f) + 6;
        }
        int cw = cx1 - cx0, third = (cw - 12) / 3;
        int lw = Math.round((cw - 12) * 0.22f), mw = Math.round((cw - 12) * 0.2f), rw = cw - 12 - lw - mw;
        areas.put("header-left", new Rectangle(cx0, cy0, lw, headH));
        areas.put("header-center", new Rectangle(cx0 + lw + 6, cy0, mw, headH));
        areas.put("header-right", new Rectangle(cx0 + lw + mw + 12, cy0, rw, headH));
        areas.put("header-below", new Rectangle(cx0, cy0 + headH + 6, cw, belowH));
        areas.put("bottom-left", new Rectangle(cx0, cy1 - botH, third, botH));
        areas.put("bottom-center", new Rectangle(cx0 + third + 6, cy1 - botH, third, botH));
        areas.put("bottom-right", new Rectangle(cx0 + 2 * (third + 6), cy1 - botH, cw - 2 * (third + 6), botH));
        areas.put("hidden", new Rectangle(PAD, win.y + win.height + 8, w - 2 * PAD, hiddenH));
        for (Map.Entry<String, Rectangle> e : areas.entrySet()) {
            Rectangle r = e.getValue();
            int x = r.x + 4, y = r.y + 17;
            FontMetrics fm = getFontMetrics(Look.f(11, true));
            List<String> in = lm.in(e.getKey());
            for (String c : in) {
                if (c.equals(drag)) continue;
                int cwid = fm.stringWidth(NAMES.get(c)) + 18;
                if (x + cwid > r.x + r.width - 3 && x > r.x + 4) { x = r.x + 4; y += CH + 3; }
                chips.put(c, new Rectangle(x, y, cwid, CH));
                x += cwid + GAP;
            }
        }
    }

    @Override public void doLayout() { layoutAll(); }
    @Override public void setBounds(int x, int y, int w, int h) { super.setBounds(x, y, w, h); layoutAll(); }

    // ---- painting -----------------------------------------------------------------------------------------------

    @Override protected void paintComponent(Graphics g0) {
        layoutAll();
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        int w = getWidth(), h = getHeight();
        Color text = Look.c(Look.text), muted = Look.c(Look.muted), acc = Look.c(Look.acc), line = Look.c(Look.line);
        int hiddenTop = areas.containsKey("hidden") ? areas.get("hidden").y : h;
        g.setColor(Look.c(Look.bg));
        g.fillRoundRect(PAD, PAD, w - 2 * PAD, hiddenTop - 8 - PAD, 14, 14);
        g.setColor(line);
        g.drawRoundRect(PAD, PAD, w - 2 * PAD, hiddenTop - 8 - PAD, 14, 14);
        // the page in the middle
        Rectangle hb = areas.get("header-below"), bl = areas.get("bottom-left");
        if (hb != null && bl != null) {
            int px = hb.x, py = hb.y + hb.height + 6, pw = hb.width, ph = bl.y - 6 - py;
            if (ph > 10) {
                g.setColor(new Color(muted.getRed(), muted.getGreen(), muted.getBlue(), 28));
                g.fillRoundRect(px, py, pw, ph, 10, 10);
                g.setColor(muted);
                g.setFont(Look.f(12, false));
                String s = "the page";
                g.drawString(s, px + (pw - g.getFontMetrics().stringWidth(s)) / 2, py + ph / 2 + 4);
            }
        }
        for (Map.Entry<String, Rectangle> e : areas.entrySet()) {
            String id = e.getKey();
            Rectangle r = e.getValue();
            boolean off = disabled.contains(id), hot = drag != null && id.equals(over) && !off;
            boolean bad = hot && drag != null && !lm.allowed(drag, id);
            Color fill = Look.c(Look.card);
            g.setColor(hot ? new Color((bad ? 0xE5 : acc.getRed()), (bad ? 0x53 : acc.getGreen()), (bad ? 0x4B : acc.getBlue()), 60) : fill);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            g.setColor(hot ? (bad ? new Color(0xE5534B) : acc) : off ? new Color(line.getRed(), line.getGreen(), line.getBlue(), 90) : line);
            g.setStroke(hot ? new BasicStroke(2f) : new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f));
            g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 10, 10);
            g.setStroke(new BasicStroke(1f));
            g.setFont(Look.f(10, true));
            g.setColor(off ? new Color(muted.getRed(), muted.getGreen(), muted.getBlue(), 120) : muted);
            String label = AREAS.get(id) + (off ? " (not used)" : "");
            Shape oc = g.getClip();
            g.clipRect(r.x, r.y, r.width, r.height);
            g.drawString(label, r.x + 6, r.y + 12);
            g.setClip(oc);
            if (off) continue;
            if (hot && insert >= 0 && !bad) drawInsert(g, id, acc);
        }
        for (Map.Entry<String, Rectangle> e : chips.entrySet()) drawChip(g, e.getKey(), e.getValue(), false);
        if (drag != null) {
            FontMetrics fm = g.getFontMetrics(Look.f(11, true));
            Rectangle r = new Rectangle(at.x - grab.x, at.y - grab.y, fm.stringWidth(NAMES.get(drag)) + 18, CH);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.88f));
            drawChip(g, drag, r, true);
            g.setComposite(AlphaComposite.SrcOver);
        }
        g.setFont(Look.f(12, false));
        g.setColor(note != null ? new Color(0xE5534B) : muted);
        g.drawString(note != null ? note : "Drag a label to move it.", PAD + 2, h - 6);
        g.dispose();
    }

    private void drawInsert(Graphics2D g, String region, Color acc) {
        List<String> in = new ArrayList<>(lm.in(region));
        in.remove(drag);
        Rectangle r = areas.get(region);
        int x, y;
        if (insert < in.size() && chips.containsKey(in.get(insert))) { Rectangle c = chips.get(in.get(insert)); x = c.x - 3; y = c.y; }
        else if (!in.isEmpty() && chips.containsKey(in.get(in.size() - 1))) { Rectangle c = chips.get(in.get(in.size() - 1)); x = c.x + c.width + 2; y = c.y; }
        else { x = r.x + 5; y = r.y + 17; }
        g.setColor(acc);
        g.fillRoundRect(x, y, 3, CH, 3, 3);
    }

    private void drawChip(Graphics2D g, String id, Rectangle r, boolean lifted) {
        boolean req = Arrange.required(id);
        Color acc = Look.c(Look.acc);
        g.setColor(lifted ? acc : Look.c(Look.chip));
        g.fillRoundRect(r.x, r.y, r.width, r.height, r.height, r.height);
        g.setColor(lifted ? acc : req ? new Color(acc.getRed(), acc.getGreen(), acc.getBlue(), 170) : Look.c(Look.line));
        g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, r.height, r.height);
        g.setFont(Look.f(11, true));
        g.setColor(lifted ? Look.c(Look.onAcc) : Look.c(Look.text));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(NAMES.get(id), r.x + 9, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
    }
}
