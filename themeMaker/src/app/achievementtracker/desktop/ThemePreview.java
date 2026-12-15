package app.achievementtracker.desktop;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.RetroGame;
import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * The live preview of the Theme Maker: the real Achievement Tracker window, filled with pretend games, showing the theme being made.
 * It runs as its own program so the Theme Maker's own look never changes. The Theme Maker writes the theme into this folder and
 * leaves short commands in cmd.txt (reload, page NAME, play NAME, cb MODE); this program follows them.
 */
public final class ThemePreview {
    private ThemePreview() { }

    public static void main(String[] args) throws Exception {
        if (!"on".equals(System.getProperty("at.gpu"))) { System.setProperty("sun.java2d.d3d", "false"); System.setProperty("sun.java2d.noddraw", "true"); }
        final Path dir = Paths.get(args[0]).toAbsolutePath();
        final Path data = dir.resolve("data.json");
        if (!Files.exists(data)) demo(data);
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeAndWait(() -> {
            try {
                final DesktopApp app = new DesktopApp();
                Method st = DesktopApp.class.getDeclaredMethod("start", Path.class);
                st.setAccessible(true);
                st.invoke(app, data);
                app.frame().setTitle("Theme preview (made with Theme Maker)");
                app.frame().setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                for (java.awt.event.WindowListener l : app.frame().getWindowListeners()) app.frame().removeWindowListener(l);
                app.frame().addWindowListener(new java.awt.event.WindowAdapter() { @Override public void windowClosing(java.awt.event.WindowEvent e) { System.exit(0); } });
                final PickLayer pick = new PickLayer(app, dir);
                follow(app, dir, pick);
            } catch (Throwable e) { e.printStackTrace(); System.exit(1); }
        });
    }

    private static long stamp(Path dir) {
        long t = 0;
        try (java.util.stream.Stream<Path> st = Files.walk(dir.resolve("themes"))) {
            for (Path p : (Iterable<Path>) st::iterator) { try { t += Files.getLastModifiedTime(p).toMillis() + Files.size(p); } catch (Exception e) { /* gone */ } }
        } catch (Exception e) { /* no folder yet */ }
        return t;
    }

    private static void follow(final DesktopApp app, final Path dir, final PickLayer pick) {
        final long[] last = {-1, 0};
        final long[] seq = {0};
        final Path cmd = dir.resolve("cmd.txt");
        new Timer(120, e -> {
            try {
                long s = stamp(dir);
                if (s != last[0]) { last[0] = s; reload(app, dir); }
                if (Files.exists(cmd)) {
                    long m = Files.getLastModifiedTime(cmd).toMillis();
                    if (m != last[1]) {
                        last[1] = m;
                        for (String line : Files.readAllLines(cmd, StandardCharsets.UTF_8)) {      // each line is "number command"; run the ones not yet seen, in order
                            String[] q = line.split(" ", 2);
                            long n;
                            try { n = Long.parseLong(q[0].trim()); } catch (NumberFormatException x) { continue; }
                            if (n > seq[0] && q.length > 1) { seq[0] = n; run(app, pick, q[1].trim()); }
                        }
                    }
                }
            } catch (Throwable x) { /* try again at the next tick */ }
        }).start();
    }

    private static void reload(DesktopApp app, Path dir) throws Exception {
        String id = "";
        Path a = dir.resolve("active.txt");
        if (Files.exists(a)) id = new String(Files.readAllBytes(a), StandardCharsets.UTF_8).trim();
        Skins.refresh();
        app.store().setPref("skin", id);
        app.restyle();
    }

    private static void run(DesktopApp app, PickLayer pick, String c) {
        String[] p = c.split(" ", 2);
        String arg = p.length > 1 ? p[1].trim() : "";
        Store st = app.store();
        switch (p[0]) {
            case "page":
                try {
                    Method rs = DesktopApp.class.getDeclaredMethod("resolve", String.class);
                    rs.setAccessible(true);
                    Method m = DesktopApp.class.getDeclaredMethod("show", String.class);
                    m.setAccessible(true);
                    m.invoke(app, rs.invoke(app, arg));
                } catch (Exception e) { /* unknown page */ }
                break;
            case "pick": pick.setOn(arg.equals("on")); break;
            case "front": app.frame().toFront(); break;
            case "radial": radial(app, arg.equals("open")); break;
            case "dialog": SwingUtilities.invokeLater(() -> Sheet.message(app.frame(), "This is how a pop-up card looks with your theme.\n\nPress OK to close it.")); break;
            case "cb": st.setPref("a11y_cb", arg.equals("off") ? "" : arg); app.restyle(); break;
            case "play":
                String k = arg.isEmpty() ? (Look.skin == null ? "" : Look.skin.startup) : arg;
                if (k.isEmpty() || k.equals("none")) break;
                if (k.equals("boot")) BootScreen.preview(app.frame(), st); else Overture.preview(app.frame(), k, st);
                break;
            default: break;
        }
    }

