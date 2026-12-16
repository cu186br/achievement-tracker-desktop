package app.achievementtracker.desktop;

import app.achievementtracker.core.Alerts;
import app.achievementtracker.core.ApiException;
import app.achievementtracker.core.Challenges;
import app.achievementtracker.core.Discord;
import app.achievementtracker.core.GridData;
import app.achievementtracker.core.Models.BuyItem;
import app.achievementtracker.core.Models.Game;
import app.achievementtracker.core.Models.Missing;
import app.achievementtracker.core.Models.RetroGame;
import app.achievementtracker.core.SteamClient;
import app.achievementtracker.core.Store;
import app.achievementtracker.core.ThemeMath;
import app.achievementtracker.core.Wishlist;
import app.achievementtracker.core.Xp;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** The desktop program: your games as spreadsheet-style tables with no row limit, plus level, badges, challenges and statistics. */
public final class DesktopApp implements Ctx {
    private static final String[] STATUSES = {"Auto", "Backlog", "Active", "Idle", "Completed"};
    private static final String[] FILTERS = {"All", "Active", "Idle", "Backlog", "Completed"};
    /** The sidebar: Library and Social each hold several pages, switched by buttons at the top of the page. */
    static final String[][] NAV = {{"profile", "Profile"}, {"extras", "Highlights"}, {"goals", "Goals"}, {"levels", "Levels"}, {"stats", "Statistics"}, {"library", "Library"}, {"other", "Other games"}, {"cards", "Trading cards"}, {"social", "Social"}, {"settings", "Settings"}};
    private static final String[][] GROUPS = {{"library", "steam", "Steam", "retro", "RetroAchievements", "buy", "To buy", "favs", "Favourites"}, {"social", "friends", "Friends", "chat", "Chat"}};

    /** The sidebar button a page belongs under (the page itself when it is not in a group). */
    private static String navOf(String pageId) {
        for (String[] g : GROUPS) for (int i = 1; i < g.length; i += 2) if (g[i].equals(pageId)) return g[0];
        return pageId;
    }

    /** What a sidebar button opens: for a group, the page last used in it. */
    private String resolve(String navId) {
        for (String[] g : GROUPS) if (g[0].equals(navId)) {
            String last = store.pref("grp_" + navId, g[1]);
            for (int i = 1; i < g.length; i += 2) if (g[i].equals(last)) return last;
            return g[1];
        }
        return navId;
    }

    private static final String[][] PAGES = {{"profile", "Profile"}, {"extras", "Highlights"}, {"goals", "Goals"}, {"levels", "Levels"}, {"stats", "Statistics"}, {"steam", "Steam"}, {"retro", "RetroAchievements"}, {"other", "Other games"}, {"favs", "Favourites"}, {"buy", "To buy"}, {"cards", "Trading cards"}, {"friends", "Friends"}, {"chat", "Chat"}, {"settings", "Settings"}};

    private FileStore store;
    private JFrame frame;
    private Pages content;
    private final CardPage[] favPages = new CardPage[2];      // favourites: Steam, RetroAchievements
    private JPanel favsHost;
    private CardLayout favsCards;
    private JPanel favTabs;
    private final Grid[] panels = new Grid[3];     // steam (cards), retro (table), buy (cards)
    private ProfilePanel profile;
    private StatsPanel stats;
    private LevelsPanel levels;
    private OtherPanel other;
    private FriendsPanel friends;
    private ChatPanel chat;
    private Hub hub;
    private HighlightsPanel highlights;
    private GoalsPanel goals;
    private CardsHubPanel cardsHub;
    private SettingsPanel settingsPage;
    private Look.Nav[] navs;
    private JLabel title, statusBar;
    private JPanel chipHost;
    private JTextField search;
    private JComboBox<String> statusFilter;
    private JButton updateBtn;
    private JPanel miniHost;
    private JButton importBtn;
    private JLabel searchLabel;
    private JPanel buyBar;
    private String page = "profile";
    private volatile boolean busy;
    private javax.swing.Timer autoTimer, saveTimer;
    private TrayIcon tray;
    private volatile boolean fresh;          // the tray icon was only just made: Windows drops a pop-up sent in the same instant
    private String busyText = "";
    private String lastSearch = "";

    public static void main(String[] args) throws Exception {
        // Windows' graphics acceleration can leave pictures behind ("bleeding") when rounded, scrolled cards are drawn; plain drawing is plenty fast here.
        if (!"on".equals(System.getProperty("at.gpu"))) { System.setProperty("sun.java2d.d3d", "false"); System.setProperty("sun.java2d.noddraw", "true"); }
        final Path file = args.length > 0 ? Paths.get(args[0]) : Paths.get(System.getProperty("user.home"), ".achievement-tracker", "data.json");
        Mem.tune();
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeLater(() -> {
            try { Splash.play(() -> { try { new DesktopApp().start(file); } catch (Throwable e) { startupFailed(file, e); } }); }
            catch (Throwable e) { startupFailed(file, e); }
        });
    }

    /** Start-up could not finish: say so where it can be seen, and keep a note of what happened. */
    private static void startupFailed(Path file, Throwable e) {
        Splash.close();
        String text = "Could not start Achievement Tracker (" + file + "):\n" + e;
        try {
            java.io.StringWriter sw = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(sw));
            Path log = file.toAbsolutePath().getParent().resolve("startup-error.txt");
            Files.write(log, (java.time.LocalDateTime.now() + "\n" + sw).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            text += "\n\nDetails were saved to " + log;
        } catch (Throwable x) { /* the message below is enough */ }
        JOptionPane.showMessageDialog(null, text, "Achievement Tracker", JOptionPane.ERROR_MESSAGE);
    }

    // ---- Ctx ------------------------------------------------------------------------------------

