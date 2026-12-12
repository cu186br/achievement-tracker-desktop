package app.achievementtracker.desktop;

import app.achievementtracker.core.Extras;
import app.achievementtracker.core.History;
import app.achievementtracker.core.Insights;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** One page for what is worth a look: this week, goals, what to finish next, rare achievements, a timeline, tags, pins and the last update. */
final class HighlightsPanel extends JPanel {
    private final Ctx ctx;

    HighlightsPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    void rebuild() {
        removeAll();
        JPanel col = new JPanel(new BorderLayout());
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));
        JPanel grid = new JPanel(new Wall());
        grid.setOpaque(false);
        grid.add(weekCard());
        grid.add(goalsCard());
        grid.add(nextCard());
        grid.add(rareCard());
        grid.add(ownedRareCard());
        grid.add(timelineCard());
        grid.add(updateCard());
        JPanel top = new JPanel(new BorderLayout(0, 14));
        top.setOpaque(false);
        top.add(grid, BorderLayout.NORTH);
        col.add(top, BorderLayout.NORTH);
        add(Look.scroll(ProfilePanel.wrapTop(col)), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /** The cards in one or two columns; each goes under the shorter column, so there are no gaps from uneven heights. */
    private static final class Wall implements LayoutManager {
        private static final int GAP = 14;

        private Dimension place(Container parent, boolean apply) {
            Insets in = parent.getInsets();
            int w = Math.max(300, (parent.getWidth() > 0 ? parent.getWidth() : 900) - in.left - in.right);
            int n = w >= Math.round(1000 * Math.max(1f, Look.scale)) ? 2 : 1;
            int cw = (w - GAP * (n - 1)) / n;
            int[] top = new int[n];
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                int k = 0;
                for (int i = 1; i < n; i++) if (top[i] < top[k]) k = i;
                c.setSize(cw, 10);
                c.validate();                                   // text that wraps needs its width before its height is asked
                int h = c.getPreferredSize().height;
                if (apply) c.setBounds(in.left + k * (cw + GAP), in.top + top[k], cw, h);
                top[k] += h + GAP;
            }
            int tall = 0;
            for (int t : top) tall = Math.max(tall, t);
            return new Dimension(w, Math.max(0, tall - GAP) + in.top + in.bottom);
        }

        @Override public void addLayoutComponent(String name, Component comp) { }
        @Override public void removeLayoutComponent(Component comp) { }
        @Override public Dimension preferredLayoutSize(Container parent) { return place(parent, false); }
        @Override public Dimension minimumLayoutSize(Container parent) { return new Dimension(300, 100); }
        @Override public void layoutContainer(Container parent) { place(parent, true); }
    }

    // ---- pieces ---------------------------------------------------------------------------------

    private static JPanel card(String title, String right) {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(new Look.Marquee(title, 16, Look.text, true), BorderLayout.CENTER);
        if (right != null) head.add(Look.label(right, 12, Look.muted, false), BorderLayout.EAST);
        c.add(head, BorderLayout.NORTH);
        return c;
    }

    private static JPanel body() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private static JComponent line(String left, String right, boolean accent) {
        JPanel r = new JPanel(new BorderLayout(10, 0));
        r.setOpaque(false);
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        r.add(new Look.Marquee(left, 13, Look.text, false), BorderLayout.CENTER);
        if (right != null) r.add(Look.label(right, 12, accent ? Look.acc : Look.muted, accent), BorderLayout.EAST);
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height + 4));
        return r;
    }

    private static JComponent note(String text) {
        JComponent l = Look.wrapped(text, 12, Look.muted);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private static String date(long sec) { return History.label(Math.floorDiv(sec, 86400L)); }

    private JComponent open(JComponent c, final int key) {
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { GameInfo.show(ctx, key, "steam"); } });
        return c;
    }

    // ---- this week ------------------------------------------------------------------------------

    private JComponent weekCard() {
        Extras.Recap w = Extras.week(ctx.store(), ctx.now(), ctx.tz());
        JPanel c = card("This week", "last 7 days");
        JPanel b = body();
        b.add(line("Achievements gained", w.gained == null ? "not enough history yet" : (w.gained >= 0 ? "+" : "") + w.gained, true));
        b.add(line("Games you unlocked in", String.valueOf(w.gamesUnlocked), false));
        b.add(line("Games finished", String.valueOf(w.gamesFinished), false));
        b.add(line("Games you played", String.valueOf(w.gamesPlayed), false));
        for (Game g : w.top) b.add(open(line("   " + g.name, g.collected + " / " + g.total, false), g.appid));
        c.add(b, BorderLayout.CENTER);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        bb.add(Look.button("Yearly recap", false, e -> recapSheet(Extras.year(ctx.store(), ctx.now(), ctx.tz()))));
        bb.add(Look.button("Weekly recap", false, e -> recapSheet(Extras.week(ctx.store(), ctx.now(), ctx.tz()))));
        c.add(bb, BorderLayout.SOUTH);
        return c;
    }

    /** The recap as a card in the window: the figures, then your most-played and most recently unlocked games. */
    private void recapSheet(Extras.Recap r) {
        JFrame f = ctx.frame();
        final Sheet sh = new Sheet(f, r.title);
        JPanel b = body();
        b.setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));
        b.add(line("Achievements gained", r.gained == null ? "not enough history yet" : (r.gained >= 0 ? "+" : "") + r.gained, true));
        b.add(line("Games you unlocked something in", String.valueOf(r.gamesUnlocked), false));
        b.add(line("Games you finished", String.valueOf(r.gamesFinished), false));
        b.add(line("Games you played", String.valueOf(r.gamesPlayed), false));
        b.add(line("Total hours across your library", Look.num(Math.round(r.hours)), false));
        b.add(Box.createVerticalStrut(10));
        b.add(Look.label("Most recent unlocks", 14, Look.text, true));
        for (Game g : r.top) b.add(line(g.name, g.collected + " / " + g.total + "   " + date(g.lastUnlock), false));
        if (r.top.isEmpty()) b.add(note("Nothing unlocked in this period."));
        b.add(Box.createVerticalStrut(10));
        b.add(Look.label("Most hours", 14, Look.text, true));
        for (Game g : r.mostHours) b.add(line(g.name, String.format("%.1f h", g.hours), false));
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Look.c(Look.bg));
        root.add(Look.scroll(b), BorderLayout.CENTER);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        bb.setOpaque(false);
        bb.add(Look.button("Done", true, e -> sh.dispose()));
        root.add(bb, BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(560, 560);
        sh.setVisible(true);
    }

    // ---- goals ----------------------------------------------------------------------------------

    private JComponent goalsCard() {
        final Store s = ctx.store();
        final List<Extras.Goal> goals = Extras.goals(s);
        JPanel c = card("Goals", goals.isEmpty() ? null : goals.size() + (goals.size() == 1 ? " goal" : " goals"));
        JPanel b = body();
        if (goals.isEmpty()) b.add(note("Set a target, like 5,000 achievements or 20 games finished, and watch the bar fill."));
        for (final Extras.Goal g : goals) {
            long p = Extras.progress(s, g, ctx.now(), ctx.tz());
            boolean done = p >= g.target;
            JPanel r = new JPanel(new BorderLayout(8, 2));
            r.setOpaque(false);
            r.setAlignmentX(LEFT_ALIGNMENT);
            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            top.add(new Look.Marquee((done ? "✓  " : "") + Extras.title(s, g), 13, done ? Look.acc : Look.text, true), BorderLayout.CENTER);
            top.add(Look.label(Look.num(Math.min(p, g.target * 100)) + " / " + Look.num(g.target), 12, Look.muted, false), BorderLayout.EAST);
            r.add(top, BorderLayout.NORTH);
            r.add(new Look.Bar(Math.min(1.0, (double) p / g.target), 8), BorderLayout.CENTER);
            r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
            r.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
            r.putClientProperty("goal", g);
            b.add(r);
        }
        reorderable(b, ctx, true);
        c.add(Look.scrollCapped(ProfilePanel.wrapClear(b), Math.round(300 * Math.max(1f, Look.scale))), BorderLayout.CENTER);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        if (!goals.isEmpty()) bb.add(Look.button("Edit goals", false, e -> manageGoals(ctx)));
        bb.add(Look.button("Add a goal", true, e -> addGoal(ctx)));
        c.add(bb, BorderLayout.SOUTH);
        return c;
    }

    static void addGoal(final Ctx ctx) { editGoal(ctx, null, null); }

    /** Lists every goal with Edit and Remove, for the Profile page. */
    static void manageGoals(final Ctx ctx) {
        final Store s = ctx.store();
        final Sheet sh = new Sheet(ctx.frame(), "Your goals");
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        final List<Extras.Goal> goals = Extras.goals(s);
        if (goals.isEmpty()) rows.add(Look.wrapped("No goals yet. Use Add a goal to set one.", 13, Look.muted));
        for (final Extras.Goal g : goals) {
            long p = Extras.progress(s, g, ctx.now(), ctx.tz());
            boolean done = p >= g.target;
            Look.Card tile = new Look.Card(new BorderLayout(0, 6), 12);          // each goal looks like the goals on the cards
            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            top.add(new Look.Marquee((done ? "\u2713  " : "") + Extras.title(s, g), 13, done ? Look.acc : Look.text, true), BorderLayout.CENTER);
            top.add(Look.label(Look.num(Math.min(p, g.target * 100)) + " / " + Look.num(g.target), 12, Look.muted, false), BorderLayout.EAST);
            tile.add(top, BorderLayout.NORTH);
            JPanel bot = new JPanel(new BorderLayout(10, 0));
            bot.setOpaque(false);
            JPanel mid = new JPanel(new GridBagLayout());                 // keeps the bar level with the buttons
            mid.setOpaque(false);
            mid.add(new Look.Bar(Math.min(1.0, (double) p / g.target), 8), new GridBagConstraints(0, 0, 1, 1, 1, 1, GridBagConstraints.CENTER, GridBagConstraints.HORIZONTAL, new Insets(0, 0, 0, 0), 0, 0));
            bot.add(mid, BorderLayout.CENTER);
            JPanel acts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            acts.setOpaque(false);
            if (!g.isPin()) acts.add(Look.button("Edit", false, e -> { sh.dispose(); editGoal(ctx, g, () -> manageGoals(ctx)); }));
            acts.add(Look.button("Remove", false, e -> {
                List<Extras.Goal> rest = Extras.goals(s);
                int i2 = indexOf(rest, g);
                if (i2 >= 0) rest.remove(i2);
                Extras.saveGoals(s, rest);
                sh.dispose();
                ctx.changed();
                manageGoals(ctx);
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
            rows.add(r);
        }
        reorderable(rows, ctx, false);
        if (!goals.isEmpty()) rows.add(Box.createVerticalStrut(4));
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        root.add(Look.scroll(ProfilePanel.wrapClear(rows)), BorderLayout.CENTER);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        bb.add(Look.button("Add a goal", false, e -> { sh.dispose(); editGoal(ctx, null, () -> manageGoals(ctx)); }));
        bb.add(Look.button("Done", true, e -> sh.dispose()));
        root.add(bb, BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(Math.round(820 * Math.max(1f, Look.scale * 0.8f)), Math.round(720 * Math.max(1f, Look.scale * 0.8f)));
        sh.setVisible(true);
    }

    /** A goal row being carried: it lifts off the list as a card with a shadow that follows the pointer, and its place shows as a dashed outline. */
    private static final class Lift {
        Component row;
        JComponent overlay;
        JLayeredPane lp;
        java.awt.image.BufferedImage img;
        Dimension size;
        Insets pad = new Insets(0, 0, 0, 0);
        int grabY, pointerY;
        boolean moved;
        Dimension oldPref;
        Cursor oldCursor;

        void start(Component r, MouseEvent e) {
            row = r;
            JRootPane rp = SwingUtilities.getRootPane(r);
            if (rp == null) return;
            lp = rp.getLayeredPane();
            size = r.getSize();
            if (size.width <= 0 || size.height <= 0) return;
            if (r instanceof JComponent && ((JComponent) r).getBorder() != null) pad = ((JComponent) r).getBorder().getBorderInsets(r);
            img = new java.awt.image.BufferedImage(size.width, size.height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Look.c(Look.card));                                     // a solid card to carry, whatever is behind the row
            g.fillRoundRect(0, 0, size.width, size.height - pad.bottom, 14, 14);
            r.paint(g);
            g.dispose();
            grabY = e.getPoint().y;
            Point inRow = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), r);
            grabY = inRow.y;
            pointerY = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), lp).y;
            oldPref = r.isPreferredSizeSet() ? r.getPreferredSize() : null;
            r.setPreferredSize(size);                                          // the slot keeps its size once the card is hidden
            for (Component k : ((Container) r).getComponents()) k.setVisible(false);
            oldCursor = r.getCursor();
            r.setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));          // a list row only moves up and down
            overlay = new JComponent() {
                @Override public boolean contains(int x, int y) { return false; }        // never takes the mouse
                @Override protected void paintComponent(Graphics g0) {
                    if (row == null || img == null) return;
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    Point at = SwingUtilities.convertPoint(row.getParent(), row.getLocation(), lp);
                    int w = size.width, h = size.height - pad.bottom;
                    g.setColor(Look.c(Look.line));                                 // where it will land
                    g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{5, 5}, 0));
                    g.draw(new Look.RR(at.x + 0.5f, at.y + 0.5f, w - 1, h - 1, 14, 14));
                    int top = Math.max(0, Math.min(lp.getHeight() - h, pointerY - grabY)), left = at.x;
                    for (int i = 10; i >= 1; i--) {                                // a soft shadow under the lifted card
                        g.setColor(new Color(0, 0, 0, 9 + (10 - i) * 2));
                        g.fill(new Look.RR(left - i + 2, top - i + 9, w + 2 * i - 4, h + 2 * i - 4, 14 + i, 14 + i));
                    }
                    double sc = 1.03;
                    g.translate(left + w / 2.0, top + h / 2.0);
                    g.scale(sc, sc);
                    g.translate(-(left + w / 2.0), -(top + h / 2.0));
                    g.drawImage(img, left, top, null);
                    g.setColor(Look.c(Look.acc));
                    g.setStroke(new BasicStroke(1.6f));
                    g.draw(new Look.RR(left + 0.8f, top + 0.8f, w - 1.6f, h - 1.6f, 14, 14));
                    g.dispose();
                }
            };
            overlay.setBounds(0, 0, lp.getWidth(), lp.getHeight());
            lp.add(overlay, JLayeredPane.DRAG_LAYER);
            lp.repaint();
        }

        void drag(MouseEvent e) {
            pointerY = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), lp).y;
            if (overlay != null) overlay.repaint();
        }

        void end() {
            if (overlay != null) { lp.remove(overlay); lp.repaint(); overlay = null; }
            if (row != null) {
                for (Component k : ((Container) row).getComponents()) k.setVisible(true);
                row.setPreferredSize(oldPref);
                row.setCursor(oldCursor);
                row.revalidate();
                row.repaint();
            }
            img = null;
            row = null;
        }
    }

    /**
     * Lets the goal rows in this column be dragged up and down by clicking on them (not on their buttons).
     * Each row carries its goal as the "goal" property; the new order is saved when the mouse is let go.
     */
    private static void reorderable(final JPanel rows, final Ctx ctx, final boolean refresh) {
        final Lift lift = new Lift();
        for (final Component row : rows.getComponents()) {
            if (!(row instanceof JComponent) || ((JComponent) row).getClientProperty("goal") == null) continue;
            hookDrag(row, row, rows, lift, ctx, refresh);
        }
    }

    private static void hookDrag(final Component part, final Component row, final JPanel rows, final Lift lift, final Ctx ctx, final boolean refresh) {
        if (part instanceof AbstractButton) return;
        part.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter m = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e) || lift.row != null) return;
                lift.moved = false;
                lift.start(row, e);
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (lift.row != row || lift.overlay == null) return;
                lift.drag(e);
                int y = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), rows).y;
                int from = -1, to = -1;
                Component[] all = rows.getComponents();
                for (int i = 0; i < all.length; i++) {
                    if (all[i] == row) from = i;
                    if (all[i] instanceof JComponent && ((JComponent) all[i]).getClientProperty("goal") != null && y >= all[i].getY() && y < all[i].getY() + all[i].getHeight()) to = i;
                }
                if (from >= 0 && to >= 0 && to != from) {
                    rows.remove(row);
                    rows.add(row, to);
                    rows.revalidate(); rows.repaint();
                    lift.moved = true;
                }
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (lift.row != row) return;
                lift.end();
                if (!lift.moved) return;
                List<Extras.Goal> order = new ArrayList<>();
                for (Component c : rows.getComponents()) if (c instanceof JComponent && ((JComponent) c).getClientProperty("goal") instanceof Extras.Goal) order.add((Extras.Goal) ((JComponent) c).getClientProperty("goal"));
                Extras.saveGoals(ctx.store(), order);
                if (refresh) ctx.changed();
            }
        };
        part.addMouseListener(m);
        part.addMouseMotionListener(m);
        if (part instanceof Container) for (Component k : ((Container) part).getComponents()) hookDrag(k, row, rows, lift, ctx, refresh);
    }

    private static int indexOf(List<Extras.Goal> l, Extras.Goal g) {
        for (int i = 0; i < l.size(); i++) if (l.get(i).type.equals(g.type) && l.get(i).target == g.target && l.get(i).appid == g.appid && l.get(i).name.equals(g.name)) return i;
        return -1;
    }

    /** The goal form: a new goal when old is null, otherwise the goal changed in place. after runs when the form closes (saved or not). */
    static void editGoal(final Ctx ctx, final Extras.Goal old, final Runnable after) { new GoalForm(ctx, old).open(after); }

    /**
     * The "New goal" / "Edit goal" window: a game box with suggestions as you type (empty means all games together), what to count and the target.
     * The list of things to count depends on whether a game is picked, so it is filled again every time the pick changes.
     */
    private static final class GoalForm {
        final Ctx ctx;
        final Extras.Goal old;                                          // the goal being edited, null for a new one
        final Sheet sh;
        final List<Game> pick = new ArrayList<>();                      // every game that can be picked, by name
        final Game[] chosen = new Game[1];                              // the game picked from the suggestions, null for "any game"
        final boolean[] setting = {false};                              // true while the box is filled by code, so that does not count as typing
        final JTextField game = Look.field("", 10, false);
        final DefaultListModel<Game> model = new DefaultListModel<>();
        final JList<Game> sug = new JList<>(model);
        final JScrollPane sugBox = new JScrollPane(sug);
        final JComboBox<String> type = new JComboBox<>();
        final JTextField target = Look.field("", 10, false);
        final JLabel msg = Look.label(" ", 12, Look.muted, false);
        final String[][][] kinds = {null};                              // the (id, name) pairs now in the "what to count" box

        GoalForm(Ctx ctx, Extras.Goal old) {
            this.ctx = ctx;
            this.old = old;
            sh = new Sheet(ctx.frame(), old == null ? "New goal" : "Edit goal");
            for (Game x : ctx.store().games()) if (x.total > 0 || x.hours > 0) pick.add(x);
            pick.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        }

        /** Builds the window, shows it and waits until it is closed; then runs after (saved or not). */
        void open(Runnable after) {
            styleSuggestions();
            Look.style(type);
            fillTypes();
            if (old != null) fillFromGoal();
            wireTyping();
            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBackground(Look.c(Look.bg));
            root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
            root.add(formPanel(), BorderLayout.NORTH);
            root.add(buttonRow(), BorderLayout.SOUTH);
            sh.setContentPane(root);
            sh.setSize(620, 600);
            sh.setVisible(true);                                            // waits here until the form is closed
            if (after != null) after.run();
        }

        /** The look of the suggestion list under the game box. It starts hidden. */
        private void styleSuggestions() {
            sug.setBackground(Look.c(Look.side));
            sug.setForeground(Look.c(Look.text));
            sug.setFont(Look.f(13, false));
            sug.setFixedCellHeight(Math.round(26 * Look.scale));
            sug.setVisibleRowCount(6);
            sug.setCellRenderer(new DefaultListCellRenderer() {
                @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                    JLabel c = (JLabel) super.getListCellRendererComponent(l, ((Game) v).name, i, sel, f);
                    c.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                    c.setBackground(Look.c(sel ? Look.acc : Look.side));
                    c.setForeground(Look.c(sel ? Look.bg : Look.text));
                    return c;
                }
            });
            sug.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            sugBox.setBorder(BorderFactory.createLineBorder(Look.c(Look.line)));
            Look.bar(sugBox);
            sugBox.setPreferredSize(new Dimension(100, Math.round(26 * Look.scale) * 6 + 2));
            sugBox.setVisible(false);
        }

        /** Refills "what to count": all games together have their own kinds of goal, a single game has others. */
        private void fillTypes() {
            kinds[0] = chosen[0] == null ? Extras.GOAL_TYPES : Extras.GAME_TYPES;
            type.removeAllItems();
            for (String[] t : kinds[0]) type.addItem(t[1]);
        }

        /** Fills the form with the goal being edited. */
        private void fillFromGoal() {
            Game was = null;
            if (old.appid != 0) for (Game x : pick) if (x.appid == old.appid) was = x;
            if (was != null) { chosen[0] = was; setting[0] = true; game.setText(was.name); setting[0] = false; fillTypes(); }
            for (int i = 0; i < kinds[0].length; i++) if (kinds[0][i][0].equals(old.type)) type.setSelectedIndex(i);
            target.setText(String.valueOf(old.target));
        }

        /** Takes the highlighted suggestion as the picked game. */
        private void choose() {
            Game g = sug.getSelectedValue();
            if (g == null) return;
            chosen[0] = g;
            setting[0] = true; game.setText(g.name); setting[0] = false;
            sugBox.setVisible(false);
            fillTypes();
            msg.setText(" ");
            sh.getContentPane().revalidate();
        }

        /** Typing in the game box filters the suggestions (names that start with it first); arrow keys, Enter, Tab and a click pick one. */
        private void wireTyping() {
            game.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                void changed() {
                    if (setting[0]) return;
                    if (chosen[0] != null) { chosen[0] = null; fillTypes(); }      // typing again drops the earlier pick
                    String q = game.getText().trim().toLowerCase(java.util.Locale.ROOT);
                    model.clear();
                    if (!q.isEmpty()) {
                        List<Game> starts = new ArrayList<>(), has = new ArrayList<>();
                        for (Game x : pick) { String n = x.name.toLowerCase(java.util.Locale.ROOT); if (n.startsWith(q)) starts.add(x); else if (n.contains(q)) has.add(x); }
                        for (Game x : starts) model.addElement(x);
                        for (Game x : has) model.addElement(x);
                        if (!model.isEmpty()) sug.setSelectedIndex(0);
                    }
                    sugBox.setPreferredSize(new Dimension(100, Math.round(26 * Look.scale) * Math.max(1, Math.min(6, model.size())) + 2));
                    sugBox.setVisible(!model.isEmpty());
                    sh.getContentPane().revalidate();
                }
                @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { changed(); }
                @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { changed(); }
                @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { changed(); }
            });
            game.addKeyListener(new KeyAdapter() {
                @Override public void keyPressed(KeyEvent e) {
                    if (!sugBox.isVisible()) return;
                    int i = sug.getSelectedIndex();
                    if (e.getKeyCode() == KeyEvent.VK_DOWN) { sug.setSelectedIndex(Math.min(model.size() - 1, i + 1)); sug.ensureIndexIsVisible(sug.getSelectedIndex()); e.consume(); }
                    else if (e.getKeyCode() == KeyEvent.VK_UP) { sug.setSelectedIndex(Math.max(0, i - 1)); sug.ensureIndexIsVisible(sug.getSelectedIndex()); e.consume(); }
                    else if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_TAB) { choose(); e.consume(); }
                }
            });
            sug.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { int i = sug.locationToIndex(e.getPoint()); if (i >= 0) { sug.setSelectedIndex(i); choose(); } }
            });
        }

        /** The fields: game (with its suggestions under it), what to count, target and a message line. */
        private JPanel formPanel() {
            JPanel form = new JPanel(new GridBagLayout());
            form.setOpaque(false);
            GridBagConstraints g = new GridBagConstraints();
            g.insets = new Insets(6, 0, 6, 12);
            g.fill = GridBagConstraints.HORIZONTAL;
            g.gridx = 0; g.gridy = 0; form.add(Look.label("Game", 13, Look.text, false), g);
            g.gridx = 1; g.weightx = 1; form.add(game, g);
            g.gridx = 1; g.gridy = 1; g.insets = new Insets(0, 0, 6, 12); form.add(sugBox, g);
            g.insets = new Insets(6, 0, 6, 12);
            g.gridx = 1; g.gridy = 2; form.add(Look.label("Empty = all games together", 11, Look.muted, false), g);
            g.gridx = 0; g.gridy = 3; g.weightx = 0; form.add(Look.label("What to count", 13, Look.text, false), g);
            g.gridx = 1; g.weightx = 1; form.add(type, g);
            g.gridx = 0; g.gridy = 4; g.weightx = 0; form.add(Look.label("Target", 13, Look.text, false), g);
            g.gridx = 1; g.weightx = 1; form.add(target, g);
            g.gridx = 1; g.gridy = 5; form.add(msg, g);
            return form;
        }

        /** Cancel and Add / Save. Save checks the game and the number first and says what is wrong in the message line. */
        private JPanel buttonRow() {
            JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            bb.setOpaque(false);
            bb.add(Look.button("Cancel", false, e -> sh.dispose()));
            bb.add(Look.button(old == null ? "Add" : "Save", true, e -> {
                long n;
                try { n = Long.parseLong(target.getText().trim().replace(",", "")); } catch (NumberFormatException ex) { n = 0; }
                Game one = chosen[0];
                String typed = game.getText().trim();
                if (one == null && !typed.isEmpty()) {                         // typed a name without picking: accept an exact name
                    for (Game x : pick) if (x.name.equalsIgnoreCase(typed)) one = x;
                    if (one == null) { msg.setText("Pick a game from the suggestions, or empty the box for any game."); return; }
                    chosen[0] = one;
                    fillTypes();
                }
                if (n <= 0) { msg.setText("Type a whole number above zero."); return; }
                List<Extras.Goal> all = Extras.goals(ctx.store());
                Extras.Goal made = new Extras.Goal(kinds[0][Math.max(0, type.getSelectedIndex())][0], n, one == null ? 0 : one.appid);
                int at = old == null ? -1 : indexOf(all, old);
                if (at >= 0) all.set(at, made); else all.add(made);
                Extras.saveGoals(ctx.store(), all);
                sh.dispose();
                ctx.changed();
            }));
            return bb;
        }
    }

    // ---- next to finish, rare, timeline ---------------------------------------------------------

    private JComponent nextCard() {
        List<Game> l = Insights.almostThere(ctx.store().games(), 12, 6);
        JPanel c = card("Next to finish", "fewest achievements left");
        JPanel b = body();
        if (l.isEmpty()) b.add(note("No game is within 12 achievements of being finished yet."));
        for (Game g : l) {
            int left = g.total - g.collected;
            JPanel r = new JPanel(new BorderLayout(8, 2));
            r.setOpaque(false);
            r.setAlignmentX(LEFT_ALIGNMENT);
            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            top.add(new Look.Marquee(g.name, 13, Look.text, false), BorderLayout.CENTER);
            top.add(Look.label(left + " left", 12, Look.acc, true), BorderLayout.EAST);
            r.add(top, BorderLayout.NORTH);
            r.add(new Look.Bar((double) g.collected / g.total, 6), BorderLayout.CENTER);
            r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
            b.add(open(r, g.appid));
            b.add(Box.createVerticalStrut(7));
        }
        c.add(b, BorderLayout.CENTER);
        return c;
    }

    /** The rarest achievements you have already earned, from Steam and RetroAchievements. */
    private JComponent ownedRareCard() {
        java.util.List<app.achievementtracker.core.Rarity.Own> l = app.achievementtracker.core.Rarity.rarest(ctx.store(), 6);
        JPanel c = card("Your rarest achievements", "fewest players have them");
        JPanel b = body();
        if (l.isEmpty()) b.add(note("They show up here as your games are checked. Press Fill from earned dates in Statistics to read all of them now."));
        for (app.achievementtracker.core.Rarity.Own o : l) {
            String game = "";
            if (o.key > 0) { app.achievementtracker.core.Models.Game g = ctx.store().game(o.key); game = g == null ? "" : g.name; }
            else { app.achievementtracker.core.Models.RetroGame g = ctx.store().retroGame(-o.key); game = g == null ? "" : g.title; }
            String pc = o.pct < 10 ? String.format(java.util.Locale.US, "%.1f%%", o.pct) : Math.round(o.pct) + "%";
            JComponent ln = line(o.name + (game.isEmpty() ? "" : "  (" + game + ")"), pc, true);
            b.add(o.key > 0 ? open(ln, o.key) : ln);
            if (!o.desc.isEmpty()) {
                JComponent d = Look.wrapped(o.desc, 11, Look.muted);
                d.setAlignmentX(LEFT_ALIGNMENT);
                b.add(d);
            }
            b.add(Box.createVerticalStrut(6));
        }
        c.add(b, BorderLayout.CENTER);
        return c;
    }

    /** Locked achievements under 3% of players: five at a time, moving on to the next five every few seconds. */
    private JComponent rareCard() {
        final List<Insights.QuickWin> pool = Extras.chasePool(ctx.store(), 3.0);
        final int per = 5;
        final JPanel c = card("Rare achievements to chase", pool.isEmpty() ? "under 3% of players have them" : pool.size() + " you still need, under 3% of players have them");
        final JPanel b = body();
        final int[] at = {0};
        final Runnable fill = () -> {
            b.removeAll();
            if (pool.isEmpty()) b.add(note("None yet. Rare achievements (under 3% of players) in your unfinished games show up here after an update has looked at them."));
            for (int i = 0; i < Math.min(per, pool.size()); i++) {
                Insights.QuickWin w = pool.get((at[0] + i) % pool.size());
                b.add(open(line(w.ach.name + "  (" + w.game.name + ")", String.format(java.util.Locale.US, "%.1f%%", w.ach.pct), true), w.game.appid));
                if (!w.ach.desc.isEmpty()) {
                    JComponent d = Look.wrapped(w.ach.desc, 11, Look.muted);
                    d.setAlignmentX(LEFT_ALIGNMENT);
                    b.add(d);
                }
                b.add(Box.createVerticalStrut(6));
            }
            b.revalidate();
            b.repaint();
        };
        fill.run();
        c.add(b, BorderLayout.CENTER);
        if (pool.size() > per) {
            final javax.swing.Timer t = new javax.swing.Timer(12000, e -> { at[0] = (at[0] + per) % pool.size(); fill.run(); });
            t.setRepeats(true);
            c.addHierarchyListener(ev -> {                          // run only while the card is on screen
                if (c.isShowing()) { if (!t.isRunning()) t.start(); } else t.stop();
            });
        }
        return c;
    }

    private JComponent timelineCard() {
        List<Game> l = Insights.recentUnlocks(ctx.store().games(), 10);
        JPanel c = card("Timeline", "latest unlocks");
        JPanel b = body();
        boolean any = false;
        for (Game g : l) {
            if (g.lastUnlock <= 0) continue;
            any = true;
            b.add(open(line(date(g.lastUnlock) + "    " + g.name, g.collected + " / " + g.total, false), g.appid));
        }
        if (!any) b.add(note("Your latest unlocks will line up here."));
        c.add(b, BorderLayout.CENTER);
        return c;
    }

    // ---- last update, tags, pins ----------------------------------------------------------------

    private JComponent updateCard() {
        Store s = ctx.store();
        String at = s.pref("last_report_at", "");
        JPanel c = card("Since your last update", at.isEmpty() ? null : at);
        JPanel b = body();
        String rep = s.pref("last_report", "");
        if (rep.isEmpty()) b.add(note("After an update, everything it found shows up here: new unlocks, finished games, sales and problems."));
        else for (String ln : rep.split("\n")) if (!ln.trim().isEmpty()) b.add(line(ln, null, false));
        c.add(b, BorderLayout.CENTER);
        return c;
    }

    // ---- the strip of recently played games (also used on the Profile page) -----------------------

    static JComponent recentStrip(final Ctx ctx) {
        final List<Insights.Recent> games = Insights.recentGames(ctx.store(), 12);
        final JComponent strip = new JComponent() {
            final javax.swing.Timer later = new javax.swing.Timer(150, e -> repaint());
            { later.setRepeats(false); }
            @Override public Dimension getPreferredSize() { return new Dimension(Math.max(1, games.size()) * (tw() + 10) - 10, Math.round(112 * Look.scale)); }
            int tw() { return Math.round(190 * Look.scale); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int tw = tw(), gap = 10, n = games.size();
                int th = getHeight();
                for (int i = 0; i < n && i < games.size(); i++) {
                    Insights.Recent gm = games.get(i);
                    int x = i * (tw + gap);
                    Shape sh = new Look.RR(x, 0, tw, th, 14, 14);
                    g.setColor(Look.c(Look.card));
                    g.fill(sh);
                    Graphics2D gi = (Graphics2D) g.create();
                    gi.clip(sh);
                    String[] urls = gm.retro ? new String[]{app.achievementtracker.core.RaClient.mediaUrl(gm.banner.isEmpty() ? gm.icon : gm.banner), app.achievementtracker.core.RaClient.mediaUrl(gm.icon)} : SteamClient.bannerUrls(gm.id);
                    BufferedImage img = Images.first(urls, gm.retro ? -gm.id : gm.id, () -> later.restart());
                    if (img != null) Images.cover(gi, img, x, 0, tw, th);
                    gi.setPaint(new GradientPaint(0, th * 0.35f, new Color(0, 0, 0, 0), 0, th, new Color(0, 0, 0, 220)));
                    gi.fillRect(x, 0, tw, th);
                    gi.dispose();
                    g.setFont(Look.f(13, true));
                    g.setColor(Color.WHITE);
                    FontMetrics fm = g.getFontMetrics();
                    String t = gm.name;
                    while (t.length() > 3 && fm.stringWidth(t) > tw - 20) t = t.substring(0, t.length() - 2);
                    if (!t.equals(gm.name)) t += "...";
                    g.drawString(t, x + 10, th - 24);
                    g.setFont(Look.f(11, false));
                    g.setColor(new Color(225, 230, 235, 225));
                    g.drawString((gm.total > 0 ? gm.collected + " / " + gm.total + "   " : "") + date(gm.time) + (gm.retro ? "   Retro" : ""), x + 10, th - 9);
                }
                g.dispose();
            }
        };
        strip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        strip.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int tw = Math.round(190 * Look.scale), gap = 10;
                int i = e.getX() / (tw + gap);
                if (i >= 0 && i < games.size() && e.getX() - i * (tw + gap) <= tw) GameInfo.show(ctx, games.get(i).id, games.get(i).retro ? "retro" : "steam");
            }
        });
        JPanel wrap = new JPanel(new BorderLayout(0, 8));
        wrap.setOpaque(false);
        wrap.add(Look.label("Recently played", 16, Look.text, true), BorderLayout.NORTH);
        // every recent game, with a side-to-side scroll bar when they do not all fit
        final JScrollPane sp = new JScrollPane(strip, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getViewport().setScrollMode(javax.swing.JViewport.SIMPLE_SCROLL_MODE);
        Look.bar(sp);
        sp.getHorizontalScrollBar().setUnitIncrement(40);
        sp.setWheelScrollingEnabled(false);                 // the mouse wheel keeps scrolling the page; Shift + wheel moves this strip
        sp.addMouseWheelListener(e -> {
            if (e.isShiftDown()) { JScrollBar hb = sp.getHorizontalScrollBar(); hb.setValue(hb.getValue() + e.getWheelRotation() * 60); }
            else { Container up = SwingUtilities.getAncestorOfClass(JScrollPane.class, sp); if (up != null) up.dispatchEvent(SwingUtilities.convertMouseEvent(sp, e, up)); }
        });
        wrap.add(sp, BorderLayout.CENTER);
        return wrap;
    }
}
