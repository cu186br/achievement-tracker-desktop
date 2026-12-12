package app.achievementtracker.desktop;

import app.achievementtracker.core.History;
import app.achievementtracker.core.Trend;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** The big "Over time" graph: opens from the Statistics page with axes, a hover read-out, a range and series picker and summary numbers. */
final class TrendDetail {
    private final Ctx ctx;
    private final List<Trend.Point> all;
    private String series;
    private int range;
    private boolean smooth = false;
    private final JPanel root = new JPanel(new BorderLayout(0, 10));
    private final Sheet sheet;
    private int hover = -1;
    private List<Trend.Point> pts = new ArrayList<>();

    private TrendDetail(Ctx ctx, String series, int range) {
        this.ctx = ctx;
        this.series = series;
        this.range = range;
        this.all = Trend.list(ctx.store());
        sheet = new Sheet(ctx.frame(), "Over time: details");
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 14, 16));
        sheet.setContentPane(root);
        sheet.setSize(1150, 720);
        build();
    }

    static void open(Ctx ctx, String series, int range) {
        new TrendDetail(ctx, series, range).sheet.setVisible(true);
    }

    private static boolean isHours(String s) { return s.equals("hours"); }

    private String fmt(double v) { return isHours(series) ? String.format("%,.1f", v) : Look.num(Math.round(v)); }
    private String sgn(double v) { return (v >= 0 ? "+" : "-") + fmt(Math.abs(v)); }
    private static String full(long day) {
        LocalDate d = LocalDate.ofEpochDay(day);
        return d.getDayOfWeek().toString().substring(0, 1) + d.getDayOfWeek().toString().substring(1, 3).toLowerCase(java.util.Locale.ROOT) + " " + History.label(day) + " " + d.getYear();
    }

    private void select() {
        long today = History.epochDay(ctx.now(), ctx.tz());
        pts = new ArrayList<>();
        for (Trend.Point p : all) if ((range == 0 || p.day >= today - range) && !(isHours(series) && p.hoursTenths <= 0)) pts.add(p);
        hover = -1;
    }

    private void build() {
        select();
        root.removeAll();
        JPanel head = new JPanel(new BorderLayout(0, 8));
        head.setOpaque(false);
        JPanel rng = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        rng.setOpaque(false);
        rng.add(Look.label("Range", 12, Look.muted, false));
        for (int[] rg : new int[][]{{30}, {90}, {180}, {365}, {0}}) rng.add(Look.button(rg[0] == 0 ? "All time" : rg[0] + " days", range == rg[0], e -> { range = rg[0]; build(); }));
        rng.add(Box.createHorizontalStrut(14));
        rng.add(Look.button(smooth ? "Smooth: on" : "Smooth: off", smooth, e -> { smooth = !smooth; build(); }));
        JPanel ser = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        ser.setOpaque(false);
        ser.add(Look.label("Show", 12, Look.muted, false));
        for (String[] sr : Trend.SERIES) ser.add(Look.button(sr[1], series.equals(sr[0]), e -> { series = sr[0]; build(); }));
        head.add(rng, BorderLayout.NORTH);
        head.add(ser, BorderLayout.CENTER);
        root.add(head, BorderLayout.NORTH);

        if (pts.size() < 2) {
            root.add(Look.label("Not enough saved days in this range yet. Try All time, or use Fill from earned dates on the Statistics page.", 13, Look.muted, false), BorderLayout.CENTER);
        } else {
            root.add(chart(), BorderLayout.CENTER);
            root.add(summary(), BorderLayout.SOUTH);
        }
        root.revalidate();
        root.repaint();
    }

    private JComponent summary() {
        Trend.Point a = pts.get(0), z = pts.get(pts.size() - 1);
        double gain = z.value(series) - a.value(series);
        long days = Math.max(1, z.day - a.day);
        double bestGain = 0; long bestDay = a.day; int active = 0;
        double hi = -Double.MAX_VALUE, lo = Double.MAX_VALUE;
        for (int i = 0; i < pts.size(); i++) {
            double v = pts.get(i).value(series);
            hi = Math.max(hi, v); lo = Math.min(lo, v);
            if (i > 0) {
                double g = v - pts.get(i - 1).value(series);
                if (g > 0) { active++; if (g > bestGain) { bestGain = g; bestDay = pts.get(i).day; } }
            }
        }
        JPanel p = new JPanel(new GridLayout(1, 0, 10, 0));
        p.setOpaque(false);
        p.add(stat("Start", fmt(a.value(series)), History.label(a.day)));
        p.add(stat("Now", fmt(z.value(series)), History.label(z.day)));
        p.add(stat("Change", sgn(gain), a.value(series) > 0 ? String.format("%+.1f%%", gain * 100 / a.value(series)) : "over " + days + " days"));
        p.add(stat("Average per day", sgn(gain / days), "over " + days + " days"));
        p.add(stat("Best single gain", bestGain > 0 ? "+" + fmt(bestGain) : "none", bestGain > 0 ? History.label(bestDay) : ""));
        p.add(stat("Days with gains", String.valueOf(active), "of " + (pts.size() - 1) + " saved"));
        p.add(stat("Highest / lowest", fmt(hi), "low " + fmt(lo)));
        return p;
    }

    private JComponent stat(String title, String value, String note) {
        Look.Card c = new Look.Card(new BorderLayout(0, 2), 10);
        c.add(Look.label(title, 11, Look.muted, false), BorderLayout.NORTH);
        c.add(Look.label(value, 16, Look.text, true), BorderLayout.CENTER);
        c.add(Look.label(note.isEmpty() ? " " : note, 11, Look.muted, false), BorderLayout.SOUTH);
        return c;
    }

    private JComponent chart() {
        final int left = 64, bottom = 30, top = 14, right = 14;
        JComponent ch = new JComponent() {
            double lo, hi;
            long d0, d1;
            double x(long day) { return left + (getWidth() - left - right) * ((day - d0) / (double) Math.max(1, d1 - d0)); }
            double y(double v) { return top + (getHeight() - top - bottom) * (1 - (v - lo) / (hi - lo)); }
            void range() {
                lo = Double.MAX_VALUE; hi = -Double.MAX_VALUE;
                for (Trend.Point p : pts) { double v = p.value(series); lo = Math.min(lo, v); hi = Math.max(hi, v); }
                if (hi <= lo) hi = lo + 1;
                double pad = (hi - lo) * 0.08;
                lo = Math.max(0, lo - pad); hi += pad;
                d0 = pts.get(0).day; d1 = pts.get(pts.size() - 1).day;
            }
            {
                MouseAdapter m = new MouseAdapter() {
                    @Override public void mouseMoved(MouseEvent e) { pick(e.getX()); }
                    @Override public void mouseDragged(MouseEvent e) { pick(e.getX()); }
                    @Override public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
                    void pick(int mx) {
                        range();
                        int best = -1; double bd = Double.MAX_VALUE;
                        for (int i = 0; i < pts.size(); i++) { double d = Math.abs(x(pts.get(i).day) - mx); if (d < bd) { bd = d; best = i; } }
                        if (best != hover) { hover = best; repaint(); }
                    }
                };
                addMouseMotionListener(m);
                addMouseListener(m);
                setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));          // the marker follows the pointer left and right
            }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int w = getWidth(), h = getHeight();
                range();
                Color acc = Look.c(Look.acc);
                g.setFont(Look.f(11, false));
                FontMetrics fm = g.getFontMetrics();
                for (int i = 0; i <= 5; i++) {                             // value grid
                    double v = lo + (hi - lo) * i / 5;
                    int yy = (int) Math.round(y(v));
                    g.setColor(Look.c(Look.line));
                    g.drawLine(left, yy, w - right, yy);
                    g.setColor(Look.c(Look.muted));
                    String t = isHours(series) ? String.format("%,.0f", v) : Look.num(Math.round(v));
                    g.drawString(t, left - 8 - fm.stringWidth(t), yy + fm.getAscent() / 2 - 1);
                }
                long span = d1 - d0;                                       // date ticks: about one per 110px
                int ticks = Math.max(2, Math.min(12, (w - left - right) / 110));
                for (int i = 0; i <= ticks; i++) {
                    long day = d0 + Math.round(span * i / (double) ticks);
                    int xx = (int) Math.round(x(day));
                    g.setColor(Look.c(Look.line));
                    g.drawLine(xx, h - bottom, xx, h - bottom + 4);
                    g.setColor(Look.c(Look.muted));
                    String t = History.label(day);
                    int tx = Math.max(left - 10, Math.min(w - right - fm.stringWidth(t), xx - fm.stringWidth(t) / 2));
                    g.drawString(t, tx, h - 8);
                }
                Path2D line = new Path2D.Double(), area = new Path2D.Double();
                for (int i = 0; i < pts.size(); i++) {
                    double px = x(pts.get(i).day), py = y(pts.get(i).value(series));
                    if (i == 0) { line.moveTo(px, py); area.moveTo(px, h - bottom); area.lineTo(px, py); }
                    else if (smooth) {
                        double qx = x(pts.get(i - 1).day), qy = y(pts.get(i - 1).value(series)), mx = (px + qx) / 2;
                        line.curveTo(mx, qy, mx, py, px, py); area.curveTo(mx, qy, mx, py, px, py);
                    } else { line.lineTo(px, py); area.lineTo(px, py); }
                }
                area.lineTo(x(d1), h - bottom); area.closePath();
                g.setPaint(new GradientPaint(0, top, new Color(acc.getRed(), acc.getGreen(), acc.getBlue(), 100), 0, h - bottom, new Color(acc.getRed(), acc.getGreen(), acc.getBlue(), 0)));
                g.fill(area);
                g.setColor(acc);
                g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(line);
                g.setStroke(new BasicStroke(1f));
                if (pts.size() <= 120) for (Trend.Point p : pts) g.fill(new Ellipse2D.Double(x(p.day) - 2.5, y(p.value(series)) - 2.5, 5, 5));
                Trend.Point lp = pts.get(pts.size() - 1);
                g.fill(new Ellipse2D.Double(x(lp.day) - 4.5, y(lp.value(series)) - 4.5, 9, 9));
                if (hover >= 0 && hover < pts.size()) {
                    Trend.Point p = pts.get(hover);
                    double px = x(p.day), py = y(p.value(series));
                    g.setColor(Look.c(Look.muted));
                    g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
                    g.draw(new java.awt.geom.Line2D.Double(px, top, px, h - bottom));
                    g.setStroke(new BasicStroke(1f));
                    g.setColor(Look.c(Look.bg));
                    g.fill(new Ellipse2D.Double(px - 6, py - 6, 12, 12));
                    g.setColor(acc);
                    g.setStroke(new BasicStroke(2.4f));
                    g.draw(new Ellipse2D.Double(px - 6, py - 6, 12, 12));
                    g.setStroke(new BasicStroke(1f));
                    String l1 = full(p.day), l2 = fmt(p.value(series));
                    String l3 = hover > 0 ? sgn(p.value(series) - pts.get(hover - 1).value(series)) + " since " + History.label(pts.get(hover - 1).day) : "first saved day";
                    Font f1 = Look.f(11, false), f2 = Look.f(15, true);
                    int tw = Math.max(Math.max(g.getFontMetrics(f1).stringWidth(l1), g.getFontMetrics(f1).stringWidth(l3)), g.getFontMetrics(f2).stringWidth(l2)) + 20, th = 64;
                    int bx = (int) px + 14, by = (int) Math.max(top, Math.min(h - bottom - th, py - th / 2));
                    if (bx + tw > w - 4) bx = (int) px - 14 - tw;
                    g.setColor(Look.c(Look.side));
                    g.fillRoundRect(bx, by, tw, th, 10, 10);
                    g.setColor(Look.c(Look.line));
                    g.drawRoundRect(bx, by, tw, th, 10, 10);
                    g.setColor(Look.c(Look.muted));
                    g.setFont(f1);
                    g.drawString(l1, bx + 10, by + 17);
                    g.setColor(Look.c(Look.text));
                    g.setFont(f2);
                    g.drawString(l2, bx + 10, by + 37);
                    g.setColor(Look.c(Look.muted));
                    g.setFont(f1);
                    g.drawString(l3, bx + 10, by + 55);
                }
                g.dispose();
            }
        };
        ch.setPreferredSize(new Dimension(100, 360));
        return ch;
    }
}