    @Override public Store store() { return store; }
    @Override public void updateNow() { if (!busy) startUpdate(false); else say("An update is already running."); }
    @Override public JFrame frame() { return frame; }
    @Override public long now() { return System.currentTimeMillis(); }
    @Override public long tz() { return java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()); }

    @Override public void changed() {
        flush();
        if (profile != null) profile.rebuild();
        if (stats != null) stats.rebuild();
        if (levels != null) levels.rebuild();
        if (other != null) other.rebuild();
        if (highlights != null) highlights.rebuild();
        if (goals != null) goals.rebuild();
        if (cardsHub != null) cardsHub.rebuild();
        refresh();
        showTotals();                                           // the totals along the bottom (hours, games...) follow every change
        if (Look.skin != null && Look.skin.background != null && content != null) SwingUtilities.invokeLater(() -> Look.seeThrough(content));
    }

    @Override public void restyle() {
        flush();
        if (settingsPage != null && "settings".equals(page)) settingsPage.remember();
        String p = page;
        String q = search == null ? "" : search.getText();
        Dimension size = frame.getSize();
        Point loc = frame.getLocation();
        build();
        frame.setSize(size);
        frame.setLocation(loc);
        search.setText(q);
        show(p, false);
        frame.revalidate();
        frame.repaint();
        SwingUtilities.invokeLater(() -> frame.getRootPane().requestFocusInWindow());     // a rebuilt window must not leave the cursor in a text box, or the secret key sequences are ignored
    }

    // ---- start-up -------------------------------------------------------------------------------

    /** No data file but there are backups (it was lost or deleted): offer the newest one instead of starting from the setup card. */
    private static void offerBackup(Path file) {
        try {
            if (Files.exists(file) || Files.exists(file.resolveSibling(file.getFileName() + ".tmp"))) return;
            Path dir = file.toAbsolutePath().getParent().resolve("backups");
            if (!Files.isDirectory(dir)) return;
            Path newest = null;
            try (java.util.stream.Stream<Path> st = Files.list(dir)) {
                for (Path p : (Iterable<Path>) st.filter(x -> x.getFileName().toString().endsWith(".json") && x.toFile().length() > 0)::iterator)
                    if (newest == null || p.getFileName().toString().compareTo(newest.getFileName().toString()) > 0) newest = p;
            }
            if (newest == null) return;
            Splash.close();
            String when = newest.getFileName().toString().replace("data-", "").replace(".json", "").replaceAll("-\\d{3}$", "").replace('_', ' ');
            int a = JOptionPane.showConfirmDialog(null, "No data file was found, but there is a backup from " + when + ".\n\nRestore it? (No starts fresh with the setup card.)", "Achievement Tracker", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (a == JOptionPane.YES_OPTION) Files.copy(newest, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) { /* start normally */ }
    }

    /** Opens the data file and starts the program: loads the settings, builds the window, then starts the background timers (library watch, Discord, update checks). */
    private void start(Path file) throws Exception {
        file0 = file;
        offerBackup(file);
        store = new FileStore(file);
        Skins.dir = file.toAbsolutePath().getParent().resolve("themes");
        store.prune(FileStore.KEEP);          // only the newest backups are kept
        final String recovered = store.recoveryNote;
        if (!recovered.isEmpty()) SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(frame, recovered, "Achievement Tracker", JOptionPane.INFORMATION_MESSAGE));
        hub = new Hub(store);
        Chooser.store = store;
        frame = new JFrame("Achievement Tracker");
        java.util.List<java.awt.Image> icons = new java.util.ArrayList<>();
        for (int n : new int[]{16, 32, 48, 64, 128, 256}) {
            try (java.io.InputStream in = DesktopApp.class.getResourceAsStream("/icon" + n + ".png")) { if (in != null) icons.add(javax.imageio.ImageIO.read(in)); } catch (Exception e) { /* the default icon is fine */ }
        }
        if (!icons.isEmpty()) frame.setIconImages(icons);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                if ("0".equals(store.pref("tray_on", "1")) || !ensureTray()) { quit(); return; }
                if (!"0".equals(store.pref("close_ask", "1"))) {
                    int c = Sheet.closeChoice(frame);
                    if (c == 0) return;
                    if (c >= 10) { store.setPref("close_ask", "0"); store.setPref("tray_on", c % 10 == 1 ? "1" : "0"); }
                    if (c % 10 == 2) { quit(); return; }
                }
                flush();
                frame.setVisible(false);
                Mem.trim();                                           // in the tray nothing is drawn, so the pictures can go
                if (!"1".equals(store.pref("tray_told", ""))) {
                    store.setPref("tray_told", "1");
                    tray.displayMessage("Achievement Tracker is still running", "It keeps updating from the system tray. Click the icon to open it, or right-click it to quit.", TrayIcon.MessageType.INFO);
                }
            }
        });
        build();
        frame.getContentPane().setBackground(Look.c(Look.bg));
        frame.addComponentListener(new java.awt.event.ComponentAdapter() {      // resizing or maximising can leave old pixels behind: redraw everything
            @Override public void componentResized(java.awt.event.ComponentEvent e) { javax.swing.SwingUtilities.invokeLater(() -> frame.getRootPane().repaint()); }
        });
        frame.setSize(1240, 780);
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        frame.setMinimumSize(new Dimension(900, 560));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        saveTimer = new javax.swing.Timer(5000, e -> { Thread t = new Thread(this::flush, "save"); t.setDaemon(true); t.start(); });
        saveTimer.start();
        scheduleAuto();
        shortcuts();
        installResizeEdges();
        EasterEgg.install(frame, store());
        if (!Look.animOff()) {
            String su = Overture.chosen(store);
            if ("boot".equals(su)) BootScreen.play(frame, store);
            else if (!su.isEmpty()) Overture.play(frame, store);
        }
        dailyBackup();
        scheduleAppUpdateCheck();
        startWatcher();
        startHub();
        DevAccess.lookUp(store, () -> { if (DevAccess.idAllowed(store)) restyle(); });
        if (Updater.steamSet(store) && store.pref("steam_avatar", "").isEmpty()) {        // fetch the Steam picture and name on startup, not only during an update
            Thread av = new Thread(() -> {
                if (!Updater.refreshProfile(store).isEmpty()) return;
                SwingUtilities.invokeLater(() -> { shareNow(); changed(); });
            }, "steam-avatar");
            av.setDaemon(true);
            av.start();
        }
        Sfx.setVolume(store);
        javax.swing.Timer news = new javax.swing.Timer(4500, e -> whatsNew(false));      // after the start-up animation has finished
        news.setRepeats(false);
        news.start();
        if (!Updater.steamSet(store) && !Updater.retroSet(store)) { if (!"1".equals(store.pref("wizard_skipped", ""))) SwingUtilities.invokeLater(this::firstRun); else settings(); }
    }

    // ---- what is new ----------------------------------------------------------------------------

    /** The changelog that travels inside the program, so this works with no internet. Empty when it is missing. */
    private static String bundledChangelog() {
        try (java.io.InputStream in = DesktopApp.class.getResourceAsStream("/CHANGELOG.md")) {
            return in == null ? "" : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) { return ""; }
    }

    /**
     * Once after the program has been updated: a card listing what changed since the version last seen. A first start only records the
     * version. `force` (the Developer tools preview) shows the newest entries whatever was seen, and records nothing.
     */
    @Override public void whatsNew(boolean force) {
        final String cur = AppUpdater.current();
        String seen0 = store.pref("seen_version", "");
        if (seen0.isEmpty() && (Updater.steamSet(store) || Updater.retroSet(store) || !store.games().isEmpty())) seen0 = "1.63.11";      // an existing copy from before this card existed
        final String seen = seen0;
        if (!force) {
            store.setPref("seen_version", cur);
            if (Tour.active || seen.isEmpty() || seen.equals(cur) || "0".equals(store.pref("whatsnew_on", "1")) || !frame.isVisible()) return;
        }
        java.util.List<String> lines = app.achievementtracker.core.AppUpdate.missed(bundledChangelog(), force ? "0.0.0" : seen, cur);
        if (force && lines.size() > 3) lines = new java.util.ArrayList<>(lines.subList(0, 3));
        if (lines.isEmpty()) { if (force) Sheet.message(frame, "No changelog is bundled in this copy."); return; }
        if (lines.size() > 12) lines = new java.util.ArrayList<>(lines.subList(0, 12));
        Sheet.list(frame, "What's new in " + cur, lines.size() == 1 ? "Here is what changed in this version." : "Here is what changed since the version you had before.", lines);
    }

    /** First visible component under the window that fits (used by the tour to point at things by their text). */
    private Component findShowing(Component root, java.util.function.Predicate<Component> p) {
        if (root == null || !root.isShowing()) return null;
        if (p.test(root)) return root;
        if (root instanceof Container) for (Component c : ((Container) root).getComponents()) { Component f = findShowing(c, p); if (f != null) return f; }
        return null;
    }

    private Component buttonNamed(String text) {
        return findShowing(frame.getContentPane(), c -> c instanceof AbstractButton && !(c instanceof JCheckBox) && text.equals(((AbstractButton) c).getText()));
    }

    /** The card whose heading reads `title` (a settings tile, say). */
    private Component cardTitled(String title) {
        Component l = findShowing(frame.getContentPane(), c -> c instanceof JLabel && title.equals(((JLabel) c).getText()));
        for (Component c = l; c != null; c = c.getParent()) if (c instanceof Look.Card) return c;
        return l;
    }

    private Component comboStarting(String prefix) {
        return findShowing(frame.getContentPane(), c -> c instanceof JComboBox && String.valueOf(((JComboBox<?>) c).getSelectedItem()).startsWith(prefix));
    }

    private static void openUrl(String url) {
        try { java.awt.Desktop.getDesktop().browse(new java.net.URI(url)); } catch (Exception e) { /* no browser here */ }
    }

    private static final String FRIENDS_GUIDE = "https://github.com/cu186br/achievement-tracker-desktop/blob/main/docs/friends-server.md";

    /** The guided tour: dims the window and points at one part of the program at a time. */
    @Override public void tour() {
        if (frame == null || !frame.isVisible()) return;
        final java.util.List<Tour.Step> st = new java.util.ArrayList<>();
        final Runnable profile = () -> show(resolve("profile"), false);
        final Runnable extras = () -> show(resolve("extras"), false);
        final Runnable lib = () -> show("steam", false);
        final Runnable buy = () -> show("buy", false);
        final Runnable favs = () -> {                                   // the tab that has favourites in it, so the page is not empty
            int ns = app.achievementtracker.core.Favourites.keys(store, "steam").size(), nr = app.achievementtracker.core.Favourites.keys(store, "retro").size();
            if (ns > 0 || nr > 0) store.setPref("fav_tab", ns > 0 ? "steam" : "retro");
            show("favs", false);
            showFavTab();
        };
        final Runnable social = () -> show(resolve("social"), false);
        final Runnable home = () -> { show("settings", false); if (settingsPage != null) settingsPage.showHome(); };
        st.add(new Tour.Step("Welcome", "This tour points at each part of the program, one at a time: the pages, how to arrange your cards, your library and wishlist, goals, friends and every group of settings. Use Next and Back, the arrow keys, or press Esc to leave. You can start it again from Settings whenever you like.", profile, null));
        st.add(new Tour.Step("The menu", "Every page lives here. Drag a button up or down to reorder them. Your level is always shown at the bottom.", profile, () -> radial != null ? radial : navBox, "Try it: click a page in the menu to open it. Next goes on with the tour."));
        st.add(new Tour.Step("Profile", "Your player card with your level, XP bar and badges, and below it cards you arrange yourself: recently played, challenges, showcase, badges and goals.", profile, () -> content));
        st.add(new Tour.Step("Customising your cards", "Drag a card by its title to move it, and pull any edge or corner to resize it. Cards snap to the page edges and to each other and never overlap. Right-click a card to hide it or reset it.", profile, () -> content, "Try it: drag a card somewhere new. Reset layout puts everything back."));
        st.add(new Tour.Step("Manage cards", "Switch cards on and off here. A card you turn back on appears below the others. You can also add empty spacer cards to leave gaps wherever you want them.", profile, () -> buttonNamed("Manage cards"), "Try it: open Manage cards, switch a card off and on again."));
        st.add(new Tour.Step("Layouts", "Pick Standard, Stacked or Showcase on top to arrange all the cards in one go. Reset layout returns to the standard arrangement.", profile, () -> comboStarting("Layout"), "Try it: open the list to see the layouts. Picking one rearranges your cards, so you can leave it alone."));
        st.add(new Tour.Step("Highlights", "This week at a glance, what to finish next, the rarest achievements to chase and a timeline of your latest unlocks.", extras, () -> content));
        st.add(new Tour.Step("Setting a goal", "Goals are targets such as 5,000 achievements or 20 games finished. Each one gets a progress bar and counts toward your challenges. They have a page of their own in the menu.", () -> show(resolve("goals"), false), () -> buttonNamed("Add a goal"), "Try it: click Add a goal, pick a target and save it."));
        st.add(new Tour.Step("Levels", "How XP is earned, the road from level 1 to 100 with titles and emblems, every badge, and Prestige for when you reach the top.", () -> show(resolve("levels"), false), () -> content));
        st.add(new Tour.Step("Statistics", "Totals, a daily activity heat map, backlog bars and charts that grow from daily snapshots. Click a chart for a detailed graph.", () -> show(resolve("stats"), false), () -> content));
        st.add(new Tour.Step("Library", "Every game from your Steam account as a banner card (or a list row). Open a game for its achievements, sets, guides and notes. Right-click a game for more.", lib, () -> content));
        st.add(new Tour.Step("Switching between tabs", "The Library has four tabs: Steam, RetroAchievements, To buy and Favourites. Each one is its own list with its own search and sorting.", lib, () -> groupBar, "Try it: click each tab, then come back to Steam."));
        st.add(new Tour.Step("Search", "Type here to find a game by name. Accents are ignored, so a plain e finds an e with an accent.", lib, () -> search, "Try it: type part of a game name and the list narrows as you type."));
        st.add(new Tour.Step("Status filter", "Show only the games in one backlog state: playing, backlog, finished and so on.", lib, () -> statusFilter, "Try it: open the list and pick a state, then choose All again."));
        st.add(new Tour.Step("Update now", "Fetches your latest achievements, hours and prices. This button only appears when something is waiting to be updated (it is shown here for the tour). The program also updates by itself on the schedule you set in Settings.", () -> { lib.run(); if (updateBtn != null) { updateBtn.setVisible(true); if (updateBtn.getParent() != null) { updateBtn.getParent().revalidate(); updateBtn.getParent().repaint(); } } }, () -> updateBtn));
        st.add(new Tour.Step("Import library", "Reads the games on your Steam account (it needs your Steam ID and key from Settings, Accounts) and adds any that are new, so they are tracked with the rest. Games from other stores are added by hand on the Other games page.", lib, () -> importBtn));
        st.add(new Tour.Step("To buy and your wishlist", "The To buy tab is your shopping list, with prices for your store country. The Update wishlist button fills it from your Steam wishlist: new games are added, games you already own are skipped, and games that left your wishlist are offered for removal.", buy, () -> content));
        st.add(new Tour.Step("The More menu", "The More button at the top right holds Import Steam wishlist, Import Steam library, Import RetroAchievements Want to Play, Appearance, full screen and other extras.", buy, () -> buttonNamed("More")));
        st.add(new Tour.Step("Favourites", "Right-click any game on the Steam or RetroAchievements tab and choose Add to favourites. Your favourites collect here, one list for each.", favs, () -> content));
        st.add(new Tour.Step("Other games", "Games and platforms outside Steam, with their own hours and progress. The program can count the hours itself while the game runs.", () -> show(resolve("other"), false), () -> content));
        st.add(new Tour.Step("Friends", "Your friend code, who you share with and who is playing. Send a request by typing a friend's code. You choose what to share: overview, badges, goals, showcase and what you are playing.", social, () -> content));
        st.add(new Tour.Step("Your own friends server", "Friends need a server that someone runs. You can run one yourself with Docker and give the address to the people you play with. The guide covers the setup, the address and keeping it safe. Nothing connects until you enter an address.", social, () -> content).button("Open the setup guide", () -> openUrl(FRIENDS_GUIDE)));
        st.add(new Tour.Step("Status messages", "Messages about updates, imports and problems appear in the card at the bottom left. Click the card to open the list of recent messages with their times.", profile, () -> statusBar, "Try it: click the message card."));
        st.add(new Tour.Step("Settings", "Everything is grouped into cards. These next steps give a quick look at each one. Changes only take effect when you apply them.", home, () -> content));
        st.add(new Tour.Step("Accounts", "Your Steam ID and API key, your RetroAchievements name and key, and the store country used for prices.", home, () -> cardTitled("Accounts")));
        st.add(new Tour.Step("Appearance", "Themes and your own colour presets, text and card size, animations, the profile look and the backlog status colours.", home, () -> cardTitled("Appearance")));
        st.add(new Tour.Step("Accessibility", "A colour-blind palette, a reading font, a switch that turns off every animation, and the choice of the system mouse pointers.", home, () -> cardTitled("Accessibility")));
        st.add(new Tour.Step("Sound and notifications", "Sounds, confetti and desktop pop-ups for unlocks and finished games.", home, () -> cardTitled("Sound and notifications")));
        st.add(new Tour.Step("Updating", "Automatic updates of your data, idle games, and running in the tray so updates carry on while the window is closed.", home, () -> cardTitled("Updating")));
        st.add(new Tour.Step("Discord", "The webhook that posts to a Discord channel, role mentions, how the posts look and which kinds of post are sent.", home, () -> cardTitled("Discord")));
        st.add(new Tour.Step("Backup and restore", "A copy of your data is saved once a day and the newest five are kept. Save a copy yourself, or go back to an earlier one. The program restarts after a restore.", home, () -> cardTitled("Backup and restore")));
        st.add(new Tour.Step("About and help", "Your version, checking for and installing updates, keyboard shortcuts, and this tour.", home, () -> cardTitled("About and help")));
        st.add(new Tour.Step("That is everything", "You are ready to go. Start the tour again any time from Settings, About and help, and find the full guide in the docs folder on GitHub.", profile, null).button("Open the documentation", () -> openUrl("https://github.com/cu186br/achievement-tracker-desktop/tree/main/docs")));
        final String startPage = page;                                  // the tour moves around: put the page and the remembered tabs back afterwards
        final String[] keep = {"grp_library", "grp_social", "fav_tab"};
        final String[] was = new String[keep.length];
        for (int i = 0; i < keep.length; i++) was[i] = store.pref(keep[i], "");
        Tour.start(frame, st, () -> { if (search != null && !search.getText().isEmpty()) search.setText(""); if (statusFilter != null && statusFilter.getItemCount() > 0 && statusFilter.getSelectedIndex() != 0) statusFilter.setSelectedIndex(0); }, () -> {
            for (int i = 0; i < keep.length; i++) store.setPref(keep[i], was[i]);
            show(startPage, false);
            if (favTabs != null) showFavTab();
            store.setPref("tour_seen", "1"); if (updateBtn != null) { updateBtn.setVisible(busy || libraryNew); if (updateBtn.getParent() != null) { updateBtn.getParent().revalidate(); updateBtn.getParent().repaint(); } } });
    }

    /** The first time the program is opened the tour starts by itself, once the set-up card is gone (filled in or skipped). */
    private void autoTour() {
        if ("1".equals(store.pref("tour_seen", ""))) return;
        javax.swing.Timer t = new javax.swing.Timer(600, e -> { if (!Sheet.any() && !"1".equals(store.pref("tour_seen", ""))) tour(); });
        t.setRepeats(false);
        t.start();
    }

    // ---- playtime of games outside Steam ------------------------------------------------------------

    private long lastWatch;
    private javax.swing.Timer watcher, presenceTimer;
    private final long startedSec = System.currentTimeMillis() / 1000;

    /** Keeps Discord Rich Presence in step with the settings and with what you are doing. */
    /** True when the person turned on "Use my own Discord application" (or had set an Application ID before that switch existed). */
    private boolean ownApp() { return "1".equals(store.pref("rpc_own", store.pref("rpc_client", "").trim().isEmpty() ? "0" : "1")); }

    /** Sends what the person is doing to Discord (the game being played, or the page they are on) once the connection is up; does nothing when Discord presence is switched off. */
    private void presenceTick() {
        boolean on = "1".equals(store.pref("rpc_on", "1"));
        Presence.Activity a = null;
        if (on) {
            a = new Presence.Activity();
            a.startSec = startedSec;
            a.largeImage = ownApp() ? store.pref("rpc_img", Presence.DEFAULT_IMAGE).trim() : Presence.DEFAULT_IMAGE;
            Xp.Profile p = Xp.profile(store);
            long[] snap = snapshot();
            String game = null;
            if ("1".equals(store.pref("rpc_game", "1"))) {
                for (app.achievementtracker.core.OtherGames.Entry e : app.achievementtracker.core.OtherGames.all(store)) if (OtherPanel.playing.contains(e.id)) { game = e.name; break; }
            }
            String lvl = (p.prestige > 0 ? "\u2605" + p.prestige + " " : "") + "Level " + p.level + " \u00b7 " + Xp.title(p.level);
            String tot = snap[0] + " achievements \u00b7 " + snap[1] + " games finished";
            boolean showLevel = !"0".equals(store.pref("rpc_level", "1")), showTotals = !"0".equals(store.pref("rpc_totals", "1"));
            a.details = game != null ? "Playing " + game : showLevel ? lvl : showTotals ? tot : "Tracking achievements";
            a.state = game != null ? (showLevel ? lvl : showTotals ? tot : null) : showLevel && showTotals ? tot : null;
        }
        Presence.get().configure(on, ownApp() ? store.pref("rpc_client", "").trim() : "", a);
    }


    /** Every 20 seconds: which programs are running? Games on the Other games page that are among them get the time added. */
    private void startWatcher() {
        if (watcher != null) return;
        presenceTimer = new javax.swing.Timer(5000, e -> presenceTick());
        presenceTimer.setInitialDelay(3000);
        presenceTimer.start();
        watcher = new javax.swing.Timer(20000, e -> watchTick());
        watcher.start();
        nowTimer = new javax.swing.Timer(10000, e -> nowTick());
        nowTimer.setInitialDelay(4000);
        nowTimer.start();
    }

    /** Asks for an AppID (or a store link) and adds that game, marked Shared when you do not own it. For games from Family Sharing. */
    private void addByAppId() {
        String t = Sheet.ask(frame, "Add a game by AppID", "Type the game's AppID, or paste its Steam store link. A game you do not own (one shared with you by family) is marked Shared.", "", "Add");
        if (t == null || t.trim().isEmpty()) return;
        final int id = app.achievementtracker.core.Shared.parseAppId(t);
        if (id <= 0) { Sheet.message(frame, "That is not an AppID. It is the number in the game's store link, for example 440 for store.steampowered.com/app/440."); return; }
        if (store.pref("key", "").isEmpty() || store.pref("steam", "").isEmpty()) { Sheet.message(frame, "Enter your Steam key and ID in Settings first."); return; }
        notice("Adding the game...", null);
        new Thread(() -> {
            String msg;
            try {
                String name = new app.achievementtracker.core.Tracker(new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", "")), store).addByAppId(id, System.currentTimeMillis());
                msg = "Added " + name + (app.achievementtracker.core.Shared.is(store, id) ? " (Shared). Press Update to read its achievements." : ". Press Update to read its achievements.");
            } catch (Exception ex) { msg = "Could not add it: " + ex.getMessage(); }
            final String m = msg;
            SwingUtilities.invokeLater(() -> { changed(); notice(m, null); });
        }, "add-appid").start();
    }

    private javax.swing.Timer nowTimer;
    private long lastNow, lastApi;
    private volatile boolean nowBusy;

    /** Every ten seconds: which Steam game is running? Steam's own record on this computer first (instant), then the Web API (up to a minute behind). */
    private void nowTick() {
        if (store == null || nowBusy) return;
        nowBusy = true;
        final boolean tryApi = System.currentTimeMillis() - lastApi > 55_000 && !store.pref("key", "").isEmpty() && !store.pref("steam", "").isEmpty();
        Thread t = new Thread(() -> {
            int id = -1;
            String name = "";
            try {
                if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) {
                    Process p = new ProcessBuilder("reg", "query", "HKCU\\Software\\Valve\\Steam", "/v", "RunningAppID").redirectErrorStream(true).start();
                    String out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                    p.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                    if (app.achievementtracker.core.NowPlaying.registryHasValue(out)) id = app.achievementtracker.core.NowPlaying.parseRegistry(out);
                } else if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux")) {
                    String home = System.getProperty("user.home");
                    for (String rel : new String[]{".steam/registry.vdf", ".var/app/com.valvesoftware.Steam/.steam/registry.vdf", ".local/share/Steam/registry.vdf"}) {
                        java.io.File f = new java.io.File(home, rel);
                        if (!f.isFile()) continue;
                        int v = app.achievementtracker.core.NowPlaying.parseVdf(new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8));
                        if (v >= 0) { id = v; break; }
                    }
                }
            } catch (Exception ex) { /* no registry: the Web API is used instead */ }
            if (id < 0 && tryApi) {
                try {
                    Object[] g = new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", "")).currentGame();
                    id = g == null ? 0 : (Integer) g[0];
                    name = g == null ? "" : (String) g[1];
                    lastApi = System.currentTimeMillis();
                } catch (Exception ex) { lastApi = System.currentTimeMillis(); }
            }
            if (id > 0 && name.isEmpty() && store.game(id) == null && app.achievementtracker.core.NowPlaying.learned(store, id).isEmpty())
                app.achievementtracker.core.NowPlaying.learn(store, id, lookUpName(id));   // not in your list (family sharing, a free game): ask Steam what it is called
            final int found = id;
            final String nm = name;
            SwingUtilities.invokeLater(() -> {
                nowBusy = false;
                if (found < 0) return;                         // nothing to go by this time: keep what was known
                long ms = System.currentTimeMillis();
                long elapsed = lastNow == 0 ? 10 : Math.max(0, Math.min(60, (ms - lastNow) / 1000));
                lastNow = ms;
                if (app.achievementtracker.core.NowPlaying.tick(store, found, nm, elapsed, ms / 1000)) {
                    shareNow();
                    for (CardPage gp : cardPages()) gp.cards.repaint();
                    if (profile != null) profile.rebuild();
                }
            });
        }, "now-playing");
        t.setDaemon(true);
        t.start();
    }

    /** The name of a game that is not in your list: Steam's own install file on this computer first, then the public store page. "" if neither knows. */
    private String lookUpName(int id) {
        try {
            java.util.List<java.io.File> dirs = new java.util.ArrayList<>();
            String home = System.getProperty("user.home");
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            if (os.contains("win")) {
                for (String pf : new String[]{"C:\\Program Files (x86)\\Steam", "C:\\Program Files\\Steam"}) dirs.add(new java.io.File(pf, "steamapps"));
                try {
                    Process p = new ProcessBuilder("reg", "query", "HKCU\\Software\\Valve\\Steam", "/v", "SteamPath").redirectErrorStream(true).start();
                    String out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                    p.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("SteamPath\\s+REG_SZ\\s+(.+)").matcher(out);
                    if (m.find()) dirs.add(new java.io.File(m.group(1).trim(), "steamapps"));
                } catch (Exception ex) { /* the usual folders are tried anyway */ }
            } else {
                for (String rel : new String[]{".steam/steam/steamapps", ".local/share/Steam/steamapps", ".var/app/com.valvesoftware.Steam/.local/share/Steam/steamapps"}) dirs.add(new java.io.File(home, rel));
            }
            java.util.List<java.io.File> more = new java.util.ArrayList<>();
            for (java.io.File d : dirs) {                      // other library folders Steam knows about
                java.io.File lf = new java.io.File(d, "libraryfolders.vdf");
                if (!lf.isFile()) continue;
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"path\"\\s+\"([^\"]+)\"").matcher(new String(java.nio.file.Files.readAllBytes(lf.toPath()), java.nio.charset.StandardCharsets.UTF_8));
                while (m.find()) more.add(new java.io.File(m.group(1).replace("\\\\", "\\"), "steamapps"));
            }
            dirs.addAll(more);
            for (java.io.File d : dirs) {
                java.io.File mf = new java.io.File(d, "appmanifest_" + id + ".acf");
                if (!mf.isFile()) continue;
                String n = app.achievementtracker.core.NowPlaying.parseManifestName(new String(java.nio.file.Files.readAllBytes(mf.toPath()), java.nio.charset.StandardCharsets.UTF_8));
                if (!n.isEmpty()) return n;
            }
        } catch (Exception ex) { /* fall through to the store */ }
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL("https://store.steampowered.com/api/appdetails?appids=" + id + "&filters=basic").openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "AchievementTracker-Desktop/1.0");
            if (c.getResponseCode() == 200) {
                try (java.io.InputStream in = c.getInputStream()) { return app.achievementtracker.core.NowPlaying.parseStoreName(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), id); }
            }
        } catch (Exception ex) { /* offline: the number is shown until it works */ }
        return "";
    }

    private void watchTick() {
        if (store == null) return;
        boolean any = false;
        for (app.achievementtracker.core.OtherGames.Entry x : app.achievementtracker.core.OtherGames.all(store)) if (!x.exe.isEmpty()) any = true;
        if (!any) { lastWatch = 0; if (!OtherPanel.playing.isEmpty()) { OtherPanel.playing = java.util.Collections.emptySet(); if (other != null) other.rebuild(); } return; }
        Thread t = new Thread(() -> {
            java.util.List<String> names = new java.util.ArrayList<>();
            try { ProcessHandle.allProcesses().forEach(ph -> ph.info().command().ifPresent(names::add)); } catch (RuntimeException ex) { /* some systems hide other programs */ }
            SwingUtilities.invokeLater(() -> watchApply(names));
        }, "watch");
        t.setDaemon(true);
        t.start();
    }

    /** Takes the list of running programs, adds the elapsed play time to the matching "other games" and refreshes the page only when something started or stopped. */
    private void watchApply(java.util.List<String> names) {
        long nowMs = now();
        long elapsed = lastWatch == 0 ? 20 : Math.max(0, Math.min(60, (nowMs - lastWatch) / 1000));
        lastWatch = nowMs;
        java.util.Set<String> pl = app.achievementtracker.core.OtherGames.tick(store, names, elapsed, nowMs / 1000);
        boolean stateChanged = !pl.equals(OtherPanel.playing);
        OtherPanel.playing = pl;
        if (!pl.isEmpty()) {
            long tz = java.util.TimeZone.getDefault().getOffset(nowMs);
            app.achievementtracker.core.Challenges.recordPlay(store, nowMs, tz, elapsed);
            java.util.List<app.achievementtracker.core.Challenges.Challenge> fin = app.achievementtracker.core.Challenges.today(store, nowMs, tz).newlyDone;
            for (app.achievementtracker.core.Challenges.Challenge c : fin) notifyDesktop("Challenge complete", c.title + " (+" + c.xp + " XP)");
            if (!fin.isEmpty()) changed();
            if (other != null && "other".equals(page)) other.rebuild();
            showTotals();
        } else if (stateChanged && other != null) other.rebuild();
    }

    // ---- updating the program itself ----------------------------------------------------------------

    private void scheduleAppUpdateCheck() {
        javax.swing.Timer t = new javax.swing.Timer(30 * 60 * 1000, e -> autoCheckApp(false));
        t.start();
        javax.swing.Timer first = new javax.swing.Timer(1500, e -> autoCheckApp(true));
        first.setRepeats(false);
        first.start();
        javax.swing.Timer lib = new javax.swing.Timer(10 * 60 * 1000, e -> checkLibrary());       // look for new games and playtime every ten minutes
        lib.setInitialDelay(6000);
        lib.start();
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowActivated(java.awt.event.WindowEvent e) {
                if (System.currentTimeMillis() - lastLibraryCheck > 3 * 60 * 1000L) checkLibrary();
                if (System.currentTimeMillis() - lastAppCheck > 5 * 60 * 1000L) autoCheckApp(false);
            }
        });
    }

    // ---- is there something new in the Steam library? ------------------------------------------------

    private boolean libraryNew;
    private long lastLibraryCheck;
    private boolean libraryChecking;

    /** Asks Steam (one quick request) whether any games are new or have been played since the last update, and shows the Update now button only then. */
    private void checkLibrary() {
        if (libraryChecking || busy || !Updater.steamSet(store)) return;
        libraryChecking = true;
        lastLibraryCheck = System.currentTimeMillis();
        new SwingWorker<Integer, Void>() {
            @Override protected Integer doInBackground() throws Exception {
                return new app.achievementtracker.core.Tracker(new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", "")), store).pendingCount();
            }
            @Override protected void done() {
                libraryChecking = false;
                try {
                    int n = get();
                    libraryNew = n > 0;
                    if (updateBtn != null) { updateBtn.setVisible(busy || libraryNew); updateBtn.setToolTipText(n > 0 ? n + (n == 1 ? " game has" : " games have") + " something new" : null); if (updateBtn.getParent() != null) { updateBtn.getParent().revalidate(); updateBtn.getParent().repaint(); } }
                } catch (Exception e) { /* offline or Steam busy: leave the button as it is */ }
            }
        }.execute();
    }

    /** At start-up it always asks when there is a newer version; the checks every half hour and whenever you come back to the window (at most every 5 minutes) leave out a version you said Later to. */
    private long lastAppCheck;
    private boolean updatePromptOpen;                                                   // only one "update available" window at a time
    private final java.util.concurrent.atomic.AtomicBoolean updating = new java.util.concurrent.atomic.AtomicBoolean();      // only one download at a time

    /** Looks for a new version of the program in the background (at start-up and then now and then) and shows the notice when one is found. Skipped when updating is switched off or this copy cannot replace its own jar. */
    private void autoCheckApp(final boolean atStart) {
        lastAppCheck = System.currentTimeMillis();
        if ("0".equals(store.pref("app_update_auto", "1")) || AppUpdater.feed(store).isEmpty() || !AppUpdater.canReplace()) return;
        Thread th = new Thread(() -> {
            try {
                final app.achievementtracker.core.AppUpdate.Info i = AppUpdater.check(store, AppUpdater.feed(store));
                foundUpdate = i;
                SwingUtilities.invokeLater(this::refreshUpdateCard);
                if (i == null || (!atStart && i.version.equals(store.pref("update_skip", ""))) || updatePromptOpen || updating.get()) return;
                final java.util.List<String> lines = AppUpdater.missed(AppUpdater.feed(store), i);
                SwingUtilities.invokeLater(() -> {
                    if (!frame.isVisible()) { notifyDesktop("Update available", "Version " + i.version + " is ready. Open the window to install it."); return; }
                    if (updatePromptOpen) return;
                    updatePromptOpen = true;
                    try {
                        String intro = "Version " + i.version + " is available (you have " + AppUpdater.current() + "). Installing downloads the newest version, so nothing in between has to be installed first. The program restarts by itself.";
                        boolean yes;
                        if (lines.isEmpty()) yes = Sheet.confirm(frame, "Version " + i.version + " is available (you have " + AppUpdater.current() + ")." + (i.notes.isEmpty() ? "" : "\n\n" + i.notes) + "\n\nInstall it now? The program restarts by itself.", "Update available", "Update now");
                        else yes = Sheet.confirmList(frame, "Update available: " + lines.size() + (lines.size() == 1 ? " version" : " versions") + " to catch up on", intro, lines, "Update now");
                        if (yes) installUpdate(i);
                        else store.setPref("update_skip", i.version);
                    } finally { updatePromptOpen = false; }
                });
            } catch (java.io.IOException e) { /* offline or feed not reachable: try again later */ }
        }, "app-update-check");
        th.setDaemon(true);
        th.start();
    }

    @Override public void installUpdate(final app.achievementtracker.core.AppUpdate.Info info) {
        if (!AppUpdater.canReplace()) {
            Sheet.message(frame, System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("linux") ? "This copy is installed system-wide (for example by pacman), so the program cannot replace itself. Update it with your package manager, or run the bundled folder from somewhere you can write to." : "This copy is installed somewhere the program is not allowed to change, or is not running from its jar. Install the newer setup file instead.");
            return;
        }
        if (!updating.compareAndSet(false, true)) { say("An update is already downloading."); return; }
        say("Downloading version " + info.version + "...");
        Thread th = new Thread(() -> {
            try {
                // Always take the newest version: whatever window asked for this, the feed is read again first, so an older
                // window (or an older checksum) can never decide what gets downloaded.
                app.achievementtracker.core.AppUpdate.Info use = info;
                try { app.achievementtracker.core.AppUpdate.Info n = AppUpdater.check(store, AppUpdater.feed(store)); if (n != null) use = n; } catch (java.io.IOException e) { /* the one we have will do */ }
                try { if (store != null) store.backup(FileStore.KEEP); } catch (Exception e) { /* the update goes ahead without it */ }
                java.io.File got = null;
                for (int attempt = 1; got == null; attempt++) {
                    final app.achievementtracker.core.AppUpdate.Info want = use;
                    try {
                        got = AppUpdater.download(want, pct -> SwingUtilities.invokeLater(() -> say("Downloading version " + want.version + ": " + pct + "%")));
                    } catch (AppUpdater.ChecksumException ce) {
                        // Right after a release the jar and the feed can be a few minutes out of step on GitHub: wait, read the feed again and retry.
                        if (attempt >= 3) throw new java.io.IOException("The download did not match its checksum three times. The new version may still be publishing: try again in a few minutes.");
                        SwingUtilities.invokeLater(() -> say("The download did not match; trying again..."));
                        try { Thread.sleep(6000L * attempt); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); throw ce; }
                        try { app.achievementtracker.core.AppUpdate.Info n2 = AppUpdater.check(store, AppUpdater.feed(store)); if (n2 != null) use = n2; } catch (java.io.IOException e) { /* try again with what we have */ }
                    }
                }
                final java.io.File fresh = got;
                SwingUtilities.invokeLater(() -> {
                    try {
                        AppUpdater.swapAfterExit(fresh);
                        say("Restarting...");
                        quit();
                    } catch (java.io.IOException e) { updating.set(false); say("Could not restart: " + e.getMessage()); }
                });
            } catch (java.io.IOException e) {
                updating.set(false);
                SwingUtilities.invokeLater(() -> say("Update failed: " + e.getMessage()));
            }
        }, "app-update");
        th.setDaemon(true);
        th.start();
    }

    /** One backup a day, taken when the program opens; the newest 14 are kept. */
    private void dailyBackup() {
        try {
            String today = java.time.LocalDate.now().toString();
            if (today.equals(store.pref("backup_day", ""))) return;
            store.flush();
            if (!java.nio.file.Files.exists(file0)) return;
            store.backup(FileStore.KEEP);
            store.setPref("backup_day", today);
        } catch (Exception e) { /* a missed backup is not worth a message */ }
    }

    private Path file0;

    private boolean fullScreen;
    private Rectangle windowedBounds;

    /** F11 (or More > Full screen) hides the window frame and fills the screen; F11 or Esc brings it back. */
    private void toggleFullScreen() {
        GraphicsDevice dev = frame.getGraphicsConfiguration().getDevice();
        boolean maximised = (frame.getExtendedState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH;
        frame.dispose();                                                  // the frame style can only change while it is closed
        if (!fullScreen) {
            windowedBounds = frame.getBounds();
            frame.setUndecorated(true);
            frame.setVisible(true);
            frame.setBounds(dev.getDefaultConfiguration().getBounds());
            try { if (dev.isFullScreenSupported()) dev.setFullScreenWindow(frame); } catch (Exception e) { /* the sized window does the job */ }
        } else {
            try { if (dev.getFullScreenWindow() == frame) dev.setFullScreenWindow(null); } catch (Exception e) { /* ignore */ }
            frame.setUndecorated(Look.skin != null && Look.skin.frameless);
            frame.setVisible(true);
            if (windowedBounds != null) frame.setBounds(windowedBounds);
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
        fullScreen = !fullScreen;
        frame.getRootPane().revalidate();
        frame.getRootPane().repaint();
        frame.toFront();
        frame.requestFocus();
    }

    private void shortcuts() {
        JRootPane rp = frame.getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        int ctrl = java.awt.event.InputEvent.CTRL_DOWN_MASK;
        bind(im, am, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_K, ctrl), "jump", this::quickJump);
        bind(im, am, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F, ctrl), "find", () -> { if (search.isVisible()) { search.requestFocusInWindow(); search.selectAll(); } });
        bind(im, am, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F11, 0), "full", this::toggleFullScreen);
        bind(im, am, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "fullOff", () -> { if (fullScreen) toggleFullScreen(); });
        bind(im, am, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F5, 0), "upd", () -> { if (!busy) startUpdate(false); });
        bind(im, am, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_R, ctrl), "upd2", () -> { if (!busy) startUpdate(false); });
        bind(im, am, KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_COMMA, ctrl), "set", () -> show("settings"));
    }

    private static void bind(InputMap im, ActionMap am, KeyStroke k, String name, Runnable r) {
        im.put(k, name);
        am.put(name, new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); } });
    }

    private static final class Hit {
        final String label, sub; final String kind; final int key;
        Hit(String label, String sub, String kind, int key) { this.label = label; this.sub = sub; this.kind = kind; this.key = key; }
    }

    /** Ctrl+K: type part of a name, pick a game or a page, and go straight there. */
    private void quickJump() {
        final java.util.List<Hit> all = new java.util.ArrayList<>();
        for (String[] pg : PAGES) all.add(new Hit(pg[1], "Page", "page", 0));
        for (app.achievementtracker.core.Models.Game g : store.games()) all.add(new Hit(g.name, "Steam game", "steam", g.appid));
        for (app.achievementtracker.core.Models.RetroGame g : store.retroGames()) all.add(new Hit(g.title, "RetroAchievements" + (g.console.isEmpty() ? "" : " - " + g.console), "retro", g.id));
        for (app.achievementtracker.core.Models.BuyItem b : store.buy()) all.add(new Hit(b.name, "To buy", "buy", b.appid));
        final Sheet sh = new Sheet(frame, "Quick jump");
        final JTextField f = Look.field("", 30, false);
        final DefaultListModel<Hit> model = new DefaultListModel<>();
        final JList<Hit> list = new JList<>(model);
        list.setBackground(Look.c(Look.bg));
        list.setForeground(Look.c(Look.text));
        list.setFont(Look.f(14, false));
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foc) {
                Hit h = (Hit) v;
                JLabel c = (JLabel) super.getListCellRendererComponent(l, h.label + "    \u2022 " + h.sub, i, sel, false);
                c.setBorder(new EmptyBorder(5, 8, 5, 8));
                c.setBackground(sel ? Look.c(Look.acc) : Look.c(Look.bg));
                c.setForeground(sel ? Color.WHITE : Look.c(Look.text));
                return c;
            }
        });
        final Runnable fill = () -> {
            String q = GridData.fold(f.getText().trim());
            model.clear();
            int n = 0;
            for (Hit h : all) {
                if (q.isEmpty() ? !h.kind.equals("page") : !GridData.fold(h.label).contains(q)) continue;
                model.addElement(h);
                if (++n >= 40) break;
            }
            if (!model.isEmpty()) list.setSelectedIndex(0);
        };
        final Runnable go = () -> {
            Hit h = list.getSelectedValue();
            if (h == null) return;
            sh.dispose();
            if (h.kind.equals("page")) { for (String[] pg : PAGES) if (pg[1].equals(h.label)) show(pg[0]); }
            else { show(h.kind, false); if (!h.kind.equals("buy")) SwingUtilities.invokeLater(() -> detail(h.key, h.kind)); }
        };
        f.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { fill.run(); }
            public void removeUpdate(DocumentEvent e) { fill.run(); }
            public void changedUpdate(DocumentEvent e) { fill.run(); }
        });
        f.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent e) {
                int i = list.getSelectedIndex();
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_DOWN) { list.setSelectedIndex(Math.min(model.size() - 1, i + 1)); list.ensureIndexIsVisible(list.getSelectedIndex()); }
                else if (e.getKeyCode() == java.awt.event.KeyEvent.VK_UP) { list.setSelectedIndex(Math.max(0, i - 1)); list.ensureIndexIsVisible(list.getSelectedIndex()); }
                else if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) go.run();
            }
        });
        list.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getClickCount() == 2) go.run(); }
        });
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(new EmptyBorder(14, 16, 14, 16));
        root.add(f, BorderLayout.NORTH);
        root.add(Look.scroll(list), BorderLayout.CENTER);
        root.add(Look.label("Enter opens it. Arrow keys move. Esc closes.", 12, Look.muted, false), BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(620, 470);
        fill.run();
        SwingUtilities.invokeLater(f::requestFocusInWindow);
        sh.setVisible(true);
    }

    private void flush() {
        try { store.flush(); } catch (Exception e) { final String m = e.getMessage(); SwingUtilities.invokeLater(() -> say("Could not save your data: " + m)); }
    }

    /** The first time there are no accounts yet: a short card to type them in. */
    private void firstRun() { firstRun(false); }

    @Override public void previewSetup() { firstRun(true); }

    /** preview = shown from Developer tools: the boxes are empty and nothing is saved or started. */
    private void firstRun(final boolean preview) {
        final Sheet sh = new Sheet(frame, "Welcome to Achievement Tracker");
        final JTextField key = Look.field("", 30, true), id = Look.field("", 30, false), ru = Look.field("", 30, false), rk = Look.field("", 30, true);
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 0, 5, 12);
        g.fill = GridBagConstraints.HORIZONTAL;
        String[] labels = {"Steam Web API key", "Steam ID or profile name", "RetroAchievements user", "RetroAchievements Web API key"};
        JTextField[] fs = {key, id, ru, rk};
        for (int i = 0; i < 4; i++) {
            g.gridx = 0; g.gridy = i; g.weightx = 0; form.add(Look.label(labels[i], 13, Look.text, false), g);
            g.gridx = 1; g.weightx = 1; form.add(fs[i], g);
        }
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Look.c(Look.bg));
        root.setBorder(new EmptyBorder(16, 20, 14, 20));
        root.add(Look.wrapped("Add your accounts and the first update starts right away. Steam: a free key from steamcommunity.com/dev/apikey, and your profile's Game details set to Public. RetroAchievements is optional (retroachievements.org > Settings > Applications). You can change all of this later in Settings.", 12, Look.muted), BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        JPanel bb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bb.setOpaque(false);
        bb.add(Look.button(preview ? "Close preview" : "Skip for now", false, e -> { if (preview) { sh.dispose(); return; } store.setPref("wizard_skipped", "1"); sh.dispose(); settings(); }));
        bb.add(Look.button("Save and update", true, e -> {
            if (preview) { sh.dispose(); return; }
            store.setPref("key", key.getText().trim()); store.setPref("steam", id.getText().trim());
            store.setPref("ra_user", ru.getText().trim()); store.setPref("ra_key", rk.getText().trim());
            sh.dispose();
            flush();
            startUpdate(false);
        }));
        root.add(bb, BorderLayout.SOUTH);
        sh.setContentPane(root);
        sh.setSize(760, 580);
        sh.setVisible(true);                                  // returns when the card is closed, whichever way
        if (!preview) autoTour();
    }

    // ---- window ---------------------------------------------------------------------------------

    /** Builds the whole window from the current theme: root panel and its background, title bar, sidebar, header, pages and status bar, placed by Arrange. Called again whenever the look changes. */
    private void build() {
        Look.load(store);
        Cursors.install();
        final Skin sk = Look.skin;
        applyFrameStyle(sk != null && sk.frameless);
        JPanel root = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (sk != null && sk.background != null) Look.paintImage((Graphics2D) g, sk.background, sk.backgroundMode, sk.backgroundAlpha, getWidth(), getHeight());
            }
        };
        root.setBackground(Look.c(Look.bg));
        el.clear();
        final java.util.Map<String, Arrange.Place> places = Arrange.resolve(sk);
        final boolean radialMenu = sk != null && sk.sideAt.equals("radial");
        if (radialMenu) {                       // the round menu replaces the sidebar: its name and page buttons are drawn by it, the level card moves to the bottom bar
            places.get("brand").in = "hidden"; places.get("nav").in = "hidden"; places.get("level").in = "bottom-left";
        }
        headerParts();
        groupBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        groupBar.setOpaque(false);
        groupBar.setBorder(new EmptyBorder(0, 0, 10, 0));
        groupBar.setVisible(false);
        el.put("tabs", groupBar);
        JPanel side = sidebarParts(places);
        JPanel bar = bottomParts();
        side.putClientProperty("at.role", "sidebar");         // names for the Theme Maker's click-to-edit preview; they change nothing here
        bar.putClientProperty("at.role", "status");
        groupBar.putClientProperty("at.role", "tabs");

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Look.c(Look.bg));
        if (sk != null && sk.background != null) main.setOpaque(false);
        main.setBorder(new EmptyBorder(14, 18, 0, 8));
        JComponent headerBox = Arrange.header(el, places, sk, Look.c(Look.line));
        headerBox.putClientProperty("at.role", "header");
        main.add(headerBox, sk != null && sk.headerAt.equals("bottom") ? BorderLayout.SOUTH : BorderLayout.NORTH);

        content = new Pages();
        content.putClientProperty("at.role", "page");
        content.setBackground(Look.c(Look.bg));
        profile = new ProfilePanel(this);
        stats = new StatsPanel(this);
        panels[0] = new CardPage("steam");
        panels[1] = new CardPage("retro");
        panels[2] = new CardPage("buy");
        highlights = new HighlightsPanel(this);
        content.add(profile, "profile");
        content.add(highlights, "extras");
        goals = new GoalsPanel(this);
        content.add(goals, "goals");
        cardsHub = new CardsHubPanel(this);
        content.add(cardsHub, "cards");
        content.add((Component) panels[0], "steam");
        content.add((Component) panels[1], "retro");
        content.add(buyWrap((CardPage) panels[2]), "buy");
        content.add(favsPage(), "favs");
        other = new OtherPanel(this);
        content.add(other, "other");
        content.add(stats, "stats");
        levels = new LevelsPanel(this);
        content.add(levels, "levels");
        friends = new FriendsPanel(this);
        content.add(friends, "friends");
        chat = new ChatPanel(this);
        content.add(chat, "chat");
        settingsPage = new SettingsPanel(this);
        content.add(settingsPage, "settings");
        main.add(content, BorderLayout.CENTER);

        root.add(main, BorderLayout.CENTER);
        Arrange.sidebar(side, el, places, sk);
        Arrange.bottom(bar, el, places, sk);
        String sideAt = sk == null ? "left" : sk.sideAt;
        boolean statusTop = sk != null && sk.statusAt.equals("top");
        JPanel north = new JPanel(), south = new JPanel();
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        north.setOpaque(false); south.setOpaque(false);
        if (sk != null && (sk.header.equals("titlebar") || sk.frameless)) { JComponent tb = titleBar(sk); tb.putClientProperty("at.role", "titlebar"); north.add(tb); }
        if (statusTop) north.add(bar);
        if (sideAt.equals("top")) north.add(side);
        if (sideAt.equals("bottom")) south.add(side);
        if (!statusTop) south.add(bar);
        installRadial(radialMenu);
        boolean noSide = sk != null && sk.navInStart && sk.brandStyle.equals("button") && Arrange.levelInBar(sk);     // the Start menu is the only menu: nothing is left for a side panel
        if (sideAt.equals("left") && !noSide) root.add(side, BorderLayout.WEST);
        if (sideAt.equals("right") && !noSide) root.add(side, BorderLayout.EAST);
        if (north.getComponentCount() > 0) root.add(north, BorderLayout.NORTH);
        if (south.getComponentCount() > 0) root.add(south, BorderLayout.SOUTH);

        if (sk != null && !sk.window.equals("none")) root.setBorder(sk.window.equals("raised") ? new Look.BevelBorder(true) : BorderFactory.createLineBorder(Look.c(sk.windowBorder != null ? sk.windowBorder : Look.line), Math.max(1, sk.windowBorderWidth)));
        frame.setContentPane(Daltonize.wrap(root, Look.cb));
        Fx.install(frame, Look.skin);
        Look.seeThrough(root);
        show(page);
        refresh();
    }

    /** Shows or hides the operating system's title bar and frame (it can only change while the window is closed). */
    private void applyFrameStyle(boolean frameless) {
        if (fullScreen || frame.isUndecorated() == frameless) return;
        if (frame.isDisplayable()) {
            boolean vis = frame.isVisible();
            Rectangle b = frame.getBounds();
            int st = frame.getExtendedState();
            frame.dispose();
            frame.setUndecorated(frameless);
            frame.setBounds(b);
            if (vis) { frame.setVisible(true); frame.setExtendedState(st); }
        } else frame.setUndecorated(frameless);
    }

    /**
     * Without the system frame the window needs its own resize handles. They sit in a see-through layer above everything, and only the
     * outer few pixels of the window (and the corners) belong to it, so they work over the title bar and every page, like a normal window.
     */
    private void installResizeEdges() {
        final JLayeredPane lp = frame.getLayeredPane();
        final int m = 7, corner = 16;
        final JComponent edges = new JComponent() {
            private int mask(int x, int y) {
                int w = getWidth(), h = getHeight(), r = 0;
                if (x < m) r |= 1; if (x >= w - m) r |= 2; if (y < m) r |= 4; if (y >= h - m) r |= 8;
                if (r == 0) {                                      // a corner is easier to hit than a single pixel edge
                    boolean l = x < corner, rt = x >= w - corner, t = y < corner, bt = y >= h - corner;
                    if ((l || rt) && (y < m + 4 || y >= h - m - 4)) r = (l ? 1 : 2) | (t ? 4 : 8);
                }
                return r;
            }
            private boolean active() {
                return !fullScreen && frame.isUndecorated() && (frame.getExtendedState() & Frame.MAXIMIZED_BOTH) == 0;
            }
            @Override public boolean contains(int x, int y) { return active() && mask(x, y) != 0; }
            private Rectangle start;
            private Point from;
            private int edge;
            {
                java.awt.event.MouseAdapter ma = new java.awt.event.MouseAdapter() {
                    @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                        int r = mask(e.getX(), e.getY());
                        int[] cur = {Cursor.DEFAULT_CURSOR, Cursor.W_RESIZE_CURSOR, Cursor.E_RESIZE_CURSOR, Cursor.DEFAULT_CURSOR, Cursor.N_RESIZE_CURSOR, Cursor.NW_RESIZE_CURSOR, Cursor.NE_RESIZE_CURSOR, Cursor.DEFAULT_CURSOR, Cursor.S_RESIZE_CURSOR, Cursor.SW_RESIZE_CURSOR, Cursor.SE_RESIZE_CURSOR};
                        Cursors.set(e.getComponent(), r < cur.length ? Cursors.of(cur[r]) : Cursor.getDefaultCursor());
                    }
                    @Override public void mousePressed(java.awt.event.MouseEvent e) { edge = mask(e.getX(), e.getY()); start = frame.getBounds(); from = e.getLocationOnScreen(); }
                    @Override public void mouseDragged(java.awt.event.MouseEvent e) {
                        if (edge == 0 || start == null) return;
                        int dx = e.getLocationOnScreen().x - from.x, dy = e.getLocationOnScreen().y - from.y;
                        Rectangle b = new Rectangle(start);
                        Dimension min = frame.getMinimumSize();
                        if ((edge & 1) != 0) { b.x = Math.min(start.x + dx, start.x + start.width - min.width); b.width = start.x + start.width - b.x; }
                        if ((edge & 2) != 0) b.width = Math.max(min.width, start.width + dx);
                        if ((edge & 4) != 0) { b.y = Math.min(start.y + dy, start.y + start.height - min.height); b.height = start.y + start.height - b.y; }
                        if ((edge & 8) != 0) b.height = Math.max(min.height, start.height + dy);
                        frame.setBounds(b);
                    }
                    @Override public void mouseReleased(java.awt.event.MouseEvent e) { edge = 0; }
                };
                addMouseListener(ma);
                addMouseMotionListener(ma);
            }
        };
        edges.setOpaque(false);
        edges.setBounds(0, 0, lp.getWidth(), lp.getHeight());
        lp.add(edges, JLayeredPane.DRAG_LAYER);
        lp.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) { edges.setBounds(0, 0, lp.getWidth(), lp.getHeight()); }
        });
    }

    /** A window title bar for themes that draw one: gradient, program name and the three window buttons. */
    private JComponent titleBar(final Skin sk) {
        JPanel tb = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                if (!sk.header.equals("titlebar") && sk.titleGradient == null) {      // just hiding the system frame: a quiet bar in the side colour
                    g.setColor(Look.c(Look.side)); g.fillRect(0, 0, getWidth(), getHeight());
                    g.setColor(Look.c(Look.line)); g.fillRect(0, getHeight() - 1, getWidth(), 1);
                } else Look.titleFill(g, getWidth(), getHeight());
                g.dispose();
            }
            @Override public Dimension getPreferredSize() { return new Dimension(100, Math.round((sk.navInStart ? 38 : 28) * Look.scale)); }
            @Override public Dimension getMaximumSize() { return new Dimension(Short.MAX_VALUE, getPreferredSize().height); }
        };
        tb.setOpaque(false);
        tb.setBorder(new EmptyBorder(3, 6, 3, 4));
        java.awt.event.MouseAdapter drag = new java.awt.event.MouseAdapter() {
            private Point from, at;
            @Override public void mousePressed(java.awt.event.MouseEvent e) { from = e.getLocationOnScreen(); at = frame.getLocation(); }
            @Override public void mouseDragged(java.awt.event.MouseEvent e) {
                if (from == null || (frame.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0) return;
                frame.setLocation(at.x + e.getLocationOnScreen().x - from.x, at.y + e.getLocationOnScreen().y - from.y);
            }
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) frame.setExtendedState((frame.getExtendedState() & Frame.MAXIMIZED_BOTH) != 0 ? Frame.NORMAL : Frame.MAXIMIZED_BOTH);
            }
        };
        tb.addMouseListener(drag);
        tb.addMouseMotionListener(drag);
        String[] bw = sk.brand != null ? sk.brand : new String[]{"Achievement", "Tracker"};
        boolean quiet = !sk.header.equals("titlebar") && sk.titleGradient == null;
        JLabel t = Look.label(Look.tc("Achievement Tracker"), 14, sk.onTitle != null ? sk.onTitle : quiet ? Look.text : Look.onAcc, true);
        if (sk.startIcon != null) t.setIcon(new ImageIcon(sk.startIcon.getScaledInstance(Math.max(1, sk.startIcon.getWidth() * 16 / sk.startIcon.getHeight()), 16, java.awt.Image.SCALE_SMOOTH)));
        t.setIconTextGap(6);
        tb.add(t, BorderLayout.WEST);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        btns.setOpaque(false);
        final String[] kinds = {"min", "max", "close"};
        for (final String kind : kinds) {
            JButton b = new JButton() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    int w = getWidth(), h = getHeight();
                    boolean pr = getModel().isPressed();
                    boolean xp = !sk.frame.equals("win95");
                    boolean flat = !sk.header.equals("titlebar");            // a plain theme that only hides the system title bar: simple glyph buttons
                    if (flat) {
                        if (getModel().isRollover()) { g.setColor(Look.c(kind.equals("close") ? 0xC8452E : app.achievementtracker.core.ThemeMath.mix(Look.acc, 0xFFFFFF, 0.25))); g.fillRect(0, 0, w, h); }
                    } else if (xp) {
                        int base = kind.equals("close") ? 0xC8452E : sk.titleGradient != null ? app.achievementtracker.core.ThemeMath.mix(sk.titleGradient[sk.titleGradient.length / 2], 0x2F65D8, sk.titleGradient[0] > 0x900000 ? 0.7 : 0.0) : 0x2F65D8;
                        g.setPaint(new GradientPaint(0, 0, Look.c(app.achievementtracker.core.ThemeMath.mix(base, 0xFFFFFF, 0.35)), 0, h, Look.c(base)));
                        g.fill(new Look.RR(0, 0, w, h, 5, 5));
                        g.setColor(Look.c(0xFFFFFF)); g.setStroke(new BasicStroke(1.2f));
                        g.draw(new Look.RR(0.5f, 0.5f, w - 1, h - 1, 5, 5));
                    } else {
                        g.setColor(Look.c(Look.card)); g.fillRect(0, 0, w, h);
                        Look.bevel(g, 0, 0, w, h, !pr);
                    }
                    g.setColor(Look.c(flat ? (sk.onTitle != null ? sk.onTitle : sk.titleGradient == null ? Look.text : Look.onAcc) : xp ? 0xFFFFFF : 0x000000));
                    g.setStroke(new BasicStroke(xp ? 2f : 1.6f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
                    int o = pr && !xp ? 1 : 0, cx = w / 2 + o, cy = h / 2 + o;
                    int q = sk.navInStart ? 6 : 4;       // half the size of the glyph: bigger buttons get bigger symbols
                    if (kind.equals("min")) g.drawLine(cx - q, cy + q, cx + q / 2 + 1, cy + q);
                    else if (kind.equals("max")) g.drawRect(cx - q, cy - q, q * 2, q * 2 - 1);
                    else { g.drawLine(cx - q, cy - q, cx + q - 1, cy + q - 1); g.drawLine(cx + q - 1, cy - q, cx - q, cy + q - 1); }
                    g.dispose();
                }
            };
            b.setPreferredSize(sk.navInStart ? new Dimension(Math.round(30 * Look.scale), Math.round(26 * Look.scale)) : new Dimension(kind.equals("close") && !sk.frame.equals("win95") ? 21 : 18, 18));
            b.setBorderPainted(false); b.setContentAreaFilled(false); b.setFocusPainted(false);
            b.addActionListener(e -> {
                if (kind.equals("min")) frame.setState(Frame.ICONIFIED);
                else if (kind.equals("max")) frame.setExtendedState(frame.getExtendedState() == Frame.MAXIMIZED_BOTH ? Frame.NORMAL : Frame.MAXIMIZED_BOTH);
                else frame.dispatchEvent(new java.awt.event.WindowEvent(frame, java.awt.event.WindowEvent.WINDOW_CLOSING));
            });
            btns.add(b);
        }
        tb.add(btns, BorderLayout.EAST);
        return tb;
    }

    /** Makes the sidebar panel and its parts (brand, menu, level box); Arrange fills the panel. */
    private JPanel sidebarParts(java.util.Map<String, Arrange.Place> places) {
        final Skin sk = Look.skin;
        JPanel side = sidePanel(sk);
        String[] bw = sk != null && sk.brand != null ? sk.brand : new String[]{"Achievement", "Tracker"};
        JPanel brandBox = brandBox(sk, bw);
        el.put("brand", sk != null && sk.brandStyle.equals("button") ? startButton(sk, bw) : brandBox);
        buildNav(sk, places);
        miniHost = new JPanel(new BorderLayout());
        miniHost.setOpaque(false);
        miniHost.setAlignmentX(Component.LEFT_ALIGNMENT);
        miniHost.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        el.put("level", miniHost);
        return side;
    }

    /** The sidebar panel itself: its background, the theme's gradient, picture and frame, the padding and the width. */
    private JPanel sidePanel(final Skin sk) {
        JPanel side = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (sk != null && sk.sideGradient != null) Look.vGradient((Graphics2D) g, sk.sideGradient, 0, 0, getWidth(), getHeight());
                if (sk != null && sk.sidebarImage != null) Look.paintImage((Graphics2D) g, sk.sidebarImage, "cover", 1f, getWidth(), getHeight());
                if (sk != null && !sk.sideFrame.equals("none")) Look.bevel((Graphics2D) g, 0, 0, getWidth(), getHeight(), sk.sideFrame.equals("raised"));
            }
        };
        side.setBackground(Look.c(Look.side));
        side.setBorder(Arrange.horizontalSide(sk) ? new EmptyBorder(8, 14, 8, 14) : new EmptyBorder(20, 14, 16, 14));
        if (!Arrange.horizontalSide(sk)) side.setPreferredSize(new Dimension(Math.round((sk != null && sk.sideWidth > 0 ? sk.sideWidth : 220) * Look.scale), 100));
        return side;
    }

    /** The name at the top of the sidebar (or the theme's logo picture), with the blinking block when the theme asks for one. */
    private JPanel brandBox(final Skin sk, String[] bw) {
        JLabel brand = Look.label(bw[0], 19, Look.text, true);
        JLabel brand2 = Look.label(bw[1], 19, Look.acc, true);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand2.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setBorder(new EmptyBorder(0, 8, 0, 0));
        brand2.setBorder(new EmptyBorder(0, 8, 0, 0));
        JPanel brandBox = new JPanel();
        brandBox.setOpaque(false);
        brandBox.setLayout(new BoxLayout(brandBox, BoxLayout.Y_AXIS));
        if (sk != null && sk.logo != null) {
            int lh = Math.round(46 * Look.scale), lw = Math.max(1, Math.round(sk.logo.getWidth() * (lh / (float) sk.logo.getHeight())));
            if (lw > 190 * Look.scale) { lw = Math.round(190 * Look.scale); lh = Math.max(1, Math.round(sk.logo.getHeight() * (lw / (float) sk.logo.getWidth()))); }
            java.awt.image.BufferedImage sc = new java.awt.image.BufferedImage(lw, lh, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D lg = sc.createGraphics();
            lg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            lg.drawImage(sk.logo, 0, 0, lw, lh, null);
            lg.dispose();
            JLabel logo = new JLabel(new ImageIcon(sc));
            logo.setAlignmentX(Component.LEFT_ALIGNMENT);
            logo.setBorder(new EmptyBorder(0, 8, 0, 0));
            brandBox.add(logo);
        } else {
            brandBox.add(brand);
            if (!bw[1].isEmpty()) brandBox.add(brand2);
        }
        if (sk != null && sk.brandCursor && sk.logo == null) {          // a blinking block after the name, like a shell waiting for you
            final JLabel tgt = bw[1].isEmpty() ? brand : brand2;
            final String base = tgt.getText();
            final boolean[] on = {true};
            final int[] ticks = {0};
            final javax.swing.Timer bt = new javax.swing.Timer(530, null);
            bt.addActionListener(ev -> {
                if (++ticks[0] > 4 && !tgt.isDisplayable()) { bt.stop(); return; }         // the window was rebuilt: stop
                on[0] = Look.animOff() || !on[0];
                tgt.setText(on[0] ? base + " \u2588" : base + "  ");
            });
            tgt.setText(base + " \u2588");
            bt.start();
        }
        if (!Arrange.horizontalSide(sk)) brandBox.setBorder(new EmptyBorder(0, 0, 22, 0));
        return brandBox;
    }

    /** The theme's start-button brand: one button that opens a pop-up menu of all the pages. */
    private JPanel startButton(final Skin sk, String[] bw) {
            final String startText = (bw[0] + (bw[1].isEmpty() ? "" : " " + bw[1])).trim();
            JButton start = new JButton() {
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Look.aa(g);
                    boolean pr = getModel().isPressed() || getModel().isSelected();
                    int w = getWidth(), h = getHeight();
                    if (sk.brandFill != null) {
                        if (sk.frame.equals("win95")) { g.setColor(Look.c(sk.brandFill)); g.fillRect(0, 0, w, h); Look.bevel(g, 0, 0, w, h, !pr); }
                        else {
                            g.setPaint(new GradientPaint(0, 0, Look.c(app.achievementtracker.core.ThemeMath.mix(sk.brandFill, 0xFFFFFF, pr ? 0 : 0.35)), 0, h, Look.c(app.achievementtracker.core.ThemeMath.mix(sk.brandFill, 0x000000, pr ? 0.25 : 0.05))));
                            g.fill(new Look.RR(0, 0, w, h, 14, 14));
                            g.setColor(Look.c(app.achievementtracker.core.ThemeMath.mix(sk.brandFill, 0x000000, 0.4)));
                            g.setStroke(new BasicStroke(1f));
                            g.draw(new Look.RR(0.5f, 0.5f, w - 1, h - 1, 14, 14));
                        }
                    }
                    int x = 10 + (pr && sk.frame.equals("win95") ? 1 : 0);
                    if (sk.startIcon != null) {
                        int ih = h - 8, iw = Math.max(1, sk.startIcon.getWidth() * ih / sk.startIcon.getHeight());
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                        g.drawImage(sk.startIcon, x, 4, iw, ih, null);
                        x += iw + 6;
                    }
                    g.setFont(Look.f(sk.navInStart ? 17 : sk.frame.equals("win95") ? 14 : 17, true));
                    g.setColor(Look.c(sk.onBrand != null ? sk.onBrand : Look.text));
                    FontMetrics fm = g.getFontMetrics();
                    g.drawString(Look.tc(startText), x, (h + fm.getAscent() - fm.getDescent()) / 2 + (pr && sk.frame.equals("win95") ? 1 : 0));
                    g.dispose();
                }
                @Override public Dimension getPreferredSize() {
                    FontMetrics fm = getFontMetrics(Look.f(sk.navInStart ? 17 : sk.frame.equals("win95") ? 14 : 17, true));
                    int bh = Math.round((sk.navInStart ? 42 : 30) * Look.scale);
                    int iw = sk.startIcon == null ? 0 : sk.startIcon.getWidth() * (bh - 8) / sk.startIcon.getHeight() + 6;
                    return new Dimension(fm.stringWidth(Look.tc(startText)) + iw + (sk.navInStart ? 52 : 40), bh);
                }
            };
            start.setFocusPainted(false);
            start.setBorderPainted(false);
            start.setContentAreaFilled(false);
            start.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            start.addActionListener(e -> {
                JPopupMenu m = Look.popup();
                for (String[] n : NAV) if (!pageHidden(n[0])) Look.menuItem(m, n[1], sk.navIcons.get(n[0]), sk.navInStart, ev -> show(resolve(n[0])));
                Dimension pd = m.getPreferredSize();
                m.show(start, 0, -pd.height);
            });
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            wrap.setOpaque(false);
            wrap.add(start);
            wrap.setBorder(new EmptyBorder(0, 0, Arrange.horizontalSide(sk) ? 0 : 14, 0));
        return wrap;
    }

    /** The menu buttons in their saved order, laid out in a row or a column to suit where the menu sits. */
    private void buildNav(Skin sk, java.util.Map<String, Arrange.Place> places) {
        navs = new Look.Nav[NAV.length];
        navBox = new JPanel();
        navBox.setOpaque(false);
        final boolean navRow = Arrange.navHorizontal(sk, places);
        navBox.setLayout(new BoxLayout(navBox, navRow ? BoxLayout.X_AXIS : BoxLayout.Y_AXIS));
        navHorizontal = navRow;
        navBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        navBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        for (int i = 0; i < NAV.length; i++) {
            final String id = NAV[i][0];
            final Look.Nav nv = new Look.Nav(id, NAV[i][1], () -> show(resolve(id)));
            navs[i] = nv;
            nv.setAlignmentX(Component.LEFT_ALIGNMENT);
            nv.horizontal = navRow;
            if (!navRow) nv.onDrag = e -> dragNav(nv, e);
            nv.onDrop = () -> store.setPref("nav_order", navOrderString());
        }
        navList.clear();                                   // the sidebar is rebuilt when the look changes
        // saved order first, anything new appended
        for (String id : store.pref("nav_order", "").split(",")) for (Look.Nav nv : navs) if (nv.id.equals(navOf(id.trim())) && !navList.contains(nv)) navList.add(nv);      // an old saved order still names the pages that are now grouped
        for (Look.Nav nv : navs) if (!navList.contains(nv)) {
            int after = -1;                                        // the Goals page is new: for an order saved earlier it goes right after Highlights
            if (nv.id.equals("goals")) for (int i = 0; i < navList.size(); i++) if (navList.get(i).id.equals("extras")) after = i;
            if (after >= 0) navList.add(after + 1, nv); else navList.add(nv);
        }
        navList.removeIf(nv -> pageHidden(nv.id));          // pages switched off under Settings > Appearance > Menu pages
        layoutNavs();
        if (!(sk != null && sk.navInStart && sk.brandStyle.equals("button"))) el.put("nav", navBox);
    }

    private final java.util.List<Look.Nav> navList = new java.util.ArrayList<>();

    /** A menu page the person has switched off (Settings is always there). */
    private boolean pageHidden(String id) { return !id.equals("settings") && "0".equals(store.pref("nav_show_" + id, "1")); }
    private JPanel navBox;
    private Radial radial;
    private JComponent radialHost;

    /** The round menu floats over the bottom bar, in the window's layers; the rest of it is see-through, so clicks reach what is below. */
    private void installRadial(boolean on) {
        final JLayeredPane lp = frame.getLayeredPane();
        if (radialHost != null) { lp.remove(radialHost); radialHost = null; radial = null; lp.repaint(); }
        if (!on) return;
        radial = new Radial(navList, id -> show(resolve(id)));
        radialHost = Daltonize.passThrough(radial, Look.cb);
        lp.add(radialHost, JLayeredPane.PALETTE_LAYER);
        final Runnable place = () -> {
            Dimension pd = radial.getPreferredSize();
            int w = Math.min(pd.width, lp.getWidth()), x = (lp.getWidth() - w) / 2;
            radialHost.setBounds(x, lp.getHeight() - pd.height, w, pd.height);
        };
        place.run();
        lp.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) { if (radialHost != null) place.run(); else lp.removeComponentListener(this); }
        });
    }
    private boolean navHorizontal;
    private JPanel groupBar;

    private void layoutNavs() {
        navBox.removeAll();
        boolean lines = navHorizontal && Look.skin != null && Look.skin.navDividers;
        if (navHorizontal) navBox.add(Box.createRigidArea(new Dimension(0, Math.round(44 * Look.scale))));          // a box lays shorter parts out at its top unless something tall is in it: this keeps the buttons centred beside the program name
        for (Look.Nav nv : navList) {
            if (lines && nv != navList.get(0)) navBox.add(Look.navDivider());
            if (navHorizontal) nv.setAlignmentY(Component.CENTER_ALIGNMENT);
            navBox.add(nv);
            if (!lines) navBox.add(navHorizontal ? Box.createHorizontalStrut(4) : Box.createVerticalStrut(4));
        }
        navBox.revalidate();
        navBox.repaint();
    }

    private String navOrderString() {
        StringBuilder sb = new StringBuilder();
        for (Look.Nav nv : navList) sb.append(sb.length() == 0 ? "" : ",").append(nv.id);
        for (String[] n : NAV) if (pageHidden(n[0])) sb.append(sb.length() == 0 ? "" : ",").append(n[0]);      // a switched-off page keeps its place at the end
        return sb.toString();
    }

    /** While a menu button is dragged, it swaps places with whichever button the pointer passes over. */
    private void dragNav(Look.Nav nv, java.awt.event.MouseEvent e) {
        int y = SwingUtilities.convertPoint(nv, e.getPoint(), navBox).y;
        int target = 0;
        for (Look.Nav o : navList) if (o != nv && o.getY() + o.getHeight() / 2 < y) target++;
        int cur = navList.indexOf(nv);
        if (target != cur) { navList.remove(nv); navList.add(target, nv); layoutNavs(); }
    }

    /** Fills the small level box in the sidebar (level, name, XP bar); it follows the profile and is redrawn when the look changes. */
    private void mini() {
        miniHost.removeAll();
        Xp.Profile p = Xp.profile(store);
        Look.Card c = new Look.Card(new BorderLayout(0, 6), 12, 14, Look.skin != null);       // a theme draws its own outline here like on every other card
        c.putClientProperty("at.role", "level");
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JPanel lv = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        lv.setOpaque(false);
        lv.add(new TitleIcon(Xp.titleIndex(p.level), 20, true));
        lv.add(Look.label((p.prestige > 0 ? "\u2605" + p.prestige + " " : "") + "Level " + p.level, 14, p.prestige > 0 ? Look.prestigeColour(p.prestige) : Look.text, true));
        top.add(lv, BorderLayout.WEST);
        top.add(Look.label(p.title, 11, Look.muted, false), BorderLayout.EAST);
        c.add(top, BorderLayout.NORTH);
        Look.Bar mb = new Look.Bar(p.frac, 8);
        mb.startupOnly = true;               // the corner level bar fills at start-up only
        if (Arrange.levelInBar(Look.skin)) {         // in the bottom bar the XP count sits after the bar, so the card is one line shorter like the rest of the bar
            JPanel row = new JPanel(new BorderLayout(10, 0));
            row.setOpaque(false);
            row.add(mb, BorderLayout.CENTER);
            row.add(Look.label(Look.num(p.xp) + " XP", 11, Look.muted, false), BorderLayout.EAST);
            c.add(row, BorderLayout.CENTER);
        } else {
            c.add(mb, BorderLayout.CENTER);
            c.add(Look.label(Look.num(p.xp) + " XP", 11, Look.muted, false), BorderLayout.SOUTH);
        }
        miniHost.add(c, BorderLayout.CENTER);
        miniHost.revalidate();
        miniHost.repaint();
    }

    /** Makes the title, search box, filter and buttons of the top bar. Arrange puts them where the theme wants them. */
    private void headerParts() {
        title = Look.label("Profile", 24, Look.text, true);
        title.putClientProperty("at.role", "title");
        title.setBorder(new EmptyBorder(0, 0, 0, 18));
        search = Look.field("", 16, false);
        final javax.swing.Timer typing = new javax.swing.Timer(150, e -> refresh());      // wait for a pause so big lists stay quick
        typing.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { typing.restart(); }
            public void removeUpdate(DocumentEvent e) { typing.restart(); }
            public void changedUpdate(DocumentEvent e) { typing.restart(); }
        });
        statusFilter = new JComboBox<>(FILTERS);
        Look.style(statusFilter);
        statusFilter.addActionListener(e -> refresh());
        importBtn = Look.button("Import library", false, e -> importHere());
        updateBtn = Look.button(busy ? "Updating..." : "Update now", true, e -> startUpdate(false));
        updateBtn.setEnabled(!busy);
        updateBtn.setVisible(busy || libraryNew);                                   // only offered when there is something to update
        JButton more = Look.button("More", false, null);
        more.addActionListener(e -> moreMenu(more));
        searchLabel = Look.label("Search", 13, Look.muted, false);
        el.put("title", title); el.put("search-label", searchLabel); el.put("search", search); el.put("filter", statusFilter);
        el.put("import", importBtn); el.put("update", updateBtn); el.put("more", more);
    }

    private void moreMenu(JComponent anchor) {
        JPopupMenu m = Look.popup();
        item(m, "Update now", e -> startUpdate(false));
        item(m, "Edit showcase", e -> Dialogs.showcase(this));
        item(m, "New badge", e -> Dialogs.badgeEditor(this, null));
        item(m, "Save profile picture", e -> Dialogs.saveProfileImage(this));
        boolean hereSteam = page.equals("steam"), hereRetro = page.equals("retro");      // those pages already have an Import button at the top
        if (!hereSteam || !hereRetro) Look.menuSeparator(m);
        if (!hereSteam) item(m, "Import Steam library", e -> importLibrary());
        if (!hereRetro) item(m, "Import RetroAchievements Want to Play", e -> importWantToPlay());
        item(m, "Import Steam wishlist", e -> importWishlist());
        Look.menuSeparator(m);
        item(m, "Appearance", e -> openSettings("look"));
        item(m, fullScreen ? "Exit full screen (F11)" : "Full screen (F11)", e -> toggleFullScreen());
        if (DevAccess.allowed(store)) { Look.menuSeparator(m); item(m, "Developer tools", e -> DevTools.open(this)); }
        m.show(anchor, 0, anchor.getHeight() + 4);
    }

    private void item(JPopupMenu m, String t, java.awt.event.ActionListener l) {
        Look.menuItem(m, t, l);
    }

    private final java.util.Set<String> introSeen = new java.util.HashSet<>();   // pages whose bars and numbers have already animated this session
    private void show(String id) { show(id, true); }

    private long lastSwitch;
    private String queuedPage;
    private javax.swing.Timer queueTimer;

    /** The pause (milliseconds) kept between one tab animation and the next, from Settings. 250 unless changed. */
    private int tabDelay() {
        try { return Math.max(0, Math.min(1000, Integer.parseInt(store.pref("tab_delay", "250").trim()))); } catch (NumberFormatException e) { return 250; }
    }

    private boolean askingLeave;

    /** Switches page. Asks first when the Settings card has unsaved changes, then hands over to showNow. */
    private void show(String id, boolean animate) {
        if (settingsPage != null && "settings".equals(page) && !id.equals("settings") && !askingLeave && settingsPage.hasUnsaved()) {
            askingLeave = true;                                    // changes on a Settings card that were not applied: ask before they are lost
            int c;
            try { c = Sheet.unsavedChoice(frame); } finally { askingLeave = false; }
            if (c == 0) return;
            if (c == 1) settingsPage.applyAll(); else settingsPage.discardAll();
        }
        if (Look.skin != null && Look.skin.background != null && content != null) SwingUtilities.invokeLater(() -> Look.seeThrough(content));
        if (!animate) { queuedPage = null; if (queueTimer != null) queueTimer.stop(); }
        else if (!id.equals(page) && !Look.animOff()) {
            // quick clicks wait for the running animation to finish, plus the pause from Settings, instead of overlapping it
            int gap = tabDelay();
            long now = System.currentTimeMillis(), ready = lastSwitch + 260 + gap;
            if (gap > 0 && now < ready) {
                queuedPage = id;
                if (queueTimer == null || !queueTimer.isRunning()) {
                    queueTimer = new javax.swing.Timer((int) (ready - now), e -> { String q = queuedPage; queuedPage = null; if (q != null) show(q, true); });
                    queueTimer.setRepeats(false);
                    queueTimer.start();
                }
                return;
            }
            lastSwitch = now;
        }
        if (animate && !id.equals(page) && content.canAnimate() && !Look.animOff()) {
            content.dir = navIndex(id) >= navIndex(page) ? 1 : -1;      // which way the page turns
            content.fadeOutThen(() -> showNow(id, true));          // the old page fades out first, then the next one loads
            return;
        }
        showNow(id, animate);
    }

    /** Where a page sits in the menu (pages inside a group count as the group). */
    private int navIndex(String id) {
        String n = navOf(id);
        for (int i = 0; i < NAV.length; i++) if (NAV[i][0].equals(n)) return i;
        return 0;
    }

    /** Switches page without the unsaved-changes question: rebuilds the pages that are cheap to rebuild, plays the page change and updates the menu, header and Discord status. */
    private void showNow(String id, boolean animate) {
        boolean changed = !id.equals(page);
        page = id;
        if (changed && "friends".equals(id) && friends != null) friends.rebuild();
        if (changed && "chat".equals(id) && chat != null) chat.rebuild();
        content.show(id, animate && changed);
        if (changed) {
            if (introSeen.add(id)) Look.playIntro(content, miniHost);     // bars and numbers animate only the first time a page opens in this session
            else Look.endIntro();
        }
        String nid = navOf(id);
        for (int i = 0; i < NAV.length; i++) { navs[i].selected = NAV[i][0].equals(nid); navs[i].repaint(); if (radial != null) radial.repaint(); if (navs[i].selected) title.setText(Look.tc(NAV[i][1])); }
        if (!nid.equals(id)) store.setPref("grp_" + nid, id);
        groupBar.removeAll();
        for (String[] g : GROUPS) if (g[0].equals(nid)) for (int i = 1; i < g.length; i += 2) { final String target = g[i]; groupBar.add(Look.button(g[i + 1], target.equals(id), e -> show(target))); }
        groupBar.setVisible(!nid.equals(id));
        groupBar.revalidate();
        groupBar.repaint();
        boolean table = id.equals("steam") || id.equals("retro") || id.equals("buy") || id.equals("favs");
        search.setVisible(table);
        searchLabel.setVisible(table);
        statusFilter.setVisible(id.equals("steam"));
        importBtn.setVisible(id.equals("steam") || id.equals("retro"));
        importBtn.setText(id.equals("retro") ? "Import Want to Play" : "Import library");
        refresh();
    }

    /** The Favourites page: Steam and RetroAchievements games you marked with a right click, one list at a time. */
    private JComponent favsPage() {
        favPages[0] = new CardPage("steam", true);
        favPages[1] = new CardPage("retro", true);
        favsCards = new CardLayout();
        favsHost = new JPanel(favsCards);
        favsHost.setOpaque(false);
        favsHost.add(favPages[0], "steam");
        favsHost.add(favPages[1], "retro");
        JPanel none = new JPanel(new GridBagLayout());
        none.setOpaque(false);
        Look.centreIn(none, Look.wrappedCentered("Nothing here yet. Right-click a game on the Steam or RetroAchievements page and choose Add to favourites.", 14, Look.muted));
        favsHost.add(none, "none");
        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tabs.setOpaque(false);
        favTabs = tabs;
        JPanel box = new JPanel(new BorderLayout(0, 10));
        box.setOpaque(false);
        box.add(tabs, BorderLayout.NORTH);
        box.add(favsHost, BorderLayout.CENTER);
        return box;
    }

    private String favTab() { return "retro".equals(store.pref("fav_tab", "steam")) ? "retro" : "steam"; }

    private void showFavTab() {
        if (favsHost == null || store == null) return;
        int ns = app.achievementtracker.core.Favourites.keys(store, "steam").size(), nr = app.achievementtracker.core.Favourites.keys(store, "retro").size();
        boolean retro = favTab().equals("retro");
        favTabs.removeAll();
        favTabs.add(Look.button("Steam (" + ns + ")", !retro, e -> { store.setPref("fav_tab", "steam"); showFavTab(); }));
        favTabs.add(Look.button("RetroAchievements (" + nr + ")", retro, e -> { store.setPref("fav_tab", "retro"); showFavTab(); }));
        favTabs.revalidate();
        favTabs.repaint();
        favsCards.show(favsHost, (retro ? nr : ns) == 0 ? "none" : retro ? "retro" : "steam");
        showTotals();
    }

    private JComponent buyWrap(final CardPage p) {
        JPanel box = new JPanel(new BorderLayout(0, 10));
        box.setOpaque(false);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.setOpaque(false);
        final JTextField name = Look.field("", 22, false);
        top.add(Look.label("Add a game", 13, Look.muted, false));
        top.add(name);
        top.add(Look.button("Add", true, e -> {
            String n = name.getText().trim();
            if (n.isEmpty()) return;
            int topP = 0;
            for (BuyItem b : store.buy()) topP = Math.max(topP, b.priority);
            store.saveBuy(new BuyItem(BuyItem.manualId(n), n, topP + 1));
            name.setText("");
            refresh();
        }));
        top.add(Look.button("Check prices", false, e -> checkPricesNow()));
        final JCheckBox showHid = new JCheckBox("Show only hidden games", "1".equals(store.pref("buy_show_hidden", "0")));
        showHid.setOpaque(false);
        showHid.setFocusPainted(false);
        showHid.setFont(Look.f(13, false));
        showHid.setForeground(Look.c(Look.muted));
        showHid.addActionListener(e -> { store.setPref("buy_show_hidden", showHid.isSelected() ? "1" : "0"); refresh(); });
        JPanel hidRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        hidRow.setOpaque(false);
        hidRow.add(showHid);
        hidRow.add(Look.label("Right-click a game to hide it: hidden games stay off the list and never post a sale.", 12, Look.muted, false));
        JPanel north = new JPanel();
        north.setOpaque(false);
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        hidRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        north.add(top);
        north.add(hidRow);
        box.add(north, BorderLayout.NORTH);
        box.add(p, BorderLayout.CENTER);
        return box;
    }

    /** Reads the Steam Store prices for the buy list right now and posts any new sales. */
    private void checkPricesNow() {
        if (store.buy().isEmpty()) { Sheet.message(frame, "Add some games to the To buy list first."); return; }
        say("Checking prices...");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                try {
                    long now = System.currentTimeMillis(), tz = java.util.TimeZone.getDefault().getOffset(now);
                    java.util.List<Alerts.Alert> sales = Alerts.sales(store, Updater.checkPrices(store, now, tz));
                    for (Alerts.Alert a : sales) { String hook = Discord.hookFor(store, a.kind); if (!hook.isEmpty() && Alerts.enabled(store, "dc", a.kind)) { try { Discord.send(new DesktopHttp(), hook, store, a); } catch (ApiException e) { break; } } }
                    return "Prices updated" + (sales.isEmpty() ? "." : ": " + sales.size() + " new sale" + (sales.size() == 1 ? "" : "s") + " or low price.");
                } catch (ApiException e) { return e.getMessage(); }
            }
            @Override protected void done() { try { say(get()); } catch (Exception e) { say(String.valueOf(e)); } refresh(); }
        }.execute();
    }

    // ---- the table ------------------------------------------------------------------------------

    /** What the Steam, Retro and To buy pages have in common. */
    private interface Grid {
        void load(GridData data, String query, String status);
        GridData view();
        GridData base();
        String kind();
    }

    /** Steam and To buy: banner cards, with a sort control in place of clicking column headers. */
    /** Two groups on one line (left and right). When they no longer fit, the right group drops to its own line instead of overlapping. */
    private static final class SideBySide extends JPanel {
        private final JComponent l, r;
        private boolean wasStacked;
        SideBySide(JComponent l, JComponent r) {
            super(null);
            this.l = l; this.r = r;
            setOpaque(false);
            add(l); add(r);
            addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override public void componentResized(java.awt.event.ComponentEvent e) { if (stacked() != wasStacked) { wasStacked = stacked(); revalidate(); } }
            });
        }
        private boolean stacked() { int w = getWidth(); return w > 0 && l.getPreferredSize().width + r.getPreferredSize().width + 16 > w; }
        @Override public Dimension getPreferredSize() {
            Dimension a = l.getPreferredSize(), b = r.getPreferredSize();
            return stacked() ? new Dimension(Math.max(a.width, b.width), a.height + b.height + 4) : new Dimension(a.width + b.width + 16, Math.max(a.height, b.height));
        }
        @Override public void doLayout() {
            int w = getWidth(), h = getHeight();
            Dimension a = l.getPreferredSize(), b = r.getPreferredSize();
            if (!stacked()) { l.setBounds(0, 0, a.width, h); r.setBounds(Math.max(a.width + 16, w - b.width), 0, Math.min(b.width, w - a.width - 16), h); }
            else { l.setBounds(0, 0, w, a.height); r.setBounds(0, a.height + 4, w, b.height); }
        }
    }

    private final class CardPage extends JPanel implements Grid {
        final String kind;
        final CardList cards;
        GridData base, view;
        private final JComboBox<String> sortBox = new JComboBox<>();
        private final JComboBox<String> consoleBox = new JComboBox<>();      // RetroAchievements: only the consoles you have games for
        private String consoleSig = "";
        private JButton dirBtn;
        private int sortCol = -1, nameCol = -1;
        private final java.util.List<Integer> otherCols = new java.util.ArrayList<>();
        private boolean asc = true, filling;

        private int nameIdx() { return nameCol; }

        private String dirText() { return sortCol == nameCol ? (asc ? "\u25B2 A to Z" : "\u25BC Z to A") : (asc ? "\u25B2 Ascending" : "\u25BC Descending"); }
        private String shownCols = "";

        private final boolean favOnly;

        CardPage(String kind) { this(kind, false); }

        CardPage(String kind, boolean favOnly) {
            super(new BorderLayout(0, 12));
            this.kind = kind;
            this.favOnly = favOnly;
            setOpaque(false);
            cards = new CardList(kind, store, kind.equals("buy") ? key -> buyOverview(key) : key -> detail(key, kind));
            cards.setOnChange(DesktopApp.this::changed);
            cards.setOnPin(() -> { if (profile != null) profile.rebuild(); if (highlights != null) highlights.rebuild(); if (goals != null) goals.rebuild(); });
            asc = !"desc".equals(store.pref("sortdir:" + kind, "asc"));
            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            left.setOpaque(false);
            left.add(Look.label("Sort by", 13, Look.muted, false));
            Look.style(sortBox);
            sortBox.setPreferredSize(new Dimension(Math.round(170 * Look.scale), Math.round(36 * Look.scale)));
            sortBox.addActionListener(e -> {
                if (filling) return;
                int i = sortBox.getSelectedIndex();
                sortCol = i <= 0 || view == null ? nameIdx() : otherCols.get(i - 1);
                store.setPref("sort:" + kind, view == null || sortCol < 0 ? "" : view.cols.get(sortCol).id);
                dirBtn.setText(dirText());
                refresh();
            });
            dirBtn = Look.button(dirText(), false, e -> {
                asc = !asc;
                store.setPref("sortdir:" + kind, asc ? "asc" : "desc");
                ((JButton) e.getSource()).setText(dirText());
                refresh();
            });
            left.add(sortBox);
            left.add(dirBtn);
            final JPanel extra = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));      // the Steam tick boxes sit on their own line so a big text size does not crowd the toolbar
            extra.setOpaque(false);
            if (kind.equals("steam")) {
                extra.add(Look.button("Add game by AppID", false, e -> addByAppId()));
            }
            if (kind.equals("buy") && !favOnly) {
                JButton wl = Look.button("Update wishlist", false, e -> importWishlist());
                wl.setToolTipText("Adds games you wishlisted on Steam and offers to remove the ones you took off");
                extra.add(wl);
            }
            if (!kind.equals("buy")) {
                final JCheckBox hideDone = new JCheckBox("Hide completed games", "1".equals(store.pref("hide_done", "0")));
                hideDone.setOpaque(false);
                hideDone.setFocusPainted(false);
                hideDone.setFont(Look.f(13, false));
                hideDone.setForeground(Look.c(Look.muted));
                hideDone.addActionListener(e -> { store.setPref("hide_done", hideDone.isSelected() ? "1" : "0"); changed(); });
                extra.add(hideDone);
            }
            if (kind.equals("steam")) {
                final JCheckBox hide = new JCheckBox("Hide games with no achievements", "1".equals(store.pref("hide_noach", "0")));
                hide.setOpaque(false);
                hide.setFocusPainted(false);
                hide.setFont(Look.f(13, false));
                hide.setForeground(Look.c(Look.muted));
                hide.addActionListener(e -> { store.setPref("hide_noach", hide.isSelected() ? "1" : "0"); changed(); });
                extra.add(hide);
                final JCheckBox showHid = new JCheckBox("Show only hidden games", "1".equals(store.pref("steam_show_hidden", "0")));
                showHid.setOpaque(false);
                showHid.setFocusPainted(false);
                showHid.setFont(Look.f(13, false));
                showHid.setForeground(Look.c(Look.muted));
                showHid.setToolTipText("Right-click a game and choose Hide to leave it off this list");
                showHid.addActionListener(e -> { store.setPref("steam_show_hidden", showHid.isSelected() ? "1" : "0"); changed(); });
                extra.add(showHid);
                final JCheckBox onlySh = new JCheckBox("Show only shared games", "1".equals(store.pref("steam_only_shared", "0")));
                onlySh.setOpaque(false);
                onlySh.setFocusPainted(false);
                onlySh.setFont(Look.f(13, false));
                onlySh.setForeground(Look.c(Look.muted));
                onlySh.setToolTipText("Games shared with you through Family Sharing, marked with a flag");
                onlySh.addActionListener(e -> { store.setPref("steam_only_shared", onlySh.isSelected() ? "1" : "0"); changed(); });
                extra.add(onlySh);
            }
            if (kind.equals("retro")) {
                left.add(Box.createHorizontalStrut(10));
                final boolean hcNow = "1".equals(store.pref("ra_hc", "0"));
                left.add(Look.label("Count", 13, Look.muted, false));
                left.add(Look.button(hcNow ? "Hardcore" : "Regular", false, e -> {
                    boolean on = !"1".equals(store.pref("ra_hc", "0"));
                    store.setPref("ra_hc", on ? "1" : "0");
                    ((JButton) e.getSource()).setText(on ? "Hardcore" : "Regular");
                    refresh();
                }));
                left.add(Box.createHorizontalStrut(10));
                left.add(Look.label("Console", 13, Look.muted, false));
                Look.style(consoleBox);
                consoleBox.setPreferredSize(new Dimension(Math.round(200 * Look.scale), Math.round(36 * Look.scale)));
                consoleBox.setToolTipText("Show only the games for one console. The list holds just the consoles you have games for.");
                consoleBox.addActionListener(e -> {
                    if (filling) return;
                    int i = consoleBox.getSelectedIndex();
                    store.setPref("retro_console", i <= 0 ? "" : String.valueOf(consoleBox.getSelectedItem()));
                    refresh();
                });
                left.add(consoleBox);
            }
            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            right.setOpaque(false);
            final JLabel sizeLbl = Look.label("Card size", 13, Look.muted, false);
            int cw = 270;
            try { cw = Integer.parseInt(store.pref("card_w", "270")); } catch (NumberFormatException e) { /* default */ }
            final Look.Slider sizeSl = new Look.Slider(190, 480, cw, v -> { store.setPref("card_w", String.valueOf(v)); for (CardPage gp : cardPages()) gp.cards.setMinWidth(v); });
            final boolean gridNow = "grid".equals(store.pref("view_mode", "grid"));
            sizeLbl.setVisible(gridNow);
            sizeSl.setVisible(gridNow);
            right.add(sizeLbl);
            right.add(sizeSl);
            right.add(Box.createHorizontalStrut(6));
            right.add(Look.label("View", 13, Look.muted, false));
            final String[] modes = {"grid", "list", "sheet"};
            final JComboBox<String> viewBox = new JComboBox<>(new String[]{"Grid view", "List view", "Sheet view"});
            Look.style(viewBox);
            viewBox.setPreferredSize(new Dimension(Math.round(140 * Look.scale), Math.round(36 * Look.scale)));
            String cur = store.pref("view_mode", "grid");
            viewBox.setSelectedIndex(cur.equals("sheet") ? 2 : cur.equals("list") ? 1 : 0);
            viewBox.addActionListener(e -> {
                String m = modes[Math.max(0, viewBox.getSelectedIndex())];
                store.setPref("view_mode", m);
                for (CardPage gp : cardPages()) gp.cards.setViewMode(m);
                boolean g = m.equals("grid");
                sizeLbl.setVisible(g);
                sizeSl.setVisible(g);
                right.revalidate();
                right.repaint();
            });
            right.add(viewBox);
            JPanel bar = new SideBySide(left, right);
            if (extra.getComponentCount() > 0) {
                JPanel north = new JPanel(new BorderLayout(0, 6));
                north.setOpaque(false);
                north.add(bar, BorderLayout.NORTH);
                north.add(extra, BorderLayout.SOUTH);
                add(north, BorderLayout.NORTH);
            } else add(bar, BorderLayout.NORTH);
            add(cards, BorderLayout.CENTER);
        }

        @Override public void load(GridData data, String query, String status) {
            if (kind.equals("retro")) {
                java.util.List<String> have = data.distinct("console");
                String sig = String.join("|", have);
                String want = store.pref("retro_console", "");
                if (!sig.equals(consoleSig) || have.indexOf(want) + 1 != consoleBox.getSelectedIndex()) {
                    consoleSig = sig;
                    filling = true;
                    consoleBox.removeAllItems();
                    consoleBox.addItem("All consoles");
                    for (String c : have) consoleBox.addItem(c);
                    consoleBox.setSelectedIndex(have.indexOf(want) + 1);      // a console you no longer have games for falls back to All
                    filling = false;
                }
                data = data.withValue("console", have.contains(want) ? want : "");
            }
            if (kind.equals("steam") && "1".equals(store.pref("hide_noach", "0"))) data = data.withAchievements();
            if (!kind.equals("buy") && "1".equals(store.pref("hide_done", "0"))) data = data.withoutCompleted();
            if (kind.equals("steam") && !favOnly) data = data.withoutHidden(app.achievementtracker.core.ListHidden.get(store, "steam_hidden"), "1".equals(store.pref("steam_show_hidden", "0")));
            if (favOnly) data = data.onlyKeys(app.achievementtracker.core.Favourites.keys(store, kind));
            base = data;
            String sig = data.cols.size() + data.cols.get(0).id;
            if (!sig.equals(shownCols)) {
                shownCols = sig;
                filling = true;
                sortBox.removeAllItems();
                sortBox.addItem("Alphabetical");
                String want = store.pref("sort:" + kind, "");
                otherCols.clear();
                int nm = -1;
                for (int i = 0; i < data.cols.size(); i++) if (data.cols.get(i).id.equals("name")) nm = i;
                nameCol = nm;
                sortCol = nm;
                for (int i = 0; i < data.cols.size(); i++) {
                    if (i == nm || kind.equals("retro") && data.cols.get(i).id.equals("console")) continue;      // RetroAchievements filters by console instead of sorting by it
                    otherCols.add(i);
                    sortBox.addItem(data.cols.get(i).title);
                    if (data.cols.get(i).id.equals(want)) sortCol = i;
                }
                sortBox.setSelectedIndex(sortCol == nameCol ? 0 : otherCols.indexOf(sortCol) + 1);
                dirBtn.setText(dirText());
                filling = false;
            }
            String qq = query == null ? "" : query.trim();
            GridData v = data.filtered(query, status);
            if (sortCol >= 0 && sortCol < v.cols.size()) v = v.sorted(sortCol, asc);
            if (kind.equals("buy")) v = v.pinnedFirst(app.achievementtracker.core.Extras.pins(store));          // only the To buy list keeps pins
            view = v;
            cards.setSortColumn(sortCol >= 0 && sortCol < v.cols.size() ? sortCol : -1);
            cards.load(v);
        }

        @Override public GridData view() { return view; }
        @Override public GridData base() { return base; }
        @Override public String kind() { return kind; }
    }

    private java.util.List<CardPage> cardPages() {
        java.util.List<CardPage> l = new java.util.ArrayList<>();
        for (Grid gp : panels) if (gp instanceof CardPage) l.add((CardPage) gp);
        for (CardPage fp : favPages) if (fp != null) l.add(fp);
        return l;
    }

    private Grid current() {
        if (page.equals("favs")) return favPages[favTab().equals("retro") ? 1 : 0];
        return page.equals("retro") ? panels[1] : page.equals("buy") ? panels[2] : panels[0];
    }

    private void refresh() {
        if (store == null || panels[0] == null || navs == null) return;
        long now = System.currentTimeMillis() / 1000;
        String q = search == null ? "" : search.getText();
        String st = statusFilter == null ? "All" : String.valueOf(statusFilter.getSelectedItem());
        GridData steam = GridData.steam(store.games(), now, Updater.idleDays(store), store);
        if ("1".equals(store.pref("steam_only_shared", "0"))) steam = steam.onlyKeys(app.achievementtracker.core.Shared.all(store));    // Family Sharing games added by AppID
        panels[0].load(steam, q, st);
        panels[1].load(GridData.retro(store.retroGames(), "1".equals(store.pref("ra_hc", "0"))), q, "");
        panels[2].load(GridData.buy(store.buy(), app.achievementtracker.core.Prices.load(store), app.achievementtracker.core.BuyHidden.get(store), "1".equals(store.pref("buy_show_hidden", "0"))), q, "");
        if (favPages[0] != null) {
            favPages[0].load(GridData.steam(store.games(), now, Updater.idleDays(store), store), q, "All");
            favPages[1].load(GridData.retro(store.retroGames(), "1".equals(store.pref("ra_hc", "0"))), q, "");
            showFavTab();
        }
        mini();
        showTotals();
    }

    /** The strip along the bottom of the window: messages on the left, the totals for the page you are on on the right. */
    /** Makes the status bar and its parts; Arrange fills it. */
    private JPanel bottomParts() {
        JPanel bar = new JPanel(new BorderLayout(16, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Skin k = Look.skin;
                boolean task = k != null && k.statusStyle.equals("taskbar");
                g.setColor(Look.c(task && k.taskbar != null ? k.taskbar : Look.side));
                g.fillRect(0, 0, getWidth(), getHeight());
                if (task && k.taskbarGradient != null) Look.vGradient((Graphics2D) g, k.taskbarGradient, 0, 0, getWidth(), getHeight());
                if (task && k.frame.equals("win95")) { g.setColor(Look.c(Look.bevelCols()[1])); g.fillRect(0, 1, getWidth(), 1); g.setColor(Look.c(Look.bevelCols()[0])); g.fillRect(0, 0, getWidth(), 1); }
                else if (!task) { g.setColor(Look.c(Look.line)); g.fillRect(0, 0, getWidth(), 1); }
            }
        };
        bar.setOpaque(true);       // paints its own background, so nothing can show through from behind
        bar.setBorder(new EmptyBorder(8, 20, 8, 20));
        statusBar = new StatusLabel(() -> { busyText = ""; noticeAction = null; if (statusBar != null) showTotals(); });
        statusBar.setFont(Look.f(12, false));
        statusBar.setForeground(Look.c(Look.muted));
        el.put("status", statusBar);
        statusBar.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                Runnable a = noticeAction;
                if (a == null) {                                      // nothing to answer: show the recent messages in a card instead
                    java.util.List<String> lines = new java.util.ArrayList<>(noticeLog);
                    if (lines.isEmpty()) lines.add("Nothing has been reported yet. Messages about updates, imports and problems will be listed here.");
                    Sheet.list(frame, "Recent messages", "The newest message is first. The list is cleared when the program closes.", lines);
                    return;
                }
                notice("", null);              // answered, so it goes away
                a.run();
            }
        });
        chipHost = new JPanel(new FlowLayout(FlowLayout.RIGHT, 22, 0));
        chipHost.setOpaque(false);
        updateHost = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        updateHost.setOpaque(false);
        el.put("chips", chipHost);
        el.put("app-update", updateHost);
        return bar;
    }

    private final java.util.Map<String, JComponent> el = new java.util.HashMap<>();      // the named parts of the window (see Arrange)
    private JPanel updateHost;
    private app.achievementtracker.core.AppUpdate.Info foundUpdate;
    private String updateNote = "";

    /**
     * The program update card in the bottom bar, at the right. On the Settings page it is always there (version and Check for updates);
     * on every other page it appears only when a newer version has been found, with an Install and restart button.
     */
    private void refreshUpdateCard() {
        if (updateHost == null) return;
        updateHost.removeAll();
        final boolean has = foundUpdate != null, onSettings = "settings".equals(page);
        if (has || onSettings) {
            Look.Card c = new Look.Card(new FlowLayout(FlowLayout.RIGHT, 12, 0), 5, 12, true) {
                @Override protected void paintComponent(Graphics g0) {
                    super.paintComponent(g0);
                    if (has) {
                        Graphics2D g = (Graphics2D) g0.create();
                        Look.aa(g);
                        g.setColor(Look.c(Look.acc));
                        g.setStroke(new BasicStroke(2f));
                        g.draw(new Look.RR(1, 1, getWidth() - 2, getHeight() - 2, 12, 12));
                        g.dispose();
                    }
                }
            };
            String msg = has ? "Version " + foundUpdate.version + " is available" : updateNote.isEmpty() ? "Version " + AppUpdater.current() : updateNote;
            c.add(Look.label(msg, 13, has ? Look.acc : Look.text, true));
            if (onSettings) c.add(Look.button("Check for updates", false, e -> checkForUpdateNow()));
            if (has) c.add(Look.button("Install and restart", true, e -> installUpdate(foundUpdate)));
            updateHost.add(c);
        }
        updateHost.revalidate();
        updateHost.repaint();
    }

    private void checkForUpdateNow() {
        updateNote = "Checking...";
        refreshUpdateCard();
        final String link = AppUpdater.feed(store);
        Thread th = new Thread(() -> {
            String m;
            app.achievementtracker.core.AppUpdate.Info i = null;
            try { i = AppUpdater.check(store, link); m = i == null ? "You have the newest version (" + AppUpdater.current() + ")" : ""; }
            catch (java.io.IOException ex) { m = ex.getMessage(); }
            final String mm = m; final app.achievementtracker.core.AppUpdate.Info ii = i;
            SwingUtilities.invokeLater(() -> { updateNote = mm; foundUpdate = ii; refreshUpdateCard(); });
        }, "app-update-now");
        th.setDaemon(true);
        th.start();
    }

    private static JComponent chip(String label, String value) {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 0));
        p.setOpaque(false);
        boolean dark = Look.skin != null && Look.skin.statusStyle.equals("taskbar") && Look.skin.taskbarGradient != null;     // text on a coloured taskbar
        JLabel a = Look.label(label.toUpperCase(java.util.Locale.ROOT), 10, dark ? 0xDCE8FF : Look.muted, true);
        JLabel b = Look.label(value, 15, dark ? 0xFFFFFF : Look.text, true);
        a.setHorizontalAlignment(SwingConstants.RIGHT);
        b.setHorizontalAlignment(SwingConstants.RIGHT);
        p.add(a);
        p.add(b);
        return p;
    }

    /** Refreshes the status bar text and the total chips in the header for the page that is showing. */
    private void showTotals() {
        if (statusBar == null || chipHost == null) return;
        statusBar.setText(busyText.isEmpty() ? " " : busyText);
        statusBar.setCursor(Cursor.getPredefinedCursor(noticeAction != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        statusBar.setForeground(Look.c(noticeAction != null ? Look.acc : Look.muted));
        chipHost.removeAll();
        if (page.equals("steam") || page.equals("retro") || page.equals("buy") || page.equals("favs")) {
            Grid p = current();
            GridData view = p.view(), base = p.base();
            if (view != null && base != null) {
                chipHost.add(chip("Showing", view.rows.size() == base.rows.size() ? Look.num(view.rows.size()) : Look.num(view.rows.size()) + " of " + Look.num(base.rows.size())));
                String[] t = view.totals();
                for (int i = 0; i < t.length; i++) {
                    if (t[i].isEmpty() || i == 0 || (i == 1 && view.cols.get(0).id.equals("prio")) || view.cols.get(i).id.equals("appid")) continue;
                    String shown = t[i];
                    if (view.kind.equals("retro")) {              // only the totals that belong to the chosen count: hardcore leaves out the regular count and softcore points, regular leaves out the hardcore ones
                        String cid = view.cols.get(i).id;
                        boolean hcOn = "1".equals(store.pref("ra_hc", "0"));
                        if (hcOn ? (cid.equals("got") || cid.equals("ptsSc")) : (cid.equals("hc") || cid.equals("ptsHc") || cid.equals("ptsTrue"))) continue;
                    }
                    if (view.kind.equals("retro") && view.rows.size() == base.rows.size()) {         // the whole list: show your all-time totals from RetroAchievements, not a sum of the games checked so far
                        String id = view.cols.get(i).id, acct = id.equals("ptsHc") ? "ra_pts_hc" : id.equals("ptsSc") ? "ra_pts_sc" : id.equals("ptsTrue") ? "ra_pts_retro" : "";
                        if (!acct.isEmpty()) { try { long v = Long.parseLong(store.pref(acct, "-1")); if (v >= 0) shown = Look.num(v); } catch (NumberFormatException e) { /* keep the sum */ } }
                    }
                    chipHost.add(chip(view.cols.get(i).title, shown));
                }
            }
        } else {
            java.util.Map<String, Long> m = app.achievementtracker.core.Metrics.compute(store, now(), tz());
            chipHost.add(chip("Steam games", Look.num(m.get("games"))));
            chipHost.add(chip("Achievements", Look.num(m.get("ach"))));
            chipHost.add(chip("Games finished", Look.num(m.get("done"))));
            chipHost.add(chip("Hours", Look.num(m.get("hours"))));
            Xp.Profile xp = Xp.profile(store);
            chipHost.add(chip("Level", (xp.prestige > 0 ? "\u2605" + xp.prestige + " " : "") + xp.level));
        }
        chipHost.revalidate();
        chipHost.repaint();
        refreshUpdateCard();
    }



    // ---- update ---------------------------------------------------------------------------------

    /** Pulls fresh data for Steam and RetroAchievements on a background thread, then reports what changed. When quiet, no message is shown for nothing new or missing details. */
    private void startUpdate(final boolean quiet) {
        if (busy) return;
        if (!Updater.steamSet(store) && !Updater.retroSet(store)) { if (!quiet) { Sheet.message(frame, "Add your Steam or RetroAchievements details in Settings first."); settings(); } return; }
        busy = true;
        updateBtn.setEnabled(false);
        updateBtn.setText("Updating...");
        final long[] before = snapshot();
        new SwingWorker<Updater.Outcome, String>() {
            @Override protected Updater.Outcome doInBackground() {
                Updater.Outcome o = Updater.run(store, s -> publish(s));
                try { store.flush(); } catch (Exception e) { o.message += " Could not save: " + e.getMessage(); }
                return o;
            }
            @Override protected void process(List<String> chunks) { say(chunks.get(chunks.size() - 1)); }
            @Override protected void done() {
                busy = false;
                updateBtn.setEnabled(true);
                updateBtn.setText("Update now");
                libraryNew = false;
                updateBtn.setVisible(false);
                checkLibrary();                                                     // shows the button again only if more is waiting
                try {
                    Updater.Outcome o = get();
                    say(o.message.isEmpty() ? "Updated just now." : o.message);
                    StringBuilder rep = new StringBuilder();
                    for (Alerts.Alert a : o.alerts) rep.append(a.title).append(a.body().isEmpty() ? "" : " - " + a.body().replace('\n', ' ')).append('\n');
                    if (!o.message.isEmpty()) rep.append(o.message).append('\n');
                    if (rep.length() == 0) rep.append("Nothing new this time.\n");
                    store.setPref("last_report", rep.toString());
                    celebrate(before, snapshot());
                    store.setPref("last_report_at", new java.text.SimpleDateFormat("MMM d, h:mm a").format(new java.util.Date()));
                    changed();
                    shareNow();
                    if ("1".equals(store.pref("n_on", "0"))) for (Alerts.Alert a : o.alerts) if (Alerts.enabled(store, "n", a.kind)) notifyDesktop(a.title, a.body());
                    if (!o.removed.isEmpty()) {
                        int n = o.removed.size();
                        Sheet.list(frame, n + " game" + (n == 1 ? " was" : "s were") + " removed",
                            "These are no longer in your Steam library, so they were taken out of the app along with their achievements. If one of them should still be here, check that it is on your Steam account and that your game details are public, then update again.", o.removed);
                    }
                    if (!o.failures.isEmpty()) {
                        int n = o.failures.size();
                        Sheet.list(frame, n + " game" + (n == 1 ? "" : "s") + " could not be scanned",
                            "These were skipped this time and will be tried again on the next update. An error 500 means the site had a problem with that game; it usually clears up by itself.", o.failures);
                    }
                } catch (Exception e) { say("Update failed: " + e.getMessage()); }
            }
        }.execute();
    }

    @Override public Hub hub() { return hub; }

    /** Makes the profile that friends get when they connect (built here, on the screen thread, because it reads your data). */
    @Override public void shareNow() {
        if (hub == null) return;
        long now = System.currentTimeMillis();
        hub.setSnapshot(app.achievementtracker.core.Social.snapshot(store, now, java.util.TimeZone.getDefault().getOffset(now)));
    }

    /** Connects to the friends server (when signed in) and keeps the shared profile fresh. */
    @Override public void startHub() {
        if (!app.achievementtracker.core.Social.on(store)) return;
        shareNow();
        hub.start();
        hub.setListener((what, who, text) -> SwingUtilities.invokeLater(() -> {
            boolean active = frame.isActive();
            if (chat != null && "chat".equals(page)) chat.rebuild();
            if ((what.equals("request") || what.equals("online")) && friends != null && "friends".equals(page)) friends.rebuild();
            boolean looking = "chat".equals(page) && active;              // reading the chat already
            String title, line, pref, def;
            switch (what) {
                case "invite": title = "Party invite"; line = who + " invited you to the party \"" + text + "\""; pref = "ns_invite"; def = "1"; break;
                case "party": title = "Party message"; line = who + ": " + text; pref = "ns_party"; def = "0"; break;
                case "request": title = "Friend request"; line = who + " wants to be your friend"; pref = "ns_request"; def = "1"; break;
                case "online": title = "Friend online"; line = who + " is online"; pref = "ns_online"; def = "1"; break;
                default: title = "New message from " + who; line = who + ": " + text; pref = "ns_dm"; def = "1";
            }
            boolean chatKind = what.equals("dm") || what.equals("party") || what.equals("invite");
            boolean seen = chatKind ? looking : what.equals("request") ? active && "friends".equals(page) : active;      // already in front of them
            final Runnable open = what.equals("request") || what.equals("online") ? () -> { show("friends"); frame.toFront(); }
                : () -> { show("chat"); if (chat != null) chat.focus(what, who); frame.toFront(); };
            if (!seen || what.equals("online")) notice(line, open);
            if (!seen && "1".equals(store.pref("n_on", "0")) && "1".equals(store.pref(pref, def))) notifyDesktop(title, what.equals("dm") ? text : line);
        }));
        if (shareTimer == null) { shareTimer = new javax.swing.Timer(5 * 60 * 1000, e -> shareNow()); shareTimer.start(); }
    }

    private javax.swing.Timer shareTimer;

    /** {achievements, finished games, level} right now. */
    private long[] snapshot() {
        long ach = 0, done = 0;
        for (app.achievementtracker.core.Models.Game g : store.games()) if (g.total > 0) { ach += g.collected; if (g.done()) done++; }
        for (app.achievementtracker.core.Models.RetroGame g : store.retroGames()) { ach += g.collected; if (g.total > 0 && g.done()) done++; }
        return new long[]{ach, done, Xp.profile(store).absLevel};
    }

    /** A sound and confetti when an update brought a level up or a finished game; a soft ping for new achievements. */
    private void celebrate(long[] a, long[] b) {
        boolean confetti = !"0".equals(store.pref("confetti_on", "1"));
        if (b[2] > a[2]) { Sfx.play(store, "level"); if (confetti) Confetti.burst(frame); }
        else if (b[1] > a[1]) { Sfx.play(store, "finish"); if (confetti) Confetti.burst(frame); }
        else if (b[0] > a[0]) Sfx.play(store, "ping");
    }

    @Override public boolean restartApp() {
        try { AppUpdater.relaunchAfterExit(); } catch (Exception e) { return false; }
        quit();
        return true;
    }

    private void quit() {
        flush();
        if (tray != null) { try { SystemTray.getSystemTray().remove(tray); } catch (Exception e) { /* closing anyway */ } }
        frame.dispose();
        System.exit(0);
    }

    private void showWindow() {
        frame.setVisible(true);
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        frame.toFront();
        frame.requestFocus();
    }

    /** The tray icon (made once): click to open the window, right-click for Open, Update now and Quit. False when this computer has no tray. */
    private boolean ensureTray() {
        try {
            if (tray != null) return true;
            if (!SystemTray.isSupported()) return false;
            fresh = true;
            Image img = null;
            try (java.io.InputStream in = DesktopApp.class.getResourceAsStream("/icon32.png")) { if (in != null) img = javax.imageio.ImageIO.read(in); } catch (Exception e) { /* drawn below */ }
            if (img == null) {
                img = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = (Graphics2D) img.getGraphics();
                g.setColor(Look.c(Look.acc));
                g.fillOval(1, 1, 14, 14);
                g.dispose();
            }
            PopupMenu menu = new PopupMenu();
            MenuItem open = new MenuItem("Open Achievement Tracker");
            open.addActionListener(e -> SwingUtilities.invokeLater(this::showWindow));
            MenuItem upd = new MenuItem("Update now");
            upd.addActionListener(e -> SwingUtilities.invokeLater(() -> startUpdate(false)));
            MenuItem exit = new MenuItem("Quit");
            exit.addActionListener(e -> SwingUtilities.invokeLater(this::quit));
            menu.add(open);
            menu.add(upd);
            menu.addSeparator();
            menu.add(exit);
            TrayIcon t = new TrayIcon(img, "Achievement Tracker", menu);
            t.setImageAutoSize(true);
            t.addActionListener(e -> SwingUtilities.invokeLater(this::showWindow));      // double-click
            t.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (e.getButton() == java.awt.event.MouseEvent.BUTTON1 && e.getClickCount() == 1) SwingUtilities.invokeLater(DesktopApp.this::showWindow); }
            });
            SystemTray.getSystemTray().add(t);
            tray = t;
            return true;
        } catch (Exception e) { return false; }
    }

    @Override public String testNotice(String title, String body) {
        try {
            if (toastWanted()) {
                String why = Toast.show(title, body);
                if (why.isEmpty()) return "";
                String tr = trayNotice(title, body);
                return tr.isEmpty() ? "Windows notifications did not work (" + why + "), so the tray pop-up was used instead." : "Windows notifications did not work (" + why + "). " + tr;
            }
            return trayNotice(title, body);
        } catch (Exception e) { return String.valueOf(e); }
    }

    private String trayNotice(String title, String body) {
        if (!SystemTray.isSupported()) return "This system has no tray, so there is nowhere to show notifications.";
        if (!ensureTray()) return "The tray icon could not be created.";
        pop(title, body);
        return "";
    }

    private boolean toastWanted() { return (Toast.supported() || Toast.linux()) && !"0".equals(store.pref("toast_on", "1")); }

    private void notifyDesktop(final String title, final String body) {
        if (toastWanted()) {                                              // a real Windows notification; the tray balloon is the fallback
            Thread t = new Thread(() -> { if (!Toast.show(title, body).isEmpty()) SwingUtilities.invokeLater(() -> trayFallback(title, body)); }, "toast");
            t.setDaemon(true);
            t.start();
            return;
        }
        trayFallback(title, body);
    }

    private void trayFallback(String title, String body) {
        try {
            if (!SystemTray.isSupported()) return;
            if (!ensureTray()) return;
            pop(title, body);
        } catch (Exception e) { /* notifications are optional */ }
    }

    /** Shows the pop-up; right after the icon is made it waits a moment first, . */
    private void pop(final String title, final String body) {
        final boolean wait = fresh;
        fresh = false;
        Thread t = new Thread(() -> {
            try {
                if (wait) Thread.sleep(1500);
                tray.displayMessage(title, body, TrayIcon.MessageType.INFO);
            } catch (Exception e) { /* notifications are optional */ }
        }, "notify");
        t.setDaemon(true);
        t.start();
    }

    private void scheduleAuto() {
        if (autoTimer != null) autoTimer.stop();
        int min = parse(store.pref("auto_min", "0"));
        if (min <= 0) return;
        autoTimer = new javax.swing.Timer(min * 60 * 1000, e -> startUpdate(true));
        autoTimer.setRepeats(true);
        autoTimer.start();
    }

    private void importHere() {
        if (page.equals("retro")) importWantToPlay(); else importLibrary();
    }

    private void importLibrary() {
        if (!Updater.steamSet(store)) { Sheet.message(frame, "Add your Steam key and ID in Settings first."); settings(); return; }
        say("Importing your Steam library...");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                try {
                    app.achievementtracker.core.Tracker.LibraryResult r = new app.achievementtracker.core.Tracker(new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", "")), store).importLibrary();
                    store.flush();
                    return "Steam library: added " + r.added + " games, " + r.alreadyThere + " were already here." + (r.added > 0 ? " Press Update now to fill in their achievements." : "");
                } catch (ApiException e) { return "Steam library: " + e.getMessage(); }
                catch (Exception e) { return "Steam library failed: " + e; }
            }
            @Override protected void done() { try { say(get()); } catch (Exception e) { say(e.toString()); } changed(); checkLibrary(); }
        }.execute();
    }

    private void importWantToPlay() {
        if (!Updater.retroSet(store)) { Sheet.message(frame, "Add your RetroAchievements user and key in Settings first."); settings(); return; }
        say("Importing your Want to Play list...");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                try {
                    app.achievementtracker.core.RetroTracker.WantResult r = new app.achievementtracker.core.RetroTracker(new app.achievementtracker.core.RaClient(new DesktopHttp(), store.pref("ra_user", ""), store.pref("ra_key", "")), store).importWantToPlay();
                    store.flush();
                    return "Want to Play: added " + r.added + " games, " + r.alreadyThere + " were already here." + (r.added > 0 ? " Press Update now to fill in their points and pictures." : "");
                } catch (ApiException e) { return "Want to Play: " + e.getMessage(); }
                catch (Exception e) { return "Want to Play failed: " + e; }
            }
            @Override protected void done() { try { say(get()); } catch (Exception e) { say(e.toString()); } changed(); }
        }.execute();
    }

    private void importWishlist() {
        if (!Updater.steamSet(store)) { Sheet.message(frame, "Add your Steam key and ID in Settings first."); return; }
        say("Importing your wishlist...");
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                try {
                    Wishlist.Result r = Wishlist.importInto(new SteamClient(new DesktopHttp(), store.pref("key", ""), store.pref("steam", "")), store);
                    String msg = "Wishlist: added " + r.added + ", already on your list " + r.alreadyThere + ", skipped " + r.owned + " you own.";
                    if (!r.gone.isEmpty()) {                                  // games that left your wishlist: ask before taking them off the buy list
                        final StringBuilder names = new StringBuilder();
                        for (int i = 0; i < r.gone.size() && i < 12; i++) names.append("\n  ").append(r.gone.get(i).name);
                        if (r.gone.size() > 12) names.append("\n  and ").append(r.gone.size() - 12).append(" more");
                        final boolean[] yes = {false};
                        try { SwingUtilities.invokeAndWait(() -> yes[0] = Sheet.confirm(frame, r.gone.size() + " game" + (r.gone.size() == 1 ? " is" : "s are") + " no longer on your Steam wishlist:" + names + "\n\nRemove " + (r.gone.size() == 1 ? "it" : "them") + " from your To buy list?", "Wishlist", "Remove")); } catch (Exception e) { /* keep them */ }
                        if (yes[0]) msg += " Removed " + Wishlist.removeGone(store, r) + " that left your wishlist.";
                    }
                    store.flush();
                    return msg;
                } catch (ApiException e) { return "Wishlist: " + e.getMessage(); }
                catch (Exception e) { return "Wishlist failed: " + e; }
            }
            @Override protected void done() { try { say(get()); } catch (Exception e) { say(e.toString()); } refresh(); }
        }.execute();
    }

    // ---- game detail ----------------------------------------------------------------------------

    private void buyOverview(int key) {
        String name = "";
        for (app.achievementtracker.core.Models.BuyItem b : store.buy()) if (b.appid == key) name = b.name;
        StorePage.show(this, key, name);
    }

    private void detail(final int key, String kind) { GameInfo.show(this, key, kind); }

    // ---- settings ---------------------------------------------------------------------------------

    private void settings() { show("settings"); }

    @Override public void openSettings(String section) { show("settings"); settingsPage.open(section); }

    @Override public void say(String s) { notice(s, null); }

    private Runnable noticeAction;               // what clicking the bottom-left message does, when it can do anything
    private javax.swing.Timer noticeTimer;

    /** A message in the bottom left. It clears itself after 60 seconds (not while an update is still running) and, with an action, can be clicked. */
    private final java.util.LinkedList<String> noticeLog = new java.util.LinkedList<>();

    private void notice(String s, Runnable action) {
        if (s != null && !s.trim().isEmpty() && (noticeLog.isEmpty() || !noticeLog.getFirst().endsWith("  " + s.trim()))) {
            noticeLog.addFirst(new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()) + "  " + s.trim());
            while (noticeLog.size() > 40) noticeLog.removeLast();
        }
        busyText = s;
        noticeAction = s == null || s.trim().isEmpty() ? null : action;
        if (noticeTimer != null) noticeTimer.stop();
        if (s != null && !s.trim().isEmpty()) {
            noticeTimer = new javax.swing.Timer(60_000, e -> { if (!busy && busyText.equals(s)) { busyText = ""; noticeAction = null; if (statusBar != null) showTotals(); } });
            noticeTimer.setRepeats(false);
            noticeTimer.start();
        }
        if (statusBar != null) showTotals();
    }

    @Override public void storeCountryChanged() {
        refresh();
        checkPricesNow();
    }

    @Override public void settingsSaved() { flush(); scheduleAuto(); changed(); }

    private static int parse(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; } }

    /**
     * The bottom-left message. When it is too long for the room it has, it slides along once so it can be read to the end, then clears itself.
     */
    private static final class StatusLabel extends JLabel {
        private final Runnable done;
        private int offset, hold;
        private boolean sliding;
        private final javax.swing.Timer timer;
        StatusLabel(Runnable done) {
            super(" ");
            this.done = done;
            setOpaque(false);
            setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 12, 4, 12));
            timer = new javax.swing.Timer(30, e -> tick());
            addComponentListener(new java.awt.event.ComponentAdapter() { @Override public void componentResized(java.awt.event.ComponentEvent e) { consider(); } });
        }
        private int textW() { return getFontMetrics(getFont()).stringWidth(getText()); }
        private int inner() { return getWidth() - 24; }
        @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); return new Dimension(Math.max(d.width, Math.round(260 * Look.scale)), d.height); }
        private void consider() {
            if (sliding || getText().trim().isEmpty() || getWidth() <= 24 || textW() <= inner()) return;
            sliding = true; offset = 0; hold = 30;                 // a short pause before it starts to move
            timer.start();
        }
        private void tick() {
            int max = textW() - inner() + 6;
            if (max <= 0) { halt(); return; }
            if (hold > 0) { hold--; if (hold == 0 && offset >= max) { halt(); done.run(); } return; }
            if (offset < max) { offset = Math.min(max, offset + 2); repaint(); if (offset >= max) hold = 40; }
        }
        private void halt() { if (timer != null) timer.stop(); sliding = false; offset = 0; repaint(); }
        @Override public void setText(String t) {
            if (t != null && t.equals(getText())) return;
            halt();
            super.setText(t);
            if (timer != null) SwingUtilities.invokeLater(this::consider);
        }
        @Override public void removeNotify() { timer.stop(); super.removeNotify(); }
        @Override public Dimension getMinimumSize() { return new Dimension(0, super.getMinimumSize().height); }
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D c = (Graphics2D) g0.create();                                          // the message sits in a small card of its own
            Look.aa(c);
            Look.chrome(c, 0, 0, getWidth(), getHeight(), 10, Look.card, Look.line, true);
            c.dispose();
            if (!sliding) { super.paintComponent(g0); return; }
            Graphics2D g = (Graphics2D) g0.create();
            Look.aa(g);
            g.setFont(getFont());
            g.setColor(getForeground());
            g.clipRect(12, 0, inner(), getHeight());
            FontMetrics fm = g.getFontMetrics();
            g.drawString(getText(), 12 - offset, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }
}
