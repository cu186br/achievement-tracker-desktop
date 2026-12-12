package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** A small emblem for each level title, drawn in code: they get fancier as the titles rise. Tier 0 = Newcomer ... 9 = Immortal. */
final class TitleIcon extends JComponent {
    static final int[] COLOURS = {0x9aa7b4, 0x7bd88f, 0x4fc3f7, 0x7aa2ff, 0xc792ea, 0xf78fb3, 0xff8a65, 0xf2be3c, 0xff6b6b, 0x78dcd7};
    private final int tier, size;
    private final boolean lit;

    TitleIcon(int tier, int size, boolean lit) {
        this.tier = Math.max(0, Math.min(9, tier));
        this.size = size;
        this.lit = lit;
        setOpaque(false);
    }

    @Override public Dimension getPreferredSize() { int s = Math.round(size * Look.scale); return new Dimension(s, s); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        int s = Math.min(getWidth(), getHeight());
        g.translate((getWidth() - s) / 2.0, (getHeight() - s) / 2.0);
        java.awt.image.BufferedImage pic = Look.skin != null ? Look.skin.titleIcons[tier] : null;
        if (pic != null) {                                   // a picture from the theme replaces the drawn emblem
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            if (!lit) g.setComposite(AlphaComposite.SrcOver.derive(0.35f));
            double k = Math.min(s / (double) pic.getWidth(), s / (double) pic.getHeight());
            int w = Math.max(1, (int) Math.round(pic.getWidth() * k)), h = Math.max(1, (int) Math.round(pic.getHeight() * k));
            g.drawImage(pic, (s - w) / 2, (s - h) / 2, w, h, null);
        } else draw(g, s, tier, new Color(COLOURS[tier]), lit);
        g.dispose();
    }

    static void draw(Graphics2D g, int s, int tier, Color base, boolean lit) {
        Color c = lit ? base : new Color(base.getRed(), base.getGreen(), base.getBlue(), 90);
        double u = s / 24.0;
        g.scale(u, u);
        // a soft disc behind every emblem
        g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), lit ? 38 : 22));
        g.fill(new Ellipse2D.Double(0.5, 0.5, 23, 23));
        g.setColor(c);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(0.8, 0.8, 22.4, 22.4));
        Color hole = new Color(0x161c26);
        switch (tier) {
            case 0: g.fill(new Ellipse2D.Double(8.5, 8.5, 7, 7)); break;
            case 1: g.draw(shield()); break;
            case 2: { Path2D d = new Path2D.Double(); d.moveTo(12, 5); d.lineTo(18, 12); d.lineTo(12, 19); d.lineTo(6, 12); d.closePath(); g.fill(d); break; }
            case 3:
                g.draw(new Ellipse2D.Double(5.5, 5.5, 13, 13)); g.draw(new Ellipse2D.Double(9, 9, 6, 6));
                g.draw(new Line2D.Double(12, 3, 12, 8)); g.draw(new Line2D.Double(12, 16, 12, 21)); g.draw(new Line2D.Double(3, 12, 8, 12)); g.draw(new Line2D.Double(16, 12, 21, 12));
                break;
            case 4: {
                for (int k = 0; k < 2; k++) { Path2D d = new Path2D.Double(); d.moveTo(6, 13 + k * 5 - 3); d.lineTo(12, 7 + k * 5 - 3); d.lineTo(18, 13 + k * 5 - 3); g.draw(d); }
                break;
            }
            case 5: g.fill(star(12, 12.5, 8.2, 3.5, 5)); break;
            case 6: g.fill(shield()); g.setColor(hole); g.fill(star(12, 12.4, 4.6, 2.0, 5)); break;
            case 7: {
                Path2D d = new Path2D.Double();
                d.moveTo(5, 17.5); d.lineTo(4.5, 8); d.lineTo(9, 12); d.lineTo(12, 6); d.lineTo(15, 12); d.lineTo(19.5, 8); d.lineTo(19, 17.5); d.closePath();
                g.fill(d);
                g.setColor(hole); g.fill(new Rectangle2D.Double(5.5, 15.4, 13, 1.1));
                break;
            }
            case 8: {
                Path2D d = new Path2D.Double();
                d.moveTo(12, 3.5); d.curveTo(13.5, 8, 18.5, 9.5, 18.2, 15); d.curveTo(18, 19, 15, 21, 12, 21); d.curveTo(9, 21, 6, 19, 6, 15.5);
                d.curveTo(6, 12.5, 8, 11.5, 9, 9.5); d.curveTo(9.6, 11.2, 10.4, 11.6, 11, 11.6); d.curveTo(10.6, 8.5, 11, 6, 12, 3.5); d.closePath();
                g.fill(d);
                g.setColor(hole); g.fill(new Ellipse2D.Double(10, 14.5, 4, 4.5));
                break;
            }
            default: {
                for (int dir = -1; dir <= 1; dir += 2) {
                    Path2D w = new Path2D.Double();
                    w.moveTo(12 + dir * 3, 11); w.curveTo(12 + dir * 8, 5.5, 12 + dir * 10, 8.5, 12 + dir * 10.4, 10);
                    w.curveTo(12 + dir * 8.6, 10, 12 + dir * 9.4, 11.6, 12 + dir * 9.2, 12.4);
                    w.curveTo(12 + dir * 7.6, 12, 12 + dir * 8, 13.6, 12 + dir * 7.4, 14.6);
                    w.curveTo(12 + dir * 6, 14, 12 + dir * 5.4, 14.6, 12 + dir * 3, 13.6); w.closePath();
                    g.fill(w);
                }
                g.fill(star(12, 11.6, 6.2, 2.6, 5));
                g.setColor(hole); g.fill(new Ellipse2D.Double(10.9, 10.5, 2.2, 2.2));
            }
        }
    }

    private static Shape shield() {
        Path2D d = new Path2D.Double();
        d.moveTo(12, 4); d.lineTo(19, 6.5); d.lineTo(18.5, 13); d.curveTo(18, 17, 15, 19.5, 12, 21); d.curveTo(9, 19.5, 6, 17, 5.5, 13); d.lineTo(5, 6.5); d.closePath();
        return d;
    }

    private static Shape star(double cx, double cy, double outer, double inner, int points) {
        Path2D d = new Path2D.Double();
        for (int i = 0; i < points * 2; i++) {
            double r = i % 2 == 0 ? outer : inner, a = -Math.PI / 2 + i * Math.PI / points;
            double x = cx + r * Math.cos(a), y = cy + r * Math.sin(a);
            if (i == 0) d.moveTo(x, y); else d.lineTo(x, y);
        }
        d.closePath();
        return d;
    }
}
