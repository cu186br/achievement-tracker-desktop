package app.achievementtracker.desktop;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;
import app.achievementtracker.core.RaClient;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.AchPins;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** The game info window: banner and numbers on the left with your notes below them, the achievements you still need on the right. */
final class GameInfo {
    private GameInfo() { }

    private static final String[] STATUSES = {"Auto", "Backlog", "Active", "Idle", "Completed"};
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d, yyyy");

    /** Opens the window for a Steam game (kind "steam", key = appid) or a RetroAchievements game (any other kind, key = game id). */
    static void show(final Ctx ctx, final int key, final String kind) {
        final Store store = ctx.store();
        final boolean steam = kind.equals("steam");
        String title, bannerUrl, noteKey, statusNow = "";
        String[][] stats;
        List<Missing> miss;
        final Game sg = steam ? store.game(key) : null;
        final RetroGame rg = steam ? null : store.retroGame(key);
        if (steam) {
            if (sg == null) return;
            title = sg.name;
            bannerUrl = SteamClient.bannerUrl(sg.appid);
            miss = withoutRetired(store, sg.appid);
            noteKey = "note:" + sg.appid;
            long now = System.currentTimeMillis() / 1000;
            statusNow = sg.effectiveStatus(now, Updater.idleDays(store));
            stats = steamStats(sg);
        } else {
            if (rg == null) return;
            title = rg.title;
            bannerUrl = !rg.banner.isEmpty() ? RaClient.mediaUrl(rg.banner) : RaClient.mediaUrl(rg.icon);
            miss = store.missing(-rg.id);
            noteKey = "rnote:" + rg.id;
            stats = retroStats(store, rg);
        }

        final Sheet d = new Sheet(ctx.frame(), title);
        JPanel root = new JPanel(new BorderLayout(18, 0));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));

        // ---- left: header card + notes
        JPanel left = new JPanel(new BorderLayout(0, 16));
        left.setOpaque(false);
        left.add(header(ctx, store, steam, sg, title, bannerUrl, statusNow, stats), BorderLayout.NORTH);

        // ---- right: what is still missing
        final JComponent list = achievementsCard(ctx, store, steam, sg, key, miss);
        root.add(list, BorderLayout.EAST);

        // ---- notes, under the numbers
        final Runnable[] saveNote = new Runnable[1];
        left.add(notesCard(ctx, store, noteKey, saveNote), BorderLayout.CENTER);
        root.add(left, BorderLayout.CENTER);

        d.setContentPane(root);
        d.onClose(saveNote[0]);
        d.setSize(1600, 1000);
        d.setMinimumSize(new Dimension(860, 560));
        d.setLocationRelativeTo(ctx.frame());
        d.setVisible(true);
    }

    /** A RetroAchievements game's title, for a question about it. */
    private static String title0(Store store, int key) { RetroGame r = store.retroGame(key); return r == null ? "this game" : r.title; }

    /** The numbers under the banner of a Steam game: collected, done, left, hours and the last dates. */
    private static String[][] steamStats(Game sg) {
            int left = Math.max(0, sg.total - sg.collected);
            return new String[][]{
                {"Collected", sg.total > 0 ? sg.collected + " / " + sg.total : sg.noStats ? "No achievements" : "Not checked"},
                {"Done", sg.total > 0 ? Math.round(sg.collected * 100.0 / sg.total) + "%" : "-"},
                {"Left", sg.total > 0 ? String.valueOf(left) : "-"},
                {"Hours", String.format("%.1f", sg.hours)},
                {"Last played", date(sg.lastPlayed)},
                {"Last unlock", date(sg.lastUnlock)}};
    }

    /** The numbers under the banner of a RetroAchievements game, including the three point systems side by side. */
    private static String[][] retroStats(Store store, RetroGame rg) {
            double played = app.achievementtracker.core.ManualHours.retro(store, rg.id);
            return new String[][]{
                {"Collected", rg.collected + " / " + rg.total},
                {"Done", rg.total > 0 ? Math.round(rg.collected * 100.0 / rg.total) + "%" : "-"},
                {"Hardcore achievements", String.valueOf(rg.hardcore)},
                // the three point systems, side by side: points earned in hardcore, points earned in softcore only, and RetroPoints (rarity-weighted, hardcore only)
                {"Hardcore points", rg.ptsHc >= 0 ? rg.ptsHc + (rg.ptsTotal > 0 ? " / " + rg.ptsTotal : "") : "-"},
                {"Softcore points", rg.pts >= 0 ? String.valueOf(rg.pts - Math.max(0, rg.ptsHc)) : "-"},
                {"RetroPoints", rg.ptsTrue >= 0 ? rg.ptsTrue + (rg.ptsTrueTotal > 0 ? " / " + rg.ptsTrueTotal : "") : "-"},
                {"Console", rg.console.isEmpty() ? "-" : rg.console},
                {"Hours", played > 0 ? String.format("%.1f", played) : "-"},
                {"Last award", date(rg.lastAward)}};
    }

    /** The right-hand card: the achievements you still need (grouped by set when the game has sets), your rarest unlocks, and the play buttons. */
    private static JComponent achievementsCard(final Ctx ctx, final Store store, final boolean steam, final Game sg, final int key, List<Missing> miss) {
        final JComponent[] rareHead = new JComponent[1];
        Look.Card list = new Look.Card(new BorderLayout(0, 10), 18);
        JPanel lh = new JPanel(new BorderLayout());
        lh.setOpaque(false);
        final JLabel lhTitle = (JLabel) Look.label("Achievements you still need", 16, Look.text, true);
        final JLabel lhCount = (JLabel) Look.label(miss.size() + " left", 12, Look.muted, false);
        lh.add(lhTitle, BorderLayout.WEST);
        lh.add(lhCount, BorderLayout.EAST);
        list.add(lh, BorderLayout.NORTH);
        final java.util.List<app.achievementtracker.core.Rarity.Own> mine = app.achievementtracker.core.Rarity.forGame(store, steam ? key : -key);
        if (miss.isEmpty() && mine.isEmpty() && !(steam && app.achievementtracker.core.Sets.has(store, key))) {
            list.add(Look.label(steam && sg.total <= 0 ? "No achievement list yet. Press Update now." : "Nothing left. You have them all.", 13, Look.muted, false), BorderLayout.CENTER);
        } else {
            JPanel col = new JPanel();
            col.setOpaque(false);
            col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
            col.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));
            final boolean hasSets = steam && !app.achievementtracker.core.Sets.progress(store, key).isEmpty();
            if (steam) addSets(col, store, key, steam, ctx);
            if (hasSets) { /* with sets, the achievements show under the set that is open, not in one long list */ }
            else if (miss.isEmpty()) {
                JComponent none = Look.label("Nothing left. You have them all.", 13, Look.muted, false);
                none.setAlignmentX(Component.LEFT_ALIGNMENT);
                col.add(none);
                col.add(Box.createVerticalStrut(10));
            }
            for (Missing m : hasSets ? java.util.Collections.<Missing>emptyList() : miss) {
                JComponent c = row(m, steam, ctx, steam ? key : -key);
                c.setAlignmentX(Component.LEFT_ALIGNMENT);
                col.add(c);
                col.add(Box.createVerticalStrut(8));
            }
            if (!mine.isEmpty()) {
                JComponent h = Look.label("Your rarest unlocks in this game", 16, Look.text, true);
                h.setAlignmentX(Component.LEFT_ALIGNMENT);
                h.setBorder(BorderFactory.createEmptyBorder(10, 0, 8, 0));
                rareHead[0] = h;
                col.add(h);
                for (app.achievementtracker.core.Rarity.Own o : mine) {
                    JComponent c = row(new Missing(o.name, o.desc, o.pct), true, ctx, null);
                    c.setAlignmentX(Component.LEFT_ALIGNMENT);
                    col.add(c);
                    col.add(Box.createVerticalStrut(8));
                }
            }
            JComponent top = ProfilePanel.wrapTop(col);
            top.setBackground(Look.c(Look.card));
            final JScrollPane sp = Look.scroll(top);
            sp.getViewport().setBackground(Look.c(Look.card));
            list.add(sp, BorderLayout.CENTER);
            if (!mine.isEmpty() && rareHead[0] != null) {
                final int nMine = mine.size(), nMiss = miss.size();
                final JComponent rh = rareHead[0];
                // once the "rarest unlocks" heading has scrolled up past the top, it takes the place of the card's own title
                sp.getViewport().addChangeListener(ev -> {
                    int y = SwingUtilities.convertPoint(rh.getParent(), rh.getLocation(), sp.getViewport().getView()).y;
                    boolean past = y <= sp.getViewport().getViewPosition().y + 2;
                    String t = past ? "Your rarest unlocks in this game" : "Achievements you still need";
                    String c = past ? nMine + " shown" : nMiss + " left";
                    if (!lhTitle.getText().equals(t)) { lhTitle.setText(t); lhCount.setText(c); }
                });
            }
        }
        JPanel go = new JPanel(new GridLayout(1, 0, 8, 0));
        go.setOpaque(false);
        if (steam) { go.add(Look.button("Play in Steam", false, e -> SteamLink.play(ctx.frame(), key))); go.add(Look.button("Open store page", false, e -> SteamLink.openStore(key))); }
        else {
            final app.achievementtracker.core.Models.RetroGame rgx = store.retroGame(key);
            final String conx = rgx == null ? "" : rgx.console, namex = rgx == null ? "this game" : rgx.title;
            go.add(Look.button("Play in emulator", false, e -> Emu.play(ctx.frame(), store, key, namex, conx, null)));
            go.add(Look.button("Open on RetroAchievements", false, e -> open("https://retroachievements.org/game/" + key)));
        }
        if (PlayedHours.allowed(store, steam ? "steam" : "retro", key)) {
            // hours no tracker can count (a borrowed game, a retro game): typed in by hand, then the sheet is opened again so the number shows
            go.add(Look.button("Set played hours", false, e -> { if (PlayedHours.edit(ctx.frame(), store, steam ? "steam" : "retro", key, steam ? sg.name : title0(store, key))) { Sheet.closeAll(); show(ctx, key, steam ? "steam" : "retro"); } }));
        }
        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        if (steam && app.achievementtracker.core.NowPlaying.seconds(store, key) > 0) south.add(Look.label("Time watched by this program: " + Emu.duration(app.achievementtracker.core.NowPlaying.seconds(store, key)), 12, Look.muted, false), BorderLayout.NORTH);
        if (!steam && app.achievementtracker.core.Emulators.seconds(store, key) > 0) south.add(Look.label("Played in the emulator from this program: " + Emu.duration(app.achievementtracker.core.Emulators.seconds(store, key)), 12, Look.muted, false), BorderLayout.NORTH);
        south.add(go, BorderLayout.CENTER);
        list.add(south, BorderLayout.SOUTH);
        list.setPreferredSize(new Dimension(Math.round(640 * Look.scale), 100));
        return list;
    }

    /** The notes card: a text box saved with its button, and by the returned Runnable (saveOut[0]) when the window closes. */
    private static JComponent notesCard(final Ctx ctx, final Store store, final String noteKey, Runnable[] saveOut) {
        Look.Card notes = new Look.Card(new BorderLayout(0, 10), 18);
        notes.add(Look.label("Notes", 16, Look.text, true), BorderLayout.NORTH);
        final JTextArea note = new JTextArea(store.pref(noteKey, ""));
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        note.setFont(Look.f(13, false));
        note.setBackground(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.45)));
        note.setForeground(Look.c(Look.text));
        note.setCaretColor(Look.c(Look.text));
        note.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JScrollPane nsp = Look.scroll(note);
        nsp.getViewport().setBackground(note.getBackground());
        notes.add(nsp, BorderLayout.CENTER);
        JPanel nb = new JPanel(new GridLayout(0, 1, 0, 8));
        nb.setOpaque(false);
        final Runnable saveNote = () -> { if (!note.getText().equals(store.pref(noteKey, ""))) { store.setPref(noteKey, note.getText()); ctx.changed(); } };
        nb.add(Look.button("Save", true, e -> { saveNote.run(); ctx.say("Saved"); }));
        notes.add(nb, BorderLayout.SOUTH);
        saveOut[0] = saveNote;
        return notes;
    }

    private static JComponent header(final Ctx ctx, final Store store, boolean steam, final Game sg, String title, final String bannerUrl, String statusNow, String[][] stats) {
        Look.Card card = new Look.Card(new BorderLayout(0, 14), 16);
        final JComponent[] pic = new JComponent[1];
        pic[0] = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(100, Math.round(210 * Look.scale)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                Shape clip = new Look.RR(0, 0, getWidth(), getHeight(), 14, 14);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.5)));
                g.fill(clip);
                BufferedImage img = steam && sg != null ? Images.first(SteamClient.bannerUrls(sg.appid), sg.appid, () -> SwingUtilities.invokeLater(() -> pic[0].repaint())) : Images.get(bannerUrl, () -> SwingUtilities.invokeLater(() -> pic[0].repaint()));
                if (img != null) { g.clip(clip); Images.cover(g, img, 0, 0, getWidth(), getHeight()); }
                g.dispose();
            }
        };
        card.add(pic[0], BorderLayout.NORTH);

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel t = Look.label("<html><body style='width:480px'>" + esc(title) + "</body></html>", 22, Look.text, true);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(t);
        info.add(Box.createVerticalStrut(8));
        if (steam) {
            JPanel st = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            st.setOpaque(false);
            st.setAlignmentX(Component.LEFT_ALIGNMENT);
            final JLabel dot = new JLabel() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    String hex = Look.statusColours(store).get(String.valueOf(sg.effectiveStatus(System.currentTimeMillis() / 1000, Updater.idleDays(store))).toUpperCase(java.util.Locale.ROOT));
                    if (hex != null) { g.setColor(Look.c(hex)); g.fillOval(2, 2, getWidth() - 4, getHeight() - 4); }
                    g.dispose();
                }
            };
            dot.setPreferredSize(new Dimension(16, 16));
            st.add(dot);
            final JComboBox<String> box = new JComboBox<>(STATUSES);
            Look.style(box);
            box.setPreferredSize(new Dimension(Math.round(150 * Look.scale), Math.round(34 * Look.scale)));
            String cur = sg.status == null || sg.status.isEmpty() ? "Auto" : sg.status.substring(0, 1) + sg.status.substring(1).toLowerCase(java.util.Locale.ROOT);
            box.setSelectedItem(cur);
            box.addActionListener(e -> {
                String v = String.valueOf(box.getSelectedItem());
                sg.status = v.equals("Auto") ? "" : v.toUpperCase(java.util.Locale.ROOT);
                store.saveGame(sg);
                dot.repaint();
                ctx.changed();
            });
            st.add(box);
            st.add(Look.label(sg.status == null || sg.status.isEmpty() ? "Currently " + statusNow.toLowerCase(java.util.Locale.ROOT) + " (chosen automatically)" : "Set by you", 12, Look.muted, false));
            info.add(st);
            info.add(Box.createVerticalStrut(12));
        }
        JPanel grid = new JPanel(new GridLayout(0, 3, 18, 10));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (String[] s : stats) {
            JPanel c = new JPanel(new GridLayout(2, 1, 0, 0));
            c.setOpaque(false);
            c.add(Look.label(s[0], 11, Look.muted, false));
            c.add(Look.label(s[1], 15, Look.text, true));
            grid.add(c);
        }
        info.add(grid);
        card.add(info, BorderLayout.CENTER);
        return card;
    }

    /** One achievement you still need, as its own rounded card. */
    private static JComponent row(final Missing m, boolean steam, final Ctx ctx, final Integer pinKey) {
        JPanel p = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                Shape r = new Look.RR(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 14, 14);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.45)));
                g.fill(r);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.line, 0.6)));
                g.draw(r);
                g.dispose();
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JPanel text = new JPanel(new BorderLayout(0, 3));
        text.setOpaque(false);
        text.add(Look.label(m.name, 14, Look.text, true), BorderLayout.NORTH);
        if (!m.desc.isEmpty()) text.add(Look.wrapped(m.desc, 12, Look.muted), BorderLayout.CENTER);
        p.add(text, BorderLayout.CENTER);
        JPanel east = new JPanel(new BorderLayout(10, 0));
        east.setOpaque(false);
        p.add(east, BorderLayout.EAST);
        if (pinKey != null) {                                  // the star: pin this achievement to your Goals
            final JComponent star = new JComponent() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    boolean on = AchPins.has(ctx.store(), pinKey, m.name);
                    g.setColor(on ? new Color(0xf0c24b) : Look.c(Look.muted));
                    java.awt.geom.Path2D.Double sp = new java.awt.geom.Path2D.Double();
                    double cx = getWidth() / 2.0, cy = getHeight() / 2.0, r = Math.min(getWidth(), getHeight()) * 0.42;
                    for (int i = 0; i < 10; i++) {
                        double a = -Math.PI / 2 + i * Math.PI / 5, rr = i % 2 == 0 ? r : r * 0.45;
                        if (i == 0) sp.moveTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr); else sp.lineTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr);
                    }
                    sp.closePath();
                    if (on) g.fill(sp); else { g.setStroke(new BasicStroke(1.5f)); g.draw(sp); }
                    g.dispose();
                }
                @Override public Dimension getPreferredSize() { int d = Math.round(26 * Math.max(1f, Look.scale)); return new Dimension(d, d); }
            };
            star.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            star.setToolTipText("Pin to your Goals (click again to unpin)");
            star.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    AchPins.toggle(ctx.store(), pinKey, m.name);
                    star.repaint();
                    ctx.changed();
                }
            });
            east.add(star, BorderLayout.WEST);
        }
        String right = steam ? (m.pct >= 0 ? String.format("%.1f%%", m.pct) : "") : (m.points > 0 ? m.points + " pts" : "");
        if (!right.isEmpty()) {
            JPanel r = new JPanel(new GridLayout(2, 1, 0, 3));
            r.setOpaque(false);
            JLabel a = Look.label(right, 14, Look.acc, true);
            a.setHorizontalAlignment(SwingConstants.RIGHT);
            JLabel b = Look.label(steam ? "of players" : "points", 11, Look.muted, false);
            b.setHorizontalAlignment(SwingConstants.RIGHT);
            r.add(a);
            r.add(b);
            east.add(r, BorderLayout.CENTER);
        }
        return p;
    }

    /** The achievements still to unlock, without ones the developer has retired (nobody can earn them any more). */
    private static java.util.List<Missing> withoutRetired(Store store, int appid) {
        java.util.Set<String> gone = app.achievementtracker.core.Sets.archived(store, appid);
        if (gone.isEmpty()) return store.missing(appid);
        java.util.List<Missing> out = new java.util.ArrayList<>();
        for (Missing m : store.missing(appid)) if (!gone.contains(m.name)) out.add(m);
        return out;
    }

    /** Steam achievement sets: one line with a bar for each set the developer made (base game, each DLC), when the game has any. */
    private static void addSets(JPanel col, Store store, int appid, boolean steam, Ctx ctx) {
        java.util.List<app.achievementtracker.core.Sets.Progress> sets = app.achievementtracker.core.Sets.progress(store, appid);
        if (sets.isEmpty()) return;
        JComponent h = Look.label("Achievement sets", 16, Look.text, true);
        h.setAlignmentX(Component.LEFT_ALIGNMENT);
        h.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        col.add(h);
        JComponent hint = Look.label("Click a set to see its achievements.", 12, Look.muted, false);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        col.add(hint);
        final java.util.Map<String, Missing> locked = new java.util.HashMap<>();
        for (Missing m : store.missing(appid)) locked.put(m.name, m);
        final java.util.Map<String, app.achievementtracker.core.Rarity.Own> earned = new java.util.HashMap<>();
        for (app.achievementtracker.core.Rarity.Own o : app.achievementtracker.core.Rarity.forGame(store, appid)) earned.put(o.name, o);
        earned.putAll(app.achievementtracker.core.Earned.forGame(store, appid));          // everything earned, for games with sets
        for (final app.achievementtracker.core.Sets.Progress p : sets) {
            final JPanel block = new JPanel();
            block.setOpaque(false);
            block.setLayout(new BoxLayout(block, BoxLayout.Y_AXIS));
            block.setAlignmentX(Component.LEFT_ALIGNMENT);

            final JPanel body = new JPanel();
            body.setOpaque(false);
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            body.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.setBorder(BorderFactory.createEmptyBorder(8, 14, 2, 0));
            body.setVisible(false);
            for (String n : p.all) {
                boolean gone = p.retired.contains(n);
                JComponent c;
                Missing m = locked.get(n);
                if (m != null) c = row(m, true, ctx, appid);
                else {
                    app.achievementtracker.core.Rarity.Own o = earned.get(n);
                    c = earnedRow(n, o == null ? "" : o.desc, o == null ? -1 : o.pct, gone);
                }
                c.setAlignmentX(Component.LEFT_ALIGNMENT);
                body.add(c);
                body.add(Box.createVerticalStrut(6));
            }

            final JLabel arrow = Look.label("\u25B8", 13, Look.muted, true);
            JPanel row = new JPanel(new BorderLayout(10, 4));
            row.setOpaque(false);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            row.setMaximumSize(new Dimension(Short.MAX_VALUE, Math.round(60 * Look.scale)));
            String tags = (p.dlcAppId > 0 ? "  DLC" : "") + (p.archived ? "  Retired" : "") + (p.done() ? "  Complete" : "");
            JPanel top = new JPanel(new BorderLayout(8, 0));
            top.setOpaque(false);
            top.add(arrow, BorderLayout.WEST);
            top.add(Look.label(p.name + tags, 13, p.done() ? Look.acc : Look.text, true), BorderLayout.CENTER);
            top.add(Look.label(p.collected + " / " + p.total, 12, Look.muted, false), BorderLayout.EAST);
            row.add(top, BorderLayout.NORTH);
            row.add(new Look.Bar(p.total == 0 ? 0 : p.collected / (double) p.total, 8), BorderLayout.CENTER);
            row.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    body.setVisible(!body.isVisible());
                    arrow.setText(body.isVisible() ? "\u25BE" : "\u25B8");
                    block.revalidate();
                    block.repaint();
                }
            });
            block.add(row);
            block.add(body);
            block.add(Box.createVerticalStrut(10));
            col.add(block);
        }
    }

    /** One achievement you already have, shown quietly under its set. */
    private static JComponent earnedRow(String name, String desc, double pct, boolean retired) {
        JPanel p = new JPanel(new BorderLayout(14, 0)) {
            @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
        JPanel text = new JPanel(new BorderLayout(0, 2));
        text.setOpaque(false);
        text.add(Look.label("\u2713  " + name, 13, Look.acc, true), BorderLayout.NORTH);
        if (!desc.isEmpty()) text.add(Look.wrapped(desc, 12, Look.muted), BorderLayout.CENTER);
        p.add(text, BorderLayout.CENTER);
        String right = (pct >= 0 ? String.format("%.1f%%  ", pct) : "") + (retired ? "Retired" : "Earned");
        p.add(Look.label(right, 12, Look.muted, false), BorderLayout.EAST);
        return p;
    }

    private static String date(long sec) {
        return sec <= 0 ? "-" : DAY.format(Instant.ofEpochSecond(sec).atZone(ZoneId.systemDefault()));
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    private static void open(String url) {
        try { Desktop.getDesktop().browse(new java.net.URI(url)); } catch (Exception e) { /* no browser available */ }
    }
}
