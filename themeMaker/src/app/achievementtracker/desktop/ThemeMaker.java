package app.achievementtracker.desktop;

import app.achievementtracker.core.MemoryStore;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;

/**
 * Achievement Tracker Theme Maker: make a theme with pickers instead of editing a file, and watch it in the real program window.
 * It edits a theme.json (see docs/theme-reference.md), so what it saves loads in Achievement Tracker and what the program can load opens here.
 */
public final class ThemeMaker {
    private ThemeModel model = new ThemeModel();
    private final JFrame frame = new JFrame("Theme Maker for Achievement Tracker");
    private final JPanel content = new JPanel(new BorderLayout());
    private final JPanel side = new JPanel();
    private final JPanel previewBox = new JPanel(new BorderLayout());
    private final JPanel notes = new JPanel();
    private JLabel title;
    private String section = "basics";
    private boolean dirty;
    private final Path work;
    private Process live;
    private int cmdSeq;
    private javax.swing.Timer syncTimer, pushTimer, pickTimer;
    private long lastPush, pickSeen;
    private final History hist = new History(700);
    private History.Snap saved;
    private JButton undoBtn, redoBtn;
    private boolean editMode = true;                       // clicking the live preview opens the settings of the part clicked
    /** Settings rows by the theme key they edit, for the section on show; used to jump to and flash the rows of a part clicked in the preview. */
    private final Map<String, List<FlashRow>> rowsByPath = new HashMap<>();

    private static final String[][] SECTIONS = {
        {"basics", "About the theme"}, {"colours", "Colours"}, {"shape", "Shape and buttons"}, {"font", "Font"}, {"layout", "Layout"},
        {"effects", "Cards and effects"}, {"motion", "Motion and start-up"}, {"ring", "Level ring"}, {"pictures", "Pictures"},
        {"pointers", "Pointers"}, {"sounds", "Sounds"}, {"share", "Save and share"}};

    static ThemeMaker inst;

    /** For tests and screenshots: switch to a section by its id. */
    void go(String id) { section = id; refreshAll(); }
    JFrame frame() { return frame; }
    String section() { return section; }
    ThemeModel model() { return model; }
    void use(ThemeModel m) { load(m, true); }

    /** Makes this the theme being edited. `clean` = it matches what is on disk (nothing to save yet). */
    void load(ThemeModel m, boolean clean) {
        model = m;
        hist.reset(snap());
        saved = clean ? snap() : null;
        dirty = !clean;
        refreshAll();
    }

    History.Snap snap() { return new History.Snap(model.json(), model.files); }
    History history() { return hist; }
    void markSaved() { saved = snap(); dirty = false; refreshTitle(); }

    /** Undo the last edit (or the last run of quick edits, such as a slider drag). */
    void undo() { History.Snap s = hist.undo(); if (s != null) restore(s); }
    void redo() { History.Snap s = hist.redo(); if (s != null) restore(s); }

    private void restore(History.Snap s) {
        ThemeModel m = ThemeModel.fromJson(s.json, new HashMap<>(s.files));
        m.origin = model.origin;
        model = m;
        dirty = saved == null || !s.equals(saved);
        refreshAll();
    }

    private ThemeMaker() throws Exception {
        work = Files.createTempDirectory("theme-maker-");
        Files.createDirectories(work.resolve("themes"));
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("sun.java2d.d3d", "false");
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        final ThemeMaker m = new ThemeMaker();
        inst = m;
        SwingUtilities.invokeLater(() -> {
            Look.load(new MemoryStore());
            m.build();
            if (args.length > 0) { try { m.load(ThemeModel.open(Paths.get(args[0])), true); } catch (Exception e) { m.say(e.getMessage()); } }
        });
    }

    // ---- window ----------------------------------------------------------------------------------------------

