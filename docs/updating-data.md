# Updating your data

## Update now

The **Update now** button (top right) appears when the program finds something to update: a new game in your Steam library, or one played since the last check. It looks every few minutes and whenever you come back to the window, and the button hides again when everything is up to date. (**More > Update now**, the tray menu and F5 always work.) It checks every game that is new, was played since the last check, or is stale, and keeps going until all are done. Progress shows in the status line at the bottom. Shortcut: **F5** or **Ctrl+R**.

The program can also update by itself every N minutes while it is open (Settings > Updating > "Update by itself every"; 0 means only when you press the button), or in the background from the system tray.

## Importing

| Button | What it does |
|---|---|
| **Import library** | Adds every Steam game you own straight away. |
| **Import Want to Play** | Adds your RetroAchievements Want to Play list. |
| **Import wishlist** (To buy) | Adds your Steam wishlist to the To buy list, and offers to remove games that are no longer on it (games you added by name are never removed). |

Imports skip games you already have. The next update fills in achievements, points and pictures.

## After an update

Depending on your settings you may get sounds, confetti, desktop notifications and Discord posts for what changed: new unlocks, finished games, goals reached, rare achievements, level ups, badges, challenges. The **first** update only notes where you are, so a big library does not announce old achievements.

## The system tray

Closing the window asks whether to keep running in the tray (so updates carry on) or to close completely. Choose once or tick "Ask me each time". Right-click the tray icon to open the program or quit. Change this in Settings > Updating.

## What each update reads

| Source | Data |
|---|---|
| Steam Web API | Owned games, play time, achievement progress, rarity |
| Steam Store | Prices and store pages for the To buy list (checked every few hours) |
| RetroAchievements Web API | Retro games, hardcore progress, points, images |

Steam game details must be public. Demos, playtests and betas are skipped by default (Settings > Accounts).

## If an update runs into trouble

The status line explains what happened. A Discord warning can be sent (at most one every six hours; switch it off under "Post when"). Common causes are a wrong key, private Steam game details, or no internet. See [Troubleshooting](troubleshooting.md).

## Updating the program itself

That is separate: see [Settings > About and help](settings.md#about-and-updates).

## Library changes and the full pull

An update compares your Steam library with the app. Games you no longer own are removed with their achievements, and a pop-up lists them. If Steam returns an empty library, or most of it vanishes at once, nothing is removed. The first update after a new version that needs more data reads every game again (including achievement sets).
