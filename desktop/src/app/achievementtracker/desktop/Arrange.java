package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the buttons and bars of the main window go. Every part has a name (an "element") and every area a name (a "region");
 * a theme can put any element in any region, in any order, and choose where the sidebar, the top bar and the status bar sit.
 */
final class Arrange {
    private Arrange() { }

    static final class Place { String in; int order; Place(String in, int order) { this.in = in; this.order = order; } }

    /** The parts, in the order they are listed in docs/theme-reference.md. */
    static final String[] ELEMENTS = {"title", "search-label", "search", "filter", "import", "update", "more", "tabs", "brand", "nav", "level", "status", "chips", "app-update"};
    static final String[] REGIONS = {"header-left", "header-center", "header-right", "header-below", "sidebar-top", "sidebar-bottom", "bottom-left", "bottom-center", "bottom-right", "hidden"};
    /** Parts that must stay on screen so the program can always be used. */
    static boolean required(String element) { return element.equals("nav") || element.equals("more"); }

    private static final String[][] DEFAULTS = {
        {"title", "header-left", "10"}, {"search-label", "header-right", "10"}, {"search", "header-right", "20"}, {"filter", "header-right", "30"},
        {"update", "header-right", "35"}, {"import", "header-right", "40"}, {"more", "header-right", "60"}, {"tabs", "header-below", "10"},
        {"brand", "sidebar-top", "10"}, {"nav", "sidebar-top", "20"}, {"level", "sidebar-bottom", "10"},
        {"status", "bottom-center", "10"}, {"chips", "bottom-right", "10"}, {"app-update", "bottom-right", "20"}};

    /** The menu items (for navIcons). */
    static final String[] NAV_IDS = {"profile", "extras", "goals", "levels", "stats", "library", "other", "cards", "social", "settings"};
    static boolean isNavId(String s) { for (String e : NAV_IDS) if (e.equals(s)) return true; return false; }

    static boolean isElement(String s) { for (String e : ELEMENTS) if (e.equals(s)) return true; return false; }
    static boolean isRegion(String s) { for (String e : REGIONS) if (e.equals(s)) return true; return false; }

    /** The built-in places with the theme's changes on top. */
    static Map<String, Place> resolve(Skin k) {
        Map<String, Place> m = new LinkedHashMap<>();
        for (String[] d : DEFAULTS) m.put(d[0], new Place(d[1], Integer.parseInt(d[2])));
        if (k != null) for (Map.Entry<String, Place> e : k.place.entrySet()) {
            Place p = m.get(e.getKey());
            if (p == null) continue;
            if (e.getValue().in != null) p.in = e.getValue().in;
            if (e.getValue().order != Integer.MIN_VALUE) p.order = e.getValue().order;
        }
        return m;
    }

    private static List<JComponent> in(String region, Map<String, Place> places, Map<String, JComponent> el) {
        List<String> ids = new ArrayList<>();
        for (Map.Entry<String, Place> e : places.entrySet()) if (e.getValue().in.equals(region) && el.get(e.getKey()) != null) ids.add(e.getKey());
        ids.sort((a, b) -> places.get(a).order != places.get(b).order ? Integer.compare(places.get(a).order, places.get(b).order) : Integer.compare(index(a), index(b)));
        List<JComponent> out = new ArrayList<>();
        for (String id : ids) out.add(el.get(id));
        return out;
    }

    private static int index(String id) { for (int i = 0; i < ELEMENTS.length; i++) if (ELEMENTS[i].equals(id)) return i; return 99; }

    /** True when the sidebar runs along the top or bottom edge. */
    static boolean horizontalSide(Skin k) { return k != null && (k.sideAt.equals("top") || k.sideAt.equals("bottom")); }

    /** Where `nav` ends up decides whether its buttons stand in a column or a row. */
    static boolean navHorizontal(Skin k, Map<String, Place> places) {
        String r = places.get("nav").in;
        if (r.startsWith("sidebar")) return horizontalSide(k);
        return true;
    }

    private static JPanel flow(int align, int gap) { JPanel p = new JPanel(new FlowLayout(align, gap, 0)); p.setOpaque(false); return p; }

    /** True when the theme puts the level card in the bottom bar. */
    static boolean levelInBar(Skin k) {
        Place p = k == null ? null : k.place.get("level");
        return p != null && p.in.startsWith("bottom");
    }

    private static int gap(Skin k, int def) { return k != null && k.gap > 0 ? k.gap : def; }

