package app.achievementtracker.desktop;

import app.achievementtracker.core.Badges;
import app.achievementtracker.core.Metrics;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;
import app.achievementtracker.core.Xp;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Map;

/** The levels screen: where you are, how XP is earned, the road from level 1 to 100, every badge with its XP, and prestige. */
final class LevelsPanel extends JPanel {
    private final Ctx ctx;

    LevelsPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    void rebuild() {
        removeAll();
        final Store s = ctx.store();
        final Xp.Profile p = Xp.profile(s);
        Map<String, Long> m = Metrics.compute(s, ctx.now(), ctx.tz());

        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));

        col.add(top(p));
        col.add(Box.createVerticalStrut(14));

        JPanel two = new JPanel(new GridLayout(1, 2, 14, 0));
        two.setOpaque(false);
        two.add(earnCard(m));
        two.add(roadCard(p));
        two.setAlignmentX(LEFT_ALIGNMENT);
        two.setMaximumSize(new Dimension(Integer.MAX_VALUE, 520));
        two.setPreferredSize(new Dimension(100, 520));
        col.add(two);
        col.add(Box.createVerticalStrut(14));
        col.add(badgesCard());
        col.add(Box.createVerticalStrut(14));
        col.add(prestigeCard(p));
        add(Look.scroll(ProfilePanel.wrapTop(col)), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    // ---- where you are ----------------------------------------------------------------------------

    private JComponent top(final Xp.Profile p) {
        Look.Card card = new Look.Card(new BorderLayout(20, 0), 20);
        card.setAlignmentX(LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        JPanel ring = new JPanel(new GridBagLayout());
        ring.setOpaque(false);
        ring.add(new ProfilePanel.LevelRing(p, 118));
        if (Look.ringOn) card.add(ring, BorderLayout.WEST);

        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        String head = p.prestige > 0 ? "★ " + Xp.prestigeName(p.prestige) + " " + p.prestige + "  •  " + p.title : p.title;
        JLabel title = Look.label(head, 24, p.prestige > 0 ? Look.prestigeColour(p.prestige) : Look.text, true);
        JLabel lvl = Look.label("Level " + p.level + " of " + Xp.MAX_LEVEL, 14, Look.acc, true);
        Look.Bar bar = new Look.Bar(p.frac, 12);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 12));
        String line = p.maxed ? "Level " + Xp.MAX_LEVEL + " reached. You can prestige."
            : Look.num(p.xp - p.levelStart) + " / " + Look.num(p.levelEnd - p.levelStart) + " XP in this level   •   " + Look.num(p.toNext()) + " to level " + (p.level + 1);
        JLabel nums = Look.count(line, 12, Look.muted, false);
        JLabel total = Look.count(Look.num(p.total) + " XP earned in all" + (p.prestige > 0 ? "   •   " + Look.num(p.xp) + " since your last prestige" : "")
            + "   •   " + Look.num(Xp.forLevel(Xp.MAX_LEVEL) - Math.min(p.xp, Xp.forLevel(Xp.MAX_LEVEL))) + " XP to level " + Xp.MAX_LEVEL, 12, Look.muted, false);
        for (JComponent c : new JComponent[]{title, lvl, bar, nums, total}) c.setAlignmentX(LEFT_ALIGNMENT);
        mid.add(Box.createVerticalGlue());
        mid.add(title);
        mid.add(Box.createVerticalStrut(2));
        mid.add(lvl);
        mid.add(Box.createVerticalStrut(12));
        mid.add(bar);
        mid.add(Box.createVerticalStrut(6));
        mid.add(nums);
        mid.add(Box.createVerticalStrut(3));
        mid.add(total);
        mid.add(Box.createVerticalGlue());
        card.add(mid, BorderLayout.CENTER);
        return card;
    }

    // ---- how XP is earned -------------------------------------------------------------------------

    private JComponent earnCard(Map<String, Long> m) {
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 18);
        card.add(Look.label("How you earn XP", 17, Look.text, true), BorderLayout.NORTH);
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        long steamAch = m.get("steam_ach"), raAch = m.get("ra_ach"), steamDone = m.get("steam_done"), mast = m.get("ra_mastered"), hours = m.get("hours");
        rows.add(earnRow("Steam achievement", "10 XP", Look.num(steamAch) + " so far"));
        rows.add(earnRow("Finish a Steam game (100%)", "+100 XP", Look.num(steamDone) + " finished"));
        rows.add(earnRow("Time played", "1 XP per 2 hours", Look.num(hours) + " hours"));
        rows.add(earnRow("RetroAchievements achievement", "10 XP", Look.num(raAch) + " so far"));
        rows.add(earnRow("Hardcore achievement", "+5 XP each", "on top of the 10"));
        rows.add(earnRow("Complete a retro game", "+100 XP", "all achievements, any mode"));
        rows.add(earnRow("Master a retro game", "+250 XP", Look.num(mast) + " mastered"));
        rows.add(earnRow("Daily challenges", "20 to 120 XP", "four new ones every day"));
        rows.add(earnRow("Weekly and monthly challenges", "100 to 800 XP", "new every Monday and on the 1st"));
        rows.add(earnRow("All challenges in a category", "+100 / +300 / +800 XP", "daily / weekly / monthly bonus"));
        rows.add(earnRow("Badges", "+" + Badges.XP_BUILTIN + " XP", "+" + Badges.XP_CUSTOM + " for badges you make"));
        rows.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 16));          // keep the XP amounts clear of the scroll bar
        JScrollPane sp = Look.scroll(rows);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setOpaque(false);
        sp.setOpaque(false);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JComponent earnRow(String what, String xp, String note) {
        JPanel r = new JPanel(new BorderLayout(10, 0));
        r.setOpaque(false);
        r.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Look.c(ThemeMath.mix(Look.card, Look.line, 0.7))), BorderFactory.createEmptyBorder(8, 0, 8, 0)));
        JPanel left = new JPanel(new GridLayout(2, 1, 0, 1));
        left.setOpaque(false);
        left.add(Look.label(what, 13, Look.text, true));
        left.add(Look.label(note, 11, Look.muted, false));
        r.add(left, BorderLayout.CENTER);
        JLabel v = Look.label(xp, 13, Look.acc, true);
        v.setHorizontalAlignment(SwingConstants.RIGHT);
        r.add(v, BorderLayout.EAST);
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        return r;
    }

    // ---- the road ---------------------------------------------------------------------------------

    private JComponent roadCard(final Xp.Profile p) {
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 18);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Look.label("Level road", 17, Look.text, true), BorderLayout.WEST);
        head.add(Look.label("XP needed in total", 11, Look.muted, false), BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        final DefaultListModel<Integer> model = new DefaultListModel<>();
        for (int l = 1; l <= Xp.MAX_LEVEL; l++) model.addElement(l);
        JList<Integer> list = new JList<>(model);
        list.setBackground(Look.c(Look.card));
        list.setFixedCellHeight(Math.round(40 * Look.scale));
        list.setSelectionModel(new DefaultListSelectionModel() { @Override public void setSelectionInterval(int a, int b) { /* for reading */ } });
        list.setCellRenderer((l, lv, i, sel, foc) -> road(lv, p));
        JScrollPane sp = Look.scroll(list);
        sp.getViewport().setBackground(Look.c(Look.card));
        card.add(sp, BorderLayout.CENTER);
        SwingUtilities.invokeLater(() -> list.ensureIndexIsVisible(Math.min(Xp.MAX_LEVEL - 1, p.level + 4)));
        return card;
    }

    private JComponent road(int level, Xp.Profile p) {
        boolean now = level == p.level, done = level < p.level;
        boolean newTitle = level == 1 || !Xp.title(level).equals(Xp.title(level - 1));
        JPanel r = new JPanel(new BorderLayout(12, 0));
        r.setOpaque(true);
        r.setBackground(Look.c(now ? ThemeMath.mix(Look.card, Look.acc, 0.22) : Look.card));
        r.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        JLabel n = Look.label(String.valueOf(level), 15, now ? Look.acc : done ? Look.muted : Look.text, true);
        n.setPreferredSize(new Dimension(Math.round(38 * Look.scale), 20));
        JPanel west = new JPanel(new BorderLayout(8, 0));
        west.setOpaque(false);
        west.add(n, BorderLayout.WEST);
        west.add(new TitleIcon(Xp.titleIndex(level), 24, done || now), BorderLayout.CENTER);
        r.add(west, BorderLayout.WEST);
        JPanel mid = new JPanel(new GridLayout(1, 1));
        mid.setOpaque(false);
        mid.add(Look.label(newTitle ? Xp.title(level) + "  •  new title" : (done ? "✓ " : "") + Xp.title(level), 13, newTitle ? Look.acc : done ? Look.muted : Look.text, newTitle || now));
        r.add(mid, BorderLayout.CENTER);
        JLabel xp = Look.label(Look.num(Xp.forLevel(level)) + " XP" + (now ? "   YOU" : ""), 12, now ? Look.acc : Look.muted, now);
        xp.setHorizontalAlignment(SwingConstants.RIGHT);
        r.add(xp, BorderLayout.EAST);
        return r;
    }

    // ---- badges -----------------------------------------------------------------------------------

    private JComponent badgesCard() {
        final List<Badges.Badge> all = Badges.all(ctx.store(), ctx.now(), ctx.tz());
        int earned = 0;
        long xp = 0;
        for (Badges.Badge b : all) if (b.earned) { earned++; xp += b.custom ? Badges.XP_CUSTOM : Badges.XP_BUILTIN; }
        Look.Card card = new Look.Card(new BorderLayout(0, 12), 18);
        card.setAlignmentX(LEFT_ALIGNMENT);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Look.label("Badges and their XP", 17, Look.text, true), BorderLayout.WEST);
        head.add(Look.label(earned + " of " + all.size() + " earned   •   " + Look.num(xp) + " XP from badges", 12, Look.muted, false), BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(0, 2, 14, 10));
        grid.setOpaque(false);
        for (final Badges.Badge b : all) grid.add(badgeRow(b));
        JPanel hold = new JPanel(new BorderLayout());
        hold.setOpaque(false);
        hold.add(grid, BorderLayout.NORTH);
        JScrollPane sp = Look.scrollCapped(hold, Math.round(430 * Look.scale));      // a window onto the long list: scroll it instead of stretching the page
        sp.getVerticalScrollBar().setUnitIncrement(30);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    private JComponent badgeRow(final Badges.Badge b) {
        JPanel r = new JPanel(new BorderLayout(12, 0));
        r.setOpaque(true);
        r.setBackground(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.35)));
        r.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 14));
        r.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        r.add(new Look.BadgeIcon(b, 46), BorderLayout.WEST);
        JPanel mid = new JPanel();
        mid.setOpaque(false);
        mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel name = Look.label(b.name, 13, b.earned ? Look.text : Look.muted, true);
        JLabel desc = Look.label(b.desc.isEmpty() ? "Reach " + Look.num(b.at) + " " + Metrics.label(b.metric).toLowerCase(java.util.Locale.ROOT) : b.desc, 11, Look.muted, false);
        Look.Bar bar = new Look.Bar(b.frac(), 6);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        for (JComponent c : new JComponent[]{name, desc, bar}) c.setAlignmentX(LEFT_ALIGNMENT);
        mid.add(name);
        mid.add(desc);
        mid.add(Box.createVerticalStrut(5));
        mid.add(bar);
        r.add(mid, BorderLayout.CENTER);
        JPanel right = new JPanel(new GridLayout(2, 1, 0, 2));
        right.setOpaque(false);
        JLabel xp = Look.label("+" + (b.custom ? Badges.XP_CUSTOM : Badges.XP_BUILTIN) + " XP", 12, b.earned ? Look.acc : Look.muted, true);
        JLabel st = Look.label(b.earned ? "Earned" : Math.round(b.frac() * 100) + "%", 11, Look.muted, false);
        xp.setHorizontalAlignment(SwingConstants.RIGHT);
        st.setHorizontalAlignment(SwingConstants.RIGHT);
        right.add(xp);
        right.add(st);
        r.add(right, BorderLayout.EAST);
        r.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { Dialogs.badgeDetail(ctx, b); }
        });
        return r;
    }

    // ---- prestige ---------------------------------------------------------------------------------

    private JComponent prestigeCard(final Xp.Profile p) {
        Look.Card card = new Look.Card(new BorderLayout(20, 0), 20);
        card.setAlignmentX(LEFT_ALIGNMENT);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel t = Look.label("Prestige", 17, Look.text, true);
        JComponent body = Look.wrapped("Level " + Xp.MAX_LEVEL + " is the top. When you get there you can prestige: your level goes back to 1 and you earn a prestige star "
            + "(Bronze, Silver, Gold, Platinum, Diamond, then Mythic). Your badges, games, achievements, challenges, showcase and total XP all stay. "
            + "Level badges count every level you have climbed, so they stay earned.", 12, Look.muted);
        JPanel stars = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 0));
        stars.setOpaque(false);
        for (int i = 1; i <= 6; i++) {
            JPanel tile = new JPanel(new BorderLayout(0, 4));
            tile.setOpaque(false);
            JLabel l = Look.label(i <= 5 ? Xp.prestigeName(i) : Xp.prestigeName(i) + " (6+)", 12, p.prestige >= i ? Look.prestigeColour(i) : Look.muted, p.prestige >= i);
            l.setHorizontalAlignment(SwingConstants.CENTER);
            tile.add(Look.trophyIcon(i, 76, p.prestige >= i), BorderLayout.CENTER);
            tile.add(l, BorderLayout.SOUTH);
            stars.add(tile);
        }
        for (JComponent c : new JComponent[]{t, body, stars}) c.setAlignmentX(LEFT_ALIGNMENT);
        text.add(t);
        text.add(Box.createVerticalStrut(4));
        text.add(body);
        text.add(Box.createVerticalStrut(10));
        text.add(stars);
        card.add(text, BorderLayout.CENTER);
        JPanel right = new JPanel(new GridBagLayout());
        right.setOpaque(false);
        JButton b = Look.button(p.maxed ? "Prestige now" : Look.num(Xp.forLevel(Xp.MAX_LEVEL) - p.xp) + " XP to go", p.maxed, e -> {
            if (!p.maxed) return;
            Sfx.prewarm("prestige:" + (p.prestige + 1), null);                // made while the question is on screen
            if (!Sheet.confirm(ctx.frame(), "Prestige to " + Xp.prestigeName(p.prestige + 1) + " " + (p.prestige + 1) + "?\n\nYour level goes back to 1. Everything else you have earned stays.", "Prestige", "Prestige")) return;
            final long before = p.xp;
            DevTools.rememberPrestige(ctx.store());                     // lets Developer tools put the old count back
            final int now = Xp.prestigeNow(ctx.store());                 // saved first, so the animation can be skipped or closed safely
            final long toNext = Xp.profile(ctx.store()).toNext();
            PrestigeAnim.play(ctx.frame(), ctx.store(), now, before, toNext, ctx::changed);
        });
        b.setEnabled(p.maxed);
        right.add(b);
        card.add(right, BorderLayout.EAST);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        return card;
    }
}
