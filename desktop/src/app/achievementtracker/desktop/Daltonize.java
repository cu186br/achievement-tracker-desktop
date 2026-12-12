package app.achievementtracker.desktop;

import javax.swing.*;
import javax.swing.plaf.LayerUI;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/**
 * Colour-blind mode for the whole window: everything the window draws (text, bars, pictures, charts) passes through a colour
 * matrix that moves the colours a person confuses apart. Only used when a colour-blind mode is chosen.
 */
final class Daltonize extends LayerUI<JComponent> {
    private final int[][] k = new int[3][3];       // the matrix in 1/256ths, so every pixel is whole-number maths
    private BufferedImage buf;                       // kept between paints: a new picture for every repaint is what made menus lag

    private Daltonize(float[][] m) {
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) k[i][j] = Math.round(m[i][j] * 256f);
    }

    /** Like wrap, for a floating part that must only catch clicks where it really draws (the layer asks the part itself). */
    static JComponent passThrough(final JComponent part, String mode) {
        float[][] m = matrix(mode);
        if (m == null) return part;
        final JComponent layer = new JLayer<JComponent>(part, new Daltonize(m));
        JPanel host = new JPanel(new BorderLayout()) {
            @Override public boolean contains(int x, int y) { return part.contains(x, y); }
        };
        host.setOpaque(false);
        host.add(layer, BorderLayout.CENTER);
        return host;
    }

    /** Wraps the window's contents, or returns them as they are when the mode is off. */
    static JComponent wrap(JComponent root, String mode) {
        float[][] m = matrix(mode);
        if (m == null) return root;
        return new JLayer<>(root, new Daltonize(m));
    }

    /**
     * A colour matrix (rows: new red, green, blue) that pulls apart the colours a person with that kind of colour blindness mixes up:
     * red turns towards orange and green towards blue-green. Every row adds up to 1, so white, grey and black stay as they are.
     */
    static float[][] matrix(String mode) {
        if ("red-green".equals(mode)) return new float[][]{{1f, 0f, 0f}, {0.45f, 0.55f, 0f}, {0f, 0.65f, 0.35f}};
        if ("blue-yellow".equals(mode)) return new float[][]{{1f, 0f, 0f}, {0.15f, 0.85f, 0f}, {0f, 0.30f, 0.70f}};
        return null;
    }

    @Override public void paint(Graphics g, JComponent c) {
        Rectangle r = g.getClipBounds();
        if (r == null) r = new Rectangle(0, 0, c.getWidth(), c.getHeight());
        r = r.intersection(new Rectangle(0, 0, c.getWidth(), c.getHeight()));
        if (r.width <= 0 || r.height <= 0) return;
        if (buf == null || buf.getWidth() < r.width || buf.getHeight() < r.height)
            buf = new BufferedImage(Math.max(r.width, Math.min(c.getWidth(), r.width + 256)), Math.max(r.height, Math.min(c.getHeight(), r.height + 256)), BufferedImage.TYPE_INT_ARGB);
        Graphics2D ig = buf.createGraphics();
        ig.setComposite(AlphaComposite.Clear);                   // see-through stays see-through (the dimmed backdrop and rounded corners of cards)
        ig.fillRect(0, 0, r.width, r.height);
        ig.setComposite(AlphaComposite.SrcOver);
        ig.translate(-r.x, -r.y);
        ig.setClip(r);
        super.paint(ig, c);
        ig.dispose();
        int[] px = ((DataBufferInt) buf.getRaster().getDataBuffer()).getData();
        int stride = buf.getWidth();
        final int g0 = k[1][0], g1 = k[1][1], b1 = k[2][1], b2 = k[2][2];     // red stays as it is in both matrices; the other rows only use two inputs
        final boolean full = k[0][1] != 0 || k[0][2] != 0 || k[1][2] != 0 || k[2][0] != 0 || k[0][0] != 256;
        for (int y = 0; y < r.height; y++) {
            int o = y * stride;
            for (int x = 0; x < r.width; x++, o++) {
                int p = px[o], al = p & 0xff000000, rr = (p >> 16) & 255, gg = (p >> 8) & 255, bb = p & 255;
                int nr, ng, nb;
                if (full) {
                    nr = (k[0][0] * rr + k[0][1] * gg + k[0][2] * bb) >> 8;
                    ng = (k[1][0] * rr + k[1][1] * gg + k[1][2] * bb) >> 8;
                    nb = (k[2][0] * rr + k[2][1] * gg + k[2][2] * bb) >> 8;
                } else { nr = rr; ng = (g0 * rr + g1 * gg) >> 8; nb = (b1 * gg + b2 * bb) >> 8; }
                if (al == 0) continue;
                px[o] = al | (Math.min(255, nr) << 16) | (Math.min(255, ng) << 8) | Math.min(255, nb);
            }
        }
        g.drawImage(buf.getSubimage(0, 0, r.width, r.height), r.x, r.y, null);
    }
}
