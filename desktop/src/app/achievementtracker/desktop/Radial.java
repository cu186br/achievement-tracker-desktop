package app.achievementtracker.desktop;

import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A round menu for themes with {@code "sidebar": "radial"}. It floats over the bottom bar: a plain half circle at the bottom edge and a
 * small round button with a symbol for every page on an arc around it. The button under the pointer grows into a chip with the page's
 * name and pushes its neighbours aside a little, then settles back. Only the dock and the buttons take mouse clicks; the rest is see-through.
 */
final class Radial extends JComponent {
    private final List<Look.Nav> items;
    private final Consumer<String> pick;
    private final float[] grow;                 // 0 (a round symbol) to 1 (a chip with the name), per button
    private final float[] slot, lift;           // where each button is on the arc (a slot number) and how far it has risen to the centre
    private boolean placed;
    private boolean open;                       // the arc of buttons is out (otherwise it is folded into the half circle)
    private float openAmt;                      // 0 folded, 1 open, eased
    private int idle;
    private final Timer watch;
    private final Rectangle[] boxes;            // where each button was drawn last time, for the pointer
    private int hover = -1;
    private final Timer anim;

    Radial(List<Look.Nav> items, Consumer<String> pick) {
        this.items = new ArrayList<>(items);
        this.pick = pick;
        grow = new float[items.size()];
        slot = new float[items.size()];
        lift = new float[items.size()];
        boxes = new Rectangle[items.size()];
        setOpaque(false);
        anim = new Timer(15, e -> step());
        watch = new Timer(120, e -> {                         // fold up again once the pointer has been away for a moment
            if (!open) { ((Timer) e.getSource()).stop(); return; }
            PointerInfo pi = MouseInfo.getPointerInfo();
            if (pi == null || !isShowing()) return;
            Point p = pi.getLocation();
            SwingUtilities.convertPointFromScreen(p, this);
            Rectangle near = new Rectangle(getWidth() / 2 - dockR(), getHeight() - 4 - dockR(), 2 * dockR(), dockR());
            for (Rectangle b : boxes) if (b != null) near = near.union(b);
            near.grow(Math.round(45 * Look.scale), Math.round(45 * Look.scale));
            idle = near.contains(p) ? 0 : idle + 1;
            if (idle >= 4) setOpen(false);
        });
        MouseAdapter m = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { over(e.getPoint()); }
            @Override public void mouseDragged(MouseEvent e) { over(e.getPoint()); }
            @Override public void mouseExited(MouseEvent e) { hover = -1; kick(); }
            @Override public void mouseReleased(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                if (!open) { if (Radial.this.contains(e.getX(), e.getY())) setOpen(true); return; }      // folded: a click on the half circle opens it
                int i = at(e.getPoint());
                if (i >= 0 && !items.get(i).selected) Radial.this.pick.accept(Radial.this.items.get(i).id);      // stays open after a pick; it folds when the pointer moves away
                else setOpen(false);                                                                          // the chosen chip or the half circle again folds it
            }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
    }

    /** Only a button or the half circle itself belongs to the menu; clicks anywhere else go to the program below. */
    @Override public boolean contains(int x, int y) {
        if (open && at(new Point(x, y)) >= 0) return true;
        int r = dockR(), cx = getWidth() / 2, base = getHeight() - 4;
        return Math.hypot(x - cx, y - base) <= r && y <= base;
    }

    private void setOpen(boolean on) {
        if (open == on) return;
        open = on;
        idle = 0;
        hover = -1;
        if (on) watch.start();
        if (Look.animOff()) { openAmt = on ? 1 : 0; for (int i = 0; i < grow.length; i++) grow[i] = 0; repaint(); } else if (!anim.isRunning()) anim.start();
    }

    private int at(Point p) {
        int best = -1;
        for (int i = 0; i < boxes.length; i++) if (boxes[i] != null && boxes[i].contains(p) && (best < 0 || grow[i] > grow[best])) best = i;
        return best;
    }

