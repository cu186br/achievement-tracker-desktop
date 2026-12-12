package app.achievementtracker.desktop;

import app.achievementtracker.core.Store;

import javax.swing.JFrame;

/** What the screens need from the main window. */
interface Ctx {
    Store store();

    JFrame frame();

    /** Data changed: redraw the screens (and save soon). */
    void changed();

    /** Looks changed (theme, colours, text size): rebuild the whole window. */
    void restyle();

    Hub hub();

    /** Refreshes the profile that friends receive. */
    void shareNow();

    /** Connects to the friends server (when signed in). */
    void startHub();

    /** A message for the line along the bottom of the window. */
    void say(String message);

    /** Shows a desktop notification now, ignoring the notification settings (for the Developer tools). Returns "" or why it could not be shown. */
    String testNotice(String title, String body);

    /** The store country changed: prices and store pages are read again for it. */
    void storeCountryChanged();

    /** Settings were saved: restart the timer, redraw. */
    void settingsSaved();

    /** Shows the Settings page on one section (for example "look"). */
    void openSettings(String section);

    /** Downloads and installs a newer version of the program, then restarts it. */
    void installUpdate(app.achievementtracker.core.AppUpdate.Info info);

    /** Developer tools: shows the first-launch setup card without saving anything. */
    void previewSetup();

    /** Runs the same update as the Update now button (does nothing while one is already running). */
    default void updateNow() { }

    /** Closes the program and starts it again (so a restored backup is loaded cleanly). Returns false when it cannot restart itself. */
    default boolean restartApp() { return false; }

    /** Shows the What's new card (force: the newest entries, for the Developer tools). */
    default void whatsNew(boolean force) { }

    /** Starts the guided tour. */
    default void tour() { }

    long now();

    long tz();
}
