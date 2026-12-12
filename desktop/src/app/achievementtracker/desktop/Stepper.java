package app.achievementtracker.desktop;

import javax.swing.*;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.PlainDocument;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** A number in a pill with a minus and a plus: click, hold to repeat, or type. The JSpinner it wraps stays the model, so anything reading it keeps working. */
final class Stepper extends JPanel {
    private final JSpinner model;
    private final JTextField field = new JTextField();
    private final int min, max, step;
    private final javax.swing.Timer repeat;
    private int dir;
    private boolean overMinus, overPlus;

    static JComponent of(JSpinner sp) { return new Stepper(sp); }

    private Stepper(final JSpinner sp) {
        super(null);
        this.model = sp;
        SpinnerNumberModel m = (SpinnerNumberModel) sp.getModel();
        min = ((Number) m.getMinimum()).intValue();
        max = ((Number) m.getMaximum()).intValue();
        step = ((Number) m.getStepSize()).intValue();
        setOpaque(false);
        field.setOpaque(false);
        field.setBorder(BorderFactory.createEmptyBorder());
        field.setHorizontalAlignment(JTextField.CENTER);
        field.setFont(Look.f(14, true));
        field.setForeground(Look.c(Look.text));
        field.setCaretColor(Look.c(Look.text));
        field.setColumns(Math.max(2, String.valueOf(max).length()));
        ((PlainDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {      // digits only
            @Override public void insertString(FilterBypass fb, int o, String s, AttributeSet a) throws BadLocationException { if (s.matches("\\d*")) super.insertString(fb, o, s, a); }
            @Override public void replace(FilterBypass fb, int o, int l, String s, AttributeSet a) throws BadLocationException { if (s == null || s.matches("\\d*")) super.replace(fb, o, l, s, a); }
        });
        field.setText(String.valueOf(sp.getValue()));
        field.addActionListener(e -> commit());
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { SwingUtilities.invokeLater(field::selectAll); }
            @Override public void focusLost(FocusEvent e) { commit(); }
        });
        sp.addChangeListener(e -> { String t = String.valueOf(sp.getValue()); if (!t.equals(field.getText())) field.setText(t); repaint(); });
        add(field);
        repeat = new javax.swing.Timer(80, e -> bump(dir));
        repeat.setInitialDelay(420);
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                int d = zone(e.getX());
                if (d == 0) return;
                dir = d; bump(d); repeat.restart();
            }
            @Override public void mouseReleased(MouseEvent e) { repeat.stop(); }
            @Override public void mouseMoved(MouseEvent e) { int d = zone(e.getX()); boolean a = d < 0, b = d > 0; if (a != overMinus || b != overPlus) { overMinus = a; overPlus = b; Cursors.set(e.getComponent(), Cursor.getPredefinedCursor(d != 0 ? Cursor.HAND_CURSOR : Cursor.TEXT_CURSOR)); repaint(); } }
            @Override public void mouseExited(MouseEvent e) { overMinus = overPlus = false; repaint(); }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
        addMouseWheelListener(e -> { if (field.hasFocus()) bump(e.getWheelRotation() < 0 ? 1 : -1); });
    }

    private int h() { return Math.round(36 * Look.scale / (20 / 13f)); }
    private int btn() { return h(); }

    private int zone(int x) { return x < btn() ? -1 : x > getWidth() - btn() ? 1 : 0; }

    private void bump(int d) {
        commit();
        int v = ((Number) model.getValue()).intValue() + d * step;
        model.setValue(Math.max(min, Math.min(max, v)));
    }

    private void commit() {
        int v;
        try { v = Integer.parseInt(field.getText().trim()); } catch (NumberFormatException e) { v = ((Number) model.getValue()).intValue(); }
        v = Math.max(min, Math.min(max, v));
        model.setValue(v);
        field.setText(String.valueOf(v));
    }

    @Override public Dimension getPreferredSize() { return new Dimension(2 * btn() + Math.round(field.getPreferredSize().width * 1.0f) + 10, h()); }
    @Override public Dimension getMaximumSize() { return getPreferredSize(); }

    @Override public void doLayout() { field.setBounds(btn(), 2, getWidth() - 2 * btn(), getHeight() - 4); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        int w = getWidth(), h = getHeight(), b = btn();
        g.setColor(Look.c(Look.card));
        g.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h));
        g.setColor(field.hasFocus() ? Look.c(Look.acc) : Look.c(Look.muted));
        g.setStroke(new BasicStroke(field.hasFocus() ? 2f : 1.3f));
        g.draw(new RoundRectangle2D.Float(0.7f, 0.7f, w - 2.4f, h - 2.4f, h, h));
        int cur = ((Number) model.getValue()).intValue();
        for (int side = -1; side <= 1; side += 2) {
            boolean over = side < 0 ? overMinus : overPlus, off = side < 0 ? cur <= min : cur >= max;
            int cx = side < 0 ? b / 2 : w - b / 2, cy = h / 2, r = h / 2 - 5;
            if (over && !off) { g.setColor(Look.c(Look.chip)); g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r)); }
            g.setColor(off ? Look.c(Look.line) : Look.c(Look.text));
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int a = Math.round(h * 0.17f);
            g.drawLine(cx - a, cy, cx + a, cy);
            if (side > 0) g.drawLine(cx, cy - a, cx, cy + a);
        }
        g.dispose();
    }
}
