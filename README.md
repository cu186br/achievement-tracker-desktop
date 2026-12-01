# Achievement Tracker (Android app)

See [ABOUT.md](ABOUT.md) for what the tool is for and the libraries and APIs it uses.

A standalone Android app that tracks your Steam achievements on its own. No spreadsheet, no server.
It talks only to the official Steam Web API.

## Design

- **No third-party libraries.** The app has no dependencies at all: its own JSON parser, the platform's
  `HttpURLConnection`, SQLite through Android's own classes, and Android's own views.
- **Two layers.** `core/` is plain Java with no Android code (Steam client, update logic, JSON, models).
  `ui/` is a thin Android layer (screens, SQLite storage, network).
- **Tested core.** `core-tests/run.sh` compiles the core with plain `javac` and runs the tests with no
  libraries and no network.

## What it does now

The screens are laid out like the mobile web page, with the same colours and themes.

- **Overview:** completion ring, stat tiles (games at 100%, hours, this week, backlog), Almost there, Quick wins, a progress chart (30 days, 90 days, all), milestones, backlog status bar, recent unlocks and recently played.
- **Retro:** your RetroAchievements games with collected, hardcore and points tiles, search, All unlocks or Hardcore only, sort (closest to 100%, A to Z, most points), and a detail page with the game's icon and screenshot, your note and the missing achievements easiest first with points. Overview's Almost there, Recent unlocks and Milestones include Retro games.
- **Retro import:** Import my Want to Play list on the Retro tab adds those games (with their achievement counts); Update now then fills in points, pictures and missing achievements.
- **Games:** search, status chips (Active, Idle, Backlog, Completed), sort (closest to 100%, A to Z, most hours, recently played), status pills and progress bars.
- **Game detail:** banner, progress, your status (tap one; tap it again to go back to automatic), notes, the missing achievements easiest first with the share of players who have each, and the store page.
- **To buy:** banner cards, search, add a game by name, import your Steam wishlist (skips games you own, keeps your Steam order), tap a card to open its store page or remove it.
- **Options:** Steam and RetroAchievements details with test buttons, themes (Dark, Black, Light, Midnight, Forest, Mocha, Paper, Custom, Match phone), your own theme colours with red, green and blue sliders, and 16 preset accent colours (or your own), accent colour, Discord and Patreon links.
- **Update now** re-checks only games that are new, were played since the last check, or are over 14 days stale (60 per run).
- **Alerts:** after every update the app announces games you finished (Steam 100%, RetroAchievements completed or mastered) and goals you passed (Steam achievements, games completed, hours, games mastered, RetroAchievements points). They go to your phone as notifications and/or to a Discord channel through a webhook, each with its own on/off switch in Options > Alerts, plus test buttons. The first update only notes where you are, and goals are not judged while games are still being checked, so importing a big library does not announce old goals.
- **Background updates:** Options > Alerts can run the update by itself every 1, 3, 6, 12 or 24 hours (Android's JobScheduler, so the phone picks the exact time and may wait to save battery). Each run checks up to 60 Steam and 40 RetroAchievements games. Alerts fire from these runs too.
- Banners use our own image loader with a memory and disk cache. No libraries.
- Tapping an option, status or button keeps your scroll position on that screen; switching screens starts at the top.

Recent unlocks fill in as games are re-checked, because the unlock time is only saved from this version on. The progress chart fills in one point per day.

## Desktop program (no row limits)

`desktop/` is a separate program for Windows, Mac and Linux that works like the sheet without Google's limits. It reuses the same tested core as the phone app (Steam, RetroAchievements, alerts, Discord) and keeps everything in one file on your computer (`~/.achievement-tracker/data.json`), so it holds as many games as your memory allows (100,000 games save in under a second).

- **Sidebar layout**: Profile, Steam, RetroAchievements, To buy, Statistics and Settings, with your level always visible.
- **Steam and To buy are banner cards.** Each Steam card shows the game's banner, its title in bold, a small coloured dot for the backlog status (the same colours as the sheet) and collected / total in the top right. To buy cards show the title and, small in the corner, the app id. Use **Sort by** (any column, ascending or descending) and Search; the list only draws what is on screen, so any size stays quick. Double-click a Steam card for the game info window.
- **Game info window**: the banner, status (change it here), collected, done, left, hours, last played and last unlock; the achievements you still need in a roomy list; and your **Notes** in a panel on the right.
- **RetroAchievements** stays a table: click a header to sort, drag columns to reorder, hide columns from **Columns**.
- **Settings page**: one card each for Steam, RetroAchievements, Updating, Discord, Discord look, Desktop notifications and Backlog status colours, with Test buttons, Show/hide for keys, and one **Save changes** button. The desktop program has no connection to the Google Sheet; the sheet stands on its own.
- **Options from the sheet, built in:** the **IDLE** threshold (days, weeks or months, or never) in Updating, and a **Discord look** card: short posts, which fields show, picture or none, a colour for each kind of post, a sender picture and a role to mention on finished games.
- **Profile**: your Steam name, picture, Steam level and join year come from the linked account (a name you type in Edit showcase wins). The main card can be **dragged by its body and resized by its right or bottom edge**; right-click it to reset. Its place is remembered.
- **Badge pop-ups** show a large badge, how far along you are and the XP it pays.
- **Game banners** come from Steam and RetroAchievements, download in the background and are kept in `~/.achievement-tracker/images`, so each downloads once.
- **XP and levels**: XP from achievements, finished games, hours and RetroAchievements mastery; levels from Newcomer up.
- **Daily challenges**: three new challenges every day, XP paid once after an update, plus a streak.
- **Badges**: 18 built-in badges, and **New badge** lets you make your own (name, icon text, colour, what it tracks and the goal).
- **Showcase**: pin up to 6 finished games and badges to your profile, name your profile, and **Save profile picture** writes it as a PNG.
- **Statistics**: totals, completion spread, achievements per day, most played, closest to 100%, RetroAchievements by console.
- **Themes and customization**: **More > Appearance** has the themes, accent swatches, your own colours, text size, row spacing and row shading, applied live.
- **RetroAchievements cards**: the game's first in-game screenshot as the background, the game icon bottom left, the title and console beside it.
- **Finished games** get a glowing border (gold, your accent colour, rainbow or none; pick it in Appearance). Mastered retro games are always gold.
- **Card size slider** above each card list (remembered), and the stats for the list sit in their own bar along the bottom of the window.
- **Profile page**: every card (profile, challenges, showcase, badges) can be dragged and resized, and they never overlap (a **Reset layout** button on the page puts them all back): the others bounce away from the side you push them on; right-click for Reset.
- **Tab animation**: pages fade and slide in when you switch.
- **Levels page**: your level and XP, how every kind of XP is earned, the level road from 1 to 100 with titles, every badge with its XP, and prestige. The top level is 100 (495,000 XP); at 100 you can **Prestige**: your level resets to 1 and you gain a star (Bronze, Silver, Gold, Platinum, Diamond, Mythic). Everything else you earned stays.
- **Pictures** are saved in `~/.achievement-tracker/images` the first time, shrunk once, kept in memory and loaded in the background as soon as a list opens, so cards do not flicker while you scroll.
- **Start-up animation:** a trophy badge draws itself (rings, cup, ribbon, a glint) while the app opens.
- **Profile, Statistics and Levels animate** when you open them: numbers count up, bars and the level ring fill.
- **Profile cards snap** to the page edges and to each other when you drag or resize them close, and the bounce is tighter.
- **Steam banners** fall back to other store pictures (and the store's own page data) when a game has no standard header. **Retro cards** now fetch every game's first in-game screenshot on the next update, so the background is the screenshot, not a copy of the icon.
- **70 built-in badges** (ladders for achievements, games finished, retro mastery, hours, library size, points, levels, prestige and streaks). **The badge maker** has starter ideas, symbol and goal shortcuts, a live preview and a plain sentence of what earns it.
- One colour picker (hue, saturation, brightness) everywhere, and a larger Appearance window.
- **Notifications**: finished games, goals, each unlock, and level ups / badges / challenges can each be turned on separately for Discord and desktop notifications.
- **Import library** (Steam page) adds every game you own straight away, without waiting for each one to be checked; **Import Want to Play** (RetroAchievements page) adds your Want to Play list. Both skip games already in the table, and **Update now** then fills in achievements, points and pictures. They are also in the **More** menu.
- A totals line along the bottom, like the sheet's totals row.
- **Update now** has no 60-game cap: it keeps going until every game is checked. It can also update by itself every N minutes while open.
- **Export table as CSV** saves the current table for Excel or Google Sheets.

The phone app does not have the profile, badges, statistics and showcase screens yet; the shared code behind them (`Xp`, `Challenges`, `Badges`, `Showcase`, `Stats`) is already in `core`.

To run it you need Java 17 or newer (free from adoptium.net). Double-click `desktop/run.bat` (Windows) or run `desktop/run.sh`. To rebuild after changing the code run `sh desktop/build.sh`. Settings are in the program (Steam key and ID, RetroAchievements, Discord).

## Google Sheet connection

The Apps Script link method is gone: the sheet script no longer has an app connection. The service account method below still works.

Optional. The app can read and write your Achievement Tracker sheet directly, with no Apps Script in between. It signs in as a Google *service account* (a robot account you create), using only Java's own crypto and the Sheets API over HTTPS.

Setup, once:
1. In the [Google Cloud console](https://console.cloud.google.com) create a project and enable the **Google Sheets API**.
2. Create a **service account**, then add a **JSON key** to it and download the file.
3. Open your sheet, click Share, and give the service account's email (it ends in `.iam.gserviceaccount.com`) **Editor** access.
4. In the app, Options > Google Sheet: paste the sheet link, check the tab names (STEAM and RETRO by default), paste the whole key file, then **Save and test**.

**Pull from sheet** brings in: statuses (kept only where they differ from the app's automatic status), games only the sheet knows about such as Family Sharing games (matched by APPID, so rows without one are skipped), your RETRO tab (each row is matched by its GAME ID first, then by name to a retro game the app already has; rows with neither are skipped and reported), and the GAMES TO BUY list. Achievement numbers from the sheet are used only for games the app has not checked itself.

**Push to sheet** writes the statuses you set in the app into BACKLOG STATUS, and adds buy-list games the sheet does not have to the end of GAMES TO BUY (and BUY APPID if present). It never changes achievement counts or other columns.

The key is stored in the app's private storage on the phone (backups are off). Anyone with the key can edit sheets shared with that service account, so share only the one sheet and keep the file private.

## Roadmap

- Nothing planned. Ideas: per-achievement unlock posts, a home screen widget.

## Building

Push to GitHub. The "Build APK" workflow runs the core tests, builds the debug APK and uploads it as an
artifact named `AchievementTracker-debug-apk` (Actions tab, open the run, download at the bottom).
Install the APK on your phone (allow installing from unknown sources).

Locally, with Android Studio or the Android SDK and Gradle 8.7: `gradle assembleDebug`.

## Status

The core is tested. The Android screens have not been compiled or run yet; the first build may need fixes.

## Desktop: recent additions

- **Grid / list toggle** on the Steam, Retro and To buy pages.
- **Showcase editor** and a tidier showcase card; the startup animation has curved ribbon text.
- **More statistics**: an "Over time" line chart (30 days / 90 days / all time) for Steam achievements, games finished, hours, Retro achievements and Retro points, a daily activity heatmap, backlog status bars, and the rarest / easiest achievements you still need. The chart fills in from the daily snapshots the app records, so it grows as you use it.

### Desktop: badges and Discord (Batch 3)

- **Badges follow the sheet's goals.** Achievements 100 to 25,000, hours 100 to 10,000, games finished 1 to 500, retro mastered 1 to 100, retro points 1,000 to 100,000, plus games owned, levels, prestige and daily-challenge streaks. Your own badges are kept. Every badge you earn also posts like a goal post.
- **Discord posts, one by one** (Settings): a title, colour and role to mention for each kind of post, with a "Send sample" button. Titles can use `{game} {done} {total} {pct} {name} {console}`.
- **New posts** (all off until you switch them on under "Post when"): rare achievements (you choose what counts as rare, default 5% of players), a weekly summary on the day you choose, and a warning when an update runs into trouble (at most one every six hours).

### Desktop: everything in one window

Badge details and the badge maker, the showcase editor, appearance, game details, colour pickers, messages, questions and "save as" all open as a card inside the main window instead of a separate pop-up. Saving a file asks for a folder and a name inside the window (the Downloads folder is the default).

### Desktop: settings cards, tab pause, trophies

- **Settings** opens as a grid of cards (Steam, RetroAchievements, Updating, Discord, Notifications, Backlog colours, Look and feel). Click one to open it inside the window; "All settings" goes back. Save changes and Revert stay at the bottom.
- **Tab switching** waits for the running animation to finish plus a pause (default 250 ms, 0 to 1000 ms under Look and feel) so animations no longer overlap.
- **Prestige trophies** on the Levels page use the six trophy pictures (`desktop/res/prestige1..6.png`, cut from your sheet with the black background removed); tiers you have not reached are greyed out. Your trophy also shows next to your name on the profile.
- **Level titles** each have a small emblem drawn in code (Newcomer to Immortal), on the level road, the sidebar level card and the profile.

### Desktop: Steam Store prices (Batch 4)

- The **To buy** cards show the current Steam Store price, the percent off when a game is on sale, and a "LOWEST SEEN" mark when it is at the lowest price the program has seen. Press **Check prices** to read them now; they are also read automatically every few hours after an update.
- Steam does not publish a game's all-time low, and SteamDB has no public interface, so "lowest seen" starts counting from the first time the program read the price (so it needs at least two readings before it will call something the lowest).
- Prices use your store country (Settings > Updating > Store country, two letters like `ca` or `us`). Sale posts (a game going on sale or hitting a new low) are off until you switch on "To buy games on sale..." under Discord or Notifications. Games added by name only have no price.
- The price columns (Price, Discount, Lowest seen) can be sorted like any other.

### Desktop: Batch 5a (navigation and safety)

- **Ctrl+K** opens quick jump: type part of a name and press Enter to open that Steam / RetroAchievements game or go to a page.
- **Right-click a card**: open details, open its store or RetroAchievements page, copy name / app id, and remove (To buy).
- **Compact mode** (Settings > Look and feel > Cards and shortcuts, then Save): smaller, tighter cards.
- Shortcuts: Ctrl+F search, F5 or Ctrl+R update, Ctrl+1..8 pages, Ctrl+, Settings.
- **Backup and restore** (Settings > Backup and restore): a copy of the data file is saved once a day (newest 14 kept) in `~/.achievement-tracker/backups`; Back up now, and Restore any copy (the current data is backed up first).

### Desktop: Batch 5b (Highlights and extras)

- **Highlights page** (new, Ctrl+2): this week (with Weekly and Yearly recap pop-ups), Goals (total achievements, games finished, hours, achievements in a week), Next to finish, Rare achievements to chase (rarest locked ones), Timeline of latest unlocks, Since your last update, Tags and Pinned games.
- **Profile**: a Recently played row at the top (click a game for its details) and a Layout menu (Standard, Stacked, Showcase on top); dragging cards still works.
- **Pins and tags**: right-click a Steam or To buy card for Pin to the top / Tags. Tags show on the card; type `#tag` in the search box (or click a tag on Highlights) to see only those games.
- **Sound and confetti**: after an update, a soft sound for new achievements, a fanfare plus confetti for a finished game or level up. Both can be switched off in Settings > Look and feel > Cards, sound and shortcuts.
- **First-run card**: with no accounts yet, a short card asks for the Steam and RetroAchievements details and starts the first update.
- The data file is now saved on a background thread so the window never waits on the disk.
- Not done: HowLongToBeat time-to-beat (it has no public interface), and drawing only changed cards (the lists still redraw as a whole, which is fast enough at 200+ games).

### Desktop: To buy store overview

- Click a To buy card (or right-click > Store overview) for a page laid out like the Steam Store: screenshot viewer with a strip of small pictures (click the big picture's left or right side to flip), header picture, description, release date, developer, publisher, platforms, genre and feature chips, Metacritic score, current price with the discount, and the lowest price seen. "Open in Steam" opens the real page.
- The details come from Steam's public store data and are kept for 3 days, so a page you have seen opens instantly. Prices follow your store country (Settings > Updating). Games added by name only have no page.

### Discord: role by name

- In Settings > Discord posts, "Role to mention" now takes the role's name (several separated by commas; `everyone` and `here` also work; a role number or pasted mention still works).
- Webhooks cannot look names up, so names need a bot: add its token and your server id under Settings > Discord, then press Check bot. The roles are read once and remembered. If a name cannot be found the post still goes out, without the ping, and the update shows why.

## Cleanup, symbol fonts and sharing
- Removed Export table as CSV and the Table rows / Alternate row shading settings.
- Statistics list cards (most played, closest, RetroAchievements, rarest, easiest) scroll when long.
- `Look.safe` swaps in a symbol-capable font for checkmarks and stars, which Segoe UI lacks (the blank box in the level road).
- Open in Steam now detects Steam from several registry keys and launches `steam://store/<id>` through `cmd /c start`; falls back to the browser only when Steam is not found.
- `desktop/windows/Make-Share-Package.bat` (copy it into the Windows build folder): makes a slim runtime with jlink, an exe that does not need Java, and `AchievementTracker-Windows.zip`. Run `Make-Share-Package.bat "path\to\launch4jc.exe"`. Not tested on Windows.
- Closing the window asks whether to minimise to the tray or close completely (with a Remember my choice box; Settings has Ask me each time).
- Installer: `desktop/windows/Make-Installer.bat` + `Installer.iss` (copy both, and app.ico, into the Windows build folder). jlink slim runtime, jpackage app folder, Inno Setup 6 wraps it into `AchievementTracker-Setup.exe` (per-user install, Start menu, optional desktop shortcut, uninstaller). Not tested on Windows.

## In-app updates
- Settings > About and updates: shows the version (`desktop/res/version.txt`), an Update link, "Check now" and "Install and restart". The program also checks 8 seconds after start and every 6 hours (asks first; "Later" skips that version). Turn off with the checkbox.
- The feed is a `latest.json` over https: `{"version","jar","sha256","notes"}`. The jar is downloaded next to the running one, checked against the sha256 and for being this program, then a small script waits for the program to exit, swaps the jar and starts it again. Data is untouched.
- Making a release: `sh desktop/release.sh 1.1.0 "https://github.com/USER/REPO/releases/download/v1.1.0/achievement-tracker.jar" "What is new"` writes `release/achievement-tracker.jar` and `release/latest.json`. Upload both to a GitHub release tagged v1.1.0. The update link is `https://github.com/USER/REPO/releases/latest/download/latest.json`; put it in `desktop/res/feed.txt` before building the installer so every install already knows it.
- Needs the install folder to be writable (the installer's per-user default is). Core logic tested (version compare, feed parsing, sha256); download and swap tested on Linux, the Windows swap script is not tested on Windows.
- Update feed: raw files in github.com/cu186br/achievement-tracker-desktop (release/latest.json + jar), pushed by Claude on request; feed.txt holds the link.

## 1.1.0
Sort bar (Alphabetical A to Z default, direction button works, RetroAchievements Regular/Hardcore count), accent-free search, Steam community page opens in Steam, hover highlight on cards, update pop-up at start-up, settings text fills the card, achievements-needed cards, smooth wheel scrolling everywhere, rounded pop-ups, Recently played as a movable card, taller profile card, badge grid scrolls, easier Tags dialog. New `Look.wrapped` (plain-text wrapping that always fills its width) replaces HTML labels where the width mattered.

## 1.1.6
Choosing a theme in Settings > Look and feel applies it straight away (the window restyles and you stay in Look and feel); Apply now only covers text size and the finished-games border.

## 1.1.7
Statistics > Over time has a Fill from earned dates button. It reads the unlock date of every achievement you already earned (Steam: one request per game with progress; RetroAchievements: the date and points of each one) and fills in the history before the first snapshot the program saved itself, so the charts, per-day bars, weekly gain and heat map start with your real past. Real snapshots are kept; filled values never go above the first real total; running it again replaces the earlier fill. Hours played cannot be filled (no date exists), so that chart starts at your first real snapshot. Core: `Backfill`, `Trend.save`, `History.save`, `RaClient.Detail.earnedAt`.

## 1.1.8
Fixed the in-app update on Windows ("batch file cannot be found"): the helper script is now run directly instead of through `start` with an empty title (Java re-quoted it), the retry loop no longer uses a block that froze its counter, the script is written as UTF-8 so a user name with accents works, and javaw is used so no console stays open. Because 1.1.6 and older have the bug, update once by replacing the jar by hand; later updates work in-app.

## 1.1.9
The small question and message pop-ups (including the update available one) are now sized from the real text height, so long text is no longer cut off.

## 1.2.0
Settings > Discord has a Price webhook (optional). Sale and lowest-price posts for the To buy list go to it, so they can have their own channel; empty means the main webhook, as before. The "sample" post for prices uses it too. Everything else still uses the main webhook. Core: `Discord.hookFor`.

## 1.2.1
To buy prices always show the currency code first, then the amount (for example CAD 9.99), on cards, in list view and in sale posts. Text in Settings, Highlights, Levels, the Steam store page and the first-run screen now wraps instead of being cut off: tick-box labels, row labels, hints beside controls (new `check()`, `row()`, `wrap()` in SettingsPanel), and the Weekly summary / Rare means row is split in two so it fits. `Prices.Info.label()` and `Prices.tag`.

## 1.3.0
New Favourites page (between To buy and Statistics; Ctrl+1 to Ctrl+9 now cover all nine pages). Right-click a Steam or RetroAchievements card and choose Add to favourites (or Remove from favourites). The page has a Steam and a RetroAchievements list with counts, and the same sort, search, list/grid view and card size as the other pages. Right-click menus (cards, the More menu, profile cards) are restyled: card colour, thin outline, roomy rows, soft highlight, thin dividers (`Look.popup`, `Look.menuItem`, `Look.menuSeparator`). Core: `Favourites`.

## 1.3.1
Sorting by Collected (and Hardcore on RetroAchievements) now orders games by how much of each game is done (collected over total), not by the bare count. Ties go to the game with more achievements; games with no achievements go last.

## 1.4.0
The per-game unlock post now matches the Google Sheet's Last played card: title "Last played: <game>", fields Hours played (Steam) or Hardcore (RetroAchievements), Achievements x / y, New since last post, and a full-width list of New achievements with their descriptions ("and N more" when there are many), the sheet's Steam blue and RetroAchievements gold colours, the game picture (large for Steam, small for RetroAchievements), a RetroAchievements footer and a timestamp. Short posts fold the numbers into one line, as on the sheet. Notifications and the report use the one-line summary. This is the "Last played (new achievements)" kind in Settings > Discord; it is still off for Discord until ticked. Core: `Alerts.lastPlayed`, more detail on `Models.Unlock`, embed footer/timestamp/thumbnail in `Discord`.

## 1.4.1
Achievement descriptions in Discord posts: the Last played card lists each new achievement with its description (now also filled from Steam's own list when the saved one had none, and the new achievements are found from their unlock times when the saved list missed them), and the Rare achievement post now shows the description too. Steam gives no description for hidden achievements, so those show only the name.

## 1.4.2
The Steam page (and the Steam list on Favourites) has a "Hide games with no achievements" tick box next to the sort controls. It is remembered, and the Showing count and totals follow it. Core: `GridData.withAchievements`.

## 1.4.3
Cards show the percentage next to the achievement count (for example 30 / 50 · 60%) in grid and list view, on Steam, RetroAchievements (follows the Regular/Hardcore count) and Favourites. It is rounded down, so an unfinished game never reads 100%. Turn it off in Settings > Look and feel > Cards ("Percentage").

## 1.5.0
- Favourites show a small heart on their card (grid and list) on Steam, RetroAchievements and Everything pages.
- Rarity: each update remembers the rare achievements you own (under 40% of players). Game details gain "Your rarest unlocks in this game" and Highlights gains "Your rarest achievements". Rarity fills as games are rechecked, or with Statistics > Fill from earned dates. Core: `Rarity`.
- "Fill from earned dates" now works four games at a time.
- Faster start: fonts and symbol checks are cached, and badge names no longer use slow HTML labels.
- A backup is saved just before the program updates itself (the restore list is in Settings > Backup and restore).

## 1.5.1
- Hover the coloured status dot on a Steam card to read the full status (for example "Status: Idle (not played for a while)"). Tooltips now match the theme.
- The start-up animation no longer writes "ACHIEVEMENT TRACKER" on the ribbon.
- Cards no longer show a second bubble repeating the collected count when sorting by Collected, Hardcore, Total or Done.
- Full screen: press F11 (or More > Full screen) to fill the screen with no window frame; F11 or Esc goes back.

## 1.5.2
The status pop-up on Steam cards is restyled: rounded box, the status colour dot, the status in bold and what it means in a softer line underneath.

## 1.5.3
Levels: the XP amounts in "How you earn XP" sit a little further from the scroll bar.

## 1.6.0
Prestige animation. When you confirm "Prestige now" on the Levels page, the window fades to dark, then the level ring fills to 100, turns to the tier colour and bursts, and that tier's trophy (Bronze to Mythic) rises out of the flash with light rays and embers. "PRESTIGE n" appears, the XP bar drains back to level 1 and the tier chip shows. Click, Enter, Space or Esc ends it at any time; the prestige is saved before it starts. It follows the same animations switch as the start-up animation (`-Dat.animations=off`) and plays the level-up sound.

## 1.6.1
Developer tools. For people on a short list (kept in the program as hashes of the Steam profile name, `desktop/res/devusers.txt`; add one with `sh desktop/devuser.sh "Steam name"`), Settings > About and updates shows a "Developer access" box. Entering the right password turns on More > Developer tools on that computer (Lock turns it off). The window has buttons for the prestige animation (any tier), confetti and sounds, sample Discord posts of every kind, prestige +1 / reset (with a backup first), a pretend update pop-up and a diagnostics copy. This keeps the menu from casual users; it is not protection against someone who edits the program.

## 1.6.2
New sounds, all made on the spot (no sound files): a two-note glassy chime for a new unlock, a rising chime arpeggio and a shimmering chord for a finished game, a bass thump, a bright run and a warm chord for a level up, and a new prestige sound (about nine seconds, a rising tone while the window fades, a heartbeat build, then a burst, chime cascade and sparkles) timed to the prestige animation, a whole tone higher for each tier. All have a little room echo and are mixed to a comfortable level. The prestige sound is made while the confirm question is on screen so it starts exactly with the animation, and it stops if you skip the animation. Developer tools has a "Prestige sound" button. Sound is still switched in Settings.

## 1.6.3
Sounds: removed the warble at the end. The pad tones no longer drift in pitch or beat against a detuned twin, the echo tail now loses its highs on every pass so it fades smoothly instead of ringing, and every sound ends with a longer, smoother fade.

## 1.7.0
- Profile: once you have prestiged, the player card shows your prestige trophy large, on a soft glow in the tier's colour (the small icon beside your name is gone).
- Developer tools now opens as a card inside the window, like the other pop-ups, and asks for confirmation in the same style. The Discord sample post is removed (Settings > Discord has it).
- Prestige count: a "Restore previous count" button puts the count back to what it was before the last change, whether the change was made in Developer tools or by a real prestige (pressing it again swaps back).

## 1.8.0

- **Manage cards** (top right of the Profile page): tick which cards you want shown. You can also right-click a card and choose Hide this card. A hidden card keeps its place and the rest close up the gap.
- **Goals card** on the Profile page: your current goals with progress bars, plus an Add a goal button.
- **Rearrange the menu**: click and drag any button in the left menu up or down. The order is remembered, and Ctrl+1..9 follow it.

## 1.8.1

- **Developer tools: Test sounds** section with a button for each sound (ping, game finished, level up, and each of the six prestige tiers) plus Stop sound. They play even when sound is switched off in Settings.

## 1.8.2

- Profile: the Daily challenges and Showcase cards start taller, and a card you switch back on in Manage cards now appears below the ones already showing.
- Settings > Updating: each option's description now sits right under the option.
- Settings > Discord: the bot token and server id (role names) are gone from the webhook section. A post's role is now typed as its number.
- Backlog status colours moved into Look and feel.
- Colour pickers have a Reset button (back to the default for the accent and custom colours, otherwise back to the colour you started with). "Pick any colour..." is now "Custom...".

## 1.8.3

- Discord: the bot token, server id and Check bot button are back, so a post can ping a role by name. Type `everyone` or `here` in a post's role box to ping everyone, and give the webhook's role the Mention Everyone permission.
- New file ABOUT.md: what the tool is for, plus the libraries and APIs it uses and how.

## 1.8.4

- Profile: while you hold a card, the page keeps its height, so the scroll bar does not shrink until you let go.

## 1.8.5

- Fixed: pressing Apply or Reset to defaults in Look and feel added a duplicate set of menu buttons on the left (a bug from the new draggable menu).

## 1.8.6

- Profile cards move more smoothly: cards in the way now always step down below the card you are holding (before they could jump sideways and back as you moved), they ease into place without bouncing, the snapping lines no longer shift while you drag, and the tall Badges card is measured once instead of on every frame, which removes the lag.

## 1.8.7

- Profile cards bounce into place again, and when you let go of a card, every card rises to the nearest snap point above it: the top of the page, or just under the card above.

## 1.8.8

- Profile: spacer cards. In Manage cards press Add a spacer as many times as you like (Remove last takes one away). A spacer is an empty card with a faint dashed outline; move and resize it like any other card to space the others out. Right-click a spacer to remove it.

## 1.8.9

- Spacer cards no longer show any text, only the faint dashed outline.
- Recently played now holds all of your latest games (up to 12) with a side-to-side scroll bar when they do not all fit. Drag the bar, or hold Shift and use the mouse wheel; the plain wheel still scrolls the page.

## 1.9.0

- Developer access is now decided by Steam ID (the 17-digit number) instead of the Steam profile name, and three IDs are allowed. The password was changed, so anyone who unlocked before enters it again in Settings.

## 1.9.1

- Profile: moving or resizing a card no longer sends the scroll bar back to the top; the page stays where you were.

## 1.9.2

- Sorting: when rows tie on the column you sort by, they are put in alphabetical order by name (in both directions).
- Settings > Discord: the "Discord posts, one by one" card now spans the full width under the other two cards (up to a wider limit), so its Title, Colour and Role boxes have more room.
- Discord posts: each colour box has a Reset button that clears it back to the built-in colour (next to Pick...).

## 1.10.0

- Backups: only the newest 5 are kept. Older ones are deleted by themselves, also when the program starts. Settings > Backup and restore has a new Open backup folder button.
- To buy: right-click a game and choose Hide. A hidden game is left off the list and never posts a sale or lowest-price message (Discord or desktop). Tick Show hidden games above the list to see them (marked "hidden") and right-click to unhide.

## 1.11.0

- Settings cards now spread sideways instead of running down the page: each card is wider (up to 1300 px, one card per row), and on a wide window the short labelled options inside a card sit two to a row. Titles, notes, buttons and tall option lists still run the full width. On a narrower window the options stay in one column as before.

## 1.12.0

- Statistics > Over time: click the graph to open a larger, more detailed one. It has a value axis and date ticks, a hover read-out (date, value and the change since the previous saved day), ranges of 30 / 90 / 180 / 365 days or all time, a switch between the five series, a Smooth option, and summary boxes: start, now, change (and %), average per day, best single gain, days with gains, highest and lowest.

## 1.12.1

- The default text size is now 20 (the largest setting). If you had already picked a size in Settings > Look and feel, your choice is kept; Reset to defaults goes back to 20.

## 1.13.0

- Goals: when adding a goal you can now pick one specific game (the new Game box, default "Any game"). A goal for one game counts that game's achievements or hours, and shows as "Achievements in <game>" or "Hours in <game>". Your existing goals are unchanged.

## 1.14.0

- Goals: the Game box is now a text box with suggestions as you type (matches that start with your text come first; use Up/Down and Enter, or click). Leave it empty for all games together.
- Goals: many more things to count. For all games: achievements in the last 30 days, Steam games owned, average completion, reach a level, challenge streak, retro achievements, retro points and retro games mastered. For one game: achievements, hours played, or completion %.
