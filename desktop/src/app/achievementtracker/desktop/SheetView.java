package app.achievementtracker.desktop;

import app.achievementtracker.core.AchPins;
import app.achievementtracker.core.GridData;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * "Sheet view": the library as a plain spreadsheet. One line per game, no pictures. Click a game and the achievements you still need open
 * underneath it (one game open at a time). The list scrolls inside itself when it is long, each line shows how many players unlocked it,
 * and the star pins it to your Goals.
 */
final class SheetView extends JPanel {
    private static final int MAX_SHOWN = 7;
    private static final int GOLD = 0xf0c24b;

    private final String kind;
    private final Store store;
    private final IntConsumer onOpen;
    private GridData data;
    private int openKey = Integer.MIN_VALUE;          // the game that is expanded
    private List<Missing> miss = new ArrayList<>();
    private int subScroll;
    private int hover = -1, hoverItem = -1;
    private final Body body = new Body();
    private final JScrollPane sp;

    // the columns: title, GridData column id (or special), width in dp (0 = takes the rest), right-aligned
    private static final class Col {
        final String title, id;
        final int w;
        final boolean right;
        Col(String title, String id, int w, boolean right) { this.title = title; this.id = id; this.w = w; this.right = right; }
    }

    private List<Col> cols = new ArrayList<>();
    private int[] xs = new int[0], ws = new int[0];

    /** Runs after a pin is added or removed, so the Goals cards show it at once. */
    Runnable onPin;

    SheetView(String kind, Store store, IntConsumer onOpen) {
        super(new BorderLayout());
        this.kind = kind;
        this.store = store;
        this.onOpen = onOpen;
        setOpaque(false);
        sp = Look.scroll(body);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setColumnHeaderView(new Head());
        sp.getColumnHeader().setOpaque(false);
        add(sp, BorderLayout.CENTER);
    }

    // ---- sizes ----------------------------------------------------------------------------------

    private static int px(int v) { return Math.round(v * Look.scale); }
    private int rowH() { return px(34); }
    private int subHeadH() { return px(30); }
    private int itemH() { return px(30); }
    private int shown() { return miss.isEmpty() ? 1 : Math.min(MAX_SHOWN, miss.size()); }
    private int subH() { return px(8) + subHeadH() + shown() * itemH() + px(10); }
    private boolean isOpen() { return openKey != Integer.MIN_VALUE && indexOf(openKey) >= 0; }

    private int indexOf(int key) {
        if (data == null) return -1;
        for (int i = 0; i < data.rows.size(); i++) if (data.rows.get(i).key == key) return i;
        return -1;
    }

    private boolean expandable() { return kind.equals("steam") || kind.equals("retro"); }

    private int missKey(int rowKey) { return kind.equals("retro") ? -rowKey : rowKey; }

    // ---- data -----------------------------------------------------------------------------------

    void load(GridData d) {
        data = d;
        cols = columns(d);
        if (openKey != Integer.MIN_VALUE && indexOf(openKey) < 0) openKey = Integer.MIN_VALUE;
        if (openKey != Integer.MIN_VALUE) loadMissing(); else miss = new ArrayList<>();
        body.revalidate();
        body.repaint();
        sp.getColumnHeader().repaint();
    }

    private void loadMissing() {
        miss = new ArrayList<>(store.missing(missKey(openKey)));
        Collections.sort(miss, new Comparator<Missing>() {            // the easiest ones first
            @Override public int compare(Missing a, Missing b) { return Double.compare(b.pct, a.pct); }
        });
        subScroll = 0;
    }

