package app.achievementtracker.desktop;

import app.achievementtracker.core.Badges;
import app.achievementtracker.core.Models;
import app.achievementtracker.core.RaClient;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** The hidden mini game: your own game covers are the invaders and your badges are the shields. Esc leaves. */
final class Invaders extends JComponent {
    private static volatile boolean active;
    static boolean active() { return active; }
    static final int W = 960, H = 640;
    private static final int COLS = 9, ROWS = 4, EW = 60, EH = 28, GX = 14, GY = 12;

    private static final class Enemy { double ox, oy; boolean alive = true; String url, name; int row; }
    private static final class Shot { double x, y, vy; boolean mine; }
    private static final class Shield { Look.BadgeIcon icon; int hp = 4; double x, y; String name; }
    private static final class Spark { double x, y, vx, vy; int life; Color c; }

    private final JFrame frame;
    private final Store store;
    private final Random rnd = new Random();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Shot> shots = new ArrayList<>();
    private final List<Shield> shields = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private final List<String[]> pool = new ArrayList<>();        // {url, name}
    private final boolean[] keys = new boolean[1024];
    private javax.swing.Timer timer;
    private long born, lastShot, lastEnemyShot, hurtUntil;
    private float fade;
    private boolean closing, paused;
    private double gx, gy, dir = 1, px = W / 2.0;
    private int lives = 3, score, wave = 1, total;
    private String banner = "", lastKill = "";
    private long bannerUntil;
    private boolean over;

    static void open(JFrame frame, Store store) {
        JLayeredPane lp = frame.getLayeredPane();
        for (Component c : lp.getComponentsInLayer(JLayeredPane.MODAL_LAYER)) if (c instanceof Invaders) return;
        Fx.hold(frame, true);
        active = true;
        Invaders g = new Invaders(frame, store);
        g.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        lp.add(g, JLayeredPane.MODAL_LAYER);
        lp.revalidate();
        g.start();
    }

