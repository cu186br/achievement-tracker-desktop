# Achievement Tracker: what it is and what it is built with

## What the tool is for

Achievement Tracker keeps all of your game achievements in one place. It reads your Steam library and your RetroAchievements account, then shows how far along you are in every game: percentage complete, hours played, hardcore count, which games are finished, which are active, idle or in your backlog, and which achievements are the rarest.

On top of the tracking it adds things to keep you playing:

- A **Profile** page with a level and XP system, daily challenges, a showcase of your favourite badges, a Goals card (for everything together or for one game, with many things to count), and a prestige system with trophies and an animation.
- **Highlights**, **Statistics** (click the Over time graph for a detailed one), **Favourites** and a **To buy** list that watches Steam Store prices.
- **Discord posts** through a webhook when you unlock something, finish a game, hit a rare achievement or when a game goes on sale, plus a weekly summary.
- **Desktop notifications**, sounds and confetti after an update, and automatic updating of the games in the background from the system tray.
- Backups, restore, a full theme system (fourteen built-in themes and your own), custom colours and a draggable menu and Profile layout.

It comes in three forms that share the same ideas: a Google Sheet script (`SteamTracker.gs`), an Android app, and the desktop app. The desktop app (Java) and the Android app share one pure-Java core (`app/src/main/java/app/achievementtracker/core`) that holds the logic. The desktop app keeps its data in a single local file and does not connect to the Google Sheet.

## Libraries

The desktop app uses **no third-party libraries**. It is built with plain `javac` against the Java standard library (JDK 17 or newer) and produces one jar.

| Part of Java | How it is used |
|---|---|
| Swing and AWT (`javax.swing`, `java.awt`) | The whole interface. Cards, bars, rings, the colour picker, the Profile layout, confetti and the prestige animation are custom painted. |
| `javax.sound.sampled` | Plays the sound effects. The program's own sounds are generated in code (a small synthesizer with reverb); a theme can also bring its own WAV files. |
| `javax.imageio` | Loads and saves images such as the profile picture. |
| `java.net` | Web requests, through a small HTTP client written for the app. |
| `java.security` | SHA-256 to verify a downloaded update. |
| `java.time` | Dates and time zones for streaks, daily challenges and the weekly summary. |
| `java.nio.file`, `java.io`, `java.util.zip` | The data file, daily backups, restore, and the updater. |

Written by hand rather than taken from a library: a JSON reader and writer, the synthesized sound effects, the update-and-restart logic, and the colour picker.

## APIs and web services

| Service | How it is used |
|---|---|
| Steam Web API (`api.steampowered.com`) | Your owned games, playtime and achievement progress (needs your free API key). |
| Steam Store (`store.steampowered.com`) | Prices for the To buy list, in your chosen country's currency, and store pages. |
| Steam Community (`steamcommunity.com`) | Finds your account from a profile name. |
| Steam image servers (`cdn.akamai.steamstatic.com`, `cdn.cloudflare.steamstatic.com`) | Game covers and icons. |
| RetroAchievements Web API (`retroachievements.org`, `media.retroachievements.org`) | Your retro games, hardcore progress and their images (needs your username and API key). |
| Discord webhooks (`discord.com`) | Sends posts to a channel. With an optional bot token and server id it can look up role names so a post can ping a role, and `everyone` or `here` can be pinged when the webhook is allowed to. |
| GitHub raw hosting (`raw.githubusercontent.com`) | The self-updater reads `release/latest.json` and downloads the new jar, checking its SHA-256 first. |
| Google Sheets, Drive and OAuth (`sheets.googleapis.com`, `www.googleapis.com`, `oauth2.googleapis.com`) | Used by the Sheet script and the shared core's sync code. The desktop app does not use them. |

## Tools used while building it (not part of the app)

A JDK, Xvfb with Java's Robot class for screenshot testing, and plain shell scripts (`build.sh`, `test.sh`, `release.sh`) for building, testing and publishing a release.
