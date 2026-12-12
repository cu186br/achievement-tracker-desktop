package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Random;

/** A small original probe that bounces around the window. Grab it and fling it; double-click to send it away. */
final class Buddy extends JComponent {
    private static final int R = 30;
    private double x, y, vx, vy, spin, angle, squash;
    private boolean drag;
    private double lastMx, lastMy;
    private long lastMt;
    private double grabDx, grabDy;
    private final javax.swing.Timer timer;
    private int blink;
    private final Store store;
    private long nextChat;

    static void toggle(JFrame frame, Store store) {
        JLayeredPane lp = frame.getLayeredPane();
        for (Component c : lp.getComponentsInLayer(JLayeredPane.DRAG_LAYER)) if (c instanceof Buddy) { ((Buddy) c).dismiss(); return; }
        Buddy b = new Buddy(lp, store);
        lp.add(b, JLayeredPane.DRAG_LAYER);
        b.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        lp.repaint();
    }

    /** Creates the bouncing mascot at a random place and direction. */
    private Buddy(JLayeredPane lp, Store store) {
        this.store = store;
        Random r = new Random();
        x = R + r.nextInt(Math.max(1, lp.getWidth() - 2 * R));
        y = R + 20;
        double a = Math.toRadians(25 + r.nextInt(40));
        vx = Math.cos(a) * 3.2 * (r.nextBoolean() ? 1 : -1);
        vy = Math.sin(a) * 3.2;
        spin = 0.02;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter m = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (e.getClickCount() >= 2) { dismiss(); return; }
                drag = true;
                if (!Voice.speaking()) Voice.space(store);
                grabDx = x - e.getX(); grabDy = y - e.getY();
                lastMx = e.getX(); lastMy = e.getY(); lastMt = System.nanoTime();
                vx = vy = 0;
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (!drag) return;
                long now = System.nanoTime();
                double dt = Math.max(1, (now - lastMt) / 16_000_000.0);          // in frames
                vx = 0.6 * vx + 0.4 * (e.getX() - lastMx) / dt;
                vy = 0.6 * vy + 0.4 * (e.getY() - lastMy) / dt;
                lastMx = e.getX(); lastMy = e.getY(); lastMt = now;
                x = e.getX() + grabDx; y = e.getY() + grabDy;
                clamp();
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (!drag) return;
                drag = false;
                if (System.nanoTime() - lastMt > 120_000_000L) { vx = vy = 0; }      // held still before letting go: just drop it
                double sp = Math.hypot(vx, vy);
                if (sp > 22) { vx *= 22 / sp; vy *= 22 / sp; }
                spin = vx * 0.01;
                if (sp > 11 && !Voice.speaking()) Voice.weee(store);
            }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
        nextChat = System.currentTimeMillis() + 1200;
        timer = new javax.swing.Timer(16, e -> tick());
        timer.start();
    }

    @Override public boolean contains(int px, int py) { return Math.hypot(px - x, py - y) <= R + 14; }

    private void clamp() {
        double w = getWidth(), h = getHeight();
        x = Math.max(R, Math.min(w - R, x));
        y = Math.max(R, Math.min(h - R, y));
    }

    private void dismiss() { timer.stop(); Container p = getParent(); if (p != null) { p.remove(this); p.repaint(); } }

    /** Moves the mascot one step, bounces it off the window edges and repaints; stops itself when the window is gone. */
    private void tick() {
        Container p = getParent();
        if (p == null) { timer.stop(); return; }
        if (getWidth() != p.getWidth() || getHeight() != p.getHeight()) setBounds(0, 0, p.getWidth(), p.getHeight());
        double w = getWidth(), h = getHeight();
        if (!drag) {
            x += vx; y += vy;
            angle += spin;
            double base = 3.2, sp = Math.hypot(vx, vy);
            if (sp > base) { double k = 1 - 0.01 * (1 - base / sp); vx *= k; vy *= k; sp = Math.hypot(vx, vy); }     // a fling slows back to cruising speed
            if (sp < base) { if (sp < 0.01) { vx = base * 0.7; vy = base * 0.7; } else { vx *= base / sp; vy *= base / sp; } }
            spin *= 0.995;
            if (x < R) { x = R; vx = Math.abs(vx); squash = 0.35; spin = -spin + 0.01; }
            if (x > w - R) { x = w - R; vx = -Math.abs(vx); squash = 0.35; spin = -spin - 0.01; }
            if (y < R) { y = R; vy = Math.abs(vy); squash = 0.35; }
            if (y > h - R) { y = h - R; vy = -Math.abs(vy); squash = 0.35; }
        }
        if (!drag && System.currentTimeMillis() > nextChat && !Voice.speaking()) {          // it talks now and then, at random
            nextChat = System.currentTimeMillis() + 2500 + (long) (Math.random() * 7000);
            if (Math.random() < 0.7) Voice.space(store); else Voice.weee(store);
        }
        squash *= 0.88;
        blink = (blink + 1) % 150;
        repaint();
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        g.translate(x, y);
        g.rotate(angle * 0.4);
        g.scale(1 + squash * 0.25, 1 - squash * 0.25);
        // solar panels
        g.setColor(new Color(0x2f6fd6));
        for (int s = -1; s <= 1; s += 2) {
            g.fill(new RoundRectangle2D.Double(s > 0 ? R - 4 : -R - 24, -9, 28, 18, 4, 4));
            g.setColor(new Color(255, 255, 255, 90));
            g.setStroke(new BasicStroke(1f));
            for (int i = 1; i < 3; i++) g.drawLine((s > 0 ? R - 4 : -R - 24) + i * 9, -9, (s > 0 ? R - 4 : -R - 24) + i * 9, 9);
            g.setColor(new Color(0x2f6fd6));
        }
        // body
        g.setPaint(new GradientPaint(-R, -R, new Color(0xf4f1ea), R, R, new Color(0x9aa3b2)));
        g.fill(new Ellipse2D.Double(-R + 6, -R + 6, 2 * R - 12, 2 * R - 12));
        g.setColor(new Color(0x56607a));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(-R + 6, -R + 6, 2 * R - 12, 2 * R - 12));
        // antenna
        g.drawLine(0, -R + 6, 0, -R - 8);
        g.setColor(blink < 20 ? new Color(0xff5a5f) : new Color(0x7a2f33));
        g.fill(new Ellipse2D.Double(-3, -R - 12, 7, 7));
        // visor and smile
        g.setColor(new Color(0x1b2233));
        g.fill(new RoundRectangle2D.Double(-14, -8, 28, 14, 10, 10));
        g.setColor(new Color(0x6ee7ff));
        boolean shut = blink > 140;
        g.fill(new Ellipse2D.Double(-9, shut ? -1 : -4, 6, shut ? 2 : 7));
        g.fill(new Ellipse2D.Double(3, shut ? -1 : -4, 6, shut ? 2 : 7));
        g.setColor(new Color(0x1b2233));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawArc(-6, 6, 12, 8, 200, 140);
        g.dispose();
    }
}
