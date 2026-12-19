# Changelog (desktop app)

Newest version at the bottom. Version numbers match Settings > About and updates.

## Earlier additions (before version numbers)

- **Grid / list toggle** on the Steam, Retro and To buy pages.
- **Showcase editor** and a tidier showcase card; the startup animation has curved ribbon text.
- **More statistics**: an "Over time" line chart (30 days / 90 days / all time) for Steam achievements, games finished, hours, Retro achievements and Retro points, a daily activity heatmap, backlog status bars, and the rarest / easiest achievements you still need. The chart fills in from the daily snapshots the app records, so it grows as you use it.

### Desktop: badges and Discord (Batch 3)

- **Badges follow the new goal ladders.** Achievements 100 to 25,000, hours 100 to 10,000, games finished 1 to 500, retro mastered 1 to 100, retro points 1,000 to 100,000, plus games owned, levels, prestige and daily-challenge streaks. Your own badges are kept. Every badge you earn also posts like a goal post.
- **Discord posts, one by one** (Settings): a title, colour and role to mention for each kind of post, with a "Send sample" button. Titles can use `{game} {done} {total} {pct} {name} {console}`.
- **New posts** (all off until you switch them on under "Post when"): rare achievements (you choose what counts as rare, default 5% of players), a weekly summary on the day you choose, and a warning when an update runs into trouble (at most one every six hours).

### Desktop: everything in one window

Badge details and the badge maker, the showcase editor, appearance, game details, colour pickers, messages, questions and "save as" all open as a card inside the main window instead of a separate pop-up. Saving a file asks for a folder and a name inside the window (the Downloads folder is the default).

### Desktop: settings cards, tab pause, trophies

- **Settings** opens as a grid of cards (Steam, RetroAchievements, Updating, Discord, Notifications, Backlog colours, Look and feel). Click one to open it inside the window; "All settings" goes back. Save changes and Revert stay at the bottom.
- **Tab switching** waits for the running animation to finish plus a pause (default 250 ms, 0 to 1000 ms under Look and feel) so animations no longer overlap.
- **Prestige trophies** on the Levels page use the six trophy pictures (`desktop/res/prestige1..6.png`, cut from your own pictures with the black background removed); tiers you have not reached are greyed out. Your trophy also shows next to your name on the profile.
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
The per-game unlock post now uses a Last played card: title "Last played: <game>", fields Hours played (Steam) or Hardcore (RetroAchievements), Achievements x / y, New since last post, and a full-width list of New achievements with their descriptions ("and N more" when there are many), the sheet's Steam blue and RetroAchievements gold colours, the game picture (large for Steam, small for RetroAchievements), a RetroAchievements footer and a timestamp. Short posts fold the numbers into one line, as on the sheet. Notifications and the report use the one-line summary. This is the "Last played (new achievements)" kind in Settings > Discord; it is still off for Discord until ticked. Core: `Alerts.lastPlayed`, more detail on `Models.Unlock`, embed footer/timestamp/thumbnail in `Discord`.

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

## 1.6.2
New sounds, all made on the spot (no sound files): a two-note glassy chime for a new unlock, a rising chime arpeggio and a shimmering chord for a finished game, a bass thump, a bright run and a warm chord for a level up, and a new prestige sound (about nine seconds, a rising tone while the window fades, a heartbeat build, then a burst, chime cascade and sparkles) timed to the prestige animation, a whole tone higher for each tier. All have a little room echo and are mixed to a comfortable level. The prestige sound is made while the confirm question is on screen so it starts exactly with the animation, and it stops if you skip the animation. Sound is still switched in Settings.

## 1.6.3
Sounds: removed the warble at the end. The pad tones no longer drift in pitch or beat against a detuned twin, the echo tail now loses its highs on every pass so it fades smoothly instead of ringing, and every sound ends with a longer, smoother fade.

## 1.7.0
- Profile: once you have prestiged, the player card shows your prestige trophy large, on a soft glow in the tier's colour (the small icon beside your name is gone).

## 1.8.0

- **Manage cards** (top right of the Profile page): tick which cards you want shown. You can also right-click a card and choose Hide this card. A hidden card keeps its place and the rest close up the gap.
- **Goals card** on the Profile page: your current goals with progress bars, plus an Add a goal button.
- **Rearrange the menu**: click and drag any button in the left menu up or down. The order is remembered, and Ctrl+1..9 follow it.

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


## 1.14.1

- Bars, rings and counting numbers now animate only the first time each page is opened in a session. Going back to a page you have already seen shows it fully drawn straight away.

## 1.15.0

- The level bar in the bottom left of the menu now fills only at start-up, not each time you change page.
- Steam: right-click a game and choose Hide from the Steam list to leave it off the Steam page. Tick Show hidden games (under the sort controls, next to Hide games with no achievements) to see hidden games again, marked "(hidden)", and unhide them the same way. Hidden games still count in updates, Statistics and Profile. The two tick boxes now sit on their own line so a large text size does not crowd the toolbar.

## 1.15.1

- The first-launch setup card is taller and wider, so all four boxes show at the larger default text size (before, the top and bottom rows were cut off).

## 1.15.2

- Profile: a card you drag can no longer be pulled down past the lowest card. It stops just under it, so you cannot leave a big empty gap at the bottom of the page. Use a spacer card if you want space.

## 1.15.3

- Profile: a tall card no longer blocks you from moving another card past it. When you hold a card near the top or bottom edge of the window the page scrolls by itself, and once the middle of the card you hold is below the middle of another card, it drops in under that card instead of pushing it further down. While you hold a card the page height also no longer keeps growing.

## 1.15.4

- RetroAchievements has renamed the Keys section to Applications. The setup card, Settings > RetroAchievements and the README now say to find your Web API key under Settings > Applications on retroachievements.org.

## 1.15.5

- Smoother picture loading on card lists. Pictures for the cards you can see now load before ones being fetched ahead, loading runs at a lower priority so scrolling and clicks stay responsive, and the list redraws at a steady pace as pictures arrive instead of in one big jump.

## 1.15.6

- Fixed the updater closing the program without restarting it. The swap and restart is now done by a small Java helper instead of a temporary batch file, and it writes what it does to .achievement-tracker/update.log in your user folder.

## 1.15.7

- Settings > Discord: each kind of post under "Discord posts, one by one" is now its own sub-card, a little taller, with its title, colour and role boxes inside. The Reset and Pick buttons next to the colour box are no longer clipped.

## 1.15.8

- After an update, a list pops up with every game that could not be scanned (for example Steam answering error 500), with a Copy list button. Those games are skipped for that scan and tried again next time. Before, one failing game stopped the scan after the first batch and only the first error was mentioned.

## 1.15.9

- Demos, playtests and betas are now left out. A game whose name has the whole word "demo", "playtest" or "beta" is not added or scanned, and one added earlier that was never scanned is hidden from the Steam list. Turn this off in Settings > Steam > Demos, playtests, betas.

## 1.15.10

- Games named "beta" are now left out too, along with demos and playtests.

## 1.15.11

- The bottom-left status line no longer shows an error for games that could not be scanned; the pop-up list covers those.

## 1.15.12

- Profile: the Recently played card is taller by default (a card you have already resized keeps its size; Reset layout applies the new height).
- Scanning: Steam answers error 500 for many games that simply have no achievements. When that happens the game is now checked against Steam's public achievement list and store page, and if it has none it is marked as having no achievements instead of being reported as a failure. A game that does have achievements still shows up in the "could not be scanned" list.

## 1.16.0

- New Other games page for games outside Steam. Add a game, optionally pick its program (.exe), and its playtime is counted while the tracker is open and the program is running. You can also add or remove time by hand and edit the total. The hours are included in your Hours total. Programs running as administrator may not be visible to the tracker.

## 1.16.1

- Settings > Discord look: new "Game banner" switch for the 100% completed post. When on (the default) the game banner is shown on the post, also with short posts; when off the post has no picture. The Picture setting still controls the other kinds of post.

## 1.16.3

- The program update card moved from Settings to the bottom bar, at the right. On the Settings page it always shows your version with a Check for updates button; on every other page it appears only when a newer version has been found, outlined in green with Install and restart.

## 1.17.1

- The number beside the "Pause between tab animations" slider is back (it had wrapped out of view on a narrow card); the new Volume slider has its number beside it too.
- Discord "Last played" posts now list every new achievement. Before, a long run of them stopped after 10 with "and N more". They now spill over into extra fields, and only a very long run (about 40 or more with descriptions) ends with "and N more" so the post still fits Discord's size limit.
- Switching tabs: the page you leave now fades out quickly (about 0.1 s) before the next one loads and fades in, so the two never show on top of each other.

## 1.17.0

- Settings > Look and feel: a Volume slider for the sounds (it applies straight away and plays a short ping when you let go).
- "Show hidden games" is now "Show only hidden games" on the Steam and To buy lists: it shows just the hidden ones, so they are easy to find and unhide.
- A scroll bar inside a Profile card no longer lets the mouse drag the card while you hold the scroll bar.
- A thin line now separates the top bar from the page on every tab.
- The custom text colour option is gone; the text colour now follows the theme and always stays readable on your custom background and cards.
- RetroAchievements list mode shows the game's icon instead of the banner.

## 1.16.2

- Settings: updating the program now has its own card in the bottom right, above Save changes. It shows your version and a Check for updates button, and turns green with Install and restart when a newer version has been found.

## 1.18.0

- **Weekly and monthly challenges** next to the daily ones. The Profile card now has Daily, Weekly and Monthly tabs. Weekly ones renew every Monday, monthly ones on the 1st, with bigger XP rewards.
- **A "Play for 1 to 5 hours" daily challenge** (weekly 5 to 15 hours, monthly 20 to 50 hours). Time counts when your Steam hours go up after an update and while a game on the Other games page is running.
- **Skip button**: one skip per category per period (daily, weekly and monthly each get their own). The new challenge is never one you could already finish with today's progress. Finished challenges cannot be skipped.
- Daily challenges are now four a day. Only daily challenges count towards the streak. Discord and desktop notices say whether a challenge was daily, weekly or monthly.

## 1.18.1

- Fixed the Profile page flickering when you click a button low on the page (such as a challenge tab or Skip): the page now keeps its scroll position instead of jumping to the top and back.
- Challenges are refreshed when you press Update now, and a challenge finished by playing a non-Steam game pays out and shows up straight away.

## 1.19.0

- **All-done bonus**: finish every challenge in a category and get extra XP once per period: +100 daily, +300 weekly, +800 monthly. The Profile card shows the bonus, it is listed on the Levels page, and it posts to Discord and notifications like a challenge.

## 1.20.0

- **Friends** (new page). Connect to a friends server (see `server/README.md`), get an 8 character friend code, send and accept requests, and see who is online. View a friend's **Overview, Badges, Goals and Showcase**, or **Compare** your stats side by side (the higher number lights up).
- You choose what to share (overview, badges, goals, showcase) and whether your profile is published automatically after each update. No passwords, emails or Steam keys are stored on the server.
- The friends server is one Java file with no libraries (`sh server/run.sh`).

## 1.20.1

- **Friends is now peer to peer.** There is no server any more: the program listens for friends while it is open, your friend code contains your address, and friends connect straight to each other. If a friend is offline you can still see the last profile you fetched. Setup notes (port forwarding or Tailscale) are on the Friends page.

## 1.21.0