    /** Works out the columns for this kind of list (Steam, RetroAchievements or other). */
    private List<Col> columns(GridData d) {
        List<Col> c = new ArrayList<>();
        if (kind.equals("steam")) {
            c.add(new Col("Name", "name", 0, false));
            c.add(new Col("Status", "status", 90, false));
            c.add(new Col("Achievements", "ach", 120, true));
            c.add(new Col("Time played", "hours", 100, true));
            c.add(new Col("Progress", "pct", 150, false));
            c.add(new Col("Last played", "played", 124, true));
        } else if (kind.equals("retro")) {
            c.add(new Col("Name", "name", 0, false));
            c.add(new Col("Console", "console", 130, false));
            c.add(new Col("Achievements", "ach", 120, true));
            c.add(new Col("Points", "pts", 100, true));
            c.add(new Col("Progress", "pct", 150, false));
            c.add(new Col("Last award", "award", 124, true));
        } else {
            for (GridData.Col g : d.cols) c.add(new Col(g.title, g.id, g.id.equals("name") ? 0 : Math.max(60, g.widthDp), g.kind != GridData.STR));
            if (!c.isEmpty() && c.get(0).w != 0) { boolean any = false; for (Col x : c) if (x.w == 0) any = true; if (!any) c.set(0, new Col(c.get(0).title, c.get(0).id, 0, false)); }
        }
        return c;
    }

    private int colIndex(String id) {
        for (int i = 0; i < data.cols.size(); i++) if (data.cols.get(i).id.equals(id)) return i;
        return -1;
    }

    private Object val(GridData.Row r, String id) {
        int i = colIndex(id);
        return i < 0 || i >= r.v.length ? null : r.v[i];
    }

    private static String date(Object o) {
        if (!(o instanceof Double)) return "";
        return Instant.ofEpochSecond(((Double) o).longValue()).atZone(ZoneId.systemDefault()).toLocalDate().toString();
    }

    private static String whole(Object o) { return o instanceof Double ? String.valueOf(Math.round((Double) o)) : null; }

    /** What a cell shows. */
    private String text(GridData.Row r, Col c) {
        Object o;
        switch (c.id) {
            case "ach": {
                String got = whole(val(r, "got")), tot = whole(val(r, "total"));
                return got == null || tot == null ? "—" : got + " / " + tot;
            }
            case "hours": o = val(r, "hours"); return o instanceof Double ? String.format(Locale.US, "%.1f h", (Double) o) : "—";
            case "pts": {
                Object a = val(r, "ptsHc"), b = val(r, "ptsSc"), t = val(r, "ptsTotal");
                if (!(a instanceof Double) && !(b instanceof Double)) return "—";
                long sum = Math.round(a instanceof Double ? (Double) a : 0) + Math.round(b instanceof Double ? (Double) b : 0);
                return t instanceof Double ? sum + " / " + Math.round((Double) t) : String.valueOf(sum);
            }
            case "played": case "award": return date(val(r, c.id));
            case "status": o = val(r, "status"); return o == null || String.valueOf(o).isEmpty() ? "" : String.valueOf(o).charAt(0) + String.valueOf(o).substring(1).toLowerCase(Locale.ROOT);
            default:
        }
        o = val(r, c.id);
        if (o == null) return "";
        if (o instanceof Double) {
            GridData.Col g = data.cols.get(colIndex(c.id));
            if (g.kind == GridData.DATE) return date(o);
            if (g.kind == GridData.DEC) return String.format(Locale.US, "%.1f", (Double) o);
            return String.valueOf(Math.round((Double) o));
        }
        return String.valueOf(o);
    }

    /** Divides the width between the columns: fixed ones keep their size and the rest share what is left. */
    private void layoutCols(int width) {
        int n = cols.size();
        xs = new int[n];
        ws = new int[n];
        int fixed = 0;
        for (Col c : cols) fixed += px(c.w);
        int pad = px(14);
        int avail = width - 2 * pad - px(120);                 // the name keeps at least this much; the other columns squeeze when the window is narrow
        double f = fixed > avail && fixed > 0 ? Math.max(0.8, (double) avail / fixed) : 1.0;
        int used = 0;
        for (Col c : cols) used += (int) Math.round(px(c.w) * f);
        int rest = Math.max(px(100), width - used - 2 * pad);
        int x = pad;
        for (int i = 0; i < n; i++) {
            ws[i] = cols.get(i).w == 0 ? rest : (int) Math.round(px(cols.get(i).w) * f);
            xs[i] = x;
            x += ws[i];
        }
    }