    private void over(Point p) {
        int i = open ? at(p) : -1;
        Cursors.set(this, i >= 0 || (!open && contains(p.x, p.y)) ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
        if (i != hover) { hover = i; kick(); }
    }

    private void kick() { if (Look.animOff()) { for (int i = 0; i < grow.length; i++) grow[i] = i == hover ? 1 : 0; repaint(); } else if (!anim.isRunning()) anim.start(); }

    private void step() {
        boolean moving = false;
        for (int i = 0; i < grow.length; i++) {
            float t = i == hover ? 1 : 0, d = t - grow[i];
            if (Math.abs(d) < 0.01f) grow[i] = t; else { grow[i] += d * 0.28f; moving = true; }
            d = slotTarget(i) - slot[i];
            if (Math.abs(d) < 0.01f) slot[i] = slotTarget(i); else { slot[i] += d * 0.22f; moving = true; }
            d = (items.get(i).selected ? 1f : 0f) - lift[i];
            if (Math.abs(d) < 0.01f) lift[i] = items.get(i).selected ? 1f : 0f; else { lift[i] += d * 0.22f; moving = true; }
        }
        float od = (open ? 1f : 0f) - openAmt;
        if (Math.abs(od) < 0.01f) openAmt = open ? 1f : 0f; else { openAmt += od * 0.2f; moving = true; }
        repaint();
        if (!moving) anim.stop();
    }

    @Override public void removeNotify() { anim.stop(); watch.stop(); super.removeNotify(); }

    private int selIndex() { for (int i = 0; i < items.size(); i++) if (items.get(i).selected) return i; return -1; }

    /** The place on the arc a button belongs in: the chosen page leaves the arc, so the others close up around the gap. */
    private float slotTarget(int i) { int sel = selIndex(); return sel >= 0 && i > sel ? i - 1 : i; }

    private int btn() { return Math.round(34 * Look.scale); }
    private int dockR() { return Math.round(74 * Look.scale); }
    private double rx() { return 195 * Look.scale; }

    /** The size the overlay wants: wide enough for the arc and the grown chips at its ends, tall enough for the arc. */
    @Override public Dimension getPreferredSize() { return new Dimension((int) Math.round(2 * rx() + 220 * Look.scale), Math.round(dockR() + btn() + 22 * Look.scale)); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Look.aa(g);
        int w = getWidth(), h = getHeight(), n = items.size();
        float sc = Look.scale;
        int cx = w / 2, base = h - 4, r0 = dockR(), bs = btn();
        // the dock: a plain half circle
        Area half = new Area(new Ellipse2D.Float(cx - r0, base - r0, 2 * r0, 2 * r0));
        half.intersect(new Area(new Rectangle(cx - r0 - 2, base - r0 - 2, 2 * r0 + 4, r0 + 2)));
        g.setColor(Look.c(Look.side));
        g.fill(half);
        g.setColor(Look.c(Look.line));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(half);
        // the buttons sit on a half ellipse around the dock; the chosen page rises to a full-size chip above the middle of the dock
        g.setFont(Look.f(13, true));
        FontMetrics fm = g.getFontMetrics();
        int m = Math.max(2, n - 1);
        double rx = Math.min(rx(), w / 2.0 - 40 * sc), top = h - 4 - r0 - bs / 2.0 - 12 * sc, bottomY = base - bs / 2.0 - 2;
        double a0 = Math.toRadians(164), a1 = Math.toRadians(16);
        double centreY = base - bs / 2.0 - 10 * sc;                      // inside the dock, low down
        double[] full = new double[n];
        for (int i = 0; i < n; i++) full[i] = fm.stringWidth(Look.tc(items.get(i).label)) + bs + Math.round(12 * sc);      // the width of a chip: symbol, name and some air
        boolean moving = false;
        for (int i = 0; i < n; i++) {                                                          // the first time, everything starts where it belongs
            boolean sl = items.get(i).selected;
            if (!placed || Look.animOff()) { slot[i] = slotTarget(i); lift[i] = sl ? 1f : 0f; }
            else if (Math.abs(slot[i] - slotTarget(i)) > 0.01f || Math.abs(lift[i] - (sl ? 1f : 0f)) > 0.01f) moving = true;
        }
        placed = true;
        if (moving && !anim.isRunning()) anim.start();
        double[] eff = new double[n];
        for (int i = 0; i < n; i++) eff[i] = Math.max(grow[i], lift[i]);
        // a grown chip is wider than its round button: the buttons on either side slide along the arc, one after the other, until nothing touches
        double[] ang = new double[n];
        final int steps = 240;                                       // the buttons are spaced evenly along the curve itself (not by angle, which crowds the ends), and a few of them sit close together in the middle rather than spreading out
        double[] tl = new double[steps + 1];
        double ppx = cx + rx, ppy = bottomY - (bottomY - top) * Math.sin(a0);
        ppx = cx + rx * Math.cos(a0);
        for (int k = 1; k <= steps; k++) {
            double ak = a0 + (a1 - a0) * k / steps, qx = cx + rx * Math.cos(ak), qy = bottomY - (bottomY - top) * Math.sin(ak);
            tl[k] = tl[k - 1] + Math.hypot(qx - ppx, qy - ppy);
            ppx = qx; ppy = qy;
        }
        double span = Math.min(1.0, (m - 1) * (bs + 26 * sc) / tl[steps]);
        for (int i = 0; i < n; i++) {
            double fr = 0.5 + (slot[i] / (m - 1) - 0.5) * span, want = Math.max(0, Math.min(1, fr)) * tl[steps];
            int k = 1;
            while (k < steps && tl[k] < want) k++;
            double seg = tl[k] - tl[k - 1], u = seg <= 0 ? 0 : (want - tl[k - 1]) / seg;
            ang[i] = a0 + (a1 - a0) * (k - 1 + u) / steps;
        }
        int hj = -1;
        for (int j = 0; j < n; j++) if (lift[j] < 0.5f && grow[j] > 0 && (hj < 0 || grow[j] > grow[hj])) hj = j;
        if (hj >= 0) {
            Integer[] arc = new Integer[n];
            int cnt = 0;
            for (int i = 0; i < n; i++) if (lift[i] < 0.5f) arc[cnt++] = i;
            final float[] sl = slot;
            java.util.Arrays.sort(arc, 0, cnt, (x, y) -> Float.compare(sl[x], sl[y]));
            int pos = 0;
            for (int q = 0; q < cnt; q++) if (arc[q] == hj) pos = q;
            double gap = 6 * sc, lo = Math.toRadians(3), hi = Math.toRadians(177);
            for (int q = pos - 1; q >= 0; q--) {                         // to the left (larger angles): away from the grown chip
                int i = arc[q], k = arc[q + 1];
                Rectangle rk = rect(rx, top, bottomY, cx, ang[k], full[k], eff[k], bs);
                while (ang[i] < hi && rect(rx, top, bottomY, cx, ang[i], full[i], eff[i], bs).intersects(grow(rk, gap))) ang[i] += 0.01;
            }
            for (int q = pos + 1; q < cnt; q++) {                        // to the right
                int i = arc[q], k = arc[q - 1];
                Rectangle rk = rect(rx, top, bottomY, cx, ang[k], full[k], eff[k], bs);
                while (ang[i] > lo && rect(rx, top, bottomY, cx, ang[i], full[i], eff[i], bs).intersects(grow(rk, gap))) ang[i] -= 0.01;
            }
        }
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        java.util.Arrays.sort(order, (x, y) -> Double.compare(eff[x], eff[y]));      // the largest chip is drawn last, on top
        for (int k = 0; k < n; k++) {
            int i = order[k];
            double a = ang[i];
            double py = bottomY - (bottomY - top) * Math.sin(a), px = cx + rx * Math.cos(a);
            float oe = openAmt * openAmt * (3 - 2 * openAmt);                            // eased
            px = cx + (px - cx) * oe; py = centreY + (py - centreY) * oe;                // folded: every button sits in the half circle
            px += (cx - px) * lift[i];                                                      // rising: slide to the middle and up above the dock
            py += (centreY - py) * lift[i];
            float vis = lift[i] + (1 - lift[i]) * oe;                                    // how much of the button shows
            if (vis < 0.02f) { boxes[i] = null; continue; }
            int bw = Math.round((bs + (float) (full[i] - bs) * (float) eff[i]) * (0.5f + 0.5f * vis)), bh = Math.round(bs * (0.5f + 0.5f * vis));
            Rectangle box = new Rectangle((int) Math.round(px - bw / 2.0), (int) Math.round(py - bh / 2.0), bw, bh);
            boxes[i] = (lift[i] > 0.5f || oe > 0.7f) ? box : null;
            Composite oldComp = g.getComposite();
            g.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, vis))));
            Look.Nav nv = items.get(i);
            boolean on = nv.selected, lit = on || grow[i] > 0.5f;
            float ge = (float) eff[i];
            RoundRectangle2D rr = new RoundRectangle2D.Float(box.x, box.y, box.width, box.height, box.height, box.height);
            if (ge > 0.02f) { g.setColor(new Color(0, 0, 0, Math.round(80 * ge))); g.fill(new RoundRectangle2D.Float(box.x, box.y + 3, box.width, box.height, box.height, box.height)); }
            g.setColor(Look.c(on ? ThemeMath.mix(Look.card, Look.acc, 0.35) : ThemeMath.mix(Look.card, Look.text, 0.08 * grow[i])));
            g.fill(rr);
            g.setColor(Look.c(lit ? Look.acc : Look.line));
            g.setStroke(new BasicStroke(on ? 1.8f : 1.2f));
            g.draw(rr);
            Color ink = Look.c(lit ? Look.text : Look.muted);
            int isz = Math.round(18 * sc), ix = box.x + (bs - isz) / 2, iy = box.y + (box.height - isz) / 2;
            if (box.width <= bs + 2) ix = box.x + (box.width - isz) / 2;
            symbol(g, nv.id, ix, iy, isz, ink);
            if (ge > 0.35f) {                                                              // the name fades in as the chip opens
                Shape oc = g.getClip();
                g.clip(rr);
                g.setFont(Look.f(13, true));
                FontMetrics f2 = g.getFontMetrics();
                g.setColor(new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), Math.min(255, Math.round(255 * (ge - 0.35f) / 0.65f))));
                g.drawString(Look.tc(nv.label), box.x + bs + Math.round(1 * sc), box.y + (box.height - f2.getHeight()) / 2 + f2.getAscent());
                g.setClip(oc);
            }
            g.setComposite(oldComp);
        }
        g.dispose();
    }

    private static Rectangle grow(Rectangle r, double by) { return new Rectangle(r.x - (int) by, r.y - (int) by, r.width + 2 * (int) by, r.height + 2 * (int) by); }

    /** Where a button would be on the arc at this angle, for a given amount of growth. */
    private static Rectangle rect(double rx, double top, double bottomY, int cx, double a, double full, double e, int bs) {
        int bw = (int) Math.round(bs + (full - bs) * e);
        double py = bottomY - (bottomY - top) * Math.sin(a), px = cx + rx * Math.cos(a);
        return new Rectangle((int) Math.round(px - bw / 2.0), (int) Math.round(py - bs / 2.0), bw, bs);
    }

    /** A small symbol for a page. */
    private static void symbol(Graphics2D g, String id, int x, int y, int s, Color c) {
        String gl = null;
        switch (id) {
            case "profile": gl = "user"; break;
            case "levels": gl = "ring"; break;
            case "library": gl = "gamepad"; break;
            case "other": gl = "tag"; break;
            case "cards": gl = "cards"; break;
            case "social": gl = "chat"; break;
            default: break;
        }
        if (gl != null) { Glyphs.icon(gl, s, c).paintIcon(null, g, x, y); return; }
        g.setColor(c);
        if (id.equals("settings")) {                                                // a cog: a ring of eight teeth around a body with a hole
            double cx = x + s / 2.0, cy = y + s / 2.0, ro = s * 0.5, rb = s * 0.37, rh = s * 0.16;
            Area cog = new Area(new Ellipse2D.Double(cx - rb, cy - rb, 2 * rb, 2 * rb));
            for (int i = 0; i < 8; i++) {
                java.awt.geom.AffineTransform t = java.awt.geom.AffineTransform.getRotateInstance(i * Math.PI / 4, cx, cy);
                cog.add(new Area(t.createTransformedShape(new java.awt.geom.Rectangle2D.Double(cx - s * 0.11, cy - ro, s * 0.22, ro - rb + 1))));
            }
            cog.subtract(new Area(new Ellipse2D.Double(cx - rh, cy - rh, 2 * rh, 2 * rh)));
            g.fill(cog);
        } else if (id.equals("goals")) {                                                   // a target: a ring around a dot
            double cx = x + s / 2.0, cy = y + s / 2.0;
            g.setStroke(new BasicStroke(Math.max(1.6f, s / 9f)));
            g.draw(new Ellipse2D.Double(cx - s * 0.42, cy - s * 0.42, s * 0.84, s * 0.84));
            g.fill(new Ellipse2D.Double(cx - s * 0.17, cy - s * 0.17, s * 0.34, s * 0.34));
        } else if (id.equals("extras")) {                                                  // a star
            Path2D.Float p = new Path2D.Float();
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + i * Math.PI / 5, r = (i % 2 == 0 ? 0.5 : 0.22) * s;
                double px = x + s / 2.0 + r * Math.cos(a), py = y + s / 2.0 + 1 + r * Math.sin(a);
                if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
            }
            p.closePath();
            g.fill(p);
        } else {                                                                    // statistics: three bars
            int bw = Math.max(2, s / 4);
            g.fillRoundRect(x + 1, y + s * 5 / 10, bw, s * 5 / 10, 2, 2);
            g.fillRoundRect(x + s / 2 - bw / 2, y + s * 2 / 10, bw, s * 8 / 10, 2, 2);
            g.fillRoundRect(x + s - bw - 1, y + s * 7 / 20, bw, s * 13 / 20, 2, 2);
        }
    }
}
