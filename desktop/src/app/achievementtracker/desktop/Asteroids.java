package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Hidden game: a spaceship flies over a picture of the page you are on and shoots it to bits, menus, letters and all.
 * Nothing real is touched: the page underneath is only covered. Destroy everything to complete the game. Esc leaves.
 */
final class Asteroids extends JComponent {
    private static volatile boolean active;
    static boolean active() { return active; }

    private static final int TILE = 8, BLAST = 11;
    private static final class Shot { double x, y, vx, vy; int life = 80; }
    private static final class Spark { double x, y, vx, vy; int life; Color c; }

    private final JFrame frame;
    private final Store store;
    private final BufferedImage canvas;
    private final int cols, rows;
    private final boolean[] alive;
    private int aliveCount, totalCount;
    private final int bgRgb;
    private final Random rnd = new Random();
    private final List<Shot> shots = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private final boolean[] keys = new boolean[1024];
    private double sx, sy, svx, svy, ang = -Math.PI / 2;
    private long lastShot, lastPing, startedAt, doneAt;
    private boolean closing;
    private javax.swing.Timer timer;

    private static Asteroids current;

    static void open(JFrame frame, Store store) {
        if (active && current != null && current.getParent() != null && current.timer != null && current.timer.isRunning()) return;     // one already running; a left-over flag from a rebuilt window must not block a new game
        JRootPane rp = frame.getRootPane();
        int w = rp.getWidth(), h = rp.getHeight();
        if (w < 200 || h < 200) return;
        BufferedImage snap = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = snap.createGraphics();
        rp.paint(g);
        g.dispose();
        JLayeredPane lp = frame.getLayeredPane();
        Asteroids a = new Asteroids(frame, store, snap);
        a.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        lp.add(a, JLayeredPane.MODAL_LAYER);
        Fx.hold(frame, true);
        active = true;
        current = a;
        a.start();
    }