    // ---- painting helpers -----------------------------------------------------------------------

    private static String fit(FontMetrics fm, String s, int w) {
        if (fm.stringWidth(s) <= w) return s;
        String e = "…";
        int n = s.length();
        while (n > 0 && fm.stringWidth(s.substring(0, n) + e) > w) n--;
        return s.substring(0, n) + e;
    }

    private static void drawText(Graphics2D g, String s, int x, int w, int baseline, boolean right) {
        s = fit(g.getFontMetrics(), s, w);
        g.drawString(s, right ? x + w - g.getFontMetrics().stringWidth(s) : x, baseline);
    }

    private static void star(Graphics2D g, int cx, int cy, int r, boolean on, Color c) {
        java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5, rr = i % 2 == 0 ? r : r * 0.45;
            double x = cx + Math.cos(a) * rr, y = cy + Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        g.setColor(c);
        if (on) g.fill(p); else { g.setStroke(new BasicStroke(1.3f)); g.draw(p); }
    }

    private static String pctText(double p) { return p < 0 ? "" : (p < 10 ? String.format(Locale.US, "%.1f%%", p) : Math.round(p) + "%"); }

    // ---- header ---------------------------------------------------------------------------------

    private final class Head extends JComponent {
        @Override public Dimension getPreferredSize() { return new Dimension(10, px(34)); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            layoutCols(getWidth());
            g.setFont(Look.f(12, true));
            g.setColor(Look.c(Look.muted));
            int base = (getHeight() + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2;
            for (int i = 0; i < cols.size(); i++) {
                Col c = cols.get(i);
                int x = xs[i], w = ws[i];
                if (c.id.equals("name") && expandable()) { x += px(20); w -= px(20); }
                int room = w - (c.right ? px(8) : 0);
                String title = c.title;
                if (g.getFontMetrics().stringWidth(title) > room) {            // a shorter word when the column is squeezed
                    String[] alt = title.equals("Achievements") ? new String[]{"Achiev.", "Ach."} : title.equals("Time played") ? new String[]{"Time"} : title.equals("Last played") || title.equals("Last award") ? new String[]{"Last"} : new String[0];
                    for (String a : alt) { title = a; if (g.getFontMetrics().stringWidth(a) <= room) break; }
                }
                drawText(g, title, x, room, base, c.right);
            }
            g.setColor(Look.c(Look.line));
            g.fillRect(0, getHeight() - 1, getWidth(), 1);
            g.dispose();
        }
    }

    // ---- the rows -------------------------------------------------------------------------------

    private final class Body extends JComponent implements Scrollable {
        Body() {
            setOpaque(false);
            setToolTipText("");
            MouseAdapter m = new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { track(e.getPoint()); }
                @Override public void mouseExited(MouseEvent e) { hover = -1; hoverItem = -1; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { click(e); }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            addMouseWheelListener(e -> wheel(e));
        }

        @Override public Dimension getPreferredSize() {
            int n = data == null ? 0 : data.rows.size();
            return new Dimension(10, n * rowH() + (isOpen() ? subH() : 0) + px(8));
        }
        @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(400, 400); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return rowH(); }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(rowH(), r.height - rowH()); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }

        @Override public String getToolTipText(MouseEvent e) {
            Hit h = hit(e.getPoint());
            if (h.item < 0 || h.item >= miss.size()) return null;
            int w = getWidth();
            int star = w - px(30);
            if (e.getX() >= star) return AchPins.has(store, missKey(openKey), miss.get(h.item).name) ? "Unpin from your Goals" : "Pin to your Goals";
            if (e.getX() >= star - px(110)) return "Share of all players who have unlocked it";
            return null;
        }

