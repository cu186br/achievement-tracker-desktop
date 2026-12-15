package app.achievementtracker.desktop;

import app.achievementtracker.core.Alerts;
import app.achievementtracker.core.ApiException;
import app.achievementtracker.core.Discord;
import app.achievementtracker.core.Prices;
import app.achievementtracker.core.RaClient;
import app.achievementtracker.core.ThemeMath;
import app.achievementtracker.core.Store;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The Settings page: one card per topic; each card has its own Apply button (greyed out until something on it has changed) and Revert. */
final class SettingsPanel extends JPanel {
    private final Ctx ctx;
    private final List<Field> fields = new ArrayList<>();
    private Map<String, String> colours;

    /** One saved setting and the control that edits it. */
    private static final class Field {
        final String key, def;
        final JComponent comp;
        String saved = "";               // the value as last applied: a card is changed when a control no longer shows it
        Field(String key, String def, JComponent comp) { this.key = key; this.def = def; this.comp = comp; }
    }

    /** One card's controls with its Apply and Revert buttons. */
    private final class CardState {
        final List<Field> list = new ArrayList<>();
        JPanel card;
        JButton apply, revert;
        final JLabel msg = Look.label(" ", 12, Look.muted, false);

        boolean dirty() { for (Field f : list) if (!read(f).equals(f.saved)) return true; return false; }

        void update() {
            boolean d = dirty();
            if (apply != null) apply.setEnabled(d);
            if (revert != null) revert.setEnabled(d);
            if (d && msg.getText().trim().length() > 0 && !msg.getText().startsWith("Not applied")) msg.setText(" ");
            if (apply != null) { apply.repaint(); revert.repaint(); }
        }

        void apply() {
            Store s = ctx.store();
            String countryBefore = Prices.country(s);
            boolean country = false;
            for (Field f : list) { if (f.key.equals("price_cc")) country = true; s.setPref(f.key, read(f)); f.saved = read(f); }
            msg.setText("Applied.");
            ctx.settingsSaved();
            if (country && !Prices.country(s).equals(countryBefore)) ctx.storeCountryChanged();
            update();
        }

        void revert() {
            for (Field f : list) restore(f);
            msg.setText("Changes undone.");
            update();
        }

        void footer() {
            if (list.isEmpty() || card == null) return;
            apply = Look.button("Apply", true, e -> apply());
            revert = Look.button("Revert", false, e -> revert());
            card.add(buttons(msg, revert, apply));
            update();
        }
    }

    private final List<CardState> states = new ArrayList<>();
    private CardState cur;

