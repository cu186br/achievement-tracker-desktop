package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * The pages of the window. Switching is in two steps so two pages never show at once: the page you are on fades out very quickly,
 * then the next one is loaded and fades in with a small rise.
 */
final class Pages extends JPanel {
    private final CardLayout cl = new CardLayout();
    private BufferedImage out;            // the page being faded out (a picture of it)
    private boolean fadingIn;
    private float t = 1f;
    private long started;
    private javax.swing.Timer timer;
    private static final int MS_OUT = 90, MS_IN = 170;
    int dir = 1;                          // +1: the next page is to the right of the current one, -1: to the left (for the turning transition)
    private BufferedImage oldFace, newFace;
    private boolean turning;

    Pages() {
        super();
        setLayout(cl);
        setOpaque(false);
    }

    boolean canAnimate() { return getWidth() > 0 && getHeight() > 0 && !Look.animOff() && !(Look.skin != null && "none".equals(Look.skin.pages)); }

    private static boolean rotate() { return Look.skin != null && "rotate".equals(Look.skin.pages); }
    private static boolean wipe() { return Look.skin != null && "wipe".equals(Look.skin.pages); }
    private static int msIn() { return Look.skin != null && Look.skin.pageMs > 0 ? Look.skin.pageMs : MS_IN; }
    private static int msOut() { return Look.skin != null && Look.skin.pageMs > 0 ? Math.max(10, Look.skin.pageMs / 2) : MS_OUT; }

    /** Fades the current page out quickly, then runs `next` (which switches the page). Runs it at once when animations are off. */
    void fadeOutThen(final Runnable next) {
        if (rotate() && canAnimate()) {                                  // turning: take a picture of this page, switch at once, then turn from one to the other
            stop();
            oldFace = snapshot();
            next.run();
            return;
        }
        if (!canAnimate() || wipe()) { next.run(); return; }           // a wipe has no leaving step: the new page is drawn over the old one line by line
        stop();
        BufferedImage snap = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = snap.createGraphics();
        paint(g);
        g.dispose();
        out = snap;
        t = 0f;
        started = System.nanoTime();
        timer = new javax.swing.Timer(15, e -> {
            t = Math.min(1f, (System.nanoTime() - started) / (msOut() * 1_000_000f));
            repaint();
            if (t >= 1f) { stop(); next.run(); }
        });
        timer.start();
    }

    /** Shows a page; with animate it fades in and rises into place. */
    void show(String id, boolean animate) {
        BufferedImage keep = oldFace;                                     // the picture of the page we are leaving (turning transition)
        stop();
        oldFace = keep;
        cl.show(this, id);
        if (oldFace != null) {
            if (!animate || !canAnimate()) { oldFace = null; return; }
            validate();
            newFace = snapshot();
            turning = true;
            t = 0f;
            started = System.nanoTime() + 30_000_000L;       // the first frame costs the most; the clock starts just after it
            timer = new javax.swing.Timer(8, e -> {
                t = Math.max(0f, Math.min(1f, (System.nanoTime() - started) / (Math.max(320, msIn() * 2.4f) * 1_000_000f)));
                if (t >= 1f) stop();
                repaint();
            });
            timer.start();
            return;
        }
        if (!animate || !canAnimate()) return;
        fadingIn = true;
        t = 0f;
        started = System.nanoTime();
        timer = new javax.swing.Timer(15, e -> {
            t = Math.min(1f, (System.nanoTime() - started) / (msIn() * 1_000_000f));
            if (t >= 1f) stop();
            repaint();
        });
        timer.start();
    }

    private int strip = 2;                 // width of the slices the turning page is drawn in; widens by itself on a slow computer