        @Override protected void paintComponent(Graphics g0) {
            if (data == null) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), rh = rowH();
            layoutCols(w);
            Rectangle clip = g.getClipBounds() == null ? new Rectangle(0, 0, w, getHeight()) : g.getClipBounds();
            int n = data.rows.size();
            int oi = isOpen() ? indexOf(openKey) : -1;
            Color line = Look.c(Look.line), text = Look.c(Look.text), muted = Look.c(Look.muted);
            java.util.Set<Integer> sharedKeys = kind.equals("steam") ? app.achievementtracker.core.Shared.all(store) : java.util.Collections.emptySet();
            for (int i = 0; i < n; i++) {
                int y = i * rh + (oi >= 0 && i > oi ? subH() : 0);
                if (y + rh < clip.y || y > clip.y + clip.height) continue;
                GridData.Row r = data.rows.get(i);
                boolean open = i == oi;
                if (open || i == hover) {
                    g.setColor(new Color((Look.c(Look.acc).getRGB() & 0xffffff) | ((open ? 28 : 16) << 24), true));
                    g.fillRect(0, y, w, rh);
                }
                g.setColor(line);
                g.fillRect(0, y + rh - 1, w, 1);
                int base = y + (rh + g.getFontMetrics(Look.f(13, false)).getAscent() - g.getFontMetrics(Look.f(13, false)).getDescent()) / 2;
                for (int c = 0; c < cols.size(); c++) {
                    Col col = cols.get(c);
                    int x = xs[c], cw = ws[c];
                    if (col.id.equals("pct")) {
                        Object p = val(r, "pct");
                        if (p instanceof Double) {
                            double pv = Math.max(0, Math.min(100, (Double) p));
                            String pt = Math.round(pv) + "%";
                            g.setFont(Look.f(13, false));
                            int labW = g.getFontMetrics().stringWidth("100%");
                            int bw = Math.max(px(40), cw - labW - px(18)), bh = px(8), by = y + (rh - bh) / 2;
                            g.setColor(Look.c(Look.track));
                            g.fillRoundRect(x, by, bw, bh, bh, bh);
                            g.setColor(Look.c(Look.acc));
                            int fw = (int) Math.round(bw * pv / 100.0);
                            if (fw > 0) g.fillRoundRect(x, by, Math.max(fw, bh), bh, bh, bh);
                            g.setColor(text);
                            g.drawString(pt, x + cw - px(8) - g.getFontMetrics().stringWidth(pt), base);
                        }
                        continue;
                    }
                    String s = text(r, col);
                    if (col.id.equals("name") && expandable()) {
                        g.setColor(muted);
                        int cx = x + px(7), cy = y + rh / 2, k = px(4);
                        java.awt.geom.Path2D.Double ch = new java.awt.geom.Path2D.Double();
                        if (open) { ch.moveTo(cx - k, cy - k / 2.0); ch.lineTo(cx + k, cy - k / 2.0); ch.lineTo(cx, cy + k / 1.5); }
                        else { ch.moveTo(cx - k / 2.0, cy - k); ch.lineTo(cx - k / 2.0, cy + k); ch.lineTo(cx + k / 1.5, cy); }
                        ch.closePath();
                        g.fill(ch);
                        x += px(20);
                        cw -= px(20);
                    }
                    g.setFont(Look.f(13, false));
                    g.setColor(col.id.equals("name") ? text : text);
                    boolean shared = col.id.equals("name") && kind.equals("steam") && sharedKeys.contains(r.key);
                    int room = cw - (col.right ? px(8) : px(6)) - (shared ? px(18) : 0);
                    drawText(g, s, x, room, base, col.right);
                    if (shared) Look.flag(g, x + g.getFontMetrics().stringWidth(fit(g.getFontMetrics(), s, room)) + px(10), base, px(12));
                }
                if (open) paintSub(g, y + rh, w);
            }
            g.dispose();
        }

