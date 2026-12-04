# Achievement Tracker (desktop)

> **AI disclosure.** This program and its documentation were made with substantial help from an AI model (Claude, made by Anthropic): the AI wrote and edited much of the code, the text and the built-in themes at the author's direction, and the author chose what to build and tested it. It has automated tests in this repository, but AI-written code can still contain mistakes, so read the [changelog](CHANGELOG.md) before updating and keep backups of your data (Settings > Backup).

A desktop program for Windows, Mac and Linux that keeps all of your game achievements in one place. It reads your **Steam** library and your **RetroAchievements** account, shows how far along you are in every game, and adds a level and XP system, badges, daily challenges, goals, price tracking, Discord posts and notifications on top.

Everything is kept in one file on your computer. There is no account to make and no server of ours. It talks only to Steam, RetroAchievements, Discord (if you set a webhook) and GitHub (to update itself).

See [ABOUT.md](ABOUT.md) for what it is for and the libraries and web services it uses. See [CHANGELOG.md](CHANGELOG.md) for what changed in each version.

## Contents

1. [Install and first run](#install-and-first-run)
2. [The pages](#the-pages)
3. [Working with game lists](#working-with-game-lists)
4. [Updating your data](#updating-your-data)
5. [Levels, XP, badges and challenges](#levels-xp-badges-and-challenges)
6. [Goals](#goals)
7. [Discord](#discord)
8. [Notifications, sound and confetti](#notifications-sound-and-confetti)
9. [Look and feel](#look-and-feel)
10. [Keyboard shortcuts](#keyboard-shortcuts)
11. [Data, backups and privacy](#data-backups-and-privacy)
12. [Updating the program](#updating-the-program)
13. [Building from source](#building-from-source)

## Install and first run

- **Needs:** Java 17 or newer (free from adoptium.net), unless you use the Windows installer, which includes its own runtime.
- **Run:** double-click `desktop/run.bat` (Windows) or run `desktop/run.sh` (Mac, Linux), or run the jar: `java -jar achievement-tracker.jar`.
- **Windows installer:** `desktop/windows/Make-Installer.bat` and `Installer.iss` build `AchievementTracker-Setup.exe` (per-user install, Start menu, optional desktop shortcut, uninstaller). `Make-Share-Package.bat` makes a zip with an exe that does not need Java. Both are untested on Windows.
- **First run:** with no accounts set up, a short card asks for your Steam API key and Steam ID or profile name, and optionally your RetroAchievements username and key, then starts the first update. A start-up animation (a trophy badge drawing itself) plays while the program opens.

You need a free Steam Web API key (steamcommunity.com/dev/apikey) and, for retro games, a RetroAchievements Web API key (on retroachievements.org: your name > Settings > Applications). Make sure your Steam game details are public.

## The pages

The menu on the left lists the pages; **drag a button up or down to reorder them** (the order is remembered). Your level is always shown at the bottom of the menu.

### Profile
Your player card with name, picture, Steam level, join year, XP bar and (after prestiging) your prestige trophy. Below it are cards you can arrange freely:

- **Recently played** (up to 12 games, with a side-to-side scroll bar; click a game for its details), **Challenges** (Daily / Weekly / Monthly tabs), **Showcase**, **Badges** and **Goals**.
- **Drag a card to move it, pull any edge or corner to resize it (a card never gets smaller than its text needs).** Cards snap to the page edges and to each other, never overlap, and bounce when others get in the way. When you let go, cards rise to the nearest snap point above them. The page keeps its scroll position while you work.
- **Manage cards** (top right) switches cards on and off. A card you turn back on appears below the others. Right-click a card to hide it or reset it.
- **Spacer cards**: in Manage cards, Add a spacer as many times as you like. A spacer is an empty, resizable card with a dashed outline that you use to space things out. Right-click one to remove it.
- **Layouts**: a Layout menu (Standard, Stacked, Showcase on top) and a **Reset layout** button.
- **Showcase**: pin up to 6 finished games and badges, name your profile, and **Save profile picture** as a PNG.

### Highlights
This week (with Weekly and Yearly recap pop-ups), Goals, Next to finish, Rare achievements to chase (the rarest ones you still need), Your rarest achievements, a Timeline of your latest unlocks, Since your last update, Tags.

### Steam
Every Steam game as a banner card (or a list row). Each card shows the banner, the title, a coloured dot for the backlog status, and collected / total with the percentage. See [Working with game lists](#working-with-game-lists).

### RetroAchievements
Your retro games as cards with the game's first in-game screenshot as the background, the game icon, the title and the console. Regular or Hardcore counts, points, and gold borders for mastered games. A **Columns** menu lets you choose what to show.

### To buy
Games you want. Cards show the current Steam Store price (with the currency code), the percent off when on sale, and a **LOWEST SEEN** mark when it is the lowest price the program has recorded.

- Add a game by name or by app id, **import your Steam wishlist**, and remove games with a right-click.
- **Check prices** reads them now; they are also read automatically every few hours after an update. Prices use your store country (Settings > Updating).
- Click a card (or right-click > **Store overview**) for a page laid out like the Steam Store: screenshots, description, release date, developer, publisher, platforms, genres, Metacritic score, price and lowest seen. Details are kept for 3 days.
- **Hide a game** (right-click > Hide) to leave it off the list; a hidden game never posts a sale message. Tick **Show only hidden games** to see and unhide them.
- Sale posts (on sale, new lowest price) go to Discord and/or desktop notifications when switched on, optionally through their own **Price webhook**.

### Favourites
Right-click any Steam or RetroAchievements card and choose Add to favourites. The page lists them with the same sort, search and views. Favourites show a small heart on their cards.

### Other games

Games outside Steam. Add a game, optionally choose its program (.exe), and while the tracker is open and that program is running its time is counted (checked every 20 seconds). You can also add or take off time by hand, or edit the total. The hours count in your Hours total. Programs running as administrator may be invisible to the tracker; add time by hand for those.

### Statistics
Totals, completion spread, achievements per day, most played, closest to 100%, RetroAchievements by console, a daily activity heat map, backlog status bars, and the rarest and easiest achievements you still need.

- **Over time** is a line chart for Steam achievements, games finished, hours, retro achievements or retro points (30 days, 90 days, all time). **Click it for a detailed graph**: value axis and date ticks, a hover read-out (date, value, change since the previous saved day), ranges up to 365 days, a series picker, a Smooth option and summary boxes (start, now, change and %, average per day, best single gain, days with gains, highest and lowest).
- The chart grows from daily snapshots the program saves. **Fill from earned dates** reads the unlock date of every achievement you already earned and fills in your real past (hours played cannot be filled).

### Levels
Your level and XP, how each kind of XP is earned, the level road from 1 to 100 with titles and emblems, every badge with its XP, and **Prestige**. At level 100 (495,000 XP) you can prestige: your level resets to 1 and you gain a star (Bronze, Silver, Gold, Platinum, Diamond, Mythic) and a trophy. Everything else you earned stays. Prestiging plays an animation and sound.

### Settings
A grid of cards, each opening inside the window: Steam, RetroAchievements, Updating, Discord, Discord posts one by one, Notifications, Look and feel, Backup and restore, and About and updates. Cards are wide and put short options two to a row on a big window. Every card has its own **Apply** and **Revert** buttons.

## Working with game lists

- **Search** (accent-free; type `#tag` to show only games with that tag), **Sort by** any column in either direction (ties are put in alphabetical order), and a **Grid / List** toggle. Sorting by Collected orders games by how much of each is done.
- **Card size** slider (remembered), **Hide games with no achievements**, **hide individual Steam games** (right-click > Hide from the Steam list; tick Show only hidden games to bring them back), and a totals bar along the bottom of the window.
- **Backlog status** per game: Active, Idle (not played for a while; you choose how long), Backlog or Completed, shown as a coloured dot (hover it for an explanation). You can set the status by hand and set it back to automatic. Finished games get a glowing border (gold, your accent, rainbow or none).
- **Game info window** (double-click a card): banner, status, collected, done, left, hours, last played, last unlock, the achievements you still need (easiest first, with the share of players who have each), your rarest unlocks in the game, and your **Notes**.
- **Right-click a card**: open details, open its Steam or RetroAchievements page (Steam opens in the Steam app when found), copy name or app id, add to favourites, **pin to the top**, edit **tags**, hide (To buy), remove.
- **Quick jump** with Ctrl+K: type part of a name and press Enter to open that game or go to a page.
- Banners and icons download once in the background and are cached on disk, so lists do not flicker while you scroll. Lists only draw what is on screen, so very large libraries stay fast.

## Updating your data

- **Update now** (top right) shows up when there is something new in your Steam library, and checks every game that is new, was played since the last check, or is stale, and keeps going until all are done. It can also update by itself every N minutes while the program is open, or in the background from the system tray.
- **Import library** adds every Steam game you own straight away; **Import Want to Play** adds your RetroAchievements list. Both skip games you already have, and the next update fills in achievements, points and pictures.
- After an update you may get sounds, confetti, notifications and Discord posts for what changed (see below). The first update only notes where you are, so a big library does not announce old goals.
- Closing the window asks whether to keep running in the system tray (so updates carry on) or close completely.

## Levels, XP, badges and challenges

- **XP** comes from achievements, finished games, hours played and RetroAchievements mastery. Levels run from Newcomer up to level 100, each title with its own emblem.
- **Daily, weekly and monthly challenges**: four new daily challenges (unlock achievements, finish a game, and play 1 to 5 hours), three weekly ones (new every Monday) and three monthly ones (new on the 1st). XP is paid once after an update. Only daily challenges count towards the streak. Finishing every challenge in a category pays a bonus (+100 daily, +300 weekly, +800 monthly). Each category lets you **Skip** one challenge per period (a day, a week, a month); the replacement is never one you could finish straight away. Play time comes from Steam hours going up and from the Other games page.
- **Badges**: 70 built-in badges (ladders for achievements, games finished, retro mastery, hours, library size, points, levels, prestige and streaks) plus your own. **New badge** is a badge maker with starter ideas, symbol and goal shortcuts, a live preview and a plain sentence of what earns it. Click a badge for a large pop-up with your progress and the XP it pays. Every badge you earn can post to Discord.

## Friends and chat

Friends, chat and parties use a small server you (or a friend) run: see `server/README.md` (one Java file, no libraries). In the app, open **Friends**, enter the server address and your name, and press **Create my account**. You get an 8 character **friend code**.

- **Friends**: send a request with someone's code; when they accept, you can **View** their overview, badges, goals and showcase, or **Compare** stats side by side (the higher number lights up). You can see who is online. Under "Share with friends" you choose which of the four parts you publish; it is sent after each update and whenever you change it. There are no passwords, and no Steam key or other private data leaves your computer.
- **Chat** (own page): a conversation with each friend, with unread counts. Messages to someone who is offline wait on the server until they connect.
- **Parties**: **Create a party**, invite friends from its header, and chat together. Any member can invite friends; you can be in one party at a time. **Leave**, or as host **End party** (which ends it for everyone). Join and leave notices appear in the chat.
- New messages and invites show in the bottom bar, and as a desktop notice when you are not on the Chat page. Messages are saved on your computer too, and can be up to 500 characters.

## Goals

The **Goals** card on Profile (and on Highlights) shows each goal with a progress bar. **Add a goal** opens a window:

- **Game**: a text box with suggestions as you type. Leave it empty to count everything together, or pick one game.
- **What to count, for all games**: total achievements, games finished, hours played, achievements in a week, achievements in the last 30 days, Steam games owned, average completion, reach a level, challenge streak, retro achievements, retro points, retro games mastered.
- **What to count, for one game**: achievements, hours played or completion %.
- Enter a target and press Add. Remove a goal with its Remove button.

## Discord

Settings > Discord sends posts to a channel through a webhook.

- **What gets posted** (each kind has its own on/off switch under "Post when"): game finished, goals reached, each unlock, last played with new achievements and their descriptions, rare achievements (you choose what counts as rare, default 5%), level ups, badges and challenges, To buy sales and lowest prices, a weekly summary on the day you choose, and a warning when an update runs into trouble (at most one every six hours).
- **Discord posts, one by one**: for each kind, set the title, colour (with a Reset button) and the role to mention, and press **Send sample**. Titles can use `{game} {done} {total} {pct} {name} {console}`.
- **Look**: short or full posts, which fields show, a picture or none, a sender name and picture.
- **Ping a role by name**: add a bot token and your server id, press **Check bot**, then type role names (separated by commas) in a post's role box. `everyone` and `here` also work when the webhook's role has the Mention Everyone permission.
- **Price webhook** (optional): sale posts go to their own channel.

## Notifications, sound and confetti

- **Desktop notifications** for finished games, goals, each unlock, and level ups, badges and challenges, each switched on separately from Discord.
- **Sounds** are generated in code, with no audio files: a chime for a new unlock, fanfares for a finished game and a level up, and a long, rising prestige sound timed to the prestige animation. **Confetti** plays for finished games and level ups. Both can be turned off.

## Look and feel

Settings > Look and feel:

- **Themes** (Dark, Black, Light, Midnight, Forest, Mocha, Paper and more) and 16 accent colours or your own, plus your own background and card colours (the text colour follows the theme) with one colour picker (hue, saturation, brightness) and a Reset button.
- **Text size** (11 to 20, default 20), compact cards, card size, percentage on cards, the finished-games border, and the backlog status colours.
- **Tab animation pause** (0 to 1000 ms), start-up and prestige animations, sound volume, sound and confetti switches.
- Statistics, Profile and Levels animate the first time you open them in a session (numbers count up, bars fill); the level bar in the menu fills only at start-up.
- **F11** goes full screen.

## Keyboard shortcuts

| Keys | Does |
|---|---|
| Ctrl+K | Quick jump to a game or page |
| Ctrl+F | Search |
| F5 or Ctrl+R | Update now |
| Ctrl+1 to Ctrl+9 | Go to the pages in your menu order |
| Ctrl+, | Settings |
| F11 | Full screen |
| Esc | Close a card or leave full screen |

## Data, backups and privacy

- **Where:** `~/.achievement-tracker/data.json` holds everything (100,000 games save in under a second); pictures are in `~/.achievement-tracker/images`; backups in `~/.achievement-tracker/backups`. The file is saved on a background thread.
- **Backups:** a copy is saved once a day and just before the program updates itself. **Only the newest 5 are kept** and older ones are deleted. Settings > Backup and restore has **Back up now**, **Open backup folder** and **Restore** (your current data is backed up first).
- **Privacy:** your keys stay on your computer. The program contacts only Steam, RetroAchievements, Discord (your webhook) and GitHub (updates). It does not connect to the Google Sheet.

## Updating the program

Settings > About and updates shows the version, **Check now** and **Install and restart**. The program also checks a few seconds after start and every 6 hours (it asks first, and "Later" skips that version). The new jar is downloaded, checked against its SHA-256 and that it is this program, then swapped in after the program exits and restarted. Your data is untouched. The feed is `release/latest.json` in the `cu186br/achievement-tracker-desktop` repository; the update needs a writable install folder (the installer's per-user default is).

## Building from source

Plain `javac`, no third-party libraries:

```
sh desktop/build.sh          # builds desktop/achievement-tracker.jar
sh core-tests/run.sh         # core tests (no libraries, no network)
sh desktop/test.sh           # desktop tests
sh desktop/release.sh 1.14.0 "<jar url>" "notes"   # writes release/achievement-tracker.jar and latest.json
```

The code is in two layers: `core/` is plain Java with no interface code (Steam and RetroAchievements clients, alerts, XP, badges, challenges, statistics, JSON), shared with the Android app, and `desktop/` is the Swing interface. The older Android app and Google Sheet script are described in ANDROID.md.
