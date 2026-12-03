# Achievement Tracker

**All your game achievements in one place.** Achievement Tracker is a free desktop program for Windows, Mac and Linux. It reads your **Steam** library and your **RetroAchievements** account and shows how far along you are in every game. On top of that it adds levels and XP, badges, daily challenges, goals, price tracking for games you want, Discord posts and friends.

![Profile page](docs/images/profile.jpg)

Everything stays on your computer in one file. There is no account to make and no server of ours. The program talks only to Steam, RetroAchievements, Discord (if you set a webhook) and GitHub (to update itself).

## What you get

- **Every game, one view.** Banner cards (or a list) with collected / total, percentage, hours, backlog status and a glowing border when you finish one. Search, sort, tags, favourites and pinning.
- **Levels and XP.** Earn XP from achievements, finished games and hours played. Climb 100 levels with titles and emblems, then prestige for a star and a trophy.
- **Daily, weekly and monthly challenges** and **70 badges** (plus a badge maker for your own).
- **Goals** for anything you want to count, for all games or just one.
- **To buy list** that watches Steam Store prices and tells you about sales and new lowest prices.
- **Statistics** with an "Over time" graph, an activity heat map, and the rarest achievements you still need.
- **Discord posts and Rich Presence** when you unlock something, finish a game or a game goes on sale, plus desktop notifications, sounds and confetti.
- **Friends, chat and parties** through a small server you or a friend can run.
- **Themes.** Dark, light and more built in, and a theme system that can change everything, not only colours. Seven full themes are included: DOS, a DOS menu bar, Aurora Glass, Windows 95, Windows XP, Windows 7 Glass and Terminal.
- **Runs in the tray** and keeps your games up to date in the background. Backups every day, automatic updates of the program itself.

## Get started in five minutes

1. **Install.** Download the program from this page.
   - **Windows:** run `AchievementTracker-Setup.exe`. It brings its own Java.
   - **Mac / Linux / no installer:** install Java 17 or newer (free from [adoptium.net](https://adoptium.net)), then run `java -jar achievement-tracker.jar`.
2. **Get a Steam key.** Open <https://steamcommunity.com/dev/apikey>, sign in and make a free key. Make sure your Steam **game details are public** (Steam > Profile > Edit Profile > Privacy).
3. **Start the program.** A short card asks for your Steam key and your Steam ID or profile name. For retro games, also add your RetroAchievements name and key (retroachievements.org > your name > Settings > Keys).
4. Press **Update now**. Your games fill in.

More detail, with pictures, is in [Getting started](docs/getting-started.md).

## Pages at a glance

| Page | What it is for |
|---|---|
| **Profile** | Your player card, recent games, challenges, showcase, badges and goals, on cards you can drag and resize |
| **Highlights** | This week, next to finish, rare achievements to chase, a timeline of your latest unlocks |
| **Levels** | Your level, how XP is earned, the level road, every badge, and Prestige |
| **Statistics** | Totals, charts, heat map, the detailed Over time graph |
| **Library** | Steam, RetroAchievements, To buy and Favourites |
| **Other games** | Games outside Steam, with play time counted for you |
| **Social** | Friends, chat and parties |
| **Settings** | Accounts, updating, Discord, notifications, look and feel, backups |

![Library page](docs/images/library.jpg)

## Themes

Open **Settings > Appearance > Themes**, pick one and press **Apply**.

| | | |
|---|---|---|
| ![Windows 95](docs/images/theme-win95.jpg) **Windows 95** | ![Windows XP](docs/images/theme-winxp.jpg) **Windows XP** | ![Windows 7 Glass](docs/images/theme-win7.jpg) **Windows 7 Glass** |
| ![Terminal](docs/images/theme-terminal.jpg) **Terminal** | ![Aurora Glass](docs/images/theme-aurora.jpg) **Aurora Glass** | ![DOS Window](docs/images/theme-dos.jpg) **DOS Window** |

You can make your own. A theme is a small text file (or a zip with pictures, a font and sounds) that can change colours, shapes, fonts, animations, layout and pictures, and it can never run code, so sharing them is safe. See [Making a theme](docs/themes-guide.md) and the full [theme reference](docs/THEMES.md).

*The screenshots use made-up demo data.*

## Documentation

| Read this | To learn about |
|---|---|
| [Getting started](docs/getting-started.md) | Installing, keys, first run, fixing common problems |
| [The pages](docs/pages.md) | Every page and what you can do on it |
| [Game lists](docs/game-lists.md) | Search, sort, tags, status, right-click menu, Quick jump |
| [Updating your data](docs/updating-data.md) | How updates work, importing, the tray |
| [Levels, XP, badges, challenges and goals](docs/levels-xp-badges.md) | The whole reward system |
| [Discord and notifications](docs/discord-and-notifications.md) | Webhooks, post types, role pings, Rich Presence, sounds |
| [Friends, chat and parties](docs/friends-and-chat.md) | Using the Social page |
| [Running the friends server](docs/friends-server.md) | Hosting it: plain, Windows, Docker, Cloudflare Tunnel |
| [Settings](docs/settings.md) | Every setting, card by card |
| [Themes: a guide](docs/themes-guide.md) | Using, importing, sharing and making themes |
| [Theme reference](docs/THEMES.md) | Every key a theme can set |
| [Your data, backups and privacy](docs/data-and-privacy.md) | Where files live, what leaves your computer |
| [Keyboard shortcuts](docs/shortcuts.md) | All of them |
| [Troubleshooting and FAQ](docs/troubleshooting.md) | When something is wrong |
| [Building from source](docs/building.md) | For developers: layout of the code, tests, releases |
| [About](ABOUT.md) | What it is built with and which web services it uses |
| [Changelog](CHANGELOG.md) | What changed in each version |

## Updating

The program checks for new versions by itself (and asks before installing). You can also press **Check now** in Settings > About and updates. Your data is never touched by an update.

## Licence and credit

Steam and RetroAchievements are trademarks of their owners. This is an independent program and is not made by or endorsed by Valve or RetroAchievements. Windows, DOS and similar names in the theme list only describe a style; the themes use original artwork.