        /** Paints the list of missing achievements under an opened row. */
        private void paintSub(Graphics2D g, int top, int w) {
            Color line = Look.c(Look.line), text = Look.c(Look.text), muted = Look.c(Look.muted);
            int left = px(36), right = px(14);
            g.setColor(line);
            g.fillRect(left - px(6), top + px(2), 2, subH() - px(8));
            int x0 = left + px(10);
            g.setFont(Look.f(11, true));
            g.setColor(muted);
            String head = miss.isEmpty() ? "" : miss.size() + (miss.size() == 1 ? " achievement" : " achievements") + " still to get";
            FontMetrics hf = g.getFontMetrics();
            int hb = top + px(8) + (subHeadH() + hf.getAscent() - hf.getDescent()) / 2;
            g.drawString(head.toUpperCase(Locale.ROOT), x0, hb);
            if (!miss.isEmpty()) {
                String a = "UNLOCKED BY", b = "PIN TO GOALS";
                int bx = w - right - hf.stringWidth(b);
                g.drawString(b, bx, hb);
                g.drawString(a, bx - px(18) - hf.stringWidth(a), hb);
            }
            int y0 = top + px(8) + subHeadH(), ih = itemH(), vis = shown();
            Shape old = g.getClip();
            g.clipRect(left - px(6), y0, w - left + px(6), vis * ih);
            if (miss.isEmpty()) {
                g.setFont(Look.f(13, false).deriveFont(Font.ITALIC));
                g.setColor(muted);
                Object got = null;
                GridData.Row r = data.rows.get(indexOf(openKey));
                String t = "Nothing missing here yet. If this game is not finished, run an update to load its missing achievements.";
                Object g1 = val(r, "got"), g2 = val(r, "total");
                if (g1 instanceof Double && g2 instanceof Double && ((Double) g1).doubleValue() >= (Double) g2 && (Double) g2 > 0) t = "Every achievement is unlocked.";
                g.drawString(t, x0, y0 + (ih + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2);
                g.setClip(old);
                return;
            }
            int starX = w - right - px(8), nameW = px(210);
            int pctRight = starX - px(30);
            for (int i = 0; i < miss.size(); i++) {
                int y = y0 + i * ih - subScroll;
                if (y + ih < y0 || y > y0 + vis * ih) continue;
                Missing m = miss.get(i);
                if (i == hoverItem) { g.setColor(new Color((Look.c(Look.acc).getRGB() & 0xffffff) | (14 << 24), true)); g.fillRect(x0 - px(4), y, w - x0 - right + px(4), ih); }
                g.setColor(line);
                g.fillRect(x0 - px(4), y, w - x0 - right + px(4), 1);
                g.setFont(Look.f(13, true));
                FontMetrics fm = g.getFontMetrics();
                int base = y + (ih + fm.getAscent() - fm.getDescent()) / 2;
                g.setColor(text);
                drawText(g, m.name, x0, nameW - px(10), base, false);
                boolean hidden = m.desc == null || m.desc.trim().isEmpty();
                g.setFont(hidden ? Look.f(13, false).deriveFont(Font.ITALIC) : Look.f(13, false));
                g.setColor(hidden ? Look.c(Look.muted).darker() : muted);
                int dw = pctRight - px(70) - (x0 + nameW);
                drawText(g, hidden ? "The description is hidden until you unlock it." : m.desc, x0 + nameW, dw, base, false);
                g.setFont(Look.f(12, false));
                g.setColor(muted);
                String pt = pctText(m.pct);
                if (!pt.isEmpty()) g.drawString(pt, pctRight - g.getFontMetrics().stringWidth(pt), base);
                boolean on = AchPins.has(store, missKey(openKey), m.name);
                star(g, starX - px(6), y + ih / 2, px(7), on, on ? new Color(GOLD) : Look.c(Look.muted));
            }
            g.setClip(old);
            int max = maxSub();
            if (max > 0) {                                   // the little scroll bar on the right edge of the list
                int th = Math.max(px(24), (int) ((long) vis * ih * vis * ih / (miss.size() * ih)));
                int ty = y0 + (int) ((long) (vis * ih - th) * subScroll / max);
                g.setColor(Look.c(Look.track));
                g.fillRoundRect(w - px(8), y0, px(5), vis * ih, px(5), px(5));
                g.setColor(Look.c(Look.muted));
                g.fillRoundRect(w - px(8), ty, px(5), th, px(5), px(5));
            }
        }
    }

