package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;

/** Developer tool: a small readout of how long the screen thread takes between ticks. Clicks pass straight through. */
final class LagMeter extends JComponent {
    private long last = System.nanoTime();
    private double avg = 16, max = 16;
    private long windowStart = System.nanoTime();
    private double shownAvg = 16, shownMax = 16;
    private int ticks;
    private double sum, worst;
    private final javax.swing.Timer timer;

    static void toggle(JFrame frame) {
        JLayeredPane lp = frame.getLayeredPane();
        for (Component c : lp.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) if (c instanceof LagMeter) { ((LagMeter) c).timer.stop(); lp.remove(c); lp.repaint(); return; }
        LagMeter m = new LagMeter(lp);
        lp.add(m, JLayeredPane.POPUP_LAYER);
    }

    private LagMeter(JLayeredPane lp) {
        setOpaque(false);
        setBounds(lp.getWidth() - 190, 8, 180, 40);
        timer = new javax.swing.Timer(16, e -> {
            long now = System.nanoTime();
            double ms = (now - last) / 1e6;
            last = now;
            sum += ms; ticks++; worst = Math.max(worst, ms);
            if (now - windowStart > 500_000_000L) { shownAvg = sum / ticks; shownMax = worst; sum = 0; ticks = 0; worst = 0; windowStart = now; }
            Container p = getParent();
            if (p != null && getX() != p.getWidth() - 190) setLocation(p.getWidth() - 190, 8);
            repaint();
        });
        timer.start();
    }

    @Override public boolean contains(int x, int y) { return false; }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
        g.setFont(Look.f(12, false));
        g.setColor(shownMax > 50 ? new Color(0xff5a5f) : shownMax > 25 ? new Color(0xffd54a) : new Color(0x4cd7a7));
        g.drawString(String.format("tick avg %.1f ms", shownAvg), 10, 16);
        g.drawString(String.format("worst %.0f ms   (%.0f fps)", shownMax, 1000 / Math.max(1, shownAvg)), 10, 32);
        g.dispose();
    }
}