    private void reg(Field f) {
        fields.add(f);
        f.saved = read(f);
        if (cur == null) return;
        final CardState st = cur;
        st.list.add(f);
        javax.swing.event.DocumentListener dl = new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { st.update(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { st.update(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { st.update(); }
        };
        if (f.comp instanceof JTextField) ((JTextField) f.comp).getDocument().addDocumentListener(dl);
        else if (f.comp instanceof JCheckBox) ((JCheckBox) f.comp).addItemListener(e -> st.update());
        else if (f.comp instanceof JComboBox) ((JComboBox<?>) f.comp).addActionListener(e -> st.update());
        else if (f.comp instanceof JSpinner) ((JSpinner) f.comp).addChangeListener(e -> st.update());
    }

    /** What a control shows now, as the text that is saved. */
    private static String read(Field f) {
        if (f.comp instanceof JTextField) return ((JTextField) f.comp).getText().trim();
        if (f.comp instanceof JCheckBox) return ((JCheckBox) f.comp).isSelected() ? "1" : "0";
        if (f.comp instanceof JComboBox) return comboValue((JComboBox<?>) f.comp);
        if (f.comp instanceof JSpinner) return String.valueOf(((JSpinner) f.comp).getValue());
        return "";
    }

    /** Puts a control back to the value it was last applied with. */
    private static void restore(Field f) {
        if (f.comp instanceof JTextField) ((JTextField) f.comp).setText(f.saved);
        else if (f.comp instanceof JCheckBox) ((JCheckBox) f.comp).setSelected("1".equals(f.saved));
        else if (f.comp instanceof JSpinner) { try { ((JSpinner) f.comp).setValue(Integer.parseInt(f.saved)); } catch (NumberFormatException e) { /* keep */ } }
        else if (f.comp instanceof JComboBox) {
            JComboBox<?> c = (JComboBox<?>) f.comp;
            for (int i = 0; i < c.getItemCount(); i++) {
                Object o = c.getItemAt(i);
                if ((o instanceof Country ? ((Country) o).code : String.valueOf(o)).equals(f.saved)) { c.setSelectedIndex(i); break; }
            }
        }
    }

    /** True when some card has changes that were not applied yet. */
    boolean hasUnsaved() { for (CardState st : states) if (st.dirty()) return true; return false; }
    void applyAll() { for (CardState st : states) if (st.dirty()) st.apply(); }
    void discardAll() { for (CardState st : states) if (st.dirty()) st.revert(); }

    SettingsPanel(Ctx ctx) {
        super(new BorderLayout());
        this.ctx = ctx;
        setBackground(Look.c(Look.bg));
        rebuild();
    }

    /**
     * Builds the whole Settings page again: every card is made by one of the methods below and put into its section (accounts, updating, discord,
     * notify, look, access, data, app), then the home grid and the section pages are laid out. The order of the calls matters: a card's fields
     * register with the card that was made last, and cards show in the order they are added to a section.
     */
    void rebuild() {
        removeAll();
        fields.clear();
        states.clear();
        cur = null;
        final Store s = ctx.store();
        colours = Look.statusColours(s);

        sections.clear();

        // accounts, updating and the program itself
        steamCard(s);
        retroAchievementsCard(s);
        emulatorCard(s);
        updatingCard(s);
        storePricesCard();
        aboutCard();
        shortcutsCard();
        // Discord and notifications
        discordCards(s);
        notificationCards(s);
        discordLookCard(s);
        discordPostsCard(s);
        // looks, themes and accessibility
        themeAndColoursCard();
        cardsAndStartupCards(s);
        themesCard(s);
        accessibilityCard(s);
        statusColoursCard(s);

        sec("data").add(backupCard());

        for (CardState st : states) st.footer();
        views = new CardLayout();
        stage = new JPanel(views);
        stage.setOpaque(false);
        stage.add(homeView(), "home");
        for (final Map.Entry<String, JPanel> e : sections.entrySet()) stage.add(sectionView(e.getKey(), e.getValue()), e.getKey());
        add(stage, BorderLayout.CENTER);
        if (resume != null) { openNow = resume; resume = null; }
        go(sections.containsKey(openNow) ? openNow : "home");
        restoreScroll();

        revalidate();
        repaint();
    }

    /** Steam: the web API key, the Steam ID and a button that tests them by reading the profile. */
    private void steamCard(final Store s) {
        // ---- Steam
        JPanel steam = card("Steam", "Web API key (free at steamcommunity.com/dev/apikey) and your Steam ID or profile name. Game details must be Public.");
        steam.add(row("Web API key", text("key", "", true)));
        steam.add(row("Steam ID or profile name", text("steam", "", false)));
        steam.add(row("Demos, playtests, betas", check("skip_trials", "1", "Leave out games named demo, playtest or beta (they have no achievements and often give errors)")));
        steam.add(row("Achievement sets", check("sets_on", "1", "Read each game's achievement sets (base game, DLC, retired) from its Steam achievements page")));
        final JLabel steamMsg = Look.label(profileLine(), 12, Look.muted, false);
        JPanel steamBtns = buttons(steamMsg, Look.button("Test and read my profile", false, e -> {
            saveText();
            steamMsg.setText("Checking...");
            new SwingWorker<String, Void>() {
                @Override protected String doInBackground() { String err = Updater.refreshProfile(s); return err.isEmpty() ? profileLine() : err; }
                @Override protected void done() { try { steamMsg.setText(get()); } catch (Exception ex) { steamMsg.setText(ex.toString()); } ctx.changed(); }
            }.execute();
        }));
        steam.add(steamBtns);
        sec("accounts").add(steam);
    }

    /** RetroAchievements: user name, key and a connection test. */
    private void retroAchievementsCard(final Store s) {
        // ---- RetroAchievements
        JPanel ra = card("RetroAchievements", "Username and Web API key (retroachievements.org > Settings > Applications).");
        ra.add(row("Username", text("ra_user", "", false)));
        ra.add(row("Web API key", text("ra_key", "", true)));
        final JLabel raMsg = Look.label(" ", 12, Look.muted, false);
        ra.add(buttons(raMsg, Look.button("Test", false, e -> {
            saveText();
            raMsg.setText("Checking...");
            new SwingWorker<String, Void>() {
                @Override protected String doInBackground() {
                    try { int n = new RaClient(new DesktopHttp(), s.pref("ra_user", ""), s.pref("ra_key", "")).ping(); return "Connected. " + n + " games in your history."; }
                    catch (ApiException ex) { return ex.getMessage(); }
                    catch (Exception ex) { return String.valueOf(ex); }
                }
                @Override protected void done() { try { raMsg.setText(get()); } catch (Exception ex) { raMsg.setText(ex.toString()); } }
            }.execute();
        })));
        sec("accounts").add(ra);
    }

    /** One row per console to choose the emulator that Play in emulator starts. */
    private void emulatorCard(final Store s) {
        JPanel em = card("RetroAchievements emulators", "Pick the emulator to use for each console. It must have RetroAchievements support (RetroArch, RALibretro, DuckStation, PCSX2 and others). Each game's ROM is asked for the first time you press Play in emulator.");
        JPanel emRows = new JPanel();
        emRows.setOpaque(false);
        emRows.setLayout(new BoxLayout(emRows, BoxLayout.Y_AXIS));
        final java.util.Set<String> haveConsoles = new java.util.HashSet<>();            // the consoles you have RetroAchievements games for
        for (app.achievementtracker.core.Models.RetroGame rg : s.retroGames()) if (rg.console != null && !rg.console.trim().isEmpty()) haveConsoles.add(rg.console.trim().toLowerCase(java.util.Locale.ROOT));
        final java.util.Map<String, JPanel> emLines = new java.util.LinkedHashMap<>();
        for (final String con : app.achievementtracker.core.Emulators.CONSOLES) {
            final JLabel where = Look.label(shortPath(app.achievementtracker.core.Emulators.exeFor(s, con)), 12, Look.muted, false);
            JPanel line = new JPanel(new BorderLayout(10, 0));
            line.setOpaque(false);
            line.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
            JLabel name = Look.label(con, 13, Look.text, false);
            name.setPreferredSize(new Dimension(Math.round(210 * Look.scale), name.getPreferredSize().height));
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            right.setOpaque(false);
            right.add(Look.button("Choose...", false, e -> {
                JFileChooser fc = Chooser.make();
                fc.setDialogTitle("Emulator for " + con + " games");
                String cur = app.achievementtracker.core.Emulators.exeFor(s, con), last = app.achievementtracker.core.Emulators.last(s);
                String near = !cur.isEmpty() ? cur : last;
                if (!near.isEmpty() && new java.io.File(near).getParentFile() != null) fc.setCurrentDirectory(new java.io.File(near).getParentFile());
                if (fc.showOpenDialog(ctx.frame()) != JFileChooser.APPROVE_OPTION) return;
                app.achievementtracker.core.Emulators.setExeFor(s, con, fc.getSelectedFile().getAbsolutePath());
                where.setText(shortPath(fc.getSelectedFile().getAbsolutePath()));
            }));
            right.add(Look.button("Clear", false, e -> { app.achievementtracker.core.Emulators.setExeFor(s, con, ""); where.setText(shortPath("")); }));
            line.add(name, BorderLayout.WEST);
            line.add(where, BorderLayout.CENTER);
            line.add(right, BorderLayout.EAST);
            emRows.add(line);
            emLines.put(con, line);
        }
        final Runnable emShow = () -> {
            boolean only = "1".equals(s.pref("emu_only_have", "0"));
            for (java.util.Map.Entry<String, JPanel> en : emLines.entrySet()) en.getValue().setVisible(!only || haveConsoles.contains(en.getKey().toLowerCase(java.util.Locale.ROOT)));
            emRows.revalidate();
            emRows.repaint();
        };
        final JCheckBox onlyHave = new JCheckBox("Only show consoles I have games for", "1".equals(s.pref("emu_only_have", "0")));
        onlyHave.setOpaque(false);
        onlyHave.setFocusPainted(false);
        onlyHave.setFont(Look.f(13, false));
        onlyHave.setForeground(Look.c(Look.muted));
        onlyHave.setToolTipText("Hides the consoles that have no game in your RetroAchievements library");
        onlyHave.addActionListener(e -> { s.setPref("emu_only_have", onlyHave.isSelected() ? "1" : "0"); emShow.run(); });
        JPanel onlyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        onlyRow.setOpaque(false);
        onlyRow.add(onlyHave);
        em.add(onlyRow);
        emShow.run();
        JPanel emHold = new JPanel(new BorderLayout());
        emHold.setOpaque(false);
        emHold.add(emRows, BorderLayout.NORTH);
        em.add(Look.scrollCapped(emHold, Math.round(380 * Look.scale)));
        sec("accounts").add(em);
    }

    /** How often the program updates by itself, when a game turns IDLE and what closing the window does. */
    private void updatingCard(final Store s) {
        JPanel upd = card("Updating", "Update now checks every game. It can also run by itself while the program is open.");
        JSpinner auto = new JSpinner(new SpinnerNumberModel(num(s.pref("auto_min", "0")), 0, 1440, 5));
        reg(new Field("auto_min", "0", auto));
        JPanel autoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        autoRow.setOpaque(false);
        autoRow.add(Stepper.of(auto));
        autoRow.add(Look.label("minutes", 13, Look.muted, false));
        upd.add(row("Update by itself every", wrap(autoRow, "0 means only when you press Update now")));
        JSpinner idle = new JSpinner(new SpinnerNumberModel(num(s.pref("idle_amount", "1")), 0, 999, 1));
        reg(new Field("idle_amount", "1", idle));
        JPanel ip = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        ip.setOpaque(false);
        ip.add(Stepper.of(idle));
        ip.add(combo("idle_unit", "months", "days", "weeks", "months"));
        upd.add(row("A played game becomes IDLE after", wrap(ip, "not played for this long (0 = never)")));
        upd.add(row("Closing the window", check("tray_on", "1", "Keep running in the system tray so updates continue (right-click the tray icon to quit)")));
        upd.add(row("", check("close_ask", "1", "Ask me each time I close the window")));
        sec("updating").add(upd);
    }

    /** Steam Store price checks for the To buy list. */
    private void storePricesCard() {
        JPanel sp = card("Store prices", "For the To buy list.");
        sp.add(row("To buy prices", check("price_on", "1", "Check Steam Store prices (every few hours)")));
        sp.add(row("Store country", wrap(countryBox(), "sets the currency of prices and store pages")));
        sec("accounts").add(sp);
    }

    /** The version, the update link, the guided tour, easter eggs and the (password locked) developer access. */
    private void aboutCard() {
        JPanel ab = card("About and updates", "The program can update itself from a link to the newest version. Your data is not touched.");
        ab.add(row("Version", Look.label(AppUpdater.current(), 13, Look.text, true)));
        JPanel openRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        openRow.setOpaque(false);
        openRow.add(Look.button("Open install folder", false, e -> openInstallFolder()));
        ab.add(row("Install folder", openRow));
        JComponent feedField = text("update_feed", AppUpdater.feed(ctx.store()), false);
        ((JTextField) feedField).setText(AppUpdater.feed(ctx.store()));       // a saved empty value must not hide the built-in link
        final JComponent feedRow = row("Update link", feedField);
        ab.add(row("", check("show_update_link", "0", "Show the update link (it rarely needs changing)")));
        final JCheckBox showFeed = (JCheckBox) fields.get(fields.size() - 1).comp;
        feedRow.setVisible(showFeed.isSelected());
        showFeed.addItemListener(e -> { feedRow.setVisible(showFeed.isSelected()); SettingsPanel.this.revalidate(); SettingsPanel.this.repaint(); });
        ab.add(feedRow);
        ab.add(row("", check("show_server", "0", "Show the friends server address on the Friends page once connected (leave off when sharing screenshots)")));
        ab.add(row("", check("whatsnew_on", "1", "Show what is new after the program has been updated")));
        ab.add(row("Guided tour", Look.button("Start the tour", false, e -> SwingUtilities.invokeLater(ctx::tour))));
        ab.add(row("", check("app_update_auto", "1", "Look for a new version by itself and ask me before installing")));
        ab.add(row("Easter eggs", check("eggs_off", "0", "Turn off the hidden games and secrets (typed codes and the secret boxes). Press Save to apply.")));
        if (DevAccess.idAllowed(ctx.store())) {
            final JPasswordField pw = (JPasswordField) Look.field("", 14, true);
            final JLabel dm = Look.label(DevAccess.allowed(ctx.store()) ? "Unlocked. Developer tools is in the More menu." : " ", 12, Look.muted, false);
            ab.add(row("Developer access", pw));
            ab.add(buttons(dm, Look.button("Unlock", false, e -> {
                boolean ok = DevAccess.unlock(ctx.store(), new String(pw.getPassword()));
                pw.setText("");
                dm.setText(ok ? "Unlocked. Developer tools is now in the More menu." : "That password is not right.");
            }), Look.button("Lock", false, e -> { DevAccess.lock(ctx.store()); dm.setText("Locked."); })));
        }
        sec("app").add(ab);
    }

    /** A read-only list of the keyboard shortcuts. */
    private void shortcutsCard() {
        JPanel kb = card("Keyboard shortcuts", "");
        kb.add(row("Jump and search", Look.wrapped("Ctrl+K quick jump to any game or page\nCtrl+F search this page", 13, Look.muted)));
        kb.add(row("Pages", Look.wrapped("Ctrl+, Settings", 13, Look.muted)));
        kb.add(row("Update", Look.wrapped("F5 or Ctrl+R update now", 13, Look.muted)));
        kb.add(row("More", Look.wrapped("Right-click a card or a card's title for more", 13, Look.muted)));
        sec("app").add(kb);
    }

    /** The Discord cards: webhook, Rich Presence and role mentions. They are built together because the test post button sits on the webhook card but is wired up after the others. */
    private void discordCards(final Store s) {
        JPanel dc = card("Discord", "Post to a channel through a webhook (Channel settings > Integrations > Webhooks).");
        dc.add(row("Webhook link", text("dc_url", "", true)));
        dc.add(row("Price webhook (optional)", text("dc_url_sale", "", true)));
        dc.add(row("", Look.wrapped("Games on sale and lowest-price posts go to this webhook, so you can send them to their own channel. Leave it empty to use the webhook above.", 11, Look.muted)));
        dc.add(row("Sender name", text("dc_name", "Achievement Tracker", false)));
        dc.add(row("Post when", toggles("dc")));
        JPanel rp = card("Discord Rich Presence", "It is on by default and needs no setup. Shows your level and progress under your name in the Discord app on this computer, while this program is open. It needs the Discord desktop app running; nothing is sent to a server.");
        rp.add(row("Show it", check("rpc_on", "1", "Show what I am doing in Discord")));
        rp.add(row("What to show", check("rpc_level", "1", "My level and title")));
        rp.add(row("", check("rpc_totals", "1", "Achievements and games finished")));
        rp.add(row("", check("rpc_game", "1", "The game I am playing (from the Other games page)")));
        final String ownDef = ctx.store().pref("rpc_client", "").trim().isEmpty() ? "0" : "1";
        rp.add(row("Your own application", check("rpc_own", ownDef, "Use my own Discord application (for people who make their own bot)")));
        final JCheckBox ownBox = (JCheckBox) fields.get(fields.size() - 1).comp;
        final JComponent ownHelp = row("", Look.wrapped("Make a free application at discord.com/developers/applications. The name you give it is what people see after \"Playing\". Copy its Application ID from General Information. For a picture, open Rich Presence > Art Assets, upload a square picture and use the key it is given here.", 11, Look.muted));
        final JComponent ownId = row("Application ID", text("rpc_client", "", false));
        final JComponent ownImg = row("Picture key", text("rpc_img", Presence.DEFAULT_IMAGE, false));
        rp.add(ownHelp); rp.add(ownId); rp.add(ownImg);
        final Runnable showOwn = () -> {
            boolean on = ownBox.isSelected();
            ownHelp.setVisible(on); ownId.setVisible(on); ownImg.setVisible(on);
            rp.revalidate(); rp.repaint();
        };
        showOwn.run();
        ownBox.addItemListener(e -> showOwn.run());
        final JLabel rpMsg = Look.label(Presence.get().status(), 12, Look.muted, false);
        rp.add(buttons(rpMsg, Look.button("Check", false, e -> rpMsg.setText(Presence.get().status()))));
        sec("discord").add(rp);
        JPanel rm = card("Role mentions (optional)", "Only needed to ping a role by its name.");
        rm.add(row("Bot token", text("dc_bot", "", true)));
        rm.add(row("Server id", text("dc_guild", "", false)));
        rm.add(row("", Look.wrapped("Webhooks cannot look names up, so make a free bot at discord.com/developers/applications (Bot > Reset Token), invite it to your server (OAuth2 > URL Generator > scope bot, no permissions needed) and paste its token. The Server id is your server's number (Discord Settings > Advanced > Developer Mode, then right-click the server icon > Copy Server ID). To ping @everyone or @here, type it in a post's role box and give the webhook's role the Mention Everyone permission.", 11, Look.muted)));
        final JLabel rmMsg = Look.label(" ", 12, Look.muted, false);
        final JLabel dcMsg = Look.label(" ", 12, Look.muted, false);
        dc.add(buttons(dcMsg, Look.button("Send a test post", false, e -> {
            saveText();
            final String h = s.pref("dc_url", "").trim(), nm = s.pref("dc_name", "Achievement Tracker").trim();
            dcMsg.setText("Sending...");
            new SwingWorker<String, Void>() {
                @Override protected String doInBackground() {
                    try { Discord.send(new DesktopHttp(), h, s, Alerts.test()); return "Sent. Check your Discord channel."; }
                    catch (ApiException ex) { return ex.getMessage(); }
                }
                @Override protected void done() { try { dcMsg.setText(get()); } catch (Exception ex) { dcMsg.setText(ex.toString()); } }
            }.execute();
        })));
        sec("discord").add(dc);
        rm.add(buttons(rmMsg, Look.button("Check bot", false, e -> {
            saveText();
            rmMsg.setText("Checking...");
            new SwingWorker<String, Void>() {
                @Override protected String doInBackground() {
                    try { int n = Discord.refreshRoles(new DesktopHttp(), s); return "Bot works: found " + n + " roles in your server."; }
                    catch (ApiException ex) { return ex.getMessage(); }
                }
                @Override protected void done() { try { rmMsg.setText(get()); } catch (Exception ex) { rmMsg.setText(ex.toString()); } }
            }.execute();
        })));
        sec("discord").add(rm);
    }

    /** Desktop notifications, friends and chat notifications, and sound and confetti. */
    private void notificationCards(final Store s) {
        JPanel nt = card("Desktop notifications", "Pop-ups from the system tray after an update.");
        nt.add(row("Notifications", check("n_on", "0", "Show desktop notifications")));
        if (Toast.supported()) nt.add(row("", check("toast_on", "1", "Use Windows notifications (the program is then listed in Windows Settings > System > Notifications as Achievement Tracker)")));
        else if (Toast.linux()) nt.add(row("", check("toast_on", "1", "Use the desktop's notifications (notify-send, from libnotify) instead of a tray pop-up")));
        nt.add(row("Notify about", toggles("n")));
        sec("notify").add(nt);
        JPanel sn = card("Friends and chat", "Only when Show desktop notifications (above) is on, and only when you are not already looking at that page.");
        sn.add(row("Messages", check("ns_dm", "1", "Direct messages")));
        sn.add(row("", check("ns_party", "0", "Party chat messages")));
        sn.add(row("", check("ns_invite", "1", "Party invites")));
        sn.add(row("Friends", check("ns_request", "1", "Friend requests")));
        sn.add(row("", check("ns_online", "1", "A friend comes online (only while the program is in the background)")));
        sec("notify").add(sn);
        JPanel so = card("Sound and confetti", "Played after an update brings something new. Switch it off to mute.");
        so.add(row("Sound", check("sound_on", "1", "Play a short sound for new achievements, finished games and level ups")));
        so.add(row("Volume", volume()));
        so.add(row("Confetti", check("confetti_on", "1", "Show confetti on a level up or a finished game")));
        sec("notify").add(so);
    }

    /** How Discord posts look: short or full, which fields, picture and banner. */
    private void discordLookCard(final Store s) {
        JPanel dl = card("Discord look", "Leave a colour or picture empty to use the built-in one.");
        dl.add(row("Style", check("dl_compact", "0", "Short posts (title and one line, no fields or picture)")));
        JPanel fl = new JPanel(new GridLayout(4, 1, 0, 2));
        fl.setOpaque(false);
        fl.add(check("dl_hours", "1", "Hours played"));
        fl.add(check("dl_hardcore", "1", "Hardcore count"));
        fl.add(check("dl_games", "1", "Completed games"));
        fl.add(check("dl_details", "1", "Console and achievement totals"));
        dl.add(row("Show these fields", fl));
        dl.add(row("Picture", combo("dl_image", "default", "default", "none")));
        dl.add(row("Game banner", check("dl_banner", "1", "Show the game's banner on 100% completed posts (works with short posts too)")));
        dl.add(row("Sender picture (https link)", text("dl_avatar", "", false)));
        sec("discord").add(dl);
    }

    /** The title, colour and role of each kind of Discord post, plus the weekly day and what counts as rare. */
    private void discordPostsCard(final Store s) {
        JPanel pp = card("Discord posts, one by one", "Each kind of post can have its own title, colour and role to mention (a role's name, or everyone or here; separate several with commas). Empty keeps the built-in one. Titles can use {game} {done} {total} {pct} {name} {console}.");
        final JLabel ppMsg = Look.label(" ", 12, Look.muted, false);
        pp.add(row("Weekly summary on", combo(3, "dc_weekly_day", "Sunday", Alerts.weekdays())));
        JPanel extra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        extra.setOpaque(false);
        JComponent rare = text("dl_rare_pct", "5", false);
        rare.setPreferredSize(new Dimension(Math.round(60 * Look.scale), Math.round(32 * Look.scale)));
        extra.add(rare);
        extra.add(Look.label("% of players or fewer", 13, Look.muted, false));
        pp.add(row("Rare means", extra));
        for (final String[] k : Alerts.KINDS) pp.add(postRow(k[0], k[1], ppMsg));
        pp.add(buttons(ppMsg));
        ((Holder) pp).wide = true;
        sec("discord").add(pp);
    }

    /** Theme and colours (the card itself is built by Dialogs.appearanceCard). */
    private void themeAndColoursCard() {
        JPanel ap = card("Theme and colours", "Theme, accent colour, your own background and card colours, text size and the border on finished games. Press Apply to use the changes.");
        ap.add(Dialogs.appearanceCard(ctx));
        sec("look").add(ap);
    }

    /** Compact mode, tab animation pause, the start-up animation picker and the profile look card. */
    private void cardsAndStartupCards(final Store s) {
        JPanel lk = card("Cards and animations", "Compact mode fits more, smaller cards on screen. Press Apply to use it.");
        lk.add(row("Compact mode", check("compact", "0", "Smaller, tighter cards")));
        lk.add(row("Percentage", check("card_pct", "1", "Show the percentage next to the achievement count on cards")));
        final JLabel delayLbl = Look.label(tabDelayText(), 13, Look.muted, false);
        JPanel dp = new JPanel(new BorderLayout(12, 0));      // the number stays beside the slider, however narrow the card is
        dp.setOpaque(false);
        delayLbl.setPreferredSize(new Dimension(Math.round(86 * Look.scale), delayLbl.getPreferredSize().height));
        int cur = 250;
        try { cur = Integer.parseInt(s.pref("tab_delay", "250").trim()); } catch (NumberFormatException e) { /* the default */ }
        dp.add(new Look.Slider(0, 1000, cur, v -> { ctx.store().setPref("tab_delay", String.valueOf(v)); delayLbl.setText(tabDelayText()); }), BorderLayout.CENTER);
        dp.add(delayLbl, BorderLayout.EAST);
        lk.add(row("Pause between tab animations", dp));
        final String[][] su = {{"", "The theme's own"}, {"none", "None"}, {"boot", "Boot log"}, {"summit", "Summit"}, {"cards", "Card table"}, {"title", "Title screen"}, {"glitch", "Glitch (Cyberpunk)"}};
        final int[] suIx = {0};
        String curSu = s.pref("startup_pick", "");
        for (int i = 0; i < su.length; i++) if (su[i][0].equals(curSu)) suIx[0] = i;
        String[] suNames = new String[su.length];
        for (int i = 0; i < su.length; i++) suNames[i] = su[i][1];
        JComponent suChips = Dialogs.chips(suNames, suIx, i -> ctx.store().setPref("startup_pick", su[i][0]), true);
        JPanel su2 = card("Start-up animation", "Plays when the program opens. Themes without one can borrow any of these. Turned off by the \"Turn off all animations\" switch under Accessibility.");
        suChips.setAlignmentX(LEFT_ALIGNMENT);
        su2.add(suChips);
        su2.add(Box.createVerticalStrut(6));
        JPanel pvBox = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        pvBox.setOpaque(false);
        pvBox.setAlignmentX(LEFT_ALIGNMENT);
        pvBox.add(Look.button("Preview", true, e -> {
            String k = su[suIx[0]][0];
            if (k.isEmpty()) k = Look.skin == null ? "" : Look.skin.startup;
            if (k.isEmpty() || k.equals("none")) return;
            ctx.store().setPref("startup_pick", su[suIx[0]][0]);
            if (k.equals("boot")) BootScreen.preview(ctx.frame(), ctx.store()); else Overture.preview(ctx.frame(), k, ctx.store());
        }));
        su2.add(pvBox);
        JPanel mp = card("Menu pages", "Switch pages off to take them out of the menu (and the round menu). Settings always stays. A page you switch off is still there: Ctrl+K finds it, and switching it back on puts it back.");
        for (final String[] pg : DesktopApp.NAV) {
            if (pg[0].equals("settings")) continue;
            final JCheckBox on = new JCheckBox(pg[1], !"0".equals(s.pref("nav_show_" + pg[0], "1")));
            Glyphs.switchStyle(on);
            on.setOpaque(false);
            on.addActionListener(e -> { ctx.store().setPref("nav_show_" + pg[0], on.isSelected() ? "1" : "0"); resume = "look"; ctx.restyle(); });
            mp.add(row(pg[1], on));
        }
        sec("look").add(lk);
        sec("look").add(mp);
        sec("look").add(su2);
        sec("look").add(profileLookCard());
    }

    /** The theme gallery with import, export and share buttons. It goes first in the Look page because it changes everything below it, followed by the settings the active theme brings along. */
    private void themesCard(final Store s) {
        JPanel th = card("Themes", "A theme changes colours, shapes, borders, fonts, animations, sounds and pictures. Put .attheme or .json files in the themes folder (or use Import), then click one and press Apply. Making your own: Save a template, then see docs/theme-reference.md in the project.");
        final java.util.List<Skin> skins = Skins.all();
        final String[] ids = new String[skins.size() + 1];
        ids[0] = "";
        for (int i = 0; i < skins.size(); i++) ids[i + 1] = skins.get(i).id;
        final java.util.List<ThemeGallery.Item> cards = new java.util.ArrayList<>();
        String accentNow = s.pref("accent", ThemeMath.DEF_ACCENT);
        ThemeGallery.Item own = ThemeGallery.Item.builtIn(s.pref("theme", "dark"), new String[]{s.pref("c_bg", ""), s.pref("c_card", ""), ""}, accentNow);
        cards.add(new ThemeGallery.Item("Built-in look", "Your colours and accent", own.bg, own.side, own.card, own.text, own.muted, own.line, own.track, own.accent, 1f, false));
        for (Skin k : skins) cards.add(ThemeGallery.Item.of(k, accentNow));
        int startAt = 0;
        for (int i = 0; i < ids.length; i++) if (ids[i].equals(s.pref("skin", ""))) startAt = i;
        final JLabel skinInfo = Look.label(" ", 12, Look.muted, false);
        skinInfo.setPreferredSize(new Dimension(10, Math.round(20 * Look.scale / (20 / 13f))));
        final JLabel skinMsg = Look.label(" ", 12, Look.muted, false);
        final int[] chosen = {startAt};
        final Runnable[] showInfoRef = new Runnable[1];
        final ThemeGallery gallery = new ThemeGallery(cards, startAt, i -> { chosen[0] = i; showInfoRef[0].run(); });
        th.add(gallery);
        th.add(Box.createVerticalStrut(6));
        th.add(skinInfo);
        Runnable showInfo = () -> {
            int ix = chosen[0];
            if (ix <= 0) { skinInfo.setText("The program's own look, with your colours and accent from Theme and colours."); return; }
            Skin k = skins.get(ix - 1);
            String t = k.summary();
            if (!k.problems.isEmpty()) t += (t.isEmpty() ? "" : "   ") + "Notes: " + k.problems.get(0) + (k.problems.size() > 1 ? " (+" + (k.problems.size() - 1) + " more)" : "");
            skinInfo.setText(t.length() > 220 ? t.substring(0, 217) + "..." : t);
        };
        showInfoRef[0] = showInfo;
        showInfo.run();
        java.util.function.Supplier<Skin> picked = () -> chosen[0] <= 0 ? null : skins.get(chosen[0] - 1);
        th.add(row("Add a theme", toolbar(
            Look.button("Import file", false, e -> {
                JFileChooser fc = Chooser.make();
                fc.setDialogTitle("Choose a theme (.attheme or .json)");
                if (fc.showOpenDialog(ctx.frame()) != JFileChooser.APPROVE_OPTION) return;
                try { Skin k = Skins.importFile(fc.getSelectedFile().toPath()); s.setPref("skin", k.id); SettingsPanel.resume = "look"; ctx.restyle(); } catch (Exception ex) { skinMsg.setText(ex.getMessage()); }
            }),
            Look.button("Import code", false, e -> {
                String code = Sheet.ask(this, "Import a theme code", "Paste a theme code (it starts with " + Skins.CODE + ").", "", "Import");
                if (code == null || code.trim().isEmpty()) return;
                try { Skin k = Skins.importCode(code); s.setPref("skin", k.id); SettingsPanel.resume = "look"; ctx.restyle(); } catch (Exception ex) { skinMsg.setText(ex.getMessage()); }
            }),
            Look.button("Open themes folder", false, e -> {
                try { java.nio.file.Files.createDirectories(Skins.dir); java.awt.Desktop.getDesktop().open(Skins.dir.toFile()); } catch (Exception ex) { skinMsg.setText("Cannot open it: " + ex.getMessage()); }
            }))));
        th.add(row("Make and share", toolbar(
            Look.button("Save a template", false, e -> {
                JFileChooser fc = Chooser.make();
                fc.setDialogTitle("Save a theme template");
                fc.setSelectedFile(new java.io.File("my-theme.json"));
                if (fc.showSaveDialog(ctx.frame()) != JFileChooser.APPROVE_OPTION) return;
                try { java.nio.file.Files.write(fc.getSelectedFile().toPath(), Skins.template().getBytes(java.nio.charset.StandardCharsets.UTF_8)); skinMsg.setText("Saved. Edit it, then Import it (or put it in the themes folder)."); } catch (Exception ex) { skinMsg.setText("Could not save: " + ex.getMessage()); }
            }),
            Look.button("Export", false, e -> {
                Skin k = picked.get();
                if (k == null) { skinMsg.setText("Choose a theme to export."); return; }
                JFileChooser fc = Chooser.make();
                fc.setDialogTitle("Export theme");
                fc.setSelectedFile(new java.io.File(k.id + ".attheme"));
                if (fc.showSaveDialog(ctx.frame()) != JFileChooser.APPROVE_OPTION) return;
                try { Skins.export(k, fc.getSelectedFile().toPath()); skinMsg.setText("Exported."); } catch (Exception ex) { skinMsg.setText("Could not export: " + ex.getMessage()); }
            }),
            Look.button("Copy share code", false, e -> {
                Skin k = picked.get();
                if (k == null) { skinMsg.setText("Choose a theme first."); return; }
                String code = Skins.shareCode(k);
                if (code == null) { skinMsg.setText("This theme has pictures, a font or sounds, so share it with Export instead."); return; }
                try { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(code), null); skinMsg.setText("Code copied."); } catch (Exception ex) { skinMsg.setText("No clipboard here."); }
            }))));
        th.add(buttons(skinMsg,
            Look.button("Apply", true, e -> {
                s.setPref("skin", ids[Math.max(0, chosen[0])]);
                SettingsPanel.resume = "look";
                ctx.restyle();
            })));
        sec("look").add(th, 0);      // first: it changes everything below
        if (Look.skin != null) { int at = 1; for (Skin.SettingsCard sc : Look.skin.settings) sec("look").add(themeCard(sc), at++); }      // the active theme's own settings come right after
    }

    /** Colour-blind mode, reading font, motion and mouse pointers. Only Apply saves these, because they restyle the whole window. */
    private void accessibilityCard(final Store s) {
        JPanel ax = card("Accessibility", "A colour-blind palette, a reading font and a calm mode. Press Apply to use the changes.");
        final String[] cbIds = {"off", "red-green", "blue-yellow"};
        final JComboBox<String> cbBox = new JComboBox<>(new String[]{"Off", "Red-green (protanopia, deuteranopia)", "Blue-yellow (tritanopia)"});
        Look.style(cbBox);
        for (int i = 0; i < cbIds.length; i++) if (cbIds[i].equals(s.pref("a11y_cb", "off"))) cbBox.setSelectedIndex(i);
        ax.add(row("Colour-blind mode", Dialogs.chipsFor(cbBox)));
        ax.add(row("", Look.wrapped("Swaps red and green for colours that stay apart (blue and orange, or teal and vermilion) on price tags, hearts, ratings and the status dots.", 12, Look.muted)));
        final JCheckBox dys = new JCheckBox("", "1".equals(s.pref("a11y_dys", "0")));
        Glyphs.switchStyle(dys);
        dys.setOpaque(false);
        dys.setVerticalAlignment(SwingConstants.TOP);
        String dysName = Look.dyslexiaFont;
        JPanel dysRow = new JPanel(new BorderLayout(4, 0));
        dysRow.setOpaque(false);
        dysRow.add(dys, BorderLayout.WEST);
        dysRow.add(Look.wrapped(dysName.isEmpty()
            ? "Dyslexia-friendly font (none is installed on this computer; install OpenDyslexic, Lexend or Atkinson Hyperlegible and it is picked up)"
            : "Dyslexia-friendly font with a little extra letter spacing (using " + dysName + ")", 13, Look.text), BorderLayout.CENTER);
        ax.add(row("Reading font", dysRow));
        final JCheckBox still = new JCheckBox("", "1".equals(s.pref("a11y_still", "0")));
        Glyphs.switchStyle(still);
        still.setOpaque(false);
        still.setVerticalAlignment(SwingConstants.TOP);
        JPanel stillRow = new JPanel(new BorderLayout(4, 0));
        stillRow.setOpaque(false);
        stillRow.add(still, BorderLayout.WEST);
        stillRow.add(Look.wrapped("Turn off all animations: tab fades, the opening intro, smooth scrolling, confetti and level-up effects", 13, Look.text), BorderLayout.CENTER);
        ax.add(row("Motion", stillRow));
        final JCheckBox ptr = new JCheckBox("", Look.cursorsOn);
        Glyphs.switchStyle(ptr);
        ptr.setOpaque(false);
        ptr.setVerticalAlignment(SwingConstants.TOP);
        ptr.addActionListener(e -> { Look.cursorsOn = ptr.isSelected(); s.setPref("cursors_on", ptr.isSelected() ? "1" : "0"); });     // takes effect at once
        JPanel ptrRow = new JPanel(new BorderLayout(4, 0));
        ptrRow.setOpaque(false);
        ptrRow.add(ptr, BorderLayout.WEST);
        ptrRow.add(Look.wrapped("Use the theme's own mouse pointers (turn off to keep your system pointers)", 13, Look.text), BorderLayout.CENTER);
        ax.add(row("Pointers", ptrRow));
        final JLabel axMsg = Look.label(" ", 12, Look.muted, false);
        ax.add(buttons(axMsg, Look.button("Apply", true, e -> {
            s.setPref("a11y_cb", cbIds[Math.max(0, cbBox.getSelectedIndex())]);
            s.setPref("a11y_dys", dys.isSelected() ? "1" : "0");
            s.setPref("a11y_still", still.isSelected() ? "1" : "0");
            SettingsPanel.resume = "access";
            ctx.restyle();
        })));
        sec("access").add(ax);
    }

    /** The colours of the small status dots on the Steam cards. */
    private void statusColoursCard(final Store s) {
        JPanel sc = card("Backlog status colours", "The small dot on each Steam card. Click a colour to change it.");
        JPanel chips = new JPanel(new GridLayout(0, 2, 12, 10));
        chips.setOpaque(false);
        for (final String w : Look.STATUS_WORDS) chips.add(chip(w, chips));
        sc.add(row("Colours", chips));
        final JLabel scMsg = Look.label(" ", 12, Look.muted, false);
        sc.add(buttons(scMsg,
            Look.button("Reset to the defaults", false, e -> { s.setPref("status_colours", ""); colours = Look.statusColours(s); chips.removeAll(); for (String w : Look.STATUS_WORDS) chips.add(chip(w, chips)); chips.revalidate(); chips.repaint(); ctx.changed(); })));
        sec("look").add(sc);
    }

    /** Puts the page back to where it was scrolled before a rebuild (tried a few times, because the page is still laying itself out). */
    private void restoreScroll() {
        if (resumeScroll >= 0 && scrolls.containsKey(openNow)) {
            final JScrollPane pane = scrolls.get(openNow);
            final int at = resumeScroll;
            resumeScroll = -1;
            SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> pane.getVerticalScrollBar().setValue(at)));
            for (int ms : new int[]{60, 200, 450}) { javax.swing.Timer tm = new javax.swing.Timer(ms, ev -> { if (Math.abs(pane.getVerticalScrollBar().getValue() - at) > 2 && pane.getVerticalScrollBar().getMaximum() >= at) pane.getVerticalScrollBar().setValue(at); }); tm.setRepeats(false); tm.start(); }
        }
    }