- **Chat** (new page): direct messages with friends, with unread counts, and messages written while a friend is offline are delivered when they come back.
- **Parties**: create a party, invite friends, and chat together. The host's program keeps the party chat; members can leave, the host can end it. Join and leave notices appear in the chat.
- New messages and party invites show in the bottom bar, and as a desktop notice when you are not looking at the Chat page.

## 1.22.0

- **Friends, chat and parties now run through a server again** (peer to peer needed open ports and both people online). The server is one Java file in `server/` and keeps friend codes, shared profiles, messages and parties; messages to an offline friend wait for them. Nobody needs to forward ports.
- Friends shows who is online, and the last profile you fetched is kept if the server cannot be reached. Any party member can invite friends.
- Existing peer-to-peer friends are not carried over: sign up on the server and swap friend codes again.


### 1.22.1

- **Developer access check fixed.** The program now looks up your 17-digit Steam ID by itself when it starts (using your Steam key and profile name), so the check no longer waits for an update to run. A pasted `steamcommunity.com/profiles/...` or `/id/...` link in the Steam ID box works too.

### 1.23.0

- **Challenges card** can no longer be made narrower than its three tabs (Daily, Weekly, Monthly), and its list scrolls when the card is short.
- **Long text slides**: when a challenge, goal or footer line is too long for its space it ends in "…", and moving the pointer over it slides the rest into view.
- **Goals card** scrolls on both the Profile and Highlights pages when there are more goals than fit.
- **Edit goals**: Profile now has an Edit goals button (edit, remove or add each goal), and each goal on Highlights has an Edit button. Edited goals keep their place in the list.
- **One scroll bar everywhere**: a faint groove with a rounded handle that widens on hover and turns the accent colour while dragging. It is used on every page, dialog, list and drop-down menu.

### 1.23.1

- **Rearrange goals by dragging.** Click a goal and drag it up or down, on the Highlights Goals card or in the Edit goals window from Profile. The new order is saved when you let go.

### 1.23.2

- **Edit goals** now shows each goal as a card, like the goals on Highlights: title and progress on top, the bar, and Edit and Remove beside it. Dragging to reorder still works.

### 1.23.3

- **Menus tidied and regrouped.**
  - Sidebar: Profile, Highlights, Levels, Statistics, then your libraries (Steam, RetroAchievements, Other games, Favourites, To buy), then Friends and Chat, then Settings. This is the order for new installs and after a reset; an order you set by dragging is kept.
  - Settings: Look and feel, Updating, Notifications, Discord, Backup and restore, About and updates.
  - More menu: your profile first (showcase, badge, picture), then imports, then Appearance, Full screen and Settings.
  - Right-click on a game: open links, then favourite, pin and tags together, then copy, then hide or remove last.
  - Right-click on a Profile card: the actions for that card first, then Manage cards and Reset all cards.

### 1.24.0

- **Settings reorganised and compacted.** Seven sections instead of eight, each holding what it is for:
  - **Accounts**: Steam, RetroAchievements, and the new Store prices card (To buy prices and store country, moved from Updating).
  - **Appearance**: Theme and colours first, then Cards and animations (compact mode, percentage, tab pause), then backlog status colours.
  - **Sound and notifications**: desktop pop-ups, and sound, volume and confetti (moved from the old Cards, sound and shortcuts card).
  - **Updating**: automatic updates, idle games, and running in the tray.
  - **Discord**: the webhook card, a separate optional Role mentions card (bot token and server id), Discord look, and each kind of post.
  - **Backup and restore**, and **About and help** (version, program updates, developer access and a Keyboard shortcuts card).
- Cards use less padding and shorter descriptions, and options only sit side by side when there is room for them, so larger text sizes no longer squash the fields.

### 1.24.1

- **Duplicate buttons removed.**
  - To buy: the Remove selected button is gone. Select one or more games (Ctrl or Shift click), right-click, and choose Remove from To buy; it removes every selected game after one confirmation.
  - More menu: Settings is gone (it is in the sidebar, and Ctrl+,), and the import entry for the page you are on is hidden when that page already has an Import button at the top.

### 1.24.2

- **Import Steam wishlist** is now in the More menu (top right), on every page. It was a button on the To buy page; the button is gone so there is one place for it.
- **Highlights tidied.**
  - Cards stack in one or two columns with no gaps, instead of equal-height boxes with empty space.
  - Long names end in "…" (and slide on hover) instead of running into the count beside them. This fixes Next to finish, Rare achievements, Timeline, Pinned games and the card titles.
  - The Goals card is lighter: each goal is a title, a count and a bar, with one Edit goals button and Add a goal below. You can still drag a goal to reorder it.

### 1.24.3

- **Friends:** the Compare button is gone from the friends list. Press View and use the Compare tab, next to Overview, Badges, Goals and Showcase.
- **A friend's profile window is nicer.**
  - A header card with their initial, name, level and title, and whether they are online.
  - Overview stats line up with the label on the left and the value on the right, with thin dividers. Compare reads You | stat | Them, and the higher number is lit.
  - Badges are cards in two columns, goals are cards with a bar like your own, and long text ends in "…".

### 1.25.0

- **Profile pictures.** Your Steam picture is read when the program starts (not only during an update), shown on your profile, and shared with friends along with your overview. Friends see it in the header of your profile window; if you have not set one up they see your initial.
- **Showcase shows game banners.** A friend's showcase now shows each game's banner (Steam header or RetroAchievements picture) on its card. Only pictures from Steam's and RetroAchievements' own servers are loaded.
- **Compare is now a toggle.** The Compare tab is gone. On Overview and Badges there is a Compare with me button: Overview shows You | stat | Them, and Badges shows every badge either of you has with a tick for who has it, plus a You, Them and Both count.
- **Wider profile window** (980 pixels) so cards and banners have room.

### 1.26.0

- **Desktop notifications for Friends and chat.** Direct messages, party invites, friend requests and a friend coming online each pop up from the system tray when you are not already looking at that page. Party chat messages are off by default. Each has its own tick box in Settings > Sound and notifications > Friends and chat. A friend coming online is only announced while the program is in the background, at most once every 10 minutes per friend, and not for friends who were already online when you started.
- **Friend pictures in the friends list.** Each friend's Steam picture (or their initial) sits to the left of their name.
- **Server update:** the friends list now carries each friend's picture address, so the server needs the new version too (run `git pull` and `docker compose up -d --build`). Old servers keep working; pictures just show as initials.

### 1.26.1

- **Showcase pictures that did not load.** A game's showcase picture used only Steam's standard header address, which some games do not have. Showcase cards on your Profile and on a friend's profile window now try Steam's other picture sizes and, if none exist, the picture address from the store page, the same way the game cards do.

### 1.26.2

- **Friends and chat notifications follow the main switch.** Message, party, friend request and friend online pop-ups now only appear when Show desktop notifications is ticked in Settings > Sound and notifications. The individual tick boxes under Friends and chat choose which of them show.

### 1.26.3

- **Developer tools** has a **Test desktop notifications** section with a button for each kind of pop-up (message, party message, party invite, friend request, friend online, update finished). They show even if notifications are switched off in Settings.
- **Friends list pictures** now use each friend's own picture (their Steam one) and remember it, so it still shows if the server did not send one.

### 1.26.4

- **Desktop notifications**: the first pop-up after the tray icon is created now waits a moment, because Windows can drop one sent in the same instant. The test buttons also say what to check in Windows if nothing shows.

### 1.26.5

- **Friends page updates by itself**: changes from the server (friends accepting, going online or offline, new friends, removed friends) show up within a couple of seconds, without switching tabs. It keeps your scroll position and waits while you are typing in a box.

### 1.26.6

- **Friends server**: the server address on the Friends page was filled in for you. (Removed again in 1.64.3: the program has no built-in server address any more.)

### 1.26.7

- **Disconnect keeps your account**: the Friends page button is now **Disconnect** instead of Sign out. Your account stays saved on this computer, and **Reconnect** brings back the same friend code and friends. **Forget this account** is the old behaviour (a new account and friend code next time), with a confirmation.

### 1.27.0

- **Library tab**: Steam, RetroAchievements, To buy and Favourites are now one **Library** page with buttons at the top to switch between them. It opens on the one you used last.
- **Social tab**: Friends and Chat are now one **Social** page with a switch at the top.
- **Menu order**: if you had rearranged the left menu, Library and Social take the place of the first page they replace. Search (Ctrl+K) and the Ctrl+number shortcuts still work.
- **Bottom-left messages are clickable**: a message about a friend, chat, party invite or request now opens the right page when you click it (a chat message opens that conversation). They clear on their own after 60 seconds.
- **Two new Profile cards**: **Rarest achievements** (your three rarest earned achievements, picked for you) and **Achievement showcase** (up to six achievements you choose with the Choose button). Both can be hidden, moved and resized like the other cards. They can show the achievements the app keeps for you: ones you earned that 40% or fewer players have.

### 1.27.1

- **Choose any earned Steam achievement**: in the Choose window for the Achievement showcase, pick a Steam game on the right and every achievement you earned in it loads from Steam, rare or not. Picks keep their own details, so they stay on your Profile.
- **Rarest achievements card** now has a Choose button too: pick up to three yourself, or press Use automatic to go back to your three rarest.

### 1.27.2

- **Edit goals window** is bigger.
- **Moving goals** now looks like picking up a card: the goal lifts with a shadow and a glowing edge, follows the pointer, and its place shows as a dashed outline until you let go. This works on the Profile and Highlights goal cards and in the Edit goals window.
- **Prices in the To buy list view** (Price and Lowest seen) now show the store country's currency, like "CAD 19.99", instead of a bare number.

### 1.27.3

- **Fix: choosing a Steam game in the achievement picker loaded nothing** when your Steam ID in Settings was a profile name rather than the 17-digit number. The name is now looked up first, like everywhere else, so the game's earned achievements load.

### 1.27.4

- **Achievement pictures**: the Achievement showcase and Rarest achievements tiles now show each achievement's own icon. Picks you choose keep their icon. The automatic Rarest achievements card looks its icons up from Steam once (in the background, needs your Steam key) and remembers them.

### 1.27.5

- **Update link is hidden** in Settings > About and help. Tick **Show the update link** there to see or change it. The link itself is kept either way.
- **Achievement descriptions** now show on the Achievement showcase and Rarest achievements tiles (and in the hover text), under the name.
- **More achievement icons**: when Steam's own list leaves a game's pictures out (Bongo Cat, for example), they are now read from your public Steam stats page instead. Picks keep their icon. For the automatic Rarest card, icons are looked up again once per run for games that had none.

### 1.27.6

- **Rarest achievements are now from all time.** The card only knew about games the app had checked lately, so it showed recent ones. Now, the first time it is shown in each run, it reads every Steam game it has not read yet (one at a time, gently, with progress in the bottom left) and keeps the rare achievements you earned in each. The card fills in as it goes. Games are read only once; if Steam says too many requests, the rest is read next time. A card where you chose the achievements yourself is left alone.

### 1.27.7

- **Achievement pictures are always pulled.** Once per run, in the background (progress in the bottom left), the app now loads the picture of every rare achievement it has kept and every one you picked, game by game, so tiles and the picker no longer show blanks.

### 1.27.8

- **Pictures for active and completed games.** Achievement pictures are now loaded straight away for games you have already checked (before the slow all-time scan starts), and names are matched ignoring capitals, spacing and curly quotes, so achievements Steam spells slightly differently in its two lists still get their picture.

### 1.27.9

