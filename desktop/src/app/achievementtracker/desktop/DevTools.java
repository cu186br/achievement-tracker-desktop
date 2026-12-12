package app.achievementtracker.desktop;

import app.achievementtracker.core.*;

import javax.swing.*;
import java.awt.*;

/** The Developer window: buttons for trying things without waiting for them to happen. Shown only to people DevAccess lets in. */
final class DevTools {
    private DevTools() { }

    /** Opens the Developer tools as a card inside the window, like the other pop-ups. Returns when it is closed. */
    static void open(final Ctx ctx) {
        final Store s = ctx.store();
        final Sheet d = new Sheet(ctx.frame(), "Developer tools");
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(Look.c(Look.bg));
        body.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        final JLabel msg = Look.label(" ", 12, Look.muted, false);

        final JComboBox<String> tiers = prestigeSection(body, ctx, s, d, msg);
        startupSection(body, ctx, s, d, msg);
        challengesSection(body, ctx, s, d, msg);
        popupsSection(body, ctx, s, d, msg);
        hoursSection(body, ctx, s, d, msg);
        setsSection(body, ctx, s, d, msg);
        eggsSection(body, ctx, s, d, msg);
        themeSection(body, ctx, s, d, msg);
        memorySection(body, ctx, s, d, msg);
        performanceSection(body, ctx, s, d, msg);
        effectsSection(body, ctx, s, d, msg, tiers);
        soundsSection(body, ctx, s, d, msg);
        notificationsSection(body, ctx, s, d, msg);
        prestigeCountSection(body, ctx, s, d, msg);
        diagnosticsSection(body, ctx, s, d, msg);

        body.add(Box.createVerticalStrut(6));
        msg.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(msg);
        JScrollPane sp = Look.scroll(ProfilePanel.wrapTop(body));
        sp.setBorder(BorderFactory.createEmptyBorder());
        d.setContentPane(sp);
        d.setSize(Math.round(560 * Look.scale), Math.round(660 * Look.scale));
        d.setVisible(true);
    }

    /** Prestige animation: plays the whole tier animation over the window. */
    private static JComboBox<String> prestigeSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JComboBox<String> tiers = new JComboBox<>(new String[]{"1 Bronze", "2 Silver", "3 Gold", "4 Platinum", "5 Diamond", "6 Mythic"});
        Look.style(tiers);
        fit(tiers);
        body.add(section("Prestige animation", "Plays the whole thing over the window. Nothing is changed or saved.",
            tiers, Look.button("Play", true, e -> {
                final int tier = tiers.getSelectedIndex() + 1;
                msg.setText("Preparing the sound...");
                Sfx.prewarm("prestige:" + tier, () -> {
                    d.dispose();
                    PrestigeAnim.play(ctx.frame(), s, tier, 493985L, 600L, () -> open(ctx));
                });
            }))); 

