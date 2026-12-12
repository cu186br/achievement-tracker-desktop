package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Full-screen start-up animations drawn with code (no pictures): "summit" (a mountain rises and fades away into the background) and
 * "cards" (a deck rises, throws its cards across the screen, and they stick together to spell TRACKER). Once per run; a click or key skips.
 */
final class Overture extends JWindow {
    private static boolean shown;
    private static Store st;                     // for the real numbers on the title screen's save file
    private final String kind;
    private final JFrame frame;
    private final long t0 = System.currentTimeMillis();
    private final long total, fadeMs;
    private final javax.swing.Timer timer;
    private boolean skip;
    private long skippedAt = -1;

    // summit
    private Path2D[] ridges;
    private Path2D peak;
    private double[][] stars;

    // cards
    private static final int CARDS = 104;       // two decks: a 3 x 5 block font needs 70 cards to read well
    private static final class Card { double sx, sy, sa, tx, ty, ta, launch, settle; int rank, suit; boolean used; double scatterScale = 1; }
    private final List<Card> cards = new ArrayList<>();
    private Font suitFont;
    private boolean suitsOk;
    private double stickScale = 1;
    private double lastW, lastH;

    /** The start-up animation to play: the one picked in Settings, or the theme's own. Empty for none. */
    static String chosen(Store store) {
        String pick = store == null ? "" : store.pref("startup_pick", "");
        if (pick.equals("none")) return "";
        if (pick.equals("boot") || pick.equals("summit") || pick.equals("cards") || pick.equals("title") || pick.equals("glitch")) return pick;
        return Look.skin == null ? "" : Look.skin.startup;
    }

    static void play(JFrame frame, Store store) {
        if (shown) return;
        String k = chosen(store);
        if (!k.equals("summit") && !k.equals("cards") && !k.equals("title") && !k.equals("glitch")) return;
        shown = true;
        st = store;
        preview(frame, k);
    }

    static void preview(JFrame frame, String k, Store store) { st = store; preview(frame, k); }

    /** Plays one of them now, even if it already played this run (Developer tools). kind is summit or cards. */
    static void preview(JFrame frame, String k) {
        try {
            Overture o = new Overture(frame, k);
            o.setVisible(true);
            o.toFront();
            o.requestFocus();
            o.timer.start();
        } catch (Exception e) { /* nothing to draw on: skip it */ }
    }