    // ---- the home grid and the section pages ------------------------------------------------------

    private final Map<String, JPanel> sections = new LinkedHashMap<>();
    private CardLayout views;
    private JPanel stage;
    /** Set before the window is rebuilt (new colours) so Settings comes back to the same section. */
    static String resume = null;
    private static int resumeScroll = -1;
    private final Map<String, JScrollPane> scrolls = new java.util.HashMap<>();

    /** Called before the window is rebuilt: Settings then comes back to the same section, scrolled to the same place. */
    void remember() {
        if (sections.containsKey(openNow)) {
            resume = openNow;
            JScrollPane sc = scrolls.get(openNow);
            resumeScroll = sc == null ? -1 : sc.getVerticalScrollBar().getValue();
        }
    }
    private String openNow = "home";

    void open(String section) { if (sections.containsKey(section)) go(section); }

    private void go(String id) { openNow = id; views.show(stage, id); }

    /** Back to the page of cards (used by the guided tour). */
    void showHome() { go("home"); }

    /** id, title, what is in it, group. The home page shows the tiles under their group's heading. */
    private static final String[][] TILES = {
        {"accounts", "Accounts", "Your Steam and RetroAchievements keys, emulators, and the store country for prices.", "Connect"},
        {"discord", "Discord", "Rich Presence, the webhook, role mentions, how posts look, and each kind of post.", "Connect"},
        {"look", "Appearance", "Themes, your own colours, text size, card size, animations, the profile look and status colours.", "Customise"},
        {"access", "Accessibility", "Colour-blind mode, a reading font, no animations and the system mouse pointers.", "Customise"},
        {"notify", "Sound and notifications", "Sounds, confetti, desktop pop-ups and friend alerts.", "Customise"},
        {"updating", "Updating", "Automatic updates, idle games and running in the tray.", "Look after it"},
        {"data", "Backup and restore", "Save a copy of your data, or go back to an earlier one.", "Look after it"},
        {"app", "About and help", "Your version, updating the program itself, and keyboard shortcuts.", "Look after it"}};