    private int maxSub() { return Math.max(0, miss.size() * itemH() - shown() * itemH()); }

    // ---- the mouse ------------------------------------------------------------------------------

    private static final class Hit {
        int row = -1, item = -1;
    }

    /** What is under a point: a game row, or an achievement line in the open list. */
    private Hit hit(Point p) {
        Hit h = new Hit();
        if (data == null) return h;
        int rh = rowH(), n = data.rows.size();
        int oi = isOpen() ? indexOf(openKey) : -1;
        if (oi < 0 || p.y < (oi + 1) * rh) { int i = p.y / rh; if (i >= 0 && i < n) h.row = i; return h; }
        int into = p.y - (oi + 1) * rh;
        if (into < subH()) {
            int y0 = px(8) + subHeadH();
            if (into >= y0 && into < y0 + shown() * itemH() && !miss.isEmpty()) {
                int i = (into - y0 + subScroll) / itemH();
                if (i >= 0 && i < miss.size()) h.item = i;
            }
            return h;
        }
        int i = (p.y - subH()) / rh;
        if (i >= 0 && i < n) h.row = i;
        return h;
    }

    private void track(Point p) {
        Hit h = hit(p);
        if (h.row != hover || h.item != hoverItem) { hover = h.row; hoverItem = h.item; body.repaint(); }
        Cursors.set(body, h.row >= 0 && expandable() || h.item >= 0 && p.x >= body.getWidth() - px(30) ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
    }

    /** Handles a click: pins or unpins an achievement, or opens and closes a row. */
    private void click(MouseEvent e) {
        if (!SwingUtilities.isLeftMouseButton(e)) return;
        Hit h = hit(e.getPoint());
        if (h.item >= 0) {
            if (e.getX() >= body.getWidth() - px(30)) { AchPins.toggle(store, missKey(openKey), miss.get(h.item).name); body.repaint(); if (onPin != null) onPin.run(); }
            return;
        }
        if (h.row < 0) return;
        GridData.Row r = data.rows.get(h.row);
        if (e.getClickCount() >= 2 && onOpen != null) { onOpen.accept(r.key); return; }
        if (!expandable()) return;
        if (openKey == r.key) { openKey = Integer.MIN_VALUE; miss = new ArrayList<>(); }
        else { openKey = r.key; loadMissing(); }
        body.revalidate();
        body.repaint();
        if (openKey != Integer.MIN_VALUE) {                  // bring the opened list into view
            final int target = h.row * rowH() + rowH() + subH();
            SwingUtilities.invokeLater(() -> body.scrollRectToVisible(new Rectangle(0, h.row * rowH(), 10, target - h.row * rowH())));
        }
    }

    private void wheel(MouseWheelEvent e) {
        Hit h = hit(e.getPoint());
        boolean inList = isOpen() && !miss.isEmpty() && maxSub() > 0 && inSub(e.getPoint());
        if (inList) {
            int d = e.getWheelRotation() * itemH();
            int ns = Math.max(0, Math.min(maxSub(), subScroll + d));
            if (ns != subScroll) { subScroll = ns; body.repaint(); return; }       // the list takes it until it hits its end
        }
        sp.dispatchEvent(SwingUtilities.convertMouseEvent(body, e, sp));
    }

    private boolean inSub(Point p) {
        int oi = indexOf(openKey);
        int top = (oi + 1) * rowH();
        return p.y >= top && p.y < top + subH();
    }

}
