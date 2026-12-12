package app.achievementtracker.desktop;

import app.achievementtracker.core.History;
import app.achievementtracker.core.OtherGames;
import app.achievementtracker.core.OtherGames.Entry;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** The Other games page: games from outside Steam, with playtime counted while their program runs, or added by hand. */
final class OtherPanel extends JPanel {
    /** Ids of the games running right now (set by the watcher in DesktopApp). */
    static volatile Set<String> playing = Collections.emptySet();

    private final Ctx ctx;

    OtherPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    void rebuild() {
        removeAll();
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));

        Look.Card head = new Look.Card(new BorderLayout(16, 0), 16);
        head.setAlignmentX(LEFT_ALIGNMENT);
        JPanel words = new JPanel();
        words.setOpaque(false);
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        JLabel t = Look.label("Games outside Steam", 16, Look.text, true);
        t.setAlignmentX(LEFT_ALIGNMENT);
        words.add(t);
        words.add(Box.createVerticalStrut(4));
        JComponent how = Look.wrapped("Add a game and choose its program (.exe). While the tracker is open and that program is running, its time is counted here and added to your hours. You can also add time by hand for games you played without the tracker open.", 12, Look.muted);
        how.setAlignmentX(LEFT_ALIGNMENT);
        words.add(how);
        head.add(words, BorderLayout.CENTER);
        JPanel addHost = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        addHost.setOpaque(false);
        addHost.add(Look.button("Add a game", true, e -> edit(null)));
        head.add(addHost, BorderLayout.EAST);
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, head.getPreferredSize().height));
        col.add(head);
        col.add(Box.createVerticalStrut(14));

        List<Entry> list = OtherGames.all(ctx.store());
        OtherGames.sort(list);
        if (list.isEmpty()) {
            JComponent none = Look.wrapped("No games yet. Press Add a game to start.", 13, Look.muted);
            none.setAlignmentX(LEFT_ALIGNMENT);
            col.add(none);
        }
        for (Entry e : list) {
            col.add(row(e));
            col.add(Box.createVerticalStrut(10));
        }
        add(Look.scroll(ProfilePanel.wrapTop(col)), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private JComponent row(final Entry e) {
        Look.Card c = new Look.Card(new BorderLayout(16, 0), 14);
        c.setAlignmentX(LEFT_ALIGNMENT);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        boolean now = playing.contains(e.id);
        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.setAlignmentX(LEFT_ALIGNMENT);
        top.add(Look.label(e.name, 15, Look.text, true), BorderLayout.WEST);
        if (now) { JPanel tag = new JPanel(new BorderLayout()); tag.setOpaque(false); tag.add(Look.label("Playing now", 12, Look.acc, true), BorderLayout.CENTER); top.add(tag, BorderLayout.CENTER); }
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, top.getPreferredSize().height));
        left.add(top);
        left.add(Box.createVerticalStrut(3));
        String last = e.lastPlayed > 0 ? "last played " + History.label(Math.floorDiv(e.lastPlayed, 86400L)) : "not played yet";
        JLabel info = Look.label(OtherGames.hoursText(e.seconds) + "   •   " + last, 12, Look.muted, false);
        info.setAlignmentX(LEFT_ALIGNMENT);
        left.add(info);
        JLabel prog = Look.label(e.exe.isEmpty() ? "Time added by hand" : "Watching for " + e.exe, 11, Look.muted, false);
        prog.setAlignmentX(LEFT_ALIGNMENT);
        left.add(prog);
        c.add(left, BorderLayout.CENTER);
        JPanel bs = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        bs.setOpaque(false);
        bs.add(Look.button("Add time", false, x -> addTime(e)));
        bs.add(Look.button("Edit", false, x -> edit(e)));
        bs.add(Look.button("Remove", false, x -> {
            if (Sheet.confirm(ctx.frame(), "Remove " + e.name + " and its " + OtherGames.hoursText(e.seconds) + "?", "Remove game", "Remove")) {
                OtherGames.remove(ctx.store(), e.id);
                ctx.changed();
            }
        }));
        c.add(bs, BorderLayout.EAST);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        return c;
    }

    private static double parseHours(String s) {
        s = s.trim().replace(',', '.');
        if (s.isEmpty()) return 0;
        if (s.contains(":")) {                                    // 1:30 means an hour and a half
            String[] p = s.split(":");
            boolean neg = p[0].startsWith("-");
            double h = Math.abs(Double.parseDouble(p[0].isEmpty() || p[0].equals("-") ? "0" : p[0])) + Double.parseDouble(p[1].isEmpty() ? "0" : p[1]) / 60.0;
            return neg ? -h : h;
        }
        return Double.parseDouble(s);
    }

    private void addTime(final Entry e) {
        final Sheet sh = new Sheet(ctx.frame(), "Add time");
        final JTextField hrs = Look.field("", 10, false);
        final JLabel msg = Look.label(" ", 12, Look.muted, false);
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(left(Look.label(e.name, 15, Look.text, true)));
        form.add(Box.createVerticalStrut(10));
        form.add(left(Look.label("Hours to add (1.5 or 1:30; use a minus to take time off)", 12, Look.muted, false)));
        form.add(Box.createVerticalStrut(4));
        form.add(left(hrs));
        form.add(Box.createVerticalStrut(6));
        form.add(left(msg));
        JPanel root = frame(form);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        bb.add(Look.button("Cancel", false, x -> sh.dispose()));
        Runnable go = () -> {
            double h;
            try { h = parseHours(hrs.getText()); } catch (RuntimeException ex) { msg.setText("Type hours like 1.5 or 1:30."); return; }
            if (h == 0) { msg.setText("Type an amount above zero."); return; }
            List<Entry> all = OtherGames.all(ctx.store());
            for (Entry x : all) if (x.id.equals(e.id)) {
                x.seconds = Math.max(0, x.seconds + Math.round(h * 3600));
                if (h > 0) x.lastPlayed = ctx.now() / 1000;
            }
            OtherGames.save(ctx.store(), all);
            sh.dispose();
            ctx.changed();
        };
        bb.add(Look.button("Add", true, x -> go.run()));
        hrs.addActionListener(x -> go.run());
        root.add(bb, BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(480, 290);
        SwingUtilities.invokeLater(hrs::requestFocusInWindow);
        sh.setVisible(true);
    }

    private static JComponent left(JComponent c) { c.setAlignmentX(LEFT_ALIGNMENT); return c; }

    private static JPanel frame(JComponent form) {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(form, BorderLayout.NORTH);
        return root;
    }

    /** Add a game (e == null) or change one. */
    private void edit(final Entry e) {
        final Sheet sh = new Sheet(ctx.frame(), e == null ? "Add a game" : "Edit game");
        final JTextField name = Look.field(e == null ? "" : e.name, 10, false);
        final JTextField exe = Look.field(e == null ? "" : e.exe, 10, false);
        final JTextField hrs = Look.field(e == null ? "0" : String.format(java.util.Locale.US, "%.2f", e.seconds / 3600.0), 10, false);
        final JLabel msg = Look.label(" ", 12, Look.muted, false);
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(left(Look.label("Game name", 12, Look.muted, false)));
        form.add(Box.createVerticalStrut(4));
        form.add(left(name));
        form.add(Box.createVerticalStrut(12));
        form.add(left(Look.label("Program to watch for (optional, for automatic counting)", 12, Look.muted, false)));
        form.add(Box.createVerticalStrut(4));
        JPanel pr = new JPanel(new BorderLayout(8, 0));
        pr.setOpaque(false);
        pr.add(exe, BorderLayout.CENTER);
        pr.add(Look.button("Browse", false, x -> {
            JFileChooser fc = Chooser.make();
            fc.setDialogTitle("Choose the game's program");
            if (fc.showOpenDialog(ctx.frame()) == JFileChooser.APPROVE_OPTION) {
                File f = fc.getSelectedFile();
                exe.setText(OtherGames.exeName(f.getName()));
                if (name.getText().trim().isEmpty()) {
                    String n = f.getName();
                    int dot = n.lastIndexOf('.');
                    name.setText(dot > 0 ? n.substring(0, dot) : n);
                }
            }
        }), BorderLayout.EAST);
        form.add(left(pr));
        form.add(Box.createVerticalStrut(12));
        form.add(left(Look.label(e == null ? "Hours already played (optional)" : "Total hours played", 12, Look.muted, false)));
        form.add(Box.createVerticalStrut(4));
        form.add(left(hrs));
        form.add(Box.createVerticalStrut(8));
        form.add(left(msg));
        JPanel root = frame(form);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        bb.add(Look.button("Cancel", false, x -> sh.dispose()));
        bb.add(Look.button(e == null ? "Add" : "Save", true, x -> {
            String n = name.getText().trim();
            if (n.isEmpty()) { msg.setText("Give the game a name."); return; }
            double h;
            try { h = hrs.getText().trim().isEmpty() ? 0 : parseHours(hrs.getText()); } catch (RuntimeException ex) { msg.setText("Type hours like 12.5 or 12:30."); return; }
            if (h < 0) { msg.setText("Hours cannot be below zero."); return; }
            if (e == null) {
                OtherGames.add(ctx.store(), n, exe.getText(), 0, ctx.now() / 1000);
                List<Entry> all = OtherGames.all(ctx.store());
                all.get(all.size() - 1).seconds = Math.round(h * 3600);
                OtherGames.save(ctx.store(), all);
            } else {
                List<Entry> all = OtherGames.all(ctx.store());
                for (Entry y : all) if (y.id.equals(e.id)) { y.name = n; y.exe = OtherGames.exeName(exe.getText()); y.seconds = Math.round(h * 3600); }
                OtherGames.save(ctx.store(), all);
            }
            sh.dispose();
            ctx.changed();
        }));
        root.add(bb, BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(560, 430);
        SwingUtilities.invokeLater(name::requestFocusInWindow);
        sh.setVisible(true);
    }
}
