# Game lists

This page covers the Steam, RetroAchievements, To buy and Favourites tabs, which share the same tools.

## Finding games

- **Search** accepts part of a name and ignores accents. **Ctrl+F** jumps to the box.
- **Sort by** any column, in either direction (the ▲/▼ button). Ties are put in alphabetical order. Sorting by **Collected** orders games by how much of each is done.
- **Console** (RetroAchievements list only): a box next to Count that shows the games for one console. It lists only the consoles you have games for, so you are never offered one that would be empty. Pick **All consoles** to see everything again. The list is not sorted by console any more; use this filter.
- **Grid / List** toggle. Grid shows banner cards; List shows compact rows with the columns you choose.
- **Card size** slider (remembered). **Compact mode** in Settings makes cards narrower, shorter and tighter so more fit on screen (press Apply).
- **Hide games with no achievements** and **Show only hidden games** tick boxes.
- A totals bar along the bottom of the window shows Showing, Hours, Collected, Total, Done and Left for what is on screen.
- **Quick jump (Ctrl+K):** type part of a name and press Enter to open that game, or type a page name to go there.

Lists only draw what is on screen, so very large libraries stay fast (100,000 games were tested). Banners and icons download once in the background and are cached on disk, so lists do not flicker while you scroll.

## Backlog status

Each game has a status shown as a coloured dot (hover it for an explanation):

| Status | Meaning |
|---|---|
| **Active** | Played recently and not finished. |
| **Idle** | Not played for a while. You choose how long under Settings > Updating ("A played game becomes IDLE after"); 0 means never. |
| **Backlog** | Owned but not started. |
| **Completed** | Every achievement unlocked. |

You can set the status by hand (right-click) and set it back to automatic. Finished games get a glowing border: gold, your accent colour, rainbow or none (Settings > Appearance). The status colours can be changed too.

## The game window

Double-click a card (or choose **Open details**) for the game window. It has tabs along the top:

- **Overview:** the banner, status, collected, done, left, hours, last played and last unlock, with quick facts on the right (achievements still needed, your rarest unlock, trading cards, your notes; click one to open its tab), the **Achievement sets** section for games that have sets, and the **Play in Steam** and **Open store page** buttons (or **Play in emulator** and **Open on RetroAchievements**).
- **Achievements:** every achievement in the game, with a **search** box, a **sort** menu (game order, rarest first, easiest first, recently unlocked, name) and filters for **All**, **Collected**, **Uncollected** and **Hidden**. The star on an achievement you still need pins it to your Goals. The full list, with descriptions, is read from Steam when the tab opens (your Steam key and your Steam ID or profile name are needed in Settings); without that, or when Steam cannot be reached, it shows what is saved: the achievements you still need and your rarest unlocks, with the reason Steam gave under the list. RetroAchievements games show the same saved list.
- **Notes:** your notes for the game, shown as they will look. Press **Edit** to open the text box on the right, with a toolbar for **bold**, *italic*, underline, ~~strikethrough~~, bullet, numbered and checkbox lists, headings and links. The notes on the left update as you type. Press **Done** to go back to reading. Typing `-` or `1.` starts a list and Enter continues it; Ctrl+B, Ctrl+I and Ctrl+U format the selection. It saves as you type. Notes are plain text with a little markdown, so older notes open unchanged.
- **Cards** (Steam games that have trading cards; a game without any has no Cards tab): the game's trading cards as pictures, the ones you own in colour and the missing ones dimmed, with how many copies you hold and how many card drops are left, Click a card for a closer look: it grows to the middle of the window (click anywhere or press Escape to close it). Each card also has a **Market page** button (on the card and in the closer look): it opens the card's exact Steam Community Market listing when your inventory shows its market name (cards you own), and a market search for it otherwise,. There are also buttons that open your Steam inventory and the game's card page inside the Steam app (in your browser when Steam is not installed). They are read from your public profile's card page (your Steam **Game details** must be public) and kept for a day. If a game has no cards the tab says so.

### Hidden achievements

A hidden achievement you have not earned shows its picture, its name and the share of players who have it; its description says "This achievement's details are hidden. To see them, look at the achievement info in Steam." Once you earn it, it shows in full.

## Right-click menu

| Item | What it does |
|---|---|
| Open details | The game window above. |
| Open Steam / RetroAchievements page | Steam games open in the Steam app when it is found. |
| Play in Steam | Starts the game through Steam. The game's window is closed and Achievement Tracker is minimised so the game has the screen (the same from the **Play in Steam** button in the game's window). **Play in emulator** does the same for RetroAchievements games. |
| Copy name / Copy app id | To the clipboard. |
| Add to favourites | The heart; also on the Favourites tab. |
| Pin to the top | Keeps the game first in the list whatever the sort. |
| Hide from the Steam list | Removes it from view. Bring it back with **Show only hidden games**. |
| Hide (To buy) | A hidden To buy game never posts a sale message. |
| Store overview (To buy) | A page like the Steam Store. |
| Remove | Takes it off the list. |

