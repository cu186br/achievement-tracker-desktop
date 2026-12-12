package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;

/**
 * A pop-up that lives inside the main window instead of opening a second window: the page dims and a card appears
 * in the middle. It behaves like a modal dialog (setVisible(true) returns when it is closed), so the screens that used
 * dialogs keep working the same way. Also: message(), confirm() and saveFile() for the small questions.
 */
final class Sheet {
    private static final java.util.List<Sheet> OPEN = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** True while any card is open. */
    static boolean any() { return !OPEN.isEmpty(); }

    /** Where the newest open card is, in the layered pane (null when none is open). */
    static Rectangle topBounds() { return OPEN.isEmpty() ? null : OPEN.get(OPEN.size() - 1).card.getBounds(); }

    /** Closes every open card (the guided tour does this when it moves on). */
    static void closeAll() { for (Sheet s : OPEN) s.dispose(); }

    private final JFrame frame;
    private final String title;
    private final JPanel scrim;
    private JComponent shown;          // the scrim, or a colour-blind filter around it
    private final JPanel card;
    private final JPanel body = new JPanel(new BorderLayout());
    private Container content;
    private int w = 600, h = 400;
    private Runnable onClose;
    private JPanel bar;
    private SecondaryLoop loop;
    private boolean open, closed;
    private final ComponentListener follow = new ComponentAdapter() {
        @Override public void componentResized(ComponentEvent e) { layout(); }
    };

