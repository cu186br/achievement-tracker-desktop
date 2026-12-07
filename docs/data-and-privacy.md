# Your data, backups and privacy

## Where things are

| What | Where |
|---|---|
| Everything (games, hours, badges, prices, goals, settings, your keys) | `~/.achievement-tracker/data.json` |
| Pictures (banners, icons, profile picture) | `~/.achievement-tracker/images` |
| Backups | `~/.achievement-tracker/backups` |
| Your own themes | the `themes` folder next to the data file |

`~` is your user folder (on Windows, `C:\Users\<you>`). The data file is saved on a background thread, and 100,000 games save in under a second.

## Backups

- A copy is saved once a day and just before the program updates itself.
- **Only the newest 5 are kept**; older ones are deleted by themselves.
- **Settings > Backup and restore** has **Back up now**, **Open backup folder** and **Restore**. Restoring backs up your current data first.
- **After a power cut or crash:** if the data file is damaged, the program restores from the leftover save copy or the newest backup by itself, keeps the bad file as `data.corrupt-*.json`, and tells you. To do it by hand, copy the newest file from `backups` over `data.json`.
- To move to a new computer, copy `data.json` (and, to avoid re-downloading pictures, the `images` folder) into the same place there.

## Privacy

- Your keys stay on your computer, in the data file.
- The program contacts only:
  - **Steam** (Web API, Store, Community and image servers)
  - **RetroAchievements**
  - **Discord**, only if you set a webhook (and the bot lookup if you add a token)
  - **GitHub**, to look for program updates
  - **your friends server**, only if you set one up
- It does not connect to any server of ours, and it does not connect to the Google Sheet script.
- The friends server receives only what you choose to share, your name and friend code, and (if you sign in with Steam) your public Steam ID. Steam's own page does the sign-in; neither this program nor the server sees your Steam password. No Steam key or other private data leaves your computer. See [Friends, chat and parties](friends-and-chat.md).
- Themes are data only (colours, numbers, words, pictures, a font and sounds). They cannot run code. Theme files are read in memory, paths inside a theme cannot leave it, and each file is capped at 4 MB.
