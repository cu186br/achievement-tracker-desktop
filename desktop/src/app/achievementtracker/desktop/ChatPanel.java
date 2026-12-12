package app.achievementtracker.desktop;

import app.achievementtracker.core.Social;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/** The Chat page: messages with a friend, and the party you are in. */
final class ChatPanel extends JPanel {
    private final Ctx ctx;
    private String selected = "";               // "party", or a friend's id
    private final JPanel list = new JPanel(), header = new JPanel(new BorderLayout(10, 0)), msgs = new JPanel();
    private final JScrollPane msgScroll;
    private final JTextField input = Look.field("", 30, false);
    private final JButton send;
    private int seen = -1;
    private javax.swing.Timer timer;
    private final JPanel offline = new JPanel();       // the "temporarily offline" notice, above the list of chats

    ChatPanel(Ctx ctx) {
        super(new BorderLayout(14, 0));
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        setBorder(BorderFactory.createEmptyBorder(4, 4, 14, 14));
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        JPanel left = new JPanel(new BorderLayout());
        left.setOpaque(false);
        left.add(Look.scroll(ProfilePanel.wrapTop(list)), BorderLayout.CENTER);
        offline.setOpaque(false);
        offline.setLayout(new BorderLayout());
        left.add(offline, BorderLayout.NORTH);
        left.setPreferredSize(new Dimension(Math.round(270 * Look.scale), 100));
        add(left, BorderLayout.WEST);

        Look.Card right = new Look.Card(new BorderLayout(0, 10), 14);
        header.setOpaque(false);
        right.add(header, BorderLayout.NORTH);
        msgs.setOpaque(false);
        msgs.setLayout(new BoxLayout(msgs, BoxLayout.Y_AXIS));
        msgScroll = Look.scroll(ProfilePanel.wrapTop(msgs));
        right.add(msgScroll, BorderLayout.CENTER);
        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.setOpaque(false);
        send = Look.button("Send", true, e -> sendNow());
        input.addActionListener(e -> sendNow());
        bar.add(input, BorderLayout.CENTER);
        bar.add(send, BorderLayout.EAST);
        right.add(bar, BorderLayout.SOUTH);
        add(right, BorderLayout.CENTER);
        redraw();
        timer = new javax.swing.Timer(3000, e -> tick());
    }

    // the timer runs only while the page is part of a window, so a window that was rebuilt (a new look) does not leave an old one behind
    @Override public void addNotify() { super.addNotify(); timer.start(); }

    @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

    /** Called when the page opens or something arrived. */
    void rebuild() { redraw(); }