## RetroAchievements specifics

Retro cards use the first in-game screenshot as the background and show the console. Regular and Hardcore counts are separate; points are shown too. A gold border marks a mastered game. The **Columns** menu in list view chooses which columns to show.

## Hide completed games
Tick **Hide completed games** under the toolbar on the Steam and RetroAchievements pages to leave out everything at 100%. The Card size slider only shows in Grid view.

## Playing RetroAchievements games from the app
1. In **Settings > Accounts > RetroAchievements emulators**, pick the emulator for each console you play (RetroArch, RALibretro, DuckStation, PCSX2 and others; it must have RetroAchievements support). The box **Only show consoles I have games for** above the list hides every console that has no game in your RetroAchievements library.
2. Right-click a game (or open its details) and press **Play in emulator**. The first time, the program asks for the game's ROM file and remembers it. If no emulator is set for that console yet, it asks for that too and saves it as the console's default.
3. While the emulator is open the card shows **Playing now**, and the time is added to the game's details ("Played in the emulator from this program"). Only games started from the program are counted.

Log in to RetroAchievements inside the emulator so your achievements count; the program only starts it.

## Playing now (Steam)
The program notices which Steam game is running, with no need to find its exe. On Windows it reads Steam's own record of the running game every ten seconds; anywhere else (or if that is not available) it asks Steam's Web API once a minute, which needs your Steam key and ID and a public "game details" setting on your Steam profile. The running game's card says **Playing now**, and the game's details show the time this program has watched you play it. This is separate from Steam's own hours.

On the Profile page the line under your level shows every game you are playing right now: the Steam game and each emulator game started from the program, one line each with how long it has been running (an emulator game shows its system, such as "SNES emulator"). If you only want one of them there, open Settings > Profile look and set **Playing now shows** to "Only the Steam game" or "Only the emulator game".

Friends see what you are playing on your profile (Overview tab) while you are online. Turn it off with the **What I'm playing** box under "Share with friends" on the Friends page.

## Shared (family) games
Press **Add game by AppID** on the Steam page and type the game's AppID or paste its store link. A game you do not own is marked **Shared** on its card and is kept through updates (it is not removed as "no longer in your library"). Press Update afterwards to read its achievements; Steam only returns them for a shared game you have actually played. Right-click a shared game to remove it.

### Hours you played that cannot be counted
Steam does not report play time for a game you only borrow, and RetroAchievements keeps no play time at all. To add the hours you already played, right-click the game and choose **Set played hours...** (or press **Set played hours** in the game's window). Type the time as `12`, `12.5`, `12h 30m` or `12:30`; type `0` to clear it. A shared game's hours are used in your totals like any other Steam game. A retro game's hours show in its window and are added to **Hours played** on the Stats page. Hours of retro games you play through this program's emulator buttons are still counted on their own, so only add the time from before.


## Trading cards page

Trading cards has its own page in the menu: a **collection book**. Each page is one game's set, with the cards you own in colour and the missing ones faded. Two pages are open at a time; the arrow in the bottom corner of the right page turns forward and the one on the left page turns back. A game's name opens the game, a card opens a closer look, and each card has a **Market page** button (no prices are looked up). Left and Right arrow keys and the mouse wheel over the book turn the page too; the pages slide across when turned (not with animations off), and the corner arrows are drawn like the theme's buttons. A page holds nine cards (3 x 3) unless you change it with the **Page size** drop-down next to View (Binder view only): 2 x 3, 3 x 3, 4 x 3 or 4 x 4 (rows x cards per row; taller pages get slightly smaller cards). A set with more cards than fit carries on over the next page, and empty slots show blank card silhouettes. The buttons at the top choose what the book holds: **All sets** or **Close to done** (hides the sets missing 3 or more cards). Cards you hold more than once always show a ring and a **+N** badge (how many spares). Tick **Collected only** to hide the cards you do not have yet, and **Spare copies only** to see just the cards you hold more than once. The **View** drop-down switches between **Binder**, **List** (a row per game with a progress bar; click a row to open it in the binder) and **Array** (every card in one grid, with the game under each). The **Sort** drop-downs order the games by recently played (the default), name or hours played, in descending or ascending order. The **Search** box finds a game or a card by name. **Read my games** reads the games not read yet, slowly, and can be stopped. Your Steam **Game details** (and, for exact market names, your inventory) must be public.
