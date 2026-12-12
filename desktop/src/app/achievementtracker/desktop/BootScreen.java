package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;

/**
 * A boot log typed out over the whole screen when a theme asks for it (motion.startup "boot"). It covers the entire monitor, types
 * slowly, stays for three seconds when it is done, then fades away. Once per run; a click or key skips ahead to the fade.
 */
final class BootScreen extends JWindow {
    private static boolean shown;
    private static final int TYPE_MS = 3800, LINGER_MS = 3000, FADE_MS = 450;
    private final JFrame frame;
    private final Store store;
    private final String[] lines;
    private final long t0 = System.currentTimeMillis();
    private final javax.swing.Timer timer;
    private boolean skip, beeped;
    private long skippedAt = -1;

    static void play(JFrame frame, Store store) {
        if (shown) return;
        shown = true;
        preview(frame, store);
    }

    /** Plays it now, even if it already played this run (Developer tools). */
    static void preview(JFrame frame, Store store) {
        try {
            BootScreen b = new BootScreen(frame, store);
            b.setVisible(true);
            b.toFront();
            b.requestFocus();
            b.timer.start();
        } catch (Exception e) { /* no screen to draw on: skip it */ }
    }

    private BootScreen(JFrame frame, Store store) {
        super();
        this.frame = frame;
        this.store = store;
        String ver = AppUpdater.current();
        String[] mine = Look.skin != null ? Look.skin.bootLines : null;
        if (mine != null) { mine = mine.clone(); for (int i = 0; i < mine.length; i++) mine[i] = mine[i].replace("{ver}", ver); }
        lines = mine != null ? mine : new String[]{
            "ACHIEVEMENT TRACKER BIOS v" + ver,
            "Copyright (c) you. All rights reserved.",
            "",
            "Memory test ............... 65536K OK",
            "Detecting drives .......... OK",
            "Loading games ............. OK",
            "Syncing achievements ...... OK",
            "Mounting profile .......... OK",
            "",
            "user@tracker:~$ ./start --collect-them-all"};
        Rectangle b = screen(frame);
        setBounds(b);
        setAlwaysOnTop(true);
        setFocusableWindowState(true);
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g) { draw((Graphics2D) g, getWidth(), getHeight()); }
        };
        p.setFocusable(true);
        p.addKeyListener(new java.awt.event.KeyAdapter() { @Override public void keyPressed(java.awt.event.KeyEvent e) { skip(); } });
        p.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mousePressed(java.awt.event.MouseEvent e) { skip(); } });
        setContentPane(p);
        timer = new javax.swing.Timer(30, e -> tick());
        SwingUtilities.invokeLater(p::requestFocusInWindow);
    }

    /** The whole monitor the program's window is on (or the main one). */
    private static Rectangle screen(JFrame f) {
        try {
            GraphicsConfiguration gc = f != null && f.isShowing() ? f.getGraphicsConfiguration() : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
            return gc.getBounds();
        } catch (Exception e) { return new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()); }
    }

    private void skip() {
        long t = System.currentTimeMillis() - t0;
        if (skippedAt < 0 && t < TYPE_MS + LINGER_MS) skippedAt = t;
        skip = true;
    }

    /** Milliseconds into the show, with a skip counted as "the linger is over". */
    private long clock() {
        long t = System.currentTimeMillis() - t0;
        return skip ? Math.max(t, TYPE_MS + LINGER_MS) : t;
    }

    private void tick() {
        long t = clock();
        if (!beeped && t >= TYPE_MS && Look.skin != null && Look.skin.bootBeep) { beeped = true; Sfx.play(store, "ping"); }
        long fade = t - TYPE_MS - LINGER_MS;
        if (fade > FADE_MS) {
            timer.stop();
            dispose();
            if (frame != null) { frame.toFront(); frame.requestFocus(); }
            return;
        }
        if (fade > 0 && Look.windowFade()) { try { setOpacity((float) Math.max(0.0, 1 - fade / (double) FADE_MS)); } catch (Exception e) { /* not supported: it just ends */ } }
        repaint();
    }

    private void draw(Graphics2D g, int w, int h) {
        long t = clock();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Look.c(Look.bg));
        g.fillRect(0, 0, w, h);
        g.setFont(Look.f(Math.max(15, h / 48f), false));
        FontMetrics fm = g.getFontMetrics();
        int total = 0;
        for (String l : lines) total += l.length() + 1;
        int shownChars = (int) Math.min(total, total * Math.min(1.0, t / (double) TYPE_MS));
        int left = Math.max(36, w / 28), y = Math.max(40, h / 16) + fm.getAscent();
        boolean cursorDrawn = false;
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i];
            int take = Math.min(l.length(), Math.max(0, shownChars));
            shownChars -= l.length() + 1;
            g.setColor(Look.c(i == lines.length - 1 ? Look.acc : Look.text));
            g.drawString(l.substring(0, take), left, y);
            if (!cursorDrawn && (shownChars < 0 || i == lines.length - 1)) {
                if (((System.currentTimeMillis() / 270) & 1) == 0) g.fillRect(left + fm.stringWidth(l.substring(0, take)) + 2, y - fm.getAscent() + 2, fm.charWidth('M'), fm.getHeight() - 2);
                cursorDrawn = true;
            }
            y += fm.getHeight() + 4;
            if (shownChars < 0) break;
        }
    }
}
