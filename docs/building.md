# Building from source

For developers. The program uses plain `javac` and **no third-party libraries**. It needs a JDK 17 or newer.

## Commands

```
sh desktop/build.sh                                   # builds desktop/achievement-tracker.jar
sh core-tests/run.sh                                  # core tests (no libraries, no network)
sh desktop/test.sh                                    # desktop tests (includes the friends server and the theme parser)
sh desktop/release.sh 1.37.0 "<jar url>" "notes"      # writes release/achievement-tracker.jar and release/latest.json
```

`desktop/run.bat` and `desktop/run.sh` start the program. The Windows installer is built by `desktop/windows/Make-Installer.bat` and `Installer.iss`; `Make-Share-Package.bat` makes a zip with an exe that does not need Java.

## Layout of the code

| Folder | What it holds |
|---|---|
| `app/src/main/java/app/achievementtracker/core/` | **Core:** plain Java with no interface code. Steam and RetroAchievements clients, alerts, XP, badges, challenges, statistics, JSON. Shared with the Android app. |
| `desktop/src/app/achievementtracker/desktop/` | **Desktop:** the Swing interface. |
| `desktop/res/` | Resources packed into the jar: icons, built-in themes (`res/themes`). |
| `desktop/test/`, `core-tests/` | Tests. |
| `server/` | The friends server (one Java file) and its README. |
| `docs/` | This documentation. |

### Desktop classes worth knowing

| Class | Role |
|---|---|
| `DesktopApp` | The window: builds the sidebar, header, pages and status bar; start-up; tray; update loop. |
| `Look` | Colours, fonts, and every custom-painted control. Reads the active theme (`Look.skin`). |
| `Skin`, `Skins` | The theme: parsing and validation, the registry of built-in and user themes, import, export, share codes. |
| `Arrange` | The layout API: moves the window's parts between areas. |
| `Fx` | The scanlines, vignette and flicker overlay. |
| `Pages` | Page transitions (fade, wipe, none). |
| `CardList`, `ProfilePanel`, `StatsPanel`, `LevelsPanel`, `SettingsPanel`, `FriendsPanel`, `ChatPanel`, ... | The pages. |
| `FileStore` | The single data file, backups and prefs. |
| `Updater`, `AppUpdater` | Updates of the data and of the program itself. |
| `Hub` | Client of the friends server. |
| `Sfx`, `Confetti`, `Splash`, `PrestigeAnim` | Sounds and animations. |
| `BootScreen`, `Overture` | Full-screen start-up animations a theme can ask for (`boot`, `summit`, `cards`, `title`, `glitch`), drawn entirely with code. |

## Writing code that follows themes

`Look.skin` is the active theme (null for the built-in look). Anything drawn by hand should use `Look.RR` instead of `RoundRectangle2D.Float`, `Look.chrome` and `Look.buttonBody` for panels and buttons, `Look.tc` for text that should follow `case`, `Look.sem` for good/bad colours and `Look.motionOn("name")` before starting an animation, so a theme can change it. See the [theme reference](THEMES.md).

## Releasing

1. Update `CHANGELOG.md`.
2. Run both test scripts.
3. `sh desktop/release.sh <version> "<jar url>" "<note>"`.
4. Commit the changelog, `release/achievement-tracker.jar` and `release/latest.json` to the release repository `cu186br/achievement-tracker-desktop` and push. The in-app updater reads `release/latest.json` from the `main` branch.

## The friends server

See [Running the friends server](friends-server.md). Build and run with `server/run.sh` or Docker.

## Other forms of the project

A Google Sheet script (`SteamTracker.gs`) and an Android app share the ideas and the core. They are described in `ANDROID.md` in the source repository. The desktop app does not use the Google Sheet.