    /** Opens or folds the round menu, when the theme has one. */
    private static void radial(DesktopApp app, boolean open) {
        Radial r = find(app.frame().getLayeredPane(), Radial.class);
        if (r == null) return;
        try { Method m = Radial.class.getDeclaredMethod("setOpen", boolean.class); m.setAccessible(true); m.invoke(r, open); } catch (Exception e) { /* stays as it is */ }
    }

    static <T> T find(Container c, Class<T> k) {
        for (Component x : c.getComponents()) {
            if (k.isInstance(x)) return k.cast(x);
            if (x instanceof Container) { T r = find((Container) x, k); if (r != null) return r; }
        }
        return null;
    }

    /**
     * Click to edit: a see-through layer over the whole preview window. While it is on, the part under the pointer is outlined and named,
     * and a click on it is not passed on to the program but reported to the Theme Maker (in pick.txt) so it can open that part's settings.
     * The names come from the kind of component, or from an "at.role" property the program puts on its big panels.
     */
    static final class PickLayer extends JComponent {
        private final DesktopApp app;
        private final Path out;
        private boolean on;
        private Rectangle hl;
        private PickMap.Target target;

        PickLayer(DesktopApp app, Path dir) {
            this.app = app;
            this.out = dir.resolve("pick.txt");
            final JLayeredPane lp = app.frame().getLayeredPane();
            setBounds(0, 0, lp.getWidth(), lp.getHeight());
            lp.add(this, JLayeredPane.DRAG_LAYER);
            lp.addComponentListener(new java.awt.event.ComponentAdapter() { @Override public void componentResized(java.awt.event.ComponentEvent e) { setBounds(0, 0, lp.getWidth(), lp.getHeight()); } });
            MouseAdapter m = new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { look(e.getPoint()); }
                @Override public void mouseDragged(MouseEvent e) { look(e.getPoint()); }
                @Override public void mouseExited(MouseEvent e) { hl = null; target = null; repaint(); }
                @Override public void mouseReleased(MouseEvent e) {
                    if (!SwingUtilities.isLeftMouseButton(e)) return;
                    Hit h = hit(e.getPoint());
                    try { Files.write(out, (h.role + "\t" + System.nanoTime() + "\n").getBytes(StandardCharsets.UTF_8)); } catch (Exception x) { /* try again */ }
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        }

        void setOn(boolean v) { on = v; hl = null; target = null; repaint(); }

        @Override public boolean contains(int x, int y) { return on; }

        private void look(Point p) {
            Hit h = hit(p);
            hl = h.bounds;
            target = PickMap.of(h.role);
            repaint();
        }

        static final class Hit { final String role; final Rectangle bounds; Hit(String r, Rectangle b) { role = r; bounds = b; } }

        /** The part under a point (in this layer's coordinates) and its name. */
        Hit hit(Point p) {
            JLayeredPane lp = app.frame().getLayeredPane();
            for (Component c : lp.getComponents()) {
                if (c == this || !c.isVisible()) continue;
                Point q = new Point(p.x - c.getX(), p.y - c.getY());
                if (!c.contains(q)) continue;
                Component deep = SwingUtilities.getDeepestComponentAt(c, q.x, q.y);
                if (deep == null) continue;
                return classify(deep);
            }
            return new Hit("page", null);
        }

        private Hit classify(Component deep) {
            Component label = null;
            for (Component c = deep; c != null && c != getParent(); c = c.getParent()) {
                String r = roleOf(c);
                if (r != null && r.equals("text")) { if (label == null) label = c; continue; }
                if (r != null) return new Hit(r, bounds(c));
            }
            if (label != null) return new Hit("text", bounds(label));
            return new Hit("page", null);
        }

        private Rectangle bounds(Component c) { return SwingUtilities.convertRectangle(c.getParent() == null ? c : c.getParent(), c.getBounds(), this); }

        static String roleOf(Component c) {
            if (c instanceof JComponent) { Object r = ((JComponent) c).getClientProperty("at.role"); if (r != null) return r.toString(); }
            if (c instanceof Radial) return "radial";
            if (c instanceof Look.Nav) return "nav";
            if (c instanceof Look.Bar || c instanceof Look.Slider) return "bar";
            if (c instanceof JButton) return "button";
            if (c instanceof javax.swing.text.JTextComponent || c instanceof JComboBox || c instanceof JSpinner) return "field";
            if (c instanceof ProfilePanel.LevelRing) return "ring";
            if (c instanceof JScrollBar) return "scroll";
            if (c instanceof Look.Card) return "card";
            if (c instanceof JLabel) return "text";
            return null;
        }

        @Override protected void paintComponent(Graphics g0) {
            if (!on || hl == null) return;
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            Color a = Look.c(Look.acc);
            g.setColor(new Color(a.getRed(), a.getGreen(), a.getBlue(), 55));
            g.fillRect(hl.x, hl.y, hl.width, hl.height);
            g.setColor(a);
            g.setStroke(new BasicStroke(2f));
            g.drawRect(hl.x, hl.y, hl.width - 1, hl.height - 1);
            if (target != null) {
                g.setFont(Look.f(12, true));
                FontMetrics fm = g.getFontMetrics();
                int w = fm.stringWidth(target.name) + 14, h = fm.getHeight() + 6;
                int x = Math.max(2, Math.min(getWidth() - w - 2, hl.x)), y = hl.y - h - 2 < 0 ? hl.y + 2 : hl.y - h - 2;
                g.setColor(a);
                g.fillRoundRect(x, y, w, h, h, h);
                g.setColor(Look.c(Look.onAcc));
                g.drawString(target.name, x + 7, y + 3 + fm.getAscent());
            }
            g.dispose();
        }
    }

