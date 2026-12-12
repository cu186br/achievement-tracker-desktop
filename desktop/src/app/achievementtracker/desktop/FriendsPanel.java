package app.achievementtracker.desktop;

import app.achievementtracker.core.Json;
import app.achievementtracker.core.Metrics;
import app.achievementtracker.core.Showcase;
import app.achievementtracker.core.Social;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Map;

/** The Friends page: your account on the friends server, your friend code, what you share, requests, friends and their profiles. */
final class FriendsPanel extends JPanel {
    private final Ctx ctx;
    /** Once connected, the address stays out of sight unless Settings asks for it (so it is not in screenshots). */
    static boolean showServer(app.achievementtracker.core.Store s) { return "1".equals(s.pref("show_server", "0")); }

    private boolean loading;
    private int seen = -1;                    // the Hub version this page was last drawn from
    private JScrollPane pane;
    private javax.swing.Timer live;

    FriendsPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setOpaque(false);
        draw();
        live = new javax.swing.Timer(2000, e -> refreshIfChanged());      // pick up changes from the server without leaving the page
    }

    @Override public void addNotify() { super.addNotify(); live.start(); }

    @Override public void removeNotify() { live.stop(); super.removeNotify(); }

    /** Redraws when the friends data has changed, but never while the person is typing, and keeps the scroll position. */
    private void refreshIfChanged() {
        if (!isShowing() || !Social.on(ctx.store()) || ctx.hub() == null || ctx.hub().version() == seen) return;
        Component f = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (f instanceof javax.swing.text.JTextComponent && SwingUtilities.isDescendingFrom(f, this)) return;
        draw();
    }

    /** Draws the page, then (when signed in) asks the server for anything new. */
    void rebuild() { draw(); if (Social.on(ctx.store())) reload(); }

    private void reload() {
        if (loading) return;
        loading = true;
        ctx.shareNow();
        final Hub hub = ctx.hub();
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() { hub.sync(); return null; }
            @Override protected void done() { loading = false; draw(); }
        }.execute();
    }

    private interface Task { void go() throws Hub.HubException; }

    /** Opens the Steam sign-in page; if the browser cannot be opened the address is copied instead. */
    private void openSteam(String address) {
        try {
            if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) { java.awt.Desktop.getDesktop().browse(new java.net.URI(address)); return; }
        } catch (Exception e) { /* copied below */ }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(address), null);
        Sheet.message(ctx.frame(), "Could not open your browser. The sign-in address was copied: paste it into a browser.");
    }

    private void run(final String ok, final Task t) {
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() { try { t.go(); return ""; } catch (Hub.HubException e) { return e.getMessage(); } }
            @Override protected void done() {
                String r;
                try { r = get(); } catch (Exception e) { r = String.valueOf(e); }
                if (!r.isEmpty()) Sheet.message(ctx.frame(), r); else if (!ok.isEmpty()) ctx.say(ok);
                draw();
            }
        }.execute();
    }

    private void draw() {
        final int keep = pane == null ? 0 : pane.getVerticalScrollBar().getValue();
        seen = ctx.hub() == null ? -1 : ctx.hub().version();
        removeAll();
        final Store s = ctx.store();
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setOpaque(false);
        col.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));
        if (Social.on(s) && ctx.hub() != null && ctx.hub().unreachable()) { col.add(offlineCard()); col.add(Box.createVerticalStrut(14)); }
        col.add(connectCard());
        col.add(Box.createVerticalStrut(14));
        if (Social.on(s)) {
            col.add(addCard());
            col.add(Box.createVerticalStrut(14));
            Hub hub = ctx.hub();
            if (!hub.incoming().isEmpty() || !hub.waiting().isEmpty()) { col.add(requestsCard()); col.add(Box.createVerticalStrut(14)); }
            col.add(friendsCard());
        }
        pane = Look.scroll(ProfilePanel.wrapClear(col));
        pane.getViewport().setOpaque(false);
        pane.setOpaque(false);
        add(pane, BorderLayout.CENTER);
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> pane.getVerticalScrollBar().setValue(keep));
    }

    /** Shown while the friends server cannot be reached. */
    static JComponent offlineCard() {
        Look.Card c = new Look.Card(new BorderLayout(10, 4), 12, 12, false);
        c.setAlignmentX(LEFT_ALIGNMENT);
        JPanel words = new JPanel();
        words.setOpaque(false);
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        JComponent t = Look.label("Temporarily offline", 14, Look.text, true);
        t.setAlignmentX(LEFT_ALIGNMENT);
        JComponent d = Look.wrapped("The friends server cannot be reached right now. It keeps trying by itself. Messages you write are saved and sent when it is back.", 12, Look.muted);
        d.setAlignmentX(LEFT_ALIGNMENT);
        words.add(t);
        words.add(Box.createVerticalStrut(2));
        words.add(d);
        c.add(words, BorderLayout.CENTER);
        c.setMaximumSize(new Dimension(Short.MAX_VALUE, c.getPreferredSize().height + 40));
        return c;
    }

    private static JPanel row() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        p.setOpaque(false);
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    private static JComponent wrap(String text, int size, int colour) {
        JComponent c = Look.wrapped(text, size, colour);
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    private JComponent connectCard() {
        final Store s = ctx.store();
        final Hub hub = ctx.hub();
        Look.Card card = new Look.Card(new BorderLayout(0, 10), 16);
        card.setAlignmentX(LEFT_ALIGNMENT);
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        card.add(Look.label("Friends", 16, Look.text, true), BorderLayout.NORTH);
        if (!Social.on(s) && Social.registered(s)) {
            body.add(wrap("You are disconnected. Your account is saved on this computer, so reconnecting brings back the same friend code and friends.", 12, Look.muted));
            body.add(Box.createVerticalStrut(10));
            JPanel r0 = row();
            r0.add(Look.label("Your friend code", 12, Look.muted, false));
            r0.add(Look.label(s.pref("soc_code", ""), 22, Look.acc, true));
            body.add(r0);
            JComponent srv = Look.label("Server: " + Social.url(s), 11, Look.muted, false);
            srv.setAlignmentX(LEFT_ALIGNMENT);
            body.add(Box.createVerticalStrut(4));
            if (showServer(s)) body.add(srv);
            JPanel bt = row();
            bt.add(Look.button("Reconnect", true, e -> run("Reconnected.", () -> { hub.reconnect(); ctx.shareNow(); ctx.startHub(); hub.sync(); })));
            bt.add(Look.button("Forget this account", false, e -> { if (Sheet.confirm(ctx.frame(), "Forget this account on this computer? Your friends stay on the server. " + ("1".equals(s.pref("soc_steam", "")) ? "Sign in with Steam later to get the same account (and friend code) back." : "Without a Steam sign-in you would need a new account, with a new friend code.") + "", "Forget", "Forget")) { hub.signOut(); ctx.changed(); } }));
            body.add(Box.createVerticalStrut(10));
            body.add(bt);
        } else if (!Social.on(s)) {
            body.add(wrap("Connect to a friends server to add friends with a friend code, see their profile, badges, goals and showcase, compare with them, and chat or form a party. You only share what you choose, and there are no passwords.  If you run your own server, turn on \"Show the friends server address\" in Settings to change it.", 12, Look.muted));
            body.add(Box.createVerticalStrut(10));
            final JTextField url = Look.field(s.pref("soc_url", ""), 26, false), name = Look.field(Showcase.profileName(s), 16, false);
            JPanel r1 = row();
            r1.add(Look.label("Server address", 12, Look.muted, false));
            r1.add(url);
            JPanel r2 = row();
            r2.add(Look.label("Your name", 12, Look.muted, false));
            r2.add(name);
            body.add(r1);
            body.add(Box.createVerticalStrut(2));
            body.add(wrap("There is no built-in server. Ask whoever runs your friends server for its address.", 11, Look.muted));
            body.add(Box.createVerticalStrut(6));
            body.add(r2);
            body.add(Box.createVerticalStrut(8));
            body.add(wrap("Sign in with Steam and the server keeps your account for good: if you ever lose or delete the data on this computer, signing in again brings back the same friend code, friends and chats. Steam does the checking in your browser; this program never sees your Steam password.", 12, Look.muted));
            JPanel r3 = row();
            r3.add(Look.button("Sign in with Steam", true, e -> {
                final String u = url.getText().trim(), n = name.getText().trim().isEmpty() ? "Player" : name.getText().trim();
                if (u.isEmpty()) { Sheet.message(ctx.frame(), "Enter the server address first, for example https://friends.example.com"); return; }
                Showcase.setProfileName(s, n);
                try { openSteam(hub.steamStart(u)); } catch (Hub.HubException x) { Sheet.message(ctx.frame(), x.getMessage()); return; }
                ctx.say("Waiting for you to sign in with Steam in your browser...");
                run("Connected. Your friend code is ready.", () -> { hub.steamFinish(n); ctx.shareNow(); ctx.startHub(); hub.sync(); });
            }));
            r3.add(Look.button("Create without Steam", false, e -> {
                final String u = url.getText().trim(), n = name.getText().trim().isEmpty() ? "Player" : name.getText().trim();
                if (u.isEmpty()) { Sheet.message(ctx.frame(), "Enter the server address first, for example https://friends.example.com"); return; }
                if (!Sheet.confirm(ctx.frame(), "An account made without Steam lives only on this computer. If you lose this computer's data you cannot get the account back. Continue?", "Create", "Cancel")) return;
                Showcase.setProfileName(s, n);
                run("Connected. Your friend code is ready.", () -> { hub.register(u, n); ctx.shareNow(); ctx.startHub(); hub.sync(); });
            }));
            body.add(Box.createVerticalStrut(8));
            body.add(r3);
        } else {
            JPanel r0 = row();
            r0.add(Look.label("Your friend code", 12, Look.muted, false));
            r0.add(Look.label(hub.code(), 22, Look.acc, true));
            r0.add(Look.button("Copy", false, e -> { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(hub.code()), null); ctx.say("Friend code copied."); }));
            body.add(r0);
            JComponent srv = Look.label("Server: " + hub.url() + (hub.online() ? "" : "  (cannot be reached right now)"), 11, Look.muted, false);
            srv.setAlignmentX(LEFT_ALIGNMENT);
            body.add(Box.createVerticalStrut(4));
            if (showServer(s)) body.add(srv);
            body.add(Box.createVerticalStrut(10));
            if ("1".equals(s.pref("soc_steam", ""))) {
                body.add(Box.createVerticalStrut(6));
                body.add(wrap("Protected by your Steam sign-in: sign in with Steam on any computer to get this account back.", 12, Look.muted));
            } else {
                body.add(Box.createVerticalStrut(6));
                body.add(wrap("This account is only on this computer. Link it to Steam so it can never be lost.", 12, Look.muted));
                JPanel lk = row();
                lk.add(Look.button("Link to Steam", true, e -> {
                    try { openSteam(hub.steamStart(hub.url())); } catch (Hub.HubException x) { Sheet.message(ctx.frame(), x.getMessage()); return; }
                    ctx.say("Waiting for you to sign in with Steam in your browser...");
                    run("Linked. This account is now protected by Steam.", () -> hub.steamLinkFinish());
                }));
                body.add(lk);
            }
            body.add(Box.createVerticalStrut(10));
            JPanel sh = row();
            sh.add(Look.label("Share with friends:", 12, Look.muted, false));
            for (String[] p : new String[][]{{"overview", "Overview"}, {"badges", "Badges"}, {"goals", "Goals"}, {"showcase", "Showcase"}, {"playing", "What I'm playing"}}) sh.add(box("soc_share_" + p[0], p[1]));
            body.add(sh);
            JPanel bt = row();
            bt.add(Look.button("Refresh", true, e -> reload()));
            bt.add(Look.button("Disconnect", false, e -> { if (Sheet.confirm(ctx.frame(), "Disconnect from the friends server? Your account stays saved on this computer, so reconnecting gives you the same friend code and friends.", "Disconnect", "Disconnect")) { hub.disconnect(); ctx.changed(); } }));
            body.add(Box.createVerticalStrut(6));
            body.add(bt);
        }
        card.add(body, BorderLayout.CENTER);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height + 20));
        return card;
    }

    private JCheckBox box(final String key, String label) {
        final Store s = ctx.store();
        final JCheckBox c = new JCheckBox(label, !"0".equals(s.pref(key, "1")));
        c.setOpaque(false);
        c.setForeground(Look.c(Look.text));
        c.setFont(Look.f(12, false));
        c.addActionListener(e -> { s.setPref(key, c.isSelected() ? "1" : "0"); ctx.shareNow(); });
        return c;
    }

    private JComponent addCard() {
        Look.Card card = new Look.Card(new BorderLayout(0, 8), 16);
        card.setAlignmentX(LEFT_ALIGNMENT);
        card.add(Look.label("Add a friend", 14, Look.text, true), BorderLayout.NORTH);
        final JTextField code = Look.field("", 12, false);
        JPanel r = row();
        r.add(code);
        r.add(Look.button("Send request", true, e -> {
            final String c = code.getText().trim();
            if (c.isEmpty()) return;
            run("Request sent (or you are now friends).", () -> ctx.hub().add(c));
        }));
        card.add(r, BorderLayout.CENTER);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height + 20));
        return card;
    }

    private JComponent requestsCard() {
        final Hub hub = ctx.hub();
        Look.Card card = new Look.Card(new BorderLayout(0, 8), 16);
        card.setAlignmentX(LEFT_ALIGNMENT);
        card.add(Look.label("Requests", 14, Look.text, true), BorderLayout.NORTH);
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        for (final Hub.Friend p : hub.incoming()) {
            JPanel r = row();
            r.add(Look.label(p.name + " wants to be friends", 13, Look.text, true));
            r.add(Look.button("Accept", true, e -> run("You are now friends with " + p.name + ".", () -> hub.accept(p.id))));
            r.add(Look.button("Decline", false, e -> run("", () -> hub.decline(p.id))));
            rows.add(r);
            rows.add(Box.createVerticalStrut(6));
        }
        for (final Hub.Friend p : hub.waiting()) {
            JPanel r = row();
            r.add(Look.label("Waiting for " + p.name + " to accept", 13, Look.muted, false));
            r.add(Look.button("Cancel", false, e -> run("", () -> hub.decline(p.id))));
            rows.add(r);
            rows.add(Box.createVerticalStrut(6));
        }
        card.add(rows, BorderLayout.CENTER);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height + 20));
        return card;
    }

    private JComponent friendsCard() {
        final Hub hub = ctx.hub();
        List<Hub.Friend> list = hub.friends();
        Look.Card card = new Look.Card(new BorderLayout(0, 8), 16);
        card.setAlignmentX(LEFT_ALIGNMENT);
        card.add(Look.label("Your friends (" + list.size() + ")" + (loading ? "  checking..." : ""), 14, Look.text, true), BorderLayout.NORTH);
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        if (list.isEmpty()) rows.add(wrap("No friends yet. Share your friend code, or add someone with theirs.", 12, Look.muted));
        for (final Hub.Friend p : list) {
            JPanel r = new JPanel(new BorderLayout(10, 0));
            r.setOpaque(false);
            r.setAlignmentX(LEFT_ALIGNMENT);
            JPanel words = new JPanel();
            words.setOpaque(false);
            words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
            words.add(Look.label(p.name, 14, Look.text, true));
            words.add(Look.label(state(p), 11, Look.muted, false));
            if (!p.playing.isEmpty()) words.add(Look.label("\u25B6 Playing " + p.playing, 11, Look.acc, true));
            int ps = Math.round(40 * Look.scale);
            String url = p.avatar;                                      // the picture the server knows, else the one remembered from their profile
            if (url.isEmpty()) url = ctx.store().pref("fav_" + p.id, "");
            else if (!url.equals(ctx.store().pref("fav_" + p.id, ""))) ctx.store().setPref("fav_" + p.id, url);
            JComponent pic = safeImage(url) ? new ProfilePanel.Avatar(url, ps) : new Avatar(p.name, ps);
            JPanel picBox = new JPanel(new GridBagLayout());          // keeps the picture level with the two lines of text
            picBox.setOpaque(false);
            picBox.add(pic);
            r.add(picBox, BorderLayout.WEST);
            r.add(words, BorderLayout.CENTER);
            JPanel bt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            bt.setOpaque(false);
            bt.add(Look.button("View", true, e -> open(p, "Overview")));
            bt.add(Look.button("Remove", false, e -> { if (Sheet.confirm(ctx.frame(), "Remove " + p.name + " from your friends?", "Remove friend", "Remove")) run("", () -> hub.remove(p.id)); }));
            r.add(bt, BorderLayout.EAST);
            r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height + 6));
            rows.add(r);
            rows.add(Box.createVerticalStrut(8));
        }
        card.add(rows, BorderLayout.CENTER);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height + 20));
        return card;
    }

    private static String state(Hub.Friend p) {
        if (p.seen <= 0) return "Has not connected yet";
        long d = System.currentTimeMillis() / 1000 - p.seen;
        return d < 90 ? "Online now" : "Last seen " + ago(p.seen);
    }

    private static String ago(long sec) {
        if (sec <= 0) return "a while ago";
        long d = System.currentTimeMillis() / 1000 - sec;
        if (d < 3600) return Math.max(1, d / 60) + " min ago";
        if (d < 86400) return d / 3600 + " h ago";
        return d / 86400 + " days ago";
    }

    // ---- a friend's profile ---------------------------------------------------------------------

    private void open(final Hub.Friend p, final String tab) {
        new SwingWorker<Hub.View, Void>() {
            @Override protected Hub.View doInBackground() throws Exception { return ctx.hub().view(p.id); }
            @Override protected void done() {
                try { show(p, get(), tab); }
                catch (Exception e) { Sheet.message(ctx.frame(), e.getCause() != null ? e.getCause().getMessage() : String.valueOf(e.getMessage())); }
            }
        }.execute();
    }

    private void show(Hub.Friend who, Hub.View view, String first) {
        final String name = who.name;
        final Map<String, Object> prof = view.profile;
        shownAt = view.at;
        final Sheet sh = new Sheet(ctx.frame(), name);
        sh.noTitleBar();
        final JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));
        Map<String, Object> hov = Json.map(prof.get("overview"));
        String sub = hov.isEmpty() ? "" : "Level " + Json.lng(hov.get("level"), 0) + (Json.str(hov.get("title"), "").isEmpty() ? "" : "  \u00b7  " + Json.str(hov.get("title"), ""));
        Look.Card top = new Look.Card(new BorderLayout(14, 0), 14);
        String pic = Json.str(hov.get("avatar"), "");
        if (safeImage(pic) && !who.id.isEmpty() && !pic.equals(ctx.store().pref("fav_" + who.id, ""))) { ctx.store().setPref("fav_" + who.id, pic); draw(); }
        else if (pic.isEmpty()) pic = ctx.store().pref("fav_" + who.id, "");
        int av = Math.round(60 * Look.scale);
        top.add(safeImage(pic) ? (JComponent) new ProfilePanel.Avatar(pic, av) : new Avatar(name), BorderLayout.WEST);
        JPanel who2 = new JPanel(new GridLayout(0, 1, 0, 2));
        who2.setOpaque(false);
        who2.add(new Look.Marquee(name, 19, Look.text, true));
        if (!sub.isEmpty()) who2.add(new Look.Marquee(sub, 13, Look.acc, true));
        who2.add(new Look.Marquee(view.live ? state(who) : "The server could not be reached. This is what they shared when you last saw them (" + ago(view.at) + ").", 11, Look.muted, false));
        top.add(who2, BorderLayout.CENTER);
        root.add(top, BorderLayout.NORTH);
        final JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        final JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tabs.setOpaque(false);
        final String[] names = {"Overview", "Badges", "Goals", "Showcase"};
        final Runnable[] draw = new Runnable[1];
        final String[] cur = {first.equals("Compare") ? "Overview" : first};
        final boolean[] cmp = {first.equals("Compare")};
        final JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        tools.setOpaque(false);
        draw[0] = () -> {
            tabs.removeAll();
            for (final String n : names) tabs.add(Look.button(n, n.equals(cur[0]), e -> { cur[0] = n; draw[0].run(); }));
            tools.removeAll();
            if (cur[0].equals("Overview") || cur[0].equals("Badges")) tools.add(Look.button(cmp[0] ? "\u2713  Comparing with you" : "Compare with me", cmp[0], e -> { cmp[0] = !cmp[0]; draw[0].run(); }));
            body.removeAll();
            JScrollPane sp = Look.scroll(ProfilePanel.wrapTop(content(cur[0], prof, cmp[0])));
            body.add(sp, BorderLayout.CENTER);
            tabs.revalidate(); tabs.repaint(); tools.revalidate(); tools.repaint(); body.revalidate(); body.repaint();
        };
        JPanel tabRow = new JPanel(new BorderLayout(10, 0));
        tabRow.setOpaque(false);
        tabRow.add(tabs, BorderLayout.CENTER);
        tabRow.add(tools, BorderLayout.EAST);
        JPanel mid = new JPanel(new BorderLayout(0, 8));
        mid.setOpaque(false);
        mid.add(tabRow, BorderLayout.NORTH);
        mid.add(body, BorderLayout.CENTER);
        root.add(mid, BorderLayout.CENTER);
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bt.setOpaque(false);
        bt.add(Look.button("Close", true, e -> sh.dispose()));
        root.add(bt, BorderLayout.SOUTH);
        draw[0].run();
        sh.setContentPane(root);
        sh.setSize(980, 680);
        sh.setVisible(true);
    }

    /** Pictures come from a friend's data, so only Steam's and RetroAchievements' own picture servers are used. */
    static boolean safeImage(String u) {
        if (u == null || !u.startsWith("https://")) return false;
        String h = u.substring(8);
        int e = h.indexOf('/');
        if (e > 0) h = h.substring(0, e);
        return h.endsWith(".steamstatic.com") || h.equals("steamcdn-a.akamaihd.net") || h.endsWith(".retroachievements.org") || h.equals("retroachievements.org");
    }

    /** A game's picture across the top of a card, cropped to fit. */
    private static final class Banner extends JComponent {
        private final String url;
        Banner(String url) { this.url = url; setPreferredSize(new Dimension(10, Math.round(92 * Look.scale))); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            Shape r = new Look.RR(0, 0, getWidth(), getHeight(), 10, 10);
            g.setColor(Look.c(Look.track));
            g.fill(r);
            java.awt.image.BufferedImage img = Images.banner(url, () -> SwingUtilities.invokeLater(this::repaint));
            if (img != null) { g.clip(r); Images.cover(g, img, 0, 0, getWidth(), getHeight()); }
            g.dispose();
        }
    }

    /** A round badge with the person's first letter. */
    private static final class Avatar extends JComponent {
        private final String letter;
        Avatar(String name) { this(name, Math.round(54 * Look.scale)); }
        Avatar(String name, int s) {
            String n = name == null ? "" : name.trim();
            letter = n.isEmpty() ? "?" : n.substring(0, n.offsetByCodePoints(0, 1)).toUpperCase(java.util.Locale.ROOT);
            setPreferredSize(new Dimension(s, s));
        }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            int s = Math.min(getWidth(), getHeight());
            g.setColor(Look.c(Look.acc));
            g.fillOval(0, 0, s, s);
            g.setFont(Look.safe(Look.f(Math.max(11f, s * 0.4f), true), letter));
            g.setColor(Look.c(Look.bg));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(letter, (s - fm.stringWidth(letter)) / 2, (s - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    private static String num(long n) { return String.format(java.util.Locale.US, "%,d", n); }

    private long shownAt;            // when the shown friend was last seen on the server

    private JComponent content(String tab, Map<String, Object> prof, boolean compare) {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        boolean has = false;
        Map<String, Object> ov = Json.map(prof.get("overview"));
        Map<String, Object> stats = Json.map(ov.get("stats"));
        if (tab.equals("Overview")) {
            if (ov.isEmpty()) return note("They are not sharing their overview.");
            boolean cmp = compare;
            col = new Look.Card(null, 14);
            col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
            long nowMs = ctx.now();
            Map<String, Long> mine = Metrics.compute(ctx.store(), nowMs, ctx.tz());
            app.achievementtracker.core.Xp.Profile me = app.achievementtracker.core.Xp.profile(ctx.store());
            if (cmp) col.add(statRow(true, "", "You", Json.str(prof.get("name"), "Friend"), 0, 0));
            Map<String, Object> pl = Json.map(prof.get("playing"));
            long seenSec = shownAt;
            if (!pl.isEmpty() && (seenSec > 0 && nowMs / 1000 - seenSec < 600)) {
                long since = Json.lng(pl.get("since"), 0), mins = since > 0 ? Math.max(0, (nowMs / 1000 - since) / 60) : 0;
                JLabel np = Look.label("\u25B6 Playing now: " + Json.str(pl.get("name"), "a game") + (mins > 0 ? "  (" + (mins >= 60 ? mins / 60 + " h " + mins % 60 + " min" : mins + " min") + ")" : ""), 14, Look.acc, true);
                np.setAlignmentX(Component.LEFT_ALIGNMENT);
                col.add(np);
            }
            col.add(Box.createVerticalStrut(6));
            col.add(statRow(cmp, "Title", me.title, Json.str(ov.get("title"), ""), 0, 0));
            col.add(statRow(cmp, "Level", String.valueOf(me.level), String.valueOf(Json.lng(ov.get("level"), 0)), me.level, Json.lng(ov.get("level"), 0)));
            col.add(statRow(cmp, "XP", num(me.total), num(Json.lng(ov.get("total"), 0)), me.total, Json.lng(ov.get("total"), 0)));
            for (String[] l : Metrics.LABELS) {
                if (l[0].equals("level")) continue;
                long a = mine.containsKey(l[0]) ? mine.get(l[0]) : 0, b = Json.lng(stats.get(l[0]), 0);
                col.add(statRow(cmp, l[1], num(a), num(b), a, b));
            }
            has = true;
        } else if (tab.equals("Badges")) {
            List<Object> l = Json.list(prof.get("badges"));
            if (!prof.containsKey("badges")) return note("They are not sharing their badges.");
            int earned = 0;
            for (Object o : l) if (Json.bool(Json.map(o).get("earned"), false)) earned++;
            final java.util.Set<String> mineEarned = new java.util.HashSet<>();
            if (compare) for (app.achievementtracker.core.Badges.Badge mb : app.achievementtracker.core.Badges.all(ctx.store(), ctx.now(), ctx.tz())) if (mb.earned) mineEarned.add(mb.name);
            int both = 0;
            if (compare) for (Object o : l) { Map<String, Object> b = Json.map(o); if (Json.bool(b.get("earned"), false) && mineEarned.contains(Json.str(b.get("name"), ""))) both++; }
            col.add(left(Look.label(compare ? "You " + mineEarned.size() + "   \u00b7   Them " + earned + "   \u00b7   Both " + both : earned + " of " + l.size() + " badges earned", 13, Look.muted, false)));
            col.add(Box.createVerticalStrut(8));
            JPanel bg = new JPanel(new GridLayout(0, 3, 8, 8));
            bg.setOpaque(false);
            bg.setAlignmentX(LEFT_ALIGNMENT);
            java.util.Set<String> shown = new java.util.HashSet<>();
            int cards = 0;
            for (Object o : l) {                      // theirs first (earned), then the ones only you have in compare mode
                Map<String, Object> b = Json.map(o);
                boolean they = Json.bool(b.get("earned"), false);
                if (!they) continue;
                shown.add(Json.str(b.get("name"), ""));
                bg.add(badgeCard(Json.str(b.get("name"), ""), Json.str(b.get("desc"), ""), compare, mineEarned.contains(Json.str(b.get("name"), "")), true));
                cards++;
            }
            if (compare) for (app.achievementtracker.core.Badges.Badge mb : app.achievementtracker.core.Badges.all(ctx.store(), ctx.now(), ctx.tz())) {
                if (!mb.earned || shown.contains(mb.name)) continue;
                bg.add(badgeCard(mb.name, mb.desc, true, true, false));
                cards++;
            }
            if (cards > 0) col.add(bg);
            earned = cards;
            if (earned == 0) col.add(note("No badges earned yet."));
            has = true;
        } else if (tab.equals("Goals")) {
            if (!prof.containsKey("goals")) return note("They are not sharing their goals.");
            List<Object> l = Json.list(prof.get("goals"));
            if (l.isEmpty()) return note("They have no goals set.");
            for (Object o : l) {
                Map<String, Object> g = Json.map(o);
                long t = Json.lng(g.get("target"), 1), pr = Json.lng(g.get("progress"), 0);
                Look.Card gc = new Look.Card(new BorderLayout(0, 6), 12);
                JPanel gt = new JPanel(new BorderLayout());
                gt.setOpaque(false);
                gt.add(new Look.Marquee((pr >= t ? "\u2713  " : "") + Json.str(g.get("title"), ""), 13, pr >= t ? Look.acc : Look.text, true), BorderLayout.CENTER);
                gt.add(Look.label(num(pr) + " / " + num(t), 12, Look.muted, false), BorderLayout.EAST);
                gc.add(gt, BorderLayout.NORTH);
                gc.add(new Look.Bar(t <= 0 ? 1 : Math.min(1.0, (double) pr / t), 8), BorderLayout.CENTER);
                JPanel gw = new JPanel(new BorderLayout());
                gw.setOpaque(false);
                gw.setAlignmentX(LEFT_ALIGNMENT);
                gw.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
                gw.add(gc, BorderLayout.CENTER);
                gw.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.round(84 * Look.scale)));
                col.add(gw);
            }
            has = true;
        } else {
            if (!prof.containsKey("showcase")) return note("They are not sharing their showcase.");
            List<Object> l = Json.list(prof.get("showcase"));
            List<Object> rare = prof.containsKey("rare") ? Json.list(prof.get("rare")) : new java.util.ArrayList<Object>(), ach = prof.containsKey("ach") ? Json.list(prof.get("ach")) : new java.util.ArrayList<Object>();
            if (l.isEmpty() && rare.isEmpty() && ach.isEmpty()) return note("Their showcase is empty.");
            if (!rare.isEmpty()) { col.add(left(Look.label("Rarest achievements", 14, Look.text, true))); col.add(achGrid(rare)); }
            if (!ach.isEmpty()) { col.add(left(Look.label("Achievement showcase", 14, Look.text, true))); col.add(achGrid(ach)); }
            if (l.isEmpty()) { has = true; return col; }
            if (!rare.isEmpty() || !ach.isEmpty()) col.add(left(Look.label("Showcase", 14, Look.text, true)));
            JPanel grid = new JPanel(new GridLayout(0, 3, 10, 10));
            grid.setOpaque(false);
            grid.setAlignmentX(LEFT_ALIGNMENT);
            for (Object o : l) {
                Map<String, Object> it = Json.map(o);
                Look.Card c = new Look.Card(new BorderLayout(0, 6), 10);
                String img = Json.str(it.get("image"), "");
                if (safeImage(img)) c.add(new Banner(img), BorderLayout.NORTH);
                JPanel words = new JPanel(new GridLayout(0, 1, 0, 2));
                words.setOpaque(false);
                words.add(new Look.Marquee(Json.str(it.get("title"), ""), 13, Look.text, true));
                words.add(new Look.Marquee(Json.str(it.get("subtitle"), "") + " \u00b7 " + Json.str(it.get("type"), ""), 11, Look.muted, false));
                c.add(words, BorderLayout.CENTER);
                grid.add(c);
            }
            col.add(grid);
            has = true;
        }
        return col;
    }

    /** A friend's achievement tiles: the picture, the name, what it asks for, and how rare it is. */
    private static JComponent achGrid(List<Object> items) {
        JPanel grid = new JPanel(new GridLayout(0, 2, 10, 10));
        grid.setOpaque(false);
        grid.setAlignmentX(LEFT_ALIGNMENT);
        grid.setBorder(BorderFactory.createEmptyBorder(6, 0, 12, 0));
        for (Object o : items) {
            Map<String, Object> it = Json.map(o);
            Look.Card c = new Look.Card(new BorderLayout(10, 0), 10);
            String icon = Json.str(it.get("icon"), "");
            if (safeImage(icon)) {
                JPanel pb = new JPanel(new GridBagLayout());
                pb.setOpaque(false);
                pb.add(new ProfilePanel.Avatar(icon, Math.round(44 * Look.scale)));
                c.add(pb, BorderLayout.WEST);
            }
            JPanel words = new JPanel(new GridLayout(0, 1, 0, 2));
            words.setOpaque(false);
            words.add(new Look.Marquee(Json.str(it.get("title"), ""), 13, Look.text, true));
            String d = Json.str(it.get("desc"), "");
            if (!d.isEmpty()) words.add(new Look.Marquee(d, 11, Look.muted, false));
            words.add(new Look.Marquee(Json.str(it.get("subtitle"), ""), 11, Look.muted, false));
            c.add(words, BorderLayout.CENTER);
            grid.add(c);
        }
        return grid;
    }

    /** One badge as a card; in compare mode it also says whether you and they have it. */
    private static JComponent badgeCard(String name, String desc, boolean compare, boolean you, boolean they) {
        Look.Card bc = new Look.Card(new BorderLayout(0, 3), 10);
        bc.add(new Look.Marquee("\u2605  " + name, 13, Look.text, true), BorderLayout.NORTH);
        if (!desc.isEmpty()) bc.add(new Look.Marquee(desc, 11, Look.muted, false), BorderLayout.CENTER);
        if (compare) {
            JPanel who = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
            who.setOpaque(false);
            who.add(Look.label((you ? "\u2713" : "\u2013") + "  You", 11, you ? Look.acc : Look.muted, you));
            who.add(Look.label((they ? "\u2713" : "\u2013") + "  Them", 11, they ? Look.acc : Look.muted, they));
            bc.add(who, BorderLayout.SOUTH);
        }
        return bc;
    }

    private static JLabel lt(JLabel l) { l.setHorizontalAlignment(SwingConstants.LEFT); return l; }

    private static JComponent left(JComponent c) { c.setAlignmentX(LEFT_ALIGNMENT); return c; }

    private static JComponent note(String text) {
        JComponent n = Look.wrapped(text, 13, Look.muted);
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(n, BorderLayout.NORTH);
        return p;
    }

    /** One line of stats: label and the friend's value, or in compare mode you | label | them with the higher one lit. */
    private JComponent statRow(boolean cmp, String label, String mine, String theirs, long a, long b) {
        JPanel r = new JPanel(cmp ? new GridLayout(1, 3, 8, 0) : new BorderLayout(12, 0));
        r.setOpaque(false);
        r.setAlignmentX(LEFT_ALIGNMENT);
        java.awt.Color ln = Look.c(Look.line);
        r.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, new java.awt.Color(ln.getRed(), ln.getGreen(), ln.getBlue(), 120)),
            BorderFactory.createEmptyBorder(5, 0, 5, 0)));
        if (cmp) {
            r.add(align(Look.label(mine, 13, a > b ? Look.acc : Look.text, a > b), SwingConstants.LEFT));
            r.add(align(Look.label(label, 12, Look.muted, false), SwingConstants.CENTER));
            r.add(align(Look.label(theirs, 13, b > a ? Look.acc : Look.text, b > a), SwingConstants.RIGHT));
        } else {
            r.add(align(Look.label(label, 13, Look.muted, false), SwingConstants.LEFT), BorderLayout.CENTER);
            r.add(align(Look.label(theirs, 13, Look.text, true), SwingConstants.RIGHT), BorderLayout.EAST);
        }
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height + 2));
        return r;
    }

    private static JLabel align(JLabel l, int how) { l.setHorizontalAlignment(how); return l; }
}
