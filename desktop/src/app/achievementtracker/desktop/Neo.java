package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Hidden screen: the window fades to black and green characters fall down it. Any key or click leaves. */
final class Neo extends JComponent {
    private static volatile boolean active;
    static boolean active() { return active; }

    private static final int CELL = 16;
    private final JFrame frame;
    private final Random rnd = new Random();
    private BufferedImage buf;
    private int cols, rows;
    private double[] head, speed;
    private int[] wait;
    private Font font;
    private String chars;
    private float fade;
    private boolean closing;
    private javax.swing.Timer timer;
    private final long born = System.currentTimeMillis();

    static void open(JFrame frame) {
        if (active) return;
        JLayeredPane lp = frame.getLayeredPane();
        Neo n = new Neo(frame);
        n.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        lp.add(n, JLayeredPane.MODAL_LAYER);
        Fx.hold(frame, true);
        active = true;
        n.start();
    }

    private Neo(JFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setFocusable(true);
        String kana = "", latin = "0123456789ABCDEFGHJKLMNPRSTUVWXYZ:.=*+-<>|";
        for (char c = 0xFF66; c <= 0xFF9D; c++) kana += c;
        Font f = Look.safe(new Font(Font.MONOSPACED, Font.BOLD, CELL - 2), kana);
        chars = f.canDisplay(0xFF71) ? kana + latin : latin;
        font = f;
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { closing = true; e.consume(); }
        });
        addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mousePressed(java.awt.event.MouseEvent e) { closing = true; } });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() { });
        addMouseWheelListener(e -> { });
    }

    private void resizeBuffers() {
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        cols = w / CELL + 1; rows = h / CELL + 1;
        buf = new BufferedImage(cols * CELL, rows * CELL, BufferedImage.TYPE_INT_ARGB);
        head = new double[cols]; speed = new double[cols]; wait = new int[cols];
        for (int c = 0; c < cols; c++) respawn(c, true);
    }

    private void respawn(int c, boolean first) {
        head[c] = -1;
        speed[c] = 0.18 + rnd.nextDouble() * 0.55;
        wait[c] = first ? rnd.nextInt(160) : rnd.nextInt(70);
    }

    private void start() {
        timer = new javax.swing.Timer(33, e -> tick());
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
        if (closing) { fade -= 0.06f; if (fade <= 0) { remove(); return; } repaint(); return; }
        if (fade < 1f) fade = Math.min(1f, fade + 0.03f);
        if (!hasFocus() && isShowing()) requestFocusInWindow();
        if (buf == null || (getWidth() / CELL + 1) != cols || (getHeight() / CELL + 1) != rows) resizeBuffers();
        Graphics2D g = buf.createGraphics();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.DST_OUT, 0.07f));
        g.fillRect(0, 0, buf.getWidth(), buf.getHeight());
        g.setComposite(AlphaComposite.SrcOver);
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        for (int c = 0; c < cols; c++) {
            if (wait[c] > 0) { wait[c]--; continue; }
            int before = (int) Math.floor(head[c]);
            head[c] += speed[c];
            int now = (int) Math.floor(head[c]);
            if (now == before) continue;
            if (now >= rows + 1) { respawn(c, false); continue; }
            if (before >= 0 && before < rows) {                              // the old head turns plain green
                g.setComposite(AlphaComposite.Clear);
                g.fillRect(c * CELL, before * CELL, CELL, CELL);
                g.setComposite(AlphaComposite.SrcOver);
                g.setColor(new Color(0, 200 + rnd.nextInt(40), 70));
                String s = String.valueOf(chars.charAt(rnd.nextInt(chars.length())));
                g.drawString(s, c * CELL + (CELL - fm.stringWidth(s)) / 2, before * CELL + fm.getAscent());
            }
            if (now >= 0 && now < rows) {                                    // the new head is nearly white
                g.setColor(new Color(215, 255, 225));
                String s = String.valueOf(chars.charAt(rnd.nextInt(chars.length())));
                g.drawString(s, c * CELL + (CELL - fm.stringWidth(s)) / 2, now * CELL + fm.getAscent());
            }
        }
        g.dispose();
        repaint();
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        float a = Math.max(0f, Math.min(1f, fade));
        g.setColor(new Color(0, 6, 2, Math.round(250 * a)));
        g.fillRect(0, 0, getWidth(), getHeight());
        if (buf != null) {
            g.setComposite(AlphaComposite.SrcOver.derive(a));
            g.drawImage(buf, 0, 0, null);
        }
        if (System.currentTimeMillis() - born < 5000) {
            g.setComposite(AlphaComposite.SrcOver.derive(a * 0.6f));
            g.setFont(Look.f(12, false));
            g.setColor(new Color(120, 255, 160));
            g.drawString("any key to leave", 14, getHeight() - 12);
        }
        g.dispose();
    }
}