- **More achievement pictures found.** If a picture is still missing after Steam's list and your stats page, the app now also reads the game's public achievements page, and names are matched ignoring punctuation too (for Core Keeper, Brick By Brick, Leaf It Alone and the like).

### 1.27.10

- **Play Steam games from the app.** Right-click a Steam game and choose "Play in Steam", or press "Play in Steam" in the game's details window. It starts the game through Steam (Steam opens first if it is not running). If Steam is not installed, the app tells you.

### 1.27.11

- **Friends see your achievement cards.** If the Rarest achievements or Achievement showcase card is on your profile, it is now shared with your friends (under the Showcase share setting) and shows on their Showcase tab for you, with the picture, name, description and rarity. A card you turned off is not shared. Friends see it once both of you are on this version.

### 1.27.12

- **Smoother scrolling on the Steam, RetroAchievements and To buy lists.** Each card is now drawn once and kept as a picture, so scrolling just places those pictures instead of re-scaling banners, gradients and text for every card on every frame. In a test with 300 games, painting a screenful of cards went from about 22 ms to about 2 ms. Cards redraw when anything about them changes (an update, a sort, a resize, a toggle), and a card whose banner is still loading is drawn live until it arrives.

### 1.28.0

- **RetroAchievements cards use the in-game screenshot.** Games the app had only read lightly had no screenshot and showed the icon. After each update, up to 150 games per run without one now get it with a quick request, so the banners fill in over a few updates.
- **RetroAchievements points, organised.** RetroAchievements counts points three ways, and they are now shown side by side everywhere: **Hardcore points** (earned in hardcore mode), **Softcore points** (earned without it) and **RetroPoints** (the hardcore achievements weighted by how rare they are). The game details window shows all three, the list has Hardcore pts / Softcore pts / RetroPoints / Possible pts columns, and Statistics shows your three account totals as RetroAchievements counts them (they are read after each update). The old single "Points" column is now Softcore pts.

### 1.28.1

- **RetroAchievements update fix.** A game with no in-game screenshot on RetroAchievements counted as "needs checking" on every pass, so an update could keep re-reading the same games and never finish, and the new banner fill-in could add to that. Games are now checked only when they changed, banners are asked for once per game (a game with none is remembered and not asked about again), and the banner and points-total requests run once at the end of an update.

### 1.29.0