    private void tick() {
        if (!isShowing() || !Social.on(ctx.store())) return;
        final Hub hub = ctx.hub();
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() { hub.sync(); return null; }
            @Override protected void done() { if (hub.version() != seen) redraw(); }
        }.execute();
    }

    private static String when(long sec) {
        Date d = new Date(sec * 1000);
        boolean today = new SimpleDateFormat("yyyyMMdd").format(d).equals(new SimpleDateFormat("yyyyMMdd").format(new Date()));
        return new SimpleDateFormat(today ? "h:mm a" : "MMM d, h:mm a").format(d);
    }

    private void redraw() {
        final Hub hub = ctx.hub();
        if (!selected.isEmpty() && !selected.equals("party") && isShowing()) hub.markRead(selected);
        seen = hub.version();
        if (!Social.on(ctx.store())) {
            list.removeAll(); header.removeAll(); msgs.removeAll();
            msgs.add(note("Turn on Friends first (Friends page), then add a friend to chat with."));
            input.setEnabled(false); send.setEnabled(false);
            revalidate(); repaint();
            return;
        }
        Hub.Party party = hub.party();
        if (selected.equals("party") && party == null) selected = "";
        if (!selected.isEmpty() && !selected.equals("party")) { boolean ok = false; for (Hub.Friend f : hub.friends()) if (f.id.equals(selected)) ok = true; if (!ok) selected = ""; }
        offline.removeAll();
        if (hub.unreachable()) { JComponent oc = FriendsPanel.offlineCard(); offline.add(oc, BorderLayout.CENTER); offline.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0)); }
        drawList(hub, party);
        drawHeader(hub, party);
        drawMessages(hub, party);
        input.setEnabled(!selected.isEmpty()); send.setEnabled(!selected.isEmpty());
        revalidate(); repaint();
        SwingUtilities.invokeLater(() -> { JScrollBar b = msgScroll.getVerticalScrollBar(); b.setValue(b.getMaximum()); });
    }

    private static JComponent note(String text) {
        JComponent n = Look.wrapped(text, 13, Look.muted);
        n.setAlignmentX(LEFT_ALIGNMENT);
        return n;
    }

    private JComponent entry(String title, String sub, int unread, boolean on, final Runnable open) {
        Look.Card c = new Look.Card(new BorderLayout(8, 0), 10, 10, on);
        c.setAlignmentX(LEFT_ALIGNMENT);
        JPanel words = new JPanel();
        words.setOpaque(false);
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        words.add(Look.label(title, 13, on ? Look.acc : Look.text, true));
        if (!sub.isEmpty()) words.add(Look.label(sub, 11, Look.muted, false));
        c.add(words, BorderLayout.CENTER);
        if (unread > 0) c.add(Look.label(String.valueOf(unread), 12, Look.acc, true), BorderLayout.EAST);
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { open.run(); } });
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height + 4));
        return c;
    }

    /** Opens the conversation a notification was about: the party, or the friend with that name. */
    void focus(String what, String name) {
        if (what.equals("party") || what.equals("invite")) { choose("party"); return; }
        for (Hub.Friend f : ctx.hub().friends()) if (f.name.equals(name)) { choose(f.id); return; }
        redraw();
    }

    private void choose(String what) { selected = what; if (!what.equals("party")) ctx.hub().markRead(what); redraw(); input.requestFocusInWindow(); }

    private void drawList(final Hub hub, Hub.Party party) {
        list.removeAll();
        list.add(Look.label("Party", 14, Look.text, true));
        list.add(Box.createVerticalStrut(6));
        for (final Hub.Invite i : hub.invites()) {
            Look.Card c = new Look.Card(new BorderLayout(0, 6), 10, 10, true);
            c.setAlignmentX(LEFT_ALIGNMENT);
            c.add(Look.wrapped(i.hostName + " invited you to \"" + i.name + "\"", 12, Look.text), BorderLayout.NORTH);
            JPanel bt = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            bt.setOpaque(false);
            bt.add(Look.button("Join", true, e -> act("You joined the party.", () -> hub.acceptInvite(i.pid), "party")));
            bt.add(Look.button("Decline", false, e -> { hub.declineInvite(i.pid); redraw(); }));
            c.add(bt, BorderLayout.SOUTH);
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height + 4));
            list.add(c);
            list.add(Box.createVerticalStrut(6));
        }
        if (party != null) {
            list.add(entry(party.name, party.mine ? "You host · " + party.members.size() + " in the party" : party.members.size() + " in the party", 0, selected.equals("party"), () -> choose("party")));
        } else {
            JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            r.setOpaque(false);
            r.setAlignmentX(LEFT_ALIGNMENT);
            r.add(Look.button("Create a party", false, e -> {
                String n = Sheet.ask(ctx.frame(), "New party", "Name your party. Then invite friends from its header.", "Party", "Create");
                if (n == null) return;
                act("", () -> hub.createParty(n), "party");
            }));
            list.add(r);
        }
        list.add(Box.createVerticalStrut(14));
        list.add(Look.label("Friends", 14, Look.text, true));
        list.add(Box.createVerticalStrut(6));
        List<Hub.Friend> fs = hub.friends();
        if (fs.isEmpty()) list.add(note("No friends yet."));
        for (final Hub.Friend f : fs) {
            List<Hub.Msg> l = hub.dm(f.id);
            String last = l.isEmpty() ? "No messages yet" : (l.get(l.size() - 1).mine ? "You: " : "") + l.get(l.size() - 1).text;
            if (last.length() > 34) last = last.substring(0, 33) + "…";
            list.add(entry(f.name, last, hub.unread(f.id), selected.equals(f.id), () -> choose(f.id)));
            list.add(Box.createVerticalStrut(6));
        }
    }

    private void drawHeader(final Hub hub, final Hub.Party party) {
        header.removeAll();
        if (selected.isEmpty()) { header.add(Look.label("Chat", 16, Look.text, true), BorderLayout.WEST); return; }
        if (selected.equals("party")) {
            JPanel words = new JPanel();
            words.setOpaque(false);
            words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
            words.add(Look.label(party.name, 16, Look.text, true));
            StringBuilder m = new StringBuilder();
            for (Hub.Member x : party.members) { if (m.length() > 0) m.append(", "); m.append(x.name); }
            words.add(Look.label((party.ended ? "This party has ended. " : "") + m, 11, Look.muted, false));
            header.add(words, BorderLayout.CENTER);
            JPanel bt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            bt.setOpaque(false);
            bt.add(Look.button("Invite", false, e -> inviteMenu((Component) e.getSource(), hub, party)));
            bt.add(Look.button(party.mine ? "End party" : "Leave", false, e -> {
                if (Sheet.confirm(ctx.frame(), party.mine ? "End the party? Everyone in it loses the chat." : "Leave the party?", party.mine ? "End party" : "Leave party", party.mine ? "End party" : "Leave")) { hub.leaveParty(); selected = ""; redraw(); }
            }));
            header.add(bt, BorderLayout.EAST);
        } else {
            String name = "";
            for (Hub.Friend f : hub.friends()) if (f.id.equals(selected)) name = f.name;
            header.add(Look.label(name, 16, Look.text, true), BorderLayout.WEST);
            header.add(Look.label("Messages wait on the server until they read them.", 11, Look.muted, false), BorderLayout.CENTER);
        }
    }

    private void inviteMenu(Component at, final Hub hub, Hub.Party party) {
        JPopupMenu m = new JPopupMenu();
        int n = 0;
        for (final Hub.Friend f : hub.friends()) {
            boolean in = false;
            for (Hub.Member x : party.members) if (x.id.equals(f.id)) in = true;
            if (in) continue;
            JMenuItem it = new JMenuItem(f.name);
            it.addActionListener(e -> act("Invite sent to " + f.name + ".", () -> hub.invite(f.id), "party"));
            m.add(it);
            n++;
        }
        if (n == 0) { JMenuItem none = new JMenuItem("No friends to invite"); none.setEnabled(false); m.add(none); }
        m.show(at, 0, at.getHeight());
    }

    private void drawMessages(Hub hub, Hub.Party party) {
        msgs.removeAll();
        if (selected.isEmpty()) {
            msgs.add(note("Pick a friend on the left to message them, or create a party and invite friends."));
            return;
        }
        List<Hub.Msg> l = selected.equals("party") ? party.msgs : hub.dm(selected);
        String them = "Them";
        for (Hub.Friend f : hub.friends()) if (f.id.equals(selected)) them = f.name;
        if (l.isEmpty()) msgs.add(note("No messages yet. Say hello!"));
        for (Hub.Msg g : l) {
            if (g.sys) {
                JComponent s = Look.label(g.text, 11, Look.muted, false);
                s.setAlignmentX(LEFT_ALIGNMENT);
                msgs.add(s);
                msgs.add(Box.createVerticalStrut(6));
                continue;
            }
            String who = g.mine ? "You" : (g.name.isEmpty() ? them : g.name);
            JComponent h = Look.label(who + "  ·  " + when(g.at) + (g.mine && !g.sent ? "  ·  waiting to send" : ""), 11, g.mine ? Look.acc : Look.muted, false);
            h.setAlignmentX(LEFT_ALIGNMENT);
            msgs.add(h);
            JComponent t = Look.wrapped(g.text, 13, Look.text);
            t.setAlignmentX(LEFT_ALIGNMENT);
            msgs.add(t);
            msgs.add(Box.createVerticalStrut(8));
        }
    }

    private interface Task { void go() throws Hub.HubException; }

    /** Runs a network action off the screen thread, shows any problem, and opens `then` afterwards. */
    private void act(final String ok, final Task t, final String then) {
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() { try { t.go(); return ""; } catch (Hub.HubException e) { return e.getMessage(); } }
            @Override protected void done() {
                String r;
                try { r = get(); } catch (Exception e) { r = String.valueOf(e); }
                if (!r.isEmpty()) Sheet.message(ctx.frame(), r);
                else { if (!ok.isEmpty()) ctx.say(ok); if (ctx.hub().party() != null && then.equals("party")) selected = "party"; }
                redraw();
            }
        }.execute();
    }

    private void sendNow() {
        final String text = input.getText().trim();
        if (text.isEmpty() || selected.isEmpty()) return;
        input.setText("");
        final Hub hub = ctx.hub();
        final String to = selected;
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                try {
                    if (to.equals("party")) hub.sendParty(text);
                    else if (!hub.sendDm(to, text)) return "The server could not be reached. Your message will be sent as soon as it can.";
                    return "";
                } catch (Hub.HubException e) { return e.getMessage(); }
            }
            @Override protected void done() {
                try { String r = get(); if (!r.isEmpty()) ctx.say(r); } catch (Exception e) { ctx.say(String.valueOf(e)); }
                redraw();
            }
        }.execute();
    }
}
