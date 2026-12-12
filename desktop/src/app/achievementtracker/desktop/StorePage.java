package app.achievementtracker.desktop;

import app.achievementtracker.core.Prices;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.StoreInfo;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** A game overview in the style of its Steam Store page: screenshots, description, details and price. Opened from a To buy card. */
final class StorePage {
    private StorePage() { }

    static void show(final Ctx ctx, final int appid, final String name) {
        if (appid <= 0) { Sheet.message(ctx.frame(), name + " was added by name, so there is no Steam page to show. Add it with its app id to get one."); return; }
        final Store store = ctx.store();
        final Sheet sh = new Sheet(ctx.frame(), name);
        final JPanel host = new JPanel(new BorderLayout());
        host.setBackground(Look.c(Look.bg));
        sh.setContentPane(host);
        sh.setSize(1060, 720);
        final long now = System.currentTimeMillis();
        StoreInfo have = StoreInfo.cached(store, appid);
        if (have != null) put(host, page(ctx, sh, have, name));
        else put(host, message("Loading the store page..."));
        if (have == null || !have.fresh(now)) {
            final StoreInfo old = have;
            new SwingWorker<Object, Void>() {
                @Override protected Object doInBackground() {
                    try { return StoreInfo.fetch(new DesktopHttp(), store, appid, now); }
                    catch (app.achievementtracker.core.ApiException e) { return e.getMessage(); }
                    catch (RuntimeException e) { return String.valueOf(e); }
                }
                @Override protected void done() {
                    try {
                        Object o = get();
                        if (o instanceof StoreInfo) put(host, page(ctx, sh, (StoreInfo) o, name));
                        else if (o == null) put(host, message("Steam has no store page for this game in your country (it may be unreleased or removed)."));
                        else if (old == null) put(host, message(String.valueOf(o)));
                    } catch (Exception e) { if (old == null) put(host, message(String.valueOf(e))); }
                }
            }.execute();
        }
        sh.setVisible(true);
    }

    private static void put(JPanel host, JComponent c) {
        host.removeAll();
        host.add(c, BorderLayout.CENTER);
        host.revalidate();
        host.repaint();
    }

