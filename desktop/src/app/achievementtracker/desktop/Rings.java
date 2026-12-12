package app.achievementtracker.desktop;

import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/** The shapes the round level bar can take. The first three (round, flat, segmented) are drawn by LevelRing; these are the extra ones. */
final class Rings {
    private Rings() { }

    static final String[] NAMES = {"round", "flat", "segmented", "square", "double", "ticks", "gauge", "pixel", "chip"};
    static final String[] LABELS = {"Round ends", "Flat ends", "Segmented", "Square frame", "Double ring", "Dial ticks", "Gauge", "Pixel blocks", "Poker chip"};

    static int index(String name) { for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i; return 0; }

    private static Color a(Color c, int alpha) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha); }

    /** Draws one of the extra shapes. frac is 0..1 of the way to the next level (already scaled by the intro). */
    static void paint(Graphics2D g, int style, int size, int t, double frac, int fill, int track, int segs, boolean glow) {
        Color f = Look.c(fill), tr = Look.c(track);
        double cx = size / 2.0;
        switch (style) {
            case 3: square(g, size, t, frac, f, tr, glow); break;
            case 4: dbl(g, size, t, frac, f, tr, glow); break;
            case 5: ticks(g, size, t, frac, f, tr, segs); break;
            case 6: gauge(g, size, t, frac, f, tr, glow); break;
            case 7: pixel(g, size, t, frac, f, tr, segs); break;
            case 8: chip(g, size, t, frac, f, tr); break;
            default: break;
        }
    }

    private static void square(Graphics2D g, int size, int t, double frac, Color f, Color tr, boolean glow) {
        double h = t / 2.0, d = size - t;
        Path2D p = new Path2D.Double();
        p.moveTo(size / 2.0, h); p.lineTo(h + d, h); p.lineTo(h + d, h + d); p.lineTo(h, h + d); p.lineTo(h, h); p.closePath();
        g.setStroke(new BasicStroke(t, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setColor(tr);
        g.draw(p);
        double per = 4 * d;
        if (frac <= 0) return;
        if (glow) { g.setColor(a(f, 50)); g.setStroke(new BasicStroke(t * 1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{(float) (per * frac), (float) per}, 0f)); g.draw(p); }
        g.setColor(f);
        g.setStroke(new BasicStroke(t, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{(float) (per * frac), (float) per}, 0f));
        g.draw(p);
    }

    private static void dbl(Graphics2D g, int size, int t, double frac, Color f, Color tr, boolean glow) {
        float w = Math.max(2f, t * 0.42f);
        double o = w / 2, d = size - w;
        double sweep = 360 * frac;
        g.setStroke(new BasicStroke(w));
        g.setColor(tr);
        g.draw(new Ellipse2D.Double(o, o, d, d));
        double in = w * 2.6, d2 = size - 2 * in - w;
        if (d2 > 8) { g.setColor(a(f, 120)); g.setStroke(new BasicStroke(Math.max(1f, w * 0.45f))); g.draw(new Ellipse2D.Double(in + w / 2, in + w / 2, d2, d2)); }
        if (glow) { g.setColor(a(f, 50)); g.setStroke(new BasicStroke(w * 2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(new Arc2D.Double(o, o, d, d, 90, -sweep, Arc2D.OPEN)); }
        g.setColor(f);
        g.setStroke(new BasicStroke(w * 1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(o, o, d, d, 90, -sweep, Arc2D.OPEN));
        // a small diamond marks the front of the progress
        double ang = Math.toRadians(90 - sweep), r = d / 2;
        double px = size / 2.0 + Math.cos(ang) * r, py = size / 2.0 - Math.sin(ang) * r, s = w * 1.3;
        Path2D dm = new Path2D.Double();
        dm.moveTo(px, py - s); dm.lineTo(px + s, py); dm.lineTo(px, py + s); dm.lineTo(px - s, py); dm.closePath();
        g.fill(dm);
    }

    private static void ticks(Graphics2D g, int size, int t, double frac, Color f, Color tr, int segs) {
        int n = Math.max(24, Math.min(120, segs * 2));
        double c = size / 2.0, r1 = size / 2.0 - 1, len = Math.max(4, t * 1.5);
        g.setStroke(new BasicStroke(Math.max(1.4f, size / 56f), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < n; i++) {
            boolean on = (i + 0.5) / n <= frac || (i == 0 && frac > 0);
            boolean major = i % (n / 8) == 0;
            double ang = Math.toRadians(90 - i * 360.0 / n), r0 = r1 - len * (major ? 1.35 : 1);
            g.setColor(on ? f : tr);
            g.draw(new java.awt.geom.Line2D.Double(c + Math.cos(ang) * r0, c - Math.sin(ang) * r0, c + Math.cos(ang) * r1, c - Math.sin(ang) * r1));
        }
    }

    private static void gauge(Graphics2D g, int size, int t, double frac, Color f, Color tr, boolean glow) {
        double o = t / 2.0 + size * 0.03, d = size - t - size * 0.06;
        g.setStroke(new BasicStroke(t, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(tr);
        g.draw(new Arc2D.Double(o, o, d, d, 225, -270, Arc2D.OPEN));
        double sweep = 270 * frac;
        if (frac > 0) {
            if (glow) { g.setColor(a(f, 50)); g.setStroke(new BasicStroke(t * 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(new Arc2D.Double(o, o, d, d, 225, -sweep, Arc2D.OPEN)); g.setStroke(new BasicStroke(t, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); }
            g.setColor(f);
            g.draw(new Arc2D.Double(o, o, d, d, 225, -sweep, Arc2D.OPEN));
        }
        double ang = Math.toRadians(225 - sweep), r = d / 2, c = size / 2.0;       // the knob at the front
        double px = c + Math.cos(ang) * r, py = c - Math.sin(ang) * r, k = t * 0.78;
        g.setColor(Look.c(Look.text));
        g.fill(new Ellipse2D.Double(px - k, py - k, 2 * k, 2 * k));
        g.setColor(f);
        g.fill(new Ellipse2D.Double(px - k * 0.55, py - k * 0.55, 1.1 * k, 1.1 * k));
    }

    private static void pixel(Graphics2D g, int size, int t, double frac, Color f, Color tr, int segs) {
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int px = Math.max(3, t - 2);
        double r = size / 2.0 - px / 2.0, c = size / 2.0;
        int n = Math.max(28, Math.min(72, (int) Math.round(Math.PI * 2 * r / (px * 0.9))));
        int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            double ang = Math.toRadians(90 - i * 360.0 / n);
            int x = (int) Math.round((c + Math.cos(ang) * r - px / 2.0) / px) * px, y = (int) Math.round((c - Math.sin(ang) * r - px / 2.0) / px) * px;
            if (x == lastX && y == lastY) continue;
            lastX = x; lastY = y;
            boolean on = (i + 0.5) / n <= frac || (i == 0 && frac > 0);
            g.setColor(on ? f : tr);
            g.fillRect(x, y, px, px);
            if (on) { g.setColor(new Color(255, 255, 255, 70)); g.fillRect(x, y, px, Math.max(1, px / 3)); }
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa == null ? RenderingHints.VALUE_ANTIALIAS_DEFAULT : aa);
    }

    private static void chip(Graphics2D g, int size, int t, double frac, Color f, Color tr) {
        double c = size / 2.0;
        float w = Math.max(6f, t * 1.5f);
        double o = w / 2, d = size - w;
        g.setStroke(new BasicStroke(w));
        g.setColor(tr);
        g.draw(new Ellipse2D.Double(o, o, d, d));
        g.setColor(Look.c(Look.text));                         // the edge spots of a poker chip
        java.awt.geom.AffineTransform old = g.getTransform();
        for (int i = 0; i < 8; i++) {
            g.rotate(Math.toRadians(i * 45), c, c);
            g.fill(new Rectangle2D.Double(c - w * 0.42, 0, w * 0.84, w * 0.55));
            g.setTransform(old);
        }
        double gap = w * 0.55;                                 // the earned part runs round the inside of the chip
        double o2 = w + gap, d2 = size - 2 * o2;
        if (d2 > 6) {
            float w2 = Math.max(3f, w * 0.5f);
            g.setStroke(new BasicStroke(w2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(a(tr, 200));
            g.draw(new Ellipse2D.Double(o2, o2, d2, d2));
            g.setColor(f);
            g.draw(new Arc2D.Double(o2, o2, d2, d2, 90, -360 * frac, Arc2D.OPEN));
        }
    }
}
