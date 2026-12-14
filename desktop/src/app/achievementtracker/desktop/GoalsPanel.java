package app.achievementtracker.desktop;

import app.achievementtracker.core.Extras;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * The Goals page: every goal you set (and every achievement you pinned with the star) with its progress bar, on a page of its own.
 * Goals can be dragged to reorder them, edited, removed and added here; the filters show the ones still running, the finished ones or the pinned achievements.
 */
final class GoalsPanel extends JPanel {
    private final Ctx ctx;
    private String filter = "all";

    GoalsPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    void rebuild() {
        removeAll();
        final Store s = ctx.store();
        final List<Extras.Goal> goals = Extras.goals(s);
        int done = 0, pins = 0;
        for (Extras.Goal g : goals) {
            if (Extras.progress(s, g, ctx.now(), ctx.tz()) >= g.target) done++;
            if (g.isPin()) pins++;
        }

        JPanel col = new JPanel(new BorderLayout(0, 12));
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));

        // ---- header: the title with a count, and the button to add one
        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);
        head.add(Look.label(goals.isEmpty() ? "Set a target and watch the bar fill." : (goals.size() - done) + " running  \u00B7  " + done + " done", 13, Look.muted, false), BorderLayout.CENTER);
        JPanel add = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        add.setOpaque(false);
        add.add(Look.button("Add a goal", true, e -> HighlightsPanel.editGoal(ctx, null, () -> ctx.changed())));
        head.add(add, BorderLayout.EAST);

        // ---- filters
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        String[][] defs = {{"all", "All " + goals.size()}, {"run", "Running " + (goals.size() - done)}, {"done", "Done " + done}, {"pin", "Pinned achievements " + pins}};
        for (final String[] d : defs) chips.add(Look.button(d[1], filter.equals(d[0]), e -> { filter = d[0]; rebuild(); }));
        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(chips, BorderLayout.CENTER);

        // ---- the goals
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        int shown = 0;
        for (final Extras.Goal g : goals) {
            long p = Extras.progress(s, g, ctx.now(), ctx.tz());
            boolean fin = p >= g.target;
            if (filter.equals("run") && fin) continue;
            if (filter.equals("done") && !fin) continue;
            if (filter.equals("pin") && !g.isPin()) continue;
            rows.add(tile(s, g, p, fin));
            shown++;
        }
        if (goals.isEmpty()) rows.add(Look.wrapped("No goals yet. Use Add a goal to set a target, like 5,000 achievements or 20 games finished. You can also pin an achievement with the star on a game's Achievements tab.", 13, Look.muted));
        else if (shown == 0) rows.add(Look.wrapped("Nothing here.", 13, Look.muted));
        if (filter.equals("all")) HighlightsPanel.reorderable(rows, ctx, true);       // dragging only makes sense while every goal is on show
        col.add(top, BorderLayout.NORTH);
        col.add(rows, BorderLayout.CENTER);
        JPanel hold = new JPanel(new BorderLayout());
        hold.setOpaque(false);
        hold.add(col, BorderLayout.NORTH);
        add(Look.scroll(ProfilePanel.wrapTop(hold)), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /** One goal as a card: its title and numbers, the bar, and the Edit and Remove buttons. */
    private JComponent tile(final Store s, final Extras.Goal g, long p, boolean done) {
        Look.Card tile = new Look.Card(new BorderLayout(0, 8), 14);
        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        top.add(new Look.Marquee((done ? "✓  " : "") + Extras.title(s, g), 14, done ? Look.acc : Look.text, true), BorderLayout.CENTER);
        top.add(Look.label(g.isPin() ? (done ? "Collected" : "Pinned achievement") : Look.num(Math.min(p, g.target * 100)) + " / " + Look.num(g.target), 12, Look.muted, false), BorderLayout.EAST);
        tile.add(top, BorderLayout.NORTH);
        JPanel bot = new JPanel(new BorderLayout(10, 0));
        bot.setOpaque(false);
        JPanel mid = new JPanel(new GridBagLayout());
        mid.setOpaque(false);
        mid.add(new Look.Bar(Math.min(1.0, (double) p / Math.max(1, g.target)), 8), new GridBagConstraints(0, 0, 1, 1, 1, 1, GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 0, 0, 0), 0, 0));
        bot.add(mid, BorderLayout.CENTER);
        JPanel acts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        acts.setOpaque(false);
        if (!g.isPin()) acts.add(Look.button("Edit", false, e -> HighlightsPanel.editGoal(ctx, g, () -> ctx.changed())));
        acts.add(Look.button("Remove", false, e -> {
            List<Extras.Goal> rest = Extras.goals(s);
            int i = HighlightsPanel.indexOf(rest, g);
            if (i >= 0) rest.remove(i);
            Extras.saveGoals(s, rest);
            ctx.changed();
        }));
        bot.add(acts, BorderLayout.EAST);
        tile.add(bot, BorderLayout.CENTER);
        JPanel r = new JPanel(new BorderLayout());
        r.setOpaque(false);
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        r.add(tile, BorderLayout.CENTER);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.round(110 * Look.scale)));
        r.putClientProperty("goal", g);
        return r;
    }
}
