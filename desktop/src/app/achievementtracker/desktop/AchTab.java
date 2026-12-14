package app.achievementtracker.desktop;

import app.achievementtracker.core.AchPins;
import app.achievementtracker.core.Earned;
import app.achievementtracker.core.HiddenReveal;
import app.achievementtracker.core.Models.AchData;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Rarity;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The Achievements tab of the game card: every achievement of the game (the ones you have and the ones you still need) with a search box,
 * a sort menu and filters. Hidden achievements show only their name and rarity until you ask to see them. The full list is read from Steam when
 * the tab opens (and kept for ten minutes); when Steam cannot be reached the saved data is shown instead.
 */
final class AchTab {
    private AchTab() { }

    /** One achievement in the list. */
    static final class Row {
        String api = "", name = "", desc = "", icon = "";
        boolean hidden, got;
        long time;
        double pct = -1;
        int points;
    }

    private static final String[] SORTS = {"Game order", "Rarest first", "Easiest first", "Recently unlocked", "Name"};
    private static final int PAGE = 80;
    private static final long KEEP_MS = 10 * 60 * 1000L;
    private static final Map<Integer, Object[]> CACHE = new HashMap<>();       // appid -> {time, rows}

    /** What a hidden achievement says until you look. */
    static final String HIDDEN_NOTE = "This is a hidden achievement. Its details will be shown once you have collected it.";

