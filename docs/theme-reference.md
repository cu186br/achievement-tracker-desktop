# Making a theme

A theme is data, not code: colours, numbers, words, pictures, one font file and a few short sounds. It can never run anything, so sharing themes is safe. Everything is optional; whatever you leave out keeps the built-in look, so a theme can be three lines long.

## Where themes live

| Form | How |
|---|---|
| One file | `my-theme.json` in the themes folder (no pictures, fonts or sounds) |
| A package | `my-theme.attheme` (a zip with `theme.json` at the top and an `assets/` folder) |
| A folder | `my-theme/theme.json` plus `assets/` (handy while you are working on it) |

Settings > Appearance > Themes has **Open themes folder**, **Import file**, **Import code**, **Export**, **Copy share code** and **Save a template** (a file listing every key with its default). Theme files can be up to 4 MB each; paths inside a theme may not leave it (`..`, absolute paths and drive letters are refused).

A **share code** (`ATTHEME1:...`) is the whole theme as one line of text. It exists only for themes without pictures, fonts or sounds. Use Export for the rest.

## The file

```json
{
  "format": 1,
  "id": "dos", "name": "DOS Window", "author": "you", "version": "1.0", "description": "one line",
  "base": "dark",
  "colors": { ... }, "shape": { ... }, "font": { ... },
  "motion": { ... }, "effects": { ... }, "assets": { ... }
}
```

Unknown keys are ignored and a wrong value is reported under the theme in Settings, then skipped. Colours are `#rrggbb` (or `#rgb`).

### colors
`bg` page · `side` sidebar · `card` panels and cards · `text` · `muted` · `line` dividers and field outlines · `border` frame colour (defaults to `line`) · `chip` plain buttons · `onChip` text on plain buttons · `track` empty bars · `accent` · `onAccent` text on the accent · `good` `bad` `warn` prices, hearts, ratings · `status` `{BACKLOG, ACTIVE, IDLE, COMPLETED}` dot colours.
`accentLocked: true` makes the theme's accent win over the one picked in Settings; otherwise a picked accent wins. The colour-blind mode, if turned on, wins over `good`/`bad`/`warn`.