    private String tabDelayText() {
        String v = ctx.store().pref("tab_delay", "250").trim();
        return "0".equals(v) ? "no pause" : v + " ms";
    }

    private JPanel sec(String id) {
        JPanel p = sections.get(id);
        if (p == null) {
            p = new JPanel(new Masonry());
            p.setBackground(Look.c(Look.bg));
            p.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));
            sections.put(id, p);
        }
        return p;
    }

    private JComponent homeView() {
        JPanel all = new JPanel();
        all.setLayout(new BoxLayout(all, BoxLayout.Y_AXIS));
        all.setOpaque(false);
        String group = null;
        JPanel grid = null;
        for (final String[] t : TILES) {
            if (!t[3].equals(group)) {
                group = t[3];
                JLabel h = Look.label(group.toUpperCase(java.util.Locale.ROOT), 12, Look.muted, true);
                h.setAlignmentX(LEFT_ALIGNMENT);
                h.setBorder(BorderFactory.createEmptyBorder(all.getComponentCount() == 0 ? 0 : 14, 4, 6, 0));
                all.add(h);
                grid = new JPanel(new GridLayout(0, 3, 10, 10));
                grid.setOpaque(false);
                JPanel hold = new JPanel(new BorderLayout());       // keeps every tile its own size, however many are in the row
                hold.setOpaque(false);
                hold.setAlignmentX(LEFT_ALIGNMENT);
                hold.add(grid, BorderLayout.NORTH);
                all.add(hold);
            }
            grid.add(tile(t[0], t[1], t[2]));
        }
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(4, 4, 20, 14));
        wrap.add(all, BorderLayout.NORTH);
        return Look.scroll(ProfilePanel.wrapTop(wrap));
    }

    private JComponent tile(final String id, String title, String blurb) {
        final Look.Card c = new Look.Card(new BorderLayout(0, 6), 14);
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        JLabel head = Look.label(title, 15, Look.text, true);
        String g = id.equals("accounts") ? "key" : id.equals("look") ? "palette" : id.equals("access") ? "user" : id.equals("notify") ? "bell" : id.equals("updating") ? "refresh" : id.equals("discord") ? "chat" : id.equals("data") ? "save" : "info";
        head.setIcon(Glyphs.icon(g, Math.round(24 * Look.scale / (20 / 13f)), Look.c(Look.acc)));
        head.setIconTextGap(10);
        c.add(head, BorderLayout.NORTH);
        c.add(Look.wrapped(blurb, 12, Look.muted), BorderLayout.CENTER);
        c.add(Look.label("Open  >", 12, Look.acc, true), BorderLayout.SOUTH);
        c.setPreferredSize(new Dimension(Math.round(240 * Look.scale), Math.round(118 * Look.scale)));
        c.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { go(id); }
        });
        return c;
    }

    /** Opens the folder the program runs from (where the jar and the voices folder live) in the file manager. */
    private void openInstallFolder() {
        try {
            java.io.File loc = new java.io.File(SettingsPanel.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            java.io.File dir = loc.isFile() ? loc.getParentFile() : loc;
            if (!java.awt.Desktop.isDesktopSupported() || !java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.OPEN)) { ctx.say("This computer cannot open folders from here. The folder is " + dir.getAbsolutePath()); return; }
            java.awt.Desktop.getDesktop().open(dir);
        } catch (Exception ex) { ctx.say("Could not open the install folder: " + ex.getMessage()); }
    }

    /** A box you cannot see, in the bottom right corner of About and help. */
    private JComponent secretBox() {
        final JTextField f = new JTextField();
        f.setOpaque(false);
        f.setBorder(BorderFactory.createEmptyBorder());
        f.setForeground(Look.c(Look.text));
        f.setCaretColor(Look.c(Look.text));
        f.setFont(Look.f(13, false));
        f.setHorizontalAlignment(JTextField.RIGHT);
        f.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
        f.setPreferredSize(new Dimension(Math.round(130 * Look.scale), Math.round(24 * Look.scale)));
        f.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void check() {
                String word = f.getText().trim();
                final int which = word.equalsIgnoreCase("spacecore") ? 0 : word.equalsIgnoreCase("brightestday") ? 1 : word.equalsIgnoreCase("blackestnight") ? 2 : -1;
                if (which < 0 || EasterEgg.off(ctx.store())) return;
                javax.swing.Timer t = new javax.swing.Timer(350, ev -> {
                    f.setText("");
                    if (which == 0) Buddy.toggle(ctx.frame(), ctx.store()); else Lantern.open(ctx.frame(), which == 2);
                });
                t.setRepeats(false);
                t.start();
            }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { check(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { }
        });
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        row.setOpaque(false);
        row.add(f);
        return row;
    }

    private JComponent sectionView(String id, JPanel body) {
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(0, 4, 8, 0));
        top.add(Look.button("<  All settings", false, e -> go("home")));
        for (String[] t : TILES) if (t[0].equals(id)) top.add(Look.label("   " + t[1], 16, Look.text, true));
        JPanel limit = new JPanel(new BorderLayout());
        limit.setOpaque(false);
        limit.add(body, BorderLayout.NORTH);
        JPanel all = new JPanel(new BorderLayout());
        all.setOpaque(false);
        all.add(top, BorderLayout.NORTH);
        final JScrollPane sc = Look.scroll(ProfilePanel.wrapTop(limit));
        scrolls.put(id, sc);
        all.add(sc, BorderLayout.CENTER);
        final java.util.List<Holder> holders = new java.util.ArrayList<>();
        final java.util.List<String> names = new java.util.ArrayList<>();
        for (Component k : body.getComponents()) {
            if (!(k instanceof Holder)) continue;
            for (Component in : ((Holder) k).card.getComponents()) if (in instanceof JLabel) { holders.add((Holder) k); names.add(((JLabel) in).getText()); break; }
        }
        if (holders.size() >= 3) {                      // a long page: a row of buttons that jump to each card
            final int[] none = {-1};
            final JComponent[] row = new JComponent[1];
            row[0] = Dialogs.chips(names.toArray(new String[0]), none, ix -> {
                none[0] = -1;
                Runnable r = (Runnable) row[0].getClientProperty("refresh");
                if (r != null) r.run();
                Holder h = holders.get(ix);
                Point p = SwingUtilities.convertPoint(h.getParent(), h.getLocation(), sc.getViewport().getView());
                sc.getVerticalScrollBar().setValue(Math.max(0, p.y - 4));
            });
            JPanel jump = new JPanel(new BorderLayout());
            jump.setOpaque(false);
            jump.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 14));
            jump.add(row[0]);
            top.setAlignmentX(LEFT_ALIGNMENT);
            JPanel north = new JPanel(new BorderLayout());
            north.setOpaque(false);
            north.add(top, BorderLayout.NORTH);
            north.add(jump, BorderLayout.CENTER);
            all.remove(top);
            all.add(north, BorderLayout.NORTH);
        }
        if (id.equals("app")) all.add(secretBox(), BorderLayout.SOUTH);
        return all;
    }

    // ---- building blocks --------------------------------------------------------------------------

    private JPanel backupCard() {
        JPanel b = card("Backup and restore", "Your games, hours, badges, prices and settings live in one file. A copy is saved by itself once a day (the newest 5 are kept; older ones are deleted by themselves). Restoring replaces everything with the copy you pick; the current data is saved as a backup first.");
        final app.achievementtracker.desktop.FileStore fs = ctx.store() instanceof FileStore ? (FileStore) ctx.store() : null;
        final JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setOpaque(false);
        list.setAlignmentX(LEFT_ALIGNMENT);
        final JLabel msg = Look.label(" ", 12, Look.muted, false);
        if (fs == null) { b.add(Look.label("Backups are not available here.", 13, Look.muted, false)); return b; }
        b.add(row("Backup folder", Look.label(fs.backupDir().toString(), 12, Look.muted, false)));
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.removeAll();
            java.util.List<java.nio.file.Path> all = fs.backups();
            if (all.isEmpty()) list.add(Look.label("No backups yet.", 13, Look.muted, false));
            for (final java.nio.file.Path p : all) {
                JPanel r = new JPanel(new BorderLayout(10, 0));
                r.setOpaque(false);
                r.setAlignmentX(LEFT_ALIGNMENT);
                r.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
                String nm = p.getFileName().toString().replace("data-", "").replace(".json", "").replaceAll("-\\d{3}$", "").replace('_', ' ');
                long kb = 0;
                try { kb = java.nio.file.Files.size(p) / 1024; } catch (java.io.IOException e) { /* size unknown */ }
                r.add(Look.label(nm + "   (" + kb + " KB)", 13, Look.text, false), BorderLayout.CENTER);
                r.add(Look.button("Restore", false, e -> {
                    if (!Sheet.confirm(this, "Replace everything with the backup from " + nm + "? The current data is backed up first.", "Restore backup", "Restore")) return;
                    try {
                        fs.restore(p);
                        msg.setText("Restored. Restarting...");
                        ctx.changed();
                        if (!ctx.restartApp()) { msg.setText("Restored. Close and open the program to load it cleanly."); ctx.restyle(); }
                    }
                    catch (java.io.IOException ex) { msg.setText(ex.getMessage()); }
                }), BorderLayout.EAST);
                r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
                list.add(r);
            }
            list.revalidate();
            list.repaint();
        };
        fill[0].run();
        b.add(list);
        b.add(buttons(msg, Look.button("Open backup folder", false, e -> {
            try {
                java.nio.file.Files.createDirectories(fs.backupDir());
                java.awt.Desktop.getDesktop().open(fs.backupDir().toFile());
            } catch (Exception ex) { msg.setText("Could not open the folder: " + ex.getMessage()); }
        }), Look.button("Back up now", true, e -> {
            try { fs.backup(FileStore.KEEP); msg.setText("Saved a backup."); fill[0].run(); }
            catch (java.io.IOException ex) { msg.setText("Could not back up: " + ex.getMessage()); }
        })));
        return b;
    }

    /** A card a theme asked for: colour presets to click, and colours to pick. Every change applies at once. */
    /** The round level bar, and the size of the name and picture, on the Profile page. */
    private JPanel profileLookCard() {
        final Store st = ctx.store();
        JPanel pv = card("Profile preview", "How the level bar, your picture and your name look at the top of the Profile page. It changes as you move the settings below.");
        sec("look").add(pv);
        JPanel c = card("Profile look", "The round level bar and the size of your name and picture. Press Apply to use the changes on the page.");
        final app.achievementtracker.core.Xp.Profile prof = app.achievementtracker.core.Xp.profile(st);
        final ProfilePanel.LevelRing[] prev = {null};
        final JPanel prevBox = new JPanel(new GridBagLayout());
        prevBox.setOpaque(false);
        final Runnable refresh = () -> {
            Look.load(st);
            prevBox.removeAll();
            prev[0] = new ProfilePanel.LevelRing(prof, Math.round(Look.ringSize * Math.max(1f, Look.scale)));
            prevBox.add(prev[0]);
            prevBox.revalidate(); prevBox.repaint();
        };
        final JPanel nameBox = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        nameBox.setOpaque(false);
        final Runnable names = () -> {
            nameBox.removeAll();
            nameBox.add(new ProfilePanel.Avatar(st.pref("steam_avatar", ""), Math.round(Look.picSize * Math.max(1f, Look.scale))));
            nameBox.add(Look.label(app.achievementtracker.core.Showcase.profileName(st), Look.nameSize, Look.text, true));
            nameBox.revalidate(); nameBox.repaint();
        };
        refresh.run();
        names.run();
        nameBox.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 0));
        JPanel pvRow = new JPanel(new BorderLayout(18, 0));
        pvRow.setOpaque(false);
        pvRow.setAlignmentX(LEFT_ALIGNMENT);
        pvRow.add(prevBox, BorderLayout.WEST);
        JPanel nameWrap = new JPanel(new GridBagLayout());
        nameWrap.setOpaque(false);
        GridBagConstraints wc = new GridBagConstraints();
        wc.weightx = 1; wc.anchor = GridBagConstraints.WEST;
        nameWrap.add(nameBox, wc);
        pvRow.add(nameWrap, BorderLayout.CENTER);
        pv.add(pvRow);
        pv.add(Box.createVerticalStrut(6));
        final JCheckBox on = new JCheckBox("Show the round level bar on Profile and Levels", Look.ringOn);
        Glyphs.switchStyle(on);
        on.setOpaque(false);
        on.addActionListener(e -> { st.setPref("ring_on", on.isSelected() ? "1" : "0"); resume = "look"; ctx.restyle(); });
        c.add(row("Round bar", on));
        final boolean themed = Look.skin != null && Look.skin.hasRing();   // a theme with its own round bar hides the ring options
        String[][] sl = {{"ring_thick", "Ring thickness", "3", "26", "9"}, {"ring_size", "Ring size", "70", "220", "104"}, {"name_size", "Name size", "16", "56", "30"}, {"pic_size", "Picture size", "24", "140", "56"}};
        for (final String[] o : sl) {
            if (themed && o[0].startsWith("ring_")) continue;
            int cur = Integer.parseInt(o[4]);
            try { cur = Integer.parseInt(st.pref(o[0], o[4]).trim()); } catch (NumberFormatException e) { /* default */ }
            final JLabel val = Look.label(String.valueOf(cur), 13, Look.muted, false);
            val.setPreferredSize(new Dimension(Math.round(40 * Look.scale), val.getPreferredSize().height));
            JPanel p = new JPanel(new BorderLayout(12, 0));
            p.setOpaque(false);
            p.add(new Look.Slider(Integer.parseInt(o[2]), Integer.parseInt(o[3]), cur, v -> { st.setPref(o[0], String.valueOf(v)); val.setText(String.valueOf(v)); refresh.run(); names.run(); }), BorderLayout.CENTER);
            p.add(val, BorderLayout.EAST);
            c.add(row(o[1], p));
        }
        if (!themed) {
        final JComboBox<String> styleBox = new JComboBox<>(Rings.LABELS);
        Look.style(styleBox);
        styleBox.setSelectedIndex(Math.max(0, Math.min(Rings.LABELS.length - 1, Look.ringStyle)));
        styleBox.addActionListener(e -> { st.setPref("ring_style", String.valueOf(styleBox.getSelectedIndex())); Look.load(st); refresh.run(); });
        JPanel sp = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        sp.setOpaque(false);
        sp.add(Dialogs.chipsFor(styleBox));
        c.add(row("Ring style", sp));
        for (final String[] o : new String[][]{{"ring_fill", "Ring colour"}, {"ring_track", "Empty part colour"}}) {
            final String cur = st.pref(o[0], "");
            final boolean has = app.achievementtracker.core.ThemeMath.isHex(cur);
            Color fallback = Look.c(o[0].equals("ring_fill") ? Look.acc : Look.track);
            c.add(row(o[1], Dialogs.colourRow(has ? Look.c(Integer.parseInt(cur.substring(1), 16)) : null, fallback, "Theme colour", has ? "Change..." : "Choose...", e -> {
                java.awt.Color pick = Look.pickColour(ctx.frame(), o[1], has ? Look.c(Integer.parseInt(cur.substring(1), 16)) : fallback);
                if (pick == null) return;
                st.setPref(o[0], String.format("#%02x%02x%02x", pick.getRed(), pick.getGreen(), pick.getBlue()));
                resume = "look"; ctx.restyle();
            }, e -> { st.setPref(o[0], ""); resume = "look"; ctx.restyle(); })));
        }
        }
        final String[] nowKeys = {"all", "steam", "emu"};
        final JComboBox<String> nowBox = new JComboBox<>(new String[]{"Everything I am playing", "Only the Steam game", "Only the emulator game"});
        Look.style(nowBox);
        int nowAt = java.util.Arrays.asList(nowKeys).indexOf(st.pref("now_show", "all"));
        nowBox.setSelectedIndex(Math.max(0, nowAt));
        nowBox.addActionListener(e -> { st.setPref("now_show", nowKeys[nowBox.getSelectedIndex()]); resume = "look"; ctx.restyle(); });
        JPanel np = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        np.setOpaque(false);
        np.add(Dialogs.chipsFor(nowBox));
        c.add(row("Playing now shows", np));
        final JLabel msg = Look.label(" ", 12, Look.muted, false);
        c.add(buttons(msg,
            Look.button("Reset", false, e -> { for (String k : new String[]{"ring_thick"
, "ring_size", "ring_style", "ring_fill", "ring_track", "name_size", "pic_size", "now_show"}) st.setPref(k, ""); resume = "look"; ctx.restyle(); }),
            Look.button("Apply", true, e -> { Look.load(st); resume = "look"; ctx.restyle(); })));
        return c;
    }

    private JPanel themeCard(Skin.SettingsCard sc) {
        final Skin k = Look.skin;
        final Store st = ctx.store();
        JPanel card = card(sc.title, sc.description);
        for (final Skin.Option o : sc.options) {
            final String key = k.optionKey(o);
            if (o.type.equals("choice")) {
                final String cur = st.pref(key, o.def);
                JPanel sw = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
                sw.setOpaque(false);
                String curLabel = "";
                for (final Skin.Choice c : o.choices) {
                    final boolean on = c.value.equals(cur) || (cur.isEmpty() && c.value.equals(o.def));
                    if (on) curLabel = c.label;
                    JButton b = new JButton() {
                        @Override protected void paintComponent(Graphics g0) {
                            Graphics2D g = (Graphics2D) g0.create();
                            Look.aa(g);
                            g.setColor(Look.c(c.swatch != null ? c.swatch : Look.acc));
                            int d = Math.min(getWidth(), getHeight()), ox = (getWidth() - d) / 2, oy = (getHeight() - d) / 2;
                            g.fillOval(ox + 3, oy + 3, d - 6, d - 6);
                            if (on) { g.setColor(Look.c(Look.text)); g.setStroke(new BasicStroke(2.2f)); g.drawOval(ox + 1, oy + 1, d - 3, d - 3); }
                            g.dispose();
                        }
                    };
                    b.setPreferredSize(new Dimension(Math.round(34 * Look.scale), Math.round(34 * Look.scale)));
                    b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false);
                    b.setToolTipText(c.label);
                    b.addActionListener(e -> { st.setPref(key, c.value); resume = "look"; ctx.restyle(); });
                    sw.add(b);
                }
                card.add(row(o.label, sw));
                card.add(row("", Look.label(curLabel, 12, Look.muted, false)));
            } else {
                final String cur = st.pref(key, o.def);
                final boolean has = app.achievementtracker.core.ThemeMath.isHex(cur);
                JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
                p.setOpaque(false);
                if (has) {
                    JLabel dot = new JLabel() { @Override protected void paintComponent(Graphics g0) { Graphics2D g = (Graphics2D) g0.create(); Look.aa(g); g.setColor(Look.c(Integer.parseInt(cur.substring(1), 16))); g.fillOval(1, 1, getWidth() - 2, getHeight() - 2); g.dispose(); } };
                    dot.setPreferredSize(new Dimension(Math.round(24 * Look.scale), Math.round(24 * Look.scale)));
                    p.add(dot);
                }
                p.add(Look.button(has ? "Change..." : "Choose...", false, e -> {
                    java.awt.Color start = has ? Look.c(Integer.parseInt(cur.substring(1), 16)) : Look.c(Look.text);
                    java.awt.Color pick = Look.pickColour(ctx.frame(), o.label, start, o.def.isEmpty() ? null : Look.c(Integer.parseInt(o.def.substring(1), 16)));
                    if (pick == null) return;
                    st.setPref(key, String.format("#%02x%02x%02x", pick.getRed(), pick.getGreen(), pick.getBlue()));
                    resume = "look"; ctx.restyle();
                }));
                if (has && !cur.equals(o.def)) p.add(Look.button("Reset", false, e -> { st.setPref(key, ""); resume = "look"; ctx.restyle(); }));
                card.add(row(o.label, p));
            }
        }
        return card;
    }

    private static String shortPath(String p) {
        if (p == null || p.isEmpty()) return "not set";
        String n = new java.io.File(p).getName();
        return n.isEmpty() ? p : n;
    }

    private JPanel card(String title, String blurb) {
        Look.Card c = new Look.Card(null, 13);
        c.setLayout(new TwoColumns());
        c.setAlignmentX(LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(820, Integer.MAX_VALUE));
        JLabel t = Look.label(title, 15, Look.text, true);
        String glyph = Glyphs.forTitle(title);
        if (!glyph.isEmpty()) { t.setIcon(Glyphs.icon(glyph, Math.round(22 * Look.scale / (20 / 13f)), Look.c(Look.acc))); t.setIconTextGap(10); }
        JComponent b = Look.wrapped(blurb, 12, Look.muted);
        t.setAlignmentX(LEFT_ALIGNMENT);
        b.setAlignmentX(LEFT_ALIGNMENT);
        c.add(t);
        c.add(Box.createVerticalStrut(2));
        if (!blurb.isEmpty()) c.add(b);
        c.add(Box.createVerticalStrut(6));
        c.add(divider());
        c.add(Box.createVerticalStrut(4));
        Holder h = new Holder(c);
        cur = new CardState();
        cur.card = h;
        states.add(cur);
        return h;
    }

    /** A thin line across a card, under its title. */
    private static JComponent divider() {
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g) { g.setColor(Look.c(Look.line)); g.fillRect(0, 0, getWidth(), 1); }
        };
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(10, 2));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        p.setAlignmentX(LEFT_ALIGNMENT);
        return p;
    }

    /** Cards in as many columns as fit the width; each card goes under the shortest column, so the page fills in like a wall. */
    private static final class Masonry implements LayoutManager {
        private static final int MIN_COL = 640, GAP = 14;

        private int cols(int w) { return 1; }          // one column of wide cards; the options inside a card sit side by side instead
        private int colW(int w, int n) { return n == 1 ? Math.min(w, 1300) : (w - GAP * (n - 1)) / n; }

        private Dimension place(Container parent, boolean apply) {
            Insets in = parent.getInsets();
            int w = Math.max(300, (parent.getWidth() > 0 ? parent.getWidth() : 900) - in.left - in.right);
            int n = cols(w), cw = colW(w, n);
            int[] top = new int[n];
            for (Component c : parent.getComponents()) {
                if (!c.isVisible()) continue;
                if (c instanceof Holder && ((Holder) c).wide) {         // under the tallest column, across the whole width
                    int y = 0;
                    for (int t : top) y = Math.max(y, t);
                    int ww = Math.min(w, 1300);
                    if (apply) c.setSize(ww, c.getHeight() > 0 ? c.getHeight() : 10);
                    int hh = c.getPreferredSize().height;
                    if (apply) c.setBounds(in.left, in.top + y, ww, hh);
                    for (int i = 0; i < n; i++) top[i] = y + hh;
                    continue;
                }
                int k = 0;
                for (int i = 1; i < n; i++) if (top[i] < top[k]) k = i;
                if (apply) c.setSize(cw, c.getHeight() > 0 ? c.getHeight() : 10);     // so text that wraps knows its width before the height is asked
                int h = c.getPreferredSize().height;
                if (apply) c.setBounds(in.left + k * (cw + GAP), in.top + top[k], cw, h);
                top[k] += h;
            }
            int tall = 0;
            for (int t : top) tall = Math.max(tall, t);
            return new Dimension(w, tall + in.top + in.bottom);
        }

        @Override public void addLayoutComponent(String name, Component comp) { }
        @Override public void removeLayoutComponent(Component comp) { }
        @Override public Dimension preferredLayoutSize(Container parent) { return place(parent, false); }
        @Override public Dimension minimumLayoutSize(Container parent) { return new Dimension(300, 100); }
        @Override public void layoutContainer(Container parent) { place(parent, true); }
    }

    /** A card plus the gap below it; adding to it adds to the card. */
    private static final class Holder extends JPanel {
        private final JPanel card;
        boolean wide;                       // a wide card spans every column
        Holder(JPanel card) {
            super(new BorderLayout());
            this.card = card;
            setOpaque(false);
            setAlignmentX(LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(820, Integer.MAX_VALUE));
            setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
            super.add(card, BorderLayout.CENTER);
        }
        @Override public Component add(Component c) { return card.add(c); }
        @Override public Dimension getPreferredSize() {
            if (getWidth() > 0) card.setSize(getWidth(), 10);          // the card measures itself at the width it is given
            return super.getPreferredSize();
        }
    }

    /**
     * The layout inside a settings card. Titles, notes and button rows run across the full width. Labelled options that are short sit
     * two to a row when the card is wide enough, so a card is wide and low instead of narrow and tall.
     */
    private static final class TwoColumns implements LayoutManager {
        private static final int GAPX = 28, TWO_AT = 1000;

        private int place(Container parent, boolean apply) {
            Insets in = parent.getInsets();
            int w = Math.max(300, (parent.getWidth() > 0 ? parent.getWidth() : 900) - in.left - in.right);
            boolean two = w >= Math.round(TWO_AT * Math.max(1f, Look.scale));      // bigger text needs more room before options sit side by side
            int cw = (w - GAPX) / 2;
            int y = in.top;
            Component[] cs = parent.getComponents();
            java.util.List<Component> pend = new java.util.ArrayList<>();
            for (Component c : cs) {
                if (!c.isVisible()) continue;
                if (two && isPair(c) && height(c, cw) <= Math.round(76 * Look.scale)) { pend.add(c); continue; }
                y = flush(pend, in, cw, y, apply);
                int h = height(c, w);
                if (apply) { c.setBounds(in.left, y, w, h); c.validate(); }
                y += h;
            }
            y = flush(pend, in, cw, y, apply);
            return y + in.bottom;
        }

        private int flush(java.util.List<Component> pend, Insets in, int cw, int y, boolean apply) {
            for (int i = 0; i < pend.size(); i += 2) {
                Component a = pend.get(i), b = i + 1 < pend.size() ? pend.get(i + 1) : null;
                int h = Math.max(height(a, cw), b == null ? 0 : height(b, cw));
                if (apply) {
                    a.setBounds(in.left, y, cw, h); a.validate();
                    if (b != null) { b.setBounds(in.left + cw + GAPX, y, cw, h); b.validate(); }
                }
                y += h;
            }
            pend.clear();
            return y;
        }

        private static boolean isPair(Component c) { return c instanceof JComponent && Boolean.TRUE.equals(((JComponent) c).getClientProperty("pair")); }

        private static int height(Component c, int width) {
            // only touch the component when its width really changes: resizing and invalidating it on every
            // pass made the window lay itself out again and again without end (the radial menu layout)
            if (c.getWidth() != width) { c.setSize(width, Math.max(c.getHeight(), 10)); c.invalidate(); }
            if (c instanceof Container && !c.isValid()) c.validate();
            return c.getPreferredSize().height;
        }

        @Override public void addLayoutComponent(String name, Component comp) { }
        @Override public void removeLayoutComponent(Component comp) { }
        @Override public Dimension preferredLayoutSize(Container parent) { return new Dimension(300, place(parent, false)); }
        @Override public Dimension minimumLayoutSize(Container parent) { return new Dimension(300, 100); }
        @Override public void layoutContainer(Container parent) { place(parent, true); }
    }

    private JComponent row(String label, JComponent field) {
        JPanel r = new JPanel(new BorderLayout(14, 0));
        r.setOpaque(false);
        r.setAlignmentX(LEFT_ALIGNMENT);
        r.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        if (!label.isEmpty()) r.putClientProperty("pair", Boolean.TRUE);      // a labelled option can sit beside another one
        int lw = Math.round(210 * Look.scale);
        JComponent wl = Look.wrapped(label, 13, Look.text);
        wl.setSize(lw, 10);
        JPanel l = new JPanel(new BorderLayout());
        l.setOpaque(false);
        l.add(wl, BorderLayout.CENTER);
        l.setPreferredSize(new Dimension(lw, Math.max(Math.round(30 * Look.scale), wl.getPreferredSize().height + 6)));
        l.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        r.add(l, BorderLayout.WEST);
        r.add(field instanceof JButton ? Dialogs.left(field) : field, BorderLayout.CENTER);      // a lone button keeps its own size instead of stretching across the card
        r.setMaximumSize(new Dimension(Integer.MAX_VALUE, r.getPreferredSize().height + 80));
        return r;
    }

    /** A row of buttons that starts at the left and wraps onto a new line when the card is narrow. */
    private JComponent toolbar(JComponent... bs) {
        JPanel p = new JPanel(new Dialogs.Wrap(8, 4));
        p.setOpaque(false);
        for (JComponent b : bs) p.add(b);
        return p;
    }

    private JPanel buttons(JLabel msg, JComponent... bs) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        if (msg != null) p.add(msg, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        for (JComponent b : bs) right.add(b);
        p.add(right, BorderLayout.EAST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        return p;
    }

    private JComponent wrap(JComponent c, String hint) {
        JPanel p = new JPanel(new BorderLayout(0, 4));      // the hint sits just under the control
        p.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(c, BorderLayout.WEST);
        p.add(top, BorderLayout.NORTH);
        JComponent h = Look.wrapped(hint, 12, Look.muted);
        p.add(h, BorderLayout.CENTER);
        return p;
    }

    private JComponent text(String key, String def, boolean secret) {
        final JTextField f = Look.field(ctx.store().pref(key, def), 30, secret);
        reg(new Field(key, def, f));
        if (!secret) return f;
        final JPasswordField pf = (JPasswordField) f;
        final char echo = pf.getEchoChar();
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        p.add(f, BorderLayout.CENTER);
        final JToggleButton show = new JToggleButton("Show");
        show.setFont(Look.f(12, true));
        show.setFocusPainted(false);
        show.setForeground(Look.c(Look.muted));
        show.setBackground(Look.c(Look.chip));
        show.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        show.addActionListener(e -> pf.setEchoChar(show.isSelected() ? (char) 0 : echo));
        p.add(show, BorderLayout.EAST);
        return p;
    }

    /** One store country in the drop-down: shown as "Canada (CAD)", stored as its two-letter code. */
    private static final class Country {
        final String code, label;
        Country(String code, String label) { this.code = code; this.label = label; }
        @Override public String toString() { return label; }
    }

    private static final String[][] COUNTRIES = {
        {"ca", "Canada (CAD)"}, {"us", "United States (USD)"}, {"gb", "United Kingdom (GBP)"}, {"de", "Germany (EUR)"}, {"fr", "France (EUR)"},
        {"es", "Spain (EUR)"}, {"it", "Italy (EUR)"}, {"nl", "Netherlands (EUR)"}, {"ie", "Ireland (EUR)"}, {"au", "Australia (AUD)"},
        {"nz", "New Zealand (NZD)"}, {"jp", "Japan (JPY)"}, {"kr", "South Korea (KRW)"}, {"cn", "China (CNY)"}, {"hk", "Hong Kong (HKD)"},
        {"sg", "Singapore (SGD)"}, {"in", "India (INR)"}, {"br", "Brazil (BRL)"}, {"mx", "Mexico (MXN)"}, {"ch", "Switzerland (CHF)"},
        {"se", "Sweden (SEK)"}, {"no", "Norway (NOK)"}, {"dk", "Denmark (DKK)"}, {"pl", "Poland (PLN)"}, {"za", "South Africa (ZAR)"}};

    private JComboBox<Country> countryBox() {
        String cur = Prices.country(ctx.store());
        JComboBox<Country> c = new JComboBox<>();
        Country pick = null;
        for (String[] e : COUNTRIES) { Country k = new Country(e[0], e[1]); c.addItem(k); if (e[0].equals(cur)) pick = k; }
        if (pick == null) { pick = new Country(cur, cur.toUpperCase(java.util.Locale.ROOT)); c.addItem(pick); }       // a code typed in an older version stays available
        c.setSelectedItem(pick);
        Look.style(c);
        c.setPreferredSize(new Dimension(Math.round(240 * Look.scale), Math.round(36 * Look.scale)));
        reg(new Field("price_cc", "ca", c));
        return c;
    }

    private static String comboValue(JComboBox<?> c) {
        Object o = c.getSelectedItem();
        return o instanceof Country ? ((Country) o).code : String.valueOf(o);
    }

    private JComponent combo(String key, String def, String... options) { return combo(0, key, def, options); }

    private JComponent combo(int abbrev, String key, String def, String... options) {
        JComboBox<String> c = new JComboBox<>(options);
        c.setSelectedItem(ctx.store().pref(key, def));
        Look.style(c);
        reg(new Field(key, def, c));
        return Dialogs.chipsFor(c, abbrev);
    }

    /** A tick box whose label wraps instead of being cut off; clicking the words ticks it too. */
    /** A 0 to 100 slider for the sound volume, like the animation pause one: it applies at once, and plays a short ping when let go. */
    private JComponent volume() {
        int v;
        try { v = Math.max(0, Math.min(100, Integer.parseInt(ctx.store().pref("sound_volume", "100").trim()))); } catch (NumberFormatException e) { v = 100; }
        final JLabel num = Look.label(v + "%", 13, Look.muted, false);
        final Look.Slider sl = new Look.Slider(0, 100, v, x -> { ctx.store().setPref("sound_volume", String.valueOf(x)); num.setText(x + "%"); });
        sl.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseReleased(java.awt.event.MouseEvent e) { Sfx.play(ctx.store(), "ping"); }
        });
        JPanel p = new JPanel(new BorderLayout(12, 0));
        p.setOpaque(false);
        num.setPreferredSize(new Dimension(Math.round(86 * Look.scale), num.getPreferredSize().height));
        p.add(sl, BorderLayout.CENTER);
        p.add(num, BorderLayout.EAST);
        return p;
    }

    private JComponent check(String key, String def, String label) {
        String v = ctx.store().pref(key, def);
        final JCheckBox c = new JCheckBox("", def.equals("1") ? !"0".equals(v) : "1".equals(v));
        Glyphs.switchStyle(c);
        c.setOpaque(false);
        c.setFont(Look.f(13, false));
        c.setVerticalAlignment(SwingConstants.TOP);
        reg(new Field(key, def, c));
        JComponent words = Look.wrapped(label, 13, Look.text);
        words.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        words.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        words.addMouseListener(new java.awt.event.MouseAdapter() { @Override public void mouseClicked(java.awt.event.MouseEvent e) { c.doClick(); } });
        JPanel p = new JPanel(new BorderLayout(4, 0));
        p.setOpaque(false);
        p.add(c, BorderLayout.WEST);
        p.add(words, BorderLayout.CENTER);
        return p;
    }

    /** One kind of post: its title, colour and role, plus a button that sends a sample. */
    private JComponent postRow(final String kind, String name, final JLabel msg) {
        JPanel box = new JPanel() {            // a sub-card: a slightly darker rounded panel inside the card
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.setColor(Look.c(Look.bg));
                g.fill(new Look.RR(0, 0, getWidth(), getHeight(), 14, 14));
                g.setColor(Look.c(Look.line));
                g.draw(new Look.RR(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 14, 14));
                g.dispose();
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setAlignmentX(LEFT_ALIGNMENT);
        box.setBorder(BorderFactory.createEmptyBorder(18, 16, 20, 16));
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Look.label(name, 13, Look.text, true), BorderLayout.WEST);
        head.add(Look.button("Send sample", false, e -> sendSample(kind, msg)), BorderLayout.EAST);
        head.setAlignmentX(LEFT_ALIGNMENT);
        box.add(head);
        JPanel f = new JPanel(new GridBagLayout());
        f.setOpaque(false);
        f.setAlignmentX(LEFT_ALIGNMENT);
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(10, 0, 4, 8);
        c.gridy = 0; c.gridx = 0; c.weightx = 3; f.add(Look.label("Title", 11, Look.muted, false), c);
        c.gridx = 1; c.weightx = 1.4; f.add(Look.label("Colour", 11, Look.muted, false), c);
        c.gridx = 2; c.weightx = 1; f.add(Look.label("Role to mention (name)", 11, Look.muted, false), c);
        c.gridy = 1; c.gridx = 0; c.weightx = 3; f.add(text("dl_title_" + kind, "", false), c);
        c.gridx = 1; c.weightx = 1.4; f.add(colourField("dl_color_" + kind), c);
        c.gridx = 2; c.weightx = 1; f.add(text("dl_role_" + kind, "", false), c);
        box.add(f);
        JPanel gap = new JPanel(new BorderLayout());       // space between the sub-cards
        gap.setOpaque(false);
        gap.setAlignmentX(LEFT_ALIGNMENT);
        gap.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        gap.add(box);
        return gap;
    }

    private JComponent colourField(final String key) {
        final JTextField f = (JTextField) text(key, "", false);
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        final JComponent dot = new JComponent() {            // a preview of the colour typed in the box
            @Override public Dimension getPreferredSize() { int d = Math.round(26 * Look.scale); return new Dimension(d, d); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                int d = Math.min(getWidth(), getHeight()) - 4, x = (getWidth() - d) / 2, y = (getHeight() - d) / 2;
                String t = f.getText().trim();
                if (ThemeMath.isHex(t)) { g.setColor(Look.c(t)); g.fillOval(x, y, d, d); }
                g.setColor(Look.c(Look.line));
                g.setStroke(new BasicStroke(1.4f));
                g.drawOval(x, y, d, d);
                g.dispose();
            }
        };
        f.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { dot.repaint(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { dot.repaint(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { dot.repaint(); }
        });
        JPanel dotBox = new JPanel(new GridBagLayout());
        dotBox.setOpaque(false);
        dotBox.add(dot);
        p.add(dotBox, BorderLayout.WEST);
        p.add(f, BorderLayout.CENTER);
        JPanel btns = new JPanel(new GridLayout(1, 0, 6, 0));
        btns.setOpaque(false);
        btns.add(Look.button("Reset", false, e -> f.setText("")));          // empty = the built-in colour
        btns.add(Look.button("Pick...", false, e -> {
            java.awt.Color cur = ThemeMath.isHex(f.getText().trim()) ? Look.c(f.getText().trim()) : null;
            java.awt.Color c = Look.pickColour(this, "Post colour", cur);
            if (c != null) f.setText(String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()));
        }));
        p.add(btns, BorderLayout.EAST);
        return p;
    }

    private void sendSample(final String kind, final JLabel msg) {
        saveText();
        final Store st = ctx.store();
        final String hook = Discord.hookFor(st, kind);
        if (hook.isEmpty()) { msg.setText("Add your webhook link in the Discord section first."); return; }
        msg.setText("Sending...");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                try { Discord.send(new DesktopHttp(), hook, st, Alerts.sample(kind)); return "Sample sent. Check your Discord channel."; }
                catch (ApiException ex) { return ex.getMessage(); }
            }
            @Override protected void done() { try { msg.setText(get()); } catch (Exception ex) { msg.setText(ex.toString()); } }
        }.execute();
    }

    /** The four "what to announce" switches, for Discord (dc) or notifications (n). */
    private JComponent toggles(String prefix) {
        JPanel p = new JPanel(new GridLayout(8, 1, 0, 2));
        p.setOpaque(false);
        p.add(check(prefix + "_complete", "1", "Games you finish"));
        p.add(check(prefix + "_milestone", "1", "Goals you reach"));
        p.add(check(prefix + "_unlock", prefix.equals("dc") ? "0" : "1", "Every achievement you unlock"));
        p.add(check(prefix + "_progress", "1", "Level ups, new badges and daily challenges"));
        p.add(check(prefix + "_rare", "0", "Rare achievements (see Discord posts)"));
        p.add(check(prefix + "_weekly", "0", "A weekly summary"));
        p.add(check(prefix + "_sale", "0", "To buy games on sale or at their lowest price"));
        p.add(check(prefix + "_failure", "0", "Problems during an update"));
        return p;
    }

    private JComponent chip(final String word, final JPanel host) {
        JButton b = new JButton() {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Look.aa(g);
                g.setColor(Look.c(Look.chip));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g.setColor(Look.c(colours.get(word)));
                g.fillOval(10, getHeight() / 2 - 8, 16, 16);
                g.setFont(Look.f(12, true));
                g.setColor(Look.c(Look.text));
                FontMetrics fm = g.getFontMetrics();
                String t = word.charAt(0) + word.substring(1).toLowerCase(java.util.Locale.ROOT);
                g.drawString(t, 34, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g.dispose();
            }
        };
        b.setPreferredSize(new Dimension(Math.round(116 * Look.scale), Math.round(34 * Look.scale)));
        b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setToolTipText("Click to choose the colour for " + word);
        b.addActionListener(e -> {
            Color pick = Look.pickColour(this, "Colour for " + word, Look.c(colours.get(word)));
            if (pick == null) return;
            colours.put(word, String.format("#%02x%02x%02x", pick.getRed(), pick.getGreen(), pick.getBlue()));
            Look.saveStatusColours(ctx.store(), colours);
            host.repaint();
            ctx.changed();
        });
        return b;
    }

    private String profileLine() {
        Store s = ctx.store();
        String n = s.pref("steam_name", "");
        if (n.isEmpty()) return " ";
        String lvl = s.pref("steam_level", "");
        return "Connected as " + n + (lvl.isEmpty() ? "" : " (Steam level " + lvl + ")") + ".";
    }

    private static int num(String s) { try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return 0; } }

    // ---- saving -----------------------------------------------------------------------------------

    /** Saves what is typed on this page (used before a Test button so it tests what you typed). The cards then show nothing left to apply. */
    private void saveText() {
        for (Field f : fields) { ctx.store().setPref(f.key, read(f)); f.saved = read(f); }
        for (CardState st : states) st.update();
    }
}
