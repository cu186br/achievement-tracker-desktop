package app.achievementtracker.desktop;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Area;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;

/**
 * A guided tour: the window is dimmed, one feature at a time is cut out of the dimming and outlined with a soft pulsing glow, and a small
 * card beside it says what it is. Back, Next and Skip are buttons; the arrow keys, Enter and Esc work too.
 */
final class Tour {
    /** One stop: what to say, which page to open first and which part of the window to point at (null = the whole window, no outline). */
    static final class Step {
        final String title, text;
        final Runnable before;
        final Supplier<Component> target;
        final String hint;                       // "Try it: ..." shown under the text; the highlighted part is then clickable
        String actionLabel;                      // an extra button on the card (for example "Open the guide")
        Runnable action;
        Step(String title, String text, Runnable before, Supplier<Component> target) { this(title, text, before, target, null); }
        Step(String title, String text, Runnable before, Supplier<Component> target, String hint) {
            this.title = title; this.text = text; this.before = before; this.target = target; this.hint = hint;
        }
        boolean popup;                           // the highlighted part opens a wide menu: the card keeps to the far left
        Step button(String label, Runnable r) { actionLabel = label; action = r; return this; }
        Step popup() { popup = true; return this; }
    }

    /** True while a tour is on screen (pop-ups such as What's new wait for it). */
    static volatile boolean active;

    private final JLayeredPane lp;
    private final List<Step> steps;
    private final Runnable onEnd, between;
    private int at;
    private float pulse;
    private Rectangle hole;
    private boolean sheetShown;
    private javax.swing.Timer timer;
    private final Overlay overlay = new Overlay();
    private final JPanel card;
    private final JLabel count;
    private final JLabel head;
    private final JPanel body = new JPanel(new BorderLayout());
    private final JButton back, next;
    private ComponentAdapter resizer;

    private Tour(JLayeredPane lp, List<Step> steps, Runnable between, Runnable onEnd) {
        this.lp = lp; this.steps = steps; this.between = between; this.onEnd = onEnd;
        card = new Look.Card(new BorderLayout(0, 12), 20);
        count = Look.label("", 11, Look.muted, false);
        head = Look.label("", 19, Look.text, true);
        body.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(head, BorderLayout.CENTER);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        row.setOpaque(false);
        JButton skip = Look.button("Skip tour", false, e -> end());
        back = Look.button("Back", false, e -> go(at - 1));
        next = Look.button("Next", true, e -> { if (at >= steps.size() - 1) end(); else go(at + 1); });
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        left.setOpaque(false);
        left.add(skip);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(left, BorderLayout.WEST);
        count.setHorizontalAlignment(SwingConstants.CENTER);
        bottom.add(count, BorderLayout.CENTER);
        row.add(back);
        row.add(next);
        bottom.add(row, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);
    }

    /** Starts a tour over the given window. Does nothing when there are no steps. */
    static void start(JFrame frame, List<Step> steps, Runnable between, Runnable onEnd) {
        if (steps.isEmpty()) return;
        new Tour(frame.getLayeredPane(), steps, between, onEnd).begin();
    }

