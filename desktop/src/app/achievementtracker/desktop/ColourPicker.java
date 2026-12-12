package app.achievementtracker.desktop;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** A colour picker: a square for saturation (across) and brightness (up), a rainbow bar for the hue, and a box for the hex code. */
final class ColourPicker extends JPanel {
    private float h, s, v;
    private BufferedImage sv;
    private float svHue = -1;
    private int svW, svH;
    private final JTextField hex;
    private boolean typing;
    private final JComponent square, bar, dot;

    ColourPicker(Color start) {
        super(new BorderLayout(0, 14));
        setOpaque(false);
        float[] f = Color.RGBtoHSB(start.getRed(), start.getGreen(), start.getBlue(), null);
        h = f[0]; s = f[1]; v = f[2];

        square = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(360, 230); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int w = getWidth(), ht = getHeight();
                if (sv == null || svHue != h || svW != w || svH != ht) { sv = makeSquare(w, ht, h); svHue = h; svW = w; svH = ht; }
                Shape r = new Look.RR(0, 0, w - 1, ht - 1, 10, 10);
                Graphics2D gc = (Graphics2D) g.create();
                gc.clip(r);
                gc.drawImage(sv, 0, 0, null);
                gc.dispose();
                g.setColor(new Color(255, 255, 255, 40));
                g.draw(r);
                int x = Math.round(s * (w - 1)), y = Math.round((1 - v) * (ht - 1));
                g.setStroke(new BasicStroke(3f));
                g.setColor(Color.WHITE);
                g.drawOval(x - 9, y - 9, 18, 18);
                g.setStroke(new BasicStroke(1.4f));
                g.setColor(new Color(0, 0, 0, 170));
                g.drawOval(x - 11, y - 11, 22, 22);
                g.dispose();
            }
        };
        MouseAdapter pick = new MouseAdapter() {
            void at(MouseEvent e) {
                s = Math.max(0f, Math.min(1f, e.getX() / (float) Math.max(1, square.getWidth() - 1)));
                v = 1f - Math.max(0f, Math.min(1f, e.getY() / (float) Math.max(1, square.getHeight() - 1)));
                changed();
            }
            @Override public void mousePressed(MouseEvent e) { at(e); }
            @Override public void mouseDragged(MouseEvent e) { at(e); }
        };
        square.addMouseListener(pick);
        square.addMouseMotionListener(pick);
        square.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));          // the marker moves in every direction

        bar = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(360, 22); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int w = getWidth(), ht = getHeight(), pad = 10;
                Shape r = new Look.RR(pad, ht / 2f - 5, w - 2 * pad, 10, 10, 10);
                Graphics2D gc = (Graphics2D) g.create();
                gc.clip(r);
                for (int x = pad; x < w - pad; x++) { gc.setColor(Color.getHSBColor((x - pad) / (float) (w - 2 * pad), 1f, 1f)); gc.fillRect(x, 0, 1, ht); }
                gc.dispose();
                int x = pad + Math.round(h * (w - 2 * pad));
                g.setColor(Color.getHSBColor(h, 1f, 1f));
                g.fillOval(x - 9, ht / 2 - 9, 18, 18);
                g.setStroke(new BasicStroke(3f));
                g.setColor(Color.WHITE);
                g.drawOval(x - 9, ht / 2 - 9, 18, 18);
                g.dispose();
            }
        };
        MouseAdapter hue = new MouseAdapter() {
            void at(MouseEvent e) { int pad = 10; h = Math.max(0f, Math.min(0.999f, (e.getX() - pad) / (float) Math.max(1, bar.getWidth() - 2 * pad))); changed(); }
            @Override public void mousePressed(MouseEvent e) { at(e); }
            @Override public void mouseDragged(MouseEvent e) { at(e); }
        };
        bar.addMouseListener(hue);
        bar.addMouseMotionListener(hue);
        bar.setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));          // the hue marker moves left and right only

        dot = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(26, 26); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.setColor(getColor());
                g.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
                g.dispose();
            }
        };
        hex = Look.field(hexOf(getColor()), 8, false);
        hex.getDocument().addDocumentListener(new DocumentListener() {
            void edit() {
                if (typing) return;
                String t = hex.getText().trim();
                if (t.startsWith("#")) t = t.substring(1);
                if (!t.matches("[0-9a-fA-F]{6}")) return;
                Color c = Color.decode("#" + t);
                float[] x = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
                if (x[1] > 0 && x[2] > 0) h = x[0];          // grey and black keep the hue you had
                s = x[1]; v = x[2];
                square.repaint(); bar.repaint(); dot.repaint();
            }
            public void insertUpdate(DocumentEvent e) { edit(); }
            public void removeUpdate(DocumentEvent e) { edit(); }
            public void changedUpdate(DocumentEvent e) { edit(); }
        });

        JPanel hexRow = new JPanel(new BorderLayout(10, 0));
        hexRow.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(dot);
        left.add(Look.label("#", 14, Look.muted, false));
        hexRow.add(left, BorderLayout.WEST);
        hexRow.add(hex, BorderLayout.CENTER);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.setOpaque(false);
        top.add(square, BorderLayout.CENTER);
        top.add(bar, BorderLayout.SOUTH);
        add(top, BorderLayout.CENTER);
        add(hexRow, BorderLayout.SOUTH);
        typing = true;
        hex.setText(hexOf(getColor()).substring(1));
        typing = false;
    }

    private static String hexOf(Color c) { return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue()); }

    Color getColor() { return Color.getHSBColor(h, s, v); }

    void setColor(Color c) {
        float[] f = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
        h = f[0]; s = f[1]; v = f[2];
        changed();
    }

    private void changed() {
        typing = true;
        hex.setText(hexOf(getColor()).substring(1));
        typing = false;
        square.repaint(); bar.repaint(); dot.repaint();
    }

    private static BufferedImage makeSquare(int w, int ht, float hue) {
        BufferedImage im = new BufferedImage(Math.max(1, w), Math.max(1, ht), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < im.getHeight(); y++) {
            float vv = 1f - y / (float) Math.max(1, im.getHeight() - 1);
            for (int x = 0; x < im.getWidth(); x++) im.setRGB(x, y, Color.HSBtoRGB(hue, x / (float) Math.max(1, im.getWidth() - 1), vv));
        }
        return im;
    }
}