    /** The top bar: three groups on one line and a row of its own below (where the page tabs go). */
    static JComponent header(Map<String, JComponent> el, Map<String, Place> pl, Skin k, Color line) {
        boolean bottom = k != null && k.headerAt.equals("bottom");
        JPanel h = new JPanel(new BorderLayout(12, 0));
        h.setOpaque(false);
        JPanel left = flow(FlowLayout.LEFT, gap(k, 8)), centre = flow(FlowLayout.CENTER, gap(k, 8)), right = flow(FlowLayout.RIGHT, gap(k, 8));
        for (JComponent c : in("header-left", pl, el)) left.add(c);
        for (JComponent c : in("header-center", pl, el)) centre.add(c);
        for (JComponent c : in("header-right", pl, el)) right.add(c);
        h.add(left, BorderLayout.WEST);
        h.add(centre, BorderLayout.CENTER);
        h.add(right, BorderLayout.EAST);
        h.setBorder(BorderFactory.createCompoundBorder(
            new javax.swing.border.MatteBorder(bottom ? 1 : 0, 0, bottom ? 0 : 1, 0, line),
            BorderFactory.createEmptyBorder(bottom ? 12 : 0, 0, bottom ? 0 : 12, 0)));
        // one line, every part on the same top edge as the tabs; Update now comes before Import library
        JPanel below = new JPanel();
        below.setOpaque(false);
        below.setLayout(new BoxLayout(below, BoxLayout.X_AXIS));
        boolean firstBelow = true;
        JComponent prevBelow = null;
        for (JComponent c : in("header-below", pl, el)) {
            if (!firstBelow) below.add(Box.createHorizontalStrut(gap(k, 8)));
            if (prevBelow != null && prevBelow == el.get("tabs") && c != el.get("tabs")) {      // a line sets the tabs apart from the buttons beside them (and goes away with the tabs)
                final JComponent tabsC = prevBelow;
                final int lh = Math.max(20, Math.round((c.getPreferredSize().height - 4) / Math.max(1f, Look.scale)));
                final int sg = gap(k, 8);
                JComponent sep = new JComponent() {
                    private boolean on() { return tabsC.isVisible() && tabsC instanceof Container && ((Container) tabsC).getComponentCount() > 0; }
                    @Override public Dimension getPreferredSize() { return on() ? new Dimension(1 + sg, Math.round(lh * Look.scale)) : new Dimension(0, 0); }
                    @Override public Dimension getMaximumSize() { return getPreferredSize(); }
                    @Override protected void paintComponent(Graphics g0) {
                        if (!on()) return;
                        Graphics2D g = (Graphics2D) g0.create();
                        g.setColor(Look.c(Look.skin != null && Look.skin.border != null ? Look.skin.border : Look.line));
                        g.fillRect(0, 0, 1, getHeight());
                        g.dispose();
                    }
                };
                sep.setAlignmentY(Component.TOP_ALIGNMENT);
                below.add(sep);
            }
            prevBelow = c;
            firstBelow = false;
            c.setAlignmentY(Component.TOP_ALIGNMENT);
            if (c instanceof JPanel) {            // the tabs fill up after this is built (and change with the page), so the slot follows their size as it is now
                final JComponent inner = c;
                JPanel slot = new JPanel(new BorderLayout()) {
                    @Override public Dimension getMaximumSize() { return new Dimension(inner.getPreferredSize().width, Short.MAX_VALUE); }
                };
                slot.setOpaque(false);
                slot.setAlignmentY(Component.TOP_ALIGNMENT);
                slot.add(inner, BorderLayout.NORTH);
                below.add(slot);
            } else {
                c.setMaximumSize(c.getPreferredSize());                // buttons keep their size, so nothing stretches
                below.add(c);
            }
        }
        below.add(Box.createHorizontalGlue());
        JPanel framed = new JPanel(new BorderLayout());
        framed.setOpaque(false);
        framed.setBorder(BorderFactory.createEmptyBorder(bottom ? 12 : 0, 0, bottom ? 0 : 12, 10));
        framed.add(h, bottom ? BorderLayout.SOUTH : BorderLayout.NORTH);
        framed.add(below, bottom ? BorderLayout.NORTH : BorderLayout.CENTER);
        return framed;
    }

    /** Fills the sidebar panel: the top group, space, the bottom group; as a column, or as a row when the sidebar is along an edge. */
    static void sidebar(JPanel side, Map<String, JComponent> el, Map<String, Place> pl, Skin k) {
        boolean row = horizontalSide(k);
        side.setLayout(new BoxLayout(side, row ? BoxLayout.X_AXIS : BoxLayout.Y_AXIS));
        List<JComponent> top = in("sidebar-top", pl, el), bot = in("sidebar-bottom", pl, el);
        boolean line = row && k != null && k.navDividers;
        for (JComponent c : top) {
            tame(c, row); side.add(c);
            if (!row) continue;
            if (line && c == el.get("brand")) { side.add(Box.createHorizontalStrut(8)); side.add(Look.navDivider(46)); side.add(Box.createHorizontalStrut(4)); }       // a longer line between the program name and the menu
            else side.add(Box.createHorizontalStrut(14));
        }
        side.add(row ? Box.createHorizontalGlue() : Box.createVerticalGlue());
        for (JComponent c : bot) { tame(c, row); side.add(c); if (row) side.add(Box.createHorizontalStrut(14)); }
    }

    private static void tame(JComponent c, boolean row) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setAlignmentY(row ? Component.CENTER_ALIGNMENT : Component.TOP_ALIGNMENT);
        if (!(c instanceof JPanel)) {                                   // buttons, fields and labels keep their height
            Dimension d = c.getPreferredSize();
            c.setMaximumSize(row ? new Dimension(d.width, d.height) : new Dimension(Short.MAX_VALUE, d.height));
        }
    }

    /** Fills the status bar: left, middle (takes the spare room) and right. */
    static void bottom(JPanel bar, Map<String, JComponent> el, Map<String, Place> pl, Skin k) {
        int sx = k == null ? 0 : k.shadowDx;
        // a theme's hard shadow sits inside the right-hand card's bounds, so its visible edge would end further from the window edge than the left card's does
        JPanel left = flow(FlowLayout.LEFT, gap(k, 22)), right = flow(FlowLayout.RIGHT, Math.max(2, gap(k, 22) - sx + 3));
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.X_AXIS));
        for (JComponent c : in("bottom-left", pl, el)) left.add(c);
        for (JComponent c : in("bottom-center", pl, el)) { c.setAlignmentY(Component.CENTER_ALIGNMENT); mid.add(c); mid.add(Box.createHorizontalStrut(12)); }
        mid.add(Box.createHorizontalGlue());
        for (JComponent c : in("bottom-right", pl, el)) right.add(c);
        bar.add(left, BorderLayout.WEST);
        bar.add(mid, BorderLayout.CENTER);
        bar.add(right, BorderLayout.EAST);
    }
}
