package app.achievementtracker.desktop;

import app.achievementtracker.core.Badges;
import app.achievementtracker.core.Metrics;
import app.achievementtracker.core.Showcase;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** The pop-up windows: badge details and editor, showcase editor, appearance, saving the profile picture. */
final class Dialogs {
    private Dialogs() { }

    private static Sheet dialog(Ctx ctx, String title, int w, int h) {
        Sheet d = new Sheet(ctx.frame(), title);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(18, 18, 14, 18));
        d.setContentPane(root);
        d.setSize(Math.round(w * Math.max(1f, Look.scale)), Math.round(h * Math.max(1f, Look.scale)));
        return d;
    }

    private static JPanel buttons(JComponent... bs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        p.setOpaque(false);
        for (JComponent b : bs) p.add(b);
        return p;
    }

    private static JLabel hint(String t) { return Look.label(t, 11, Look.muted, false); }

    // ---- badge details --------------------------------------------------------------------------

    static void badgeDetail(final Ctx ctx, final Badges.Badge b) {
        final Sheet d = dialog(ctx, b.name, 400, 410);
        d.noTitleBar();
        final Color col = Look.c(b.color);
        JPanel root = (JPanel) d.getContentPane();
        root.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        root.setLayout(new BorderLayout());

        // a band in the badge's colour with the badge over its lower edge
        JPanel band = new JPanel(null) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Color top = b.earned ? new Color(col.getRed(), col.getGreen(), col.getBlue(), 150) : Look.c(Look.chip);
                g.setPaint(new GradientPaint(0, 0, top, 0, getHeight(), Look.c(Look.bg)));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.dispose();
            }
            @Override public Dimension getPreferredSize() { return new Dimension(400, 150); }
            @Override public void doLayout() {
                for (Component c : getComponents()) c.setBounds((getWidth() - 104) / 2, 28, 104, 104);
            }
        };
        band.add(new Look.BadgeIcon(b, 104));
        root.add(band, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(6, 28, 8, 28));
        JLabel name = Look.label(b.name, 22, Look.text, true);
        JLabel st = Look.label(b.earned ? "EARNED" : Math.round(b.frac() * 100) + "% THERE", 11, b.earned ? Look.acc : Look.muted, true);
        String descText = b.desc.isEmpty() ? "Reach " + Look.num(b.at) + " in " + Metrics.label(b.metric).toLowerCase(java.util.Locale.ROOT) + "." : b.desc;
        JComponent desc = Look.wrappedCentered(descText, 13, Look.muted);
        Look.Bar bar = new Look.Bar(b.frac(), 10);
        bar.color = b.earned ? -1 : -1;
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
        JLabel nums = Look.label(Look.num(Math.min(b.value, b.at)) + " of " + Look.num(b.at) + " " + Metrics.label(b.metric).toLowerCase(java.util.Locale.ROOT), 12, Look.muted, false);
        JLabel reward = Look.label((b.earned ? "Paid " : "Pays ") + "+" + (b.custom ? Badges.XP_CUSTOM : Badges.XP_BUILTIN) + " XP", 12, Look.text, true);
        for (JComponent c : new JComponent[]{name, st, desc, bar, nums, reward}) c.setAlignmentX(Component.CENTER_ALIGNMENT);
        for (JLabel l : new JLabel[]{name, st, nums, reward}) l.setHorizontalAlignment(SwingConstants.CENTER);
        body.add(name);
        body.add(Box.createVerticalStrut(4));
        body.add(st);
        body.add(Box.createVerticalStrut(14));
        body.add(desc);
        body.add(Box.createVerticalStrut(18));
        body.add(bar);
        body.add(Box.createVerticalStrut(6));
        body.add(nums);
        body.add(Box.createVerticalStrut(14));
        body.add(reward);
        root.add(body, BorderLayout.CENTER);

        List<JComponent> bs = new ArrayList<>();
        final String key = "badge:" + b.id;
        if (b.earned) {
            final boolean in = Showcase.has(ctx.store(), key);
            bs.add(Look.button(in ? "Remove from showcase" : "Add to showcase", false, e -> {
                if (in) Showcase.remove(ctx.store(), key);
                else if (!Showcase.add(ctx.store(), key)) { Sheet.message(ctx.frame(), "Your showcase is full (" + Showcase.MAX + " items). Remove something first."); return; }
                d.dispose();
                ctx.changed();
            }));
        }
        if (b.custom) {
            bs.add(Look.button("Edit", false, e -> { d.dispose(); badgeEditor(ctx, b); }));
            bs.add(Look.button("Delete", false, e -> {
                if (!Sheet.confirm(ctx.frame(), "Delete the badge \"" + b.name + "\"?", "Delete badge", "Delete")) return;
                Showcase.remove(ctx.store(), key);
                Badges.deleteCustom(ctx.store(), b.id);
                d.dispose();
                ctx.changed();
            }));
        }
        bs.add(Look.button("Close", true, e -> d.dispose()));
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        foot.setOpaque(false);
        foot.setBorder(BorderFactory.createEmptyBorder(0, 0, 22, 0));
        for (JComponent c : bs) foot.add(c);
        root.add(foot, BorderLayout.SOUTH);
        d.setVisible(true);
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    // ---- badge editor ---------------------------------------------------------------------------

    static void badgeEditor(final Ctx ctx, final Badges.Badge existing) {
        final Sheet d = dialog(ctx, existing == null ? "New badge" : "Edit badge", 700, 720);
        final Badges.Badge draft = new Badges.Badge();
        if (existing != null) { draft.id = existing.id; draft.name = existing.name; draft.icon = existing.icon; draft.color = existing.color; draft.metric = existing.metric; draft.at = existing.at; draft.desc = existing.desc; }
        else { draft.name = ""; draft.icon = ""; draft.color = ThemeMath.ACCENTS[(int) (System.nanoTime() % ThemeMath.ACCENTS.length + ThemeMath.ACCENTS.length) % ThemeMath.ACCENTS.length][1]; draft.metric = "ach"; draft.at = 100; draft.desc = ""; }
        draft.earned = true;

        final JTextField name = Look.field(draft.name, 18, false), icon = Look.field(draft.icon, 4, false), desc = Look.field(draft.desc, 24, false);
        final JSpinner goal = new JSpinner(new SpinnerNumberModel((int) Math.min(draft.at, 10000000), 1, 10000000, 10));
        Look.spinner(goal);
        final String[] ids = new String[Metrics.LABELS.length], labels = new String[Metrics.LABELS.length];
        int sel = 0;
        for (int i = 0; i < ids.length; i++) { ids[i] = Metrics.LABELS[i][0]; labels[i] = Metrics.LABELS[i][1]; if (ids[i].equals(draft.metric)) sel = i; }
        final JComboBox<String> metric = new JComboBox<>(labels);
        metric.setSelectedIndex(sel);
        Look.style(metric);
        final JPanel previewHost = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        previewHost.setOpaque(false);
        final JButton colorBtn = Look.button("Colour", false, null);
        final Runnable preview = () -> {
            draft.name = name.getText(); draft.icon = icon.getText().trim().isEmpty() && !name.getText().trim().isEmpty() ? name.getText().trim().substring(0, 1).toUpperCase(java.util.Locale.ROOT) : icon.getText().trim();
            if (draft.icon.length() > 3) draft.icon = draft.icon.substring(0, 3);
            previewHost.removeAll();
            previewHost.add(new Look.BadgeIcon(draft, 84));
            previewHost.revalidate();
            previewHost.repaint();
        };
        colorBtn.addActionListener(e -> {
            Color c = Look.pickColour(ctx.frame(), "Badge colour", Look.c(draft.color));
            if (c != null) { draft.color = String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); preview.run(); }
        });
        javax.swing.event.DocumentListener dl = new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { preview.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { preview.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { preview.run(); }
        };
        name.getDocument().addDocumentListener(dl);
        icon.getDocument().addDocumentListener(dl);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 4, 5, 4);
        c.anchor = GridBagConstraints.WEST;
        int y = 0;
        y = row(form, c, y, "Name", name);
        y = row(form, c, y, "Icon text (1 to 3 characters)", icon);
        y = row(form, c, y, "Colour", colorBtn);
        y = row(form, c, y, "Earned when", metric);
        y = row(form, c, y, "reaches", goal);
        y = row(form, c, y, "Description", desc);
        // quick starts: pick one and every box fills in, then change whatever you like
        String[][] tpl = {{"Achievement hunter", "Hunter", "\u2605", "ach", "250", "Unlock 250 achievements"}, {"Game finisher", "Finisher", "\u25CF", "done", "20", "Finish 20 games"},
            {"Marathon player", "Marathon", "\u25B2", "hours", "300", "Play for 300 hours"}, {"Retro master", "Retro Ace", "\u25C6", "ra_mastered", "5", "Master 5 retro games"},
            {"Big collection", "Collector", "\u25A0", "games", "150", "Own 150 Steam games"}, {"Streak keeper", "Streak", "\u2665", "streak", "10", "Keep a 10 day streak"}};
        JPanel tp = new JPanel(new GridLayout(2, 3, 6, 6));
        tp.setOpaque(false);
        for (final String[] t : tpl) tp.add(Look.button(t[0], false, e -> {
            name.setText(t[1]); icon.setText(t[2]); desc.setText(t[5]); goal.setValue(Integer.parseInt(t[4]));
            for (int i = 0; i < ids.length; i++) if (ids[i].equals(t[3])) metric.setSelectedIndex(i);
            preview.run();
        }));
        JPanel ip = new JPanel(new GridLayout(1, 12, 4, 0));
        ip.setOpaque(false);
        for (String sym : new String[]{"\u2605", "\u2665", "\u25CF", "\u25B2", "\u25A0", "\u25C6", "\u263C", "+", "!", "?", "#", "\u2022"}) {
            JButton sb = Look.button(sym, false, e -> { icon.setText(sym); preview.run(); });
            ip.add(sb);
        }
        JPanel gp = new JPanel(new GridLayout(1, 7, 4, 0));
        gp.setOpaque(false);
        for (final int gv : new int[]{10, 50, 100, 250, 500, 1000, 5000}) gp.add(Look.button(String.valueOf(gv), false, e -> goal.setValue(gv)));
        final JLabel sentence = Look.label(" ", 12, Look.muted, false);
        final Runnable sayIt = () -> sentence.setText("Earned when " + labels[metric.getSelectedIndex()].toLowerCase(java.util.Locale.ROOT) + " reaches " + Look.num(((Number) goal.getValue()).longValue()) + ".   +" + Badges.XP_CUSTOM + " XP when you earn it.");
        metric.addActionListener(e -> sayIt.run());
        goal.addChangeListener(e -> sayIt.run());
        sayIt.run();
        y = row(form, c, y, "Pick a symbol", ip);
        y = row(form, c, y, "Quick goals", gp);
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        JPanel head = new JPanel(new BorderLayout(0, 4));
        head.setOpaque(false);
        head.add(Look.label("Start from an idea", 12, Look.muted, false), BorderLayout.NORTH);
        head.add(tp, BorderLayout.CENTER);
        head.add(previewHost, BorderLayout.SOUTH);
        top.add(head, BorderLayout.NORTH);
        top.add(form, BorderLayout.CENTER);
        top.add(sentence, BorderLayout.SOUTH);
        d.add(top, BorderLayout.CENTER);
        preview.run();
        final JLabel err = Look.label(" ", 12, Look.sem(0xff6b6b), false);
        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(err, BorderLayout.WEST);
        south.add(buttons(Look.button("Cancel", false, e -> d.dispose()), Look.button("Save badge", true, e -> {
            Badges.Badge out = new Badges.Badge();
            out.id = draft.id; out.name = name.getText(); out.icon = icon.getText(); out.color = draft.color;
            out.metric = ids[metric.getSelectedIndex()]; out.at = ((Number) goal.getValue()).longValue(); out.desc = desc.getText();
            if (Badges.saveCustom(ctx.store(), out) == null) { err.setText("Give the badge a name."); return; }
            d.dispose();
            ctx.changed();
        })), BorderLayout.EAST);
        d.add(south, BorderLayout.SOUTH);
        d.setVisible(true);
    }

    private static int row(JPanel form, GridBagConstraints c, int y, String label, JComponent comp) {
        c.gridx = 0; c.gridy = y; c.fill = GridBagConstraints.NONE; c.weightx = 0;
        form.add(Look.label(label, 13, Look.text, false), c);
        c.gridx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1;
        form.add(comp, c);
        return y + 1;
    }

    // ---- showcase editor ------------------------------------------------------------------------

    static void showcase(final Ctx ctx) {
        final Sheet d = dialog(ctx, "Edit showcase", 980, 660);
        final JTextField pname = Look.field(ctx.store().pref("profile_name", ""), 18, false);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.setOpaque(false);
        top.add(Look.label("Profile name", 13, Look.text, true));
        top.add(pname);
        top.add(hint(ctx.store().pref("steam_name", "").isEmpty() ? "Leave empty to show \"Player\"" : "Leave empty to use your Steam name (" + ctx.store().pref("steam_name", "") + ")"));
        d.add(top, BorderLayout.NORTH);

        // left: your six slots
        final JPanel slots = new JPanel(new GridLayout(3, 2, 10, 10));
        slots.setOpaque(false);
        // right: everything you can add, with search and a filter
        final DefaultListModel<Showcase.Item> pool = new DefaultListModel<>();
        final JTextField search = Look.field("", 9, false);
        final String[] filter = {"all"};
        final JList<Showcase.Item> grid = new JList<>(pool);
        final JLabel msg = hint(" ");
        final JLabel count = Look.label(" ", 13, Look.text, true);
        final Runnable[] reload = new Runnable[1];
        reload[0] = () -> {
            slots.removeAll();
            java.util.List<Showcase.Item> mine = Showcase.items(ctx.store(), ctx.now(), ctx.tz());
            count.setText("In your showcase: " + mine.size() + " of " + Showcase.MAX);
            for (int i = 0; i < Showcase.MAX; i++) {
                if (i >= mine.size()) {
                    JLabel e = Look.label("Empty slot - click something on the right", 12, Look.muted, false);
                    e.setHorizontalAlignment(SwingConstants.CENTER);
                    JPanel ep = new JPanel(new BorderLayout());
                    ep.setBackground(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.5)));
                    ep.add(e, BorderLayout.CENTER);
                    slots.add(ep);
                    continue;
                }
                final Showcase.Item it = mine.get(i);
                JPanel cell = new JPanel(new BorderLayout(0, 4));
                cell.setOpaque(false);
                cell.add(ProfilePanel.tile(it, () -> slots.repaint()), BorderLayout.CENTER);
                JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
                bar.setOpaque(false);
                bar.add(Look.button("\u25C0", false, e -> { Showcase.move(ctx.store(), it.key(), -1); reload[0].run(); }));
                bar.add(Look.button("\u25B6", false, e -> { Showcase.move(ctx.store(), it.key(), 1); reload[0].run(); }));
                bar.add(Look.button("Remove", false, e -> { Showcase.remove(ctx.store(), it.key()); reload[0].run(); }));
                cell.add(bar, BorderLayout.SOUTH);
                slots.add(cell);
            }
            slots.revalidate(); slots.repaint();
            pool.clear();
            String q = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
            for (Showcase.Item it : Showcase.candidates(ctx.store(), ctx.now(), ctx.tz())) {
                if (Showcase.has(ctx.store(), it.key())) continue;
                if (!filter[0].equals("all") && !(filter[0].equals("steam") ? it.type.equals("game") : it.type.equals(filter[0]))) continue;
                if (!q.isEmpty() && !it.title.toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
                pool.addElement(it);
            }
        };
        grid.setBackground(Look.c(Look.card));
        grid.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        grid.setVisibleRowCount(-1);
        grid.setFixedCellWidth(Math.round(190 * Look.scale));
        grid.setFixedCellHeight(Math.round(100 * Look.scale));
        grid.setCellRenderer((l, v, i, sel, foc) -> {
            JComponent t = ProfilePanel.tile(v, () -> grid.repaint());
            JPanel w = new JPanel(new BorderLayout());
            w.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            w.setBackground(Look.c(sel ? Look.acc : Look.card));
            w.add(t, BorderLayout.CENTER);
            return w;
        });
        grid.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                int i = grid.locationToIndex(e.getPoint());
                if (i < 0 || !grid.getCellBounds(i, i).contains(e.getPoint())) return;
                Showcase.Item it = pool.get(i);
                if (!Showcase.add(ctx.store(), it.key())) { msg.setText("The showcase is full. Remove something first."); return; }
                msg.setText(" ");
                reload[0].run();
            }
        });
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { reload[0].run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { reload[0].run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { reload[0].run(); }
        });
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        chips.add(search);
        for (final String[] f : new String[][]{{"all", "All"}, {"steam", "Steam"}, {"retro", "Retro"}, {"badge", "Badges"}})
            chips.add(Look.button(f[1], false, e -> { filter[0] = f[0]; reload[0].run(); }));
        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.setOpaque(false);
        JPanel rh = new JPanel(new BorderLayout(0, 6));
        rh.setOpaque(false);
        rh.add(Look.label("Add to your showcase", 13, Look.text, true), BorderLayout.NORTH);
        rh.add(chips, BorderLayout.CENTER);
        right.add(rh, BorderLayout.NORTH);
        right.add(Look.scroll(grid), BorderLayout.CENTER);
        right.add(msg, BorderLayout.SOUTH);
        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.setOpaque(false);
        left.add(count, BorderLayout.NORTH);
        left.add(slots, BorderLayout.CENTER);
        reload[0].run();
        JSplitPane mid = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        mid.setOpaque(false);
        mid.setBorder(null);
        mid.setDividerSize(8);
        mid.setResizeWeight(0.45);
        d.add(mid, BorderLayout.CENTER);
        d.add(buttons(Look.button("Done", true, e -> { Showcase.setProfileName(ctx.store(), pname.getText()); d.dispose(); ctx.changed(); })), BorderLayout.SOUTH);
        d.setVisible(true);
    }

    // ---- achievement showcase editor ------------------------------------------------------------

    static void achShowcase(final Ctx ctx) { achShowcase(ctx, "ach"); }

    /** Choose which of your earned achievements a Profile card shows. `which` is "ach" (up to six) or "rare" (up to three). Any Steam game's earned achievements can be loaded. */
    static void achShowcase(final Ctx ctx, final String which) { new AchPicker(ctx, which).show(); }

    /**
     * The "Choose achievements" window. Left: the slots that are chosen now (move, remove). Right: the achievements to choose from, for one game picked
     * in the box on top (the rare ones that were kept, or everything earned in a Steam game, loaded once and remembered).
     */
    private static final class AchPicker {
        final Ctx ctx;
        final String which;
        final boolean rare;
        final int max;
        final Sheet d;
        final app.achievementtracker.core.Store st;
        final JPanel slots;                                           // the chosen ones, left side
        final DefaultListModel<Showcase.Item> pool = new DefaultListModel<>();      // what can be chosen, right side
        final java.util.Map<String, app.achievementtracker.core.Rarity.Own> byId = new java.util.HashMap<>();
        final java.util.Map<Integer, java.util.List<app.achievementtracker.core.Rarity.Own>> loaded = new java.util.HashMap<>();     // earned lists already read, by appid
        final JTextField search = Look.field("", 12, false);
        final JList<Showcase.Item> grid = new JList<>(pool);
        final JLabel msg = hint(" ");
        final JLabel count = Look.label(" ", 13, Look.text, true);
        int game = 0;                                                 // 0 = the rare ones already kept, else a Steam appid

        AchPicker(Ctx ctx, String which) {
            this.ctx = ctx;
            this.which = which;
            rare = which.equals("rare");
            max = app.achievementtracker.core.AchShowcase.max(which);
            d = dialog(ctx, rare ? "Choose rarest achievements" : "Choose achievements", 980, 660);
            st = ctx.store();
            String note = rare ? "The Rarest achievements card picks for you unless you choose. Pick up to " + max + " here, or press Use automatic."
                : "Pick up to " + max + " achievements you are proud of. Choose a Steam game on the right to load everything you earned in it.";
            d.add(hint(note), BorderLayout.NORTH);
            slots = new JPanel(new GridLayout(max > 3 ? 3 : max, max > 3 ? 2 : 1, 10, 10));
            slots.setOpaque(false);
        }

        /** Builds the window and opens it. */
        void show() {
            setupGrid();
            final JComboBox<String> pick = gamePicker();
            JPanel right = rightSide(pick);
            JPanel left = new JPanel(new BorderLayout(0, 8));
            left.setOpaque(false);
            left.add(count, BorderLayout.NORTH);
            left.add(slots, BorderLayout.CENTER);
            reload();
            JSplitPane mid = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
            mid.setOpaque(false);
            mid.setBorder(null);
            mid.setDividerSize(8);
            mid.setResizeWeight(0.45);
            d.add(mid, BorderLayout.CENTER);
            JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            bb.setOpaque(false);
            if (rare) bb.add(Look.button("Use automatic", false, e -> { app.achievementtracker.core.AchShowcase.clear(st, "rare"); reload(); }));
            bb.add(Look.button("Done", true, e -> { d.dispose(); ctx.changed(); }));
            d.add(bb, BorderLayout.SOUTH);
            d.setVisible(true);
        }

        /** Fills both sides again: the chosen slots (with move and remove buttons) and the list to choose from (minus what is already chosen, filtered by the search). */
        void reload() {
            slots.removeAll();
            java.util.List<Showcase.Item> mine = app.achievementtracker.core.AchShowcase.picks(st, which);
            count.setText(rare && mine.isEmpty() ? "Picked for you (automatic)" : "Chosen: " + mine.size() + " of " + max);
            for (int i = 0; i < max; i++) {
                if (i >= mine.size()) {
                    JLabel e = Look.label("Empty slot - click an achievement on the right", 12, Look.muted, false);
                    e.setHorizontalAlignment(SwingConstants.CENTER);
                    JPanel ep = new JPanel(new BorderLayout());
                    ep.setBackground(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.5)));
                    ep.add(e, BorderLayout.CENTER);
                    slots.add(ep);
                    continue;
                }
                final Showcase.Item it = mine.get(i);
                JPanel cell = new JPanel(new BorderLayout(0, 4));
                cell.setOpaque(false);
                cell.add(ProfilePanel.tile(it, () -> slots.repaint()), BorderLayout.CENTER);
                JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
                bar.setOpaque(false);
                bar.add(Look.button("\u25C0", false, e -> { app.achievementtracker.core.AchShowcase.move(st, which, it.id, -1); reload(); }));
                bar.add(Look.button("\u25B6", false, e -> { app.achievementtracker.core.AchShowcase.move(st, which, it.id, 1); reload(); }));
                bar.add(Look.button("Remove", false, e -> { app.achievementtracker.core.AchShowcase.remove(st, which, it.id); reload(); }));
                cell.add(bar, BorderLayout.SOUTH);
                slots.add(cell);
            }
            slots.revalidate(); slots.repaint();
            pool.clear();
            byId.clear();
            java.util.List<app.achievementtracker.core.Rarity.Own> src = game == 0 ? app.achievementtracker.core.AchShowcase.kept(st) : loaded.get(game);
            String q = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
            if (src != null) for (app.achievementtracker.core.Rarity.Own o : src) {
                Showcase.Item it = app.achievementtracker.core.AchShowcase.item(st, o, which);
                if (app.achievementtracker.core.AchShowcase.has(st, which, it.id)) continue;
                if (!q.isEmpty() && !(it.title + " " + it.subtitle).toLowerCase(java.util.Locale.ROOT).contains(q)) continue;
                byId.put(it.id, o);
                pool.addElement(it);
            }
        }

        /** The list of achievements to choose from: tiles in a wrapping grid, a click adds one, typing in the search box filters it. */
        private void setupGrid() {
            grid.setBackground(Look.c(Look.card));
            grid.setLayoutOrientation(JList.HORIZONTAL_WRAP);
            grid.setVisibleRowCount(-1);
            grid.setFixedCellWidth(Math.round(220 * Look.scale));
            grid.setFixedCellHeight(Math.round(100 * Look.scale));
            grid.setCellRenderer((l, v, i, sel, foc) -> {
                JComponent t = ProfilePanel.tile(v, () -> grid.repaint());
                JPanel w = new JPanel(new BorderLayout());
                w.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
                w.setBackground(Look.c(sel ? Look.acc : Look.card));
                w.add(t, BorderLayout.CENTER);
                return w;
            });
            grid.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    int i = grid.locationToIndex(e.getPoint());
                    if (i < 0 || !grid.getCellBounds(i, i).contains(e.getPoint())) return;
                    app.achievementtracker.core.Rarity.Own o = byId.get(pool.get(i).id);
                    if (o == null || !app.achievementtracker.core.AchShowcase.add(st, which, o)) { msg.setText("That is full. Remove something first."); return; }
                    msg.setText(" ");
                    reload();
                }
            });
            search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                public void insertUpdate(javax.swing.event.DocumentEvent e) { reload(); }
                public void removeUpdate(javax.swing.event.DocumentEvent e) { reload(); }
                public void changedUpdate(javax.swing.event.DocumentEvent e) { reload(); }
            });
        }

        /** The box that picks the Steam game to load achievements from. A game's earned list is read from Steam once, in the background. */
        private JComboBox<String> gamePicker() {
            final java.util.List<app.achievementtracker.core.Models.Game> games = new java.util.ArrayList<>();
            for (app.achievementtracker.core.Models.Game g : st.games()) if (g.collected > 0) games.add(g);
            java.util.Collections.sort(games, (x, y) -> x.name.compareToIgnoreCase(y.name));
            final JComboBox<String> pick = new JComboBox<>();
            pick.addItem("Rare ones (all games)");
            for (app.achievementtracker.core.Models.Game g : games) pick.addItem(g.name);
            Look.style(pick);
            pick.setPrototypeDisplayValue("A fairly long game name here");
            pick.addActionListener(e -> {
                int ix = pick.getSelectedIndex();
                if (ix <= 0) { game = 0; msg.setText(" "); reload(); return; }
                final app.achievementtracker.core.Models.Game g = games.get(ix - 1);
                game = g.appid;
                if (loaded.containsKey(g.appid)) { msg.setText(" "); reload(); return; }
                if (st.pref("key", "").isEmpty() || st.pref("steam", "").isEmpty()) { msg.setText("Add your Steam key and ID in Settings first."); pool.clear(); return; }
                msg.setText("Loading " + g.name + " from Steam...");
                pool.clear();
                new SwingWorker<java.util.List<app.achievementtracker.core.Rarity.Own>, Void>() {
                    String err = "";
                    @Override protected java.util.List<app.achievementtracker.core.Rarity.Own> doInBackground() {
                        try { return app.achievementtracker.core.AchShowcase.earnedOf(new app.achievementtracker.core.SteamClient(new DesktopHttp(), st.pref("key", ""), st.pref("steam", "")), st.pref("steam", ""), g.appid); }
                        catch (Exception ex) { err = String.valueOf(ex.getMessage()); return null; }
                    }
                    @Override protected void done() {
                        java.util.List<app.achievementtracker.core.Rarity.Own> r = null;
                        try { r = get(); } catch (Exception ex) { err = String.valueOf(ex); }
                        if (r == null) { msg.setText("Could not load that game: " + err); return; }
                        loaded.put(g.appid, r);
                        msg.setText(r.isEmpty() ? "You have not earned any achievements in this game." : " ");
                        if (game == g.appid) reload();      // only when that game is still the one on show
                    }
                }.execute();
            });
            return pick;
        }

        /** The right half of the window: title, game box and search on top, the list of achievements, the message line below. */
        private JPanel rightSide(JComboBox<String> pick) {
            JPanel rh = new JPanel(new BorderLayout(0, 6));
            rh.setOpaque(false);
            rh.add(Look.label("Your earned achievements", 13, Look.text, true), BorderLayout.NORTH);
            JPanel sr = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            sr.setOpaque(false);
            sr.add(Look.label("Game", 12, Look.muted, false));
            sr.add(pick);
            sr.add(Look.label("Search", 12, Look.muted, false));
            sr.add(search);
            rh.add(sr, BorderLayout.CENTER);
            JPanel right = new JPanel(new BorderLayout(0, 8));
            right.setOpaque(false);
            right.add(rh, BorderLayout.NORTH);
            right.add(Look.scroll(grid), BorderLayout.CENTER);
            right.add(msg, BorderLayout.SOUTH);
            return right;
        }
    }

    private static JList<Showcase.Item> list(DefaultListModel<Showcase.Item> m) {
        JList<Showcase.Item> l = new JList<>(m);
        l.setBackground(Look.c(Look.card));
        l.setFont(Look.f(13, false));
        l.setFixedCellHeight(Math.round(46 * Look.scale));
        l.setCellRenderer((list, v, i, sel, foc) -> {
            JPanel p = new JPanel(new BorderLayout());
            p.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            p.setBackground(Look.c(sel ? Look.acc : Look.card));
            int fg = sel ? Look.onAcc : Look.text, fg2 = sel ? Look.onAcc : Look.muted;
            p.add(Look.label(v.title, 13, fg, true), BorderLayout.NORTH);
            p.add(Look.label((v.type.equals("badge") ? "Badge" : v.type.equals("retro") ? "Retro" : "Steam") + "  -  " + v.subtitle, 11, fg2, false), BorderLayout.SOUTH);
            return p;
        });
        return l;
    }

    // ---- profile picture ------------------------------------------------------------------------

    static void saveProfileImage(Ctx ctx) {
        File target = Sheet.saveFile(ctx.frame(), "Save profile picture", "achievement-profile.png");
        if (target == null) return;
        try {
            javax.imageio.ImageIO.write(ProfileImage.render(ctx.store(), ctx.now(), ctx.tz()), "png", target);
            Sheet.message(ctx.frame(), "Saved " + target.getAbsolutePath());
        } catch (Exception e) { Sheet.message(ctx.frame(), "Could not save the picture: " + e.getMessage()); }
    }

    // ---- appearance -----------------------------------------------------------------------------

    /** Opens the Look and feel settings, where the appearance controls now live as a card. */
    static void appearance(final Ctx ctx) { ctx.openSettings("look"); }

    /** The appearance controls as a card for the Settings page. */
    /**
     * The appearance controls as a card for the Settings page: the built-in looks (and your own presets), the accent colour, custom colours, text size
     * and the border of finished games. Picking a look or colour changes the window at once; text size and border wait for Apply.
     */
    static JComponent appearanceCard(final Ctx ctx) {
        final JPanel d = new JPanel(new BorderLayout(0, 12));
        d.setOpaque(false);
        d.setAlignmentX(Component.LEFT_ALIGNMENT);
        final app.achievementtracker.core.Store s = ctx.store();
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 4, 6, 4);
        c.anchor = GridBagConstraints.WEST;
        int y = 0;

        final java.util.List<String[]> presets = presets(s);                  // the person's own: name, background, cards, accent
        final int[] lookIx = {0};                                              // which card of the gallery is picked (built-in looks first, then presets)
        final ThemeGallery theme = themeGallery(ctx, s, presets, lookIx);
        final boolean themed = Look.skin != null;      // a theme brings its own colours; the colour controls would only be ignored
        if (!themed) d.add(theme, BorderLayout.NORTH);
        else y = row(form, c, y, "", Look.wrapped("The colours come from the theme \"" + Look.skin.name + "\". Pick \"Built-in look\" under Themes to choose colours here.", 12, Look.muted));

        JPanel sw = accentDots(ctx, s);
        if (!themed) y = row(form, c, y, "Accent colour", sw);

        y = customColourRows(ctx, s, form, c, y, themed);

        if (!themed) y = presetRow(ctx, s, form, c, y, presets, lookIx);

        final JSpinner size = new JSpinner(new SpinnerNumberModel(Math.max(11, Math.min(20, parse(s.pref("ui_size", "20"), 20))), 11, 20, 1));
        Look.spinner(size);
        y = row(form, c, y, "Text size", left(Stepper.of(size)));
        final String[] borderIds = {"gold", "accent", "rainbow", "none"}, borderNames = {"Gold", "Accent colour", "Rainbow", "None"};
        final int[] borderIx = {0};
        for (int i = 0; i < borderIds.length; i++) if (borderIds[i].equals(s.pref("done_border", "gold"))) borderIx[0] = i;
        y = row(form, c, y, "Finished games border", chips(borderNames, borderIx));
        d.add(form, BorderLayout.CENTER);
        d.add(buttons(
            Look.button("Reset to defaults", false, e -> { for (String k : new String[]{"theme", "accent", "c_bg", "c_card", "c_text", "ui_size", "done_border"}) s.setPref(k, ""); reopen(ctx); }),
            Look.button("Apply", true, e -> {
                if (lookIx[0] < ThemeMath.KEYS.length) s.setPref("theme", ThemeMath.KEYS[lookIx[0]]);
                s.setPref("ui_size", String.valueOf(size.getValue()));
                s.setPref("done_border", borderIds[borderIx[0]]);
                SettingsPanel.resume = "look";
                ctx.restyle();
            })), BorderLayout.SOUTH);
        return d;
    }

    /** The gallery of looks: every built-in look, then the person's own presets. The whole window changes the moment one is picked. */
    private static ThemeGallery themeGallery(final Ctx ctx, final app.achievementtracker.core.Store s, final java.util.List<String[]> presets, final int[] lookIx) {
        final java.util.List<ThemeGallery.Item> looks = new java.util.ArrayList<>();
        final String[] custom = {s.pref("c_bg", ""), s.pref("c_card", ""), ""};
        int curLook = 0;
        for (int i = 0; i < ThemeMath.KEYS.length; i++) {
            looks.add(ThemeGallery.Item.builtIn(ThemeMath.KEYS[i], custom, s.pref("accent", ThemeMath.DEF_ACCENT)));
            if (ThemeMath.KEYS[i].equals(s.pref("theme", "dark"))) curLook = i;
        }
        for (int i = 0; i < presets.size(); i++) {
            String[] p = presets.get(i);
            ThemeGallery.Item base = ThemeGallery.Item.builtIn("custom", new String[]{p[1], p[2], ""}, p[3]);
            looks.add(new ThemeGallery.Item(p[0], "Your preset", base.bg, base.side, base.card, base.text, base.muted, base.line, base.track, base.accent, 1f, false));
            if (s.pref("theme", "dark").equals("custom") && p[1].equalsIgnoreCase(s.pref("c_bg", "")) && p[2].equalsIgnoreCase(s.pref("c_card", "")) && p[3].equalsIgnoreCase(s.pref("accent", ThemeMath.DEF_ACCENT))) curLook = ThemeMath.KEYS.length + i;
        }
        lookIx[0] = curLook;
        return new ThemeGallery(looks, curLook, i -> {                // the whole window changes the moment a theme is picked
            lookIx[0] = i;
            if (i >= ThemeMath.KEYS.length) {
                String[] p = presets.get(i - ThemeMath.KEYS.length);
                s.setPref("theme", "custom"); s.setPref("c_bg", p[1]); s.setPref("c_card", p[2]); s.setPref("accent", p[3]);
                SwingUtilities.invokeLater(() -> reopen(ctx));
                return;
            }
            final String picked = ThemeMath.KEYS[i];
            if (picked.equals(s.pref("theme", "dark"))) return;
            s.setPref("theme", picked);
            SwingUtilities.invokeLater(() -> reopen(ctx));
        });
    }

    /** The row of round accent colour dots, ending in an empty dotted dot that opens the colour picker (it shows the colour once a custom one is chosen). */
    private static JPanel accentDots(final Ctx ctx, final app.achievementtracker.core.Store s) {
        JPanel sw = new JPanel(new Wrap(10, 6));
        sw.setOpaque(false);
        for (final String[] a : ThemeMath.ACCENTS) {
            JButton b = new JButton() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    g.setColor(Look.c(a[1]));
                    int d = Math.min(getWidth(), getHeight()), ox = (getWidth() - d) / 2, oy = (getHeight() - d) / 2;     // always a circle, however the cell stretches
                    g.fillOval(ox + 2, oy + 2, d - 4, d - 4);
                    if (a[1].equalsIgnoreCase(s.pref("accent", ThemeMath.DEF_ACCENT))) { g.setColor(Look.c(Look.text)); g.setStroke(new BasicStroke(2.2f)); g.drawOval(ox, oy, d - 1, d - 1); }
                    g.dispose();
                }
            };
            b.setPreferredSize(new Dimension(32, 32));
            b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false);
            b.setToolTipText(a[0]);
            b.addActionListener(e -> { s.setPref("accent", a[1]); reopen(ctx); });
            sw.add(b);
        }
        final String curAcc = s.pref("accent", ThemeMath.DEF_ACCENT);
        boolean isPreset = false;
        for (String[] a : ThemeMath.ACCENTS) if (a[1].equalsIgnoreCase(curAcc)) isPreset = true;
        final boolean customOn = !isPreset && ThemeMath.isHex(curAcc);
        JButton customDot = new JButton() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int d = Math.min(getWidth(), getHeight()), ox = (getWidth() - d) / 2, oy = (getHeight() - d) / 2;
                if (customOn) {
                    g.setColor(Look.c(curAcc)); g.fillOval(ox + 2, oy + 2, d - 4, d - 4);
                    g.setColor(Look.c(Look.text)); g.setStroke(new BasicStroke(2.2f)); g.drawOval(ox, oy, d - 1, d - 1);
                } else {
                    g.setColor(Look.c(Look.muted)); g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{3f, 3f}, 0f));
                    g.drawOval(ox + 2, oy + 2, d - 5, d - 5);
                }
                g.dispose();
            }
        };
        customDot.setPreferredSize(new Dimension(32, 32));
        customDot.setContentAreaFilled(false); customDot.setBorderPainted(false); customDot.setFocusPainted(false);
        customDot.setToolTipText("Pick your own accent colour");
        customDot.addActionListener(e -> {
            Color pick = Look.pickColour(ctx.frame(), "Accent colour", Look.c(Look.acc), Look.c(ThemeMath.DEF_ACCENT));
            if (pick != null) { s.setPref("accent", String.format("#%02x%02x%02x", pick.getRed(), pick.getGreen(), pick.getBlue())); reopen(ctx); }
        });
        sw.add(customDot);
        return sw;
    }

    /** The rows for the custom background and card colours. Returns the next free row of the form. Nothing is added when a theme brings its own colours. */
    private static int customColourRows(final Ctx ctx, final app.achievementtracker.core.Store s, JPanel form, GridBagConstraints c, int y, boolean themed) {
        String[] cu = {"c_bg", "c_card"}, cl = {"Custom background", "Custom cards"};
        for (int i = 0; i < 2; i++) {
            final String key = cu[i];
            final int idx = i;
            boolean has = ThemeMath.isHex(s.pref(key, ""));
            JComponent r = colourRow(has ? Look.c(s.pref(key, "")) : null, Look.c(ThemeMath.DEF_CUSTOM[idx]), "Built-in colour", has ? "Change..." : "Choose...", e -> {
                Color start = Look.c(ThemeMath.isHex(s.pref(key, "")) ? s.pref(key, "") : ThemeMath.DEF_CUSTOM[idx]);
                Color pick = Look.pickColour(ctx.frame(), "Custom colour", start, Look.c(ThemeMath.DEF_CUSTOM[idx]));
                if (pick == null) return;
                if (!ThemeMath.isHex(s.pref("c_bg", ""))) s.setPref("c_bg", ThemeMath.DEF_CUSTOM[0]);
                if (!ThemeMath.isHex(s.pref("c_card", ""))) s.setPref("c_card", ThemeMath.DEF_CUSTOM[1]);
                s.setPref(key, String.format("#%02x%02x%02x", pick.getRed(), pick.getGreen(), pick.getBlue()));
                s.setPref("theme", "custom");
                reopen(ctx);
            }, e -> { s.setPref(key, ""); reopen(ctx); });
            if (!themed) y = row(form, c, y, cl[i], r);
        }
        return y;
    }

    /** The buttons that save the current colours as a named preset and delete the selected one. Returns the next free row of the form. */
    private static int presetRow(final Ctx ctx, final app.achievementtracker.core.Store s, JPanel form, GridBagConstraints c, int y, final java.util.List<String[]> presets, final int[] lookIx) {
        final JLabel presetMsg = Look.label(" ", 12, Look.muted, false);
        JPanel pr = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pr.setOpaque(false);
        pr.add(Look.button("Save these colours as a preset...", false, e -> {
            String bg = ThemeMath.isHex(s.pref("c_bg", "")) ? s.pref("c_bg", "") : ThemeMath.DEF_CUSTOM[0], cd = ThemeMath.isHex(s.pref("c_card", "")) ? s.pref("c_card", "") : ThemeMath.DEF_CUSTOM[1];
            String name = Sheet.ask(ctx.frame(), "Save a colour preset", "Name your preset. It keeps the background, card and accent colours you have chosen, and appears as a card above.", "", "Save");
            if (name == null) return;
            name = name.replaceAll("[|\\n\\r]", " ").trim();
            if (name.isEmpty()) return;
            java.util.List<String[]> all = presets(s);
            String[] mine = {name, bg, cd, s.pref("accent", ThemeMath.DEF_ACCENT)};
            boolean replaced = false;
            for (int i = 0; i < all.size(); i++) if (all.get(i)[0].equalsIgnoreCase(name)) { all.set(i, mine); replaced = true; }
            if (!replaced) all.add(mine);
            savePresets(s, all);
            s.setPref("theme", "custom"); s.setPref("c_bg", bg); s.setPref("c_card", cd);
            reopen(ctx);
        }));
        pr.add(Box.createHorizontalStrut(10));
        pr.add(Look.button("Delete selected preset", false, e -> {
            int ix = lookIx[0] - ThemeMath.KEYS.length;
            if (ix < 0 || ix >= presets.size()) { presetMsg.setText("Click one of your presets first."); return; }
            if (!Sheet.confirm(ctx.frame(), "Delete the preset \"" + presets.get(ix)[0] + "\"?", "Delete preset", "Delete")) return;
            java.util.List<String[]> all = presets(s);
            all.remove(ix);
            savePresets(s, all);
            reopen(ctx);
        }));
        pr.add(presetMsg);
        y = row(form, c, y, "Your presets", pr);
        return y;
    }

    /** Left to right, wrapping onto new lines at the width it is given, and reporting the height of all the lines. */
    static final class Wrap implements LayoutManager {
        private final int hgap, vgap;
        boolean centre;
        Wrap(int hgap, int vgap) { this.hgap = hgap; this.vgap = vgap; }
        Wrap centred() { centre = true; return this; }
        private int width(Container t) { int w = t.getWidth(); if (w <= 0 && t.getParent() != null) w = t.getParent().getWidth(); return w > 0 ? w : 700; }
        private Dimension size(Container t, int w) {
            int x = 0, y = 0, rowH = 0, maxX = 0;
            for (Component c : t.getComponents()) {
                if (!c.isVisible()) continue;
                Dimension d = c.getPreferredSize();
                if (x > 0 && x + d.width > w) { y += rowH + vgap; x = 0; rowH = 0; }
                x += d.width + hgap; rowH = Math.max(rowH, d.height); maxX = Math.max(maxX, x - hgap);
            }
            return new Dimension(maxX, y + rowH + 2 * vgap);
        }
        @Override public void addLayoutComponent(String n, Component c) { }
        @Override public void removeLayoutComponent(Component c) { }
        @Override public Dimension preferredLayoutSize(Container t) { return size(t, width(t)); }
        @Override public Dimension minimumLayoutSize(Container t) { return new Dimension(0, size(t, width(t)).height); }
        private void shift(Component[] cs, int from, int to, int w, int used) {
            if (!centre) return;
            int off = Math.max(0, (w - used) / 2);
            for (int i = from; i < to; i++) if (cs[i].isVisible()) cs[i].setLocation(cs[i].getX() + off, cs[i].getY());
        }
        @Override public void layoutContainer(Container t) {
            int w = t.getWidth() > 0 ? t.getWidth() : width(t), x = 0, y = vgap, rowH = 0, from = 0;
            Component[] cs = t.getComponents();
            for (int i = 0; i < cs.length; i++) {
                Component c = cs[i];
                if (!c.isVisible()) continue;
                Dimension d = c.getPreferredSize();
                if (x > 0 && x + d.width > w) { shift(cs, from, i, w, x - hgap); y += rowH + vgap; x = 0; rowH = 0; from = i; }
                c.setBounds(x, y, d.width, d.height);
                x += d.width + hgap; rowH = Math.max(rowH, d.height);
            }
            shift(cs, from, cs.length, w, x - hgap);
            Dimension want = size(t, w);
            if (t.getPreferredSize().height != want.height) t.revalidate();
        }
    }

    /**
     * One colour setting: a round swatch that always shows the colour, the button to change it, and (when it was changed) a Default button.
     * While the default is in use the swatch is dimmed and crossed out, and the words beside the button say so.
     */
    static JComponent colourRow(final Color value, final Color fallback, final String defaultWords, String chooseText, java.awt.event.ActionListener choose, java.awt.event.ActionListener reset) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        final int sz = Math.round(30 * Look.scale / (20 / 13f));
        JComponent sw = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(sz, sz); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                boolean dflt = value == null;
                Color base = dflt ? fallback : value;
                g.setColor(dflt ? new Color(base.getRed(), base.getGreen(), base.getBlue(), 80) : base);
                g.fillOval(1, 1, sz - 2, sz - 2);
                g.setColor(Look.c(Look.muted));
                g.setStroke(new BasicStroke(1.5f));
                g.drawOval(1, 1, sz - 3, sz - 3);
                if (dflt) { g.setColor(Look.c(Look.text)); g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); int a = Math.round(sz * 0.22f); g.drawLine(a + 2, sz - a - 2, sz - a - 2, a + 2); }
                g.dispose();
            }
        };
        p.add(sw);
        p.add(Box.createHorizontalStrut(10));
        p.add(Look.button(chooseText, false, choose));
        p.add(Box.createHorizontalStrut(10));
        if (value != null) p.add(Look.button("Default", false, reset));
        else p.add(Look.label(defaultWords, 13, Look.muted, false));
        return p;
    }

    /** A button or field kept at its own size at the left of its row instead of stretched across it. */
    static JComponent left(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        p.add(c);
        return p;
    }

    /** The colour presets the person saved: name, background, cards, accent. */
    static java.util.List<String[]> presets(app.achievementtracker.core.Store s) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (String line : s.pref("colour_presets", "").split("\n")) {
            String[] p = line.split("\\|");
            if (p.length == 4 && !p[0].trim().isEmpty() && ThemeMath.isHex(p[1]) && ThemeMath.isHex(p[2]) && ThemeMath.isHex(p[3])) out.add(p);
        }
        return out;
    }

    static void savePresets(app.achievementtracker.core.Store s, java.util.List<String[]> all) {
        StringBuilder b = new StringBuilder();
        for (String[] p : all) b.append(b.length() == 0 ? "" : "\n").append(String.join("|", p));
        s.setPref("colour_presets", b.toString());
    }

    /** A row of choices as pill buttons; the chosen one is filled. The index is kept in sel[0]. */
    static JComponent chips(final String[] names, final int[] sel) { return chips(names, sel, null); }

    static JComponent chips(final String[] names, final int[] sel, final java.util.function.IntConsumer onPick) { return chips(names, sel, onPick, false); }

    static JComponent chips(final String[] names, final int[] sel, final java.util.function.IntConsumer onPick, boolean centre) {
        final JPanel p = new JPanel(centre ? new Wrap(8, 5).centred() : new Wrap(8, 5));
        p.setOpaque(false);
        final JButton[] bs = new JButton[names.length];
        final Runnable paint = () -> { for (int i = 0; i < bs.length; i++) { bs[i].putClientProperty("chosen", i == sel[0]); bs[i].repaint(); } };
        for (int i = 0; i < names.length; i++) {
            final int ix = i;
            final JButton b = new JButton(names[i]) {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    boolean on = Boolean.TRUE.equals(getClientProperty("chosen"));
                    int h = getHeight(), w = getWidth();
                    g.setColor(on ? Look.c(Look.acc) : Look.c(Look.card));
                    g.fillRoundRect(0, 0, w - 1, h - 1, h, h);
                    g.setColor(on ? Look.c(Look.acc) : Look.c(Look.muted));
                    g.setStroke(new BasicStroke(1.5f));
                    g.draw(new java.awt.geom.RoundRectangle2D.Float(0.8f, 0.8f, w - 2.6f, h - 2.6f, h, h));
                    g.setFont(Look.f(14, on));
                    g.setColor(on ? Look.c(Look.onAcc) : Look.c(Look.text));
                    FontMetrics fm = g.getFontMetrics();
                    g.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
                    g.dispose();
                }
            };
            b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false);
            b.setFont(Look.f(14, false));
            FontMetrics fm = b.getFontMetrics(Look.f(14, true));
            b.setPreferredSize(new Dimension(fm.stringWidth(names[i]) + Math.round(38 * Look.scale / (20 / 13f)), Math.round(38 * Look.scale / (20 / 13f))));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> { sel[0] = ix; paint.run(); if (onPick != null) onPick.accept(ix); });
            bs[i] = b;
            p.add(b);
        }
        paint.run();
        p.putClientProperty("refresh", paint);
        return p;
    }

    /** A combo box shown as a row of pill buttons. The combo box stays the model (anything reading it keeps working) but is not shown. */
    static JComponent chipsFor(final JComboBox<String> box) { return chipsFor(box, 0); }

    /** Like chipsFor, but every label is cut to its first {@code abbrev} letters (0 = whole), so a row such as the weekdays stays on one line. */
    static JComponent chipsFor(final JComboBox<String> box, int abbrev) {
        String[] names = new String[box.getItemCount()];
        for (int i = 0; i < names.length; i++) { names[i] = box.getItemAt(i); if (abbrev > 0 && names[i].length() > abbrev) names[i] = names[i].substring(0, abbrev); }
        final int[] sel = {Math.max(0, box.getSelectedIndex())};
        final JComponent p = chips(names, sel, box::setSelectedIndex);
        box.addActionListener(e -> { sel[0] = Math.max(0, box.getSelectedIndex()); Runnable r = (Runnable) p.getClientProperty("refresh"); if (r != null) r.run(); });
        return p;
    }

    private static int parse(String v, int def) { try { return Integer.parseInt(v); } catch (NumberFormatException e) { return def; } }

    private static void reopen(Ctx ctx) {
        SettingsPanel.resume = "look";      // the window is rebuilt with the new colours; come back to the same card
        ctx.restyle();
    }
}
