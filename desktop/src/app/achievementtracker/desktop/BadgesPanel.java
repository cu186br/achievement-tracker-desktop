package app.achievementtracker.desktop;

import app.achievementtracker.core.Badges;
import app.achievementtracker.core.Metrics;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/** The badge collection: built-in badges and your own. */
final class BadgesPanel {
    private BadgesPanel() { }

    static JComponent card(final Ctx ctx) {
        final List<Badges.Badge> all = Badges.all(ctx.store(), ctx.now(), ctx.tz());
        int earned = 0;
        for (Badges.Badge b : all) if (b.earned) earned++;
        Look.Card card = new Look.Card(new BorderLayout(0, 12), 16);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel head = new JPanel(new BorderLayout(8, 0));
        head.setOpaque(false);
        head.add(Look.label("Badges", 16, Look.text, true), BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        right.add(Look.label(earned + " of " + all.size() + " earned", 12, Look.muted, false));
        right.add(Look.button("New badge", true, e -> Dialogs.badgeEditor(ctx, null)));
        head.add(right, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        JPanel grid = new Track(new WrapLayout(FlowLayout.LEFT, 12, 14));
        for (final Badges.Badge b : all) grid.add(cell(ctx, b));
        JScrollPane sp = Look.scroll(grid);                  // scrolls when the card is made smaller than the badges
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        card.add(sp, BorderLayout.CENTER);
        card.add(Look.wrapped("Click a badge for details. Your own badges can be edited and added to your showcase. Each new badge also pays bonus XP.", 11, Look.muted), BorderLayout.SOUTH);
        return card;
    }

    private static JComponent cell(final Ctx ctx, final Badges.Badge b) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setPreferredSize(new Dimension(Math.round(124 * Math.max(1f, Look.scale * 0.9f)), Math.round(118 * Math.max(1f, Look.scale * 0.9f))));
        Look.BadgeIcon icon = new Look.BadgeIcon(b, 62);
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        JComponent name = Look.wrappedCentered(b.name, 11, b.earned ? Look.text : Look.muted, b.earned);
        name.setSize(Math.round(108 * Math.max(1f, Look.scale * 0.9f)), 10);          // the name wraps inside this width
        name.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel sub = Look.label(b.earned ? "Earned" : Look.num(Math.min(b.value, b.at)) + " / " + Look.num(b.at), 10, b.earned ? Look.acc : Look.muted, false);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        for (JComponent c : new JComponent[]{icon, name, sub}) c.setMaximumSize(c.getPreferredSize());      // keep each piece its own size and centred
        p.add(icon);
        p.add(Box.createVerticalStrut(5));
        p.add(name);
        p.add(Box.createVerticalStrut(2));
        p.add(sub);
        p.add(Box.createVerticalGlue());
        p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        p.setToolTipText(b.name + ": " + (b.desc.isEmpty() ? Metrics.label(b.metric) + " " + Look.num(b.at) : b.desc));
        MouseAdapter click = new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { Dialogs.badgeDetail(ctx, b); } };
        p.addMouseListener(click);
        icon.addMouseListener(click);
        return p;
    }

    /** A see-through panel that is as wide as the scroll area around it and as tall as its content. */
    private static final class Track extends JPanel implements Scrollable {
        Track(LayoutManager lm) { super(lm); setOpaque(false); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(40, r.height - 40); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** A flow layout that wraps and reports the height it needs, so the badge grid grows with the window. */
    static final class WrapLayout extends FlowLayout {
        WrapLayout(int align, int hgap, int vgap) { super(align, hgap, vgap); }
        @Override public Dimension preferredLayoutSize(Container t) { return size(t, true); }
        @Override public Dimension minimumLayoutSize(Container t) { Dimension d = size(t, false); d.width -= getHgap() + 1; return d; }

        private Dimension size(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int tw = target.getSize().width;
                Container c = target;
                while (c.getSize().width == 0 && c.getParent() != null) c = c.getParent();
                tw = c.getSize().width;
                if (tw == 0) tw = Integer.MAX_VALUE;
                Insets in = target.getInsets();
                int maxW = tw - (in.left + in.right + getHgap() * 2);
                Dimension dim = new Dimension(0, 0);
                int rowW = 0, rowH = 0;
                for (int i = 0; i < target.getComponentCount(); i++) {
                    Component m = target.getComponent(i);
                    if (!m.isVisible()) continue;
                    Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                    if (rowW + d.width > maxW && rowW > 0) { dim.width = Math.max(dim.width, rowW); dim.height += rowH + getVgap(); rowW = 0; rowH = 0; }
                    if (rowW != 0) rowW += getHgap();
                    rowW += d.width;
                    rowH = Math.max(rowH, d.height);
                }
                dim.width = Math.max(dim.width, rowW);
                dim.height += rowH;
                dim.width += in.left + in.right + getHgap() * 2;
                dim.height += in.top + in.bottom + getVgap() * 2;
                return dim;
            }
        }
    }
}