    private Asteroids(JFrame frame, Store store, BufferedImage snap) {
        this.frame = frame;
        this.store = store;
        this.canvas = snap;
        int w = snap.getWidth(), h = snap.getHeight();
        cols = (w + TILE - 1) / TILE;
        rows = (h + TILE - 1) / TILE;
        alive = new boolean[cols * rows];
        bgRgb = dominant(snap);
        for (int ty = 0; ty < rows; ty++) for (int tx = 0; tx < cols; tx++) {
            if (!empty(tx, ty)) { alive[ty * cols + tx] = true; aliveCount++; }
        }
        totalCount = Math.max(1, aliveCount);
        sx = w / 2.0; sy = h / 2.0;
        setOpaque(false);
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                int k = e.getKeyCode();
                if (k >= 0 && k < keys.length) keys[k] = true;
                if (k == KeyEvent.VK_ESCAPE || (k == KeyEvent.VK_ENTER && doneAt > 0)) closing = true;
                e.consume();
            }
            @Override public void keyReleased(KeyEvent e) { int k = e.getKeyCode(); if (k >= 0 && k < keys.length) keys[k] = false; e.consume(); }
        });
        addMouseListener(new java.awt.event.MouseAdapter() { });
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() { });
        addMouseWheelListener(e -> { });
    }

    /** The colour most pixels have: the page background. */
    private static int dominant(BufferedImage im) {
        Map<Integer, Integer> count = new HashMap<>();
        int best = 0, bestN = -1;
        for (int y = 0; y < im.getHeight(); y += 3) for (int x = 0; x < im.getWidth(); x += 3) {
            int c = im.getRGB(x, y) & 0xFFFFFF;
            int n = count.merge(c, 1, Integer::sum);
            if (n > bestN) { bestN = n; best = c; }
        }
        return best;
    }

    private static boolean near(int a, int b) {
        return Math.abs(((a >> 16) & 255) - ((b >> 16) & 255)) < 7 && Math.abs(((a >> 8) & 255) - ((b >> 8) & 255)) < 7 && Math.abs((a & 255) - (b & 255)) < 7;
    }

    private boolean empty(int tx, int ty) {
        int x0 = tx * TILE, y0 = ty * TILE;
        for (int y = y0; y < Math.min(canvas.getHeight(), y0 + TILE); y++)
            for (int x = x0; x < Math.min(canvas.getWidth(), x0 + TILE); x++)
                if (!near(canvas.getRGB(x, y) & 0xFFFFFF, bgRgb)) return false;
        return true;
    }

    private void start() {
        startedAt = System.currentTimeMillis();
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
        if (closing) { remove(); return; }
        if (!hasFocus() && isShowing()) requestFocusInWindow();
        int w = canvas.getWidth(), h = canvas.getHeight();
        if (keys[KeyEvent.VK_LEFT] || keys[KeyEvent.VK_A]) ang -= 0.075;
        if (keys[KeyEvent.VK_RIGHT] || keys[KeyEvent.VK_D]) ang += 0.075;
        if (keys[KeyEvent.VK_UP] || keys[KeyEvent.VK_W]) {
            svx += Math.cos(ang) * 0.22; svy += Math.sin(ang) * 0.22;
            if (rnd.nextInt(2) == 0) spark(sx - Math.cos(ang) * 14, sy - Math.sin(ang) * 14, new Color(255, 170 + rnd.nextInt(60), 60), 1);
        }
        double sp = Math.hypot(svx, svy);
        if (sp > 7) { svx *= 7 / sp; svy *= 7 / sp; }
        svx *= 0.992; svy *= 0.992;
        sx += svx; sy += svy;
        if (sx < 0) sx += w; if (sx > w) sx -= w;
        if (sy < 0) sy += h; if (sy > h) sy -= h;
        long now = System.currentTimeMillis();
        if (keys[KeyEvent.VK_SPACE] && now - lastShot > 140 && doneAt == 0) {
            lastShot = now;
            Shot s = new Shot();
            s.x = sx + Math.cos(ang) * 16; s.y = sy + Math.sin(ang) * 16;
            s.vx = Math.cos(ang) * 11 + svx; s.vy = Math.sin(ang) * 11 + svy;
            shots.add(s);
        }
        for (int i = shots.size() - 1; i >= 0; i--) {
            Shot s = shots.get(i);
            s.x += s.vx; s.y += s.vy;
            boolean gone = --s.life <= 0 || s.x < -20 || s.y < -20 || s.x > w + 20 || s.y > h + 20;
            if (!gone && blast(s.x, s.y)) gone = true;
            if (gone) shots.remove(i);
        }
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark p = sparks.get(i);
            p.x += p.vx; p.y += p.vy; p.vx *= 0.98; p.vy *= 0.98;
            if (--p.life <= 0) sparks.remove(i);
        }
        if (aliveCount == 0 && doneAt == 0) { doneAt = now; Sfx.play(store, "finish"); }
        repaint();
    }

    /** Destroys the tiles around a point. True when it hit something (the shot is used up). */
    private boolean blast(double bx, double by) {
        int cx = (int) Math.floor(bx / TILE), cy = (int) Math.floor(by / TILE);
        if (cx < 0 || cy < 0 || cx >= cols || cy >= rows) return false;
        int rt = BLAST / TILE + 1;
        boolean hit = false;
        Graphics2D g = null;
        for (int ty = cy - rt; ty <= cy + rt; ty++) for (int tx = cx - rt; tx <= cx + rt; tx++) {
            if (tx < 0 || ty < 0 || tx >= cols || ty >= rows || !alive[ty * cols + tx]) continue;
            double mx = tx * TILE + TILE / 2.0, my = ty * TILE + TILE / 2.0;
            if (Math.hypot(mx - bx, my - by) > BLAST + TILE / 2.0) continue;
            if (!hit) hit = true;
            alive[ty * cols + tx] = false; aliveCount--;
            if (rnd.nextInt(3) == 0) spark(mx, my, new Color(canvas.getRGB((int) Math.min(canvas.getWidth() - 1, mx), (int) Math.min(canvas.getHeight() - 1, my))), 1);
            if (g == null) { g = canvas.createGraphics(); g.setColor(new Color(bgRgb)); }
            g.fillRect(tx * TILE, ty * TILE, TILE, TILE);
        }
        if (g != null) g.dispose();
        if (hit && System.currentTimeMillis() - lastPing > 110) { lastPing = System.currentTimeMillis(); Sfx.play(store, "ping"); }
        return hit;
    }

    private void spark(double x, double y, Color c, int n) {
        for (int i = 0; i < n; i++) {
            Spark p = new Spark();
            double a = rnd.nextDouble() * 6.283, v = 0.5 + rnd.nextDouble() * 3;
            p.x = x; p.y = y; p.vx = Math.cos(a) * v; p.vy = Math.sin(a) * v; p.life = 14 + rnd.nextInt(16); p.c = c;
            sparks.add(p);
        }
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        g.drawImage(canvas, 0, 0, null);
        for (Spark p : sparks) {
            g.setColor(new Color(p.c.getRed(), p.c.getGreen(), p.c.getBlue(), Math.max(0, Math.min(255, p.life * 16))));
            g.fillRect((int) p.x - 1, (int) p.y - 1, 3, 3);
        }
        g.setColor(Color.WHITE);
        for (Shot s : shots) g.fillOval((int) s.x - 2, (int) s.y - 2, 5, 5);
        // the ship, with wrap-around ghosts at the edges
        for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) {
            double x = sx + ox * canvas.getWidth(), y = sy + oy * canvas.getHeight();
            if (x < -30 || y < -30 || x > canvas.getWidth() + 30 || y > canvas.getHeight() + 30) continue;
            Graphics2D s = (Graphics2D) g.create();
            s.translate(x, y);
            s.rotate(ang);
            Polygon ship = new Polygon(new int[]{16, -12, -6, -12}, new int[]{0, -10, 0, 10}, 4);
            s.setColor(new Color(0, 0, 0, 160));
            s.fillPolygon(ship);
            s.setColor(Look.c(Look.acc));
            s.setStroke(new BasicStroke(2.2f));
            s.drawPolygon(ship);
            s.dispose();
        }
        // progress
        int pct = (int) Math.round(100.0 * (totalCount - aliveCount) / totalCount);
        String t = "Destroyed " + pct + "%";
        g.setFont(Look.f(14, true));
        FontMetrics fm = g.getFontMetrics();
        int bw = fm.stringWidth(t) + 28, bh = 30, bx = (getWidth() - bw) / 2, by = getHeight() - 56;
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRoundRect(bx, by, bw, bh, 16, 16);
        g.setColor(Look.c(Look.acc));
        g.fillRoundRect(bx, by + bh - 5, (int) (bw * pct / 100.0), 5, 5, 5);
        g.setColor(Color.WHITE);
        g.drawString(t, bx + 14, by + 20);
        g.setFont(Look.f(12, false));
        g.setColor(new Color(255, 255, 255, 170));
        String hint = "Left / Right turn   Up thrust   Space fire   Esc leave";
        int hw = g.getFontMetrics().stringWidth(hint) + 20;
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRoundRect((getWidth() - hw) / 2, getHeight() - 22, hw, 18, 10, 10);
        g.setColor(new Color(255, 255, 255, 200));
        g.drawString(hint, (getWidth() - hw) / 2 + 10, getHeight() - 9);
        if (doneAt > 0) {
            g.setColor(new Color(0, 0, 0, 170));
            g.fillRect(0, getHeight() / 2 - 70, getWidth(), 140);
            g.setColor(Color.WHITE);
            g.setFont(Look.f(44, true));
            String m = "Game completed!";
            g.drawString(m, (getWidth() - g.getFontMetrics().stringWidth(m)) / 2, getHeight() / 2 + 6);
            g.setFont(Look.f(16, false));
            long sec = (doneAt - startedAt) / 1000;
            String m2 = "Everything on the page destroyed in " + sec / 60 + ":" + String.format("%02d", sec % 60) + "   Enter or Esc to leave";
            g.drawString(m2, (getWidth() - g.getFontMetrics().stringWidth(m2)) / 2, getHeight() / 2 + 40);
        }
        g.dispose();
    }
}
