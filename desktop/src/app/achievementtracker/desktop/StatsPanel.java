package app.achievementtracker.desktop;

import app.achievementtracker.core.History;
import app.achievementtracker.core.Stats;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.Trend;
import app.achievementtracker.core.Xp;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Achievement statistics: totals, charts and rankings. */
final class StatsPanel extends JPanel {
    private final Ctx ctx;

    StatsPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    /** Rebuilds the whole page from the latest numbers: records today's point for the trend, computes the stats and lays out the cards. */
    void rebuild() {
        removeAll();
        Trend.record(ctx.store(), ctx.now(), ctx.tz());
        Stats.Result r = Stats.compute(ctx.store(), ctx.now(), ctx.tz(), Updater.idleDays(ctx.store()));
        Xp.Profile xp = Xp.profile(ctx.store());
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBackground(Look.c(Look.bg));
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));

        final JPanel tiles = new JPanel(null);
        tiles.setOpaque(false);
        tiles.add(tile("Achievements", Look.num(r.steamCollected + r.raCollected), "Steam " + Look.num(r.steamCollected) + "  |  Retro " + Look.num(r.raCollected)));
        tiles.add(tile("Games finished", Look.num(r.steamDone + r.raDone), "of " + Look.num(r.steamWithAch + r.raGames) + " with achievements"));
        tiles.add(tile("Hours played", Look.num(Math.round(r.hours)), r.achPerHour > 0 ? String.format("%.2f achievements per hour", r.achPerHour) : "Steam"));
        tiles.add(tile("Average completion", Math.round(r.avgCompletion) + "%", "across Steam games with achievements"));
        tiles.add(tile("Level " + xp.level, Look.num(xp.xp) + " XP", xp.title));
        tiles.setAlignmentX(Component.LEFT_ALIGNMENT);
        tiles.setLayout(new LayoutManager() {            // five equal tiles; the row is as tall as the tallest tile needs at this width, so no text is cut off
            int width(Container c) { return c.getWidth() > 0 ? c.getWidth() : 1000; }
            int tileW(Container c) { return Math.max(60, (width(c) - 12 * 4) / 5); }
            public void addLayoutComponent(String n, Component k) {}
            public void removeLayoutComponent(Component k) {}
            public Dimension preferredLayoutSize(Container c) {
                int h = 0, w = tileW(c);
                for (Component k : c.getComponents()) h = Math.max(h, ((Tile) k).heightFor(w));
                return new Dimension(100, h);
            }
            public Dimension minimumLayoutSize(Container c) { return preferredLayoutSize(c); }
            public void layoutContainer(Container c) {
                int w = tileW(c), h = preferredLayoutSize(c).height, x = 0;
                for (Component k : c.getComponents()) { k.setBounds(x, 0, w, h); x += w + 12; }
            }
        });
        tiles.addComponentListener(new java.awt.event.ComponentAdapter() { @Override public void componentResized(java.awt.event.ComponentEvent e) { tiles.revalidate(); } });
        tiles.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4000));
        col.add(tiles);
        col.add(Box.createVerticalStrut(14));

        JPanel two = new JPanel(new GridLayout(1, 2, 14, 0));
        two.setOpaque(false);
        two.add(spreadCard(r));
        two.add(dailyCard(r));
        two.setAlignmentX(Component.LEFT_ALIGNMENT);
        two.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));
        col.add(two);
        col.add(Box.createVerticalStrut(14));

        JPanel three = new JPanel(new GridLayout(1, 3, 14, 0));
        three.setOpaque(false);
        three.add(listCard("Most played", r.topHours, true));
        three.add(listCard("Closest to 100%", r.closest, false));
        three.add(retroCard(r));
        three.setAlignmentX(Component.LEFT_ALIGNMENT);
        three.setMaximumSize(new Dimension(Integer.MAX_VALUE, 360));
        col.add(three);
        col.add(Box.createVerticalStrut(14));
        col.add(trendCard());
        col.add(Box.createVerticalStrut(14));
        JPanel four = new JPanel(new GridLayout(1, 2, 14, 0));
        four.setOpaque(false);
        four.add(heatCard());
        four.add(statusCard(r));
        four.setAlignmentX(Component.LEFT_ALIGNMENT);
        four.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));
        col.add(four);
        col.add(Box.createVerticalStrut(14));
        JPanel five = new JPanel(new GridLayout(1, 2, 14, 0));
        five.setOpaque(false);
        five.add(pctCard("Rarest achievements you still need", r.rarest, "of players have it"));
        five.add(pctCard("Easiest achievements you still need", r.easiest, "of players have it"));
        five.setAlignmentX(Component.LEFT_ALIGNMENT);
        five.setMaximumSize(new Dimension(Integer.MAX_VALUE, 330));
        col.add(five);
        add(Look.scroll(ProfilePanel.wrapTop(col)), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private JComponent tile(String label, String value, String sub) { return new Tile(label, value, sub); }

    /** A figure with a caption above and a note below: the words wrap and the figure shrinks to fit, so nothing is ever cut off. */
    private static final class Tile extends Look.Card {
        final String label, value, sub;
        Tile(String label, String value, String sub) { super(new BorderLayout(), 14); this.label = label; this.value = value; this.sub = sub; setOpaque(false); }
        private static java.util.List<String> wrap(String text, Font f, FontMetrics fm, int max) {
            java.util.List<String> out = new java.util.ArrayList<>();
            StringBuilder cur = new StringBuilder();
            for (String word : text.split(" ")) {
                String t = cur.length() == 0 ? word : cur + " " + word;
                if (cur.length() > 0 && fm.stringWidth(t) > max) { out.add(cur.toString()); cur = new StringBuilder(word); } else cur = new StringBuilder(t);
            }
            out.add(cur.toString());
            return out;
        }
        private Font valueFont(int inner) {
            float size = 24;
            Font f = Look.safe(Look.f(size, true), value);
            while (size > 12 && getFontMetrics(f).stringWidth(value) > inner) { size -= 1; f = Look.safe(Look.f(size, true), value); }
            return f;
        }
        int heightFor(int w) {
            int inner = Math.max(20, w - 28);
            Font lf = Look.safe(Look.f(12, false), label), sf = Look.safe(Look.f(11, false), sub);
            return 28 + (wrap(label, lf, getFontMetrics(lf), inner).size()) * (getFontMetrics(lf).getHeight() + 1) + getFontMetrics(valueFont(inner)).getHeight() + 2
                + wrap(sub, sf, getFontMetrics(sf), inner).size() * (getFontMetrics(sf).getHeight() + 1);
        }
        @Override protected void paintChildren(Graphics g0) {
            super.paintChildren(g0);
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int inner = Math.max(20, getWidth() - 28), y = 14;
            Font lf = Look.safe(Look.f(12, false), label), sf = Look.safe(Look.f(11, false), sub), vf = valueFont(inner);
            g.setFont(lf); g.setColor(Look.c(Look.muted));
            FontMetrics fm = g.getFontMetrics();
            for (String ln : wrap(label, lf, fm, inner)) { y += fm.getAscent(); g.drawString(ln, 14, y); y += fm.getDescent() + 1; }
            g.setFont(vf); g.setColor(Look.c(Look.text)); fm = g.getFontMetrics();
            y += fm.getAscent(); g.drawString(value, 14, y); y += fm.getDescent() + 2;
            g.setFont(sf); g.setColor(Look.c(Look.muted)); fm = g.getFontMetrics();
            for (String ln : wrap(sub, sf, fm, inner)) { y += fm.getAscent(); g.drawString(ln, 14, y); y += fm.getDescent() + 1; }
            g.dispose();
        }
    }

    /** Card with one bar per completion bucket (how many games are 0-25%, 25-50% and so on). */
    private JComponent spreadCard(Stats.Result r) {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.add(Look.label("Completion spread", 16, Look.text, true), BorderLayout.NORTH);
        JPanel rows = new JPanel(new GridLayout(Stats.BUCKETS.length, 1, 0, 8));
        rows.setOpaque(false);
        int max = 1;
        for (int n : r.buckets) max = Math.max(max, n);
        for (int i = 0; i < Stats.BUCKETS.length; i++) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            JLabel name = Look.label(Stats.BUCKETS[i], 12, Look.muted, false);
            name.setPreferredSize(new Dimension(64, 20));
            Look.Bar bar = new Look.Bar((double) r.buckets[i] / max, 12);
            if (i == 5) bar.color = Look.acc; else bar.color = ThemeMathMix(i);
            row.add(name, BorderLayout.WEST);
            row.add(bar, BorderLayout.CENTER);
            row.add(Look.count(Look.num(r.buckets[i]), 12, Look.text, true), BorderLayout.EAST);
            rows.add(row);
        }
        c.add(rows, BorderLayout.CENTER);
        c.add(Look.wrapped(r.steamWithAch + " Steam games with achievements. Overall " + Math.round(r.steamPct) + "% of Steam achievements collected.", 11, Look.muted), BorderLayout.SOUTH);
        return c;
    }

    private static int ThemeMathMix(int i) { return app.achievementtracker.core.ThemeMath.mix(Look.chip, Look.acc, 0.2 + i * 0.12); }

    /** Card with a bar chart of the Steam achievements earned on each of the last 30 days. */
    private JComponent dailyCard(final Stats.Result r) {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        JPanel head = new JPanel(new BorderLayout(0, 2));
        head.setOpaque(false);
        head.add(Look.wrapped("Steam achievements per day", 16, Look.text), BorderLayout.NORTH);
        head.add(Look.wrapped("last 30 days", 12, Look.muted), BorderLayout.CENTER);
        c.add(head, BorderLayout.NORTH);
        final int[] hover = {-1};
        final java.time.LocalDate today = java.time.LocalDate.now();
        final java.time.format.DateTimeFormatter dfmt = java.time.format.DateTimeFormatter.ofPattern("MMM d");
        JComponent chart = new JComponent() {
            private int left() { return getFontMetrics(Look.f(10, false)).stringWidth(String.valueOf(Math.max(1, r.best30))) + 8; }
            private float bw() { int n = r.perDay.length; return (getWidth() - left() - 3 * (n - 1)) / (float) n; }
            private int at(int x) {
                int n = r.perDay.length, i = (int) ((x - left()) / (bw() + 3));
                return x < left() || i < 0 || i >= n ? -1 : i;
            }
            { setPreferredSize(new Dimension(100, Math.round(150 * Look.scale)));
              addMouseMotionListener(new java.awt.event.MouseMotionAdapter() { @Override public void mouseMoved(java.awt.event.MouseEvent e) { int i = at(e.getX()); if (i != hover[0]) { hover[0] = i; repaint(); } } });
              addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseExited(java.awt.event.MouseEvent e) { hover[0] = -1; repaint(); } }); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                long max = Math.max(1, r.best30);
                int n = r.perDay.length, w = getWidth(), h = getHeight() - 18, gap = 3, lx = left();
                float bw = bw();
                g.setFont(Look.f(10, false));
                FontMetrics fm = g.getFontMetrics();
                for (int k = 0; k <= 2; k++) {                                   // faint guide lines at 0, half and the best day
                    int y = h - Math.round((float) h * k / 2) ;
                    g.setColor(new Color((Look.c(Look.muted).getRGB() & 0xffffff) | 0x28000000, true));
                    g.drawLine(lx, Math.min(h - 1, y), w, Math.min(h - 1, y));
                    if (k != 1 || max >= 4) { g.setColor(Look.c(Look.muted)); String t = String.valueOf(Math.round((double) max * k / 2)); g.drawString(t, lx - 6 - fm.stringWidth(t), Math.min(h - 1, y) + (k == 2 ? fm.getAscent() - 2 : k == 0 ? 0 : fm.getAscent() / 2 - 1)); }
                }
                for (int i = 0; i < n; i++) {
                    float bh = r.perDay[i] == 0 ? 2 : Math.max(5, (float) (h * r.perDay[i] / max));
                    boolean best = r.perDay[i] == max && max > 0, hot = i == hover[0];
                    int col = r.perDay[i] == 0 ? Look.track : Look.acc;
                    Color cc = Look.c(col);
                    if (hover[0] >= 0 && !hot) cc = new Color(cc.getRed(), cc.getGreen(), cc.getBlue(), 150);
                    g.setColor(cc);
                    g.fill(new Look.RR(lx + i * (bw + gap), h - bh, bw, bh, 3, 3));
                    if (best) { g.setColor(Look.c(Look.text)); g.fillOval(Math.round(lx + i * (bw + gap) + bw / 2 - 2), Math.round(h - bh - 7), 4, 4); }
                }
                g.setColor(Look.c(Look.muted));
                for (int i = 0; i < n; i += 7) {                                  // a date every week, counted back from today
                    String t = today.minusDays(n - 1 - i).format(dfmt);
                    int tx = Math.round(lx + i * (bw + gap));
                    if (tx + fm.stringWidth(t) + 8 > w - fm.stringWidth("today")) continue;   // too close to "today" at the right: leave it out instead of printing over it
                    g.drawString(t, tx, getHeight() - 3);
                }
                String t = "today";
                g.drawString(t, w - fm.stringWidth(t), getHeight() - 3);
                if (hover[0] >= 0) {
                    int i = hover[0];
                    String tip = today.minusDays(n - 1 - i).format(dfmt) + ": " + r.perDay[i];
                    int tw = fm.stringWidth(tip) + 12, tx = Math.max(lx, Math.min(w - tw, Math.round(lx + i * (bw + gap) + bw / 2 - tw / 2f)));
                    g.setColor(Look.c(Look.chip));
                    g.fill(new Look.RR(tx, 0, tw, 18, 6, 6));
                    g.setColor(Look.c(Look.text));
                    g.drawString(tip, tx + 6, 13);
                }
                g.dispose();
            }
        };
        c.add(r.hasHistory ? chart : Look.wrapped("The chart fills in as you use the program over several days.", 12, Look.muted), BorderLayout.CENTER);
        c.add(Look.wrapped(Look.num(r.last30) + " unlocked in 30 days  |  best day " + Look.num(r.best30) + "  |  active on " + r.activeDays30 + " days", 11, Look.muted), BorderLayout.SOUTH);
        return c;
    }

    /** A scrolling list area inside a card, so long lists do not spill out of it. */
    private static JComponent inner(JComponent list) {
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(list, BorderLayout.NORTH);
        JScrollPane sp = Look.scroll(top);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        return sp;
    }

    /** Card with a short ranked list (at most 8 rows); hours selects hours instead of achievement counts. */
    private JComponent listCard(String title, List<Stats.Row> rows, boolean hours) {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.add(Look.label(title, 16, Look.text, true), BorderLayout.NORTH);
        JPanel list = new JPanel(new GridLayout(Math.max(1, Math.min(8, rows.size())), 1, 0, 6));
        list.setOpaque(false);
        if (rows.isEmpty()) list.add(Look.label("Nothing to show yet.", 12, Look.muted, false));
        for (int i = 0; i < Math.min(8, rows.size()); i++) {
            Stats.Row r = rows.get(i);
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            JLabel n = Look.label(r.name, 12, Look.text, false);
            n.setToolTipText(r.name);
            row.add(n, BorderLayout.CENTER);
            row.add(Look.label(hours ? String.format("%.1f h", r.value) : (long) r.value + " left", 12, Look.muted, true), BorderLayout.EAST);
            list.add(row);
        }
        c.add(inner(list), BorderLayout.CENTER);
        return c;
    }

    /** Card with the RetroAchievements numbers: games, points and the closest sets to finish. */
    private JComponent retroCard(Stats.Result r) {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.add(Look.label("RetroAchievements", 16, Look.text, true), BorderLayout.NORTH);
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        if (r.raGames == 0) list.add(Look.wrapped("No RetroAchievements games yet.", 12, Look.muted));
        else {
            list.add(Look.label(r.raGames + " games  |  " + r.raDone + " completed  |  " + r.raMastered + " mastered", 12, Look.text, true));
            list.add(Box.createVerticalStrut(4));
            list.add(Look.label(Look.num(r.raCollected) + " of " + Look.num(r.raTotal) + " achievements (" + Math.round(r.raPct) + "%)", 12, Look.muted, false));
            list.add(Look.label(Math.round(r.raHardcorePct) + "% of them in hardcore", 12, Look.muted, false));
            list.add(Box.createVerticalStrut(8));
            list.add(Look.label("Points", 12, Look.text, true));
            // RetroAchievements keeps three counts; the account totals (from the site) are used when known, else the sum of your games
            long hc = r.raAcctHc >= 0 ? r.raAcctHc : r.raPointsHc, sc = r.raAcctSoft >= 0 ? r.raAcctSoft : r.raPointsSoft, rp = r.raAcctRetro >= 0 ? r.raAcctRetro : r.raPointsRetro;
            list.add(Look.label("Hardcore  " + Look.num(hc) + "   |   Softcore  " + Look.num(sc) + "   |   RetroPoints  " + Look.num(rp), 12, Look.muted, false));
            list.add(Look.label("RetroPoints weigh hardcore achievements by rarity.", 10, Look.muted, false));
            if (r.raAcctHc < 0 && r.raAcctSoft < 0) {            // the site's own totals were never read: say so, so a difference from the site is explained
                String why = ctx.store().pref("ra_pts_err", "");
                list.add(Look.wrapped("These points are added up from the games the app has checked so far, so they can differ from the site. " + (why.isEmpty() ? "Run an update to read your totals from RetroAchievements." : "RetroAchievements did not give your totals: " + why), 10, Look.muted));
            }
            list.add(Box.createVerticalStrut(10));
            for (Stats.Row row : r.consoles) {
                JLabel l = Look.label(row.name, 12, Look.text, true);
                JLabel s = Look.label(row.note, 11, Look.muted, false);
                l.setAlignmentX(Component.LEFT_ALIGNMENT); s.setAlignmentX(Component.LEFT_ALIGNMENT);
                list.add(l); list.add(s); list.add(Box.createVerticalStrut(4));
            }
        }
        c.add(inner(list), BorderLayout.CENTER);
        return c;
    }

    // ---- collected over time ----------------------------------------------------------------------

    private String series = "steam";
    private int range = 90;                       // days; 0 = all time

    private boolean filling;

    /** Reads when each earned achievement was unlocked (Steam and RetroAchievements) and fills in the history before today. */
    private void backfill() {
        if (filling) return;
        final Store st = ctx.store();
        final boolean steam = Updater.steamSet(st), retro = Updater.retroSet(st);
        if (!steam && !retro) { ctx.say("Add your Steam or RetroAchievements keys in Settings first."); return; }
        filling = true;
        ctx.say("Reading earned dates...");
        rebuild();
        final long tz = ctx.tz();
        new Thread(() -> {
            app.achievementtracker.core.Backfill.Result r = app.achievementtracker.core.Backfill.run(
                steam ? new app.achievementtracker.core.SteamClient(new DesktopHttp(), st.pref("key", ""), st.pref("steam", "")) : null, st.pref("steam", ""),
                retro ? new app.achievementtracker.core.RaClient(new DesktopHttp(), st.pref("ra_user", ""), st.pref("ra_key", "")) : null, st, tz,
                (done, total, what) -> { final String m = "Reading earned dates: " + done + " of " + total + (what == null || what.isEmpty() ? "" : " (" + what + ")"); SwingUtilities.invokeLater(() -> ctx.say(m)); return true; });
            final String msg = r.days == 0 && r.errors > 0 ? "Could not read earned dates: " + r.firstError
                : "Filled in " + r.days + " day" + (r.days == 1 ? "" : "s") + " from " + Look.num(r.steamUnlocks + r.raUnlocks) + " earned achievements" + (r.errors > 0 ? " (" + r.errors + " games failed)" : "") + ".";
            SwingUtilities.invokeLater(() -> { filling = false; ctx.say(msg); ctx.changed(); });
        }, "backfill").start();
    }

    /** Card with the line chart of total achievements over time, with a range picker. */
    private JComponent trendCard() {
        final Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 360));
        c.setPreferredSize(new Dimension(100, 340));
        JPanel head = new JPanel(new BorderLayout(0, 8));
        head.setOpaque(false);
        JPanel top1 = new JPanel(new BorderLayout(0, 6));
        top1.setOpaque(false);
        top1.add(Look.label("Over time", 16, Look.text, true), BorderLayout.NORTH);
        JPanel rng = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        rng.setOpaque(false);
        for (final int[] rg : new int[][]{{30}, {90}, {0}}) rng.add(Look.button(rg[0] == 0 ? "All time" : rg[0] + " days", false, e -> { range = rg[0]; rebuild(); }));
        rng.add(Look.button(filling ? "Reading dates..." : "Fill from earned dates", false, e -> backfill()));
        top1.add(rng, BorderLayout.CENTER);
        JPanel opts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        opts.setOpaque(false);
        for (final String[] sr : Trend.SERIES) opts.add(Look.button(sr[1], false, e -> { series = sr[0]; rebuild(); }));
        head.add(top1, BorderLayout.NORTH);
        head.add(opts, BorderLayout.CENTER);
        c.add(head, BorderLayout.NORTH);
        final java.util.List<Trend.Point> all = Trend.list(ctx.store());
        long today = History.epochDay(ctx.now(), ctx.tz());
        final java.util.List<Trend.Point> pts = new java.util.ArrayList<>();
        for (Trend.Point p : all) if ((range == 0 || p.day >= today - range) && !(series.equals("hours") && p.hoursTenths <= 0)) pts.add(p);
        String name = series;
        for (String[] sr : Trend.SERIES) if (sr[0].equals(series)) name = sr[1];
        final String nm = name;
        JComponent chart = new JComponent() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int w = getWidth(), h = getHeight(), left = 56, bottom = 22, top = 8;
                double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
                for (Trend.Point p : pts) { double v = p.value(series); lo = Math.min(lo, v); hi = Math.max(hi, v); }
                if (hi <= lo) { hi = lo + 1; }
                double pad = (hi - lo) * 0.08;
                lo = Math.max(0, lo - pad); hi += pad;
                g.setFont(Look.f(10, false));
                FontMetrics fm = g.getFontMetrics();
                for (int i = 0; i <= 4; i++) {
                    double v = lo + (hi - lo) * i / 4;
                    int y = top + (int) Math.round((h - top - bottom) * (1 - i / 4.0));
                    g.setColor(Look.c(Look.line));
                    g.drawLine(left, y, w, y);
                    g.setColor(Look.c(Look.muted));
                    String t = series.equals("hours") ? String.format("%,.0f", v) : Look.num(Math.round(v));
                    g.drawString(t, left - 8 - fm.stringWidth(t), y + fm.getAscent() / 2 - 1);
                }
                long d0 = pts.get(0).day, d1 = pts.get(pts.size() - 1).day;
                double span = Math.max(1, d1 - d0);
                java.awt.geom.Path2D line = new java.awt.geom.Path2D.Double(), area = new java.awt.geom.Path2D.Double();
                double lastX = left, firstX = left;
                for (int i = 0; i < pts.size(); i++) {
                    double x = left + (w - left - 6) * ((pts.get(i).day - d0) / span);
                    double y = top + (h - top - bottom) * (1 - (pts.get(i).value(series) - lo) / (hi - lo));
                    if (i == 0) { line.moveTo(x, y); area.moveTo(x, h - bottom); area.lineTo(x, y); firstX = x; } else { line.lineTo(x, y); area.lineTo(x, y); }
                    lastX = x;
                }
                area.lineTo(lastX, h - bottom); area.closePath();
                g.setPaint(new GradientPaint(0, top, new Color(Look.c(Look.acc).getRed(), Look.c(Look.acc).getGreen(), Look.c(Look.acc).getBlue(), 90), 0, h - bottom, new Color(Look.c(Look.acc).getRed(), Look.c(Look.acc).getGreen(), Look.c(Look.acc).getBlue(), 0)));
                g.fill(area);
                g.setColor(Look.c(Look.acc));
                g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(line);
                g.setStroke(new BasicStroke(1f));
                Trend.Point lastP = pts.get(pts.size() - 1);
                double ly = top + (h - top - bottom) * (1 - (lastP.value(series) - lo) / (hi - lo));
                g.fill(new java.awt.geom.Ellipse2D.Double(lastX - 4, ly - 4, 8, 8));
                g.setColor(Look.c(Look.muted));
                g.drawString(History.label(d0), left, h - 4);
                String te = History.label(d1);
                g.drawString(te, w - 6 - fm.stringWidth(te), h - 4);
                g.dispose();
            }
        };
        if (pts.size() < 2) {
            JLabel l = Look.label("The chart fills in as you use the program over several days. It saves one snapshot of your totals each day you open it or update.", 12, Look.muted, false);
            c.add(l, BorderLayout.CENTER);
        } else {
            chart.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            chart.setToolTipText("Click for a detailed graph");
            chart.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) { TrendDetail.open(ctx, series, range); }
            });
            c.add(chart, BorderLayout.CENTER);
            Trend.Point a = pts.get(0), z = pts.get(pts.size() - 1);
            double gain = z.value(series) - a.value(series);
            c.add(Look.label(nm + ": " + (series.equals("hours") ? String.format("%,.1f", z.value(series)) : Look.num(Math.round(z.value(series)))) + " now, " + (gain >= 0 ? "+" : "") + (series.equals("hours") ? String.format("%,.1f", gain) : Look.num(Math.round(gain))) + " since " + History.label(a.day) + "   (click the graph for details)", 11, Look.muted, false), BorderLayout.SOUTH);
        }
        return c;
    }

    // ---- daily activity heatmap -------------------------------------------------------------------

    /** Card with the calendar heat map: one square per day, darker for more achievements. */
    private JComponent heatCard() {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.add(Look.label("Daily activity", 16, Look.text, true), BorderLayout.NORTH);
        java.util.List<Trend.Point> h = Trend.list(ctx.store());
        final java.util.Map<Long, Long> gains = new java.util.HashMap<>();
        long best = 0;
        for (int i = 1; i < h.size(); i++) {
            long gain = (h.get(i).steam + h.get(i).ra - h.get(i - 1).steam - h.get(i - 1).ra);
            if (gain > 0) { gains.merge(h.get(i).day, gain, Long::sum); best = Math.max(best, gain); }
        }
        final long max = Math.max(1, best);
        final long today = History.epochDay(ctx.now(), ctx.tz());
        JComponent map = new JComponent() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int weeks = 26, cell = Math.max(8, Math.min(18, (getWidth() - 4) / weeks - 2));
                int dow = (int) Math.floorMod(today + 4, 7L);            // 0 = Sunday for the day number
                for (int wk = 0; wk < weeks; wk++) {
                    for (int d = 0; d < 7; d++) {
                        long day = today - ((weeks - 1 - wk) * 7L + (dow - d));
                        if (day > today) continue;
                        Long v = gains.get(day);
                        Color base = Look.c(Look.track), acc = Look.c(Look.acc);
                        Color col = v == null ? base : new Color(app.achievementtracker.core.ThemeMath.mix(Look.track, Look.acc, 0.35 + 0.65 * Math.min(1.0, v / (double) max)));
                        g.setColor(col);
                        g.fill(new Look.RR(wk * (cell + 2), d * (cell + 2), cell, cell, 4, 4));
                    }
                }
                g.dispose();
            }
        };
        map.setPreferredSize(new Dimension(100, 7 * 20));
        c.add(map, BorderLayout.CENTER);
        c.add(Look.label("Each square is a day over the last six months; brighter means more unlocked.", 11, Look.muted, false), BorderLayout.SOUTH);
        return c;
    }

    // ---- backlog status -----------------------------------------------------------------------------

    /** Card with the backlog / active / idle / completed counts as bars. */
    private JComponent statusCard(Stats.Result r) {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.add(Look.label("Backlog status", 16, Look.text, true), BorderLayout.NORTH);
        JPanel list = new JPanel(new GridLayout(4, 1, 0, 10));
        list.setOpaque(false);
        String[] words = {"BACKLOG", "ACTIVE", "IDLE", "COMPLETED"};
        int max = 1;
        for (int v : r.status) max = Math.max(max, v);
        java.util.Map<String, String> cols = Look.statusColours(ctx.store());
        for (int i = 0; i < 4; i++) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            JLabel nm = Look.label(words[i].charAt(0) + words[i].substring(1).toLowerCase(java.util.Locale.ROOT), 12, Look.muted, false);
            nm.setPreferredSize(new Dimension(Math.round(86 * Look.scale), 18));
            Look.Bar bar = new Look.Bar((double) r.status[i] / max, 12);
            if (cols.get(words[i]) != null) bar.color = Look.parseHex(cols.get(words[i]));
            row.add(nm, BorderLayout.WEST);
            row.add(bar, BorderLayout.CENTER);
            row.add(Look.count(Look.num(r.status[i]), 12, Look.text, true), BorderLayout.EAST);
            list.add(row);
        }
        c.add(list, BorderLayout.CENTER);
        c.add(Look.label("Your own status wins; otherwise it is worked out from playtime and achievements.", 11, Look.muted, false), BorderLayout.SOUTH);
        return c;
    }

    // ---- rarest and easiest ------------------------------------------------------------------------

    /** Card with a ranked list shown as percentages (what the person still needs for each row). */
    private JComponent pctCard(String title, java.util.List<Stats.Row> rows, String what) {
        Look.Card c = new Look.Card(new BorderLayout(0, 10), 16);
        c.add(Look.label(title, 16, Look.text, true), BorderLayout.NORTH);
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        if (rows.isEmpty()) list.add(Look.label("Nothing yet. Run Update now so the program learns which achievements you still need.", 12, Look.muted, false));
        for (Stats.Row r : rows) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
            JPanel left = new JPanel(new GridLayout(2, 1, 0, 1));
            left.setOpaque(false);
            left.add(Look.label(r.name, 12, Look.text, true));
            left.add(Look.label(r.note, 11, Look.muted, false));
            row.add(left, BorderLayout.CENTER);
            row.add(Look.label(String.format("%.1f%%", r.value), 12, Look.acc, true), BorderLayout.EAST);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            list.add(row);
        }
        c.add(inner(list), BorderLayout.CENTER);
        return c;
    }
}
