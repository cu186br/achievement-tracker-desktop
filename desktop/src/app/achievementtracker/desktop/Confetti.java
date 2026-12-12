package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.util.Random;

/** A short burst of confetti over the whole window. Clicks go straight through it. */
final class Confetti extends JComponent {
    private static final class P { double x, y, vx, vy, rot, vr; int w, h; Color c; }
    private final P[] ps = new P[150];
    private javax.swing.Timer timer;
    private long t0;

    @Override public boolean contains(int x, int y) { return false; }

    static void burst(JFrame frame) {
        if (frame == null || !Look.motionOn("confetti")) return;
        Confetti c;
        if (frame.getGlassPane() instanceof Confetti) c = (Confetti) frame.getGlassPane();
        else { c = new Confetti(); c.setOpaque(false); frame.setGlassPane(c); }
        c.start();
    }

    private void start() {
        Random r = new Random();
        int w = Math.max(400, getParent() == null ? 1000 : getWidth());
        Color[] cols = {new Color(0xff5a5f), new Color(0xffd54a), new Color(0x4cd7a7), new Color(0x4aa8ff), new Color(0xc77dff), Color.WHITE};
        for (int i = 0; i < ps.length; i++) {
            P p = new P();
            p.x = w * (0.2 + 0.6 * r.nextDouble());
            p.y = -10 - r.nextInt(120);
            p.vx = (r.nextDouble() - 0.5) * 7;
            p.vy = 2 + r.nextDouble() * 5;
            p.rot = r.nextDouble() * 6.28;
            p.vr = (r.nextDouble() - 0.5) * 0.4;
            p.w = 6 + r.nextInt(7);
            p.h = 4 + r.nextInt(6);
            p.c = cols[r.nextInt(cols.length)];
            ps[i] = p;
        }
        t0 = System.currentTimeMillis();
        setVisible(true);
        if (timer != null) timer.stop();
        timer = new javax.swing.Timer(16, e -> {
            for (P p : ps) { p.x += p.vx; p.y += p.vy; p.vy += 0.12; p.vx *= 0.995; p.rot += p.vr; }
            repaint();
            if (System.currentTimeMillis() - t0 > 3200) { timer.stop(); setVisible(false); }
        });
        timer.start();
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float fade = (float) Math.max(0, Math.min(1, (3200 - (System.currentTimeMillis() - t0)) / 700.0));
        for (P p : ps) {
            if (p.y > getHeight() + 20) continue;
            Graphics2D q = (Graphics2D) g.create();
            q.translate(p.x, p.y);
            q.rotate(p.rot);
            q.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, fade));
            q.setColor(p.c);
            q.fillRect(-p.w / 2, -p.h / 2, p.w, p.h);
            q.dispose();
        }
        g.dispose();
    }
}
