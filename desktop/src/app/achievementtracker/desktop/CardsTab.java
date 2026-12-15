package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;
import app.achievementtracker.core.TradingCards;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * The Cards tab of the game card: a Steam game's trading cards as pictures, the ones you own in colour and the missing ones dimmed, with how many
 * copies you hold and how many card drops are left. Read from your public profile's card page and kept for a day.
 */
final class CardsTab {
    private CardsTab() { }

    static JComponent build(final Ctx ctx, final int appid) {
        final Store store = ctx.store();
        final Look.Card card = new Look.Card(new BorderLayout(0, 10), 18);
        final JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        final JLabel title = (JLabel) Look.label("Trading cards", 16, Look.text, true);
        final JLabel count = (JLabel) Look.label(" ", 12, Look.muted, false);
        head.add(title, BorderLayout.WEST);
        head.add(count, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        final JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        card.add(holder, BorderLayout.CENTER);

        final String id = store.pref("steam", "");
        final java.util.Map<String, String> names = new java.util.concurrent.ConcurrentHashMap<>(TradingCards.loadMarketNames(store, appid));
        JPanel go = new JPanel(new GridLayout(1, 0, 8, 0));
        go.setOpaque(false);
        go.add(Look.button("View in inventory", false, e -> SteamLink.openPage(TradingCards.inventoryUrl(id, appid))));
        go.add(Look.button("Open the card page", false, e -> SteamLink.openPage(TradingCards.pageUrl(id, appid))));
        card.add(go, BorderLayout.SOUTH);

        final Runnable[] show = new Runnable[1];
        final TradingCards.Info[] have = {TradingCards.load(store, appid)};
        show[0] = () -> {
            holder.removeAll();
            TradingCards.Info info = have[0];
            if (info == null) { holder.add(Look.label("Reading the cards from Steam...", 13, Look.muted, false), BorderLayout.NORTH); }
            else if (!info.has()) { holder.add(Look.wrapped("This game has no trading cards, or your profile's game details are not public so Steam would not show them.", 13, Look.muted), BorderLayout.NORTH); count.setText(" "); }
            else {
                count.setText(info.owned() + " of " + info.cards.size() + " collected" + (info.drops >= 0 ? "  ·  " + (info.drops == 0 ? "no drops left" : info.drops + (info.drops == 1 ? " drop left" : " drops left")) : ""));
                final JPanel grid = new JPanel(new GridLayout(0, 5, 14, 14)) {
                    @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }
                };
                grid.setOpaque(false);
                for (TradingCards.Card c : info.cards) grid.add(cell(c, appid, names));
                int n = info.cards.size();
                while (grid.getComponentCount() % 5 != 0) { JPanel pad = new JPanel(); pad.setOpaque(false); grid.add(pad); }
                JComponent top = ProfilePanel.wrapTop(grid);
                top.setBackground(Look.c(Look.card));
                JScrollPane sp = Look.scroll(top);
                sp.getViewport().setBackground(Look.c(Look.card));
                holder.add(sp, BorderLayout.CENTER);
            }
            holder.revalidate();
            holder.repaint();
        };
        show[0].run();

        final long now = System.currentTimeMillis() / 1000;
        if (!TradingCards.fresh(have[0], now) && !id.trim().isEmpty()) {
            new Thread(() -> {
                TradingCards.Info fresh = null;
                try {
                    app.achievementtracker.core.Http.Response r = new DesktopHttp().get(TradingCards.pageUrl(id, appid));
                    if (r.code == 200) {
                        fresh = TradingCards.parse(r.body, now);
                        if (!fresh.has()) dump(appid, r.body);
                        else try {                          // your inventory knows the exact market name of each card you own
                            app.achievementtracker.core.SteamClient sc = new app.achievementtracker.core.SteamClient(new DesktopHttp(), store.pref("key", ""), id);
                            String sid = sc.resolveId(), next = "";
                            java.util.Map<String, String> found = new java.util.LinkedHashMap<>();
                            for (int page = 0; page < 6; page++) {
                                app.achievementtracker.core.Http.Response inv = new DesktopHttp().get(TradingCards.inventoryJsonUrl(sid, next));
                                if (inv.code != 200) break;
                                found.putAll(TradingCards.marketNames(inv.body, appid));
                                next = TradingCards.inventoryNext(inv.body);
                                if (next.isEmpty()) break;
                            }
                            if (!found.isEmpty()) { names.putAll(found); TradingCards.saveMarketNames(store, appid, names); }
                        } catch (Exception e) { /* the buttons then search instead */ }

                    }
                } catch (Exception e) { /* offline: the saved cards stay */ }
                final TradingCards.Info got = fresh;
                SwingUtilities.invokeLater(() -> {
                    if (got != null) { TradingCards.save(store, appid, got); have[0] = got; }
                    else if (have[0] == null) have[0] = new TradingCards.Info();
                    show[0].run();
                });
            }, "cards-tab").start();
        } else if (have[0] == null) { have[0] = new TradingCards.Info(); show[0].run(); }
        return card;
    }