### ring
The round level bar (Profile, Levels and the profile picture): `style` `round` (default) · `flat` · `segmented` · `square` (a frame that fills round its edge) · `double` (two thin rings with a diamond marker) · `ticks` (a dial of marks) · `gauge` (a 270-degree dial with a knob) · `pixel` (blocky, for retro looks) · `chip` (a poker chip); `glow` true or false (a soft glow round the filled part; round, double, square and gauge); `thickness` 3 to 26; `size` 70 to 220 (the Profile page ring, default 104); `segments` 8 to 120 (for `segmented`); `fill` and `track` are `text`, `accent`, `muted` or `#rrggbb` (the fill follows the colour you pick in a theme's settings card when you name `text` or `accent`). Anything the person sets in Settings > Appearance > Profile look wins over the theme.

### shape
| Key | Values |
|---|---|
| `radius` | 0 square · 1 as built · up to 3 rounder (applies to every corner, pills included) |
| `frame` | `round` (a thin line) · `line` · `double` (two lines) · `bevel` (raised) · `none` |
| `borderWidth` | 0 to 6 pixels |
| `shadow` | `{x, y, color}` a hard drop shadow under panels, cards and windows |
| `buttons` | `flat` · `bevel` · `shadow` · `outline` · `text` |
| `buttonFormat` | wraps every button label, e.g. `"< %s >"` |
| `nav` | sidebar choice: `pill` · `bar` · `invert` · `marker` |
| `navDividers` | `true` draws a thin line between the buttons of a menu that runs along an edge. Such a menu uses the same text size as the program name beside it (and shrinks its words only when the window is too narrow). |
| `navInStart` | `true` (with `brandStyle: "button"`) makes the Start button the only menu: the side menu is not shown, the Start menu lists every page with its `navIcons` picture, and the Start button, menu rows and window buttons are drawn larger. Put `level` in a bottom region so the side panel has nothing left (it is then left out). |
| `bars` | progress bars: `round` · `square` · `blocks` |
| `titlebar` | windows: `plain` · `bar` (filled with the accent) · `double` |
| `brand` | the two words at the top of the sidebar |
| `brandCursor` | `true` shows a blinking block after the last brand word, like a shell waiting for you |

### font
`family` (a name or a list; the first installed one is used) · `file` (a `.ttf` inside the theme, registered when the theme is applied; it wins over `family`) · `scale` 0.6 to 1.8 · `case` `none`/`upper`/`lower` (labels, buttons, headings; game names keep their case) · `tracking` letter spacing · `crisp` (no text smoothing, for pixel fonts) · `bold` (false keeps bold text regular) · `caret` `line`/`block`/`underscore` · `caretBlink` in ms.
The **dyslexia font** option in Settings still wins over the theme's font.

### cards
`opacity` 0 to 1: how solid panels and cards are (profile cards, statistics tiles, settings cards). Below 1 the page behind shows through.
`gameOpacity` 0 to 1: the same for the game cards in the lists.
With a `background` picture, panels that only paint the plain page colour become see-through so the picture really shows; panels with their own colour (cards, fields, menus, dialogs) stay solid unless `opacity` lowers them.

### layout
Moves the parts of the main window. Every part has a name and every area has a name; a theme can put any part in any area, in any order.

```json
"layout": {
  "sidebar": "top", "header": "top", "statusBar": "bottom", "sidebarWidth": 240, "gap": 10,
  "place": {
    "update": { "in": "sidebar-bottom", "order": 1 },
    "import": "header-left",
    "search-label": "hidden"
  }
}
```
| Key | Values |
|---|---|
| `sidebar` | `left` · `right` · `top` · `bottom` (along an edge the menu becomes a row, like a menu bar) · `radial` (a half circle floating over the bottom bar; click it to fan out a round button with a symbol for every page, point at one to see its name; the page you are on sits inside the half circle; the level card moves to the bottom bar, and the menu buttons cannot be dragged to reorder) |
| `sidebarWidth` | 120 to 420 pixels at normal size, for `left` and `right` (0 = as built) |
| `header` | the bar with the page title, search and buttons: `top` · `bottom` |
| `statusBar` | the bar with the status text and totals: `top` · `bottom` |
| `gap` | space between the buttons in bars (0 = as built) |
| `place` | part name to an area name, or `{ "in": area, "order": number }`; `order` alone reorders inside the built-in area (lower first) |

**Parts:** `title` (page name) · `search-label` · `search` · `filter` (status drop-down) · `import` · `update` (Update now) · `more` · `tabs` (the Steam / RetroAchievements / To buy / Favourites row) · `brand` (program name) · `nav` (the page menu) · `level` (level box) · `status` (status text) · `chips` (the totals) · `app-update` (version and update card).
**Areas:** `header-left` · `header-center` · `header-right` · `header-below` · `sidebar-top` · `sidebar-bottom` · `bottom-left` · `bottom-center` · `bottom-right` · `hidden`.
`nav` and `more` can never be hidden (you would be locked out), and are reported if a theme tries. A part can be placed anywhere, including a text box in the sidebar or the menu in the header; very full bars will simply run out of room. Buttons inside pages (for example Sort or List view) are not moved. They follow the page.

### settings
A theme can add its own cards to Settings > Appearance, right after the Themes card, so people can adjust it without editing the file. While a theme is active the built-in colour pickers (accent, background, card) are hidden, since the theme owns the colours.

```json
"settings": [
  { "title": "Terminal colour", "description": "Pick the text colour.",
    "options": [
      { "id": "phosphor", "type": "choice", "label": "Colour", "default": "green",
        "choices": [
          { "value": "green", "label": "Green", "swatch": "#33ff66" },
          { "value": "amber", "label": "Amber", "swatch": "#ffb000",
            "colors": { "text": "#ffb000", "muted": "#b37b00", "border": "#b37b00" } } ] },
      { "id": "custom", "type": "color", "label": "Or your own colour", "default": "",
        "sets": ["text", "onChip"],
        "derive": { "muted": 0.35, "border": 0.35 } } ] } ]
```
- A **choice** option shows one round swatch per choice. The chosen choice's `colors` are laid over the theme's `colors` (same names as the colors section).
- A **color** option shows a Choose button. The picked colour is written to every colour named in `sets`. `derive` makes other colours from it by mixing with the theme's `bg` (0 = the picked colour, 1 = the background).
- Each option remembers its value per theme. Options with an unknown type, empty cards and invalid colours are ignored and reported in the theme's problems list.

### motion
`pages`: `fade` (built-in) · `rotate` (the pages turn like the faces of a box: the page you leave swings away while the next swings in from the side, in the direction of the menu order; takes about twice `pageMs`) · `wipe` (drawn from the top a few lines at a time) · `none`. `pageMs`: speed, 0 keeps the built-in one. `startup`: `glitch` (a colour-split title with a loading strip, then neon slabs sweep across) · `title` (a game title screen: the name, New Game / Load Game / Exit, a save file loads with your real totals, then the screen washes through the theme's blues) · `summit` (a mountain rises out of the dark and fades away, about five seconds) · `cards` (a deck rises, throws two decks of cards across the screen and they stick together to spell TRACKER, about ten seconds) · `boot` types a boot log over the whole screen when the program starts (about four seconds, then it stays for three more) (once per run; a click or key skips it). `bootLines`: your own lines for it (up to 14, 70 characters each; `{ver}` is the version) and `bootBeep` `true` plays the theme's `ping` sound when it ends. Booleans (false turns that one off): `splash` (start-up), `scroll` (smooth wheel scrolling), `intro` (bars filling), `confetti`, `effects` (level-up and prestige animations, flicker), `hover`.
Settings > Accessibility > "Turn off all animations" overrides all of these.

> Every file the built-in themes use, and the size limits for each kind of file, are listed in [Theme assets](theme-assets.md).

### cursors (mouse pointers)
Inside `assets`: `cursors` maps a pointer kind to a PNG (at most 128 x 128 pixels, 32 x 32 is the usual size; transparency works): `default` (the arrow), `hand` (over buttons and links), `text` (over text boxes), `move` (when dragging a card), `wait`, and the resize arrows `resizeH` (left and right edges), `resizeV` (top and bottom edges), `resizeDiagDown` (top-left and bottom-right corners) and `resizeDiagUp` (top-right and bottom-left corners). The program picks the pointer by how the thing under it can move: `resizeH` for anything that only moves left and right (sliders, the hue bar, horizontal scroll bars, the left and right edges of a card or window), `resizeV` for anything that only moves up and down (vertical scroll bars, list rows and menu items being reordered, top and bottom edges), `move` for anything that moves in every direction (cards, the colour square), the diagonal pair for corners. A kind you leave out keeps the system pointer. `cursorHotspots` gives the pixel that does the pointing for each kind as `[x, y]` from the top left (default `[0, 0]`; a hand usually points with its fingertip, a text bar or cross with its middle). Windows may draw pointers larger than 32 pixels only when pointer size is raised in its settings, so 32 x 32 is the safe choice.

```json
"assets": { "cursors": { "default": "assets/cursors/default.png", "hand": "assets/cursors/hand.png" },
            "cursorHotspots": { "default": [2, 2], "hand": [11, 3] } }
```
`cursorTint` (also in `assets`) recolours the pointers with one of the theme's colours: `text`, `accent` or `muted`. The light parts of your picture take that colour and the dark outline becomes a deep shade of it, so draw the pointer white with a black outline. When the colour changes (for example a choice in the theme's own settings card) the pointers follow. The Terminal theme does this with `"cursorTint": "text"`.

**Animated pointers.** A pointer can be animated two ways: give a list of pictures instead of one (`"wait": ["assets/cursors/wait1.png", "assets/cursors/wait2.png", ...]`, at most 60), or give an animated GIF (`"wait": "assets/cursors/wait.gif"`, which uses the delay stored in the GIF). The program swaps the pictures by itself, even when the mouse is held still. `cursorFrameMs` inside `assets` sets how long each picture stays, in milliseconds: one number for every animated pointer, or per kind (`"cursorFrameMs": {"wait": 80}`); the default is 120 (or the GIF's own delay), the least is 30. All pictures of one pointer share its hotspot and are recoloured by `cursorTint` like a still pointer. Any kind can be animated (a busy `wait` spinner is the usual one).

All built-in themes ship a full set (pointer pictures in their `assets/cursors` folder).

### effects
Drawn over the whole window, clicks go straight through: `scanlines` 0 to 1 (darkness of one line in every `scanlineGap`, 2 to 8) · `vignette` 0 to 1 · `flicker` 0 to 0.2 (a faint brightness wobble; stops when animations are off) · `roll` 0 to 1 (a faint band that rolls down the screen every ten seconds, like an old monitor refreshing; stops when animations are off).

### assets
`background` (+ `backgroundMode` `cover`/`tile`/`stretch`, `backgroundAlpha`) is drawn behind the sidebar and the page margins; panels that have their own colour cover it. `sidebar` fills the sidebar. `overlay` (+ `overlayMode` `tile`/`stretch`, `overlayAlpha`) lies over everything, so use it for grain, glass or a frame with a see-through middle. Card and interface pictures (PNG with transparency works best):
- `cardBackground` (+ `cardBackgroundMode` `cover`/`tile`/`stretch`, `cardBackgroundAlpha`): drawn inside every panel, under its content. A small tiling texture gives frosted glass.
- `cardFallback`: shown on a game card that has no picture yet, instead of the colour and first letter.
- `cardFrame` + `cardFrameSlice`: a picture drawn over every game card, stretched in nine parts so the corners stay sharp. The slice is the width in pixels of the picture's edges that must not stretch: one number, or `[top, right, bottom, left]`. Keep the middle transparent.
- `logo`: replaces the program name at the top of the sidebar (about 190 x 46 px at normal size; scaled to fit).
- `navIcons`: a small picture before each menu item name: `profile`, `extras` (Highlights), `goals`, `levels`, `stats`, `library`, `other`, `cards` (Trading cards), `social`, `settings`. Square pictures of about 64 px, light coloured, work best.

- `titleIcons`: replaces the drawn emblem of a level title (shown in Levels, Profile and the sidebar level box). Keys are the title numbers `0` (first title, Newcomer) to `9` (last, Immortal); any you leave out keep the built-in emblem. Square pictures (about 96 px) work best; titles not yet reached are shown faded.

`sounds`: `ping`, `finish`, `level`, `prestige` (WAV or AU files, replacing the built-in sounds; volume setting still applies).

## Classic window looks (Windows 95, Windows XP)

Extra keys used by the built-in Windows 95 and Windows XP themes; all optional.

colors: `bevel` (four colours of a 3D frame: outer light, inner light, inner shadow, outer dark), `field` / `onField` (text boxes, drop-downs, lists), `selection` / `onSelection` (chosen row, menu item, menu button), `tick` (check mark), `onTitle` (title bar text), `tooltip` / `onTooltip`, `hover` (glow ring of a gradient button), `buttonBorder`, `taskbar`, `brandFill` / `onBrand` (Start button), `windowBorder`.

shape: `buttons` also takes `win95` (grey 3D) and `gradient` (glossy, rounded); `frame` / `cards.frame` take `win95` (raised) and `sunken`; `nav: "select"` (solid `selection` bar); `fields: "sunken"` (3D text boxes, check boxes and progress bars); `scrollbars: "classic"` (arrow buttons, dotted track, raised thumb); `titlebar: "gradient"` with `titleGradient` (2 to 8 colours) and `titleDirection` (`horizontal` or `vertical`); `header: "titlebar"` (draws a window title bar with minimise, maximise and close); `sideGradient`, `sideFrame` (`none`, `sunken`, `raised`); `statusStyle: "taskbar"` with `taskbarGradient`; `brandStyle: "button"` (the program name becomes a Start button that opens the page menu); `window` (`raised` or `line`, plus `windowBorderWidth`); `closeLabel` (text of the close button of pop-up windows); `frameless` (`true` hides the operating system title bar and frame; the theme draws its own title bar with minimise, maximise and close, you can drag it and double-click it to maximise, and the window is resized from its outer edge. Changing it re-creates the window, which flickers once).

assets: `startIcon`, a small picture on the Start button and title bar.

## Trying it
1. Settings > Appearance > Themes > **Save a template**, trim it down to what you want to change.
2. Put it in the themes folder, choose it and press **Apply** (the window rebuilds in a second; there is no need to restart). Edit, Apply again.
3. Check the notes shown under the theme list for anything that was ignored.
4. **Export** to share it.

**Aurora Glass** (`aurora`) is the worked example for pictures and transparency: a night-sky background, frosted see-through panels, glowing nine-slice card frames, a fallback card picture, a logo and menu icons.

The built-in **DOS Window** theme (`desktop/res/themes/dos`) uses almost every look key and is the best worked example; **DOS Menu Bar** (`dos-menu`) is the same look with a layout: the menu runs along the top like EDIT.COM, import moves next to the title, search and filter move to the middle, and the level box sits in the status bar.

## For program changes
Look.skin is the active theme (null for the built-in look). Anything drawn by hand should use `Look.RR` instead of `RoundRectangle2D.Float`, `Look.chrome` / `Look.buttonBody` for panels and buttons, `Look.tc` for text that should follow `case`, `Look.sem` for good/bad colours and `Look.motionOn("name")` before starting an animation, so a theme can change it.