    void build() {
        hist.reset(snap());
        saved = snap();
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() { @Override public void windowClosing(java.awt.event.WindowEvent e) { quit(); } });
        try (java.io.InputStream in = ThemeMaker.class.getResourceAsStream("/icon64.png")) { if (in != null) frame.setIconImage(javax.imageio.ImageIO.read(in)); } catch (Exception e) { /* no icon */ }
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Look.c(Look.bg));
        root.add(toolbar(), BorderLayout.NORTH);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setOpaque(true);
        side.setBackground(Look.c(Look.side));
        side.setBorder(BorderFactory.createEmptyBorder(12, 10, 12, 10));
        JScrollPane sp = Look.scroll(side);
        sp.setPreferredSize(new Dimension(Math.round(210 * Look.scale), 100));
        sp.getViewport().setBackground(Look.c(Look.side));
        root.add(sp, BorderLayout.WEST);
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 8));
        root.add(content, BorderLayout.CENTER);
        previewBox.setOpaque(false);
        previewBox.setBorder(BorderFactory.createEmptyBorder(14, 6, 14, 14));
        previewBox.setPreferredSize(new Dimension(Math.round(400 * Look.scale), 100));
        root.add(previewBox, BorderLayout.EAST);
        frame.setContentPane(root);
        keys(root);
        startPickWatch();
        frame.setSize(Math.round(1500 * Math.min(1.3f, Look.scale)), Math.round(900 * Math.min(1.3f, Look.scale)));
        frame.setLocationRelativeTo(null);
        refreshAll();
        frame.setVisible(true);
    }

    private JComponent toolbar() {
        title = Look.label("", 16, Look.text, true);
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(Look.c(Look.card));
        bar.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        title.setPreferredSize(new Dimension(Math.round(250 * Look.scale), title.getPreferredSize().height));
        bar.add(title, BorderLayout.WEST);
        JPanel b = new JPanel(new Dialogs.Wrap(8, 2));
        b.setOpaque(false);
        undoBtn = Look.button("Undo", false, e -> undo());
        redoBtn = Look.button("Redo", false, e -> redo());
        undoBtn.setToolTipText("Take back the last change (Ctrl+Z)");
        redoBtn.setToolTipText("Put the change back (Ctrl+Y)");
        b.add(undoBtn);
        b.add(redoBtn);
        b.add(Look.button("New", false, e -> startNew()));
        b.add(Look.button("Open...", false, e -> open()));
        b.add(Look.button("From a built-in...", false, e -> startFromBuiltIn()));
        b.add(Look.button("Save", true, e -> save()));
        b.add(Look.button("Export...", false, e -> exportPackage()));
        b.add(Look.button("Copy code", false, e -> copyCode()));
        b.add(Look.button("Paste code", false, e -> pasteCode()));
        bar.add(b, BorderLayout.CENTER);
        return bar;
    }

    void say(String m) { JOptionPane.showMessageDialog(frame, m, "Theme Maker", JOptionPane.INFORMATION_MESSAGE); }

    void refreshAll() {
        side.removeAll();
        side.add(Look.label("Make a theme", 12, Look.muted, false));
        side.add(Box.createVerticalStrut(8));
        for (final String[] s : SECTIONS) {
            final boolean on = s[0].equals(section);
            JButton b = Look.button(s[1], on, e -> { section = s[0]; refreshAll(); });
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, b.getPreferredSize().height));
            side.add(b);
            side.add(Box.createVerticalStrut(5));
        }
        side.revalidate(); side.repaint();
        showSection();
        refreshTitle();
        buildPreviewColumn();
        pushPreview();
    }

    private void keys(JComponent root) {
        InputMap im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = root.getActionMap();
        int ctl = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_Z, ctl), "tm-undo");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_Y, ctl), "tm-redo");
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_Z, ctl | java.awt.event.InputEvent.SHIFT_DOWN_MASK), "tm-redo");
        am.put("tm-undo", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { undo(); } });
        am.put("tm-redo", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { redo(); } });
    }

    void refreshTitle() {
        if (undoBtn != null) { undoBtn.setEnabled(hist.canUndo()); redoBtn.setEnabled(hist.canRedo()); } title.setText(model.name() + (dirty ? "  (not saved)" : "")); frame.setTitle("Theme Maker: " + model.name() + (dirty ? " *" : "")); }

    private JScrollPane scroll;

    void showSection() {
        int keep = scroll == null ? 0 : scroll.getVerticalScrollBar().getValue();
        content.removeAll();
        rowsByPath.clear();
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setOpaque(false);
        switch (section) {
            case "basics": basics(col); break;
            case "colours": colours(col); break;
            case "shape": shape(col); break;
            case "font": font(col); break;
            case "layout": layout(col); break;
            case "effects": effects(col); break;
            case "motion": motion(col); break;
            case "ring": ring(col); break;
            case "pictures": pictures(col); break;
            case "pointers": pointers(col); break;
            case "sounds": sounds(col); break;
            default: share(col); break;
        }
        JPanel wrap = new Tracking(new BorderLayout());
        wrap.add(col, BorderLayout.NORTH);
        scroll = Look.scroll(wrap);
        scroll.setBorder(null);
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        content.add(scroll, BorderLayout.CENTER);
        content.revalidate(); content.repaint();
        SwingUtilities.invokeLater(() -> { deepInvalidate(content); content.revalidate(); content.repaint(); });
        final int k = keep;
        SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(k));
    }

    /** A panel that is always as wide as the scroll pane showing it, so wrapped text never runs off the edge. */
    static final class Tracking extends JPanel implements Scrollable {
        Tracking(LayoutManager lm) { super(lm); setOpaque(false); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(40, r.height - 40); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    // ---- change handling -------------------------------------------------------------------------------------

    /**
     * Called after every edit. The edit is remembered for Undo, the live preview gets the new theme at once (at most about ten times a second while
     * something is being dragged, and always once more when the dragging stops), and the small preview and notes follow a moment later.
     */
    void changed() {
        hist.record(snap(), System.currentTimeMillis());
        dirty = saved == null || !hist.current().equals(saved);
        refreshTitle();
        long now = System.currentTimeMillis();
        if (now - lastPush >= 110) { lastPush = now; pushPreview(); }
        else {
            if (pushTimer == null) { pushTimer = new javax.swing.Timer(110, e -> { lastPush = System.currentTimeMillis(); pushPreview(); }); pushTimer.setRepeats(false); }
            pushTimer.restart();
        }
        if (syncTimer == null) { syncTimer = new javax.swing.Timer(250, e -> buildPreviewColumn()); syncTimer.setRepeats(false); }
        syncTimer.restart();
    }

    /** Writes the theme where the live preview window is watching. */
    void pushPreview() {
        try {
            Path dir = work.resolve("themes").resolve("preview");
            Files.createDirectories(dir);
            Set<String> keep = new HashSet<>();
            Files.write(dir.resolve("theme.json"), model.json().getBytes(StandardCharsets.UTF_8));
            keep.add("theme.json");
            for (Map.Entry<String, byte[]> e : model.files.entrySet()) {
                Path f = dir.resolve(e.getKey()).normalize();
                if (!f.startsWith(dir)) continue;
                Files.createDirectories(f.getParent());
                if (!Files.exists(f) || !Arrays.equals(Files.readAllBytes(f), e.getValue())) Files.write(f, e.getValue());
                keep.add(e.getKey());
            }
            try (java.util.stream.Stream<Path> st = Files.walk(dir)) {
                for (Path p : (Iterable<Path>) st::iterator) if (Files.isRegularFile(p) && !keep.contains(dir.relativize(p).toString().replace('\\', '/'))) Files.delete(p);
            }
            Skin s = Skin.parse(model.json(), model.files::get, "preview");
            Files.write(work.resolve("active.txt"), s.id.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) { /* the next change tries again */ }
    }

    private final Deque<String> cmds = new ArrayDeque<>();

    /** Sends the live preview a command. They are numbered and kept in a short list so two sent close together both arrive. */
    void command(String c) {
        try {
            cmds.add((++cmdSeq) + " " + c);
            while (cmds.size() > 12) cmds.removeFirst();
            Path f = work.resolve("cmd.txt");
            Files.write(f, (String.join("\n", cmds) + "\n").getBytes(StandardCharsets.UTF_8));
            Files.setLastModifiedTime(f, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis() + cmdSeq));
        } catch (Exception e) { /* ignore */ }
    }

    boolean liveRunning() { return live != null && live.isAlive(); }

    void startLive() {
        if (liveRunning()) return;
        try {
            pushPreview();
            cmds.clear();
            String jar = Paths.get(ThemeMaker.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
            String java = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
            ProcessBuilder pb = new ProcessBuilder(java, "-Xmx1g", "-cp", jar, "app.achievementtracker.desktop.ThemePreview", work.toString());
            pb.redirectErrorStream(true);
            pb.redirectOutput(work.resolve("preview.log").toFile());
            live = pb.start();
            if (editMode) command("pick on");
        } catch (Exception e) { say("The live preview could not start: " + e.getMessage()); }
    }

    void quit() {
        if (dirty && JOptionPane.showConfirmDialog(frame, "This theme has changes that are not saved. Close anyway?", "Theme Maker", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        if (liveRunning()) live.destroy();
        frame.dispose();
        System.exit(0);
    }

    // ---- click a part of the live preview to edit it ------------------------------------------------------------

    /** Polls for a click the live preview has reported (pick.txt: the part's name and a stamp). */
    private void startPickWatch() {
        pickTimer = new javax.swing.Timer(150, e -> {
            try {
                Path f = work.resolve("pick.txt");
                if (!Files.exists(f)) return;
                String[] p = new String(Files.readAllBytes(f), StandardCharsets.UTF_8).trim().split("\t");
                long stamp = p.length > 1 ? Long.parseLong(p[1]) : 0;
                if (stamp == pickSeen) return;
                pickSeen = stamp;
                pick(p[0]);
            } catch (Exception x) { /* try again */ }
        });
        pickTimer.start();
    }

    /** The part of the preview called `role` was clicked: show its settings. */
    void pick(String role) {
        PickMap.Target t = PickMap.of(role);
        if (t == null) return;
        frame.toFront();
        focus(t);
    }

    /** Opens the section that holds a part's settings, scrolls to the first of its rows and makes them flash. */
    void focus(final PickMap.Target t) {
        if (!t.section.equals(section)) { section = t.section; refreshAll(); }
        final javax.swing.Timer later = new javax.swing.Timer(140, null);
        later.setRepeats(false);
        later.addActionListener(e -> {
            JPanel first = null;
            int n = 0;
            for (String p : t.paths) {
                List<FlashRow> rs = rowsByPath.get(p);
                if (rs == null) continue;
                for (FlashRow r : rs) { r.flash(); if (first == null) first = r; if (++n >= 7) break; }
                if (n >= 7) break;
            }
            if (first != null) first.scrollRectToVisible(new Rectangle(0, -30, Math.max(1, first.getWidth()), first.getHeight() + 90));
            if (first == null && layoutBox != null && t.section.equals("layout")) layoutBox.repaint();
            toast("Editing: " + t.name);
        });
        later.start();
    }

    private JLabel toastLabel;
    private javax.swing.Timer toastTimer;

    void toast(String s) {
        if (title == null) return;
        title.setText(s);
        if (toastTimer != null) toastTimer.stop();
        toastTimer = new javax.swing.Timer(2600, e -> refreshTitle());
        toastTimer.setRepeats(false);
        toastTimer.start();
    }

    JPanel layoutBox;

    // ---- the column at the right: a small preview, the live window controls and the notes -------------------

    private static final String[] PAGE_NAMES = {"Profile", "Extras", "Levels", "Stats", "Library", "Other", "Social", "Settings"};
    private final int[] pageSel = {0}, cbSel = {0};

    void buildPreviewColumn() {
        previewBox.removeAll();
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setOpaque(false);
        Skin sk = model.skin();
        JPanel pc = card("Preview", "A quick picture of the colours, shapes and where the menu sits.");
        ThemeGallery g = new ThemeGallery(Collections.singletonList(ThemeGallery.Item.of(sk, ThemeMath.DEF_ACCENT)), 0, null);
        g.setAlignmentX(Component.LEFT_ALIGNMENT);
        pc.add(g);
        col.add(pc);

        JPanel lc = card("Live preview", "The real Achievement Tracker window with pretend games, wearing your theme. It follows every change you make, even while you drag a slider.");
        JPanel btns = new JPanel(new Dialogs.Wrap(8, 3));
        btns.setOpaque(false);
        btns.setAlignmentX(Component.LEFT_ALIGNMENT);
        btns.add(Look.button(liveRunning() ? "Preview is open" : "Open live preview", !liveRunning(), e -> { startLive(); SwingUtilities.invokeLater(this::buildPreviewColumn); }));
        btns.add(Look.button("Play start-up", false, e -> { startLive(); command("play"); }));
        btns.add(Look.button("Show a pop-up card", false, e -> { startLive(); command("dialog"); }));
        lc.add(btns);
        lc.add(Look.label("When you click the preview", 12, Look.muted, false));
        final int[] mode = {editMode ? 0 : 1};
        JComponent modes = Dialogs.chips(new String[]{"Edit the part", "Try it out"}, mode, i -> { editMode = i == 0; startLive(); command(editMode ? "pick on" : "pick off"); });
        modes.setAlignmentX(Component.LEFT_ALIGNMENT);
        lc.add(modes);
        if (model.str("layout.sidebar", "left").equals("radial") && !editMode) lc.add(Look.wrapped("Round menu: click the half circle at the bottom of the preview to open it. It folds again when the pointer moves away.", 12, Look.muted));
        lc.add(Look.wrapped(editMode ? "Point at a part of the preview and click it: its settings open here and flash. Choose Try it out to use the preview like the real program." : "The preview works like the real program: click through pages, open pop-ups and the round menu, play the start-up.", 12, Look.muted));
        lc.add(Look.label("Show page", 12, Look.muted, false));
        JComponent pages = Dialogs.chips(PAGE_NAMES, pageSel, i -> { startLive(); command("page " + Arrange.NAV_IDS[i]); });
        pages.setAlignmentX(Component.LEFT_ALIGNMENT);
        lc.add(pages);
        lc.add(Look.label("Colour-blind view", 12, Look.muted, false));
        final String[] cbs = {"off", "red-green", "blue-yellow"};
        JComponent cbChips = Dialogs.chips(new String[]{"Off", "Red-green", "Blue-yellow"}, cbSel, i -> { startLive(); command("cb " + cbs[i]); });
        cbChips.setAlignmentX(Component.LEFT_ALIGNMENT);
        lc.add(cbChips);
        col.add(lc);

        JPanel nc = card("Notes", "Anything the program would ignore or complain about shows here.");
        if (sk.problems.isEmpty()) { JLabel ok = Look.label("No problems found.", 13, Look.muted, false); ok.setAlignmentX(Component.LEFT_ALIGNMENT); nc.add(ok); }
        else for (String p : sk.problems) { JComponent w = Look.wrapped(p, 12, 0xE0A030); w.setAlignmentX(Component.LEFT_ALIGNMENT); nc.add(w); }
        col.add(nc);
        JPanel wrap = new Tracking(new BorderLayout());
        wrap.add(col, BorderLayout.NORTH);
        JScrollPane sp = Look.scroll(wrap);
        sp.setBorder(null);
        sp.getViewport().setOpaque(false);
        sp.setOpaque(false);
        previewBox.add(sp, BorderLayout.CENTER);
        previewBox.revalidate(); previewBox.repaint();
        SwingUtilities.invokeLater(() -> { deepInvalidate(previewBox); previewBox.revalidate(); previewBox.repaint(); });
    }

    /** Wrapping rows work out their height from their width, which is only known after the first layout: measure again. */
    static void deepInvalidate(Container c) { c.invalidate(); for (Component k : c.getComponents()) if (k instanceof Container) deepInvalidate((Container) k); }

    // ---- building blocks -------------------------------------------------------------------------------------

    JPanel card(String heading, String blurb) {
        JPanel c = new Look.Card(new BorderLayout(), 14);
        JPanel in = new JPanel();
        in.setLayout(new BoxLayout(in, BoxLayout.Y_AXIS));
        in.setOpaque(false);
        JLabel h = Look.label(heading, 15, Look.text, true);
        h.setAlignmentX(Component.LEFT_ALIGNMENT);
        in.add(h);
        if (blurb != null && !blurb.isEmpty()) { JComponent b = Look.wrapped(blurb, 12, Look.muted); b.setAlignmentX(Component.LEFT_ALIGNMENT); in.add(b); }
        in.add(Box.createVerticalStrut(8));
        c.add(in, BorderLayout.CENTER);
        c.putClientProperty("in", in);
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0), c.getBorder()));
        return new CardHolder(c, in);
    }

    /** A card whose add() puts things in its content area. */
    static final class CardHolder extends JPanel {
        private final JPanel in;
        CardHolder(JPanel card, JPanel in) { super(new BorderLayout()); this.in = in; setOpaque(false); super.add(card, BorderLayout.CENTER); setAlignmentX(Component.LEFT_ALIGNMENT); setMaximumSize(new Dimension(900, Integer.MAX_VALUE)); }
        @Override public Component add(Component c) { if (c instanceof JComponent) ((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT); return in.add(c); }
    }

    /** One settings row. It can flash to show the person where a part they clicked in the preview is edited. */
    static final class FlashRow extends JPanel {
        private float glow;
        private javax.swing.Timer fade;
        FlashRow(LayoutManager lm) { super(lm); }
        void flash() {
            glow = 1f;
            if (fade != null) fade.stop();
            final long t0 = System.currentTimeMillis();
            fade = new javax.swing.Timer(30, e -> {
                long t = System.currentTimeMillis() - t0;
                glow = t > 1800 ? 0f : (float) (0.5 + 0.5 * Math.cos(t / 1800.0 * Math.PI * 4)) * (1f - t / 1800f);
                repaint();
                if (t > 1800) ((javax.swing.Timer) e.getSource()).stop();
            });
            fade.start();
        }
        float glow() { return glow; }
        @Override public void paint(Graphics g0) {
            super.paint(g0);
            if (glow <= 0.01f) return;
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            Color a = Look.c(Look.acc);
            g.setColor(new Color(a.getRed(), a.getGreen(), a.getBlue(), Math.round(70 * glow)));
            g.fillRoundRect(-4, 1, getWidth() + 8, getHeight() - 2, 12, 12);
            g.setColor(new Color(a.getRed(), a.getGreen(), a.getBlue(), Math.round(255 * Math.min(1f, glow * 1.2f))));
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(-4, 1, getWidth() + 7, getHeight() - 3, 12, 12);
            g.dispose();
        }
    }

    /** Remembers that this row edits this theme key, so a click in the preview can find it. Returns the row. */
    JPanel reg(String path, JPanel r) {
        if (r instanceof FlashRow) rowsByPath.computeIfAbsent(path, k -> new ArrayList<>()).add((FlashRow) r);
        return r;
    }

    JPanel row(String label, JComponent comp) {
        JPanel r = new FlashRow(new BorderLayout(10, 0));
        r.setOpaque(false);
        r.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        JLabel l = Look.label(label, 13, Look.text, false);
        l.setPreferredSize(new Dimension(Math.round(170 * Look.scale), l.getPreferredSize().height));
        l.setVerticalAlignment(SwingConstants.TOP);
        r.add(l, BorderLayout.WEST);
        r.add(comp instanceof JButton ? Dialogs.left(comp) : comp, BorderLayout.CENTER);
        r.setAlignmentX(Component.LEFT_ALIGNMENT);
        return r;
    }

    /** Pill buttons for a text value. A value equal to `def` is left out of the theme. */
    JPanel chipRow(JPanel to, String label, final String path, String[] shown, final String[] values, final String def) { return chipRow(to, label, path, shown, values, def, null); }

    JPanel chipRow(JPanel to, String label, final String path, String[] shown, final String[] values, final String def, final Runnable after) {
        final int[] sel = {0};
        String cur = model.str(path, def);
        for (int i = 0; i < values.length; i++) if (values[i].equals(cur)) sel[0] = i;
        JComponent c = Dialogs.chips(shown, sel, i -> { model.set(path, values[i].equals(def) ? null : values[i]); changed(); if (after != null) after.run(); });
        JPanel r = reg(path, row(label, c));
        to.add(r);
        return r;
    }

    void chipRow(JPanel to, String label, String path, String[] values, String def) { chipRow(to, label, path, values, values, def); }

    void colour(JPanel to, final String label, final String path, final Color fallback) {
        final JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        final Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            holder.removeAll();
            String v = model.str(path, "");
            Color cur = ThemeMath.isHex(v) ? Look.c(v) : null;
            holder.add(Dialogs.colourRow(cur, fallback, "Built-in colour", cur == null ? "Choose..." : "Change...", e -> {
                final Object before = model.get(path);
                Color p = liveColour(label, cur != null ? cur : fallback, fallback, c -> { model.set(path, hex(c)); changed(); });
                if (p == null) { model.set(path, before); changed(); }
                else { model.set(path, hex(p)); changed(); }
                draw[0].run();
            }, e -> { model.set(path, null); changed(); draw[0].run(); }), BorderLayout.CENTER);
            holder.revalidate(); holder.repaint();
        };
        draw[0].run();
        to.add(reg(path, row(label, holder)));
    }

    static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }

    /**
     * The colour picker as a card in this window. While it is open every change of colour is handed to `live` (about fifteen times a second),
     * so the live preview changes colour as the picker is dragged. Returns the colour chosen, or null when cancelled (the caller puts the old one back).
     */
    Color liveColour(String title, Color initial, Color reset, final java.util.function.Consumer<Color> live) {
        final Sheet sh = new Sheet(frame, title);
        final Color start = initial == null ? Color.WHITE : initial;
        final ColourPicker cp = new ColourPicker(start);
        final Color[] out = {null};
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(cp, BorderLayout.CENTER);
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bt.setOpaque(false);
        bt.add(Look.button("Reset", false, e -> cp.setColor(reset == null ? start : reset)));
        bt.add(Look.button("Cancel", false, e -> sh.dispose()));
        bt.add(Look.button("OK", true, e -> { out[0] = cp.getColor(); sh.dispose(); }));
        root.add(bt, BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(440, 470);
        final Color[] last = {start};
        javax.swing.Timer t = new javax.swing.Timer(65, e -> { Color c = cp.getColor(); if (!c.equals(last[0])) { last[0] = c; live.accept(c); } });
        t.start();
        sh.setVisible(true);
        t.stop();
        return out[0];
    }

    JSpinner spinner(String path, int min, int max, int def, int step) {
        int cur = (int) Math.round(model.num(path, def));
        final JSpinner sp = new JSpinner(new SpinnerNumberModel(Math.max(min, Math.min(max, cur)), min, max, step));
        return sp;
    }

    void number(JPanel to, String label, final String path, int min, int max, int def, String unit) {
        final JSpinner sp = spinner(path, min, max, def, 1);
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        p.setOpaque(false);
        p.add(Stepper.of(sp));
        if (unit != null && !unit.isEmpty()) p.add(Look.label(unit, 13, Look.muted, false));
        sp.addChangeListener(e -> { int v = ((Number) sp.getValue()).intValue(); model.set(path, v == def ? null : (Object) (long) v); changed(); });
        to.add(reg(path, row(label, p)));
    }

    /** A slider that shows its value. The theme stores value/factor (for example 150 -> 1.5). */
    void slider(JPanel to, String label, final String path, int min, int max, int def, final double factor, final String unit) {
        int cur = (int) Math.round(model.num(path, def / factor) * factor);
        final JLabel val = Look.label(cur + unit, 13, Look.muted, false);
        val.setPreferredSize(new Dimension(Math.round(60 * Look.scale), val.getPreferredSize().height));
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        p.add(new Look.Slider(min, max, cur, v -> {
            val.setText(v + unit);
            model.set(path, v == def ? null : (Object) (factor == 1 ? (Object) (long) v : (Object) (v / factor)));
            changed();
        }), BorderLayout.CENTER);
        p.add(val, BorderLayout.EAST);
        to.add(reg(path, row(label, p)));
    }

    void toggle(JPanel to, String label, String text, final String path, final boolean def) {
        final JCheckBox c = new JCheckBox(text, model.bool(path, def));
        Glyphs.switchStyle(c);
        c.setOpaque(false);
        c.setForeground(Look.c(Look.text));
        c.addActionListener(e -> { model.set(path, c.isSelected() == def ? null : (Object) c.isSelected()); changed(); });
        to.add(reg(path, row(label, c)));
    }

    void text(JPanel to, String label, final String path, int cols, String hint) {
        final JTextField f = Look.field(model.str(path, ""), cols, false);
        if (hint != null) f.setToolTipText(hint);
        f.getDocument().addDocumentListener(new DocumentListener() {
            void go() { model.set(path, f.getText().trim().isEmpty() ? null : f.getText()); changed(); }
            @Override public void insertUpdate(DocumentEvent e) { go(); }
            @Override public void removeUpdate(DocumentEvent e) { go(); }
            @Override public void changedUpdate(DocumentEvent e) { go(); }
        });
        to.add(reg(path, row(label, f)));
    }

    private static final Map<String, Integer> FALL = new HashMap<>();

    Color fallback(String key) {
        ThemeMath.Theme t = ThemeMath.theme(model.str("base", "dark"), new String[]{"", "", ""}, true);
        int acc = ThemeMath.accent(ThemeMath.DEF_ACCENT, t);
        switch (key) {
            case "bg": return Look.c(t.bg);
            case "side": return Look.c(ThemeMath.mix(t.bg, 0x000000, t.light ? 0.06 : 0.28));
            case "card": return Look.c(t.card);
            case "text": return Look.c(t.text);
            case "muted": return Look.c(t.muted);
            case "line": case "border": case "buttonBorder": return Look.c(t.line);
            case "chip": case "field": case "hover": return Look.c(t.chip);
            case "track": return Look.c(t.track);
            case "accent": case "selection": case "brandFill": case "tick": return Look.c(acc);
            case "onAccent": case "onSelection": case "onBrand": return Look.c(ThemeMath.onAccent(acc));
            case "good": return Look.c(0x4caf50);
            case "bad": return Look.c(0xe5534b);
            case "warn": return Look.c(0xe0a030);
            default: return Look.c(t.text);
        }
    }

    // ---- sections --------------------------------------------------------------------------------------------

    void basics(JPanel col) {
        JPanel c = card("About the theme", "The name shows in the program's theme list. Everything you leave alone keeps the built-in look, so a theme can be tiny.");
        text(c, "Name", "name", 24, null);
        text(c, "Author", "author", 24, null);
        text(c, "Short description", "description", 40, null);
        chipRow(c, "Light or dark base", "base", new String[]{"Dark", "Light"}, new String[]{"dark", "light"}, "dark");
        toggle(c, "Accent", "Keep this accent even if the person picked another", "colors.accentLocked", false);
        col.add(c);
    }

    void colours(JPanel col) {
        String[][][] groups = {
            {{"Main colours", "The colours of the page, side menu, cards and text."}, {"bg", "Page"}, {"side", "Side menu"}, {"card", "Cards and panels"}, {"text", "Text"}, {"muted", "Quiet text"}, {"line", "Lines and card edges"}, {"accent", "Accent"}, {"onAccent", "Text on the accent"}},
            {{"Good, bad and warning", "Used for prices, hearts, ratings and status marks."}, {"good", "Good"}, {"bad", "Bad"}, {"warn", "Warning"}},
            {{"Buttons and boxes", "Small things you click or type in."}, {"chip", "Button"}, {"onChip", "Text on a button"}, {"hover", "Button under the mouse"}, {"buttonBorder", "Button edge"}, {"field", "Text box"}, {"onField", "Text in a box"}, {"track", "Empty part of a bar"}, {"tick", "Tick mark"}, {"selection", "Selected item"}, {"onSelection", "Text on the selected item"}, {"border", "Frame colour"}},
            {{"Windows and taskbar", "For themes that imitate a desktop or have a title bar."}, {"onTitle", "Title bar text"}, {"taskbar", "Taskbar"}, {"brandFill", "Start button"}, {"onBrand", "Text on the Start button"}, {"tooltip", "Tooltip"}, {"onTooltip", "Tooltip text"}, {"desktop", "Desktop behind the window"}, {"windowBorder", "Window edge"}}};
        for (String[][] g : groups) {
            JPanel c = card(g[0][0], g[0][1]);
            for (int i = 1; i < g.length; i++) colour(c, g[i][1], "colors." + g[i][0], fallback(g[i][0]));
            col.add(c);
        }
        JPanel st = card("Game status dots", "The small dot on each Steam card.");
        colour(st, "Backlog", "colors.status.BACKLOG", Look.c(0x8a94a6));
        colour(st, "Active", "colors.status.ACTIVE", Look.c(0x4cc9b0));
        colour(st, "Idle", "colors.status.IDLE", Look.c(0xe0a030));
        colour(st, "Completed", "colors.status.COMPLETED", Look.c(0x6aa9ff));
        col.add(st);
    }

    void shape(JPanel col) {
        JPanel c = card("Panels and cards", "How the boxes of the program look.");
        slider(c, "Corner roundness", "shape.radius", 0, 300, 100, 100.0, "%");
        chipRow(c, "Frame", "shape.frame", new String[]{"round", "line", "double", "bevel", "win95", "none"}, "round");
        number(c, "Border width", "shape.borderWidth", 0, 6, 1, "px");
        number(c, "Shadow across", "shape.shadow.x", 0, 24, 0, "px");
        number(c, "Shadow down", "shape.shadow.y", 0, 24, 0, "px");
        colour(c, "Shadow colour", "shape.shadow.color", Look.c(0x000000));
        chipRow(c, "Card frame", "cards.frame", new String[]{"same", "round", "line", "double", "bevel", "win95", "sunken", "none"}, new String[]{"", "round", "line", "double", "bevel", "win95", "sunken", "none"}, "");
        col.add(c);
        JPanel b = card("Buttons and controls", null);
        chipRow(b, "Buttons", "shape.buttons", new String[]{"flat", "bevel", "win95", "gradient", "shadow", "outline", "text"}, "flat");
        text(b, "Button text format", "shape.buttonFormat", 12, "For example < %s >  (%s is the button's own text)");
        text(b, "Close button text", "shape.closeLabel", 6, null);
        chipRow(b, "Chosen menu item", "shape.nav", new String[]{"pill", "bar", "invert", "marker", "select"}, "pill");
        toggle(b, "Menu lines", "A thin line between menu buttons", "shape.navDividers", false);
        chipRow(b, "Progress bars", "shape.bars", new String[]{"round", "square", "blocks"}, "round");
        chipRow(b, "Text boxes", "shape.fields", new String[]{"line", "sunken"}, "line");
        chipRow(b, "Scroll bars", "shape.scrollbars", new String[]{"thin", "classic"}, "thin");
        col.add(b);
        JPanel w = card("Windows and title bars", null);
        chipRow(w, "Pop-up card header", "shape.titlebar", new String[]{"plain", "bar", "double", "gradient"}, "plain");
        chipRow(w, "Main window header", "shape.header", new String[]{"plain", "titlebar"}, "plain");
        chipRow(w, "Title bar direction", "shape.titleDirection", new String[]{"horizontal", "vertical"}, "horizontal");
        chipRow(w, "Side menu frame", "shape.sideFrame", new String[]{"none", "sunken", "raised"}, "none");
        chipRow(w, "Bottom bar", "shape.statusStyle", new String[]{"plain", "taskbar"}, "plain");
        chipRow(w, "Program name", "shape.brandStyle", new String[]{"text", "button"}, "text");
        toggle(w, "Menu in Start", "Pages only in the Start menu (no side menu)", "shape.navInStart", false);
        chipRow(w, "Window on desktop", "shape.window", new String[]{"none", "raised", "line"}, "none");
        number(w, "Window edge width", "shape.windowBorderWidth", 1, 8, 3, "px");
        toggle(w, "Own title bar", "Hide the system title bar and draw the theme's own", "shape.frameless", false);
        col.add(w);
        JPanel g = card("Gradients", "Two to eight colours, from the first to the last.");
        gradient(g, "Title bar", "shape.titleGradient");
        gradient(g, "Side menu", "shape.sideGradient");
        gradient(g, "Taskbar", "shape.taskbarGradient");
        col.add(g);
    }

    /** A list of colours (2 to 8) as swatches with add and remove buttons. */
    void gradient(JPanel to, final String label, final String path) {
        final JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        final Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            holder.removeAll();
            final List<String> cols = new ArrayList<>();
            Object o = model.get(path);
            if (o instanceof List) for (Object x : (List<?>) o) cols.add(x.toString());
            JPanel p = new JPanel(new Dialogs.Wrap(6, 3));
            p.setOpaque(false);
            for (int i = 0; i < cols.size(); i++) {
                final int ix = i;
                final Color cc = ThemeMath.isHex(cols.get(i)) ? Look.c(cols.get(i)) : Color.GRAY;
                JButton sw = new JButton() {
                    @Override protected void paintComponent(Graphics g0) { Graphics2D g = (Graphics2D) g0.create(); Look.aa(g); g.setColor(cc); g.fillOval(2, 2, getWidth() - 4, getHeight() - 4); g.setColor(Look.c(Look.muted)); g.setStroke(new BasicStroke(1.5f)); g.drawOval(2, 2, getWidth() - 5, getHeight() - 5); g.dispose(); }
                };
                sw.setPreferredSize(new Dimension(32, 32)); sw.setContentAreaFilled(false); sw.setBorderPainted(false); sw.setFocusPainted(false);
                sw.setToolTipText("Change this colour");
                sw.addActionListener(e -> {
                    final String was = cols.get(ix);
                    Color pk = liveColour(label, cc, null, c -> { cols.set(ix, hex(c)); store(path, cols); });
                    cols.set(ix, pk == null ? was : hex(pk));
                    store(path, cols);
                    draw[0].run();
                });
                p.add(sw);
            }
            if (cols.size() < 8) p.add(Look.button("+ Colour", false, e -> { cols.add(cols.isEmpty() ? "#2a3a5a" : cols.get(cols.size() - 1)); store(path, cols); draw[0].run(); }));
            if (!cols.isEmpty()) p.add(Look.button("Remove last", false, e -> { cols.remove(cols.size() - 1); store(path, cols); draw[0].run(); }));
            holder.add(p, BorderLayout.CENTER);
            holder.revalidate(); holder.repaint();
        };
        draw[0].run();
        to.add(reg(path, row(label, holder)));
    }

    private void store(String path, List<String> cols) { model.set(path, cols.size() >= 2 ? new ArrayList<Object>(cols) : (cols.isEmpty() ? null : new ArrayList<Object>(cols))); changed(); }

    void font(JPanel col) {
        JPanel c = card("Text", "Fonts come from the person's computer, so list a few in order of preference.");
        text(c, "Font names", "font.family", 30, "Separate with commas, for example Tahoma, Segoe UI");
        slider(c, "Size", "font.scale", 60, 180, 100, 100.0, "%");
        chipRow(c, "Letters", "font.case", new String[]{"As typed", "UPPER CASE", "lower case"}, new String[]{"none", "upper", "lower"}, "none");
        slider(c, "Letter spacing", "font.tracking", -10, 50, 0, 100.0, "");
        toggle(c, "Crisp text", "No smoothing (for pixel fonts)", "font.crisp", false);
        toggle(c, "Bold", "Bold text stays bold (turn off for fonts with no bold)", "font.bold", true);
        chipRow(c, "Text cursor", "font.caret", new String[]{"line", "block", "underscore"}, "line");
        col.add(c);
        JPanel f = card("A font file", "A .ttf or .otf kept inside the theme (4 MB at most). Check the font's licence allows sharing it.");
        fileRow(f, "Font file", "font.file", "assets/font", new String[]{"ttf", "otf"}, false, 0);
        col.add(f);
    }

    static final String[] REGIONS = Arrange.REGIONS;

    void layout(JPanel col) {
        JPanel c = card("Where things sit", "Move the side menu and the bars.");
        chipRow(c, "Side menu", "layout.sidebar", new String[]{"left", "right", "top", "bottom", "radial"}, new String[]{"left", "right", "top", "bottom", "radial"}, "left", () -> { showSection(); buildPreviewColumn(); });
        chipRow(c, "Top bar", "layout.header", new String[]{"top", "bottom"}, "top");
        chipRow(c, "Status bar", "layout.statusBar", new String[]{"top", "bottom"}, "bottom");
        number(c, "Side menu width", "layout.sidebarWidth", 0, 420, 0, "px (0 = as built)");
        number(c, "Gap between buttons", "layout.gap", 0, 40, 0, "px (0 = as built)");
        JPanel p = card("Arrange the parts", "Drag a label to another area, or to another place in the same area, to move it. The window's areas follow where you put the side menu. Parts dropped in Hidden are not shown.");
        final LayoutModel lm = LayoutModel.of(model);
        final LayoutDiagram dg = new LayoutDiagram(lm, model.str("layout.sidebar", "left"), () -> { lm.write(model); changed(); });
        dg.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(dg);
        p.add(Box.createVerticalStrut(8));
        p.add(Look.button("Back to the built-in arrangement", false, e -> { lm.reset(); lm.write(model); changed(); refreshAll(); }));
        if (model.str("layout.sidebar", "left").equals("radial"))
            p.add(Look.wrapped("With the round menu the program places the menu itself and puts the level card at the bottom left, so the side menu areas are not used.", 12, Look.muted));
        col.add(p);
        col.add(c);
    }

    private static String Json(Object v) { return app.achievementtracker.core.Json.str(app.achievementtracker.core.Json.map(v).get("in"), ""); }

    void effects(JPanel col) {
        JPanel c = card("Cards", "Let the background show through.");
        slider(c, "Panel opacity", "cards.opacity", 0, 100, 100, 100.0, "%");
        slider(c, "Game card opacity", "cards.gameOpacity", 0, 100, 100, 100.0, "%");
        col.add(c);
        JPanel e = card("Screen effects", "Drawn over everything.");
        slider(e, "Scanlines", "effects.scanlines", 0, 100, 0, 100.0, "%");
        number(e, "Scanline gap", "effects.scanlineGap", 2, 8, 2, "px");
        slider(e, "Dark corners", "effects.vignette", 0, 100, 0, 100.0, "%");
        slider(e, "Flicker", "effects.flicker", 0, 20, 0, 100.0, "%");
        slider(e, "Rolling band", "effects.roll", 0, 100, 0, 100.0, "%");
        col.add(e);
    }

    void motion(JPanel col) {
        JPanel c = card("Page changes", null);
        chipRow(c, "Page change", "motion.pages", new String[]{"fade", "wipe", "rotate", "none"}, "fade");
        number(c, "Speed", "motion.pageMs", 0, 2000, 0, "ms (0 = as built)");
        String[] on = {"splash", "scroll", "intro", "confetti", "effects", "hover"};
        String[] nm = {"Opening splash", "Smooth scrolling", "Opening intro", "Confetti and level-ups", "Screen effects", "Hover effects"};
        for (int i = 0; i < on.length; i++) {
            final String key = "motion." + on[i];
            final int[] sel = {!model.has(key) ? 0 : model.bool(key, true) ? 1 : 2};
            c.add(row(nm[i], Dialogs.chips(new String[]{"Built-in", "On", "Off"}, sel, k -> { model.set(key, k == 0 ? null : (Object) (k == 1)); changed(); })));
        }
        col.add(c);
        JPanel s = card("Start-up animation", "Plays full screen when the program opens.");
        chipRow(s, "Animation", "motion.startup", new String[]{"Built-in", "Boot log", "Summit", "Card table", "Title screen", "Glitch"}, new String[]{"", "boot", "summit", "cards", "title", "glitch"}, "");
        s.add(row("", Look.button("Play it in the preview", false, e -> { startLive(); command("play"); })));
        toggle(s, "Beep", "A beep when the boot log ends (uses the theme's ping sound)", "motion.bootBeep", false);
        final JTextArea ta = new JTextArea(String.join("\n", lines(model.get("motion.bootLines"))), 6, 40);
        ta.setBackground(Look.c(Look.chip)); ta.setForeground(Look.c(Look.text)); ta.setCaretColor(Look.c(Look.text)); ta.setFont(Look.f(13, false));
        ta.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        ta.getDocument().addDocumentListener(new DocumentListener() {
            void go() { List<Object> l = new ArrayList<>(); for (String x : ta.getText().split("\n")) if (!x.trim().isEmpty() && l.size() < 14) l.add(x); model.set("motion.bootLines", l.isEmpty() ? null : l); changed(); }
            @Override public void insertUpdate(DocumentEvent e) { go(); }
            @Override public void removeUpdate(DocumentEvent e) { go(); }
            @Override public void changedUpdate(DocumentEvent e) { go(); }
        });
        s.add(row("Boot log lines", ta));
        s.add(Look.wrapped("One line per row, up to 14. {ver} becomes the program version. Leave empty for the built-in lines.", 12, Look.muted));
        col.add(s);
    }

    private static List<String> lines(Object o) { List<String> l = new ArrayList<>(); if (o instanceof List) for (Object x : (List<?>) o) l.add(String.valueOf(x)); return l; }

    void ring(JPanel col) {
        JPanel c = card("Level ring", "The round level bar on Profile and Levels. Leave on built-in to keep the normal look.");
        String[] rv = new String[Rings.NAMES.length + 1], rs = new String[rv.length];
        rv[0] = ""; rs[0] = "Built-in";
        for (int i = 0; i < Rings.NAMES.length; i++) { rv[i + 1] = Rings.NAMES[i]; rs[i + 1] = Rings.NAMES[i]; }
        chipRow(c, "Style", "ring.style", rs, rv, "");
        number(c, "Thickness", "ring.thickness", 0, 26, 0, "px (0 = as built)");
        number(c, "Size", "ring.size", 0, 220, 0, "px (0 = as built)");
        number(c, "Segments", "ring.segments", 8, 120, 40, "(segmented style)");
        toggle(c, "Glow", "A soft glow round the filled part", "ring.glow", false);
        chipRow(c, "Fill colour", "ring.fill", new String[]{"built-in", "text", "accent", "muted"}, new String[]{"", "text", "accent", "muted"}, "");
        chipRow(c, "Empty part colour", "ring.track", new String[]{"built-in", "text", "accent", "muted"}, new String[]{"", "text", "accent", "muted"}, "");
        col.add(c);
    }

    void pictures(JPanel col) {
        JPanel c = card("Backgrounds", "PNG, JPEG or GIF pictures, 4 MB at most each. Pictures with see-through parts work best.");
        fileRow(c, "Window background", "assets.background", "assets/background", new String[]{"png", "jpg", "jpeg", "gif"}, true, 0);
        chipRow(c, "Fitting", "assets.backgroundMode", new String[]{"cover", "tile", "stretch"}, "cover");
        slider(c, "Background strength", "assets.backgroundAlpha", 0, 100, 100, 100.0, "%");
        fileRow(c, "Side menu picture", "assets.sidebar", "assets/sidebar", new String[]{"png", "jpg", "jpeg"}, true, 0);
        fileRow(c, "Overlay over everything", "assets.overlay", "assets/overlay", new String[]{"png"}, true, 0);
        chipRow(c, "Overlay fitting", "assets.overlayMode", new String[]{"tile", "stretch"}, "tile");
        slider(c, "Overlay strength", "assets.overlayAlpha", 0, 100, 100, 100.0, "%");
        col.add(c);
        JPanel k = card("Cards", null);
        fileRow(k, "Picture inside panels", "assets.cardBackground", "assets/card-bg", new String[]{"png", "jpg", "jpeg"}, true, 0);
        chipRow(k, "Fitting", "assets.cardBackgroundMode", new String[]{"cover", "tile", "stretch"}, "cover");
        slider(k, "Strength", "assets.cardBackgroundAlpha", 0, 100, 100, 100.0, "%");
        fileRow(k, "Game card with no picture", "assets.cardFallback", "assets/card-fallback", new String[]{"png", "jpg", "jpeg"}, true, 0);
        fileRow(k, "Frame over game cards", "assets.cardFrame", "assets/card-frame", new String[]{"png"}, true, 0);
        col.add(k);
        JPanel l = card("Logo and icons", null);
        fileRow(l, "Logo (replaces the name)", "assets.logo", "assets/logo", new String[]{"png"}, true, 0);
        fileRow(l, "Start button icon", "assets.startIcon", "assets/start", new String[]{"png"}, true, 0);
        for (String n : Arrange.NAV_IDS) fileRow(l, "Menu icon: " + n, "assets.navIcons." + n, "assets/nav-" + n, new String[]{"png"}, true, 0);
        col.add(l);
        JPanel t = card("Level emblems", "One picture for each of the ten level titles, from the first to the last.");
        for (int i = 0; i < 10; i++) fileRow(t, "Title " + (i + 1), "assets.titleIcons." + i, "assets/title-" + i, new String[]{"png"}, true, 0);
        col.add(t);
    }

    void pointers(JPanel col) {
        JPanel c = card("Mouse pointers", "A small PNG (128 pixels at most) for each kind of pointer. Leave one empty to keep the system's pointer.");
        String[] nice = {"Normal arrow", "Hand (on buttons)", "Text cursor", "Move", "Busy", "Resize left-right", "Resize up-down", "Resize diagonal \\", "Resize diagonal /"};
        for (int i = 0; i < Skin.CURSOR_KINDS.length; i++) fileRow(c, nice[i], "assets.cursors." + Skin.CURSOR_KINDS[i], "assets/cursor-" + Skin.CURSOR_KINDS[i], new String[]{"png", "gif"}, true, 128);
        chipRow(c, "Recolour pointers", "assets.cursorTint", new String[]{"Keep colours", "Text colour", "Accent", "Quiet text"}, new String[]{"", "text", "accent", "muted"}, "");
        col.add(c);
    }

    void sounds(JPanel col) {
        JPanel c = card("Sounds", "Short WAV files (4 MB at most). Each one replaces a built-in sound.");
        String[][] k = {{"ping", "Ping (a new achievement)"}, {"finish", "Game finished"}, {"level", "Level up"}, {"prestige", "Prestige"}};
        for (String[] s : k) fileRow(c, s[1], "assets.sounds." + s[0], "assets/" + s[0], new String[]{"wav"}, false, 0);
        col.add(c);
    }

    void share(JPanel col) {
        JPanel c = card("Save and share", "Save while you work, then export a package to give to someone. Importing a theme is safe: themes are data and never run anything.");
        JPanel b = new JPanel(new Dialogs.Wrap(8, 4));
        b.setOpaque(false);
        b.add(Look.button("Save...", true, e -> save()));
        b.add(Look.button("Export package (.attheme)...", false, e -> exportPackage()));
        b.add(Look.button("Save just theme.json...", false, e -> saveJson()));
        b.add(Look.button("Copy share code", false, e -> copyCode()));
        b.add(Look.button("Paste share code", false, e -> pasteCode()));
        b.add(Look.button("Save a template with every key...", false, e -> saveTemplate()));
        c.add(b);
        c.add(Look.wrapped("To use a theme in Achievement Tracker: Settings > Appearance > Themes > Import file (or Import code).", 12, Look.muted));
        col.add(c);
        JPanel j = card("theme.json", "Exactly what is saved.");
        JTextArea ta = new JTextArea(model.json());
        ta.setEditable(false); ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12)); ta.setBackground(Look.c(Look.chip)); ta.setForeground(Look.c(Look.text));
        ta.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        j.add(ta);
        col.add(j);
    }

    // ---- picture, font and sound slots -----------------------------------------------------------------------

    /** A file the theme keeps inside itself: shows what is chosen, with Choose and Remove. */
    void fileRow(JPanel to, String label, final String path, final String base, final String[] exts, final boolean picture, final int maxPx) {
        final JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        final Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            holder.removeAll();
            final String cur = model.str(path, "");
            final byte[] data = cur.isEmpty() ? null : model.files.get(cur);
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            p.setOpaque(false);
            if (picture && data != null) p.add(thumb(data));
            String what = cur.isEmpty() ? "Built-in" : data == null ? "Missing: " + cur : cur.substring(cur.lastIndexOf('/') + 1);
            p.add(Look.button(cur.isEmpty() ? "Choose..." : "Change...", false, e -> {
                Path f = pick("Choose a file", exts, false);
                if (f == null) return;
                try {
                    byte[] b = Files.readAllBytes(f);
                    if (b.length > Skin.MAX_ASSET) { say("That file is bigger than 4 MB."); return; }
                    String ext = f.getFileName().toString().replaceAll(".*\\.", "").toLowerCase(Locale.ROOT);
                    if (picture) {
                        BufferedImage im = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(b));
                        if (im == null) { say("That picture could not be read."); return; }
                        if (maxPx > 0 && (im.getWidth() > maxPx || im.getHeight() > maxPx)) { say("That picture is bigger than " + maxPx + " pixels."); return; }
                    }
                    String old = model.str(path, "");
                    String np = base + "." + ext;
                    if (!old.isEmpty() && !old.equals(np)) model.files.remove(old);
                    model.files.put(np, b);
                    model.set(path, np);
                    changed(); draw[0].run();
                } catch (Exception ex) { say("Could not read that file: " + ex.getMessage()); }
            }));
            if (!cur.isEmpty()) p.add(Look.button("Remove", false, e -> { model.files.remove(cur); model.set(path, null); changed(); draw[0].run(); }));
            if (!picture && data != null && cur.toLowerCase(Locale.ROOT).endsWith(".wav")) p.add(Look.button("Play", false, e -> playWav(data)));
            p.add(Look.label(what, 12, Look.muted, false));
            holder.add(p, BorderLayout.CENTER);
            holder.revalidate(); holder.repaint();
        };
        draw[0].run();
        to.add(reg(path, row(label, holder)));
    }

    private JComponent thumb(byte[] data) {
        try {
            final BufferedImage im = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(data));
            final int s = 40;
            return new JComponent() {
                @Override public Dimension getPreferredSize() { return new Dimension(s, s); }
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.setColor(Look.c(Look.chip)); g.fillRoundRect(0, 0, s, s, 8, 8);
                    if (im != null) { double k = Math.min((s - 4.0) / im.getWidth(), (s - 4.0) / im.getHeight()); int w = (int) (im.getWidth() * k), h = (int) (im.getHeight() * k); g.drawImage(im, (s - w) / 2, (s - h) / 2, w, h, null); }
                    g.dispose();
                }
            };
        } catch (Exception e) { return new JLabel(); }
    }

    private void playWav(byte[] b) {
        try {
            javax.sound.sampled.Clip c = javax.sound.sampled.AudioSystem.getClip();
            c.open(javax.sound.sampled.AudioSystem.getAudioInputStream(new java.io.ByteArrayInputStream(b)));
            c.start();
        } catch (Exception e) { say("That sound could not be played: " + e.getMessage()); }
    }

    Path pick(String title, String[] exts, boolean save) {
        FileDialog d = new FileDialog(frame, title, save ? FileDialog.SAVE : FileDialog.LOAD);
        if (!save && exts != null) d.setFilenameFilter((dir, name) -> { String n = name.toLowerCase(Locale.ROOT); for (String e : exts) if (n.endsWith("." + e)) return true; return false; });
        d.setVisible(true);
        if (d.getFile() == null) return null;
        return Paths.get(d.getDirectory(), d.getFile());
    }

    // ---- file actions ----------------------------------------------------------------------------------------

    boolean askDiscard() { return !dirty || JOptionPane.showConfirmDialog(frame, "Throw away the changes to this theme?", "Theme Maker", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION; }

    void startNew() { if (!askDiscard()) return; load(new ThemeModel(), true); }

    void open() {
        if (!askDiscard()) return;
        Path p = pick("Open a theme (.attheme, .json or theme.json)", new String[]{"attheme", "zip", "json"}, false);
        if (p == null) return;
        try {
            if (p.getFileName().toString().equals("theme.json")) p = p.getParent();
            load(ThemeModel.open(p), true);
        } catch (Exception e) { say("That theme could not be opened: " + e.getMessage()); }
    }

    void startFromBuiltIn() {
        if (!askDiscard()) return;
        Skins.dir = null;
        Skins.refresh();
        List<Skin> all = Skins.all();
        String[] names = new String[all.size()];
        for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
        Object pick = JOptionPane.showInputDialog(frame, "Copy which theme to start from?", "Theme Maker", JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
        if (pick == null) return;
        for (Skin s : all) if (s.name.equals(pick)) { load(ThemeModel.fromBuiltIn(s), false); return; }
    }

    void save() {
        Path p = pick("Save the theme (a folder with theme.json is made)", null, true);
        if (p == null) return;
        try {
            if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".attheme")) model.savePackage(p);
            else if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")) model.saveJson(p);
            else model.saveFolder(p);
            model.origin = p.toString(); markSaved(); say("Saved to " + p);
        } catch (Exception e) { say("Could not save: " + e.getMessage()); }
    }

    void saveJson() {
        Path p = pick("Save theme.json", null, true);
        if (p == null) return;
        try { model.saveJson(p.getFileName().toString().endsWith(".json") ? p : p.resolveSibling(p.getFileName() + ".json")); say("Saved."); } catch (Exception e) { say("Could not save: " + e.getMessage()); }
    }

    void exportPackage() {
        Path p = pick("Export a package (.attheme)", null, true);
        if (p == null) return;
        if (!p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".attheme")) p = p.resolveSibling(p.getFileName() + ".attheme");
        try { model.savePackage(p); say("Exported to " + p); } catch (Exception e) { say("Could not export: " + e.getMessage()); }
    }

    void saveTemplate() {
        Path p = pick("Save the template", null, true);
        if (p == null) return;
        try { Files.write(p, Skins.template().getBytes(StandardCharsets.UTF_8)); say("Saved."); } catch (Exception e) { say("Could not save: " + e.getMessage()); }
    }

    void copyCode() {
        String c = model.shareCode();
        if (c == null) { say("This theme uses pictures, fonts or sounds, which do not fit in a share code. Use Export package instead."); return; }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(c), null);
        say("The share code is copied (" + c.length() + " characters).");
    }

    void pasteCode() {
        if (!askDiscard()) return;
        try {
            String c = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
            load(ThemeModel.fromCode(c), false);
        } catch (Exception e) { say("Could not use the code: " + e.getMessage()); }
    }
}