    static JComponent build(final Ctx ctx, final boolean steam, final int key, final String title) {
        final Store store = ctx.store();
        final int pinKey = steam ? key : -key;
        final Look.Card card = new Look.Card(new BorderLayout(0, 10), 18);
        final List<Row> rows = new ArrayList<>();
        final String[] query = {""};
        final String[] filter = {"all"};
        final int[] sort = {0};
        final int[] shown = {PAGE};
        final java.util.Set<String> asking = new java.util.HashSet<>();
        final JLabel note = (JLabel) Look.label(" ", 12, Look.muted, false);

        // ---- controls: search and sort on one line, the filters under them
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JPanel line1 = new JPanel(new BorderLayout(8, 0));
        line1.setOpaque(false);
        line1.setAlignmentX(Component.LEFT_ALIGNMENT);
        final JTextField search = Look.field("", 16, false);
        search.setToolTipText("Search by name or description");
        final JComboBox<String> sorter = new JComboBox<>(SORTS);
        Look.style(sorter);
        sorter.setPreferredSize(new Dimension(Math.round(190 * Look.scale), Math.round(34 * Look.scale)));
        line1.add(Look.label("Search", 12, Look.muted, false), BorderLayout.WEST);
        line1.add(search, BorderLayout.CENTER);
        line1.add(sorter, BorderLayout.EAST);
        top.add(line1);
        top.add(Box.createVerticalStrut(8));
        final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        chips.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(chips);
        card.add(top, BorderLayout.NORTH);

        final JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JComponent wrap = ProfilePanel.wrapTop(list);
        wrap.setBackground(Look.c(Look.card));
        JScrollPane sp = Look.scroll(wrap);
        sp.getViewport().setBackground(Look.c(Look.card));
        card.add(sp, BorderLayout.CENTER);
        card.add(note, BorderLayout.SOUTH);

        final Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            // chips with their counts
            int all = rows.size(), got = 0, hid = 0;
            for (Row r : rows) { if (r.got) got++; if (r.hidden && !r.got) hid++; }
            chips.removeAll();
            String[][] defs = {{"all", "All " + all}, {"got", "Collected " + got}, {"need", "Uncollected " + (all - got)}, {"hidden", "Hidden " + hid}};
            for (final String[] d : defs) chips.add(Look.button(d[1], filter[0].equals(d[0]), e -> { filter[0] = d[0]; shown[0] = PAGE; redraw[0].run(); }));
            chips.revalidate();
            chips.repaint();

            // the list: filtered, searched, sorted
            List<Row> out = new ArrayList<>();
            String q = query[0].trim().toLowerCase(Locale.ROOT);
            for (Row r : rows) {
                if (filter[0].equals("got") && !r.got) continue;
                if (filter[0].equals("need") && r.got) continue;
                if (filter[0].equals("hidden") && !(r.hidden && !r.got)) continue;
                if (!q.isEmpty()) {
                    boolean secret = r.hidden && !r.got && !HiddenReveal.has(store, pinKey, r.name);
                    if (!r.name.toLowerCase(Locale.ROOT).contains(q) && (secret || !r.desc.toLowerCase(Locale.ROOT).contains(q))) continue;
                }
                out.add(r);
            }
            sortRows(out, sort[0]);
            list.removeAll();
            if (rows.isEmpty()) list.add(plain(steam ? "No achievements to show yet. Press Update now." : "Nothing to show yet."));
            else if (out.isEmpty()) list.add(plain("Nothing matches."));
            int n = Math.min(shown[0], out.size());
            for (int i = 0; i < n; i++) {
                JComponent c = rowCard(ctx, steam, pinKey, out.get(i), asking, redraw[0]);
                c.setAlignmentX(Component.LEFT_ALIGNMENT);
                list.add(c);
                list.add(Box.createVerticalStrut(8));
            }
            if (n < out.size()) {
                final int more = out.size() - n;
                JComponent b = Look.button("Show " + Math.min(PAGE, more) + " more (" + more + " left)", false, e -> { shown[0] += PAGE; redraw[0].run(); });
                b.setAlignmentX(Component.LEFT_ALIGNMENT);
                list.add(b);
            }
            list.revalidate();
            list.repaint();
        };

        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void go() { query[0] = search.getText(); shown[0] = PAGE; redraw[0].run(); }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { go(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { go(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { go(); }
        });
        sorter.addActionListener(e -> { sort[0] = sorter.getSelectedIndex(); shown[0] = PAGE; redraw[0].run(); });

        // ---- data: what is saved shows at once, then the full list is read from Steam
        rows.addAll(saved(store, steam, key));
        redraw[0].run();
        final boolean canAsk = steam && !store.pref("key", "").trim().isEmpty() && !store.pref("steam", "").trim().isEmpty();
        Object[] hit;
        synchronized (CACHE) { hit = CACHE.get(key); }
        if (steam && hit != null && System.currentTimeMillis() - (Long) hit[0] < KEEP_MS) {
            @SuppressWarnings("unchecked") List<Row> cached = (List<Row>) hit[1];
            rows.clear();
            rows.addAll(cached);
            redraw[0].run();
        } else if (canAsk) {
            note.setText("Reading the full list from Steam...");
            new Thread(() -> {
                List<Row> got = null;
                String why = "";
                try { got = fetch(store, key); if (got == null) why = "Steam has no achievement list for this game."; } catch (Exception e) { why = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(); }
                final List<Row> fresh = got;
                final String reason = why;
                SwingUtilities.invokeLater(() -> {
                    if (fresh == null) { note.setText("Showing the saved list (what you still need and your rarest unlocks). " + reason); return; }
                    synchronized (CACHE) { CACHE.put(key, new Object[]{System.currentTimeMillis(), fresh}); }
                    rows.clear();
                    rows.addAll(fresh);
                    note.setText(" ");
                    redraw[0].run();
                });
            }, "ach-tab").start();
        } else if (steam) note.setText("Add your Steam key and ID in Settings to see every achievement. This is the saved list: what you still need and your rarest unlocks.");
        else note.setText("This is the list from the last update: what you still need and your rarest unlocks.");
        return card;
    }

    private static JComponent plain(String text) {
        JComponent l = Look.label(text, 13, Look.muted, false);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(BorderFactory.createEmptyBorder(6, 2, 6, 2));
        return l;
    }

    // ---- data --------------------------------------------------------------------------------------

    /** What is saved on this computer: the achievements you still need and the ones you earned that are kept (your rarest, or all of them for games with sets). */
    private static List<Row> saved(Store store, boolean steam, int key) {
        int k = steam ? key : -key;
        Map<String, Row> by = new java.util.LinkedHashMap<>();
        java.util.Set<String> gone = steam ? app.achievementtracker.core.Sets.archived(store, key) : java.util.Collections.<String>emptySet();
        for (Missing m : store.missing(k)) {
            if (gone.contains(m.name)) continue;
            Row r = new Row();
            r.name = m.name; r.desc = m.desc; r.pct = m.pct; r.points = m.points;
            by.put(m.name, r);
        }
        java.util.List<Rarity.Own> earned = new ArrayList<>(Rarity.forGame(store, k));
        if (steam) earned.addAll(Earned.forGame(store, key).values());
        for (Rarity.Own o : earned) {
            Row r = by.get(o.name);
            if (r == null) { r = new Row(); by.put(o.name, r); }
            r.name = o.name; r.desc = o.desc; r.pct = o.pct; r.time = o.time; r.got = true; r.icon = o.icon == null ? "" : o.icon;
        }
        return new ArrayList<>(by.values());
    }

    /** The whole list from Steam (null when the game has none); throws with Steam's own words when it could not be read. */
    private static List<Row> fetch(Store store, int appid) throws Exception {
        {
            SteamClient sc = new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", ""));
            AchData d = sc.achievements(sc.resolveId(), appid);
            if (d == null) return null;
            List<SteamClient.SchemaAch> schema = new ArrayList<>();
            Map<String, Double> pct = new HashMap<>();
            try { schema = sc.schema(appid); } catch (Exception e) { /* the list still works without the hidden flags and pictures */ }
            try { pct = sc.globalPercentages(appid); } catch (Exception e) { /* rarity is left out */ }
            Map<String, SteamClient.SchemaAch> sm = new HashMap<>();
            for (SteamClient.SchemaAch s : schema) sm.put(s.api, s);
            java.util.Set<String> gone = app.achievementtracker.core.Sets.archived(store, appid);
            List<Row> out = new ArrayList<>();
            for (app.achievementtracker.core.Models.Ach a : d.list) {
                if (gone.contains(a.name) && !a.achieved) continue;
                Row r = new Row();
                SteamClient.SchemaAch s = sm.get(a.api);
                r.api = a.api; r.name = a.name; r.got = a.achieved; r.time = a.unlockTime;
                r.desc = !a.desc.isEmpty() ? a.desc : s != null ? s.desc : "";
                r.hidden = s != null && s.hidden;
                r.icon = s == null ? "" : s.icon;
                Double p = pct.get(a.api);
                r.pct = p == null ? -1 : p;
                out.add(r);
            }
            boolean bare = false;
            for (Row r : out) if (r.desc.isEmpty() && !r.hidden) bare = true;
            if (bare) {                                                  // some games leave descriptions out of both lists: the public page has them
                Map<String, String> pub = sc.globalDescriptions(appid);
                for (Row r : out) if (r.desc.isEmpty() && pub.containsKey(r.name)) r.desc = pub.get(r.name);
            }
            return out;
        }
    }

    private static void sortRows(List<Row> rows, int how) {
        Comparator<Row> c;
        switch (how) {
            case 1: c = (a, b) -> Double.compare(a.pct < 0 ? 1e9 : a.pct, b.pct < 0 ? 1e9 : b.pct); break;
            case 2: c = (a, b) -> Double.compare(b.pct, a.pct); break;
            case 3: c = (a, b) -> Long.compare(b.time, a.time); break;
            case 4: c = (a, b) -> a.name.compareToIgnoreCase(b.name); break;
            default: return;                                         // the game's own order is the order they came in
        }
        Collections.sort(rows, c);
    }

    // ---- one row -----------------------------------------------------------------------------------

    private static JComponent rowCard(final Ctx ctx, final boolean steam, final int pinKey, final Row r, final java.util.Set<String> asking, final Runnable redraw) {
        final Store store = ctx.store();
        final boolean secret = r.hidden && !r.got && !HiddenReveal.has(store, pinKey, r.name);
        final boolean revealed = r.hidden && !r.got && !secret;
        final boolean asked = secret && asking.contains(r.name);
        JPanel p = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                Shape sh = new Look.RR(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 14, 14);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, r.got ? 0.25 : 0.45)));
                g.fill(sh);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.line, 0.6)));
                g.draw(sh);
                g.dispose();
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        p.add(icon(r, secret), BorderLayout.WEST);

        JPanel text = new JPanel(new BorderLayout(0, 3));
        text.setOpaque(false);
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        head.setOpaque(false);
        head.add(Look.label(r.name, 14, r.got ? Look.acc : Look.text, true));
        if (secret) head.add(Look.label("Hidden", 11, Look.muted, false));
        if (revealed) head.add(Look.label("Revealed", 11, Look.acc, false));
        text.add(head, BorderLayout.NORTH);
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        if (secret && !asked) {
            body.add(left(Look.wrapped(HIDDEN_NOTE, 12, Look.muted)));
            p.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            p.setToolTipText("Click to see this achievement's details");
            p.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { asking.add(r.name); redraw.run(); } });
        } else if (asked) {
            body.add(left(Look.wrapped("Reveal its secrets? You can hide them again later.", 12, Look.muted)));
            body.add(Box.createVerticalStrut(6));
            JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            b.setOpaque(false);
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.add(Look.button("Reveal", true, e -> { HiddenReveal.set(store, pinKey, r.name, true); asking.remove(r.name); redraw.run(); }));
            b.add(Look.button("Keep hidden", false, e -> { asking.remove(r.name); redraw.run(); }));
            body.add(b);
        } else {
            String d = r.desc.isEmpty() ? (revealed ? "Steam does not share this one's details until it is unlocked." : "") : r.desc;
            if (!d.isEmpty()) body.add(left(Look.wrapped(d, 12, Look.muted)));
            if (revealed) {
                JComponent again = Look.label("Hide again", 12, Look.acc, false);
                again.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                again.setAlignmentX(Component.LEFT_ALIGNMENT);
                again.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
                again.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { HiddenReveal.set(store, pinKey, r.name, false); redraw.run(); } });
                body.add(again);
            }
        }
        text.add(body, BorderLayout.CENTER);
        p.add(text, BorderLayout.CENTER);

        JPanel east = new JPanel(new BorderLayout(10, 0));
        east.setOpaque(false);
        if (!r.got) east.add(GameInfo.pinStar(ctx, pinKey, r.name), BorderLayout.WEST);
        String pct = steam ? (r.pct >= 0 ? String.format(Locale.US, "%.1f%%", r.pct) : "") : (r.points > 0 ? r.points + " pts" : r.pct >= 0 ? String.format(Locale.US, "%.1f%%", r.pct) : "");
        JPanel right = new JPanel(new GridLayout(2, 1, 0, 3));
        right.setOpaque(false);
        JLabel a = Look.label(pct, 14, r.got ? Look.acc : Look.text, true);
        a.setHorizontalAlignment(SwingConstants.RIGHT);
        JLabel b = Look.label(r.got ? (r.time > 0 ? GameInfo.date(r.time) : "Collected") : "Not yet", 11, Look.muted, false);
        b.setHorizontalAlignment(SwingConstants.RIGHT);
        right.add(a);
        right.add(b);
        east.add(right, BorderLayout.CENTER);
        p.add(east, BorderLayout.EAST);
        return p;
    }

    private static JComponent left(JComponent c) { c.setAlignmentX(Component.LEFT_ALIGNMENT); return c; }

    /** The achievement's picture (greyed until you have it), or a padlock while it is hidden. */
    private static JComponent icon(final Row r, final boolean secret) {
        final JComponent[] self = new JComponent[1];
        self[0] = new JComponent() {
            @Override public Dimension getPreferredSize() { int d = Math.round(44 * Look.scale); return new Dimension(d, d); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int w = getWidth(), h = getHeight(), d = Math.min(w, h);
                int x = (w - d) / 2, y = (h - d) / 2;
                Shape clip = new Look.RR(x, y, d, d, 10, 10);
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.bg, 0.6)));
                g.fill(clip);
                BufferedImage img = secret || r.icon.isEmpty() ? null : Images.get(r.icon, () -> SwingUtilities.invokeLater(() -> self[0].repaint()));
                if (img != null) {
                    Shape old = g.getClip();
                    g.clip(clip);
                    if (!r.got) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
                    Images.cover(g, img, x, y, d, d);
                    g.setClip(old);
                } else if (r.got) {                                  // earned, picture not known: a tick
                    g.setColor(Look.c(Look.acc));
                    g.setStroke(new BasicStroke(Math.max(2.5f, d / 12f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawPolyline(new int[]{x + d * 3 / 10, x + d * 9 / 20, x + d * 7 / 10}, new int[]{y + d / 2, y + d * 13 / 20, y + d * 7 /20}, 3);
                } else if (secret || !r.got) {
                    g.setColor(Look.c(Look.muted));
                    int bw = d / 2, bh = d * 5 / 12, bx = x + (d - bw) / 2, by = y + d / 2 - 1;
                    g.fillRoundRect(bx, by, bw, bh, 5, 5);
                    g.setStroke(new BasicStroke(Math.max(2f, d / 14f)));
                    g.drawArc(bx + bw / 6, by - bh * 2 / 3, bw * 2 / 3, bh * 4 / 3, 0, 180);
                }
                g.setColor(Look.c(ThemeMath.mix(Look.card, Look.line, 0.6)));
                g.draw(clip);
                g.dispose();
            }
        };
        return self[0];
    }
}
