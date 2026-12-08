# Achievement Tracker

> **AI disclosure.** This program and its documentation were made with substantial help from an AI model (Claude, made by Anthropic): the AI wrote and edited much of the code, the text and the built-in themes at the author's direction, and the author chose what to build and tested it. It has automated tests in this repository, but AI-written code can still contain mistakes, so read the [changelog](CHANGELOG.md) before updating and keep backups of your data (Settings > Backup).

A desktop program for Windows, Mac and Linux that keeps all of your game achievements in one place. It reads your **Steam** library and your **RetroAchievements** account, shows how far along you are in every game, and adds a level and XP system, badges, daily challenges, goals, price tracking, Discord posts, desktop notifications, friends and many themes on top.

Everything is kept in one file on your computer. There is no account to make and no server of ours. The program talks only to Steam, RetroAchievements, Discord (if you set a webhook), a friends server (only if you enter one) and GitHub (to update itself).

![Profile](docs/images/profile.jpg)

## Get it

| You use | Do this |
|---|---|
| **Windows** | Run `AchievementTracker-Setup.exe`. It installs for your user only, so no administrator is needed, and includes its own Java. |
| **Arch Linux** | Use the package in `linux/` (`cd linux && makepkg -si`). See [Linux](docs/linux.md). |
| **Anything else** | Install Java 17 or newer and run `java -jar achievement-tracker.jar`. |

You need a free Steam Web API key and your Steam ID, and for retro games a RetroAchievements Web API key. The first run walks you through it, and then a short guided tour shows every part of the program. Full steps: [Getting started](docs/getting-started.md).

## What it does

- **Profile, Highlights, Levels, Statistics:** a player card with level and XP, cards you arrange yourself, this week at a glance, the road from level 1 to 100 with badges and Prestige, and charts that grow from daily snapshots.
- **Library:** every Steam game, your RetroAchievements games, a To buy list with Steam prices and wishlist import, and Favourites, with search, sorting, backlog status and a right-click menu.
- **Other games:** games and platforms outside Steam, with hours counted while they run.
- **Challenges and goals:** daily, weekly and monthly challenges that earn bonus XP, and goals such as 5,000 achievements.
- **Social:** friends, chat and parties through a friends server that you or a friend run. Nothing connects until you enter an address.
- **Discord and notifications:** posts to a channel through a webhook, and desktop pop-ups, sounds and confetti.
- **Themes:** built-in looks from Windows 95 to a terminal, and you can import, share or make your own.
- **Safe by design:** automatic backups, recovery from a damaged data file, and no keys leave your computer.

| | |
|---|---|
| ![Library](docs/images/library.jpg) | ![Levels](docs/images/levels.jpg) |

## Documentation

The full guide is in [docs](docs/README.md): getting started, every page, settings, game lists, updating, levels and XP, Discord, friends, themes, Linux, troubleshooting, and building from source. [ABOUT.md](ABOUT.md) says what it is for and which web services it uses, and [CHANGELOG.md](CHANGELOG.md) lists what changed in each version.

## Your data

`~/.achievement-tracker/data.json` holds everything, with pictures in `images` and a copy saved once a day in `backups` (the newest five are kept). Restore from **Settings > Backup and restore**. See [Your data, backups and privacy](docs/data-and-privacy.md).

## Updating

The program checks for a new version by itself, asks before installing, checks the download against its SHA-256 and keeps your data untouched. See [Updating your data](docs/updating-data.md) and **Settings > About and help**.

## Building from source

Plain `javac`, no third-party libraries. See [Building from source](docs/building.md).