    private static final int[] IDS = {367520, 504230, 1145360, 413150, 620, 105600, 588650, 753640, 632470, 257850, 264710, 391540};

    /** Pretend games, so every page has something to show. */
    static void demo(Path file) throws Exception {
        Files.createDirectories(file.getParent());
        FileStore s = new FileStore(file);
        Object[][] g = {
            {"Hollow Knight", 42.5, 63, 63, ""}, {"Celeste", 31.0, 32, 32, ""}, {"Hades", 88.2, 49, 49, ""},
            {"Stardew Valley", 120.4, 38, 49, "ACTIVE"}, {"Portal 2", 14.0, 36, 51, "IDLE"}, {"Terraria", 76.3, 70, 115, "ACTIVE"},
            {"Dead Cells", 40.1, 44, 52, ""}, {"Outer Wilds", 22.7, 18, 30, "IDLE"}, {"Disco Elysium", 0, 0, 40, "BACKLOG"},
            {"Hyper Light Drifter", 9.5, 21, 36, ""}, {"Subnautica", 55.0, 29, 36, "ACTIVE"}, {"Undertale", 0, 0, 38, "BACKLOG"}};
        long now = System.currentTimeMillis() / 1000;
        for (int i = 0; i < g.length; i++) {
            Game x = new Game(IDS[i]);
            x.name = (String) g[i][0]; x.hours = ((Number) g[i][1]).doubleValue(); x.collected = (Integer) g[i][2]; x.total = (Integer) g[i][3]; x.status = (String) g[i][4];
            x.lastPlayed = x.hours > 0 ? now - 86400L * (1 + i * 3) : 0; x.lastUnlock = x.collected > 0 ? now - 86400L * (2 + i * 4) : 0;
            x.checkedAt = now; x.checkedHours = x.hours;
            s.saveGame(x);
        }
        String[][] r = {{"Sonic the Hedgehog", "Mega Drive", "20", "20"}, {"Chrono Trigger", "SNES", "60", "41"}, {"Super Metroid", "SNES", "45", "12"}};
        for (int i = 0; i < r.length; i++) {
            RetroGame x = new RetroGame(); x.id = 500 + i; x.title = r[i][0]; x.console = r[i][1]; x.total = Integer.parseInt(r[i][2]); x.collected = Integer.parseInt(r[i][3]);
            x.pts = x.collected * 5; x.ptsTotal = x.total * 5; x.checkedCollected = x.collected; x.checkedAt = now; s.saveRetro(x);
        }
        s.saveBuy(new BuyItem(9001, "Silksong", 1)); s.saveBuy(new BuyItem(9002, "Balatro", 2));
        s.setPref("steam_name", "SwiftPawn35"); s.setPref("profile_name", "Player One");
        s.setPref("tour_seen", "1"); s.setPref("tray_on", "0"); s.setPref("close_ask", "0"); s.setPref("whatsnew_on", "0"); s.setPref("app_update_auto", "0");
        s.setPref("ra_user", "demo"); s.setPref("ra_key", "demo");      // so the program does not open its first-run card over the preview
        s.setPref("a11y_motion", ""); s.setPref("eggs_off", "1");
        s.flush();
    }
}
