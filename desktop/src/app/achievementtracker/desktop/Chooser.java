package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The program's file picker: the normal chooser plus a "Places" side panel with quick folders (Home, Desktop,
 * Downloads, Documents, drives) and folders you pin yourself. It opens in the details view and remembers the last
 * folder it was used in.
 */
final class Chooser {
    private Chooser() { }

    /** Where the pinned folders are kept; set once at start-up. */
    static Store store;

    private static final String PINS = "fav_dirs", LAST = "pick_last";

    static List<String> pins() {
        List<String> out = new ArrayList<>();
        if (store == null) return out;
        for (String s : store.pref(PINS, "").split("\n")) if (!s.trim().isEmpty() && !out.contains(s.trim())) out.add(s.trim());
        return out;
    }

    private static void savePins(List<String> l) { if (store != null) store.setPref(PINS, String.join("\n", l)); }

    static JFileChooser make() {
        final JFileChooser c = new JFileChooser() {
            @Override public void approveSelection() {
                File d = getCurrentDirectory();
                if (store != null && d != null) store.setPref(LAST, d.getAbsolutePath());
                super.approveSelection();
            }
        };
        try {
            String last = store == null ? "" : store.pref(LAST, "");
            if (!last.isEmpty() && new File(last).isDirectory()) c.setCurrentDirectory(new File(last));
        } catch (RuntimeException e) { /* the default folder is fine */ }
        try {
            Action details = c.getActionMap().get("viewTypeDetails");
            if (details != null) details.actionPerformed(new java.awt.event.ActionEvent(c, java.awt.event.ActionEvent.ACTION_PERFORMED, "viewTypeDetails"));
        } catch (RuntimeException e) { /* the list view is fine */ }
        c.setAccessory(places(c));
        paint(c);
        history(c);
        c.setPreferredSize(new Dimension(900, 560));
        return c;
    }