    /** One card: its picture (dimmed when you do not own it), its name, its place in the set and how many copies you have. */
    static JComponent cell(final TradingCards.Card c, final int appid, final java.util.Map<String, String> names) { return cell(c, appid, names, false, 120); }

    /** The same, with spare = true for the collection book's "Spare copies only" box: cards held once are dimmed (cards held more than once always carry a +N badge). */
    static JComponent cell(final TradingCards.Card c, final int appid, final java.util.Map<String, String> names, final boolean spare) { return cell(c, appid, names, spare, 120); }

    /** The same, with the widest the card picture may be (in pixels at normal size): the binder uses smaller cards so three rows fit a page. */
    static JComponent cell(final TradingCards.Card c, final int appid, final java.util.Map<String, String> names, final boolean spare, final int cap) {
        final JComponent[] self = new JComponent[1];
        final boolean[] hover = new boolean[1];
        self[0] = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(Math.round(140 * Look.scale), Math.round(226 * Look.scale)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int w = getWidth(), textH = Math.round(34 * Look.scale);
                int cw = Math.min(w - 8, Math.round(cap * Look.scale)), cx = (w - cw) / 2, ph = Math.round(cw * 1.3f);
                Shape clip = new Look.RR(cx, 0, cw, ph, 8, 8);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.6)));
                g.fill(clip);
                BufferedImage img = c.image.isEmpty() ? null : Images.get(c.image, () -> SwingUtilities.invokeLater(() -> self[0].repaint()));
                if (img != null) {
                    Shape old = g.getClip();
                    g.clip(clip);
                    if (!c.owned()) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.28f));
                    else if (spare && c.copies == 1) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
                    Images.cover(g, img, cx, 0, cw, ph);
                    g.setClip(old);
                    g.setComposite(AlphaComposite.SrcOver);
                }
                g.setColor(Look.c(c.owned() ? Look.acc : ThemeMath.mix(Look.card, Look.line, 0.6)));
                g.setStroke(c.owned() ? new BasicStroke(1.5f) : new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
                g.draw(clip);
                if (c.copies > 1) {                                // spare copies: a ring round the card and a badge with how many more than one you hold
                    g.setColor(Look.c(Look.acc));
                    g.setStroke(new BasicStroke(3f));
                    g.draw(clip);
                    g.setFont(Look.f(14, true));
                    FontMetrics bf = g.getFontMetrics();
                    String bt = "+" + (c.copies - 1);
                    int bw = Math.max(bf.stringWidth(bt) + 16, bf.getHeight() + 4), bh = bf.getHeight() + 4, bx = cx + cw - bw - 3, by = 3;
                    g.setColor(Look.c(Look.card));
                    g.fill(new Look.RR(bx - 2, by - 2, bw + 4, bh + 4, bh + 4, bh + 4));
                    g.setColor(Look.c(Look.acc));
                    g.fill(new Look.RR(bx, by, bw, bh, bh, bh));
                    g.setColor(Color.WHITE);
                    g.drawString(bt, bx + (bw - bf.stringWidth(bt)) / 2, by + (bh + bf.getAscent() - bf.getDescent()) / 2);
                }
                g.setFont(Look.f(12, c.owned()));
                FontMetrics fm = g.getFontMetrics();
                g.setColor(Look.c(c.owned() ? Look.text : Look.muted));
                String name = c.name;
                String copies = c.copies > 1 ? "  (" + c.copies + ")" : "";
                while (name.length() > 3 && fm.stringWidth(name + copies) > w) name = name.substring(0, name.length() - 2);
                if (!name.equals(c.name)) name = name.trim() + "…";
                g.drawString(name + copies, Math.max(0, (w - fm.stringWidth(name + copies)) / 2), ph + fm.getAscent() + 3);
                g.setFont(Look.f(11, false));
                fm = g.getFontMetrics();
                g.setColor(Look.c(Look.muted));
                String idx = c.owned() ? "Owned" : "Missing";
                g.drawString(idx, (w - fm.stringWidth(idx)) / 2, ph + textH - 3);
                Rectangle mb = marketRect(w, ph, textH);
                boolean hot = hover[0];
                g.setColor(Look.c(hot ? Look.acc : ThemeMath.mix(Look.card, Look.line, 0.5)));
                g.fill(new Look.RR(mb.x, mb.y, mb.width, mb.height, mb.height, mb.height));
                g.setFont(Look.f(11, true));
                fm = g.getFontMetrics();
                g.setColor(hot ? Color.WHITE : Look.c(Look.text));
                String mt = "Market page";
                g.drawString(mt, mb.x + (mb.width - fm.stringWidth(mt)) / 2, mb.y + (mb.height + fm.getAscent() - fm.getDescent()) / 2);
                g.dispose();
            }
        };
        self[0].setToolTipText(c.name + (c.copies > 0 ? " (you have " + c.copies + ")" : " (you do not have this one)") + " - click for a closer look, or use the Market page button");
        self[0].setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        self[0].addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                int w = self[0].getWidth(), cw = Math.min(w - 8, Math.round(cap * Look.scale)), ph = Math.round(cw * 1.3f);
                boolean on = marketRect(w, ph, Math.round(34 * Look.scale)).contains(e.getPoint());
                if (on != hover[0]) { hover[0] = on; self[0].repaint(); }
            }
        });
        self[0].addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseExited(java.awt.event.MouseEvent e) { if (hover[0]) { hover[0] = false; self[0].repaint(); } }
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                JRootPane rp = SwingUtilities.getRootPane(self[0]);
                if (rp == null || !SwingUtilities.isLeftMouseButton(e)) return;
                int w = self[0].getWidth();
                int cw = Math.min(w - 8, Math.round(cap * Look.scale)), cx = (w - cw) / 2, ph = Math.round(cw * 1.3f);
                if (marketRect(w, ph, Math.round(34 * Look.scale)).contains(e.getPoint())) { SteamLink.openPage(TradingCards.marketPage(appid, c.name, names)); return; }
                Point at = SwingUtilities.convertPoint(self[0], cx, 0, rp.getLayeredPane());
                Zoom.open(rp.getLayeredPane(), new Rectangle(at.x, at.y, cw, ph), c, appid, names);
            }
        });
        return self[0];
    }

    private static Rectangle marketRect(int w, int ph, int textH) {
        int bw = Math.min(w - 8, Math.round(96 * Look.scale)), bh = Math.round(20 * Look.scale);
        return new Rectangle((w - bw) / 2, ph + textH + Math.round(4 * Look.scale), bw, bh);
    }

    /** When the page loaded but no cards could be read, the raw page is saved so the reader can be adjusted to it. */
    private static void dump(int appid, String body) {
        try {
            java.nio.file.Path dir = java.nio.file.Paths.get(System.getProperty("user.home"), ".achievement-tracker");
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Files.write(dir.resolve("cards-page-" + appid + ".html"), body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) { /* only a help for fixing the reader */ }
    }


    /** A card enlarged over the window: it grows from where it was clicked to the middle of the window; a click, or Escape, shrinks it back. */
    private static final class Zoom extends JComponent {
        private static final int MS = 260;
        private final JLayeredPane lp;
        private final Rectangle from;
        private final TradingCards.Card card;
        private final int appid;
        private final java.util.Map<String, String> names;
        private Rectangle marketBtn = new Rectangle();
        private final javax.swing.Timer timer;
        private long started;
        private boolean closing;
        private float t;                                   // 0 = at the card's place, 1 = fully enlarged

        static void open(JLayeredPane lp, Rectangle from, TradingCards.Card card, int appid, java.util.Map<String, String> names) {
            for (Component k : lp.getComponentsInLayer(JLayeredPane.DRAG_LAYER)) if (k instanceof Zoom) return;      // one at a time
            Zoom z = new Zoom(lp, from, card, appid, names);
            lp.add(z, JLayeredPane.DRAG_LAYER);
            z.setBounds(0, 0, lp.getWidth(), lp.getHeight());
            z.requestFocusInWindow();
            z.start(false);
        }

        private Zoom(JLayeredPane lp, Rectangle from, TradingCards.Card card, int appid, java.util.Map<String, String> names) {
            this.lp = lp; this.from = from; this.card = card; this.appid = appid; this.names = names;
            setOpaque(false);
            setFocusable(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mousePressed(java.awt.event.MouseEvent e) {
                if (t >= 1f && marketBtn.contains(e.getPoint())) { SteamLink.openPage(TradingCards.marketPage(Zoom.this.appid, Zoom.this.card.name, Zoom.this.names)); return; }
                start(true);
            } });
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "close");
            getActionMap().put("close", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { start(true); } });
            timer = new javax.swing.Timer(15, e -> step());
        }

        private void start(boolean close) {
            if (close && closing) return;
            closing = close;
            started = System.currentTimeMillis() - (long) ((close ? 1 - t : t) * MS);        // carry on from wherever it is, so a quick click does not jump
            timer.start();
        }

        private void step() {
            float p = Math.min(1f, (System.currentTimeMillis() - started) / (float) MS);
            t = closing ? 1 - p : p;
            if (p >= 1f) { timer.stop(); if (closing) { lp.remove(this); lp.repaint(); return; } }
            repaint();
        }

        private static float ease(float x) { float u = 1 - x; return 1 - u * u * u; }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            float e = ease(t);
            g.setColor(new Color(0, 0, 0, Math.round(185 * e)));
            g.fillRect(0, 0, getWidth(), getHeight());
            BufferedImage img = card.image.isEmpty() ? null : Images.get(card.image, () -> SwingUtilities.invokeLater(this::repaint));
            float ratio = 1.3f;
            float boxH = Math.min(getHeight() * 0.62f, getWidth() * 0.8f * ratio), boxW = Math.min(getWidth() * 0.8f, boxH / ratio);
            int th = Math.round(boxW * ratio), tw = Math.round(boxW);
            int tx = (getWidth() - tw) / 2, ty = Math.round((getHeight() - th) / 2f - 46 * Look.scale);
            int x = Math.round(from.x + (tx - from.x) * e), y = Math.round(from.y + (ty - from.y) * e);
            int w = Math.round(from.width + (tw - from.width) * e), h = Math.round(from.height + (th - from.height) * e);
            Shape clip = new Look.RR(x, y, w, h, 8 + 10 * e, 8 + 10 * e);
            for (int i = 8; i >= 1; i--) {                                         // a soft shadow that grows with the card
                g.setColor(new Color(0, 0, 0, Math.round(10 * e)));
                g.fill(new Look.RR(x - i, y - i + 6 * e, w + 2 * i, h + 2 * i, 12 + i, 12 + i));
            }
            g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.6)));
            g.fill(clip);
            if (img != null) {
                Shape old = g.getClip();
                g.clip(clip);
                if (!card.owned()) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
                Images.cover(g, img, x, y, w, h);
                g.setClip(old);
                g.setComposite(AlphaComposite.SrcOver);
            }
            g.setColor(Look.c(card.owned() ? Look.acc : Look.line));
            g.setStroke(new BasicStroke(1.5f + 1.5f * e));
            g.draw(clip);
            float fade = Math.max(0f, (e - 0.55f) / 0.45f);                       // the words come in once the card is nearly there
            if (fade > 0) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, fade));
                g.setFont(Look.f(18, true));
                FontMetrics fm = g.getFontMetrics();
                String name = card.name + (card.copies > 1 ? "  (" + card.copies + ")" : "");
                g.setColor(Color.WHITE);
                int base = ty + th + fm.getAscent() + Math.round(16 * Look.scale);
                g.drawString(name, (getWidth() - fm.stringWidth(name)) / 2, base);
                g.setFont(Look.f(13, false));
                fm = g.getFontMetrics();
                String sub = (card.owned() ? "You have this card" : "You do not have this card yet") + "   \u00B7   Click anywhere to close";
                g.setColor(new Color(255, 255, 255, 190));
                g.drawString(sub, (getWidth() - fm.stringWidth(sub)) / 2, base + Math.round(26 * Look.scale));
                int bw = Math.round(130 * Look.scale), bh = Math.round(28 * Look.scale);
                marketBtn = new Rectangle((getWidth() - bw) / 2, base + Math.round(40 * Look.scale), bw, bh);
                g.setColor(Look.c(Look.acc));
                g.fill(new Look.RR(marketBtn.x, marketBtn.y, bw, bh, bh, bh));
                g.setFont(Look.f(13, true));
                fm = g.getFontMetrics();
                g.setColor(Color.WHITE);
                String mt = "Market page";
                g.drawString(mt, marketBtn.x + (bw - fm.stringWidth(mt)) / 2, marketBtn.y + (bh + fm.getAscent() - fm.getDescent()) / 2);
            }
            g.dispose();
        }
    }
}
