package app.achievementtracker.desktop;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** Small line icons drawn in code, and the on/off switch that replaces tick boxes in Settings. */
final class Glyphs {
    private Glyphs() { }

    /** An icon by name, drawn size pixels square in the colour given. */
    static Icon icon(final String name, final int size, final Color colour) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }
            @Override public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.translate(x, y);
                g.scale(size / 24.0, size / 24.0);
                g.setColor(colour);
                g.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                draw(g, name, colour);
                g.dispose();
            }
        };
    }

    /** Which icon a settings card gets, from its title. */
    static String forTitle(String title) {
        String t = title.toLowerCase(java.util.Locale.ROOT);
        if (t.contains("steam")) return "key";
        if (t.contains("retroachievements")) return "gamepad";
        if (t.contains("store") || t.contains("country")) return "tag";
        if (t.contains("theme") || t.contains("colour")) return "palette";
        if (t.contains("profile look")) return "ring";
        if (t.contains("cards")) return "cards";
        if (t.contains("access")) return "user";
        if (t.contains("sound")) return "speaker";
        if (t.contains("friends") || t.contains("chat")) return "chat";
        if (t.contains("notif")) return "bell";
        if (t.contains("updat")) return "refresh";
        if (t.contains("role")) return "at";
        if (t.contains("discord")) return "chat";
        if (t.contains("backup") || t.contains("restore")) return "save";
        if (t.contains("about") || t.contains("version") || t.contains("help") || t.contains("shortcut")) return "info";
        if (t.contains("developer")) return "gear";
        return "";
    }

    private static void draw(Graphics2D g, String name, Color c) {
        switch (name) {
            case "key":
                g.draw(new Ellipse2D.Double(3, 8, 8, 8));
                g.draw(new Line2D.Double(11, 12, 21, 12)); g.draw(new Line2D.Double(17, 12, 17, 16)); g.draw(new Line2D.Double(21, 12, 21, 15));
                break;
            case "gamepad":
                g.draw(new RoundRectangle2D.Double(2.5, 7, 19, 11, 7, 7));
                g.draw(new Line2D.Double(7, 10.5, 7, 14.5)); g.draw(new Line2D.Double(5, 12.5, 9, 12.5));
                g.fill(new Ellipse2D.Double(14.5, 10, 2, 2)); g.fill(new Ellipse2D.Double(17.5, 13, 2, 2));
                break;
            case "tag": {
                Path2D p = new Path2D.Double(); p.moveTo(3, 3); p.lineTo(12, 3); p.lineTo(21, 12); p.lineTo(12, 21); p.lineTo(3, 12); p.closePath(); g.draw(p);
                g.fill(new Ellipse2D.Double(7, 7, 2.6, 2.6));
                break;
            }
            case "palette":
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.fill(new Ellipse2D.Double(7, 8, 2.6, 2.6)); g.fill(new Ellipse2D.Double(11, 6, 2.6, 2.6)); g.fill(new Ellipse2D.Double(15, 9, 2.6, 2.6)); g.fill(new Ellipse2D.Double(7, 13, 2.6, 2.6));
                break;
            case "ring":
                g.draw(new Arc2D.Double(3.5, 3.5, 17, 17, 90, -270, Arc2D.OPEN));
                g.setStroke(new BasicStroke(1.2f)); g.draw(new Arc2D.Double(3.5, 3.5, 17, 17, 90, 90, Arc2D.OPEN));
                break;
            case "cards":
                g.draw(new RoundRectangle2D.Double(3, 6, 13, 14, 3, 3));
                g.draw(new RoundRectangle2D.Double(8, 3, 13, 14, 3, 3));
                break;
            case "user":
                g.draw(new Ellipse2D.Double(8, 3.5, 8, 8));
                g.draw(new Arc2D.Double(4, 13, 16, 14, 0, 180, Arc2D.OPEN));
                break;
            case "speaker": {
                Path2D p = new Path2D.Double(); p.moveTo(3, 9); p.lineTo(8, 9); p.lineTo(13, 4.5); p.lineTo(13, 19.5); p.lineTo(8, 15); p.lineTo(3, 15); p.closePath(); g.draw(p);
                g.draw(new Arc2D.Double(11, 8, 8, 8, -50, 100, Arc2D.OPEN)); g.draw(new Arc2D.Double(9, 4.5, 15, 15, -50, 100, Arc2D.OPEN));
                break;
            }
            case "bell": {
                Path2D p = new Path2D.Double(); p.moveTo(5, 17); p.lineTo(5, 12); p.curveTo(5, 5, 19, 5, 19, 12); p.lineTo(19, 17); p.closePath(); g.draw(p);
                g.draw(new Line2D.Double(3.5, 17, 20.5, 17)); g.draw(new Arc2D.Double(9.5, 15, 5, 6, 180, 180, Arc2D.OPEN));
                break;
            }
            case "chat": {
                Path2D p = new Path2D.Double(); p.moveTo(5, 4); p.lineTo(19, 4); p.curveTo(21, 4, 21, 5, 21, 7); p.lineTo(21, 14); p.curveTo(21, 16, 20, 16, 19, 16);
                p.lineTo(12, 16); p.lineTo(7, 20.5); p.lineTo(7, 16); p.lineTo(5, 16); p.curveTo(3, 16, 3, 15, 3, 14); p.lineTo(3, 7); p.curveTo(3, 5, 4, 4, 5, 4); g.draw(p);
                break;
            }
            case "refresh":
                g.draw(new Arc2D.Double(4, 4, 16, 16, 40, 270, Arc2D.OPEN));
                { Path2D p = new Path2D.Double(); p.moveTo(17, 2.5); p.lineTo(18.5, 7.5); p.lineTo(13.5, 8.5); g.draw(p); }
                break;
            case "at":
                g.draw(new Ellipse2D.Double(8, 8, 8, 8)); g.draw(new Arc2D.Double(3, 3, 18, 18, 30, 300, Arc2D.OPEN));
                g.draw(new Line2D.Double(16, 9, 16, 14));
                break;
            case "save": {
                Path2D p = new Path2D.Double(); p.moveTo(4, 4); p.lineTo(17, 4); p.lineTo(20, 7); p.lineTo(20, 20); p.lineTo(4, 20); p.closePath(); g.draw(p);
                g.draw(new Rectangle2D.Double(8, 4, 7, 5)); g.draw(new Rectangle2D.Double(7, 13, 10, 7));
                break;
            }
            case "info":
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.draw(new Line2D.Double(12, 11, 12, 17)); g.fill(new Ellipse2D.Double(11, 6.5, 2, 2));
                break;
            case "gear":
                g.draw(new Ellipse2D.Double(8, 8, 8, 8));
                for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; g.draw(new Line2D.Double(12 + Math.cos(a) * 7, 12 + Math.sin(a) * 7, 12 + Math.cos(a) * 10, 12 + Math.sin(a) * 10)); }
                break;
            default:
                g.fill(new Ellipse2D.Double(10, 10, 4, 4));
        }
    }

    // ---- the switch ---------------------------------------------------------------------------

    /** Makes a tick box look like an on/off switch. It is still a JCheckBox, so everything that reads or sets it keeps working. */
    static void switchStyle(JCheckBox c) {
        c.setIcon(new Switch(false));
        c.setSelectedIcon(new Switch(true));
        c.setDisabledIcon(new Switch(false));
        c.setDisabledSelectedIcon(new Switch(true));
        c.setRolloverEnabled(false);
        c.setFocusPainted(false);
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private static final class Switch implements Icon {
        private final boolean on;
        Switch(boolean on) { this.on = on; }
        private static double k() { return Look.scale / (20 / 13f); }
        @Override public int getIconWidth() { return (int) Math.round(38 * k()); }
        @Override public int getIconHeight() { return (int) Math.round(22 * k()); }
        @Override public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int w = getIconWidth(), h = getIconHeight();
            boolean enabled = c == null || c.isEnabled();
            g.setComposite(AlphaComposite.SrcOver.derive(enabled ? 1f : 0.45f));
            g.setColor(on ? Look.c(Look.acc) : Look.c(Look.line));
            g.fill(new RoundRectangle2D.Float(x, y, w, h, h, h));
            if (!on) { g.setColor(Look.c(Look.muted)); g.setStroke(new BasicStroke(1f)); g.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w - 1, h - 1, h, h)); }
            int d = h - 6;
            g.setColor(on ? Look.c(Look.onAcc) : Look.c(Look.muted));
            g.fill(new Ellipse2D.Float(on ? x + w - d - 3 : x + 3, y + 3, d, d));
            g.dispose();
        }
    }
}