- **Voice chat.** Talk in a party or call a friend. In Chat, open a friend and press **Call** (they get a ringing notice they can click to answer, or a missed-call notice), or open a party and press **Join voice**. While in voice you see who is speaking, and can **Mute**, **Deafen**, **Leave voice** and open **Voice settings** (microphone and speaker pickers, microphone sensitivity and volume, others' volume). Audio is sent only while you speak and goes through your friends server, so nothing needs opening on anyone's network. There is no echo cancelling, so headphones work best. Notifications for calls can be switched off in Settings.
- **Server update needed for voice.** The server gets a voice port (8788, next to 8787). Pull and rebuild it (`git pull`, `docker compose up -d --build`), then in the Cloudflare tunnel add one more public hostname entry: the same hostname, Path `voice`, service HTTP, URL `localhost:8788`, placed above the entry without a path. See server/README.md.
- Friends are checked every 4 seconds (was 8), so a call rings sooner.

### 1.29.1

- **Fix: the app did not open fully after 1.29.0.** Voice chat used a Java part (java.net.http) that the installed app's trimmed-down Java does not include, so the Chat page failed to build. Voice now uses its own small WebSocket client made only from parts the app already has, and was checked on a runtime with exactly the installer's modules.

### 1.29.2

- **Much faster Profile page with a big library.** The rarest-achievement cards re-read the whole saved list once for every game, so with a couple of thousand games the page could freeze for minutes (a test with 2,000 games took over two minutes; it now takes about 20 ms). Saved lists that are read over and over are now read once.
- **Saving no longer pauses the app.** The data file is written to disk outside the lock the screens use, and swapped in atomically.
- **Steam profile names are looked up once**, not again for every game when loading achievement pictures.
- **Timers stop with their page** (Chat and Friends), so a window that was rebuilt (a new look) no longer leaves old timers running.
- **Voice chat:** a dead connection is noticed within 45 seconds; the server limits idle connections.
- **Card pictures** kept for smooth scrolling are capped at about 48 MB however large the cards are.

### 1.30.0

- **Accessibility card** (Settings > Appearance): a **colour-blind mode** (red-green or blue-yellow) that swaps red/green for colours that stay apart on price tags, hearts, ratings and the status dots; a **dyslexia-friendly font** with a little extra letter spacing (uses OpenDyslexic, Lexend or Atkinson Hyperlegible if installed, otherwise Comic Sans or Verdana); and **Turn off all animations** (tab fades, intro, smooth scrolling, confetti, level-up effects).
- **Voice chat removed.** It was more than this app needs. Text chat, parties and friends are unchanged. The server no longer needs port 8788 or its extra tunnel entry.

### 1.31.0

- **Themes.** A theme is a small file (`.json`, or a `.attheme` package with pictures, a font and sounds) that can change nearly everything: colours, corner shapes, borders (line, double, bevel), drop shadows, button and sidebar styles, progress bars, fonts (including your own font file), letter case, the text cursor, page transitions, which animations run, scan lines and other full-window effects, background pictures and sounds. Settings > Appearance > Themes: choose one, Import (file or share code), Export, Copy share code, Save a template. Themes are data only and never run code.
- **DOS Window** theme included: blue text-mode screens, double-line windows with hard shadows, `< BUTTONS >`, block progress bars, a line-by-line page wipe, CRT scan lines and PC-speaker beeps.
- Accessibility settings (colour-blind mode, dyslexia font, no animations) still apply on top of any theme.

### 1.32.0

- **Theme layout.** Themes can now move the parts of the main window: put the sidebar on the left, right, top (as a menu bar) or bottom, the top bar and status bar at either edge, and place the title, search, status filter, Import, Update now, More, page tabs, brand, menu, level box, status text, totals and update card in any area, in any order (or hide them). See docs/THEMES.md > layout. The menu and More can't be hidden.
- **DOS Menu Bar** theme added as an example of a layout (menu along the top, import next to the title, search in the middle).
- Fixed the Sort / List view / Card size toolbar overlapping when the window is narrow or text is large: the right-hand group now drops to its own line.

### 1.33.0

- **Theme pictures and transparency.** Themes can now set how see-through panels and game cards are (`cards.opacity`, `cards.gameOpacity`), put a picture or a tiling texture inside every panel, choose the picture shown on game cards that have none, draw a stretchable frame picture over every game card (nine-slice, so corners stay sharp), replace the program name with a logo, and add a small icon before each menu item. A background picture now really shows through the page. See docs/THEMES.md > cards and assets.
- **Aurora Glass** theme added as the example: night-sky background, frosted see-through panels, glowing card frames, logo and menu icons.

### 1.34.0

- **Windows 95 and Windows XP themes.** Two complete built-in looks: Windows 95 (grey 3D buttons, sunken boxes, navy title bar, classic scroll bars, taskbar with a Start button that opens the page menu, pixel icons) and Windows XP (blue Luna title bars with rounded tops, glossy buttons with an orange glow, blue taskbar with a green Start button, blue side panel, glossy icons). All artwork is original.
- Theme API additions behind them: 3D bevel frames, sunken fields, classic scroll bars, gradient title bars, title bar header with window buttons, taskbar status bar, Start button, selection colours, tooltips. See docs/THEMES.md > Classic window looks.

### 1.35.0

- **Windows 7 Glass** theme added: glassy light-blue title bar, soft glossy buttons, pale blue side panel, dark glass taskbar with a round Start button. Original artwork.

### 1.36.0

- **Theme API: level title icons.** Themes can replace the emblem of each level title with their own pictures (`assets.titleIcons`, keys 0 to 9). See docs/THEMES.md > assets.

### 1.37.0

- **Terminal** theme added: green on black, monospace font, shell-prompt name, [ bracketed ] buttons, block progress bars, block cursor, faint scanlines.
- Fixed: highlighted buttons in themes with text-only buttons were drawn dark on dark.

### 1.38.0

- **Theme API: hide the system title bar.** `shape.frameless: true` removes the operating system title bar and frame; the theme draws its own title bar with minimise, maximise and close, which you can drag and double-click to maximise, and the window is resized from its outer edge.
- Fixed the Windows 95, Windows XP, Windows 7 Glass and Terminal themes ignoring their sidebar width.
- **New documentation.** A rewritten, friendlier README with screenshots, and in-depth guides in the `docs` folder: getting started, every page, game lists, updating, levels and badges, Discord and notifications, friends and the server, every setting, themes (guide and reference), data and privacy, shortcuts, troubleshooting and building.

### 1.39.0

- **Friends accounts are kept by the server.** New: **Sign in with Steam** (Steam's own OpenID page in your browser). The server ties your account to your Steam ID, so after deleting the program data, reinstalling or moving computers, signing in again gives the same account, friend code, friends and chats. Several computers can be signed in at once (up to 6). Existing accounts can **Link to Steam** without changing their friend code. "Create without Steam" remains for old servers and for people who prefer it. **Update the friends server** (`docker compose up -d --build`) to use this.

### 1.40.0

- **Discord Rich Presence.** Show your level and title, your achievement and finished-game totals, and the game you are playing (from Other games) under your name in the Discord app, with a timer. Set it up in Settings > Discord > Discord Rich Presence with the Application ID of a free Discord application. Works with the Discord desktop app on Windows, Mac and Linux, with no tokens and no server.

### 1.40.1

- Discord Rich Presence now has a built-in Discord application and trophy picture, so it works as soon as you tick the box (shown as "Playing Achievement Tracker"). Entering your own Application ID and picture is optional.

### 1.40.2

- Discord Rich Presence is now on by default (turn it off in Settings > Discord > Discord Rich Presence).

### 1.41.0

- Themes can add their own cards to Settings > Appearance (colour choices and colour pickers) through a new `settings` section, documented in docs/THEMES.md.
- The Terminal theme has a new "Terminal colour" card: green, amber, cyan, magenta, white or your own colour.
- While a theme is active, the custom accent/background/card colour options in Appearance are hidden because the theme owns the colours.
- Terminal theme buttons that are not highlighted are no longer drawn dim.

### 1.42.0

- Profile cards can now be resized from every edge and corner, not just the right and bottom.
- Cards size themselves so their text always fits, with or without a theme: they can no longer be made smaller than their content needs.

### 1.43.0

- Themes can now have their own mouse pointers (`assets.cursors` and `assets.cursorHotspots`, documented in docs/THEMES.md). Every built-in theme (DOS, DOS Menu Bar, Aurora Glass, Windows 95, XP, 7 and Terminal) now has a full set: arrow, hand, text bar, move and wait.
- New Settings > Appearance > Profile look card: round level bar thickness, size, ends (round, flat, segmented) and colours, with a live preview; also the size of your name and picture on the Profile page, which are bigger by default.
- Statistics page: the figure tiles at the top and the text in the cards no longer get cut off (this showed in the Terminal theme); the words wrap and the figures shrink to fit.

### 1.43.1

- Terminal theme: new retro pixel-art pointers (arrow, hand, text bar) that change colour with the Terminal colour you pick in Settings > Appearance.
- Themes can recolour their pointers with a theme colour using `assets.cursorTint` (docs/THEMES.md).

### 1.43.2

- The small level card in the corner of the sidebar now has the theme's card outline (it was missing in DOS and the other themes).
- Themes can have their own resize pointers (`resizeH`, `resizeV`, `resizeDiagDown`, `resizeDiagUp`); every built-in theme has them, so hovering a card or window edge shows a double arrow in the theme's style instead of the move cross.
- Profile cards now close up gaps by themselves: after a theme change or a size change every card rises to just under the card above it.

### 1.43.3

- The Badges card can be made shorter again (it scrolls its badges); it had been locked to the height of all of them. Its note at the bottom now wraps instead of being cut off.

### 1.43.4

- Game card outlines are centred on their pictures again (the frame was drawn a few pixels down and to the right of the card in themes with a frame, like DOS).
- Scroll bars show a pointer for their own direction (a horizontal bar no longer shows the vertical edge pointer of the card under it).
- Themes can style the round level bar (`ring` section in docs/THEMES.md). DOS, DOS Menu Bar and Terminal now use a block-segmented ring to match their bars; the Terminal ring follows its colour setting.

### 1.43.5

- Pointers now match how things move, in every theme: left/right arrows over sliders, the colour hue bar, the chart marker and horizontal scroll bars; up/down arrows over vertical scroll bars and list rows or menu items you are dragging; the four-way pointer over things that move in any direction (cards, the colour square).

### 1.43.6

- Fixed the left and right edges of Profile cards not showing the resize pointer: the theme pointers were being overwritten on every mouse move, and a theme shadow made the edge zone sit partly outside the visible card. Edge pointers now work on every side and corner in every theme.

### 1.43.7

- DOS Menu Bar footer: the level card now shows the XP count after its bar (one line shorter, so the footer bar is as short as in the other themes), and the version card reaches the right edge with the same margin as the level card on the left. Any theme that puts the level card in the bottom bar gets the shorter card.

### 1.43.8

- DOS Menu Bar: the menu bar uses the same text size as the program name, is centred beside it, and has a thin line between the tab buttons. New theme key `shape.navDividers` (docs/THEMES.md). In a narrow window the tab words shrink instead of overlapping.

### 1.44.2
- Fixed the Chat tab (and other page tabs) going missing or cut off on Social and Library, which showed in several themes including Terminal; the row of tabs now sizes itself to the tabs it holds.

### 1.44.1
- Themes can now have animated mouse pointers: give a pointer a list of pictures or an animated GIF, and optionally `cursorFrameMs` for the speed. The pointer animates even while the mouse is still. Described in docs/THEMES.md. The built-in themes keep their still pointers.

### 1.44.0
- Settings: the Save changes / Revert bar at the bottom is gone. Every card now has its own Apply and Revert buttons. Apply is greyed out until something on that card changes, and Revert only undoes that card. Leaving Settings with changes that were not applied asks whether to apply, discard or stay. The Test buttons still test what you have typed.

### 1.43.19
- Windows 7 Glass theme now matches Windows 95 and XP: its own title bar with larger window buttons, a larger Start button, the Start menu (with icons) as the only menu, and the level card in the bottom bar.
- The message in the bottom left (for example "Reading rare achievements...") slides along when it is too long for its space so you can read it to the end, then clears itself.

### 1.43.18
- Windows XP theme now matches the Windows 95 changes: its own title bar with larger window buttons instead of the system one, a larger green start button, and the start menu (with each page's icon) as the only menu, so the side tabs are gone and the level card sits in the bottom bar.

### 1.43.17
- The "Close Achievement Tracker" prompt is sized to its content: themes with larger text or wider buttons (Windows 95, XP, 7 ...) get a bigger prompt so the message is never cut off.
- The separator between tabs and buttons no longer shows on pages that have no tabs.

### 1.43.16
- Themes that put Update now and Import library beside the page tabs (Windows 95, XP, 7) now draw a thin separator line between the tabs and those buttons.

### 1.43.15
- Windows 95, XP and 7 themes: the Update now and Import library buttons now sit level with the tab buttons (they were a few pixels lower), with the same gap between them, and Update now always comes before Import library (also in the top bar of other themes).

### 1.43.14
- Profile page: cards you have moved or resized now scale with the window. Their position and width are kept as a share of the page width, so making the window bigger or smaller resizes them to fit instead of leaving gaps or cutting them off. (Cards moved before this version scale after you next move one.)

### 1.43.13
- Windows 95 theme: the system title bar is hidden and the theme's own title bar is used, with larger minimise / maximise / close buttons; a larger Start button; the Start menu is now the only menu (no side tabs), with each page's icon, and the level card moved to the bottom bar. New theme option `navInStart`.

### 1.43.12
- Game cards: the date / sort value chip on a card picture is always white, so it stays readable in themes with a dark accent colour (Windows 95 style).

### 1.43.11
- Fixed dark boxes appearing behind the cards on the Profile page after clicking the Daily, Weekly or Monthly challenge tabs (or any change that redraws the page) with a theme picture behind the window.

### 1.43.10
- Aurora Glass: smaller pointers, the star on the card template is centred in its circle, and the Social > Friends page now shows the theme background instead of a solid dark panel.
- Themes that set their own round level bar (DOS Window, DOS Menu Bar, Terminal) no longer show the ring thickness, size, style and colour options in Settings > Appearance > Profile look; name and picture size remain.

### 1.43.9

- DOS Menu Bar: a longer line now separates the program name from the menu tabs (themes with `navDividers` and a menu along an edge).

### 1.45.0
- **Sheet view.** The Grid view / List view button on the Steam, RetroAchievements and To buy pages is now a **View** drop down with Grid view, List view and Sheet view. Sheet view is a plain spreadsheet of your library: Name, Status, Achievements (x / y), Time played, Progress (a bar with the percentage after it) and Last played. No pictures or colours. RetroAchievements shows Console and Points instead of Status and Time played.
- Click a game in Sheet view and the achievements you still need open underneath it, easiest first, each with its name, description and the percentage of players who unlocked it. Only one game is open at a time, and a long list scrolls inside itself. Double-click a game to open its page.
- Each missing achievement has a star: **pin it to your Goals**. Pinned achievements become goals (see 1.45.1).

### 1.45.1
- Pinning an achievement in Sheet view now adds a real goal ("Earn “name” in Game", 0 / 1) to your Goals on the Profile and Highlights pages. It ticks off when you earn the achievement. Unpin it with the star, or Remove it in Edit goals.

### 1.46.0
- **Five new built-in themes**, each with its own background, logo, menu icons, level emblems, pointers (with an animated busy pointer), card frames and sounds: **Summit** (pixel mountains at dusk), **Twilight Isle** (sunset and gold frames), **Card Table** (swirling red and blue with playing-card styling), **Blue Menu** (a classic console-RPG blue window menu, menu on the right) and **Sixteen-Bit Blue** (a 16-bit pixel look with crystals). All artwork is original.
- Sheet view: when a column is squeezed, its heading switches to a shorter word (Achievements becomes Achiev., Time played becomes Time, Last played becomes Last) instead of being cut off, and the date columns are wider.
- Theme testing: the desktop test script now compiles the theme code correctly.

### 1.46.1
- **Daily challenges now count RetroAchievements properly.** A RetroAchievements game you started since the last update (one the app had not seen before) used to count nothing, so "Unlock N RetroAchievements achievements" stayed at 0. It now counts what you earned in that game since the last update. The very first update after setting up still counts nothing as new, so importing a library never finishes a challenge. The time of the last update is now only saved once a whole scan finishes, so a long update in several passes does not lose unlocks.
- **RetroAchievements points are consistent everywhere.** Goals, milestones, the history chart and the notification digest used a per-game sum that could add up to the wrong number (a game not checked yet counted as minus one). They now use the totals RetroAchievements keeps for your account (hardcore plus softcore) once known, the same numbers Statistics shows, and fall back to the sum of your checked games. If the site's totals can't be read, Statistics now says why.
- **Recently played now includes RetroAchievements games** (on the Profile and Highlights pages), ordered with Steam games by newest first. A Retro game counts from the last achievement you earned in it, since RetroAchievements does not report play time, and is marked "Retro".

### 1.46.2
- RetroAchievements footer totals (Hardcore pts, Softcore pts, RetroPoints) now show your all-time totals from RetroAchievements when the whole list is showing, instead of adding up the rows. With a search or filter active they still add up only the rows you can see.

### 1.46.3
- Pinning games to the top is now only on the **To buy** list. The Steam, RetroAchievements and Favourites tabs no longer offer Pin to the top (or show the pin star or put pinned games first); use favourites there instead. Tags stay.

### 1.46.4
- A little something hidden in the app. Try an old classic on your keyboard.

### 1.46.5
- Removed the "Pinned games" card from Highlights (pinning is now only on the To buy list).

### 1.47.0
- **Hidden mini game.** The first easter egg is now a secret game (the earlier test easter eggs are gone). The screen fades into a space invaders game: the invaders are random game covers from your library and your badges are the shields. Leaving it is easy; Esc fades back to the app.
- **Challenges Refresh button.** The Challenges card on the Profile page has a Refresh button that runs the same update as Update now (Steam and RetroAchievements), so progress and new completions show up right away.

### 1.47.1
- A second hidden surprise, tucked away in Settings. It talks now and then, at random. Sound can be turned off in Settings.

### 1.47.2
- The hidden box now shows a text cursor when you hover over it and shows what you type.

### 1.47.3
- The probe can use your own sound files. Put .wav files in a folder called **voices** next to the program: names with "space" are used for the "space" lines and names with "babble" for the other line. With no files there, it uses its built-in synthesized voice. Nothing is included with the program.

### 1.47.4
- Settings > About and help has an **Open install folder** button that opens the folder the program runs from.

### 1.47.5
- Finding new versions is faster. The program now checks every half hour (was every 6 hours), checks again whenever you come back to its window (at most every 5 minutes), and no longer gets a stale answer from GitHub's cache, which could hide a new version for several minutes.

### 1.47.6
- The probe's built-in voice is now beeps and boops instead of the synthesized speech. Your own .wav files in the voices folder still play first.

### 1.48.0
- A third hidden game: a spaceship over the page you are on, and what it shoots is gone. Destroy everything to finish. It does not change anything in the program.

### 1.49.0
- **Terminal theme animations.** A boot log types itself out when the program starts, the name at the top of the sidebar has a blinking cursor, pages draw themselves line by line, and a faint band rolls down the screen now and then with a slight flicker. Turn all animations off in Accessibility to stop them. Themes can use the same things with `motion.startup`, `shape.brandCursor` and `effects.roll` (see the theme reference).
- A new hidden screen. Type something short that starts with an N.

### 1.49.1
- **More DOS animations.** Both DOS themes now start with a typed boot screen (memory test, drives, games, then the prompt, with a PC-speaker beep at the end), have a blinking cursor after the name in the sidebar, and a faint refresh band rolling down the screen. A click or key skips the boot screen, and Turn off all animations in Accessibility stops them all. Themes can write their own boot lines (`motion.bootLines`, `motion.bootBeep`).

### 1.49.2
- The boot screen of the Terminal and DOS themes now covers the whole screen (the full monitor, not just the program's window), types more slowly, and stays on screen for three seconds when it is done before fading away. A click or key still skips it.

### 1.50.0
- **Start-up animations for Summit and Card Table.** Summit: three mountain ranges and the main peak rise out of a starry sky, its snow cap catches the glow, and it all fades away into the app. Card Table: a deck rises from below, throws cards across the screen, and the cards flip and stick together to spell TRACKER before fading into the app. Both cover the whole screen, are drawn with code (no extra pictures), and can be skipped with a click or key. Turn all animations off in Accessibility to stop them. Themes can choose them with `motion.startup` set to `summit` or `cards`.

### 1.50.1
- **More Developer tools** (More menu, for people with developer access): buttons to play each start-up animation (boot log, Summit, Card table) any time, open each hidden game and screen without typing its secret, turn the probe on and off and test its two sounds, a theme report (name, start-up, effects, sounds and any problems found in the theme), a rebuild-window button, an animations on/off switch for the current run, and a lag meter in the corner of the window. The Diagnostics copy now also lists the theme, number of screens and memory use.

### 1.51.0
- **Title-screen start-up for the two Final Fantasy themes (Blue Menu and Sixteen Bit).** The app opens like a game: a starry title screen with ACHIEVEMENT TRACKER, then a New Game / Load Game / Exit menu where the glove picks Load Game, a save-file screen showing your real totals (games, achievements, hours), a loading bar, and then the screen washes through each of the theme's shades of blue before dissolving into the app. A click or key skips it. There is a "Title screen" button in Developer tools, and themes can use it with `"motion": {"startup": "title"}`

### 1.51.1
- **Smoother themes.** Theme pictures (page backgrounds, picture-filled cards) are now scaled and rounded once and reused instead of being redone every frame, which roughly halves the time a frame takes on picture themes like Blue Menu, Summit, Card Table and Aurora. The Terminal and DOS screen effects (flicker and the rolling band) now repaint only the part that changed instead of the whole window.

### 1.52.0
- **New theme: Cyberpunk.** Near-black sharp-cornered panels with neon edges, upper-case techno type, faint scanlines and a rolling glitch band, a hacking-style boot log at start-up, and a Neon colour setting (yellow, cyan, magenta or green). Pick it in Settings > Appearance.

### 1.52.1
- **Cyberpunk now has a red background** and its own **glitch start-up animation**: a bright line opens into a colour-split, jittering ACHIEVEMENT TRACKER title with a segmented loading strip, then neon slabs sweep across into the app. There is a "Glitch" button in Developer tools, and themes can use it with `"motion": {"startup": "glitch"}`.
- **Removed the Twilight Isle theme.** Anyone who had it selected falls back to the default look.

### 1.52.2
- **Final Fantasy title screen polish.** All the text on the title screen (the name, the menu, the save files, the loading line) is now drawn in a pixel font, and the glint that sweeps across the title now shows only on the letters instead of as a box.

### 1.52.3
- **Title screen pointer.** The glove on the Final Fantasy title screen is now a larger pixel-art pointing glove with a shadow, lined up with the menu line it points at, gently nodding, and no longer touching the text.

### Documentation
- New **Theme assets** page listing every picture and sound in the built-in themes with the size limits for each kind, pointer hotspots and frame counts; the docs now cover the Cyberpunk theme and the start-up animation types, and no longer mention Twilight Isle or the removed Pinned games card. The README starts with an AI disclosure.

### 1.53.0
- **New theme: Hero's Menu**, an adventure-game pause screen: deep blue panels with gold double frames, cream serif text and a gold selection bar.
- **New page transition: `rotate`.** Going from one page to another turns the page like the faces of a box: the page you leave swings away to the side while the next swings in from the other, in perspective and shading as it turns, in the direction of the menu order (Profile to Levels turns one way, back the other). A theme asks for it with `"motion": {"pages": "rotate"}`; `pageMs` sets the speed.

### 1.53.1
- **Import wishlist now removes games that left your wishlist.** After the import, if games on your To buy list are no longer on your Steam wishlist, a box lists them and asks whether to remove them. Games you added by name are never offered, and an empty or private wishlist never offers to remove anything.

### 1.54.0
- **Update now only shows when there is something to update.** The program quickly asks Steam every ten minutes (and when you come back to the window) whether a game is new in your library or was played since the last check, and shows the button only then. More > Update now, the tray menu and F5 still always work.
- **Mouse pointers setting.** Settings > Appearance > Accessibility has a Pointers box to turn off a theme's own mouse pointers and keep your system ones.
- **Resizing themes without a window frame.** Themes that hide the system title bar (the Windows ones) can be resized from any edge or corner again, including over their own title bar.
- **Profile page spacing.** More room between the Layout / Reset layout / Manage cards buttons and the first card.

### 1.54.1
- **Profile page buttons.** The Layout / Reset layout / Manage cards buttons now always stay on one line with a gap above the first card; in a narrow window the hint text shortens instead of pushing the buttons onto a second row.

### 1.54.2
- **Compact mode now does what it says.** Compact cards are narrower as well as shorter and tighter, so more of them fit on each row; before, only the height changed a little. Turn it on in Settings > Appearance > Cards and animations and press Apply.

### 1.55.0
- **Two new themes: Catppuccin Mocha (dark) and Catppuccin Latte (light)**, contributed by a user. Compact pill-navigation layout, soft lavender accents and the official Catppuccin pointers, including a 12-frame busy animation.

### 1.55.1
- **Pinning an achievement to Goals now shows up straight away.** The pin was saved but the Goals card on Profile and Highlights was not redrawn until something else refreshed it.
- **Profile look preview now shows the name and picture** at the sizes you choose, so you can see the Name size and Picture size sliders working without leaving Settings.
- **Apply on the round level bar card no longer closes Appearance.**
- **Appearance keeps its place.** Clicking a colour, ring style, Reset or Apply used to send you back to the top of the page; it now stays at the same spot in the same section.

### 1.56.0
- **Every theme now has its own round level bar.** Aurora a glowing gauge, Windows 95 a square frame, Windows XP green blocks, Windows 7 a glossy green ring, Summit a dial of ticks, Card Table a poker chip, Blue Menu and Sixteen-Bit pixel blocks, Hero's Menu a double gold ring, Cyberpunk a neon square frame, Terminal green dial ticks, DOS pixel blocks and DOS Menu a square block frame.
- **Six new ring shapes** (square frame, double ring, dial ticks, gauge, pixel blocks, poker chip) and an optional glow. Pick any of them in Settings > Appearance > Profile look; themes can use them with `"ring": {"style": ..., "glow": true}`.
- **A switch to turn the round level bar off** (Settings > Appearance > Profile look > Round bar).

### 1.56.1
- **Pin to Goals from a game's details.** Each achievement still to unlock in the game details window now has a star: click it to pin the achievement to your Goals, click again to unpin. It matches the star in the game's achievement list.

### 1.57.0
- **Challenges reshuffled.** "Finish 1 random game" and "Finish any game" moved from daily to weekly. Daily and weekly challenges now have four slots, with new kinds: a **random game from your library with 1 random unearned achievement to unlock**, unlock several rare achievements (under 10%), unlock achievements in several different games.
- **Achievements that can't be rolled as a challenge.** Anything saying "in X hours/days", "play X hours", "collect X daily rewards", "log in", "X days in a row", "beat/finish/complete the game" or "all achievements", and anything at 0.0%, is never picked.
- **Rare achievements to chase cycles** through a pool of your locked achievements all under 3% (five at a time, changing every 12 seconds). Achievements at 0.0% are left out of the rarest lists.
- **Library clean-up.** An update now compares the app with your Steam library and removes games you no longer own, with their achievements, then lists them in a pop-up. It is skipped when Steam returns an empty or suspiciously short library.
- **Full pull on the first update after this version.** Every game's achievements, percentages and details are read again.
- **Achievement sets.** Games that have sets (base game, DLC, retired) show an "Achievement sets" section in their details with progress per set. Read from Steam's community page, which is unofficial; turn it off in Settings > Steam > Achievement sets. Retired achievements no longer appear as missing.
- **Profile page.** The standard layout now gives both cards in a row the same height with flush edges. Pulling a card sideways into its neighbour now squeezes the neighbour instead of pushing it down (they only drop below when they would become too narrow).

### 1.57.1
- **RetroAchievements error 521.** That code means their website was down (it is on their side). The app now tries again twice before giving up, and says plainly that the site is down.
- **Developer tools:** new Challenges section (reset daily, weekly, monthly or all so they roll again) and a Pop-up cards section (removed games, removal skipped, update failures, RetroAchievements down, confirm, ask). The start-up animation buttons now name the themes that use them.
- **Removed games list is taller** (and wider), so a long list is readable.
- **Profile cards snap from further away** (28 pixels instead of 14).

### 1.57.2
- **Pick your start-up animation.** Settings > Appearance > Cards and animations > Start-up animation: keep the theme's own, turn it off, or choose Boot log, Summit, Card table, Title screen or Glitch for any theme, including ones that have none. A Preview button plays it.

### 1.57.3
- **Developer tools use drop-downs** for start-up animations, test sounds and pop-up cards, so every option is reachable however narrow the window.
- **Turn off the easter eggs.** Settings > About and updates > Easter eggs hides the typed codes and the secret box. (Developer tools can still open them.)

### 1.57.4
- **Achievement sets open up.** In a game's details, click a set to expand the list of its achievements: the ones you still need (with their star, description and rarity) and the ones you already have (ticked, with a description and rarity when the app has kept them). Click again to close it.

### 1.57.5
- **Completion date on finished games.** A finished game's card shows the day it was finished (its newest unlock) in the bottom right, in the list view too ("Completed Dec 5, 2026"). Works for Steam and RetroAchievements. Games where the app doesn't know the unlock date show nothing until their next update.

### 1.57.6
- **Sort by sets.** The Steam library has a new "Sets" sort chip. It sorts games by how many achievement sets they have (games without sets come last), and the card shows "3 sets" while it is the sort in use.

### 1.57.7
- **"Temporarily offline" notice.** When the friends server can't be reached, the Friends page and the Chat page now say so at the top, and the notice goes away by itself when the connection is back. Messages written meanwhile are still saved and sent later.

### 1.57.8
- **Game overview rearranged.** Your notes now sit under the numbers on the left, and "Achievements you still need" is the tall column on the right.
- **The list's title follows the scroll.** Scrolling down the achievements list until "Your rarest unlocks in this game" reaches the top replaces the card's title (and its count) with that heading; scrolling back restores "Achievements you still need".

### 1.57.9
- **Game overview buttons.** "Play in Steam" and "Open store page" (or "Open on RetroAchievements") moved under the achievements list on the right. The notes button is now just **Save** (the window stays open; Close still saves too).
- **Sets hide the long list.** For a game with achievement sets, the flat list of missing achievements is gone: open a set to see its achievements. "Your rarest unlocks in this game" still shows at the bottom.

### 1.58.0
- **Update windows no longer stack.** Only one "update available" window can be open at a time, so the half-hourly checks can't pile more on top.
- **Update now always downloads the newest version.** The update feed is read again right before downloading, and only one download can run at a time, so an older window can no longer start a second download or use an old checksum (which could end with the app just closing).
- **Missed versions list.** The update window lists what changed in every version you skipped, newest first, with a Copy list button, and Update now takes you straight to the newest one.

### 1.59.0
- **Achievement sets read more reliably.** One odd page no longer makes the app give up on every other game, games that failed are retried on the next update (up to 60 per update), age-gated pages are handled, and the page reader accepts more layouts. Developer tools has a **Copy sets report** button that captures what Steam sent, in case a game still will not pull.
- **Every earned achievement is remembered per game**, so a set shows the description and rarity of what you have earned. The completion date on a finished game is now the real moment it hit 100% when the app saw it.
- **Hours from "Other games" leave the total** at the bottom right as soon as you remove the game.
- **Hide completed games** toggle on the Steam and RetroAchievements pages. **Card size** now only shows in Grid view and sits before the View menu.
- **Levels:** the long badge list is a scrolling window instead of stretching the page.
- **Statistics:** the daily bar chart has a scale, guide lines, a date every week, the best day marked and hover details.
- **Tags removed** (right-click Tags, the #tag search and the Highlights card).
- **Friends server address hidden** by default; Settings > About has **Show the friends server address** for anyone running their own server.
- **RetroAchievements emulator support:** save an emulator and ROM per game, then Play in emulator from the right-click menu.

### 1.59.1
- **Page Destroyer after a theme change.** Switching theme rebuilds the window, which could leave the cursor in the search box (so the secret keys were ignored) or leave a stale "already running" flag. The window now takes focus back after a rebuild, and a game that is no longer on screen no longer blocks a new one.

### 1.59.2
- **Page Destroyer runs smoother on the DOS and terminal themes.** The theme's scan lines are already in the picture of the window the game starts from, so the effects layer is switched off while the game runs (it was blending over every frame and doubling the lines), and comes back when you leave.

### 1.59.3
- **Space Invaders and the Matrix rain** also switch the theme's effects layer off while they run, so they are smoother on the scan-line themes (the page behind them loses its scan lines until you leave).

### 1.60.0
- **Emulators per console.** Settings > Accounts has a list of every RetroAchievements console where you pick a default emulator.
- **Play in emulator** is now the only emulator item on a RetroAchievements game (right-click menu and the game's details). It asks for the game's ROM the first time, or for the console's emulator if none is set, and remembers both.
- **Tracked in the app:** a running game shows "Playing now" on its card, and the time it stays open is added up and shown in the game's details.

### 1.61.0
- **Now playing for Steam games.** The running game is found from Steam's own record on Windows (every ten seconds) or, failing that, from the Steam Web API (once a minute). Its card says "Playing now" and its details show the time this program has watched you play it.
- **Friends can see what you are playing** on your profile (Overview tab), with how long. The new "What I'm playing" box under "Share with friends" turns it off. A friend's line only shows while they have been seen on the server in the last ten minutes.

### 1.61.1
- **Friends list shows what they are playing** under their name ("> Playing ..."). This needs the friends server updated (the program shows nothing extra against an older server): rebuild it with `docker compose up -d --build`.

### 1.62.0
- **Add game by AppID** on the Steam page, for games from Family Sharing. A game you do not own is marked **Shared** on its card and survives updates; you can remove it from its right-click menu.
- **Cyberpunk pointers**: a full set (arrow, hand, text, move, the four resize arrows and an animated wait ring) that takes the theme's neon colour.
- **Developer tools: Recalculate hours** adds every game's hours up again, shows Steam, other games and the total, and fixes bad values.

### 1.63.0
- **New weekly challenges:** play several different games, start games you have not played yet, be active on several different days, and earn 500 to 1,000 XP in the week.
- **About 30 new badges:** Rare Hunter (under 5%), Ultra Rare (under 1%), Night Owl (midnight to 4am), Early Bird (4am to 7am), Marathon, Comeback (a game finished after a year away), Backlog Buster, Set Collector, Console Hopper, friends, and Challenger (daily challenges finished). They are available as numbers for badges of your own too. The counters start from this version.
- **Hero's Menu pointers**: a full set (arrow, hand, text, move, resize arrows and a turning-star wait animation) in the theme's gold.

### 1.63.1
- **Profile shows what you are playing** on the main card under your name and picture ("Playing now: ..."), for Steam games and for RetroAchievements games started from the program.
- **Recalculate hours explains itself.** It shows all games' hours (what badges and challenges use) next to what the Library page adds, and how many hours the page leaves out because of hidden games, "hide games with no achievements" and "hide completed games". The Library page's Hours total only adds the games it is showing.

### 1.63.2
- **"The download did not match its checksum" fixed.** Right after a release, GitHub can hand out an older copy of the jar for a few minutes while the update feed already lists the new checksum. The jar download now skips that cache, and if the checksum still does not match, the program waits, reads the feed again and retries up to three times before giving up (with a message that the new version may still be publishing).

### 1.63.3
- **Add game by AppID** is now the first item on the Steam page's second row.

### 1.63.4
- **Question windows with a text box** (like Add game by AppID) are tall enough for their wording again: the text box was squeezed into a thin line when the message ran to several lines.


### 1.63.5
- **Survives a power cut.** If the data file is empty or half written, the tracker now restores from the leftover save copy or your newest backup, keeps the damaged file aside as `data.corrupt-*.json`, and tells you what it did. If nothing can be read it starts empty instead of failing.
- **Saves are forced to disk** before the old file is replaced, so a power cut can no longer leave an empty file.
- **Start-up errors are shown** (they used to hide behind the logo) and saved to `startup-error.txt` next to the data file.
- Starting needs no internet: everything online (updates, friends, pictures) runs in the background and fails quietly.

### 1.63.6
- **A nicer file picker** everywhere the app asks for a file or folder (emulators, ROMs, game programs, theme import/export): a **Places** panel on the right with your **pinned folders** (★) and quick places (Home, Desktop, Downloads, Documents, Games, drives). Click one to jump there. **Pin this folder** / **Unpin** manage your list.
- It opens in the **details view** (sizes and dates) and remembers the last folder you used.

### 1.63.7
- **File picker:** the white empty space below and beside the file list is now the theme's colour (also when the window is resized), and the ★ next to pinned folders no longer shows as a "?" in themes whose font lacks it.

### 1.63.8
- **Smoother page turn in the Hero's Menu theme.** The turning pages are drawn with much less work per frame (plain copying instead of smoothing, one shading shape per page instead of one per slice, faster picture format), a gentler ease at the start and end, a slightly longer turn, and the clock starts after the first frame so the beginning no longer stutters. On a slower computer it draws wider slices by itself to keep up.

### 1.63.9
- **Achievement sets now read from Steam's page when the page text holds quote marks.** The page data comes wrapped in a quoted string, and my reader mis-handled any achievement name or description containing a quote, so many games came back as "no sets data found". They are read again automatically on the next updates (60 games per update), and the old failure notes are cleared.

### 1.63.10
- **Restoring a backup restarts the program** by itself, so the restored data loads cleanly (Settings > Backup and restore).
- **No data file but backups exist:** the program now offers to restore the newest backup instead of going straight to the setup card.
- **File picker:** the Pin button is shorter ("Pin" / "Pinned") so its text fits.

### 1.63.11
- **File picker: mouse Back and Forward buttons** move through the folders you have visited in that window (Back returns to the folder you came from, Forward returns to the one you went back from). **Alt+Left / Alt+Right** do the same from the keyboard.

### 1.63.12
- **"What's new" card after an update.** The first time you open the program after it has updated, a card lists what changed since the version you had before. It works with no internet (the change list travels inside the program). It can be switched off in Settings (About / updates), and Developer tools has a **Show** button to preview it. A brand-new install does not show it.

### 1.63.13
- **Developer tools: every pop-up in one list.** The "Pop-up cards" section now has a drop-down of every question, message, list card and window the program can show (about 50), grouped as Lists, Messages, Questions, Start-up and Window. They use pretend data and do nothing when answered; the "Window" entries (file picker, colour picker, a game's details and store page, statistics detail, a badge's details) open the real screen.

### 1.63.14
- **Developer tools:** the pop-up and test-sound drop-downs are wider, so the names can be read.

### 1.63.15
- **Developer tools:** the separate What's new, Setup card and Update pop-up sections are gone: all of them are now in the one Pop-up cards list.

### 1.63.16
- **Real Windows notifications.** Desktop notifications used the tray balloon, which Windows files under "Java", so the program never appeared in Settings > System > Notifications. They are now sent as proper Windows notifications under the name **Achievement Tracker** (it registers itself for your user only, no administrator needed) and so show up in that list. If Windows refuses one, the old tray pop-up is used instead, and the Developer tools test says which happened. A tick box in Settings > Desktop notifications switches back to the tray style.

### 1.63.17
- **Developer tools:** every drop-down (start-up animations, prestige tiers, pop-ups, sounds) is now as wide as its longest entry, so no name is cut off.

### 1.64.0
- **Linux support, including an Arch package.** `linux/PKGBUILD` (`makepkg -si`) installs the program with a launcher, menu entry and icon, and `sh linux/build-bundle.sh` makes a folder that carries its own Java. See docs/linux.md.
- **On Linux:** now playing is read from Steam's `registry.vdf`; notifications use `notify-send`; the launcher fixes blank windows on tiling window managers; and the update message points to the package manager when the program is installed system-wide.

### 1.64.1
- **Start-up animations no longer flicker on Linux and in virtual machines.** Fading a whole window and drawing a window with see-through corners flash on every step where there is no compositor, so the fade is skipped there (the animation just ends) and the splash is drawn as a plain square. Windows and desktops with a compositor are unchanged. The Linux launcher no longer forces the XRender drawing path.

### 1.64.2
- **Empty-card messages are laid out properly.** The text in the Rarest achievements card (before any achievements are read), the empty Favourites page and the store-page message was squeezed into a column one word wide. It now uses the full width of its card.

### 1.64.3
- **No built-in friends server address.** The program no longer carries a default server: the Friends page asks for the address you were given by whoever runs your server (it is always shown there until you are connected). Accounts that are already connected are not affected. The address is hidden once connected, unless Settings > About asks for it.

### 1.65.0
- **Guided tour.** A new tour dims the window and points at one part of the program at a time (the menu, each page, search and filters, Update now, Import library, the status bar), with a glowing outline around the part and a card that explains it. Use Next, Back and Skip, or the arrow keys, Enter and Esc. It is offered once after the first set-up and can be started from Settings > Guided tour (and from Developer tools). Pop-ups such as What's new wait while the tour is on.

### 1.65.1
- **The tour is bigger and more interactive.** The explanation cards are wider with larger text. Several steps now say "Try it" and let you click the highlighted part: the menu, the search box and the status filter. Fixed the Library step, which pointed at the wrong page and showed Statistics behind it. A new Status filter step was added, and the highlight follows the page while it finishes loading.

### 1.65.2
- **A longer, more hands-on tour (32 steps).** New steps cover arranging and managing cards and the layouts, setting a goal, switching between the Library tabs, the wishlist import, Favourites, the More menu, Friends, a quick look at every group of Settings, and the status line. The Friends server step has a button that opens the setup guide on GitHub, and the last step opens the documentation.
- **The tour card keeps out of the way** of drop-down lists on "Try it" steps, and the Settings steps always start from the page of cards, not the card you had open.
- **Clicking the status line opens a card of recent messages** with their times.
- Import library and search wording corrected, and the leftover mentions of tags removed from the docs.

### 1.65.3
- **Tour cards appear at once.** The text of each step no longer trails the page by half a second.
- **Pop-up cards work during the tour.** Opening Manage cards (or any other card) from a "Try it" step now leaves it fully usable; the tour steps aside to a small bar low on the left. Pressing Next closes the open card first, so it no longer follows you to the next page or blocks the buttons.
- **The Update now step works** even when the button is normally hidden (it only shows when something is waiting); it is restored when the tour ends.
- Typing in the search box or a list no longer moves the tour with the arrow keys or Enter.
- Page shortcuts are Ctrl+1 to Ctrl+8 (there are eight pages); the tour, Settings and the docs now say so.

### 1.65.4
- **The tour starts by itself on the first open**, as soon as the set-up card is gone, whether it was filled in or skipped.
- **The tour puts things back.** It no longer changes your remembered Library, Social and Favourites tabs or leaves you on a different page; when it ends you are back where you started. It always shows the Steam tab (not whichever tab you last used), and the Favourites step opens the list that has favourites in it.
- **The search box and status filter are cleared** when the tour moves on, so the To buy list is not left empty by a leftover search.
- The Layout list can now be opened during its step, and the card keeps to the far left on the More menu step so the menu is free.

### 1.65.5
- **The status message now sits in a card of its own** at the bottom left, so it is a proper box that the tour can highlight (it keeps a minimum width even when empty). Clicking it still lists the recent messages.
- **Tour cards are never cut off.** The card is sized again until its text and height agree, so a narrow window can no longer squeeze or clip the text. The More menu step is now a plain highlight (no "Try it"), which keeps its card out of the menu's way.

### 1.65.6
- **Two new hidden screens.** Both are found in the same way as the other secrets and can be switched off with the Easter eggs setting. In one the window goes dark and a green lantern follows your pointer, lighting a pool around it. The other is its opposite. Any key or click leaves. Developer tools can open both.

### 1.65.7
- **Memory use.** Java was keeping memory it no longer needed, so Task Manager could show a few gigabytes for a program that needed a small fraction of that. The app now asks Java to give unused memory back, runs one full clean-up after a minute of idleness (or when hidden to the tray), and limits its image cache to a share of the available memory. The launchers and installer also cap the heap at 2 GB (a rebuilt installer is needed for that part; updates only bring the rest).
- **Developer tools > Memory** can copy a memory report (heap, caches, threads, biggest object types) and free memory on demand, to help track down anything that still grows.

### 1.65.8
- **Shared games get a flag.** Games added from Family Sharing now carry a small flag next to their name in the list and sheet views (the card view still says Shared), so it works alongside any status.
- **Show only shared games** is a tick box in the row with the other Steam options (Hide completed games, Show only hidden games), and replaces the idea of a status.

### 1.65.9
- Same as the reworked 1.65.8 (shared flag in the list and sheet views, "Show only shared games" tick box), re-released under a new number so every installed copy picks it up.

### 1.66.0
- **Update wishlist button on the To buy page.** One click adds games you wishlisted on Steam and, after asking, removes the ones you took off your wishlist. It does the same as Import Steam wishlist in the More menu.

### 1.67.0
- **Themes are picked from preview cards.** Settings > Appearance shows every theme as a small picture of the program in that theme (colours, card shape and borders) instead of a drop-down. Click one, then press Apply. The built-in colour schemes in Theme and colours are cards too, and apply as soon as you click.
- **Finished games border and Start-up animation** are rows of buttons instead of drop-downs.
- **Discord Rich Presence is simpler.** The Application ID and Picture boxes are gone from Settings, because the built-in application needs neither. Anything you set there before is still used.

### 1.67.1
- **Your own colour presets.** Choose a custom background, card colour and accent, then **Save these colours as a preset...** and name it. Presets show as cards beside the built-in colour schemes, apply with one click, and can be deleted with **Delete selected preset**.

### 1.67.2
- **Theme cards show where the menu is.** The preview puts the menu along the top (DOS Menu Bar), on the right (Blue Menu), or as a taskbar with a Start button, matching the theme.
- **The Start-up animation buttons wrap** onto a second line instead of being cut off, and the Custom colour buttons and Text size box keep their own size instead of stretching across the card.
- **Clicking a theme card no longer makes the page jump.** The description line keeps a fixed height, the card grid is measured at the right height from the start, and the scroll position is put back after a rebuild.

### 1.68.0
- **A tidier Settings.** The home page groups its tiles under Connect, Customise and Look after it. Accessibility has its own tile instead of sitting in the middle of Appearance, and the tile descriptions say what is really inside. Long pages (Appearance, Discord, Accounts) have a row of buttons that jump to each card.
- **A new look for the cards.** On/off options are toggle switches, short lists are rows of buttons instead of drop-downs, and every card has an icon and a line under its title.
- **Colour presets and theme previews** from 1.67 are included: themes are picked from preview cards that show where the menu is, and your own colour presets can be saved and deleted.

### 1.69.0
- **Settings polish.** Fixed theme previews overlapping other controls and bleeding past their card; buttons line up; the Profile look page has a live preview card (ring, name and picture) above its settings; Cards and animations are spaced out; the Themes buttons are grouped into tidy rows.
- **Pill counters.** Text size and the Updating numbers are now - [number] + counters that can also be typed in.
- **Bigger, bordered jump buttons and round buttons.**
- **Colour pickers always show their colour.** A default colour is dimmed and crossed out, with "Theme colour" beside it.
- **Colour-blind mode applies to everything** (pictures, themes, dialogs), not just text.
- **Your own Discord application.** A switch in Discord Rich Presence shows the Application ID and Picture key boxes for people who make their own bot.

### 1.69.1
- **Tidier accent dots.** One even row of dots, and the Custom button is replaced by an empty dotted dot at the end that opens the colour picker (it fills with your colour once you use it).
- **Start-up animation has its own card**, laid out like the Profile preview: choices centred, with the Preview button centred underneath.

### 1.69.2
- **Weekly summary day** is one tidy row (Sun to Sat) instead of wrapping onto three lines.
- **Profile preview** now shows the level ring on the left with your picture and name beside it, like the Profile page.

### 1.69.3
- **Colour-blind mode is much faster.** The colour filter now reuses one picture and does whole-number maths per pixel, so menus and animations no longer lag with it on (a full window now takes about 2 ms to filter, a small change well under 1 ms).

### 1.69.4
- **Fixed the grey box** behind cards (Developer tools and every other card) when colour-blind mode is on. The filter now keeps see-through areas see-through, so the dimmed page and rounded corners show as normal.

### 1.70.1
- Internal changes only.

### 1.70.2
- Internal changes only.

### 1.70.3
- Internal changes only.

### 1.70.4
- Internal changes only.

### 1.70.5
- Internal changes only.

### 1.70.6
- Internal changes only.

### 1.70.7
- **RetroAchievements totals follow the Count button.** In Hardcore, the regular count and softcore points are left out of the numbers at the top; in Regular, the hardcore count, hardcore points and RetroPoints are left out.

### 1.71.0
- **New theme: Radial Menu, and a new `radial` menu layout.** The normal dark look with a half-circle menu in the bottom bar. Click the half circle and a round button with a symbol for every page fans out around it; point at one and it grows into a chip with the page's name and nudges its neighbours aside. The page you are on sits inside the half circle. The menu folds away when the mouse leaves. Themes can use it with `"layout": {"sidebar": "radial"}`. In this layout the level card sits in the bottom bar, and the menu buttons cannot be dragged to reorder.

### 1.71.1
- **Radial Menu:** choosing a page no longer folds the menu straight away. It stays open until the mouse moves away, or until you click the half circle or the current page's chip.

### 1.71.2
- **Pointer flicker.** The program no longer re-sets the mouse pointer on every mouse move when it has not changed (round menu, game sheets, profile cards, window edges), which could make the pointer flick between the arrow and the hand on Windows, especially after switching back to the window.

### 1.71.3
- **Theme pointers no longer flicker.** A theme with its own mouse pointers (the Terminal theme, for example) could make the pointer flick between the arrow and the hand over buttons and lists. The program now asks for the theme's own picture straight away instead of the plain system one, so the two no longer undo each other.
- **Tidy-up.** Text comparisons no longer depend on the computer's language (a Turkish Windows could miss the Windows or Linux check), unused code was removed, long parts of the program were split into smaller named pieces, and many more comments were added. Nothing should look or work differently.
- **Runs on Java 17.** The program is now built for Java 17 and newer, so a computer with Java 17 can run the jar directly instead of showing a "class file version" error.
- **Theme Maker is a web page.** The docs now link to the online Theme Maker instead of a download.

### 1.72.0
- **Played hours you set yourself.** A Family Sharing game (which Steam does not count for you) and any RetroAchievements game (the site keeps no play time) can now be given the hours you already played. Right-click the game and choose **Set played hours...**, or use the button in the game's window. You can type 12, 12.5, 12h 30m or 12:30, and 0 clears it. The hours show on the game and count in the Hours played total.
- **Pointer flicker, second part.** With a theme that has its own mouse pointers (Terminal, Cyberpunk), Windows could still flick between the arrow and the hand over a button because the window and the button disagreed about the pointer. The window now always uses the same pointer as the thing under the mouse.

### 1.72.1
- **Play in Steam gets out of the way.** Starting a game from Achievement Tracker now closes the game's window if it is open and minimises the program, so the game has the screen.

### 1.72.2
- **Play in emulator gets out of the way too.** Starting a RetroAchievements game in the emulator now closes the game's window and minimises the program, the same as Play in Steam.

### 1.72.3
- Internal changes only: leftover code the program no longer uses was removed and a few comments were tidied.

### 1.73.0
- **The game window has tabs.** Overview (the banner, numbers, quick facts and the play buttons), Achievements, Notes and, for Steam games, Cards. Click a quick fact on the Overview to jump to its tab.
- **Achievements tab.** Every achievement in the game, collected or not, with a search box, sorting (game order, rarest, easiest, recently unlocked, name) and filters for All, Collected, Uncollected and Hidden. Achievement pictures show, and the star still pins one to your Goals.
- **Hidden achievements stay hidden until you ask.** An achievement you have not earned shows only its name and rarity, with a note that it is hidden. Click it to be asked "Reveal its secrets?"; Reveal shows the details and remembers it, Hide again puts it back.
- **Notes with formatting.** A toolbar for bold, italic, underline, strikethrough, bullet, numbered and checkbox lists, headings and links, a live preview beside the box, lists that continue when you press Enter, and saving as you type. Old notes open unchanged.
- **Trading cards.** The Cards tab shows a Steam game's cards as pictures, the ones you own in colour and the missing ones dimmed, how many copies you hold and how many drops are left, with buttons for your Steam inventory and the market. Read from your public profile's card page and kept for a day.
- **A Goals page.** Goals have their own page in the menu (and a card on Profile), with filters for running, done and pinned achievements, drag to reorder, and Add a goal, Edit and Remove. The Goals card is gone from Highlights. For a menu order you saved earlier, Goals appears right after Highlights, and Ctrl+9 reaches the last page.

### 1.73.1
- **The Achievements tab now reads the whole list.** It only worked when Settings held the 17-digit Steam ID; a profile name (like the one most people type) left it showing just the saved list, without descriptions for achievements you had earned. Both now work, and the Cards tab and its buttons accept a profile name too.
- **Notes show as they look.** The Notes tab opens on your formatted notes. **Edit** opens the text box and toolbar on the right, and **Done** closes it again. An empty note says how to start one.

### 1.73.2
- **Cards open in Steam.** View in inventory and Open the card page now open inside the Steam app when it is installed, and in your browser only when it is not. The Sell on the market button is gone.
- **Achievement descriptions.** When Steam's two lists leave a description out, the game's public achievements page is read to fill it in. And when the Achievements tab cannot read the full list from Steam, it now says why under the list instead of quietly showing the saved one.

### 1.73.3
- **A closer look at a trading card.** Click a card on the Cards tab and it grows from its place to the middle of the window, with its name and whether you own it. Click anywhere or press Escape and it shrinks back.

### 1.73.4
- **Hidden achievements show their own picture.** The padlock placeholder is gone: an achievement you have not earned shows its real icon (dimmed, like the others). The padlock only appears when Steam gave no picture at all.
- **Removed the "Reveal its secrets?" step.** It could not show the real details for most games, so a hidden achievement now simply says it is hidden until you collect it.

### 1.73.5
- **No Cards tab for games without trading cards.** The app checks the game's Steam store page (the "Steam Trading Cards" category) and leaves the tab out when there are none. If the store has not answered yet the tab shows first and disappears once it does.
- **New wording for hidden achievements:** "This achievement's details are hidden. To see them, look at the achievement info in Steam."
- **Uneven achievement rows fixed.** When the Achievements tab was opened fresh, some rows could be taller than the rest until you scrolled and switched tabs. Wrapped text now asks the layout to measure again whenever its line count changes.

### 1.73.6
- **Collected achievements with no description** (the hidden ones, where Steam gives no text even after you earn them) now show the same "details are hidden, look at the achievement info in Steam" line instead of a blank gap.

### 1.74.0
- **Profile shows everything you are playing.** The "Playing now" line used to show one game, the Steam one first. It now lists the running Steam game and every emulator game started from the program, one line each with how long it has been going (an emulator game's time shows once it passes a minute).
- **Choose what it shows.** Settings > Profile look has a new **Playing now shows** box: everything (the default), only the Steam game, or only the emulator game. Reset on that card puts it back to everything.

### 1.74.1
- **The Playing now line names the emulator's system.** An emulator game now reads, for example, "Sly Cooper and the Thievius Raccoonus (PlayStation 2 emulator)" instead of just "(emulator)".

### 1.74.2
- **Missing-symbol boxes fixed** on the RetroAchievements game card ("Playing now" showed a box instead of the play arrow), on a Steam card's "Playing now" / "Shared" line, and on the Prestige animation (the star before "Bronze 1" and the fallback star). These were drawn with the program's own font, which lacks those symbols; they now fall back to a font that has them, as the rest of the program already did.

### 1.75.0
- **Filter the RetroAchievements list by console.** A new **Console** box sits next to Count. It lists only the consoles you actually have games for (it updates as your library changes), with **All consoles** at the top. Pick one to show just those games; the totals at the bottom follow the filter.
- **"Console" is no longer a sort option** on the RetroAchievements list; the filter replaces it. The Sheet view's Console column is unchanged.

### 1.75.1
- **Settings > Accounts > RetroAchievements emulators** has a new box, **Only show consoles I have games for**. Turn it on and the list shows just the consoles that have a game in your library, so the long list of consoles you never play is out of the way. It is off by default and the choice is remembered.

### 1.76.0
- **A Market page button on every trading card.** It opens that card's Steam Community Market listing (in the Steam app, or your browser when Steam is not installed). The same button is in the closer look.
- **The closer look shows the card's large picture** (the full-size artwork Steam shows when you click a card on its badge page) when the card page offers one, in its own proportions; otherwise it shows the card as before. Cards you saved before this update get the large picture the next time the card list refreshes (once a day).

### 1.76.1
- **The closer look's large picture no longer depends on being signed in.** Steam only puts the "enlarge" link on the card page when you are signed in, and the app reads that page without signing in. When there is no such link, the app now asks for the card's full-size picture directly (the same address as the card picture, without the size on the end).

### 1.76.2
- **The closer look's large picture now comes from the Community Market's public search**, which lists each card with its large picture and needs no sign-in (the card page only links it when you are signed in). Card lists are read again once after this update so the pictures are picked up. If the market does not answer as expected, the reply is saved to `~/.achievement-tracker/cards-market-<appid>.json` so the reader can be adjusted.

### 1.76.3
- **The card pictures report why they failed.** When the market search does not give a card's large picture (no answer, an error, or an unexpected reply), `~/.achievement-tracker/cards-market-<appid>.json` now says what happened, including the HTTP status.

### 1.76.4
- **Card large pictures: the market search is now asked in three spellings.** The first version got "Page Not Found" from Steam. The app tries each spelling of the filter in turn and keeps the first that answers; if none does, `~/.achievement-tracker/cards-market-<appid>.json` lists every attempt with its status.

### 1.76.5
- **Removed the Community Market picture lookup added in 1.76.2 to 1.76.4.** Steam answers that search with "Page Not Found", so it never worked and only made extra requests. The closer look shows the card picture and the **Market page** button. The card page's own large picture (only given when you are signed in) is still used if the page offers it.

### 1.76.6
- **Removed everything to do with a card's large picture.** The closer look shows the card picture (the large one needs a signed-in Steam page). The **Market page** button on each card stays.

### 1.77.0
- **Market page buttons now use each card's real market name.** Some cards are listed under a longer name (for example "Intro (Trading Card)"), so a link built from the name on the card page gave an error. For cards you own, the app now reads the exact market name from your inventory (your inventory must be public) and links straight to the listing. For a card you do not own, the button opens a market search for it among the game's cards. Card lists are read again once after this update.

### 1.78.0
- **New Trading cards page** (Library, next to Favourites): your cards across every game. Four views: **Drops left** (games with card drops still to come, most first), **Close to done** (sets one or two cards short, with a Market page button for each missing card), **Spare copies** (every card you hold twice or more) and **Missing cards** (all missing cards per game, each with a Market page button). Tap a game's name to open it. No prices are requested.
- **Read my games** reads the card pages of the games not read yet, slowly (one every second or two), and can be stopped at any time. It also reads your public inventory once for the exact market names. It stops with a message if Steam asks the app to slow down.
- Badge levels are not included yet.

### 1.78.1
- **Trading cards page: missing cards are shown as faded card pictures** laid out in a grid, like the game's Cards tab, in the Close to done and Missing cards views. Each has its Market page button, and a click gives the closer look.

### 1.79.0
- **Trading cards is now its own page in the menu, as a collection book.** Each page is one game's set (owned cards in colour, missing ones faded), two pages open at a time. The arrow in the bottom-right corner of the right page turns forward and the one on the left page turns back. A set of more than eight cards carries on over the next page.
- Buttons at the top: **All sets**, **Close to done** (hides every set missing 3 or more cards) and **Spare copies** (only games where you hold a card more than once, with a **+N** badge on each card that has spares; cards held once are dimmed).
- The Ctrl+1 to Ctrl+9 page shortcuts are gone (there are ten pages now). The other shortcuts stay.
- Other games has a new menu symbol so the two do not share one.

### 1.80.0
- **Spare copies show everywhere in the collection book.** A card you hold more than once now has a bigger **+N** badge and a ring round it on every page (and in a game's Cards tab), not only in a separate view.
- **Spare copies is now a checkbox** ("Spare copies only") instead of a tab. Ticked, the book holds only games where you have spares and the cards you hold once are dimmed.
- **Left and Right arrow keys turn the page** (they still move the cursor when you are typing in the search box).
- **Search box** on the Trading cards page: find a game or a card by name. A game's name shows its whole set; a card's name shows just the matching cards on that game's page.

### 1.81.0
- **Trading cards has three ways to view your cards**, chosen from a **View** drop-down like the Library's (remembered between runs): **Binder** (the two-page book), **List** (a row per game with its counts, a progress bar, missing, spare and drops-left tags; click a row to open that game's set in the binder) and **Array** (every card of every game in one scrolling grid, the game's name under each card).
- **Spare copies only** in the binder now shows only the cards you hold more than once (a game's page holds just its spare cards), rather than the whole set. The List and Array views follow it too.
- Search works in all three views.

### 1.82.0
- **Collected only** checkbox on the Trading cards page: hides the cards you do not have yet (a game's page then holds just the cards you own, and a game you own none of is left out). It works in the Binder, List and Array views, and together with Spare copies only. The two checkboxes now sit on their own row under the buttons.

### 1.83.0
- **Sort drop-down on the Trading cards page**: **Most played** (the old order), **A to Z** and **Z to A** by game name. It works in the Binder, List and Array views (in the Array view the games are in that order, with each game's cards together) and is remembered between runs.

### 1.84.0
- **Trading cards sorting reworked.** Two drop-downs: what to sort by (**Recently played**, **Name** or **Hours played**) and the direction (**Descending** or **Ascending**). The default is recently played, most recent first. Choosing Name switches the direction to Ascending (A to Z), and the other two to Descending; change the direction afterwards if you want it the other way. Both are remembered between runs.

### 1.85.0
- **The mouse wheel turns the pages of the binder** (scroll down for forward, up for back, one page per flick; a touchpad works too). It turns pages while the pointer is over the book; over the rest of the page it scrolls as before.
- **The binder is a 3 x 3 grid per page** (nine cards a page; a set with more carries on over the next page). The cards on a binder page are a little smaller so three rows fit.
- The Sort and View drop-downs are wide enough for their longest choice (they were clipping "Recently played" and "Descending").

### 1.86.0
- **Binder pages are always a full 3 x 3**: slots with no card (the end of a set, or a page of filtered cards) show a blank card silhouette instead of empty space.

### 1.87.0
- **Switch pages off**: Settings > Appearance > **Menu pages** has a switch for every page in the menu. A page you switch off leaves the menu and the round menu (Settings always stays; Ctrl+K still finds a hidden page, and switching it back on returns it to its place).
- **Round menu tidied**: the buttons are now spaced evenly along the arc instead of by angle (which squashed and overlapped the ones at the two ends), the arc is wider, and a few buttons (when pages are switched off) sit close together in the middle rather than spreading out.
- **The binder's page arrows follow the theme**: they are drawn like the theme's buttons (round or square corners, flat, bevelled, outlined) with the theme's button colour and a square arrow tip.
- **Page turning is animated**: turning a page (arrows, Left and Right keys or the mouse wheel) slides the old pages out and the new ones in. It is off with "Turn off all animations".

### 1.87.1
- Fixed Settings running slow when the radial menu was on: the Appearance page (and other settings pages) kept laying itself out again and again without end, keeping the window busy all the time. It now lays out once and then rests.

### 1.87.2
- Playing now shows the real name for games that are not in your own list (family-shared games, free games), instead of "App 1234567". The name is taken from Steam's install file on this computer, else the public store page, and remembered.

### 1.87.3
- The RetroAchievements "Last played" post now uses the game's icon as its picture instead of the first in-game screenshot.

### 1.87.4
- The Recently played tiles for RetroAchievements games show the game icon (whole, on a darkened backdrop of itself) instead of the first in-game screenshot.

### 1.88.0
- Challenges like "Unlock X in Game Y": click the challenge to open that game on its Achievements tab with the achievement already searched for.

### 1.88.1
- Discord webhook links from Discord Canary and PTB (canary.discord.com, ptb.discord.com) and versioned links (/api/v10/webhooks) are accepted.

### 1.89.0
- Trading cards: a **Page size** drop-down in the Binder view (2 x 3, 3 x 3, 4 x 3, 4 x 4 cards per page; rows x cards per row). The card size follows the page size so taller pages stay readable. It is remembered (setting `cards_grid`) and hidden in List and Array views.
- The Trading cards controls now wrap onto more lines on a narrow window instead of being cut off.

### 1.89.1
- Statistics: the weekly date under the Steam achievements per day chart no longer prints over the "today" label.
- All themes that have menu icons (Windows 95, Windows 7, Windows XP, 16-bit, Summit, Balatro, Blue menu, Aurora) now have icons for Goals and Trading cards. Theme makers can set `goals` and `cards` in `navIcons`.

### 1.89.2
- Internal: the theme test now expects the new Goals and Trading cards icons (no change to the app).
