# Settings

![Settings](images/settings.jpg)

**Settings** is a grid of eight tiles in three groups (Connect, Customise and Look after it). Each opens its cards inside the window, with a **< All settings** link to go back. On a long page, a row of buttons under the title jumps to each card. Every card has its own **Apply** and **Revert** buttons at the bottom. Apply is greyed out until something on that card has changed; Revert puts that card back to what was last applied. If you leave Settings with changes that were not applied, you are asked whether to apply them, discard them or stay. The sliders for the pause between tab animations and the sound volume still take effect as you move them. On/off options are switches, and short lists of choices are rows of buttons.

| Group | Tile | Cards inside |
|---|---|---|
| Connect | [Accounts](#accounts) | Steam, RetroAchievements, RetroAchievements emulators, Store prices |
| Connect | [Discord](#discord) | Discord Rich Presence, Discord, Role mentions, Discord look, Discord posts one by one |
| Customise | [Appearance](#appearance) | Themes, Theme and colours, Cards and animations, Menu pages, Profile look, Backlog status colours |
| Customise | [Accessibility](#accessibility) | Accessibility |
| Customise | [Sound and notifications](#sound-and-notifications) | Desktop notifications, Friends and chat, Sound and confetti |
| Look after it | [Updating](#updating) | Updating (automatic updates, idle games, the tray) |
| Look after it | [Backup and restore](#backup-and-restore) | Backups |
| Look after it | [About and help](#about-and-help) | Version and program updates, Keyboard shortcuts |

**Your own colour presets.** Under Theme and colours (with the built-in look), choose a background, card colours and an accent, then press **Save these colours as a preset...** and name it. It appears as a card next to the built-in colour schemes; click it to use it, and **Delete selected preset** removes it.

**Text size and numbers.** Text size, and the numbers under Updating, are pill counters: press - or + (hold to repeat) or type a number and press Enter.

**Accent colour.** Click a dot, or the empty dotted dot at the end to pick your own.

**Colours.** Every colour shows its swatch. When a colour is left on the default, the swatch is dimmed and crossed out with "Theme colour" beside it; click it to choose your own, and press **Default** to go back.

**Profile preview.** A card above Profile look shows your ring, name and picture as you change the settings below it.

**Themes.** Click a card to choose a full theme (see [Themes](themes-guide.md)); each card is a small preview of that theme's colours and shapes, and **Apply** uses it. Also: **Import file**, **Import code**, **Open themes folder**, **Save a template**, **Export** and **Copy share code**. Notes about anything a theme set wrongly appear under the list.

## Accessibility

| Option | What it does |
|---|---|
| Colour-blind mode | Off, Red-green (protanopia, deuteranopia) or Blue-yellow (tritanopia). Swaps red and green for colours that stay apart on price tags, hearts, ratings and the status dots. It wins over a theme's good/bad colours, and the filter is applied to the whole window (pictures, themes and dialogs), not only text. |
| Reading font | A dyslexia-friendly font with a little extra letter spacing. Needs OpenDyslexic, Lexend or Atkinson Hyperlegible installed on your computer; it is picked up automatically. |
| Motion | Turns off all animations: tab fades, the opening intro, smooth scrolling, confetti and level-up effects. |
| Pointers | Turn off to keep your system mouse pointers instead of the theme's own. Takes effect at once. |

**Backlog status colours.** The small dot on each Steam card. Click a colour to change it; **Reset to the defaults** puts them back.

Other appearance features: Statistics, Profile and Levels animate the first time you open them in a session (numbers count up, bars fill; the level bar in the menu fills only at start-up). **F11** goes full screen.

## Sound and notifications

**Desktop notifications.** Switch on **Show desktop notifications** and choose what to be told about (finished games, goals, each unlock, level ups, badges and challenges).

**Friends and chat.** Only when desktop notifications are on, and only when you are not already looking at that page: direct messages, party chat messages, party invites, friend requests, a friend comes online (only while the program is in the background).

**Sound and confetti.** **Sound** on/off with a **Volume** slider, and **Confetti** on a level up or a finished game.

## Updating

| Setting | Meaning |
|---|---|
| Update by itself every (minutes) | 0 to 1440. 0 means only when you press Update now. |
| A played game becomes IDLE after | Days, weeks or months without playing before a game turns Idle. 0 means never. |
| Closing the window | Keep running in the system tray so updates continue. |
| Ask me each time I close the window | Shows the choice every time. |

## Discord

See [Discord and notifications](discord-and-notifications.md) for each setting, including **Discord Rich Presence** (Application ID, picture and what to show): Webhook link, Price webhook, Sender name, "Post when" switches, Role mentions (bot token and server id), Discord look (short or full posts, fields, picture, banner, sender picture) and the weekly summary day and what counts as rare.

## Backup and restore

A copy of your data is saved by itself once a day. **Only the newest 5 are kept** and older ones are deleted. Buttons: **Back up now**, **Open backup folder**, **Restore** (your current data is backed up first). The card shows the backup folder. See [Your data, backups and privacy](data-and-privacy.md).

## About and help

- **Version**, and **Check now** / **Install and restart** for the program itself. The program also checks a few seconds after start and every 6 hours (when "Look for a new version by itself and ask me before installing" is on). The new jar is downloaded, checked against its SHA-256 and that it is this program, then swapped in after the program exits and restarted. Your data is untouched.
- **Update link**: the feed address (`release/latest.json` in the `cu186br/achievement-tracker-desktop` repository). It rarely needs changing, so it is hidden until you tick "Show the update link".
- **Keyboard shortcuts**: see [Keyboard shortcuts](shortcuts.md).

## Guided tour

**Settings > About and help > Start the tour** (it also starts by itself the first time the program is opened, as soon as the set-up card has been filled in or skipped) dims the window and walks through the program one part at a time. The part being explained is cut out of the dimming and outlined with a soft glowing border, and a small card beside it says what it is.

- **Next** and **Back** (or the Right and Left arrow keys, or Enter) move between steps. **Skip tour** or **Esc** leaves it at any point.
- The tour opens each page for you and does not change anything in your data. While it is on, the window underneath cannot be clicked.
- The glow pulses unless animations are turned off.
- Steps that say **Try it** let you click the highlighted part. The tour covers card arranging, the library tabs, the wishlist, favourites, goals, friends (with a button to the friends server guide) and a look at every group of settings.

## Start-up animation

Settings > Appearance > **Menu pages** has a switch for every page in the menu. Switch a page off and it leaves the menu and the round menu (Settings always stays); Ctrl+K still finds it, and switching it back on puts it back where it was.

Settings > Appearance > Cards and animations > **Start-up animation** lets any theme (or the built-in look) play a start-up animation: the theme's own, none, Boot log, Summit, Card table, Title screen or Glitch. **Preview** plays the one you picked. The "Turn off all animations" switch still wins.

## Easter eggs

Settings > About and help has an **Easter eggs** switch. Ticking it and pressing Save turns off the hidden games and secret boxes.

## The file picker

Every Browse / Choose button opens the same picker. The **Places** panel on the right lists your pinned folders (★) and quick places; click one to go there. **Pin this folder** adds the folder you are in, **Unpin** removes it. It opens in the details view and starts in the last folder you used.

The mouse's Back and Forward buttons (or Alt+Left / Alt+Right) step through the folders you have visited in the picker.