    private BufferedImage snapshot() {
        BufferedImage b = new BufferedImage(Math.max(1, getWidth()), Math.max(1, getHeight()), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = b.createGraphics();
        super.paintChildren(g);
        g.dispose();
        return b;
    }

    /**
     * The page turns like the faces of a box: the one you are on swings away to the side while the next swings in from the other,
     * both seen in perspective and shaded as they turn, like the pause screen of an adventure game.
     */
    private void paintTurn(Graphics2D g) {
        double w = getWidth(), h = getHeight(), half = w / 2, cx = w / 2, cy = h / 2;
        double e = t * t * t * (t * (t * 6 - 15) + 10);                           // smootherstep: eases in and out with no sudden start or stop
        double th = e * Math.PI / 2 * dir;                                        // how far the box has turned
        double far = w * 1.8, s0 = far / (far - half);                            // camera distance; scale so the front face fills the page at rest
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);     // plain copying is several times faster than smoothing, and the slices are thin
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        long t0 = System.nanoTime();
        for (int face = 0; face < 2; face++) {
            BufferedImage im = face == 0 ? oldFace : newFace;
            double a = face == 0 ? th : th - Math.PI / 2 * dir;                   // the new face sits a quarter turn behind
            double ca = Math.cos(a), sa = Math.sin(a), shade = Math.min(0.7, Math.abs(sa) * 0.75);   // the face turning away gets darker
            java.util.ArrayList<double[]> tp = new java.util.ArrayList<>(), bp = new java.util.ArrayList<>();
            for (int x = 0; x < w; x += strip) {
                int xe = (int) Math.min(w, x + strip);
                double[] px = new double[2], sc = new double[2];
                for (int k = 0; k < 2; k++) {
                    double lx = (k == 0 ? x : xe) - cx;
                    double xr = lx * ca - half * sa, zr = lx * sa + half * ca;
                    double sf = far / (far - zr) / s0;
                    px[k] = cx + xr * sf; sc[k] = sf;
                }
                if (px[1] <= px[0]) continue;                                     // a face turned edge-on or away
                double sMid = (sc[0] + sc[1]) / 2, hh = h * sMid;
                int dx0 = (int) Math.floor(px[0]), dx1 = (int) Math.ceil(px[1]);
                if (dx1 <= dx0) continue;
                int dy0 = (int) Math.round(cy - hh / 2), dy1 = (int) Math.round(cy + hh / 2);
                g.drawImage(im, dx0, dy0, dx1, dy1, x, 0, xe, (int) h, null);
                tp.add(new double[]{dx0, dy0}); tp.add(new double[]{dx1, dy0});
                bp.add(new double[]{dx0, dy1}); bp.add(new double[]{dx1, dy1});
            }
            if (shade > 0.02 && !tp.isEmpty()) {                                  // one shaded shape over the whole face instead of one per slice
                java.awt.geom.Path2D.Double poly = new java.awt.geom.Path2D.Double();
                poly.moveTo(tp.get(0)[0], tp.get(0)[1]);
                for (double[] q : tp) poly.lineTo(q[0], q[1]);
                for (int i = bp.size() - 1; i >= 0; i--) poly.lineTo(bp.get(i)[0], bp.get(i)[1]);
                poly.closePath();
                g.setColor(new Color(0, 0, 0, (int) (shade * 255)));
                g.fill(poly);
            }
        }
        long took = (System.nanoTime() - t0) / 1_000_000;                         // too slow to keep up: draw in wider slices
        if (took > 14 && strip < 8) strip += 2; else if (took < 6 && strip > 2) strip -= 1;
    }

    private void stop() {
        if (timer != null) timer.stop();
        timer = null;
        turning = false; oldFace = null; newFace = null;
        out = null;
        fadingIn = false;
        t = 1f;
    }

    @Override protected void paintChildren(Graphics g) {
        if (turning && oldFace != null && newFace != null && t < 1f) { Graphics2D gt = (Graphics2D) g.create(); paintTurn(gt); gt.dispose(); return; }
        if (out != null) {                                                // leaving: only the old page, getting fainter
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, 1f - t)));
            g2.drawImage(out, 0, 0, null);
            g2.dispose();
            return;
        }
        if (!fadingIn || t >= 1f) { super.paintChildren(g); return; }
        if (wipe()) {                                                     // arriving: the page is drawn from the top, a few lines at a time, like a slow terminal
            Graphics2D gw = (Graphics2D) g.create();
            int step = Math.max(6, Math.round(14 * Look.scale));
            int rows = Math.max(1, Math.round(t * getHeight() / (float) step)) * step;
            gw.clipRect(0, 0, getWidth(), Math.min(getHeight(), rows));
            super.paintChildren(gw);
            gw.dispose();
            gw = (Graphics2D) g.create();
            gw.setColor(Look.c(Look.acc));
            if (rows < getHeight()) gw.fillRect(0, rows - 2, getWidth(), 2);
            gw.dispose();
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();                          // arriving: only the new page, fading in
        float e = 1f - (1f - t) * (1f - t) * (1f - t);                    // ease out
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, e));
        g2.translate(0, Math.round((1f - e) * 16));
        super.paintChildren(g2);
        g2.dispose();
    }
}
