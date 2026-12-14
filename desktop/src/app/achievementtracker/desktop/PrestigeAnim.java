package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * The prestige moment, played over the whole window. The program fades to dark first, then the level ring fills and turns
 * to the tier colour, bursts, and the tier's trophy rises out of the flash while the XP bar drains back to level 1.
 * A click, Enter, Space or Esc ends it at any time. Everything is already saved before it starts.
 */
final class PrestigeAnim extends JComponent {
    private static final double FADE = 1.1;                    // seconds of fading to dark before the animation starts
    private static final double DW = 920, DH = 560;            // the drawing is laid out on this size and scaled to fit the window
    private static final Color TEAL = new Color(79, 209, 184);

    private final Store store;
    private final int tier;
    private final long oldXp, toNext;
    private final Color tint;
    private final Runnable done;
    private final Component oldGlass;
    private final JFrame frame;
    private final long t0 = System.currentTimeMillis();
    private final Timer timer;
    private long finishAt = -1;
    private boolean ended;

    private final double[][] embers = new double[90][], pull = new double[46][];
    private final double[][] shards = new double[24][];

    private PrestigeAnim(JFrame frame, Store store, int tier, long oldXp, long toNext, Runnable done) {
        this.frame = frame; this.store = store; this.tier = tier; this.oldXp = oldXp; this.toNext = toNext; this.done = done;
        this.tint = Look.c(Look.prestigeColour(tier));
        this.oldGlass = frame.getGlassPane();
        Random r = new Random(7);
        for (int i = 0; i < embers.length; i++) embers[i] = new double[]{r.nextDouble() * 6.283, 60 + r.nextDouble() * 220, 2.0 + r.nextDouble() * 0.7, 2.2 + r.nextDouble() * 2.4, 1.2 + r.nextDouble() * 2.6, 25 + r.nextDouble() * 60};
        for (int i = 0; i < pull.length; i++) pull[i] = new double[]{r.nextDouble() * 6.283, 1.6 + r.nextDouble() * 1.8, 0.9 + r.nextDouble() * 0.6};
        for (int i = 0; i < shards.length; i++) shards[i] = new double[]{i * 15, (r.nextDouble() - .5) * 5, 0.9 + r.nextDouble() * 1.1};
        setOpaque(false);
        setFocusable(true);
        java.awt.event.MouseAdapter click = new java.awt.event.MouseAdapter() { @Override public void mousePressed(java.awt.event.MouseEvent e) { finish(); } };
        addMouseListener(click);
        addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent e) {
                int k = e.getKeyCode();
                if (k == java.awt.event.KeyEvent.VK_ESCAPE || k == java.awt.event.KeyEvent.VK_ENTER || k == java.awt.event.KeyEvent.VK_SPACE) finish();
            }
        });
        timer = new Timer(16, e -> {
            repaint();
            if (finishAt > 0 && System.currentTimeMillis() - finishAt > 650) close();
        });
    }

    /** Plays the animation, then calls `done` (which should refresh the screens). With animations off it only calls `done`. */
    static void play(JFrame frame, Store store, int tier, long oldXp, long toNext, Runnable done) {
        if (frame == null || !Look.motionOn("effects")) { done.run(); return; }
        try {
            PrestigeAnim a = new PrestigeAnim(frame, store, tier, oldXp, toNext, done);
            frame.setGlassPane(a);
            a.setVisible(true);
            a.requestFocusInWindow();
            a.timer.start();
            Sfx.play(store, "prestige:" + tier);                    // the sound is laid out to match the animation from this moment
        } catch (RuntimeException e) { done.run(); }
    }

    private void finish() { if (finishAt < 0) finishAt = System.currentTimeMillis(); }

    private void close() {
        if (ended) return;
        ended = true;
        timer.stop();
        Sfx.stop();
        setVisible(false);
        frame.setGlassPane(oldGlass);
        oldGlass.setVisible(false);
        done.run();
    }

    // ---- helpers ------------------------------------------------------------------------------------

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
    private static double seg(double t, double a, double b) { return clamp((t - a) / (b - a)); }
    private static double easeOut(double v) { v = clamp(v); return 1 - Math.pow(1 - v, 3); }
    private static double easeInOut(double v) { v = clamp(v); return v < .5 ? 4 * v * v * v : 1 - Math.pow(-2 * v + 2, 3) / 2; }
    private static double back(double v) { v = clamp(v); double c = 1.9; return 1 + (c + 1) * Math.pow(v - 1, 3) + c * Math.pow(v - 1, 2); }
    private static Color mix(Color a, Color b, double t) {
        t = clamp(t);
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t), (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
    private static Color al(Color c, double a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * clamp(a))); }
    private static Font font(double size, boolean bold) { return Look.f(1, bold).deriveFont((float) size); }

    private static void glow(Graphics2D g, double cx, double cy, double r, Color c, double alpha) {
        if (alpha <= 0.002) return;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 1f}, new Color[]{al(c, alpha), al(c, 0)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static void spaced(Graphics2D g, String text, double cx, double y, double gap) {
        FontMetrics fm = g.getFontMetrics();
        double w = 0;
        for (int i = 0; i < text.length(); i++) w += fm.charWidth(text.charAt(i)) + (i < text.length() - 1 ? gap : 0);
        double x = cx - w / 2;
        for (int i = 0; i < text.length(); i++) { g.drawString(String.valueOf(text.charAt(i)), (float) x, (float) y); x += fm.charWidth(text.charAt(i)) + gap; }
    }

    private static void centred(Graphics2D g, String text, double cx, double y) {
        g.drawString(text, (float) (cx - g.getFontMetrics().stringWidth(text) / 2.0), (float) y);
    }

    // ---- painting -----------------------------------------------------------------------------------

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        int W = getWidth(), H = getHeight();
        double t = (System.currentTimeMillis() - t0) / 1000.0;
        double out = outAlpha();
        g.setComposite(AlphaComposite.SrcOver.derive((float) out));

        // 1. the program fades to dark
        double dark = easeInOut(seg(t, 0, FADE));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(W / 2.0, H * .42), (float) Math.max(W, H) * .65f, new float[]{0f, 1f}, new Color[]{al(new Color(22, 34, 47), dark * .992), al(new Color(8, 13, 19), dark * .997)}));
        g.fillRect(0, 0, W, H);
        double tt = t - FADE;
        if (tt < 0) { g.dispose(); return; }

        double s = Math.max(0.7, Math.min(1.7, Math.min(W / DW, H / (DH + 40))));
        g.translate((W - DW * s) / 2, (H - DH * s) / 2);
        g.scale(s, s);
        scene(g, tt);
        g.dispose();
    }

    /**
     * One frame of the animation, t seconds after the fade to dark. The timeline: the ring charges (0 to 2 s), bursts into shards at 2 s,
     * the trophy and title come in (about 2 to 4 s), the XP bar drains (4.6 to 5.9 s) and the hint appears at about 6.6 s.
     * The origin is the middle of the design area (DW x DH); every part reads its own timing from t.
     */
    private void scene(Graphics2D g, double t) {
        final Color gold = tint;
        double cx = DW / 2, cy = DH * .4, R = 112;
        double charge = seg(t, 1.3, 2.0);
        boolean burst = t >= 2.0;

        glow(g, cx, cy, 300, gold, easeOut(seg(t, 2.0, 2.8)) * (0.55 + 0.1 * Math.sin(t * 2)) * .38);

        drawRays(g, t, cx, cy, R, gold);
        drawPulledSparks(g, t, cx, cy, R, gold, charge);

        AffineTransform base = g.getTransform();
        g.translate(cx, cy);
        if (!burst) drawChargingRing(g, t, R, gold, charge);
        else drawBurst(g, t, R, gold);
        drawTrophy(g, t, gold);
        g.setTransform(base);

        drawEmbers(g, t, cx, cy, gold);
        drawCaptions(g, t, cx, cy);
        drawXpBar(g, t, cx, gold, outAlpha());
        drawHint(g, t, cx, cy);
        drawFlash(g, t, outAlpha());
    }

    /** Slow-turning light rays behind the ring, fading in just after the burst. */
    private void drawRays(Graphics2D g, double t, double cx, double cy, double R, Color gold) {
        double rays = easeOut(seg(t, 2.3, 3.4)) * .9;
        if (rays > 0) {
            AffineTransform keep = g.getTransform();
            g.translate(cx, cy);
            g.rotate(t * .07);
            for (int r = 0; r < 14; r++) {
                g.rotate(Math.PI * 2 / 14);
                g.setPaint(new LinearGradientPaint(new Point2D.Double(0, 0), new Point2D.Double(0, -330), new float[]{0f, .35f, 1f}, new Color[]{al(gold, 0), al(gold, .16 * rays), al(gold, 0)}));
                Path2D p = new Path2D.Double();
                p.moveTo(-5, -R * .6); p.lineTo(5, -R * .6); p.lineTo(24, -330); p.lineTo(-24, -330); p.closePath();
                g.fill(p);
            }
            g.setTransform(keep);
        }
    }

    /** Sparks pulled into the ring while it charges, turning from teal to gold as it fills. */
    private void drawPulledSparks(Graphics2D g, double t, double cx, double cy, double R, Color gold, double charge) {
        if (t > .9 && t < 2.05) {
            for (double[] q : pull) {
                double pr = seg(t, q[2], 2.0);
                if (pr <= 0) continue;
                double dist = R * q[1] * (1 - easeInOut(pr)) + R * .9;
                g.setColor(al(mix(TEAL, gold, charge), (1 - pr) * .9 + .1 * pr));
                g.fill(new Ellipse2D.Double(cx + Math.cos(q[0]) * dist - 2.2, cy + Math.sin(q[0]) * dist - 2.2, 4.4, 4.4));
            }
        }
    }

    /** Before the burst: the ring fills while the level counts up to 100 (the origin is the ring centre). */
    private void drawChargingRing(Graphics2D g, double t, double R, Color gold, double charge) {
        double fill = easeOut(seg(t, .05, 1.2));
        Color col = mix(TEAL, gold, charge);
        double sc = 1 - .07 * easeInOut(charge) + Math.sin(t * 38) * .004 * charge;
        AffineTransform k2 = g.getTransform();
        g.scale(sc, sc);
        g.setStroke(new BasicStroke(16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 255, 255, 18));
        g.draw(new Ellipse2D.Double(-R, -R, R * 2, R * 2));
        for (int i = 3; i >= 1; i--) {                         // a soft glow under the bright arc
            g.setStroke(new BasicStroke(16f + i * (4f + (float) charge * 7f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(al(col, .07 + charge * .04));
            g.draw(new Arc2D.Double(-R, -R, R * 2, R * 2, 90, -360 * fill, Arc2D.OPEN));
        }
        g.setStroke(new BasicStroke(16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(col);
        g.draw(new Arc2D.Double(-R, -R, R * 2, R * 2, 90, -360 * fill, Arc2D.OPEN));
        int lv = 1 + (int) Math.round(99 * fill);
        g.setFont(font(13, true));
        g.setColor(mix(new Color(138, 155, 173), gold, charge));
        spaced(g, "LEVEL", 0, -22, 3);
        g.setFont(font(64, true));
        g.setColor(new Color(232, 238, 244));
        centred(g, String.valueOf(lv), 0, 34);
        g.setTransform(k2);
    }

    /** At the burst: the ring breaks into shards and three shock waves spread out (the origin is the ring centre). */
    private void drawBurst(Graphics2D g, double t, double R, Color gold) {
        double bt = t - 2.0, fade = 1 - seg(t, 2.1, 3.1);
        if (fade > 0) {
            for (double[] sh : shards) {
                double d = easeOut(bt / 1.1) * 190 * sh[2];
                AffineTransform k2 = g.getTransform();
                g.rotate((sh[0] + 7) * Math.PI / 180);
                g.translate(d, 0);
                g.rotate(sh[1] * bt);
                g.setStroke(new BasicStroke((float) (12 * (1 - bt * .4)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(al(gold, fade * .25));
                g.draw(new Line2D.Double(-17, 0, 17, 0));
                g.setColor(al(gold, fade));
                g.draw(new Line2D.Double(-14, 0, 14, 0));
                g.setTransform(k2);
            }
        }
        for (int i = 0; i < 3; i++) {
            double sw = seg(t, 2.0 + i * .14, 3.2 + i * .14);
            if (sw > 0 && sw < 1) {
                double rr = R + easeOut(sw) * 330;
                g.setStroke(new BasicStroke((float) (6 * (1 - sw) + 1)));
                g.setColor(al(i == 1 ? TEAL : gold, (1 - sw) * .7));
                g.draw(new Ellipse2D.Double(-rr, -rr, rr * 2, rr * 2));
            }
        }
    }

    /** The trophy popping in with a bounce, a slow bob and a glint sliding across it (the origin is the ring centre). */
    private void drawTrophy(Graphics2D g, double t, Color gold) {
        double tp = seg(t, 2.15, 3.0);
        if (tp > 0) {
            double bob = t > 4.2 ? Math.sin((t - 4.2) * 1.6) * 4 : 0;
            double D = 230 * back(tp);
            AffineTransform k2 = g.getTransform();
            g.translate(0, bob);
            BufferedImage img = Look.trophy(tier);
            Composite oc = g.getComposite();
            g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1.0, ((AlphaComposite) oc).getAlpha() * clamp(tp * 2.2))));
            glow(g, 0, 0, D * .75, gold, .45);
            if (img != null) {
                g.drawImage(img, (int) (-D / 2), (int) (-D / 2), (int) D, (int) D, null);
                double gp = t < 3.4 ? seg(t, 2.8, 3.4) : ((t - 3.4) % 4.2) / .9;
                if (gp > 0 && gp < 1) {                                  // a white glint sliding across, only where the trophy is
                    BufferedImage gl = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D q = gl.createGraphics();
                    q.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    q.drawImage(img, 0, 0, 256, 256, null);
                    q.setComposite(AlphaComposite.SrcAtop);
                    double gx = -60 + gp * 380;
                    q.translate(128, 128); q.rotate(.35); q.translate(-128, -128);
                    q.setPaint(new LinearGradientPaint((float) (gx - 40), 0, (float) (gx + 40), 0, new float[]{0f, .5f, 1f}, new Color[]{new Color(255, 255, 255, 0), new Color(255, 255, 255, 178), new Color(255, 255, 255, 0)}));
                    q.fill(new Rectangle2D.Double(gx - 40, -100, 80, 460));
                    q.dispose();
                    g.drawImage(gl, (int) (-D / 2), (int) (-D / 2), (int) D, (int) D, null);
                }
            } else {
                g.setColor(gold);
                g.setFont(Look.safe(font(D * .6, true), "★"));
                centred(g, "★", 0, D * .2);
            }
            g.setComposite(oc);
            g.setTransform(k2);
        }
    }

    /** Embers drifting up from the ring after the burst. */
    private void drawEmbers(Graphics2D g, double t, double cx, double cy, Color gold) {
        if (t >= 2.0) {
            for (double[] e : embers) {
                if (t < e[2]) continue;
                double age = (t - e[2]) % e[3], k = age / e[3], m = easeOut(Math.min(1, age / 1.4)) * e[1] * .9;
                double x = cx + Math.cos(e[0]) * m, y = cy + Math.sin(e[0]) * m - e[5] * age, r = e[4] * (1 - k * .5);
                g.setColor(al(gold, (1 - k) * .9));
                g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            }
        }
    }

    /** The title, and the line under it saying the level starts again. */
    private void drawCaptions(Graphics2D g, double t, double cx, double cy) {
        double ta = easeOut(seg(t, 3.1, 3.9));
        if (ta > 0) {
            g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1.0, ta * ((AlphaComposite) g.getComposite()).getAlpha())));
            g.setFont(font(36, true));
            g.setColor(new Color(232, 238, 244));
            spaced(g, "PRESTIGE " + tier, cx, cy + 192 + (1 - ta) * 14, 7);
        }
        g.setComposite(AlphaComposite.SrcOver);
        double outA = outAlpha();
        double sa = easeOut(seg(t, 3.7, 4.5));
        if (sa > 0) {
            g.setComposite(AlphaComposite.SrcOver.derive((float) (sa * outA)));
            g.setFont(font(15, false));
            g.setColor(new Color(138, 155, 173));
            centred(g, "Your level starts again. Everything else you earned stays.", cx, cy + 224);
        }
    }

    /** The XP bar draining back to level 1, with the prestige chip appearing at the end. */
    private void drawXpBar(Graphics2D g, double t, double cx, Color gold, double outA) {
        double ba = easeOut(seg(t, 3.9, 4.5));
        if (ba > 0) {
            double bw = 520, bx = cx - bw / 2, by = DH - 62, drain = easeInOut(seg(t, 4.6, 5.9));
            long xp = Math.round(oldXp * (1 - drain));
            double reset = seg(t, 5.9, 6.4);
            g.setComposite(AlphaComposite.SrcOver.derive((float) (ba * outA)));
            g.setColor(new Color(255, 255, 255, 20));
            g.fill(new RoundRectangle2D.Double(bx, by, bw, 10, 10, 10));
            double fw = Math.max(10, bw * (oldXp <= 0 ? 0 : xp / (double) oldXp));
            g.setColor(mix(gold, TEAL, drain));
            g.fill(new RoundRectangle2D.Double(bx, by, fw, 10, 10, 10));
            g.setFont(font(13, true));
            g.setColor(new Color(232, 238, 244));
            g.drawString(drain < 1 ? "Level 100  •  " + Look.num(xp) + " XP" : "Level 1  •  0 / " + Look.num(Math.max(0, toNext)) + " XP", (float) bx, (float) (by - 12));
            if (reset > 0) {
                g.setColor(al(gold, reset));
                String chip = "★ " + app.achievementtracker.core.Xp.prestigeName(tier) + " " + tier;
                g.setFont(Look.safe(g.getFont(), chip));
                g.drawString(chip, (float) (bx + bw - g.getFontMetrics().stringWidth(chip)), (float) (by - 12));
            }
        }
    }

    /** The "click to continue" hint, shown once everything has settled. */
    private void drawHint(Graphics2D g, double t, double cx, double cy) {
        double ha = seg(t, 6.6, 7.4);
        if (ha > 0 && finishAt < 0) {
            g.setComposite(AlphaComposite.SrcOver.derive((float) (ha * (0.55 + 0.25 * Math.sin(t * 2.4)))));
            g.setFont(font(12, false));
            g.setColor(new Color(138, 155, 173));
            centred(g, "Click anywhere to continue", cx, DH - 22);
        }
        g.setComposite(AlphaComposite.SrcOver);
    }

    /** The white flash at the burst, over the whole screen. */
    private void drawFlash(Graphics2D g, double t, double outA) {
        double fl = 1 - seg(t, 2.0, 2.4);
        double flash = t >= 2.0 ? fl : t >= 1.9 ? (t - 1.9) * 6 : 0;
        if (flash > 0) {
            g.setTransform(new AffineTransform());
            g.setColor(new Color(255, 248, 220, (int) Math.round(255 * clamp(flash * .8 * outA))));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }

    /** How visible the animation still is: 1, falling to 0 over 0.6 s once it is closing. */
    private double outAlpha() { return finishAt > 0 ? 1 - clamp((System.currentTimeMillis() - finishAt) / 600.0) : 1; }
}