    Sheet(JFrame frame, String title) {
        this.frame = frame;
        this.title = title == null ? "" : title;
        scrim = new JPanel(null) {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(new Color(0, 0, 0, 150));
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        scrim.setOpaque(false);
        scrim.addMouseListener(new MouseAdapter() { });            // clicks on the dimmed page do nothing
        scrim.addMouseMotionListener(new MouseMotionAdapter() { });
        card = new JPanel(new BorderLayout()) {
            @Override public void paint(Graphics g0) {                // rounded corners: everything inside is clipped to the rounded shape
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int dx = Look.shadowX(), dy = Look.shadowY();
                if ((dx > 0 || dy > 0) && Look.skin != null) {
                    g.setColor(Look.c(Look.skin.shadowColor != null ? Look.skin.shadowColor : 0x000000));
                    g.fill(new Look.RR(dx, dy, getWidth() - dx, getHeight() - dy, 20, 20));
                }
                g.clip(new Look.RR(0, 0, getWidth() - dx, getHeight() - dy, 20, 20));
                super.paint(g);
                g.dispose();
                Graphics2D b = (Graphics2D) g0.create();
                Look.aa(b);
                Look.windowFrame(b, getWidth(), getHeight(), 20);
                b.dispose();
            }
        };
        card.setBackground(Look.c(Look.bg));
        card.setBorder(BorderFactory.createEmptyBorder(0, 0, Look.shadowY(), Look.shadowX()));

        final boolean grad = Look.skin != null && ("gradient".equals(Look.skin.titlebar) && Look.skin.titleGradient != null);
        bar = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g0) {
                if (grad) { Graphics2D g = (Graphics2D) g0.create(); Look.titleFill(g, getWidth(), getHeight()); g.dispose(); }
                else super.paintComponent(g0);
            }
        };
        bar.setOpaque(!grad);
        bar.setBackground(Look.c(Look.side));
        bar.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 10));
        boolean tb = Look.skin != null && ("bar".equals(Look.skin.titlebar) || grad);
        if (tb && !grad) bar.setBackground(Look.c(Look.acc));
        bar.add(Look.label(this.title, 14, grad && Look.skin.onTitle != null ? Look.skin.onTitle : tb ? Look.onAcc : Look.text, true), BorderLayout.WEST);
        String cl = Look.skin != null && !Look.skin.closeLabel.isEmpty() ? Look.skin.closeLabel : "Close";
        JComponent closeBtn = Look.button(cl, false, e -> userClose());
        if (!cl.equals("Close")) { JPanel cw = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0)); cw.setOpaque(false); cw.add(closeBtn); bar.add(cw, BorderLayout.EAST); }
        else bar.add(closeBtn, BorderLayout.EAST);
        card.add(bar, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        scrim.add(card);
        scrim.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        scrim.getActionMap().put("close", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { userClose(); } });
        setContentPane(new JPanel(new BorderLayout()));
    }

    // ---- the parts of JDialog the screens use ----------------------------------------------------

    void setContentPane(Container c) {
        content = c;
        body.removeAll();
        body.add(c, BorderLayout.CENTER);
    }

    Container getContentPane() { return content; }
    void add(Component c, Object where) { content.add(c, where); }
    void setSize(int width, int height) { w = width; h = height; layout(); }
    void setMinimumSize(Dimension d) { }
    /** Hides the title and Close strip along the top (for screens that have their own Close button; Escape still closes). */
    void noTitleBar() { bar.setVisible(false); }
    void setLocationRelativeTo(Component c) { }
    /** Runs when the person closes it with the Close button or Escape (not when the screen closes it itself). */
    void onClose(Runnable r) { onClose = r; }

    private void userClose() {
        if (onClose != null) onClose.run();
        dispose();
    }

    private void layout() {
        JLayeredPane lp = frame.getLayeredPane();
        (shown == null ? scrim : shown).setBounds(0, 0, lp.getWidth(), lp.getHeight());
        int cw = Math.min(w, Math.max(300, lp.getWidth() - 40)), ch = Math.min(h, Math.max(200, lp.getHeight() - 40));
        card.setBounds((lp.getWidth() - cw) / 2, (lp.getHeight() - ch) / 2, cw, ch);
        card.revalidate();
        scrim.repaint();
    }

    /** Shows the card and waits until it is closed. */
    void setVisible(boolean on) {
        if (!on) { dispose(); return; }
        if (open) return;
        open = true;
        OPEN.add(this);
        JLayeredPane lp = frame.getLayeredPane();
        shown = Daltonize.wrap(scrim, Look.cb);
        lp.add(shown, JLayeredPane.MODAL_LAYER, 0);          // position 0 = on top, so a card opened from another card is the one in front
        lp.addComponentListener(follow);
        layout();
        scrim.requestFocusInWindow();
        loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        if (!closed) loop.enter();
    }

    void dispose() {
        if (closed) return;
        closed = true;
        OPEN.remove(this);
        JLayeredPane lp = frame.getLayeredPane();
        lp.removeComponentListener(follow);
        lp.remove(shown == null ? scrim : shown);
        lp.revalidate();
        lp.repaint();
        if (loop != null) loop.exit();
    }

    // ---- small questions ------------------------------------------------------------------------

    private static JTextArea words(String text) {
        JTextArea t = new JTextArea(text);
        t.setEditable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setOpaque(false);
        t.setFont(Look.f(14, false));
        t.setForeground(Look.c(Look.text));
        t.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
        return t;
    }

    /** Height a message needs at this width, measured with the real font so nothing is cut off. */
    private static int heightFor(String text, int width) {
        JTextArea t = words(text);
        javax.swing.text.View v = t.getUI().getRootView(t);
        v.setSize(width - 36 - 8, 0);                      // the box's own padding and the sheet's side margins
        return (int) Math.ceil(v.getPreferredSpan(javax.swing.text.View.Y_AXIS)) + 12 + 120;
    }

    private static JPanel buttonRow(JComponent... bs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        p.setOpaque(false);
        for (JComponent b : bs) p.add(b);
        return p;
    }

    /** A message with an OK button. */
    static void message(Component parent, String text) {
        JFrame f = frameOf(parent);
        if (f == null) { JOptionPane.showMessageDialog(parent, text); return; }
        final Sheet s = new Sheet(f, "Achievement Tracker");
        s.noTitleBar();
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(words(text), BorderLayout.CENTER);
        root.add(buttonRow(Look.button("OK", true, e -> s.dispose())), BorderLayout.SOUTH);
        s.setContentPane(root);
        s.setSize(500, Math.max(150, heightFor(text, 500)));
        s.setVisible(true);
    }

    /** A scrollable list of lines under a heading, with an OK button (used for games that could not be scanned). */
    static void list(Component parent, String title, String intro, java.util.List<String> lines) { listDialog(parent, title, intro, lines, null); }

    /** The same list with a Cancel and a main button: returns true when the main button is picked. */
    static boolean confirmList(Component parent, String title, String intro, java.util.List<String> lines, String yes) { return listDialog(parent, title, intro, lines, yes); }

    /** Shows a card with a list of lines and a Yes button; returns true when the person pressed Yes. */
    private static boolean listDialog(Component parent, String title, String intro, java.util.List<String> lines, String yes) {
        JFrame f = frameOf(parent);
        if (f == null) { JOptionPane.showMessageDialog(parent, intro + "\n" + String.join("\n", lines)); return false; }
        final boolean[] ok = {false};
        final Sheet s = new Sheet(f, title);
        s.noTitleBar();
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.setOpaque(false);
        top.add(Look.label(title, 16, Look.text, true), BorderLayout.NORTH);
        top.add(words(intro), BorderLayout.CENTER);
        root.add(top, BorderLayout.NORTH);
        JPanel rows = new JPanel();
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        rows.setOpaque(false);
        for (String l : lines) {
            JTextArea t = words(l);
            t.setAlignmentX(Component.LEFT_ALIGNMENT);
            rows.add(t);
        }
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(rows, BorderLayout.NORTH);
        final JScrollPane sp = Look.scroll(wrap);
        root.add(sp, BorderLayout.CENTER);
        final String all = String.join("\n", lines);
        JButton copy = Look.button("Copy list", false, e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(all), null));
        if (yes == null) root.add(buttonRow(copy, Look.button("OK", true, e -> s.dispose())), BorderLayout.SOUTH);
        else root.add(buttonRow(copy, Look.button("Not now", false, e -> s.dispose()), Look.button(yes, true, e -> { ok[0] = true; s.dispose(); })), BorderLayout.SOUTH);
        s.setContentPane(root);
        int screenH = Toolkit.getDefaultToolkit().getScreenSize().height;
        s.setSize(Math.round(680 * Look.scale), Math.max(Math.min(560, screenH - 80), Math.min(Math.round(screenH * 0.82f), 240 + lines.size() * 30)));
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> sp.getVerticalScrollBar().setValue(0)));
        s.setVisible(true);
        return ok[0];
    }

    /** A yes/no question. Returns true when the person picks the main button. */
    static boolean confirm(Component parent, String text, String title, String yes) {
        JFrame f = frameOf(parent);
        if (f == null) return JOptionPane.showConfirmDialog(parent, text, title, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
        final Sheet s = new Sheet(f, title);
        s.noTitleBar();
        final boolean[] ok = {false};
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(words(text), BorderLayout.CENTER);
        root.add(buttonRow(Look.button("Cancel", false, e -> s.dispose()), Look.button(yes, true, e -> { ok[0] = true; s.dispose(); })), BorderLayout.SOUTH);
        s.setContentPane(root);
        s.setSize(540, Math.max(160, heightFor(text, 540)));
        s.setVisible(true);
        return ok[0];
    }

    /** Asks for a line of text. Returns null when cancelled. */
    static String ask(Component parent, String title, String text, String initial, String yes) {
        JFrame f = frameOf(parent);
        if (f == null) return JOptionPane.showInputDialog(parent, text, initial);
        final Sheet s = new Sheet(f, title);
        s.noTitleBar();
        final String[] out = {null};
        final JTextField field = Look.field(initial, 24, false);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        JPanel mid = new JPanel(new BorderLayout(0, 8));
        mid.setOpaque(false);
        mid.add(words(text), BorderLayout.NORTH);
        mid.add(field, BorderLayout.CENTER);
        root.add(mid, BorderLayout.NORTH);
        final Runnable ok = () -> { out[0] = field.getText(); s.dispose(); };
        field.addActionListener(e -> ok.run());
        root.add(buttonRow(Look.button("Cancel", false, e -> s.dispose()), Look.button(yes, true, e -> ok.run())), BorderLayout.SOUTH);
        s.setContentPane(root);
        s.setSize(480, Math.max(200, heightFor(text, 480) + Math.round(58 * Look.scale)));          // the wording decides the height; the text box needs its own room under it
        field.setPreferredSize(new Dimension(100, Math.round(38 * Look.scale)));
        SwingUtilities.invokeLater(field::requestFocusInWindow);
        s.setVisible(true);
        return out[0];
    }

    /** Asked when leaving Settings with changes that were not applied. Returns 0 = stay, 1 = apply them, 2 = throw them away. */
    static int unsavedChoice(JFrame f) {
        final Sheet s = new Sheet(f, "Unapplied changes");
        s.noTitleBar();
        final int[] out = {0};
        final String ask = "Some settings were changed but not applied. Apply them before leaving?";
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(words(ask), BorderLayout.CENTER);
        JPanel row = buttonRow(Look.button("Stay here", false, e -> s.dispose()),
            Look.button("Discard", false, e -> { out[0] = 2; s.dispose(); }),
            Look.button("Apply", true, e -> { out[0] = 1; s.dispose(); }));
        root.add(row, BorderLayout.SOUTH);
        s.setContentPane(root);
        int width = Math.max(480, row.getPreferredSize().width + 36 + 24);
        s.setSize(width, Math.max(150, heightFor(ask, width)));
        s.setVisible(true);
        return out[0];
    }

    /** Asks what closing the window should do. Returns 0 = cancel, 1 = keep in tray, 2 = quit; add 10 when "remember" was ticked. */
    static int closeChoice(JFrame f) {
        final Sheet s = new Sheet(f, "Close Achievement Tracker");
        final int[] out = {0};
        final JCheckBox again = new JCheckBox("Remember my choice");
        again.setOpaque(false);
        again.setForeground(Look.c(Look.muted));
        again.setFocusPainted(false);
        final String ask = "Keep it running in the system tray so updates carry on in the background, or close it completely?";
        JPanel mid = new JPanel(new BorderLayout(0, 10));
        mid.setOpaque(false);
        mid.add(words(ask), BorderLayout.CENTER);
        mid.add(again, BorderLayout.SOUTH);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(mid, BorderLayout.CENTER);
        JPanel row = buttonRow(Look.button("Cancel", false, e -> s.dispose()),
            Look.button("Close completely", false, e -> { out[0] = 2; s.dispose(); }),
            Look.button("Minimise to tray", true, e -> { out[0] = 1; s.dispose(); }));
        root.add(row, BorderLayout.SOUTH);
        s.setContentPane(root);
        // sized from what is in it: a theme with a bigger font or wider buttons gets a bigger prompt, so nothing is cut off
        int width = Math.max(560, row.getPreferredSize().width + 36 + 24);
        int height = heightFor(ask, width) + again.getPreferredSize().height + 56;
        s.setSize(width, Math.max(250, height));
        s.setVisible(true);
        return out[0] == 0 ? 0 : out[0] + (again.isSelected() ? 10 : 0);
    }

    /** Asks where to save a file (a folder and a name) and returns it, or null when cancelled. */
    static File saveFile(Component parent, String title, String name) {
        JFrame f = frameOf(parent);
        if (f == null) return null;
        final Sheet s = new Sheet(f, title);
        final File[] out = {null};
        File dl = new File(System.getProperty("user.home"), "Downloads");
        final JTextField folder = Look.field((dl.isDirectory() ? dl : new File(System.getProperty("user.home"))).getAbsolutePath(), 36, false);
        final JTextField file = Look.field(name, 36, false);
        final JLabel msg = Look.label(" ", 12, Look.muted, false);
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 0, 6, 10);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0; c.gridy = 0; form.add(Look.label("Folder", 13, Look.text, false), c);
        c.gridx = 1; c.weightx = 1; form.add(folder, c);
        c.gridx = 0; c.gridy = 1; c.weightx = 0; form.add(Look.label("File name", 13, Look.text, false), c);
        c.gridx = 1; c.weightx = 1; form.add(file, c);
        c.gridx = 1; c.gridy = 2; form.add(msg, c);
        final boolean[] sure = {false};
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(form, BorderLayout.NORTH);
        root.add(buttonRow(Look.button("Cancel", false, e -> s.dispose()), Look.button("Save", true, e -> {
            File dir = new File(folder.getText().trim());
            String nm = file.getText().trim();
            if (nm.isEmpty() || nm.contains("/") || nm.contains("\\")) { msg.setText("Type a file name (no slashes)."); return; }
            if (!dir.isDirectory() && !dir.mkdirs()) { msg.setText("That folder does not exist and could not be made."); return; }
            File target = new File(dir, nm);
            if (target.exists() && !sure[0]) { sure[0] = true; msg.setText("That file exists. Press Save again to replace it."); return; }
            out[0] = target;
            s.dispose();
        })), BorderLayout.SOUTH);
        s.setContentPane(root);
        s.setSize(620, 270);
        s.setVisible(true);
        return out[0];
    }

    /** One colour picker inside the window. Returns the colour, or null if cancelled. */
    static Color pickColour(Component parent, String title, Color initial, Color reset) {
        JFrame f = frameOf(parent);
        final Color[] out = {null};
        final Sheet s = new Sheet(f, title);
        final ColourPicker cp = new ColourPicker(initial == null ? Color.WHITE : initial);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(cp, BorderLayout.CENTER);
        root.add(buttonRow(Look.button("Reset", false, e -> cp.setColor(reset == null ? (initial == null ? Color.WHITE : initial) : reset)), Look.button("Cancel", false, e -> s.dispose()), Look.button("OK", true, e -> { out[0] = cp.getColor(); s.dispose(); })), BorderLayout.SOUTH);
        s.setContentPane(root);
        s.setSize(440, 470);
        s.setVisible(true);
        return out[0];
    }

    static JFrame frameOf(Component c) {
        Window w = c == null ? null : (c instanceof Window ? (Window) c : SwingUtilities.getWindowAncestor(c));
        return w instanceof JFrame ? (JFrame) w : null;
    }
}