        return tiers;
    }

    /** Start-up animations: plays any of them now. */
    private static void startupSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JFrame fr = ctx.frame();
        final String[][] ups = {{"Boot log (DOS, Terminal)", "boot"}, {"Summit (Summit)", "summit"}, {"Card table (Card Table)", "cards"}, {"Title screen (Blue Menu, Sixteen-Bit)", "title"}, {"Glitch (Cyberpunk)", "glitch"}};
        final JComboBox<String> upBox = new JComboBox<>();
        for (String[] u : ups) upBox.addItem(u[0]);
        Look.style(upBox);
        fit(upBox);
        body.add(section("Start-up animations", "They cover the whole screen. A click or key skips ahead. Plays now even if it already played this run.",
            upBox, Look.button("Play", true, e -> {
                final String k = ups[upBox.getSelectedIndex()][1];
                launch(d, () -> { if (k.equals("boot")) BootScreen.preview(fr, s); else Overture.preview(fr, k, s); });
            })));

    }

    /** Challenges: forgets them so they roll again. */
    private static void challengesSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        body.add(section("Challenges", "Forgets the challenges and their progress so they are rolled again straight away. Your streak and XP already paid are kept.",
            Look.button("Reset daily", false, e -> { Challenges.reset(s, Challenges.DAY); ctx.changed(); msg.setText("Daily challenges rolled again."); }),
            Look.button("Reset weekly", false, e -> { Challenges.reset(s, Challenges.WEEK); ctx.changed(); msg.setText("Weekly challenges rolled again."); }),
            Look.button("Reset monthly", false, e -> { Challenges.reset(s, Challenges.MONTH); ctx.changed(); msg.setText("Monthly challenges rolled again."); }), BR,
            Look.button("Reset all", true, e -> { for (String per : new String[]{Challenges.DAY, Challenges.WEEK, Challenges.MONTH}) Challenges.reset(s, per); ctx.changed(); msg.setText("All challenges rolled again."); })));

    }

    /** Pop-up cards: every question, message, list and window the program can show, with pretend data. */
    private static void popupsSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JFrame fr = ctx.frame();
        final java.util.List<String> sample = java.util.Arrays.asList("Half-Life 3", "Portal 3", "Left 4 Dead 3", "Team Fortress 3", "Dota 3", "Counter-Strike 3", "Alien Swarm 2", "Day of Defeat 2", "Ricochet 2", "Deathmatch Classic 2", "Black Mesa 2", "Garry's Mod 2");
        // Every pop-up the program can show. Questions and messages use pretend data and do nothing when answered; the "window" entries open the real screen.
        final java.util.LinkedHashMap<String, Runnable> pops = new java.util.LinkedHashMap<>();
        final java.util.List<String> two = java.util.Arrays.asList("Half-Life 3 (error 500)", "Portal 3 (error 500)");
        pops.put("Lists: removed games (long)", () -> Sheet.list(fr, sample.size() + " games were removed", "These are no longer in your Steam library, so they were taken out of the app along with their achievements.", sample));
        pops.put("Lists: removed game (one)", () -> Sheet.list(fr, "1 game was removed", "This is no longer in your Steam library, so it was taken out of the app along with its achievements.", sample.subList(0, 1)));
        pops.put("Lists: games could not be scanned", () -> Sheet.list(fr, "2 games could not be scanned", "These were skipped this time and will be tried again on the next update. An error 500 means the site had a problem with that game; it usually clears up by itself.", two));
        pops.put("Lists: update failures", () -> Sheet.list(fr, "3 games could not be updated", "These were skipped this time and will be tried again on the next update. An error 500 means the site had a problem with that game; it usually clears up by itself.", java.util.Arrays.asList("Half-Life 3 (error 500)", "Portal 3 (error 500)", "Left 4 Dead 3 (error 500)")));
        pops.put("Lists: update available (catch-up)", () -> Sheet.confirmList(fr, "Update available: 2 versions to catch up on", "Version 9.9.9 is available (you have " + AppUpdater.current() + "). Installing downloads the newest version, so nothing in between has to be installed first. The program restarts by itself.", java.util.Arrays.asList("Version 9.9.9\nA pretend release.", "Version 9.9.8\nAnother pretend release."), "Update now"));
        pops.put("Questions: update available (one version)", () -> Sheet.confirm(fr, "Version 9.9.9 is available (you have " + AppUpdater.current() + ").\n\nA pretend release for testing the window.\n\nInstall it now? The program restarts by itself.", "Update available", "Update now"));
        pops.put("Guided tour", () -> ctx.tour());
        pops.put("Lists: what's new (newest 3)", () -> ctx.whatsNew(true));
        pops.put("Messages: removal skipped", () -> Sheet.message(fr, "Steam returned a much smaller library than before, so no games were removed this time. If you really did drop them, update again later."));
        pops.put("Messages: RetroAchievements down", () -> Sheet.message(fr, "RetroAchievements' website is down right now (your games, code 521). This is on their side, not yours: try again in a little while."));
        pops.put("Messages: add Steam details first", () -> Sheet.message(fr, "Add your Steam key and ID in Settings first."));
        pops.put("Messages: add Retro details first", () -> Sheet.message(fr, "Add your RetroAchievements user and key in Settings first."));
        pops.put("Messages: to buy list empty", () -> Sheet.message(fr, "Add some games to the To buy list first."));
        pops.put("Messages: not an AppID", () -> Sheet.message(fr, "That is not an AppID. It is the number in the game's store link, for example 440 for store.steampowered.com/app/440."));
        pops.put("Messages: update cannot install here", () -> Sheet.message(fr, "This copy is installed somewhere the program is not allowed to change, or is not running from its jar. Install the newer setup file instead."));
        pops.put("Messages: showcase full", () -> Sheet.message(fr, "Your showcase is full (" + Showcase.MAX + " items). Remove something first."));
        pops.put("Messages: picture saved", () -> Sheet.message(fr, "Saved C:\\Users\\you\\Pictures\\profile.png"));
        pops.put("Messages: Steam not installed", () -> Sheet.message(fr, "Steam does not seem to be installed on this computer, so the game cannot be started from here."));
        pops.put("Messages: emulator already running", () -> Sheet.message(fr, "Sonic the Hedgehog is already running."));
        pops.put("Messages: emulator would not start", () -> Sheet.message(fr, "Could not start the emulator: Cannot run program \"C:\\Emu\\emu.exe\": error=2"));
        pops.put("Messages: no Steam page (added by name)", () -> Sheet.message(fr, "Some Game was added by name, so there is no Steam page to show. Add it with its app id to get one."));
        pops.put("Messages: friends server address needed", () -> Sheet.message(fr, "Enter the server address first, for example https://friends.example.com"));
        pops.put("Messages: browser would not open", () -> Sheet.message(fr, "Could not open your browser. The sign-in address was copied: paste it into a browser."));
        pops.put("Questions: confirm card", () -> Sheet.confirm(fr, "Are you sure?\n\nA pretend question for testing the window.", "Developer tools", "Yes"));
        pops.put("Questions: text box card", () -> Sheet.ask(fr, "Developer tools", "A pretend question with a text box.", "answer", "OK"));
        pops.put("Questions: add a game by AppID", () -> Sheet.ask(fr, "Add a game by AppID", "Type the game's AppID, or paste its Steam store link. A game you do not own (one shared with you by family) is marked Shared.", "", "Add"));
        pops.put("Questions: import a theme code", () -> Sheet.ask(fr, "Import a theme code", "Paste a theme code (it starts with " + Skins.CODE + ").", "", "Import"));
        pops.put("Questions: new party", () -> Sheet.ask(fr, "New party", "Name your party. Then invite friends from its header.", "Party", "Create"));
        pops.put("Questions: remove from To buy", () -> Sheet.confirm(fr, "Remove 3 games from your To buy list?", "Remove", "Remove"));
        pops.put("Questions: remove shared game", () -> Sheet.confirm(fr, "Remove Some Game from the app? It is a shared game, so it is only in the app because you added it.", "Remove", "Remove"));
        pops.put("Questions: remove non-Steam game", () -> Sheet.confirm(fr, "Remove Some Game and its 12 h 30 min?", "Remove game", "Remove"));
        pops.put("Questions: wishlist games gone", () -> Sheet.confirm(fr, "2 games are no longer on your Steam wishlist:\n  Half-Life 3\n  Portal 3\n\nRemove them from your To buy list?", "Wishlist changed", "Remove"));
        pops.put("Questions: delete a badge", () -> Sheet.confirm(fr, "Delete the badge \"My badge\"?", "Delete badge", "Delete"));
        pops.put("Questions: skip a challenge", () -> Sheet.confirm(fr, "Swap \"Earn 5 achievements\" for a different challenge?\n\nYou get one skip this week in this category.", "Skip challenge", "Skip"));
        pops.put("Questions: prestige", () -> Sheet.confirm(fr, "Prestige to Bronze 1?\n\nYour level goes back to 1. Everything else you have earned stays.", "Prestige", "Prestige"));
        pops.put("Questions: restore a backup", () -> Sheet.confirm(fr, "Replace everything with the backup from 2026-12-07 04:00:00? The current data is backed up first.", "Restore backup", "Restore"));
        pops.put("Questions: end / leave a party", () -> Sheet.confirm(fr, "End the party? Everyone in it loses the chat.", "End party", "End party"));
        pops.put("Questions: remove a friend", () -> Sheet.confirm(fr, "Remove Someone from your friends?", "Remove friend", "Remove"));
        pops.put("Questions: forget friends account", () -> Sheet.confirm(fr, "Forget this account on this computer? Your friends stay on the server.", "Forget account", "Forget"));
        pops.put("Questions: disconnect friends server", () -> Sheet.confirm(fr, "Disconnect from the friends server? Your account stays saved on this computer, so reconnecting gives you the same account.", "Disconnect", "Disconnect"));
        pops.put("Questions: account without Steam", () -> Sheet.confirm(fr, "An account made without Steam lives only on this computer. If you lose this computer's data you cannot get the account back. Continue?", "Create account", "Create"));
        pops.put("Start-up: data file recovered", () -> JOptionPane.showMessageDialog(fr, "Your data file was damaged (probably by a power cut). It was restored from data-2026-12-07_04-00-00-000.json; the damaged file was kept as a .corrupt copy.", "Achievement Tracker", JOptionPane.INFORMATION_MESSAGE));
        pops.put("Start-up: restore offer (no data file)", () -> JOptionPane.showConfirmDialog(fr, "No data file was found, but there is a backup from 2026-12-07 04:00:00.\n\nRestore it? (No starts fresh with the setup card.)", "Achievement Tracker", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE));
        pops.put("Start-up: could not start", () -> JOptionPane.showMessageDialog(fr, "Could not start Achievement Tracker (C:\\Users\\you\\.achievement-tracker\\data.json):\njava.lang.RuntimeException: a pretend error\n\nDetails were saved to startup-error.txt", "Achievement Tracker", JOptionPane.ERROR_MESSAGE));
        pops.put("Window: setup card (first launch)", () -> launch(d, ctx::previewSetup));
        pops.put("Window: file picker", () -> launch(d, () -> { javax.swing.JFileChooser c = Chooser.make(); c.setDialogTitle("Developer tools: file picker"); c.showOpenDialog(fr); }));
        pops.put("Window: colour picker", () -> launch(d, () -> Look.pickColour(fr, "Developer tools: colour", Look.c(Look.acc))));
        pops.put("Window: first game's details", () -> { java.util.List<Models.Game> gs = s.games(); if (gs.isEmpty()) Sheet.message(fr, "No games yet."); else launch(d, () -> GameInfo.show(ctx, gs.get(0).appid, "steam")); });
        pops.put("Window: first game's store page", () -> { java.util.List<Models.Game> gs = s.games(); if (gs.isEmpty()) Sheet.message(fr, "No games yet."); else launch(d, () -> StorePage.show(ctx, gs.get(0).appid, gs.get(0).name)); });
        pops.put("Window: statistics detail", () -> launch(d, () -> TrendDetail.open(ctx, "steam", 30)));
        pops.put("Window: first badge's details", () -> { java.util.List<Badges.Badge> bl = Badges.all(s, ctx.now(), ctx.tz()); if (bl.isEmpty()) Sheet.message(fr, "No badges."); else launch(d, () -> Dialogs.badgeDetail(ctx, bl.get(0))); });
        final JComboBox<String> popBox = new JComboBox<>(pops.keySet().toArray(new String[0]));
        Look.style(popBox);
        fit(popBox);
        body.add(section("Pop-up cards (" + pops.size() + ")", "Every question, message, list and window the program can show, with pretend data. Nothing is changed or saved; answering does nothing. \"Window\" entries close this one first and open the real screen.",
            popBox, Look.button("Show", true, e -> pops.get((String) popBox.getSelectedItem()).run())));

    }

    /** Hours: adds the playtime up again and explains the Library total. */
    private static void hoursSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JLabel hoursMsg = Look.label(" ", 12, Look.muted, false);
        body.add(section("Hours", "Adds the hours up again from every game and explains why the Library page's total can be lower: that page only adds the games it is showing. Nothing is changed except bad values (negative or missing hours become 0).",
            Look.button("Recalculate hours", true, e -> {
                double all = 0, hidden = 0, noAch = 0, finished = 0, listed = 0;
                int fixed = 0, nAll = 0, nListed = 0;
                java.util.Set<Integer> hid = app.achievementtracker.core.ListHidden.get(s, "steam_hidden");
                boolean showHid = "1".equals(s.pref("steam_show_hidden", "0")), hideNo = "1".equals(s.pref("hide_noach", "0")), hideDone = "1".equals(s.pref("hide_done", "0"));
                for (app.achievementtracker.core.Models.Game g : s.games()) {
                    if (Double.isNaN(g.hours) || Double.isInfinite(g.hours) || g.hours < 0) { g.hours = 0; s.saveGame(g); fixed++; }
                    all += g.hours; nAll++;
                    boolean h = !showHid && hid.contains(g.appid) || showHid && !hid.contains(g.appid);       // the page's hidden-games switch shows only the hidden ones
                    if (h) hidden += g.hours;
                    else if (hideNo && g.total <= 0) noAch += g.hours;
                    else if (hideDone && g.done()) finished += g.hours;
                    else { listed += g.hours; nListed++; }
                }
                double other = app.achievementtracker.core.OtherGames.totalSeconds(s) / 3600.0;
                long total = app.achievementtracker.core.Metrics.compute(s, ctx.now(), ctx.tz()).get("hours");
                ctx.changed();
                java.util.Locale us = java.util.Locale.US;
                StringBuilder sb = new StringBuilder(String.format(us, "All %d Steam games: %.1f h, plus other games %.1f h = %d h (the number badges and challenges use).", nAll, all, other, total));
                sb.append(String.format(us, "  The Library page adds only what it lists: %d games, %.1f h", nListed, listed));
                if (hidden > 0) sb.append(String.format(us, "; left out: hidden games %.1f h", hidden));
                if (noAch > 0) sb.append(String.format(us, "; no-achievement games %.1f h", noAch));
                if (finished > 0) sb.append(String.format(us, "; completed games %.1f h", finished));
                sb.append(".");
                if (fixed > 0) sb.append("  Fixed ").append(fixed).append(" bad value").append(fixed == 1 ? "" : "s").append(".");
                hoursMsg.setText("<html>" + sb + "</html>");
            }), BR, hoursMsg));

    }

    /** Achievement sets: a report to send when a game will not pull its set. */
    private static void setsSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JLabel setMsg = Look.label(" ", 12, Look.muted, false);
        body.add(section("Achievement sets", "If some games will not pull their sets, copy this and send it: it holds what Steam's page looked like for the games that failed.",
            Look.button("Copy sets report", false, e -> {
                String t = app.achievementtracker.core.Sets.diagnostics(s);
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(t), null);
                setMsg.setText("Copied (" + t.length() + " characters).");
            }), BR, setMsg));

    }

    /** Easter eggs: opens each hidden thing without typing its secret. */
    private static void eggsSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JFrame fr = ctx.frame();
        final JLabel eggMsg = Look.label(" ", 12, Look.muted, false);
        body.add(section("Easter eggs", "Opens each hidden thing without typing its secret. This window closes first; open it again from the More menu.",
            Look.button("Space invaders", false, e -> launch(d, () -> Invaders.open(fr, s))),
            Look.button("Page destroyer", false, e -> launch(d, () -> Asteroids.open(fr, s))),
            Look.button("Matrix rain", false, e -> launch(d, () -> Neo.open(fr))),
            Look.button("Brightest Day", false, e -> launch(d, () -> Lantern.open(fr, false))),
            Look.button("Blackest Night", false, e -> launch(d, () -> Lantern.open(fr, true))), BR,
            Look.button("Probe on / off", false, e -> launch(d, () -> Buddy.toggle(fr, s))),
            Look.button("Probe: beeps", false, e -> { Voice.test(s, true); eggMsg.setText("Beeps (skipped while it is still playing)."); }),
            Look.button("Probe: swoop", false, e -> { Voice.test(s, false); eggMsg.setText("Swoop (skipped while it is still playing)."); }), BR,
            eggMsg));

    }

    /** Theme: what the current theme is made of, and a rebuild of the window with it. */
    private static void themeSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JFrame fr = ctx.frame();
        body.add(section("Theme", "What the current theme is made of, and a rebuild of the window with it.",
            Look.button("Theme report", false, e -> {
                Skin k = Look.skin;
                if (k == null) { Sheet.message(fr, "No theme: the built-in look is on."); return; }
                StringBuilder r = new StringBuilder("Theme: " + k.name + " (" + k.id + ")\nStart-up: " + (k.startup.isEmpty() ? "none" : k.startup) + "\nPages: " + k.pages + " (" + k.pageMs + " ms)\nScanlines " + k.scanlines + ", vignette " + k.vignette + ", flicker " + k.flicker + ", roll " + k.roll + "\nBrand cursor: " + k.brandCursor + "\nSounds: " + k.sounds.keySet());
                if (k.problems.isEmpty()) r.append("\n\nNo problems found."); else { r.append("\n\nProblems:"); for (String p : k.problems) r.append("\n- ").append(p); }
                Sheet.message(fr, r.toString());
            }),
            Look.button("Rebuild window", false, e -> { d.dispose(); ctx.restyle(); }),
            Look.button("Animations on / off", false, e -> { boolean off = !"off".equals(System.getProperty("at.animations")); System.setProperty("at.animations", off ? "off" : "on"); msg.setText("Animations are now " + (off ? "OFF" : "ON") + " for this run only" + (Look.animOff() && !off ? " (Accessibility still has them off)" : "") + "."); })));

    }

    /** Memory: a report to send if the program uses more memory than it should. */
    private static void memorySection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JLabel memMsg = Look.label(" ", 12, Look.muted, false);
        body.add(section("Memory", "If the program uses more memory than it should, copy the report below and send it. Free memory lets go of the pictures and asks Java to give memory back.",
            Look.button("Copy memory report", false, e -> {
                String t = Mem.report();
                java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(t), null);
                memMsg.setText("Copied (" + t.length() + " characters).");
            }),
            Look.button("Free memory now", false, e -> memMsg.setText(Mem.trim())), BR, memMsg));

    }

    /** Performance: a small readout of how long the screen takes to draw. */
    private static void performanceSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JFrame fr = ctx.frame();
        body.add(section("Performance", "A small readout in the top corner of the window showing how long the screen thread takes between ticks (a smooth program stays near 16 ms).",
            Look.button("Lag meter on / off", false, e -> launch(d, () -> LagMeter.toggle(fr)))));

    }

    /** Effects and sounds used for real level ups and finished games (the tier comes from the prestige box above). */
    private static void effectsSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg, final JComboBox<String> tiers) {
        body.add(section("Effects and sounds", "The same ones used for real level ups and finished games.",
            Look.button("Confetti + level up", false, e -> { Sfx.play(s, "level"); Confetti.burst(ctx.frame()); }),
            Look.button("Game finished", false, e -> { Sfx.play(s, "finish"); Confetti.burst(ctx.frame()); }), BR,
            Look.button("New unlock ping", false, e -> Sfx.play(s, "ping")),
            Look.button("Prestige sound", false, e -> { final int tr = tiers.getSelectedIndex() + 1; Sfx.prewarm("prestige:" + tr, () -> Sfx.play(s, "prestige:" + tr)); })));

    }

    /** Test sounds: each sound on its own, even when sound is off in Settings. */
    private static void soundsSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JLabel sfxMsg = Look.label(" ", 12, Look.muted, false);
        final String[] tn = {"Bronze", "Silver", "Gold", "Platinum", "Diamond", "Mythic"};
        final java.util.List<String> sfxNames = new java.util.ArrayList<>(), sfxKeys = new java.util.ArrayList<>();
        sfxNames.add("Ping"); sfxKeys.add("ping");
        sfxNames.add("Game finished"); sfxKeys.add("finish");
        sfxNames.add("Level up"); sfxKeys.add("level");
        for (int i = 1; i <= 6; i++) { sfxNames.add("Prestige " + tn[i - 1]); sfxKeys.add("prestige:" + i); }
        final JComboBox<String> sfxBox = new JComboBox<>(sfxNames.toArray(new String[0]));
        Look.style(sfxBox);
        fit(sfxBox);
        body.add(section("Test sounds", "Plays each sound by itself, even if sound is switched off in Settings.",
            sfxBox, Look.button("Play", true, e -> {
                final String k = sfxKeys.get(sfxBox.getSelectedIndex());
                if (k.startsWith("prestige:")) { sfxMsg.setText("Preparing..."); Sfx.prewarm(k, () -> { sfxMsg.setText(" "); Sfx.playNow(k); }); }
                else Sfx.playNow(k);
            }), Look.button("Stop sound", false, e -> Sfx.stop()), BR, sfxMsg));

    }

    /** Test desktop notifications: a real tray pop-up. */
    private static void notificationsSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JLabel nMsg = Look.label(" ", 12, Look.muted, false);
        java.util.List<JComponent> nb = new java.util.ArrayList<>();
        String[][] kinds = {{"Direct message", "New message from Mia", "Are you around for a raid tonight?"}, {"Party message", "Party message", "Mia: ready when you are"},
            {"Party invite", "Party invite", "Mia invited you to the party \"Raid night\""}, {"Friend request", "Friend request", "Mia wants to be your friend"},
            {"Friend online", "Friend online", "Mia is online"}, {"Update finished", "Achievement Tracker", "Update finished: 3 new achievements"}};
        for (int i = 0; i < kinds.length; i++) {
            final String[] k = kinds[i];
            nb.add(Look.button(k[0], false, e -> { String why = ctx.testNotice(k[1], k[2]); nMsg.setText(why.isEmpty() ? "Sent to Windows. Nothing showing? Check Settings > System > Notifications: notifications on, Do not disturb / Focus off." : why); }));
            if (i == 2) nb.add(BR);
        }
        nb.add(BR);
        nb.add(nMsg);
        body.add(section("Test desktop notifications", "Shows a real pop-up from the tray, even if notifications are switched off in Settings.", nb.toArray(new JComponent[0])));

    }

    /** Prestige count: change it and restore the previous count. */
    private static void prestigeCountSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        final JLabel now = Look.label(countText(s), 13, Look.text, true);
        final JButton restore = Look.button("Restore previous count", false, null);
        restore.setEnabled(hasPrevious(s));
        restore.addActionListener(e -> {
            String pp = s.pref("dev_prev_prestige", ""), pb = s.pref("dev_prev_base", "");
            if (pp.isEmpty()) return;
            if (!Sheet.confirm(ctx.frame(), "Put the prestige count back to " + pp + "?", "Developer tools", "Restore")) return;
            backup(s);
            rememberPrestige(s);                                  // pressing it again swaps back
            s.setPref("prestige", pp);
            s.setPref("prestige_base", pb.isEmpty() ? "0" : pb);
            ctx.changed();
            now.setText(countText(s));
            msg.setText("Restored.");
        });
        JComponent countSection = section("Prestige count", "Changes the saved prestige. A backup is taken first, and the count from before the last change (also a real prestige) can be restored.",
            now, BR, Look.button("Prestige +1", false, e -> {
                if (!Sheet.confirm(ctx.frame(), "Add one prestige?", "Developer tools", "Add")) return;
                backup(s);
                rememberPrestige(s);
                Xp.Profile p = Xp.profile(s);
                s.setPref("prestige_base", String.valueOf(p.total));
                s.setPref("prestige", String.valueOf(p.prestige + 1));
                ctx.changed(); now.setText(countText(s)); restore.setEnabled(true); msg.setText("Prestige is now " + (p.prestige + 1) + ".");
            }),
            Look.button("Reset to 0", false, e -> {
                if (!Sheet.confirm(ctx.frame(), "Set prestige back to 0?", "Developer tools", "Reset")) return;
                backup(s);
                rememberPrestige(s);
                s.setPref("prestige", "0"); s.setPref("prestige_base", "0");
                ctx.changed(); now.setText(countText(s)); restore.setEnabled(true); msg.setText("Prestige is now 0.");
            }), restore);
        body.add(countSection);

    }

    /** Diagnostics: version, Java, system and data folder, copied for a bug report. */
    private static void diagnosticsSection(JPanel body, final Ctx ctx, final Store s, final Sheet d, final JLabel msg) {
        body.add(section("Diagnostics", "Version, Java, system and data folder, copied for a bug report.",
            Look.button("Copy", false, e -> {
                String t = "Achievement Tracker " + AppUpdater.current() + "\nJava " + System.getProperty("java.version") + " on " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                    + "\nData: " + (s instanceof FileStore ? ((FileStore) s).backupDir().getParent() : "n/a") + "\nSteam games: " + s.games().size() + "\nTheme: " + (Look.skin == null ? "none" : Look.skin.id) + ", start-up " + (Look.skin == null || Look.skin.startup.isEmpty() ? "none" : Look.skin.startup) + "\nScreens: " + GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices().length + ", window scale " + Look.scale + "\nMemory: " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576 + " MB of " + Runtime.getRuntime().maxMemory() / 1048576 + " MB" + "\nAnimations: " + ("off".equals(System.getProperty("at.animations")) ? "off" : "on");
                try { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(t), null); msg.setText("Copied."); }
                catch (Exception ex) { msg.setText("Could not copy: " + ex.getMessage()); }
            })));

    }


    // ---- the prestige count and its undo ------------------------------------------------------------

    private static String countText(Store s) { return "Now: prestige " + Xp.prestige(s); }

    private static boolean hasPrevious(Store s) { return !s.pref("dev_prev_prestige", "").isEmpty(); }

    /** Remembers the current prestige count so it can be restored. Also called before a real prestige. */
    static void rememberPrestige(Store s) {
        s.setPref("dev_prev_prestige", String.valueOf(Xp.prestige(s)));
        s.setPref("dev_prev_base", s.pref("prestige_base", "0"));
    }

    private static void backup(Store s) {
        try { if (s instanceof FileStore) ((FileStore) s).backup(FileStore.KEEP); } catch (Exception e) { /* carry on */ }
    }

    /** Closes the Developer window, then runs `r` a moment later (the effects draw over the main window). */
    private static void launch(Sheet d, Runnable r) {
        d.dispose();
        javax.swing.Timer t = new javax.swing.Timer(250, e -> r.run());
        t.setRepeats(false);
        t.start();
    }

    private static final JComponent BR = new JPanel();

    /** Makes a drop-down as wide as its longest entry, so no name is cut short. */
    private static void fit(JComboBox<String> box) {
        FontMetrics fm = box.getFontMetrics(box.getFont());
        int w = 0;
        for (int i = 0; i < box.getItemCount(); i++) w = Math.max(w, fm.stringWidth(box.getItemAt(i)));
        box.setPreferredSize(new Dimension(w + Math.round(70 * Look.scale), Math.round(36 * Look.scale)));
    }

    private static JComponent section(String title, String hint, JComponent... controls) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBackground(Look.c(Look.card));
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Look.c(Look.line)), BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JLabel t = Look.label(title, 15, Look.text, true);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JComponent h = Look.wrapped(hint, 12, Look.muted);
        h.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(t); top.add(Box.createVerticalStrut(2)); top.add(h);
        p.add(top, BorderLayout.NORTH);
        JPanel rows = new JPanel();
        rows.setOpaque(false);
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        JPanel row = null;
        for (JComponent c : controls) {                      // BR starts a new line of buttons
            if (row == null || c == BR) { row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4)); row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT); rows.add(row); if (c == BR) continue; }
            row.add(c);
        }
        p.add(rows, BorderLayout.CENTER);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        wrap.add(p);
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, wrap.getPreferredSize().height + 40));
        return wrap;
    }
}
