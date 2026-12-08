# Troubleshooting and FAQ

## Setup and updates

**My Steam library is empty.** Your Steam **Game details** must be **Public** (Steam > Profile > Edit Profile > Privacy Settings). Also check the key and the Steam ID or profile name in Settings > Accounts > Steam, then press Update now.

**Steam says access denied (403).** The key is wrong, mistyped or was revoked. Make a new one at steamcommunity.com/dev/apikey.

**A game shows 0 achievements.** Many games have none. Tick **Hide games with no achievements**. Demos, playtests and betas are skipped by default (Settings > Accounts > Steam).

**RetroAchievements games are missing.** Check your user name and Web API key (retroachievements.org > Settings > Accounts). Use **Import Want to Play** to add games from your list, and update.

**Update now seems slow.** The first update checks every game. Later ones only check games that are new, were played since, or are stale. Big libraries take a few minutes.

**The program says an update is available but cannot install it.** The program replaces its own jar, so its folder must be writable. Reinstall with the installer (per-user folder), or move the jar to a folder you own.

**It will not start (double-click).** Java 17 or newer is required for the plain jar. Run `java -version` in a terminal. The Windows installer brings its own Java.

## Display

**Text is cut off or buttons overlap.** Lower the **Text size** (Settings > Appearance > Theme and colours), or try a theme with a normal font. Some themes use a monospace fallback font that is wider than the one they were designed for.

**A theme looks wrong or some text is missing.** Look under the theme list in Settings for notes. Switch to **Built-in look** to compare. Fonts named by a theme are used only if installed.

**I applied a theme with a hidden system title bar and cannot move the window.** Drag the theme's own title bar at the top. Double-click it to maximise. Resize from the outer edge of the window. To go back, open Settings (Ctrl+,) > Appearance > Themes and choose the built-in look.

**The window is stuck in full screen.** Press **F11** or **Esc**.

**Pictures are missing on cards.** Banners download in the background the first time and are then cached. Press Update now, wait a moment, and check the internet connection.

## Notifications and Discord

**No desktop notifications.** Tick **Show desktop notifications** in Settings > Sound and notifications, and choose what to be told about. The program must be running (in the tray is fine).

**Discord posts do not arrive.** Press **Send sample** in Settings > Discord. Check the webhook link is complete and that the channel still has the webhook. Check the post kind is switched on under "Post when".

**A role is not pinged.** Add the bot token and server id, press **Check bot**, then use the exact role name. See [Discord and notifications](discord-and-notifications.md).

**Rich Presence does not show.** Discord must be running on the same computer (the desktop app, not the web page). Check Settings > Discord > Discord Rich Presence: the box is ticked, if you entered your own Application ID it is the long number from discord.com/developers (not a token; empty uses the built-in one), and **Check** says "Connected to Discord". In Discord, Settings > Activity Privacy must allow sharing your activity. A picture appears only if an asset with that exact name was uploaded to your application (it can take a few minutes after uploading). Discord Flatpak and Snap installs are searched too.

## Friends

**Create my account fails.** Check the server address (include `http://` or `https://`) and that the server is running and reachable from your computer. See [Running the friends server](friends-server.md).

**A friend cannot see my profile.** Under "Share with friends" tick the parts you want to publish; it is sent after each update.

**"Sign in with Steam" does nothing or says not found.** The friends server must be updated to a version that supports it (`docker compose up -d --build`). Also check the server address works in a browser.

**Steam sign-in says it could not be confirmed.** Close the tab and try again from the program. The server must be able to reach steamcommunity.com.

**I deleted my data and want my friend code back.** Social > Friends > **Sign in with Steam**, with the same Steam account you used before. Accounts made with "Create without Steam" cannot be recovered.

## Data

**I lost my data.** Settings > Backup and restore > **Restore**. The newest 5 daily backups are kept.

**I want to start fresh.** Close the program and rename or delete `~/.achievement-tracker/data.json`. Keep a backup first.

**Where is my data?** See [Your data, backups and privacy](data-and-privacy.md).

## Still stuck?

Open an issue on the GitHub page with the program version (Settings > About and help), what you did and what you saw. Do not paste your Steam key.
