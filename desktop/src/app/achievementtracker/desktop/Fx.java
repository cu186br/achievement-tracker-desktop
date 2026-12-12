package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** The theme's effects drawn over the whole window (scan lines, a dark vignette, a picture, a faint flicker). Clicks pass straight through. */
final class Fx extends JComponent {
    private final Skin k;
    private BufferedImage cache;
    private int cw, ch;
    private float flick;
    private int flickLevel, tick;
    private double rollY = -1000;
    private javax.swing.Timer timer;

    private Fx(Skin k) { this.k = k; setOpaque(false); }

    /** True when the theme has anything to draw. */
    static boolean wanted(Skin k) { return k != null && (k.scanlines > 0 || k.vignette > 0 || k.overlay != null || k.flicker > 0 || k.roll > 0); }

    /** Puts the effects on the window (or takes them off). Called whenever the window is built. */
    static void install(JFrame frame, Skin k) {
        JLayeredPane lp = frame.getLayeredPane();
        for (Component c : lp.getComponents()) if (c instanceof Fx) { ((Fx) c).stop(); lp.remove(c); }
        if (!wanted(k)) { lp.repaint(); return; }
        Fx fx = new Fx(k);
        fx.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        lp.add(fx, JLayeredPane.DRAG_LAYER);
        lp.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) { if (fx.getParent() == lp) fx.setBounds(0, 0, lp.getWidth(), lp.getHeight()); }
        });
        if (k.flicker > 0 || k.roll > 0) fx.start();
    }

    /** Hides the effects layer (true) or shows it again (false). A full-screen game draws from a picture of the window that already has the scan lines in it,
     *  so keeping this layer on top would only double them and force a whole-window blend on every frame. */
    static void hold(JFrame frame, boolean on) {
        for (Component c : frame.getLayeredPane().getComponents()) if (c instanceof Fx) c.setVisible(!on);
        frame.getLayeredPane().repaint();
    }

    private void start() {
        if (timer != null) return;
        timer = new javax.swing.Timer(k.roll > 0 ? 40 : 90, e -> {
            if (!Look.motionOn("effects")) { if (flick != 0 || rollY > -160) { flick = 0; flickLevel = 0; rollY = -1000; repaint(); } return; }
            // Repaint only what changed. A full-window repaint redraws every card under this layer, so a tick that changes nothing
            // (or only the moving band) must not cost a whole frame.
            boolean all = false;
            if (k.flicker > 0 && ++tick % 3 == 0) {                 // a new brightness a few times a second; whole-window only when its 8-bit level really changes
                int lv = (int) Math.round(Math.random() * k.flicker * 255);
                if (lv != flickLevel) { flickLevel = lv; flick = lv / 255f; all = true; }
            }
            if (all) { rollY = bandY(); repaint(); return; }
            if (k.roll > 0) {                                      // every ten seconds a faint band crosses the screen top to bottom
                double old = rollY, now = bandY();
                rollY = now;
                if (old > -160 || now > -160) {
                    int y0 = (int) Math.max(0, Math.min(old, now) - 2), y1 = (int) Math.min(getHeight(), Math.max(old, now) + 162);
                    if (y1 > y0) repaint(0, y0, getWidth(), y1 - y0);
                }
            }
        });
        timer.start();
    }

    private double bandY() {
        if (k.roll <= 0) return -1000;
        double phase = (System.currentTimeMillis() % 10000) / 10000.0;
        return phase < 0.45 ? (phase / 0.45) * (getHeight() + 160) - 160 : -1000;
    }

    private void stop() { if (timer != null) timer.stop(); timer = null; }

    @Override public boolean contains(int x, int y) { return false; }       // never takes the mouse

    @Override protected void paintComponent(Graphics g0) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (cache == null || cw != w || ch != h) { cache = build(w, h); cw = w; ch = h; }
        g0.drawImage(cache, 0, 0, null);
        if (rollY > -160 && rollY < getHeight() && k.roll > 0) {
            Graphics2D g = (Graphics2D) g0.create();
            int y0 = (int) rollY;
            Color c = Look.c(Look.text);
            g.setPaint(new GradientPaint(0, y0, new Color(c.getRed(), c.getGreen(), c.getBlue(), 0), 0, y0 + 80, new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(40 * k.roll))));
            g.fillRect(0, y0, w, 80);
            g.setPaint(new GradientPaint(0, y0 + 80, new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(40 * k.roll)), 0, y0 + 160, new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)));
            g.fillRect(0, y0 + 80, w, 80);
            g.dispose();
        }
        if (flick > 0.002f) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, flick)));
            g.setColor(Look.light ? Color.BLACK : Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.dispose();
        }
    }

    private BufferedImage build(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        if (k.overlay != null) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, k.overlayAlpha));
            if ("stretch".equals(k.overlayMode)) g.drawImage(k.overlay, 0, 0, w, h, null);
            else for (int y = 0; y < h; y += Math.max(1, k.overlay.getHeight())) for (int x = 0; x < w; x += Math.max(1, k.overlay.getWidth())) g.drawImage(k.overlay, x, y, null);
            g.setComposite(AlphaComposite.SrcOver);
        }
        if (k.scanlines > 0) {
            g.setColor(new Color(0, 0, 0, Math.round(255 * Math.min(1f, k.scanlines))));
            for (int y = 0; y < h; y += k.scanlineGap) g.fillRect(0, y, w, 1);
        }
        if (k.vignette > 0) {
            float r = (float) Math.hypot(w, h) / 2f;
            g.setPaint(new RadialGradientPaint(w / 2f, h / 2f, r, new float[]{0.55f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, Math.round(255 * Math.min(1f, k.vignette)))}));
            g.fillRect(0, 0, w, h);
        }
        g.dispose();
        return img;
    }
}
