package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Two hidden screens. Brightest Day: the window goes dark, your pointer becomes a green lantern power battery and a pool of green-white light
 * follows it. Blackest Night is the inverse: the window turns to its negative and the black battery eats the light around it, leaving a pool of void.
 * Any key or click leaves.
 */
final class Lantern extends JComponent {
    private static volatile boolean active;
    static boolean active() { return active; }

    private final JFrame frame;
    private final boolean black;
    private BufferedImage negative;
    private double x, y, tx, ty;
    private float fade, pulse;
    private boolean closing;
    private javax.swing.Timer timer;
    private final long born = System.currentTimeMillis();

    /** Opens Brightest Day (black = false) or Blackest Night (black = true). */
    static void open(JFrame frame, boolean black) {
        if (active) return;
        JLayeredPane lp = frame.getLayeredPane();
        Lantern n = new Lantern(frame, black);
        n.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        if (black) n.negative = negativeOf(lp);                         // taken before the overlay exists
        lp.add(n, JLayeredPane.MODAL_LAYER);
        Fx.hold(frame, true);
        active = true;
        n.start();
    }

    /** What the window looks like as a photographic negative. */
    private static BufferedImage negativeOf(JComponent c) {
        try {
            BufferedImage img = new BufferedImage(Math.max(1, c.getWidth()), Math.max(1, c.getHeight()), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            c.paint(g);
            g.dispose();
            int[] px = ((java.awt.image.DataBufferInt) img.getRaster().getDataBuffer()).getData();
            for (int i = 0; i < px.length; i++) px[i] = px[i] ^ 0xFFFFFF;
            return img;
        } catch (Exception | Error e) {
            return null;
        }
    }

    private Lantern(JFrame frame, boolean black) {
        this.frame = frame;
        this.black = black;
        setOpaque(false);
        setFocusable(true);
        setCursor(Toolkit.getDefaultToolkit().createCustomCursor(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), new Point(0, 0), "none"));
        Point p = null;
        try { p = MouseInfo.getPointerInfo().getLocation(); SwingUtilities.convertPointFromScreen(p, frame.getLayeredPane()); } catch (Exception e) { p = null; }
        tx = x = p == null ? 400 : p.x;
        ty = y = p == null ? 300 : p.y;
        addKeyListener(new KeyAdapter() { @Override public void keyPressed(KeyEvent e) { closing = true; e.consume(); } });
        addMouseListener(new MouseAdapter() { @Override public void mousePressed(MouseEvent e) { closing = true; } });
        addMouseMotionListener(new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { tx = e.getX(); ty = e.getY(); }
            @Override public void mouseDragged(MouseEvent e) { tx = e.getX(); ty = e.getY(); }
        });
        addMouseWheelListener(e -> { });
    }

    private void start() {
        timer = new javax.swing.Timer(16, e -> tick());
        timer.start();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
    }

    private void remove() {
        timer.stop();
        active = false;
        Fx.hold(frame, false);
        Container p = getParent();
        if (p != null) { p.remove(this); p.repaint(); }
        frame.getRootPane().requestFocusInWindow();
    }

    private void tick() {
        if (closing) { fade -= 0.07f; if (fade <= 0) { remove(); return; } repaint(); return; }
        if (fade < 1f) fade = Math.min(1f, fade + 0.04f);
        if (!hasFocus() && isShowing()) requestFocusInWindow();
        x += (tx - x) * 0.45;
        y += (ty - y) * 0.45;
        pulse += 0.06f;
        repaint();
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        float a = Math.max(0f, Math.min(1f, fade));
        int w = getWidth(), h = getHeight();
        float s = (float) Look.scale;
        float breath = 1f + 0.035f * (float) Math.sin(pulse);
        float R = 175f * s * breath;
        int cx = (int) Math.round(x), cy = (int) Math.round(y);
        if (black) {
            if (negative != null) {
                g.setComposite(AlphaComposite.SrcOver.derive(a * 0.92f));
                g.drawImage(negative, 0, 0, w, h, null);
                g.setComposite(AlphaComposite.SrcOver.derive(a * 0.10f));
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, w, h);
            } else {
                g.setColor(new Color(235, 238, 240, Math.round(238 * a)));
                g.fillRect(0, 0, w, h);
            }
            g.setComposite(AlphaComposite.SrcOver.derive(a));
            g.setPaint(new RadialGradientPaint(cx, cy, R, new float[]{0f, 0.45f, 0.8f, 1f},
                new Color[]{new Color(0, 0, 0, 252), new Color(0, 0, 0, 238), new Color(0, 0, 0, 90), new Color(0, 0, 0, 0)}));
            g.fillOval(Math.round(cx - R), Math.round(cy - R), Math.round(2 * R), Math.round(2 * R));
            g.setPaint(new RadialGradientPaint(cx, cy, R * 1.12f, new float[]{0.86f, 0.94f, 1f},
                new Color[]{new Color(255, 255, 255, 0), new Color(255, 255, 255, 38), new Color(255, 255, 255, 0)}));
            g.fillOval(Math.round(cx - R * 1.12f), Math.round(cy - R * 1.12f), Math.round(2.24f * R), Math.round(2.24f * R));
        } else {
            int dark = Math.round(246 * a);
            Color night = new Color(0, 4, 1, dark);
            g.setColor(night);
            int l = Math.round(cx - R), t = Math.round(cy - R), d = Math.round(2 * R);
            g.fillRect(0, 0, w, Math.max(0, t));                                  // everything outside the pool is dark
            g.fillRect(0, Math.max(0, t), Math.max(0, l), Math.min(d, h));
            g.fillRect(l + d, Math.max(0, t), Math.max(0, w - l - d), Math.min(d, h));
            g.fillRect(0, t + d, w, Math.max(0, h - t - d));
            g.setPaint(new RadialGradientPaint(cx, cy, R, new float[]{0f, 0.5f, 0.8f, 1f},
                new Color[]{new Color(0, 4, 1, 0), new Color(0, 4, 1, Math.round(30 * a)), new Color(0, 4, 1, Math.round(150 * a)), night}));
            g.fillRect(l, t, d, d);
            g.setComposite(AlphaComposite.SrcOver.derive(a));
            g.setPaint(new RadialGradientPaint(cx, cy, R * 0.9f, new float[]{0f, 0.35f, 1f},
                new Color[]{new Color(120, 255, 150, 70), new Color(60, 220, 100, 26), new Color(40, 200, 90, 0)}));
            g.fillOval(Math.round(cx - R * 0.9f), Math.round(cy - R * 0.9f), Math.round(1.8f * R), Math.round(1.8f * R));
        }
        g.setComposite(AlphaComposite.SrcOver.derive(a));
        battery(g, cx, cy, s);
        if (System.currentTimeMillis() - born < 5000) {
            g.setComposite(AlphaComposite.SrcOver.derive(a * 0.7f));
            g.setFont(Look.f(12, false));
            g.setColor(black ? new Color(40, 40, 44) : new Color(140, 255, 170));
            g.drawString("any key or click to leave", 14, h - 12);
        }
        g.dispose();
    }

    /** The lantern power battery, centred on the pointer. */
    private void battery(Graphics2D g0, int cx, int cy, float s) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(cx, cy);
        g.scale(s, s);
        Color hi = black ? new Color(96, 96, 108) : new Color(120, 245, 140), lo = black ? new Color(26, 26, 32) : new Color(14, 120, 48);
        Color edge = black ? new Color(215, 215, 225) : new Color(0, 52, 18);
        Color lens = black ? new Color(235, 235, 240) : new Color(225, 255, 232);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        RoundRectangle2D handle = new RoundRectangle2D.Float(-5, -27, 10, 7, 4, 4);          // the top loop
        g.setColor(edge); g.draw(handle);
        Path2D body = new Path2D.Float();
        body.moveTo(-11, -20); body.lineTo(11, -20); body.lineTo(15, 8); body.lineTo(9, 19); body.lineTo(-9, 19); body.lineTo(-15, 8); body.closePath();
        g.setPaint(new GradientPaint(-15, -20, hi, 15, 19, lo));
        g.fill(body);
        g.setColor(edge); g.draw(body);
        g.setColor(black ? new Color(40, 40, 46) : new Color(8, 80, 30));                        // the base
        g.fill(new RoundRectangle2D.Float(-8, 19, 16, 4, 2, 2));
        g.setColor(edge); g.draw(new RoundRectangle2D.Float(-8, 19, 16, 4, 2, 2));
        g.setColor(lens);                                                                         // the lens with the emblem: a ring, a bar and two side blocks
        g.fillOval(-8, -8, 16, 16);
        g.setColor(edge);
        g.drawOval(-8, -8, 16, 16);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setColor(black ? new Color(20, 20, 24) : new Color(10, 110, 40));
        g.drawLine(0, -5, 0, 5);
        g.fillRect(-6, -2, 4, 4);
        g.fillRect(2, -2, 4, 4);
        g.dispose();
    }
}
