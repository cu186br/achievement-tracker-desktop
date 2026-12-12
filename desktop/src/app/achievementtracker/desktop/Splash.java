package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** The little start-up animation: two rings draw themselves, the trophy rises, the ribbon unrolls, a glint crosses the cup. */
final class Splash extends JWindow {
    private static final double U = 1254;                       // the drawing is laid out on a 1254 x 1254 square
    private static final Color NAVY = new Color(1, 20, 50), GOLD = new Color(253, 200, 52), LIGHT = new Color(255, 232, 150);
    private static final int TOTAL = 2300;                      // ms before the app appears
    private final long t0 = System.currentTimeMillis();
    private final Timer timer;
    private boolean opened;
    private static Splash current;

    /** Closes the splash at once (so an error box is not hidden behind it). */
    static void close() { Splash s = current; if (s != null) { s.timer.stop(); s.dispose(); current = null; } }

    /** Builds the small start-up window and runs open once the animation is done. */
    private Splash(final Runnable open) {
        if (Look.windowShape()) setBackground(new Color(0, 0, 0, 0)); else setBackground(NAVY);      // see-through corners flicker without a compositor
        final int size = 420;
        setSize(size, size);
        setLocationRelativeTo(null);
        setAlwaysOnTop(true);
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                draw(g, getWidth(), (System.currentTimeMillis() - t0) / (double) TOTAL);
                g.dispose();
            }
        };
        p.setOpaque(false);
        setContentPane(p);
        timer = new Timer(15, e -> {
            long t = System.currentTimeMillis() - t0;
            if (t >= TOTAL && !opened) { opened = true; open.run(); }
            if (t >= TOTAL + 320) { ((Timer) e.getSource()).stop(); dispose(); return; }
            if (t > TOTAL && Look.windowFade()) { try { setOpacity((float) Math.max(0.0, 1 - (t - TOTAL) / 320.0)); } catch (Exception x) { /* not supported */ } }
            repaint();
        });
    }

    /** Plays the animation, then calls `open` (which shows the main window) as the splash fades away. */
    static void play(Runnable open) {
        if (!Look.motionOn("splash")) { open.run(); return; }
        try {
            Splash s = new Splash(open);
            current = s;
            s.setVisible(true);
            s.timer.start();
        } catch (Exception e) { open.run(); }
    }

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
    private static double ease(double v) { v = clamp(v); return 1 - Math.pow(1 - v, 3); }
    private static double seg(double t, double a, double b) { return clamp((t - a) / (b - a)); }

    /** Draws one frame of the logo animation at the given size; t is the time in seconds. */
    private static void draw(Graphics2D g, int size, double t) {
        double s = size / U;
        g.setColor(NAVY);
        g.fill(new RoundRectangle2D.Double(0, 0, size, size, size * 0.12, size * 0.12));
        g.scale(s, s);
        double cx = U / 2, cy = U / 2;

        // the two rings draw themselves
        g.setColor(GOLD);
        double a1 = ease(seg(t, 0.00, 0.38)), a2 = ease(seg(t, 0.06, 0.44));
        g.setStroke(new BasicStroke(24f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - 574, cy - 574, 1148, 1148, 90, -360 * a1, Arc2D.OPEN));
        g.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - 536, cy - 536, 1072, 1072, 90, -360 * a2, Arc2D.OPEN));

        // the trophy rises and fades in, settling with a small overshoot
        double tp = seg(t, 0.22, 0.60);
        double rise = (1 - ease(tp)) * 90 - Math.sin(clamp(tp) * Math.PI) * 10 * (1 - tp);
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) clamp(tp * 1.6)));
        AffineTransform keep = g.getTransform();
        double sc = 0.9 + 0.1 * ease(tp);
        g.translate(cx, cy + 40 + rise);
        g.scale(sc, sc);
        g.translate(-cx, -cy - 40);
        Path2D cup = trophy();
        g.setColor(GOLD);
        g.fill(cup);
        // the shine on the left of the bowl
        g.setColor(LIGHT);
        Path2D shine = new Path2D.Double();
        shine.moveTo(440, 262); shine.curveTo(447, 380, 490, 470, 548, 542); shine.curveTo(500, 440, 478, 360, 486, 262); shine.closePath();
        g.fill(shine);
        // a glint sweeps across the cup
        double gl = seg(t, 0.62, 0.86);
        if (gl > 0 && gl < 1) {
            Shape clip = g.getClip();
            g.setClip(cup);
            double gx = 230 + gl * 800;
            g.setPaint(new GradientPaint((float) (gx - 70), 0, new Color(255, 255, 255, 0), (float) gx, 0, new Color(255, 255, 255, 190)));
            g.fill(new Rectangle2D.Double(gx - 70, 200, 70, 560));
            g.setPaint(new GradientPaint((float) gx, 0, new Color(255, 255, 255, 190), (float) (gx + 70), 0, new Color(255, 255, 255, 0)));
            g.fill(new Rectangle2D.Double(gx, 200, 70, 560));
            g.setClip(clip);
        }
        g.setTransform(keep);
        g.setComposite(old);

        // the ribbon unrolls from the middle outwards
        double rb = ease(seg(t, 0.46, 0.80));
        if (rb > 0) {
            Shape clip = g.getClip();
            double half = 560 * rb;
            g.setClip(new Rectangle2D.Double(cx - half, 650, half * 2, 420));
            g.setColor(NAVY);
            g.setStroke(new BasicStroke(26f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            for (Path2D r : ribbon()) g.draw(r);       // a dark edge so the ribbon stands clear of the rings
            g.setColor(GOLD);
            for (Path2D r : ribbon()) g.fill(r);
            g.setClip(clip);
        }
    }

    /** The cup: rim, bowl, stem, base and the two handles. */
    private static Path2D trophy() {
        Path2D p = new Path2D.Double(Path2D.WIND_NON_ZERO);
        double c = U / 2;
        // the bowl, rim and stem on the left, then mirrored on the right
        p.moveTo(c - 252, 240);
        p.curveTo(c - 252, 226, c - 246, 226, c - 232, 226);
        p.lineTo(c + 232, 226);
        p.curveTo(c + 246, 226, c + 252, 226, c + 252, 240);
        p.curveTo(c + 252, 252, c + 246, 258, c + 232, 258);
        p.lineTo(c + 222, 258);
        p.curveTo(c + 205, 420, c + 120, 560, c + 35, 612);
        p.lineTo(c + 34, 664);
        p.curveTo(c + 34, 690, c + 110, 685, c + 113, 715);
        p.lineTo(c + 160, 716);
        p.curveTo(c + 164, 722, c + 164, 728, c + 158, 732);
        p.lineTo(c - 158, 732);
        p.curveTo(c - 164, 728, c - 164, 722, c - 160, 716);
        p.lineTo(c - 113, 715);
        p.curveTo(c - 110, 685, c - 34, 690, c - 34, 664);
        p.lineTo(c - 35, 612);
        p.curveTo(c - 120, 560, c - 205, 420, c - 222, 258);
        p.lineTo(c - 232, 258);
        p.curveTo(c - 246, 258, c - 252, 252, c - 252, 240);
        p.closePath();
        for (int side = -1; side <= 1; side += 2) {
            Path2D h = new Path2D.Double();
            h.moveTo(c + side * 236, 272);
            h.lineTo(c + side * 365, 272);
            h.curveTo(c + side * 382, 272, c + side * 384, 286, c + side * 380, 305);
            h.curveTo(c + side * 362, 420, c + side * 262, 512, c + side * 128, 575);
            h.lineTo(c + side * 160, 527);
            h.curveTo(c + side * 262, 490, c + side * 322, 420, c + side * 333, 330);
            h.lineTo(c + side * 236, 306);
            h.closePath();
            p.append(h, false);
        }
        return p;
    }

    /** The banner across the bottom of the cup and its two folded tails. */
    private static Path2D[] ribbon() {
        Path2D band = new Path2D.Double();
        band.moveTo(222, 790);
        band.quadTo(627, 690, 1030, 790);
        band.lineTo(995, 905);
        band.quadTo(627, 793, 262, 908);
        band.closePath();
        double c = U / 2;
        Path2D left = new Path2D.Double();
        left.moveTo(82, 852); left.lineTo(212, 820); left.lineTo(250, 925); left.lineTo(334, 945); left.lineTo(200, 975); left.lineTo(90, 998); left.lineTo(148, 908); left.closePath();
        Path2D right = new Path2D.Double();
        right.moveTo(2 * c - 82, 852); right.lineTo(2 * c - 212, 820); right.lineTo(2 * c - 250, 925); right.lineTo(2 * c - 334, 945); right.lineTo(2 * c - 200, 975); right.lineTo(2 * c - 90, 998); right.lineTo(2 * c - 148, 908); right.closePath();
        return new Path2D[]{left, right, band};
    }
}
