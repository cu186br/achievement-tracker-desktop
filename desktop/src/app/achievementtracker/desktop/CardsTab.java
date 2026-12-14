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
        JPanel go = new JPanel(new GridLayout(1, 0, 8, 0));
        go.setOpaque(false);
        go.add(Look.button("View in inventory", false, e -> GameInfo.open(TradingCards.inventoryUrl(id, appid))));
        go.add(Look.button("Sell on the market", false, e -> GameInfo.open(TradingCards.marketUrl(appid))));
        go.add(Look.button("Open the card page", false, e -> GameInfo.open(TradingCards.pageUrl(id, appid))));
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
                for (TradingCards.Card c : info.cards) grid.add(cell(c));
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
        if (!TradingCards.fresh(have[0], now) && SteamIdOk.ok(id)) {
            new Thread(() -> {
                TradingCards.Info fresh = null;
                try {
                    app.achievementtracker.core.Http.Response r = new DesktopHttp().get(TradingCards.pageUrl(id, appid));
                    if (r.code == 200) {
                        fresh = TradingCards.parse(r.body, now);
                        if (!fresh.has()) dump(appid, r.body);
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
    private static JComponent cell(final TradingCards.Card c) {
        final JComponent[] self = new JComponent[1];
        self[0] = new JComponent() {
            @Override public Dimension getPreferredSize() { return new Dimension(Math.round(140 * Look.scale), Math.round(200 * Look.scale)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int w = getWidth(), textH = Math.round(34 * Look.scale);
                int cw = Math.min(w - 8, Math.round(120 * Look.scale)), cx = (w - cw) / 2, ph = Math.round(cw * 1.3f);
                Shape clip = new Look.RR(cx, 0, cw, ph, 8, 8);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.6)));
                g.fill(clip);
                BufferedImage img = c.image.isEmpty() ? null : Images.get(c.image, () -> SwingUtilities.invokeLater(() -> self[0].repaint()));
                if (img != null) {
                    Shape old = g.getClip();
                    g.clip(clip);
                    if (!c.owned()) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.28f));
                    Images.cover(g, img, cx, 0, cw, ph);
                    g.setClip(old);
                    g.setComposite(AlphaComposite.SrcOver);
                }
                g.setColor(Look.c(c.owned() ? Look.acc : ThemeMath.mix(Look.card, Look.line, 0.6)));
                g.setStroke(c.owned() ? new BasicStroke(1.5f) : new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
                g.draw(clip);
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
                g.dispose();
            }
        };
        self[0].setToolTipText(c.name + (c.copies > 0 ? " (you have " + c.copies + ")" : " (you do not have this one)"));
        return self[0];
    }

    /** When the page loaded but no cards could be read, the raw page is saved so the reader can be adjusted to it. */
    private static void dump(int appid, String body) {
        try {
            java.nio.file.Path dir = java.nio.file.Paths.get(System.getProperty("user.home"), ".achievement-tracker");
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Files.write(dir.resolve("cards-page-" + appid + ".html"), body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) { /* only a help for fixing the reader */ }
    }

    private static final class SteamIdOk { static boolean ok(String id) { return app.achievementtracker.core.SteamClient.isSteamId(id); } }
}
