package app.achievementtracker.desktop;

import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;
import app.achievementtracker.core.RaClient;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.AchPins;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.StoreInfo;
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
    /** Opens the game on its Achievements tab with that achievement searched for, so it is the one in view. */
    static void show(final Ctx ctx, final int key, final String kind, final String achievement) {
        if (achievement != null && !achievement.isEmpty()) { startTab = "ach"; AchTab.preset = achievement; }
        show(ctx, key, kind);
    }

    private static String startTab = "overview";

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
        final JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(14, 20, 18, 20));

        // ---- the four tabs: Overview, Achievements, Notes and (Steam only) Cards. Each is built the first time it is opened.
        final java.util.List<String[]> tabs = new java.util.ArrayList<>();
        tabs.add(new String[]{"overview", "Overview"});
        tabs.add(new String[]{"ach", "Achievements"});
        tabs.add(new String[]{"notes", "Notes"});
        final String[] current = {"overview"};
        if (steam && !noCards(store, key)) tabs.add(new String[]{"cards", "Cards"});     // a game without cards has no Cards tab
        final CardLayout cl = new CardLayout();
        final JPanel pages = new JPanel(cl);
        pages.setOpaque(false);
        final Runnable[] saveNote = new Runnable[1];
        final java.util.Set<String> built = new java.util.HashSet<>();
        final JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        bar.setOpaque(false);
        final String fTitle = title, fBanner = bannerUrl, fNoteKey = noteKey, fStatus = statusNow;
        final String[][] fStats = stats;
        final List<Missing> fMiss = miss;
        final java.util.function.Consumer<String> open = new java.util.function.Consumer<String>() {
            @Override public void accept(String id0) {
                String id = id0;
                boolean have = false;
                for (String[] t : tabs) if (t[0].equals(id)) have = true;
                if (!have) id = "overview";
                current[0] = id;
                if (built.add(id)) {
                    JComponent c;
                    if (id.equals("overview")) c = overviewTab(ctx, store, steam, sg, key, fTitle, fBanner, fStatus, fStats, fMiss, this);
                    else if (id.equals("ach")) c = AchTab.build(ctx, steam, key, fTitle);
                    else if (id.equals("notes")) c = NotesTab.build(ctx, store, fNoteKey, saveNote);
                    else c = CardsTab.build(ctx, key);
                    pages.add(c, id);
                    pages.revalidate();
                }
                cl.show(pages, id);
                bar.removeAll();
                for (String[] t : tabs) bar.add(tabButton(t[1], t[0].equals(id), t[0], this));
                bar.revalidate();
                bar.repaint();
            }
        };
        String first = startTab;
        startTab = "overview";
        open.accept(first);
        StoreInfo known = StoreInfo.cached(store, key);
        if (steam && tabs.size() == 4 && (known == null || (!known.cardsKnown && !known.fresh(System.currentTimeMillis())))) {      // not known yet: ask the store, and drop the tab if the game has no cards
            new SwingWorker<StoreInfo, Void>() {
                @Override protected StoreInfo doInBackground() {
                    try { return StoreInfo.fetch(new DesktopHttp(), store, key, System.currentTimeMillis()); } catch (Exception e) { return null; }
                }
                @Override protected void done() {
                    try {
                        StoreInfo i = get();
                        if (i != null && i.cardsKnown && !i.cards) { tabs.removeIf(t -> t[0].equals("cards")); open.accept(current[0]); }
                    } catch (Exception e) { /* keep the tab */ }
                }
            }.execute();
        }
        root.add(bar, BorderLayout.NORTH);
        root.add(pages, BorderLayout.CENTER);

        d.setContentPane(root);
        d.onClose(() -> { if (saveNote[0] != null) saveNote[0].run(); });
        d.setSize(1600, 1000);
        d.setMinimumSize(new Dimension(860, 560));
        d.setLocationRelativeTo(ctx.frame());
        d.setVisible(true);
    }

    /** One tab button; the open tab is drawn as the primary button. */
    /** True when we already know the game has no trading cards: the store says so, or a look at its card page found none. */
    private static boolean noCards(Store store, int appid) {
        StoreInfo si = StoreInfo.cached(store, appid);
        if (si != null && si.cardsKnown) return !si.cards;
        app.achievementtracker.core.TradingCards.Info ci = app.achievementtracker.core.TradingCards.load(store, appid);
        return ci != null && !ci.has();
    }

    private static JButton tabButton(String label, boolean on, final String id, final java.util.function.Consumer<String> open) {
        return Look.button(label, on, e -> open.accept(id));
    }

    /** The Overview tab: the banner and numbers on the left, on the right the quick facts and the play buttons. */
    private static JComponent overviewTab(final Ctx ctx, final Store store, final boolean steam, final Game sg, final int key, String title, String bannerUrl, String statusNow, String[][] stats, List<Missing> miss, final java.util.function.Consumer<String> open) {
        JPanel row = new JPanel(new BorderLayout(18, 0));
        row.setOpaque(false);
        JPanel left = new JPanel(new BorderLayout(0, 16));
        left.setOpaque(false);
        left.add(header(ctx, store, steam, sg, title, bannerUrl, statusNow, stats), BorderLayout.NORTH);
        row.add(left, BorderLayout.CENTER);
        row.add(overviewRight(ctx, store, steam, sg, key, miss, open), BorderLayout.EAST);
        return row;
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

    /** The right-hand card of the Overview: a few quick facts (each opens its tab), the achievement sets when the game has any, and the play buttons. */
    private static JComponent overviewRight(final Ctx ctx, final Store store, final boolean steam, final Game sg, final int key, List<Missing> miss, final java.util.function.Consumer<String> open) {
        Look.Card list = new Look.Card(new BorderLayout(0, 10), 18);
        list.add(Look.label("At a glance", 16, Look.text, true), BorderLayout.NORTH);
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));
        final java.util.List<app.achievementtracker.core.Rarity.Own> mine = app.achievementtracker.core.Rarity.forGame(store, steam ? key : -key);
        col.add(fact("Achievements still needed", miss.isEmpty() ? (steam && sg.total <= 0 ? "No list yet. Press Update now." : "None. You have them all.") : miss.size() + " left", "ach", open));
        if (!mine.isEmpty()) col.add(fact("Your rarest unlock", mine.get(0).name + (mine.get(0).pct >= 0 ? "  \u00B7  " + String.format(java.util.Locale.US, "%.1f%%", mine.get(0).pct) : ""), "ach", open));
        if (steam) {
            app.achievementtracker.core.TradingCards.Info ci = app.achievementtracker.core.TradingCards.load(store, key);
            col.add(fact("Trading cards", ci == null ? (noCards(store, key) ? "None for this game" : "Open to see them") : !ci.has() ? "None for this game" : ci.owned() + " of " + ci.cards.size() + " collected" + (ci.drops > 0 ? "  \u00B7  " + ci.drops + (ci.drops == 1 ? " drop left" : " drops left") : ""), "cards", open));
        }
        String note = store.pref(steam ? "note:" + key : "rnote:" + key, "");
        col.add(fact("Notes", note.trim().isEmpty() ? "Nothing written yet" : firstLine(note), "notes", open));
        if (steam) addSets(col, store, key, steam, ctx);
        JComponent top = ProfilePanel.wrapTop(col);
        top.setBackground(Look.c(Look.card));
        final JScrollPane sp = Look.scroll(top);
        sp.getViewport().setBackground(Look.c(Look.card));
        list.add(sp, BorderLayout.CENTER);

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
        list.setPreferredSize(new Dimension(Math.round(560 * Look.scale), 100));
        return list;
    }

    private static String firstLine(String note) {
        String l = note.trim().split("\n", 2)[0].replaceAll("[#*_~>\\[\\]]", "").trim();
        return l.length() > 60 ? l.substring(0, 58) + "\u2026" : l;
    }

    /** One quick fact: a small heading and its value; clicking it opens the tab it belongs to. */
    private static JComponent fact(String heading, String value, final String tab, final java.util.function.Consumer<String> open) {
        JPanel p = new JPanel(new BorderLayout(0, 2)) {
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
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        p.add(Look.label(heading, 11, Look.muted, false), BorderLayout.NORTH);
        p.add(Look.label(value, 14, Look.text, true), BorderLayout.CENTER);
        p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        p.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { open.accept(tab); } });
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        wrap.add(p, BorderLayout.CENTER);
        return wrap;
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
        if (pinKey != null) east.add(pinStar(ctx, pinKey, m.name), BorderLayout.WEST);       // the star: pin this achievement to your Goals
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

    /** The star on an achievement you still need: click to pin it to your Goals, click again to unpin. */
    static JComponent pinStar(final Ctx ctx, final int pinKey, final String name) {
        final JComponent star = new JComponent() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                boolean on = AchPins.has(ctx.store(), pinKey, name);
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
                AchPins.toggle(ctx.store(), pinKey, name);
                star.repaint();
                ctx.changed();
            }
        });
        return star;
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

    static String date(long sec) {
        return sec <= 0 ? "-" : DAY.format(Instant.ofEpochSecond(sec).atZone(ZoneId.systemDefault()));
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    static void open(String url) {
        try { Desktop.getDesktop().browse(new java.net.URI(url)); } catch (Exception e) { /* no browser available */ }
    }
}