    /** Sets up the full-screen window for one kind of start-up show ("summit", "title", "glitch" or the card show) and how long it lasts. */
    private Overture(JFrame frame, String kind) {
        super();
        this.frame = frame;
        this.kind = kind;
        total = kind.equals("summit") ? 5200 : kind.equals("title") ? 12400 : kind.equals("glitch") ? 6400 : 9800;
        fadeMs = kind.equals("summit") ? 1300 : kind.equals("title") ? 1400 : kind.equals("glitch") ? 900 : 800;
        Rectangle b;
        try { b = frame != null && frame.isShowing() ? frame.getGraphicsConfiguration().getBounds() : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds(); }
        catch (Exception e) { b = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()); }
        setBounds(b);
        setAlwaysOnTop(true);
        setFocusableWindowState(true);
        JPanel p = new JPanel() { @Override protected void paintComponent(Graphics g) { draw((Graphics2D) g, getWidth(), getHeight()); } };
        p.setFocusable(true);
        p.addKeyListener(new java.awt.event.KeyAdapter() { @Override public void keyPressed(java.awt.event.KeyEvent e) { skip(); } });
        p.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mousePressed(java.awt.event.MouseEvent e) { skip(); } });
        setContentPane(p);
        timer = new javax.swing.Timer(16, e -> tick());
        SwingUtilities.invokeLater(p::requestFocusInWindow);
    }

    private void skip() {
        long t = System.currentTimeMillis() - t0;
        if (!skip && t < total - fadeMs) { skip = true; skippedAt = t; }
    }

    /** Milliseconds into the show; a skip jumps straight to the fade. */
    private long clock() {
        long t = System.currentTimeMillis() - t0;
        return skip ? Math.max(t, total - fadeMs + (t - skippedAt)) : t;
    }

    private void tick() {
        long t = clock();
        long fade = t - (total - fadeMs);
        if (fade > fadeMs) {
            timer.stop();
            dispose();
            if (frame != null) { frame.toFront(); frame.requestFocus(); }
            return;
        }
        if (fade > 0 && Look.windowFade()) { try { setOpacity((float) Math.max(0.0, 1 - fade / (double) fadeMs)); } catch (Exception e) { /* not supported: it just ends */ } }
        repaint();
    }

    // ---- helpers ------------------------------------------------------------------------------------

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
    private static double seg(double t, double a, double b) { return clamp((t - a) / (b - a)); }
    private static double easeOut(double v) { v = clamp(v); return 1 - Math.pow(1 - v, 3); }
    private static double easeInOut(double v) { v = clamp(v); return v < 0.5 ? 4 * v * v * v : 1 - Math.pow(-2 * v + 2, 3) / 2; }
    private static Color mix(int a, int b, double f) {
        int r = (int) Math.round(((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f), g = (int) Math.round(((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f), bl = (int) Math.round((a & 255) * (1 - f) + (b & 255) * f);
        return new Color(r, g, bl);
    }

    private void draw(Graphics2D g, int w, int h) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        long t = clock();
        if (kind.equals("summit")) drawSummit(g, w, h, t / 1000.0); else if (kind.equals("title")) drawTitle(g, w, h, t / 1000.0); else if (kind.equals("glitch")) drawGlitch(g, w, h, t / 1000.0); else drawCards(g, w, h, t / 1000.0);
    }

    // ---- summit -------------------------------------------------------------------------------------

    private static Path2D ridge(long seed, double w, double baseY, double amp, int steps, double rough) {
        Random r = new Random(seed);
        double[] ys = new double[steps + 1];
        ys[0] = r.nextDouble() * 0.5; ys[steps] = r.nextDouble() * 0.5;
        for (int span = steps; span > 1; span /= 2) {                      // midpoint displacement: jagged but smooth enough
            double d = rough * span / steps;
            for (int i = span / 2; i < steps; i += span) ys[i] = (ys[i - span / 2] + ys[Math.min(steps, i + span / 2)]) / 2 + (r.nextDouble() - 0.5) * d * 2;
        }
        double lo = 1e9, hi = -1e9;
        for (double y : ys) { lo = Math.min(lo, y); hi = Math.max(hi, y); }
        Path2D p = new Path2D.Double();
        p.moveTo(-0.05 * w, baseY + amp * 3);
        for (int i = 0; i <= steps; i++) p.lineTo(-0.05 * w + 1.1 * w * i / steps, baseY - amp * (ys[i] - lo) / Math.max(1e-6, hi - lo));
        p.lineTo(1.05 * w, baseY + amp * 3);
        p.closePath();
        return p;
    }

    private void buildSummit(int w, int h) {
        ridges = new Path2D[]{ridge(11, w, 0.60 * h, 0.20 * h, 64, 0.9), ridge(23, w, 0.70 * h, 0.22 * h, 64, 1.0), ridge(41, w, 0.90 * h, 0.07 * h, 64, 0.8)};
        Random r = new Random(7);
        double cx = w / 2.0, apex = 0.16 * h, base = 0.92 * h, half = 0.46 * w;
        Path2D p = new Path2D.Double();
        p.moveTo(cx - half, base + 40);
        int n = 18;
        for (int i = 1; i < n; i++) { double u = i / (double) n; p.lineTo(cx - half + half * u * 0.97 + (r.nextDouble() - 0.5) * w * 0.012, base - (base - apex) * Math.pow(u, 0.82) * (0.97 + r.nextDouble() * 0.06)); }
        p.lineTo(cx, apex);
        for (int i = n - 1; i >= 1; i--) { double u = i / (double) n; p.lineTo(cx + half - half * u * 0.97 + (r.nextDouble() - 0.5) * w * 0.012, base - (base - apex) * Math.pow(u, 0.82) * (0.97 + r.nextDouble() * 0.06)); }
        p.lineTo(cx + half, base + 40);
        p.closePath();
        peak = p;
        stars = new double[70][];
        for (int i = 0; i < stars.length; i++) stars[i] = new double[]{r.nextDouble() * w, r.nextDouble() * h * 0.5, 0.8 + r.nextDouble() * 1.8, r.nextDouble()};
    }

    /** Draws one frame of the mountain-summit show; t is the time in seconds since it began. */
    private void drawSummit(Graphics2D g, int w, int h, double t) {
        if (ridges == null || lastW != w || lastH != h) { buildSummit(w, h); lastW = w; lastH = h; }
        int bg = Look.bg, acc = Look.acc, tx = Look.text;
        g.setPaint(new GradientPaint(0, 0, mix(bg, 0x000000, 0.45), 0, h, mix(bg, acc, 0.22)));
        g.fillRect(0, 0, w, h);
        double starsA = easeOut(seg(t, 1.6, 3.0));
        for (double[] s : stars) {
            double tw = 0.6 + 0.4 * Math.sin(t * 2 + s[3] * 9);
            g.setColor(new Color(255, 255, 255, (int) Math.round(255 * starsA * tw * 0.8)));
            g.fill(new java.awt.geom.Ellipse2D.Double(s[0], s[1], s[2], s[2]));
        }
        double glow = easeOut(seg(t, 1.2, 3.0));
        double cx = w / 2.0;
        Color gc = mix(bg, acc, 0.9);
        g.setPaint(new RadialGradientPaint((float) cx, (float) (0.28 * h), (float) (0.5 * w), new float[]{0f, 1f}, new Color[]{new Color(gc.getRed(), gc.getGreen(), gc.getBlue(), (int) Math.round(120 * glow)), new Color(gc.getRed(), gc.getGreen(), gc.getBlue(), 0)}));
        g.fillRect(0, 0, w, h);
        double[] start = {0.0, 0.3, 0.55}, dur = {1.7, 1.8, 1.5};
        Color[] col = {mix(bg, tx, 0.10), mix(bg, tx, 0.17), mix(bg, 0x000000, 0.40)};
        for (int i = 0; i < 2; i++) {
            double off = (1 - easeOut(seg(t, start[i], start[i] + dur[i]))) * h * 0.8;
            g.setColor(col[i]);
            g.fill(AffineTransform.getTranslateInstance(0, off).createTransformedShape(ridges[i]));
        }
        double offP = (1 - easeOut(seg(t, 0.7, 3.0))) * h * 0.95;
        AffineTransform at = AffineTransform.getTranslateInstance(0, offP);
        Shape pk = at.createTransformedShape(peak);
        g.setPaint(new GradientPaint(0, (float) (0.16 * h + offP), mix(bg, acc, 0.35), 0, (float) (0.92 * h + offP), mix(bg, 0x000000, 0.25)));
        g.fill(pk);
        Shape oldClip = g.getClip();
        g.clip(pk);
        Path2D snow = new Path2D.Double();                                  // snow: a cap with a ragged lower edge
        double apexY = 0.16 * h + offP, line = apexY + 0.24 * h;
        snow.moveTo(cx - 0.5 * w, apexY - 10);
        snow.lineTo(cx + 0.5 * w, apexY - 10);
        Random zr = new Random(3);
        int zs = 22;
        for (int i = 0; i <= zs; i++) snow.lineTo(cx + 0.5 * w - w * i / zs, line + (i % 2 == 0 ? -1 : 1) * (0.02 + 0.03 * zr.nextDouble()) * h + Math.abs(i - zs / 2.0) * h * 0.004);
        snow.closePath();
        g.setColor(mix(tx, 0xffffff, 0.3));
        g.fill(snow);
        g.setPaint(new GradientPaint((float) (cx - 0.1 * w), 0, new Color(0, 0, 0, 0), (float) (cx + 0.25 * w), 0, new Color(bg >> 16 & 255, bg >> 8 & 255, bg & 255, 110)));   // one side in shadow
        g.fill(pk);
        g.setClip(oldClip);
        double off2 = (1 - easeOut(seg(t, start[2], start[2] + dur[2]))) * h * 0.5;
        g.setColor(col[2]);
        g.fill(AffineTransform.getTranslateInstance(0, off2).createTransformedShape(ridges[2]));
        // the name, rising out of the sky
        double ta = easeOut(seg(t, 2.6, 3.6));
        if (ta > 0) {
            String s = "A C H I E V E M E N T   T R A C K E R";
            g.setFont(Look.f(Math.max(16, h / 36f), true));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(new Color(tx >> 16 & 255, tx >> 8 & 255, tx & 255, (int) Math.round(255 * ta)));
            g.drawString(s, (int) (cx - fm.stringWidth(s) / 2.0), (int) (0.09 * h + (1 - ta) * 18));
        }
    }


    // ---- title screen (the two Final Fantasy themes) -------------------------------------------------


    // A 5 x 7 pixel font drawn with squares, so the title screens read like an old console game whatever fonts the computer has.
    private static final java.util.Map<Character, String[]> PIX = new java.util.HashMap<>();
    static {
        for (String e : "A 01110,10001,10001,11111,10001,10001,10001|B 11110,10001,10001,11110,10001,10001,11110|C 01110,10001,10000,10000,10000,10001,01110|D 11110,10001,10001,10001,10001,10001,11110|E 11111,10000,10000,11110,10000,10000,11111|F 11111,10000,10000,11110,10000,10000,10000|G 01110,10001,10000,10111,10001,10001,01111|H 10001,10001,10001,11111,10001,10001,10001|I 01110,00100,00100,00100,00100,00100,01110|J 00111,00010,00010,00010,00010,10010,01100|K 10001,10010,10100,11000,10100,10010,10001|L 10000,10000,10000,10000,10000,10000,11111|M 10001,11011,10101,10101,10001,10001,10001|N 10001,11001,10101,10011,10001,10001,10001|O 01110,10001,10001,10001,10001,10001,01110|P 11110,10001,10001,11110,10000,10000,10000|Q 01110,10001,10001,10001,10101,10010,01101|R 11110,10001,10001,11110,10100,10010,10001|S 01111,10000,10000,01110,00001,00001,11110|T 11111,00100,00100,00100,00100,00100,00100|U 10001,10001,10001,10001,10001,10001,01110|V 10001,10001,10001,10001,10001,01010,00100|W 10001,10001,10001,10101,10101,11011,10001|X 10001,10001,01010,00100,01010,10001,10001|Y 10001,10001,01010,00100,00100,00100,00100|Z 11111,00001,00010,00100,01000,10000,11111|0 01110,10001,10011,10101,11001,10001,01110|1 00100,01100,00100,00100,00100,00100,01110|2 01110,10001,00001,00010,00100,01000,11111|3 11110,00001,00001,01110,00001,00001,11110|4 00010,00110,01010,10010,11111,00010,00010|5 11111,10000,11110,00001,00001,10001,01110|6 00110,01000,10000,11110,10001,10001,01110|7 11111,00001,00010,00100,01000,01000,01000|8 01110,10001,10001,01110,10001,10001,01110|9 01110,10001,10001,01111,00001,00010,01100|. 00000,00000,00000,00000,00000,01100,01100|/ 00001,00010,00010,00100,01000,01000,10000|: 00000,01100,01100,00000,01100,01100,00000|- 00000,00000,00000,11111,00000,00000,00000|% 11001,11010,00010,00100,01000,01011,10011|? 01110,10001,00001,00010,00100,00000,00100|! 00100,00100,00100,00100,00100,00000,00100".split("\\|")) PIX.put(e.charAt(0), e.substring(2).split(","));
    }

    private static double pixW(String s, double px, double gap) { return s.isEmpty() ? 0 : s.length() * (5 + gap) * px - gap * px; }

    /** Draws s with its top-left at (x, y); each pixel is px wide. Rows blend from top to bot. A glint (a white band centred on gx, gw wide) shows only on the letters. */
    private static void pix(Graphics2D g, String s, double x, double y, double px, double gap, Color top, Color bot, double gx, double gw) {
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        double cx = x;
        for (char ch : s.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            String[] rows = PIX.get(ch);
            if (rows != null) for (int r = 0; r < 7; r++) for (int c = 0; c < 5; c++) {
                if (rows[r].charAt(c) != '1') continue;
                double f = r / 6.0, px0 = cx + c * px;
                Color col = new Color((int) (top.getRed() + (bot.getRed() - top.getRed()) * f), (int) (top.getGreen() + (bot.getGreen() - top.getGreen()) * f), (int) (top.getBlue() + (bot.getBlue() - top.getBlue()) * f), top.getAlpha());
                if (gw > 0) { double k = 1 - Math.abs(px0 + px / 2 - gx) / gw; if (k > 0) col = new Color((int) (col.getRed() + (255 - col.getRed()) * k), (int) (col.getGreen() + (255 - col.getGreen()) * k), (int) (col.getBlue() + (255 - col.getBlue()) * k), col.getAlpha()); }
                g.setColor(col);
                g.fillRect((int) Math.round(px0), (int) Math.round(y + r * px), (int) Math.round(px0 + px) - (int) Math.round(px0), (int) Math.round(y + (r + 1) * px) - (int) Math.round(y + r * px));
            }
            cx += (5 + gap) * px;
        }
        if (aa != null) g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
    }

    private static void pix(Graphics2D g, String s, double x, double y, double px, Color c) { pix(g, s, x, y, px, 1, c, c, 0, 0); }
    private static final String[] GLOVE = {
        "...#####........",
        "..#WWWWW#.......",
        "..#WWWWW#######.",
        "..#WWWWWWWWWWWW#",
        "..#WWWWWWWWWWWW#",
        "..#WWWWW#######.",
        "..#WWWWSSSS#....",
        ".##WWWWWWWS#....",
        ".#WWWWWWWWS#....",
        ".#WSSSSSSSS#....",
        "..#########....."};

    /** A pixel pointing glove: its fingertip is at (x, y) and it is vertically centred on y; u is roughly its height. It nods gently. */
    private static void glove(Graphics2D g, double x, double y, double u) {
        double px = Math.max(2, Math.round(u / 10.0)), nod = Math.round(Math.sin(System.currentTimeMillis() / 140.0) * px - px);
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        int x0 = (int) Math.round(x - 16 * px + nod), y0 = (int) Math.round(y - 5 * px);
        for (int pass = 0; pass < 2; pass++)
            for (int r = 0; r < GLOVE.length; r++) for (int c = 0; c < 16; c++) {
                char ch = GLOVE[r].charAt(c);
                if (ch == '.') continue;
                int dx = pass == 0 ? (int) px : 0, dy = pass == 0 ? (int) px : 0;         // pass 0 is a drop shadow
                g.setColor(pass == 0 ? new Color(0, 0, 0, 110) : ch == '#' ? new Color(28, 36, 90) : ch == 'S' ? new Color(150, 165, 235) : Color.WHITE);
                g.fillRect(x0 + c * (int) px + dx, y0 + r * (int) px + dy, (int) px, (int) px);
            }
        if (aa != null) g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
    }

    private static void centred(Graphics2D g, String s, double cx, double y) {
        g.drawString(s, (float) (cx - g.getFontMetrics().stringWidth(s) / 2.0), (float) y);
    }

    private static void windowBox(Graphics2D g, double x, double y, double w, double h, double a) {
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, 14, 14);
        g.setPaint(new GradientPaint(0, (float) y, withA(mix(Look.card, 0xffffff, 0.18), a * 0.96), 0, (float) (y + h), withA(mix(Look.card, 0x000000, 0.45), a * 0.96)));
        g.fill(r);
        g.setStroke(new BasicStroke(3f)); g.setColor(withA(Look.c(Look.text), a)); g.draw(r);
        g.setStroke(new BasicStroke(1f)); g.setColor(withA(Look.c(Look.line), a * 0.8)); g.draw(new RoundRectangle2D.Double(x + 4, y + 4, w - 8, h - 8, 10, 10));
    }

    private static Color withA(Color c, double a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * clamp(a))); }

    /** Draws one frame of the title show: night sky, then the title rising into place. */
    private void drawTitle(Graphics2D g, int w, int h, double t) {
        double cx = w / 2.0, u = Math.min(w / 1280.0, h / 800.0);
        Color deep = mix(Look.bg, 0x000000, 0.55);
        g.setColor(Color.BLACK); g.fillRect(0, 0, w, h);
        // the night sky behind the title
        double skyA = easeOut(seg(t, 0, 1.4));
        g.setPaint(new GradientPaint(0, 0, withA(deep, skyA), 0, h, withA(mix(Look.bg, Look.card, 0.5), skyA)));
        g.fillRect(0, 0, w, h);
        Random rnd = new Random(7);
        for (int i = 0; i < 90; i++) {
            double sx = rnd.nextDouble() * w, sy = rnd.nextDouble() * h * 0.8, ph = rnd.nextDouble() * 6.28;
            double tw = 0.5 + 0.5 * Math.sin(t * (1.2 + rnd.nextDouble() * 2) + ph);
            g.setColor(new Color(255, 255, 255, (int) Math.round(255 * skyA * (0.25 + 0.6 * tw))));
            double r = (rnd.nextDouble() < 0.15 ? 2.4 : 1.4) * u;
            g.fill(new java.awt.geom.Ellipse2D.Double(sx, sy, r, r));
        }
        // the title
        double ta = easeOut(seg(t, 0.8, 2.2)) * (1 - easeOut(seg(t, 5.3, 6.0)));
        double menuA = easeOut(seg(t, 2.8, 3.5)) * (1 - easeOut(seg(t, 5.3, 5.9)));
        double ty = h * 0.30 - (1 - ta) * 20 * u;
        double px1 = Math.max(2, Math.round(4 * u)), px2 = Math.max(4, Math.round(14 * u));
        double w1 = pixW("ACHIEVEMENT", px1, 2), w2 = pixW("TRACKER", px2, 1);
        pix(g, "ACHIEVEMENT", cx - w1 / 2, ty, px1, 2, withA(Look.c(Look.acc), ta), withA(Look.c(Look.acc), ta), 0, 0);
        double ty2 = ty + 7 * px1 + 22 * u;
        pix(g, "TRACKER", cx - w2 / 2 + px2 / 3, ty2 + px2 / 3, px2, 1, withA(Color.BLACK, ta * 0.55), withA(Color.BLACK, ta * 0.55), 0, 0);
        double sw = seg(t, 2.0, 3.0);                                    // a glint that runs across the letters only
        double gxp = cx - w2 / 2 - 40 * u + sw * (w2 + 80 * u);
        pix(g, "TRACKER", cx - w2 / 2, ty2, px2, 1, withA(Color.WHITE, ta), withA(mix(Look.acc, 0xffffff, 0.25), ta), sw > 0 && sw < 1 ? gxp : 0, sw > 0 && sw < 1 ? 70 * u : 0);
        double titleOut = 1 - easeOut(seg(t, 5.3, 6.0));
        if (menuA <= 0 && t > 3 && titleOut <= 0) { /* title gone */ }
        // the menu: New Game, Load Game, Exit
        if (menuA > 0.01) {
            double bw = 380 * u, bh = 200 * u, bx = cx - bw / 2, by = h * 0.58;
            windowBox(g, bx, by, bw, bh, menuA);
            String[] items = {"New Game", "Load Game", "Exit"};
            double sel = easeInOut(seg(t, 3.9, 4.35));                 // the glove slides from New Game to Load Game
            for (int i = 0; i < 3; i++) {
                boolean hot = i == 1 && t > 4.3;
                double flash = hot ? 0.5 + 0.5 * Math.sin((t - 4.3) * 22) : 0;
                g.setColor(withA(i == 1 && t > 4.3 && t < 5.3 ? mix(0xffffff, Look.acc, 1 - flash).brighter() : Color.WHITE, menuA * (i == 1 ? 1 : 0.85)));
                pix(g, items[i], bx + 110 * u, by + (36 + i * 50) * u, Math.max(2, Math.round(3.2 * u)), g.getColor());
            }
            glove(g, bx + 98 * u, by + (47 + 50 * sel) * u, 45 * u);
        }
        // the save-file screen
        double sa = easeOut(seg(t, 5.7, 6.4)) * (1 - easeOut(seg(t, 9.0, 9.6)));
        if (sa > 0.01) {
            double bw = Math.min(w * 0.82, 900 * u), bh = 540 * u, bx = cx - bw / 2, by = h / 2 - bh / 2;
            windowBox(g, bx, by, bw, bh, sa);
            pix(g, "Load which save file?", bx + 34 * u, by + 20 * u, Math.max(2, Math.round(3.2 * u)), withA(Color.WHITE, sa));
            int games = 0, got = 0, tot = 0; double hrs = 0;
            if (st != null) { try { for (app.achievementtracker.core.Models.Game gm : st.games()) { if (gm.noStats) continue; games++; got += gm.collected; tot += gm.total; hrs += gm.hours; } } catch (Exception e) { /* empty slot */ } }
            double pickAt = 7.4;
            for (int i = 0; i < 3; i++) {
                double sy = by + (70 + i * 130) * u, sh = 116 * u;
                double hl = i == 0 ? 1 : 0;
                g.setColor(withA(mix(Look.card, 0x000000, 0.35), sa * 0.9)); g.fill(new RoundRectangle2D.Double(bx + 26 * u, sy, bw - 52 * u, sh, 10, 10));
                g.setStroke(new BasicStroke(i == 0 && t > pickAt ? 3f : 1.5f)); g.setColor(withA(i == 0 && t > pickAt ? Look.c(Look.acc) : Look.c(Look.line), sa)); g.draw(new RoundRectangle2D.Double(bx + 26 * u, sy, bw - 52 * u, sh, 10, 10));
                pix(g, "FILE " + (i + 1), bx + 130 * u, sy + 14 * u, Math.max(2, Math.round(3 * u)), withA(Color.WHITE, sa));
                if (i == 0 && games > 0) {
                    g.setColor(withA(Color.WHITE, sa));
                    pix(g, "Achievement Tracker", bx + 130 * u, sy + 50 * u, Math.max(2, Math.round(2.4 * u)), withA(Color.WHITE, sa));
                    String r = games + " games  " + got + "/" + tot + " achievements  " + Math.round(hrs) + " h";
                    pix(g, r, bx + 130 * u, sy + 78 * u, Math.max(2, Math.round(2.4 * u)), withA(Look.c(Look.muted), sa));
                } else {
                    pix(g, i == 0 ? "Your library" : "No data", bx + 130 * u, sy + 56 * u, Math.max(2, Math.round(2.4 * u)), withA(Look.c(Look.muted), sa * 0.8));
                }
                if (i == 0) glove(g, bx + 120 * u, sy + 58 * u, 45 * u);
            }
        }
        // loading, then each shade of blue
        double ld = seg(t, 7.6, 8.9);
        if (ld > 0 && sa > 0.01) {
            double bw = Math.min(w * 0.82, 900 * u) - 120 * u, bx = cx - bw / 2, by = h / 2 + 235 * u;
            pix(g, "Loading...", bx, by - 24 * u, Math.max(2, Math.round(2.4 * u)), withA(Color.WHITE, sa));
            g.setColor(withA(Color.BLACK, sa * 0.5)); g.fill(new Rectangle2D.Double(bx, by, bw, 8 * u));
            g.setColor(withA(Look.c(Look.acc), sa)); g.fill(new Rectangle2D.Double(bx, by, bw * easeInOut(ld), 8 * u));
        }
        // the whole screen floods through each of the theme's blues, darkest to lightest, then settles on its window blue
        int[] blues = {Look.bg, Look.side, Look.chip, Look.card, Look.line, (mix(Look.line, 0xffffff, 0.45).getRGB() & 0xffffff)};
        for (int i = 0; i < blues.length; i++) {
            double a = 9.0 + i * 0.32, f = easeInOut(seg(t, a, a + 0.9));
            if (f <= 0) continue;
            double edge = f * (w + 200 * u);
            g.setPaint(new GradientPaint(0, 0, Look.c(blues[i]), 0, h, mix(blues[i], 0x000000, 0.35)));
            Path2D wipe = new Path2D.Double(); wipe.moveTo(0, 0); wipe.lineTo(edge, 0); wipe.lineTo(edge - 200 * u, h); wipe.lineTo(0, h); wipe.closePath();
            g.fill(wipe);
        }
        double sett = easeInOut(seg(t, 11.0, 12.2));
        if (sett > 0) { g.setPaint(new GradientPaint(0, 0, withA(mix(Look.card, 0xffffff, 0.2), sett), 0, h, withA(mix(Look.bg, Look.card, 0.4), sett))); g.fillRect(0, 0, w, h); }
    }

    // ---- glitch (Cyberpunk) --------------------------------------------------------------------------

    /** Draws one frame of the glitch show: the picture is torn into coloured slices that change about 14 times a second. */
    private void drawGlitch(Graphics2D g, int w, int h, double t) {
        double u = Math.min(w / 1280.0, h / 800.0), cx = w / 2.0, cy = h / 2.0;
        Color acc = Look.c(Look.acc), cyan = new Color(0, 240, 255), pink = new Color(255, 42, 109);
        g.setColor(mix(Look.bg, 0x000000, 0.6)); g.fillRect(0, 0, w, h);
        long frame = (long) (t * 14);                                     // the glitch changes ~14 times a second
        Random rnd = new Random(frame * 7919L + 13);
        // a faint grid and drifting scan bars
        g.setColor(new Color(255, 255, 255, 10));
        for (int x = 0; x < w; x += (int) (60 * u)) g.fillRect(x, 0, 1, h);
        for (int y = 0; y < h; y += (int) (60 * u)) g.fillRect(0, y, w, 1);
        // 0 - 0.9: a bright line is drawn across the middle, then opens into the screen
        double line = easeOut(seg(t, 0.1, 0.7)), open = easeInOut(seg(t, 0.7, 1.2));
        if (open < 1) {
            double lh = Math.max(2 * u, open * 220 * u);
            g.setColor(withA(acc, 1 - open * 0.7)); g.fill(new Rectangle2D.Double(cx - line * w / 2, cy - lh / 2, line * w, lh));
        }
        // the title, with a colour-split and jumping slices
        double ta = seg(t, 0.9, 1.5) * (1 - easeOut(seg(t, 5.2, 5.6)));
        if (ta > 0) {
            double burst = (t < 2.2 || (frame % 23) < 2 || (t > 4.4 && t < 5.2)) ? 1 : 0.0;
            String a = "ACHIEVEMENT", b = "TRACKER";
            g.setFont(Look.f((float) (34 * u), true)); FontMetrics f1 = g.getFontMetrics();
            double aw = f1.stringWidth(a.replace("", " ")), ay = cy - 40 * u;
            g.setFont(Look.f((float) (120 * u), true)); FontMetrics f2 = g.getFontMetrics();
            double by = cy + 70 * u;
            double split = (4 + 10 * burst * rnd.nextDouble()) * u;
            Shape old = g.getClip();
            int slices = burst > 0 ? 9 : 0;
            for (int pass = 0; pass < 3; pass++) {
                Color c = pass == 0 ? withA(cyan, ta * 0.8) : pass == 1 ? withA(pink, ta * 0.8) : withA(Color.WHITE, ta);
                double dx = pass == 0 ? -split : pass == 1 ? split : 0;
                g.setColor(c);
                g.setFont(Look.f((float) (34 * u), true)); centred(g, a.replace("", " ").trim(), cx + dx, ay);
                g.setFont(Look.f((float) (120 * u), true)); centred(g, b, cx + dx, by);
            }
            for (int i = 0; i < slices; i++) {                            // jumping strips: the title redrawn shifted inside a thin band
                double sy = cy - 120 * u + rnd.nextDouble() * 240 * u, sh = (6 + rnd.nextDouble() * 26) * u, sd = (rnd.nextDouble() - 0.5) * 120 * u;
                g.setClip(new Rectangle2D.Double(0, sy, w, sh));
                g.setColor(withA(i % 2 == 0 ? acc : Color.WHITE, ta));
                g.setFont(Look.f((float) (120 * u), true)); centred(g, b, cx + sd, by);
            }
            g.setClip(old);
            // a yellow tag line
            g.setFont(Look.f((float) (18 * u), true));
            g.setColor(withA(acc, ta)); centred(g, "//  ACHIEVEMENT DATABASE  //  ONLINE", cx, by + 52 * u);
        }
        // a loading strip made of segments
        double ld = seg(t, 1.8, 4.6), la = seg(t, 1.6, 2.0) * (1 - easeOut(seg(t, 5.0, 5.4)));
        if (la > 0) {
            double bw = 560 * u, bx = cx - bw / 2, by = cy + 170 * u;
            int n = 28; double sw = bw / n;
            for (int i = 0; i < n; i++) {
                boolean on = i < ld * n;
                g.setColor(on ? withA(i == (int) (ld * n) - 1 ? Color.WHITE : acc, la) : withA(Color.WHITE, la * 0.12));
                g.fill(new Rectangle2D.Double(bx + i * sw, by, sw - 4 * u, 12 * u));
            }
            g.setFont(Look.f((float) (14 * u), false)); g.setColor(withA(Look.c(Look.muted), la));
            g.drawString("SYNCING  " + Math.round(ld * 100) + "%", (float) bx, (float) (by - 10 * u));
        }
        // slabs of neon sweep across and the picture breaks up into the app
        double sw2 = seg(t, 5.0, 5.9);
        if (sw2 > 0) {
            Random r2 = new Random(5);
            for (int i = 0; i < 16; i++) {
                double y = i * h / 16.0, d = r2.nextDouble() * 0.4, f = clamp((sw2 - d) / 0.6);
                if (f <= 0) continue;
                double wid = easeInOut(f) * w * 1.2;
                g.setColor(i % 3 == 0 ? cyan : i % 3 == 1 ? pink : acc);
                g.fill(new Rectangle2D.Double(f < 1 ? 0 : w, y, f < 1 ? wid : 0, h / 16.0 + 1));
            }
        }
        // scanlines over it all
        g.setColor(new Color(0, 0, 0, 40));
        for (int y = 0; y < h; y += 3) g.fillRect(0, y, w, 1);
    }

    // ---- cards --------------------------------------------------------------------------------------

    /** Lays the cards out as the word TRACKER in a block font, one card per block, and gives each a starting place for the deal. */
    private void buildCards(int w, int h) {
        cards.clear();
        Random r = new Random(99);
        suitFont = Look.safe(new Font(Font.SANS_SERIF, Font.BOLD, 20), "♠♥♦♣");
        suitsOk = suitFont.canDisplay('♠') && suitFont.canDisplay('♥');
        // the word TRACKER in a 3 x 5 block font: one card per block
        String[][] glyph = {
            {"###", ".#.", ".#.", ".#.", ".#."},   // T
            {"###", "#.#", "###", "##.", "#.#"},   // R
            {".#.", "#.#", "###", "#.#", "#.#"},   // A
            {"###", "#..", "#..", "#..", "###"},   // C
            {"#.#", "#.#", "##.", "#.#", "#.#"},   // K
            {"###", "#..", "##.", "#..", "###"},   // E
            {"###", "#.#", "###", "##.", "#.#"}};  // R
        double cell = w * 0.78 / 27.0;
        double cwStick = cell * 0.92, rowStep = cwStick * 1.4 * 1.05;
        double left = (w - 27 * cell) / 2.0, top = h * 0.46 - 2.5 * rowStep;
        List<double[]> pts = new ArrayList<>();
        for (int gi = 0; gi < glyph.length; gi++) for (int col = 0; col < 3; col++) for (int row = 0; row < 5; row++)
            if (glyph[gi][row].charAt(col) == '#') pts.add(new double[]{left + (gi * 4 + col + 0.5) * cell, top + (row + 0.5) * rowStep});
        stickScale = cwStick;
        double cw0 = Math.max(60, w / 15.0);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < CARDS; i++) order.add(i);
        java.util.Collections.shuffle(order, r);
        pts.sort((a, b) -> Double.compare(a[0], b[0]));
        for (int i = 0; i < CARDS; i++) {
            Card c = new Card();
            c.rank = i % 13; c.suit = (i / 13) % 4;
            c.launch = 1.0 + i * 0.02;
            c.sx = w * (0.1 + 0.8 * r.nextDouble());
            c.sy = h * (0.1 + 0.62 * r.nextDouble());
            c.sa = r.nextDouble() * Math.PI * 2;
            c.scatterScale = 0.9 + r.nextDouble() * 0.3;
            if (i < pts.size()) { c.used = true; c.tx = pts.get(i)[0]; c.ty = pts.get(i)[1]; c.ta = (r.nextDouble() - 0.5) * 0.12; }
            c.settle = 4.5 + (i < pts.size() ? i * 0.028 : r.nextDouble() * 0.5);
            cards.add(c);
        }
    }

    /** Draws one playing card turned by ang, squeezed sideways by flip (0 = face up, 1 = turned over) so it looks like it is flipping. */
    private void drawCard(Graphics2D g, double cx, double cy, double ang, double cw, double flip, Card c, boolean backOnly) {
        double ch = cw * 1.4;
        double sx = Math.abs(Math.cos(Math.PI * flip));
        boolean back = backOnly || flip >= 0.5;
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.rotate(ang);
        g.scale(Math.max(0.04, sx), 1);
        RoundRectangle2D rr = new RoundRectangle2D.Double(-cw / 2, -ch / 2, cw, ch, cw * 0.14, cw * 0.14);
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new RoundRectangle2D.Double(-cw / 2 + cw * 0.05, -ch / 2 + cw * 0.07, cw, ch, cw * 0.14, cw * 0.14));
        if (back) {
            g.setColor(mix(Look.card, 0x000000, 0.15));
            g.fill(rr);
            Shape oc = g.getClip();
            RoundRectangle2D in = new RoundRectangle2D.Double(-cw / 2 + cw * 0.08, -ch / 2 + cw * 0.08, cw * 0.84, ch - cw * 0.16, cw * 0.1, cw * 0.1);
            g.setColor(Look.c(Look.acc));
            g.fill(in);
            g.clip(in);
            g.setColor(mix(Look.acc, 0xffffff, 0.35));
            g.setStroke(new BasicStroke((float) Math.max(1, cw * 0.04)));
            for (double d = -ch; d < ch; d += cw * 0.3) { g.draw(new java.awt.geom.Line2D.Double(-cw, d, cw, d + cw * 2)); g.draw(new java.awt.geom.Line2D.Double(-cw, d + cw * 2, cw, d)); }
            g.setClip(oc);
            g.setColor(mix(Look.acc, 0xffffff, 0.6));
            g.setStroke(new BasicStroke((float) Math.max(1, cw * 0.035)));
            g.draw(in);
        } else {
            g.setColor(new Color(250, 248, 240));
            g.fill(rr);
            g.setColor(new Color(60, 60, 60));
            g.setStroke(new BasicStroke((float) Math.max(1, cw * 0.03)));
            g.draw(rr);
            boolean red = c.suit == 1 || c.suit == 2;
            g.setColor(red ? new Color(205, 40, 50) : new Color(30, 30, 40));
            String rank = new String[]{"A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"}[c.rank];
            String suit = suitsOk ? new String[]{"♠", "♥", "♦", "♣"}[c.suit] : new String[]{"S", "H", "D", "C"}[c.suit];
            g.setFont(suitFont.deriveFont(Font.BOLD, (float) (cw * 0.34)));
            g.drawString(rank, (float) (-cw / 2 + cw * 0.1), (float) (-ch / 2 + cw * 0.38));
            g.setFont(suitFont.deriveFont(Font.BOLD, (float) (cw * 0.62)));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(suit, (float) (-fm.stringWidth(suit) / 2.0), (float) (fm.getAscent() * 0.35));
        }
        g.setTransform(old);
    }

    /** Draws one frame of the card show: the deck, the cards flying in and flipping, then the word. */
    private void drawCards(Graphics2D g, int w, int h, double t) {
        if (cards.isEmpty() || lastW != w || lastH != h) { buildCards(w, h); lastW = w; lastH = h; }
        int bg = Look.bg;
        g.setPaint(new RadialGradientPaint(w / 2f, h / 2f, (float) Math.hypot(w, h) / 2f, new float[]{0f, 1f}, new Color[]{mix(bg, 0xffffff, 0.06), mix(bg, 0x000000, 0.55)}));
        g.fillRect(0, 0, w, h);
        double cw0 = Math.max(60, w / 15.0);
        double deckX = w / 2.0, deckRest = h * 0.80;
        double rise = easeOut(seg(t, 0.1, 1.0));
        double sink = easeInOut(seg(t, 3.5, 4.2));
        double deckY = deckRest + (1 - rise) * h * 0.5 + sink * h * 0.45;
        // cards on the table (thrown, then sticking to the word)
        for (Card c : cards) {
            if (t < c.launch) continue;
            double fly = easeOut(seg(t, c.launch, c.launch + 0.85));
            double u = seg(t, c.launch, c.launch + 0.85);
            double cx = deckX + (c.sx - deckX) * fly, cy = deckY - cw0 * 0.3 + (c.sy - (deckY - cw0 * 0.3)) * fly - Math.sin(Math.PI * u) * h * 0.22;
            double ang = c.sa * fly + (1 - fly) * 6.5;
            double size = cw0 * (0.6 + 0.4 * fly) * c.scatterScale;
            double flip = 0;
            if (t >= c.settle && c.used) {
                double s = easeInOut(seg(t, c.settle, c.settle + 0.9));
                cx = c.sx + (c.tx - c.sx) * s; cy = c.sy + (c.ty - c.sy) * s;
                ang = c.sa * (1 - s) + c.ta * s;
                size = cw0 * c.scatterScale + (stickScale * 0.92 - cw0 * c.scatterScale) * s;
                flip = s;
            } else if (t >= c.settle) {                                       // spare cards slip away
                double s = seg(t, c.settle, c.settle + 0.8);
                cy = c.sy + s * h * 0.3;
                g.setComposite(AlphaComposite.SrcOver.derive((float) (1 - s)));
                drawCard(g, c.sx, cy, c.sa, cw0 * c.scatterScale, 0, c, false);
                g.setComposite(AlphaComposite.SrcOver);
                continue;
            }
            drawCard(g, cx, cy, ang, size, flip, c, false);
        }
        // the deck
        if (deckY < h + cw0) {
            int layers = (int) Math.round(12 * (1 - seg(t, 1.0, 3.1) * 0.92));
            for (int i = 0; i < Math.max(1, layers); i++) drawCard(g, deckX, deckY - i * 2.2, 0, cw0, 0, cards.get(0), true);
        }
        // title under the word when it is done
        double ta = easeOut(seg(t, 7.2, 8.0));
        if (ta > 0) {
            String s = "A C H I E V E M E N T";
            g.setFont(Look.f(Math.max(16, h / 30f), true));
            FontMetrics fm = g.getFontMetrics();
            Color tc = Look.c(Look.text);
            g.setColor(new Color(tc.getRed(), tc.getGreen(), tc.getBlue(), (int) Math.round(255 * ta)));
            g.drawString(s, (w - fm.stringWidth(s)) / 2, (int) (h * 0.2));
        }
    }
}