    private void begin() {
        active = true;
        lp.add(overlay, Integer.valueOf(JLayeredPane.PALETTE_LAYER + 50));                 // above the page, below the pop-up cards, so those stay usable
        lp.add(card, Integer.valueOf(JLayeredPane.DRAG_LAYER + 50));
        overlay.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        resizer = new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { overlay.setBounds(0, 0, lp.getWidth(), lp.getHeight()); place(); }
        };
        lp.addComponentListener(resizer);
        InputMap im = overlay.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = overlay.getActionMap();
        bind(im, am, KeyEvent.VK_ESCAPE, "esc", this::end);
        bind(im, am, KeyEvent.VK_RIGHT, "right", () -> { if (at < steps.size() - 1) go(at + 1); });
        bind(im, am, KeyEvent.VK_ENTER, "enter", () -> { if (at >= steps.size() - 1) end(); else go(at + 1); });
        bind(im, am, KeyEvent.VK_LEFT, "left", () -> go(at - 1));
        timer = new javax.swing.Timer(40, e -> {
            pulse += 0.12f;
            boolean sheet = Sheet.any();
            if (sheet != sheetShown) { sheetShown = sheet; overlay.setVisible(!sheet); place(); }                // a card is open: it dims the window itself, so the tour steps aside
            else if (!sheet && !java.util.Objects.equals(holeNow(), hole)) place();         // the page finished laying out, or the window moved
            if (!Look.animOff()) overlay.repaint();
        });
        timer.start();
        go(0);
        overlay.requestFocusInWindow();
    }

    private static void bind(InputMap im, ActionMap am, int key, String name, Runnable r) {
        im.put(KeyStroke.getKeyStroke(key, 0), name);
        am.put(name, new AbstractAction() { @Override public void actionPerformed(ActionEvent e) {
            Component f = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            if (key != KeyEvent.VK_ESCAPE && (f instanceof javax.swing.text.JTextComponent || f instanceof JComboBox)) return;     // typing in a box is not tour navigation
            r.run();
        } });
    }

    private void end() {
        active = false;
        if (timer != null) timer.stop();
        lp.removeComponentListener(resizer);
        lp.remove(overlay);
        lp.remove(card);
        lp.repaint();
        if (onEnd != null) onEnd.run();
    }

    private void go(int i) {
        if (i < 0 || i >= steps.size()) return;
        at = i;
        if (between != null) between.run();                                              // clears what a "Try it" step left behind (a search, a filter)
        Sheet.closeAll();                                                                 // a card left open must not follow the tour to the next page
        Step s = steps.get(i);
        if (s.before != null) s.before.run();
        // the page may need a moment to lay out after it was opened
        fill();
    }

    private void fill() {
        Step s = steps.get(at);
        head.setText(s.title);
        count.setText((at + 1) + " of " + steps.size());
        body.removeAll();
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        JComponent tx = Look.wrapped(s.text, 15, Look.text);
        tx.setAlignmentX(Component.LEFT_ALIGNMENT);
        col.add(tx);
        if (s.hint != null) {
            col.add(Box.createVerticalStrut(10));
            JComponent h = Look.wrapped(s.hint, 14, Look.acc);
            h.setAlignmentX(Component.LEFT_ALIGNMENT);
            col.add(h);
        }
        if (s.actionLabel != null) {
            col.add(Box.createVerticalStrut(10));
            JPanel ab = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            ab.setOpaque(false);
            ab.setAlignmentX(Component.LEFT_ALIGNMENT);
            ab.add(Look.button(s.actionLabel, true, e -> s.action.run()));
            col.add(ab);
        }
        body.add(col, BorderLayout.CENTER);
        back.setEnabled(at > 0);
        next.setText(at >= steps.size() - 1 ? "Finish" : "Next");
        place();
        overlay.requestFocusInWindow();
    }

    /** Where the highlighted part is in the window now (null: nothing to highlight). */
    private Rectangle holeNow() {
        Step s = steps.get(at);
        Component t = s.target == null ? null : s.target.get();
        if (t == null || !t.isShowing() || t.getWidth() <= 0 || t.getHeight() <= 0) return null;
        Rectangle r = SwingUtilities.convertRectangle(t, new Rectangle(0, 0, t.getWidth(), t.getHeight()), lp);
        r.grow(6, 6);
        r = r.intersection(new Rectangle(0, 0, lp.getWidth(), lp.getHeight()));
        return r.isEmpty() ? null : r;
    }

    /** Sizes the card to the width, repeating until the wrapped text and the height agree (so nothing is cut off). */
    private void size(int w) {
        int last = -1;
        for (int i = 0; i < 4; i++) {
            card.setSize(w, last < 0 ? 10 : last);
            card.validate();
            int h = card.getPreferredSize().height + 6;
            if (h == last) break;
            last = h;
        }
        card.setSize(w, last);
        card.validate();
    }

    /** Works out where the cut-out is and puts the card beside it, inside the window. */
    private void place() {
        final Step s = steps.get(at);
        hole = holeNow();
        Rectangle sb = Sheet.topBounds();
        body.setVisible(sb == null);                                                           // a card is open: only the title and the buttons stay, so little is covered
        int w = sb != null ? 340 : Math.min(500, Math.max(280, lp.getWidth() - 40));
        size(w);
        int h = card.getHeight(), gap = 14, W = lp.getWidth(), H = lp.getHeight(), x, y;
        boolean tryIt = s.hint != null;
        if (s.popup && hole != null) { w = Math.min(w, 320); size(w); h = card.getHeight(); }
        if (hole == null) { x = (W - w) / 2; y = (H - h) / 2; }
        else if (s.popup) { x = 12; y = hole.y + hole.height + gap; }
        else if (tryIt && hole.x - gap - w >= 0 && hole.width < W / 2) { x = hole.x - gap - w; y = hole.y; }                       // beside it, so a drop-down list stays free
        else if (tryIt && hole.x + hole.width + gap + w <= W && hole.width < W / 2) { x = hole.x + hole.width + gap; y = hole.y; }
        else if (tryIt && hole.y + hole.height + 260 + h <= H && hole.width < W / 2) { x = hole.x; y = hole.y + hole.height + 260; }
        else if (hole.y + hole.height + gap + h <= H) { x = hole.x; y = hole.y + hole.height + gap; }           // below
        else if (hole.y - gap - h >= 0) { x = hole.x; y = hole.y - gap - h; }                                   // above
        else if (hole.x + hole.width + gap + w <= W) { x = hole.x + hole.width + gap; y = hole.y; }               // right
        else if (hole.x - gap - w >= 0) { x = hole.x - gap - w; y = hole.y; }                                   // left
        else { x = hole.x + (hole.width - w) / 2; y = hole.y + hole.height / 2 - h / 2; }                      // over a large target
        if (sb != null) { x = sb.x - w - 8; y = H - h - 12; }                                  // out of the way of the open card: low on its left, where a card is empty
        x = Math.max(12, Math.min(x, W - w - 12));
        y = Math.max(12, Math.min(y, H - h - 12));
        card.setLocation(x, y);
        overlay.repaint();
    }

    private final class Overlay extends JComponent {
        Overlay() { setOpaque(false); setFocusable(true); }
        @Override public boolean contains(int x, int y) {                                                       // the window below is not clickable during the tour...
            if (card.getBounds().contains(x, y)) return true;
            return !(hole != null && steps.get(at).hint != null && hole.contains(x, y));                         // ...except the part a "Try it" step points at
        }
        { MouseAdapter eat = new MouseAdapter() { }; addMouseListener(eat); addMouseMotionListener(eat); addMouseWheelListener(eat); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            Area dim = new Area(new Rectangle(0, 0, getWidth(), getHeight()));
            if (hole != null) dim.subtract(new Area(new RoundRectangle2D.Float(hole.x, hole.y, hole.width, hole.height, 16, 16)));
            g.setColor(new Color(0, 0, 0, 170));
            g.fill(dim);
            if (hole != null) {
                Color a = Look.c(Look.acc);
                float k = Look.animOff() ? 0.5f : (float) (0.5 + 0.5 * Math.sin(pulse));
                for (int i = 4; i >= 1; i--) {                                                                // the soft glow
                    g.setColor(new Color(a.getRed(), a.getGreen(), a.getBlue(), (int) ((18 + 30 * k) / i)));
                    g.setStroke(new BasicStroke(i * 3f));
                    g.draw(new RoundRectangle2D.Float(hole.x, hole.y, hole.width, hole.height, 16, 16));
                }
                g.setColor(a);
                g.setStroke(new BasicStroke(2f));
                g.draw(new RoundRectangle2D.Float(hole.x, hole.y, hole.width, hole.height, 16, 16));
            }
            g.dispose();
        }
    }
}