    private Invaders(JFrame frame, Store store) {
        this.frame = frame;
        this.store = store;
        setOpaque(false);
        setFocusable(true);
        buildPool();
        buildShields();
        newWave();
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                int k = e.getKeyCode();
                if (k >= 0 && k < keys.length) keys[k] = true;
                if (k == KeyEvent.VK_ESCAPE) close();
                else if (k == KeyEvent.VK_P && !over) paused = !paused;
                else if (k == KeyEvent.VK_ENTER && over) restart();
                e.consume();
            }
            @Override public void keyReleased(KeyEvent e) { int k = e.getKeyCode(); if (k >= 0 && k < keys.length) keys[k] = false; e.consume(); }
        });
        addMouseListener(new java.awt.event.MouseAdapter() { });     // swallow clicks so nothing underneath reacts
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() { });
        addMouseWheelListener(e -> { });
    }

    private void buildPool() {
        List<String[]> all = new ArrayList<>();
        for (Models.Game g : store.games()) if (g.appid > 0 && !g.name.isEmpty()) all.add(new String[]{SteamClient.bannerUrl(g.appid), g.name});
        for (Models.RetroGame r : store.retroGames()) {
            String p = !r.banner.isEmpty() ? r.banner : r.icon;
            if (!p.isEmpty() && !r.title.isEmpty()) all.add(new String[]{RaClient.mediaUrl(p), r.title});
        }
        Collections.shuffle(all, rnd);
        pool.addAll(all.subList(0, Math.min(all.size(), COLS * ROWS * 2)));
    }

    private void buildShields() {
        List<Badges.Badge> earned = new ArrayList<>(), rest = new ArrayList<>();
        for (Badges.Badge b : Badges.all(store, System.currentTimeMillis(), java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()))) (b.earned ? earned : rest).add(b);
        Collections.shuffle(earned, rnd);
        Collections.shuffle(rest, rnd);
        earned.addAll(rest);
        int n = Math.min(5, earned.size());
        for (int i = 0; i < n; i++) {
            Shield s = new Shield();
            s.icon = new Look.BadgeIcon(earned.get(i), 60);
            s.icon.setSize(60, 60);
            s.name = earned.get(i).name;
            s.x = W * (i + 0.5) / n - 30;
            s.y = H - 170;
            shields.add(s);
        }
    }

    private void newWave() {
        enemies.clear();
        shots.clear();
        int idx = 0;
        double x0 = (W - (COLS * EW + (COLS - 1) * GX)) / 2.0;
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            Enemy e = new Enemy();
            e.ox = x0 + c * (EW + GX);
            e.oy = 70 + r * (EH + GY);
            e.row = r;
            if (!pool.isEmpty()) { String[] p = pool.get(((wave - 1) * COLS * ROWS + idx) % pool.size()); e.url = p[0]; e.name = p[1]; idx++; }
            else e.name = "?";
            enemies.add(e);
        }
        total = enemies.size();
        gx = 0; gy = 0; dir = 1;
        banner = "Wave " + wave;
        bannerUntil = System.currentTimeMillis() + 1800;
    }

    private void restart() {
        lives = 3; score = 0; wave = 1; over = false;
        shields.clear();
        buildShields();
        newWave();
    }

    private void start() {
        born = System.currentTimeMillis();
        fade = Look.motionOn("fade") ? 0f : 1f;
        timer = new javax.swing.Timer(16, e -> tick());
        timer.start();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
        Sfx.play(store, "level");
    }

    private void close() {
        if (closing) return;
        closing = true;
    }

    private void remove() {
        timer.stop();
        active = false;
        Fx.hold(frame, false);
        Container p = getParent();
        if (p != null) { p.remove(this); p.repaint(); }
        frame.getRootPane().requestFocusInWindow();
    }

    private int alive() { int n = 0; for (Enemy e : enemies) if (e.alive) n++; return n; }

    private void tick() {
        if (closing) { fade -= 0.08f; if (fade <= 0) { remove(); return; } repaint(); return; }
        if (fade < 1f) fade = Math.min(1f, fade + 0.04f);
        if (!hasFocus() && isShowing()) requestFocusInWindow();
        if (paused || over || fade < 1f) { repaint(); return; }
        long now = System.currentTimeMillis();
        boolean left = keys[KeyEvent.VK_LEFT] || keys[KeyEvent.VK_A], right = keys[KeyEvent.VK_RIGHT] || keys[KeyEvent.VK_D];
        if (left) px -= 6;
        if (right) px += 6;
        px = Math.max(30, Math.min(W - 30, px));
        if (keys[KeyEvent.VK_SPACE] && now - lastShot > 380) { lastShot = now; Shot s = new Shot(); s.x = px; s.y = H - 78; s.vy = -9; s.mine = true; shots.add(s); }

        int n = alive();
        double speed = (1.0 + (1.0 - (double) n / total) * 3.2 + (wave - 1) * 0.35);
        double lo = 1e9, hi = -1e9, low = 0;
        for (Enemy e : enemies) if (e.alive) { lo = Math.min(lo, e.ox + gx); hi = Math.max(hi, e.ox + gx + EW); low = Math.max(low, e.oy + gy + EH); }
        gx += dir * speed;
        if ((dir > 0 && hi + dir * speed > W - 16) || (dir < 0 && lo + dir * speed < 16)) { dir = -dir; gy += 16; }
        if (low > H - 120) lives = 0;

        if (n > 0 && now - lastEnemyShot > Math.max(350, 900 - wave * 80 - (total - n) * 6)) {
            lastEnemyShot = now;
            Enemy shooter = null;
            for (int tries = 0; tries < 12 && shooter == null; tries++) {
                Enemy c = enemies.get(rnd.nextInt(enemies.size()));
                if (!c.alive) continue;
                boolean blocked = false;
                for (Enemy o : enemies) if (o.alive && o.ox == c.ox && o.oy > c.oy) { blocked = true; break; }
                if (!blocked) shooter = c;
            }
            if (shooter != null) { Shot s = new Shot(); s.x = shooter.ox + gx + EW / 2.0; s.y = shooter.oy + gy + EH; s.vy = 4 + wave * 0.4; shots.add(s); }
        }

        for (int i = shots.size() - 1; i >= 0; i--) {
            Shot s = shots.get(i);
            s.y += s.vy;
            boolean gone = s.y < -10 || s.y > H + 10;
            for (Shield sh : shields) {
                if (!gone && sh.hp > 0 && s.x > sh.x + 6 && s.x < sh.x + 54 && s.y > sh.y + 6 && s.y < sh.y + 54) { sh.hp--; gone = true; burst(s.x, s.y, 5, Look.c(Look.acc)); }
            }
            if (!gone && s.mine) {
                for (Enemy e : enemies) {
                    if (!e.alive) continue;
                    double ex = e.ox + gx, ey = e.oy + gy;
                    if (s.x > ex && s.x < ex + EW && s.y > ey && s.y < ey + EH) {
                        e.alive = false; gone = true;
                        score += 10 * (ROWS - e.row);
                        lastKill = e.name;
                        burst(ex + EW / 2.0, ey + EH / 2.0, 14, Color.WHITE);
                        Sfx.play(store, "ping");
                        break;
                    }
                }
            } else if (!gone && now > hurtUntil && s.x > px - 22 && s.x < px + 22 && s.y > H - 76 && s.y < H - 44) {
                gone = true; lives--; hurtUntil = now + 1500;
                burst(px, H - 60, 20, new Color(0xff5a5f));
            }
            if (gone) shots.remove(i);
        }
        for (int i = sparks.size() - 1; i >= 0; i--) { Spark p = sparks.get(i); p.x += p.vx; p.y += p.vy; if (--p.life <= 0) sparks.remove(i); }

        if (lives <= 0) { over = true; lives = 0; banner = "Game over"; bannerUntil = Long.MAX_VALUE; }
        else if (alive() == 0) { wave++; score += 50; newWave(); }
        repaint();
    }

    private void burst(double x, double y, int n, Color c) {
        for (int i = 0; i < n; i++) {
            Spark p = new Spark();
            double a = rnd.nextDouble() * 6.283, v = 1 + rnd.nextDouble() * 3;
            p.x = x; p.y = y; p.vx = Math.cos(a) * v; p.vy = Math.sin(a) * v; p.life = 18 + rnd.nextInt(14); p.c = c;
            sparks.add(p);
        }
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        float a = Math.max(0f, Math.min(1f, fade));
        g.setColor(new Color(0, 0, 0, Math.round(245 * a)));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setComposite(AlphaComposite.SrcOver.derive(a));
        double sc = Math.min(getWidth() / (double) W, getHeight() / (double) H);
        g.translate((getWidth() - W * sc) / 2, (getHeight() - H * sc) / 2);
        g.scale(sc, sc);
        g.setClip(0, 0, W, H);
        Color acc = Look.c(Look.acc);
        g.setColor(new Color(255, 255, 255, 12));
        g.fillRect(0, 0, W, H);
        g.setColor(new Color(acc.getRed(), acc.getGreen(), acc.getBlue(), 120));
        g.setStroke(new BasicStroke(2f));
        g.drawRect(1, 1, W - 2, H - 2);

        // invaders: your game covers
        for (Enemy e : enemies) {
            if (!e.alive) continue;
            int x = (int) Math.round(e.ox + gx), y = (int) Math.round(e.oy + gy);
            BufferedImage img = e.url == null ? null : Images.get(e.url, this::repaint);
            Shape clip = new RoundRectangle2D.Float(x, y, EW, EH, 8, 8);
            Shape old = g.getClip();
            g.clip(clip);
            if (img != null) {
                double s = Math.max(EW / (double) img.getWidth(), EH / (double) img.getHeight());
                int w = (int) Math.round(img.getWidth() * s), h = (int) Math.round(img.getHeight() * s);
                g.drawImage(img, x + (EW - w) / 2, y + (EH - h) / 2, w, h, null);
            } else {
                g.setColor(new Color(0x2b3340));
                g.fillRect(x, y, EW, EH);
                g.setColor(new Color(0xaab4c3));
                g.setFont(Look.f(11, true));
                String t = e.name.isEmpty() ? "?" : e.name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
                g.drawString(t, x + (EW - g.getFontMetrics().stringWidth(t)) / 2, y + 18);
            }
            g.setClip(old);
            g.setColor(new Color(255, 255, 255, 140));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(clip);
        }

        // shields: your badges
        for (Shield s : shields) {
            if (s.hp <= 0) continue;
            Graphics2D gs = (Graphics2D) g.create();
            gs.setComposite(AlphaComposite.SrcOver.derive(a * (0.25f + 0.75f * s.hp / 4f)));
            gs.translate(s.x, s.y);
            s.icon.paint(gs);
            gs.dispose();
        }

        // player
        if (!over && (System.currentTimeMillis() > hurtUntil || (System.currentTimeMillis() / 100) % 2 == 0)) {
            g.setColor(acc);
            Polygon ship = new Polygon(new int[]{(int) px - 22, (int) px, (int) px + 22, (int) px + 12, (int) px - 12}, new int[]{H - 44, H - 78, H - 44, H - 38, H - 38}, 5);
            g.fillPolygon(ship);
            g.setColor(new Color(255, 255, 255, 110));
            g.fillRect((int) px - 2, H - 70, 4, 14);
        }

        for (Shot s : shots) {
            g.setColor(s.mine ? Color.WHITE : new Color(0xff5a5f));
            g.fillRoundRect((int) s.x - 2, (int) s.y - 8, 4, 16, 3, 3);
        }
        for (Spark p : sparks) {
            g.setColor(new Color(p.c.getRed(), p.c.getGreen(), p.c.getBlue(), Math.max(0, Math.min(255, p.life * 12))));
            g.fillRect((int) p.x - 2, (int) p.y - 2, 4, 4);
        }

        // text
        g.setFont(Look.f(16, true));
        g.setColor(Color.WHITE);
        g.drawString("SCORE " + score, 24, 34);
        String mid = "WAVE " + wave;
        g.drawString(mid, (W - g.getFontMetrics().stringWidth(mid)) / 2, 34);
        StringBuilder hearts = new StringBuilder();
        for (int i = 0; i < lives; i++) hearts.append("♥ ");
        g.setColor(new Color(0xff5a5f));
        String hs = hearts.toString().trim();
        g.drawString(hs, W - 24 - g.getFontMetrics().stringWidth(hs), 34);
        g.setFont(Look.f(12, false));
        g.setColor(new Color(255, 255, 255, 150));
        String hint = "Left / Right move   Space fire   P pause   Esc leave";
        g.drawString(hint, W - 24 - g.getFontMetrics().stringWidth(hint), H - 8);
        if (!lastKill.isEmpty()) g.drawString("Destroyed: " + lastKill, 24, H - 8);

        if (over || paused || System.currentTimeMillis() < bannerUntil) {
            String t = over ? "Game over" : paused ? "Paused" : banner;
            g.setFont(Look.f(44, true));
            g.setColor(Color.WHITE);
            g.drawString(t, (W - g.getFontMetrics().stringWidth(t)) / 2, H / 2 - 40);
            if (over) {
                g.setFont(Look.f(16, false));
                String s2 = "Score " + score + "   Enter to play again   Esc to leave";
                g.drawString(s2, (W - g.getFontMetrics().stringWidth(s2)) / 2, H / 2 - 4);
            }
        }
        g.dispose();
    }
}