    /**
     * The mouse's Back and Forward buttons (and Alt+Left / Alt+Right) move through the folders visited in this window, like in Explorer:
     * Back returns to the folder you came from, Forward returns again to the one you went back from.
     */
    private static void history(final JFileChooser c) {
        final java.util.ArrayDeque<File> back = new java.util.ArrayDeque<>(), fwd = new java.util.ArrayDeque<>();
        final File[] cur = {c.getCurrentDirectory()};
        final boolean[] moving = {false};
        c.addPropertyChangeListener(JFileChooser.DIRECTORY_CHANGED_PROPERTY, e -> {
            File now = c.getCurrentDirectory();
            if (moving[0] || now == null || now.equals(cur[0])) { cur[0] = now; return; }
            if (cur[0] != null) back.push(cur[0]);
            fwd.clear();
            cur[0] = now;
        });
        final Runnable goBack = () -> {
            if (back.isEmpty()) return;
            fwd.push(cur[0]); cur[0] = back.pop();
            moving[0] = true; c.setCurrentDirectory(cur[0]); moving[0] = false;
        };
        final Runnable goFwd = () -> {
            if (fwd.isEmpty()) return;
            back.push(cur[0]); cur[0] = fwd.pop();
            moving[0] = true; c.setCurrentDirectory(cur[0]); moving[0] = false;
        };
        final java.awt.event.AWTEventListener mouse = ev -> {
            if (!(ev instanceof java.awt.event.MouseEvent) || ev.getID() != java.awt.event.MouseEvent.MOUSE_PRESSED) return;
            java.awt.event.MouseEvent m = (java.awt.event.MouseEvent) ev;
            if (!(m.getSource() instanceof Component) || !SwingUtilities.isDescendingFrom((Component) m.getSource(), c)) return;
            if (m.getButton() == 4) { goBack.run(); m.consume(); }
            else if (m.getButton() == 5) { goFwd.run(); m.consume(); }
        };
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(mouse, java.awt.AWTEvent.MOUSE_EVENT_MASK);
        c.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && !c.isShowing()) java.awt.Toolkit.getDefaultToolkit().removeAWTEventListener(mouse);
        });
        c.registerKeyboardAction(e -> goBack.run(), KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, java.awt.event.InputEvent.ALT_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        c.registerKeyboardAction(e -> goFwd.run(), KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, java.awt.event.InputEvent.ALT_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    /** The file list's empty space is white by default; give every scroll area and list the theme's field colour. */
    private static void paint(Component k) {
        final Color bg = Look.c(Look.fieldBg());
        if (k instanceof JScrollPane) {
            JScrollPane sp = (JScrollPane) k;
            sp.getViewport().setBackground(bg);
            sp.setBackground(bg);
        }
        if (k instanceof JTable) { JTable t = (JTable) k; t.setFillsViewportHeight(true); t.setBackground(bg); }
        if (k instanceof JList && !(k instanceof JComboBox)) k.setBackground(bg);
        if (k instanceof Container) for (Component ch : ((Container) k).getComponents()) paint(ch);
    }

    private static JComponent places(final JFileChooser c) {
        final Color fg = Look.c(Look.text), dim = Look.c(Look.muted), bg = Look.c(Look.fieldBg()), accent = Look.c(Look.acc);
        final DefaultListModel<String> model = new DefaultListModel<>();   // "P|path" is pinned, "Q|path" is a quick place, "H|text" a heading
        final JList<String> list = new JList<>(model);
        list.setBackground(bg);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(-1);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                String s = String.valueOf(v);
                String kind = s.substring(0, 1), val = s.substring(2);
                JLabel lab = (JLabel) super.getListCellRendererComponent(l, val, i, false, false);
                lab.setOpaque(true);
                lab.setBackground(bg);
                if (kind.equals("H")) {
                    lab.setFont(Look.f(11f, true));
                    lab.setForeground(dim);
                    lab.setText(val.toUpperCase(java.util.Locale.ROOT));
                    lab.setBorder(BorderFactory.createEmptyBorder(i == 0 ? 4 : 12, 8, 3, 8));
                    return lab;
                }
                File f = new File(val);
                String name = f.getName().isEmpty() ? val : f.getName();
                if (kind.equals("Q") && val.equals(System.getProperty("user.home"))) name = "Home";
                boolean here = c.getCurrentDirectory() != null && c.getCurrentDirectory().getAbsoluteFile().equals(f.getAbsoluteFile());
                lab.setText((kind.equals("P") ? "★  " : "▸  ") + name);
                lab.setToolTipText(val);
                lab.setFont(Look.safe(Look.f(13f, here), lab.getText()));
                lab.setForeground(here ? accent : (f.exists() ? fg : dim));
                lab.setBackground(sel ? Look.c(Look.selBg) : bg);
                if (sel) lab.setForeground(Look.c(Look.selFg));
                lab.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 8));
                return lab;
            }
        });
        final JButton pin = Look.button("Pin", true, null);
        final JButton unpin = Look.button("Unpin", false, null);
        final Runnable fill = () -> {
            model.clear();
            List<String> pins = pins();
            model.addElement("H|Pinned");
            if (pins.isEmpty()) model.addElement("H|(none yet)");
            for (String p : pins) model.addElement("P|" + p);
            model.addElement("H|Places");
            String home = System.getProperty("user.home");
            List<String> q = new ArrayList<>();
            q.add(home);
            for (String n : new String[]{"Desktop", "Downloads", "Documents", "Games"}) { File d = new File(home, n); if (d.isDirectory()) q.add(d.getAbsolutePath()); }
            for (File r : File.listRoots()) q.add(r.getAbsolutePath());
            for (String p : q) model.addElement("Q|" + p);
            File cur = c.getCurrentDirectory();
            boolean pinned = cur != null && pins.contains(cur.getAbsolutePath());
            pin.setText(pinned ? "Pinned" : "Pin");
            pin.setToolTipText(pinned ? "This folder is pinned" : "Pin this folder to the list");
            pin.setEnabled(cur != null && !pinned);
            unpin.setEnabled(pins.size() > 0);
        };
        fill.run();
        c.addPropertyChangeListener(JFileChooser.DIRECTORY_CHANGED_PROPERTY, e -> { fill.run(); list.repaint(); });
        list.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            String s = list.getSelectedValue();
            if (s == null || s.charAt(0) == 'H') return;
            File f = new File(s.substring(2));
            if (f.isDirectory()) c.setCurrentDirectory(f);
            list.clearSelection();
        });
        pin.addActionListener(e -> {
            File cur = c.getCurrentDirectory();
            if (cur == null) return;
            List<String> p = pins();
            if (!p.contains(cur.getAbsolutePath())) p.add(cur.getAbsolutePath());
            savePins(p);
            fill.run();
        });
        unpin.addActionListener(e -> {
            // removes the current folder if it is pinned, otherwise asks which one
            List<String> p = pins();
            File cur = c.getCurrentDirectory();
            if (cur != null && p.remove(cur.getAbsolutePath())) { savePins(p); fill.run(); list.repaint(); return; }
            if (p.isEmpty()) return;
            Object pick = JOptionPane.showInputDialog(c, "Unpin which folder?", "Unpin", JOptionPane.PLAIN_MESSAGE, null, p.toArray(), p.get(0));
            if (pick != null) { p.remove(String.valueOf(pick)); savePins(p); fill.run(); list.repaint(); }
        });
        JLabel title = Look.label("Places", 15f, Look.text, true);
        title.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 0));
        JScrollPane sp = new JScrollPane(list);
        sp.setBorder(BorderFactory.createLineBorder(Look.c(Look.line)));
        sp.getViewport().setBackground(bg);
        JPanel buttons = new JPanel(new GridLayout(1, 2, 6, 0));
        buttons.setOpaque(false);
        buttons.add(pin);
        buttons.add(unpin);
        JPanel box = new JPanel(new BorderLayout(0, 6));
        box.setOpaque(false);
        box.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));
        box.add(title, BorderLayout.NORTH);
        box.add(sp, BorderLayout.CENTER);
        box.add(buttons, BorderLayout.SOUTH);
        box.setPreferredSize(new Dimension(230, 300));
        return box;
    }
}
