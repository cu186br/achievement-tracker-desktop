# Getting started

This page takes you from nothing to a full library. It should take about five minutes.

## 1. Install

| You have | Do this |
|---|---|
| **Windows** | Run `AchievementTracker-Setup.exe`. It installs for your user only (no administrator needed), adds a Start menu entry and an optional desktop shortcut, includes its own Java, and can be uninstalled from Windows Settings. |
| **Windows, no installer** | Install Java 17 or newer from [adoptium.net](https://adoptium.net), then double-click `desktop/run.bat` or run `java -jar achievement-tracker.jar`. |
| **Mac or Linux** | Install Java 17 or newer, then run `sh desktop/run.sh` or `java -jar achievement-tracker.jar`. |

The program needs a folder it can write to, because it updates itself by replacing its own jar. The installer's per-user folder is fine. A folder such as `C:\Program Files` is not (updates would fail; everything else works).

## 2. Make your keys

**Steam (required for Steam games)**

1. Go to <https://steamcommunity.com/dev/apikey>, sign in, give any domain name (for example `localhost`) and copy the key.
2. In Steam, open your profile > **Edit Profile** > **Privacy Settings** and set **Game details** to **Public**. Without this Steam will not tell the program what you own or which achievements you have.
3. Find your Steam ID (a 17-digit number) or use your custom profile name (the part after `/id/` in your profile address).

**RetroAchievements (optional)**

1. Make an account on retroachievements.org.
2. Open your name > **Settings** and copy your **Web API key** from the Keys section.
3. You need your user name and the key.

Your keys are saved only in the data file on your own computer.

## 3. First run

Start the program. A start-up animation plays and, with no accounts set up, a short card asks for:

- your Steam **Web API key**,
- your **Steam ID or profile name**,
- optionally your RetroAchievements **user name** and **key**.

Press the button to save and start the first update. You can change any of this later in **Settings > Steam** and **Settings > RetroAchievements**.

## 4. Fill the library

- Press **Update now** (top right; it shows up when there is something to update, or use F5 or More > Update now). The program checks every game that is new, was played since the last check, or is stale, and carries on until all are done. A status line at the bottom shows progress.
- Or press **Import library** on the Steam tab first. That adds every Steam game you own straight away; the next update fills in achievements and pictures. **Import Want to Play** does the same for your RetroAchievements list.

The first update only notes where you are. It does not announce old finished games on Discord or with confetti.

## 5. Have a look around

- **Profile** shows your level and cards you can drag around. See [The pages](pages.md).
- **Library** lists your games. Double-click one for details. See [Game lists](game-lists.md).
- **Settings > Appearance** changes the theme. See [Themes](themes-guide.md).
- Press **Ctrl+K** to jump to any game or page by typing part of its name.

## Closing the window

When you close the window, the program asks whether to keep running in the **system tray** (so updates and notifications carry on) or to close completely. Tick the box to remember your choice. Change it later in **Settings > Updating > Closing the window**. To quit completely from the tray, right-click the tray icon.

## Common first-run problems

| Problem | Fix |
|---|---|
| Steam games stay empty | Your Steam game details are private, or the key or ID is wrong. Fix it in Settings > Steam. |
| "Access denied" or 403 from Steam | The key is wrong or was revoked. Make a new one. |
| A game has no achievements | Many games have none. Use **Hide games with no achievements** on the Library page. Demos, playtests and betas are skipped by default (Settings > Steam). |
| Nothing happens on double-click (jar) | Java is not installed or is older than 17. Run `java -version` in a terminal. |
| A themed window looks odd | Try Settings > Appearance > Themes and choose the built-in look to compare. |

More in [Troubleshooting and FAQ](troubleshooting.md).

Once the set-up card is filled in or skipped, the program starts a short [guided tour](settings.md#guided-tour) of every page and control by itself. You can start it again from Settings at any time.