    private static JComponent message(String text) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        Look.centreIn(p, Look.wrappedCentered(text, 14, Look.muted));
        return p;
    }

    private static void browse(String url) {
        try { Desktop.getDesktop().browse(new java.net.URI(url)); } catch (Exception e) { /* no browser */ }
    }

    // ---- the page -------------------------------------------------------------------------------

    private static JComponent page(final Ctx ctx, final Sheet sh, final StoreInfo i, String fallbackName) {
        JPanel col = new JPanel(new BorderLayout(0, 16));
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(Look.label(i.name.isEmpty() ? fallbackName : i.name, 26, Look.text, true), BorderLayout.WEST);
        if (i.metascore >= 0) top.add(score(i.metascore), BorderLayout.EAST);
        col.add(top, BorderLayout.NORTH);

        JPanel mid = new JPanel(new BorderLayout(20, 0));
        mid.setOpaque(false);
        final Gallery gal = new Gallery(i);
        mid.add(gal, BorderLayout.CENTER);

        JPanel side = new JPanel() {
            @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); d.width = Math.round(330 * Look.scale); return d; }
        };
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.add(new Header(i.header.isEmpty() ? app.achievementtracker.core.SteamClient.bannerUrl(i.appid) : i.header));
        side.add(Box.createVerticalStrut(12));
        if (!i.desc.isEmpty()) side.add(wrap(i.desc, 13, Look.text));
        side.add(Box.createVerticalStrut(12));
        side.add(info("RELEASE DATE", i.release.isEmpty() ? "-" : i.release + (i.comingSoon ? " (coming soon)" : "")));
        if (!i.developers.isEmpty()) side.add(info("DEVELOPER", String.join(", ", i.developers)));
        if (!i.publishers.isEmpty()) side.add(info("PUBLISHER", String.join(", ", i.publishers)));
        if (!i.platforms.isEmpty()) side.add(info("PLATFORMS", i.platforms));
        side.add(Box.createVerticalStrut(10));
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        chips.setOpaque(false);
        chips.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (String g : i.genres) chips.add(new Chip(g, true));
        for (String c : i.categories) chips.add(new Chip(c, false));
        side.add(chips);
        mid.add(side, BorderLayout.EAST);
        mid.setPreferredSize(null);
        JPanel scrolled = new JPanel(new BorderLayout(0, 16));
        scrolled.setOpaque(false);
        scrolled.add(top, BorderLayout.NORTH);
        scrolled.add(mid, BorderLayout.CENTER);
        col.remove(top);
        JScrollPane sp = Look.scroll(ProfilePanel.wrapTop(scrolled));
        sp.setBorder(BorderFactory.createEmptyBorder());
        col.add(sp, BorderLayout.CENTER);

        // buy bar: price, sale and lowest seen, then the store button
        Look.Card buy = new Look.Card(new BorderLayout(14, 0), 14);
        JPanel pr = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        pr.setOpaque(false);
        if (i.discount > 0) pr.add(new Chip("-" + i.discount + "%", new Color(Look.sem(0x4c6b22)), new Color(Look.sem(0xa4d007))));
        if (!i.priceWas.isEmpty()) pr.add(strike(i.priceWas));
        String shown = i.free ? "Free to play" : i.price.isEmpty() ? (i.comingSoon ? "Not out yet" : "No price in your country") : i.price;
        pr.add(Look.label(shown, 20, Look.text, true));
        Prices.Info pi = Prices.load(ctx.store()).get(i.appid);
        if (pi != null && pi.known() && pi.obs >= 2 && pi.low >= 0) pr.add(Look.label(pi.atLow() ? "at the lowest price seen" : String.format(java.util.Locale.US, "lowest seen %s %.2f", pi.currency, pi.low / 100.0), 12, pi.atLow() ? Look.acc : Look.muted, false));
        buy.add(pr, BorderLayout.CENTER);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        if (!i.website.isEmpty()) bb.add(Look.button("Website", false, e -> browse(i.website)));
        bb.add(Look.button("Open in Steam", true, e -> SteamLink.openStore(i.appid)));
        bb.add(Look.button("Close", false, e -> sh.dispose()));
        buy.add(bb, BorderLayout.EAST);
        col.add(buy, BorderLayout.SOUTH);
        return col;
    }

    private static JComponent wrap(String text, int size, int colour) {
        JComponent l = Look.wrapped(text, size, colour);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static JComponent info(String key, String value) {
        JPanel r = new JPanel(new BorderLayout(8, 0));
        r.setOpaque(false);
        r.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel k = Look.label(key, 10, Look.muted, true);
        k.setPreferredSize(new Dimension(Math.round(92 * Look.scale), 18));
        k.setVerticalAlignment(SwingConstants.TOP);
        r.add(k, BorderLayout.WEST);
        r.add(Look.wrapped(value, 12, Look.text), BorderLayout.CENTER);
        r.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height + 6));
        return r;
    }

    private static JComponent score(int s) {
        Color c = s >= 75 ? new Color(Look.sem(0x66cc33)) : s >= 50 ? new Color(Look.sem(0xffcc33)) : new Color(Look.sem(0xff6633));
        return new Chip("Metacritic " + s, new Color(0x1b2838), c);
    }

    private static JComponent strike(final String text) {
        return new JComponent() {
            { setPreferredSize(new Dimension(Math.round(10 + getFontMetrics(Look.f(14, false)).stringWidth(text)), Math.round(26 * Look.scale))); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.setFont(Look.f(14, false));
                g.setColor(Look.c(Look.muted));
                FontMetrics fm = g.getFontMetrics();
                int y = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g.drawString(text, 4, y);
                g.drawLine(2, y - fm.getAscent() / 3, 6 + fm.stringWidth(text), y - fm.getAscent() / 3);
                g.dispose();
            }
        };
    }

    // ---- pieces ---------------------------------------------------------------------------------

    private static final class Chip extends JComponent {
        private final String text;
        private final Color bg, fg;
        Chip(String text, boolean accent) { this(text, accent ? Look.c(ThemeMath.mix(Look.card, Look.acc, 0.30)) : Look.c(ThemeMath.mix(Look.card, Look.text, 0.12)), accent ? Look.c(Look.text) : Look.c(Look.muted)); }
        Chip(String text, Color bg, Color fg) {
            this.text = text; this.bg = bg; this.fg = fg;
            FontMetrics fm = getFontMetrics(Look.f(12, true));
            setPreferredSize(new Dimension(fm.stringWidth(text) + 20, fm.getHeight() + 8));
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            g.setColor(bg);
            g.fill(new Look.RR(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
            g.setFont(Look.f(12, true));
            g.setColor(fg);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, 10, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g.dispose();
        }
    }

    /** The header picture on the right, like the capsule at the top of a store page. */
    private static final class Header extends JComponent {
        private final String url;
        private final javax.swing.Timer later = new javax.swing.Timer(150, e -> repaint());
        Header(String url) { this.url = url; later.setRepeats(false); setAlignmentX(LEFT_ALIGNMENT); }
        @Override public Dimension getPreferredSize() { int w = Math.round(330 * Look.scale); return new Dimension(w, Math.round(w / 2.14f)); }
        @Override public Dimension getMaximumSize() { return getPreferredSize(); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            Shape sh = new Look.RR(0, 0, getWidth(), getHeight(), 12, 12);
            g.setColor(Look.c(Look.card));
            g.fill(sh);
            BufferedImage img = Images.get(url, () -> later.restart());
            if (img != null) { g.clip(sh); Images.cover(g, img, 0, 0, getWidth(), getHeight()); }
            g.dispose();
        }
    }

    /** Big screenshot with a strip of small ones under it. Click the picture's left or right side, or a small one, to change. */
    private static final class Gallery extends JComponent {
        private final StoreInfo info;
        private int sel;
        private final javax.swing.Timer later = new javax.swing.Timer(120, e -> repaint());
        private static final int TH_H = 62, GAP = 8;

        Gallery(StoreInfo info) {
            this.info = info;
            later.setRepeats(false);
            addComponentListener(new java.awt.event.ComponentAdapter() {
                int last;
                @Override public void componentResized(java.awt.event.ComponentEvent e) { if (getWidth() != last) { last = getWidth(); revalidate(); } }
            });
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            java.util.List<String> urls = new java.util.ArrayList<>();
            for (String[] s : info.shots) urls.add(s[0]);
            if (!info.shots.isEmpty()) urls.add(0, info.shots.get(0)[1]);
            Images.prefetch(urls);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (info.shots.isEmpty()) return;
                    int mainH = mainH();
                    if (e.getY() < mainH) sel = (sel + (e.getX() < getWidth() / 2 ? info.shots.size() - 1 : 1)) % info.shots.size();
                    else {
                        int tw = thumbW(), per = Math.max(1, (getWidth() + GAP) / (tw + GAP)), first = first(per);
                        int k = first + e.getX() / (tw + GAP);
                        if (k >= 0 && k < info.shots.size() && k < first + per) sel = k;
                    }
                    repaint();
                }
            });
        }

        private int mainH() { return Math.max(100, Math.min(getHeight() - TH_H - 12, Math.round(getWidth() * 9f / 16f))); }
        private int thumbW() { return Math.round(TH_H * 16f / 9f); }
        private int first(int per) { return Math.max(0, Math.min(sel - per / 2, info.shots.size() - per)); }
        @Override public Dimension getPreferredSize() { int w = getWidth() > 0 ? getWidth() : 560; return new Dimension(w, Math.round(w * 9f / 16f) + TH_H + 12); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int w = getWidth(), mh = mainH();
            Shape main = new Look.RR(0, 0, w, mh, 12, 12);
            g.setColor(Look.c(Look.card));
            g.fill(main);
            if (info.shots.isEmpty()) {
                g.setColor(Look.c(Look.muted));
                g.setFont(Look.f(13, false));
                g.drawString("No screenshots on the store page.", 16, mh / 2);
                g.dispose();
                return;
            }
            String[] cur = info.shots.get(sel);
            BufferedImage img = Images.get(cur[1], () -> later.restart());
            if (img == null) img = Images.get(cur[0], () -> later.restart());
            Graphics2D gm = (Graphics2D) g.create();
            gm.clip(main);
            if (img != null) Images.cover(gm, img, 0, 0, w, mh);
            gm.setColor(new Color(0, 0, 0, 150));
            String count = (sel + 1) + " / " + info.shots.size();
            gm.setFont(Look.f(12, true));
            FontMetrics fm = gm.getFontMetrics();
            gm.fillRoundRect(w - fm.stringWidth(count) - 26, 10, fm.stringWidth(count) + 16, fm.getHeight() + 6, 14, 14);
            gm.setColor(Color.WHITE);
            gm.drawString(count, w - fm.stringWidth(count) - 18, 10 + 3 + fm.getAscent());
            gm.dispose();
            int tw = thumbW(), per = Math.max(1, (w + GAP) / (tw + GAP)), first = first(per);
            for (int k = 0; k < per && first + k < info.shots.size(); k++) {
                int x = k * (tw + GAP), y = mh + 10;
                Shape ts = new Look.RR(x, y, tw, TH_H, 8, 8);
                g.setColor(Look.c(Look.card));
                g.fill(ts);
                BufferedImage t = Images.get(info.shots.get(first + k)[0], () -> later.restart());
                Graphics2D gt = (Graphics2D) g.create();
                gt.clip(ts);
                if (t != null) Images.cover(gt, t, x, y, tw, TH_H);
                if (first + k != sel) { gt.setColor(new Color(0, 0, 0, 110)); gt.fillRect(x, y, tw, TH_H); }
                gt.dispose();
                if (first + k == sel) { g.setColor(Look.c(Look.acc)); g.setStroke(new BasicStroke(2.5f)); g.draw(new Look.RR(x + 1, y + 1, tw - 2, TH_H - 2, 8, 8)); }
            }
            g.dispose();
        }
    }
}
