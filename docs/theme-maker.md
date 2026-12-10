# Theme Maker

The Theme Maker is a separate program for making Achievement Tracker themes with pickers instead of editing a file. It shows your theme in the **real Achievement Tracker window** (with pretend games), and it follows every change you make.

It writes the same theme files the program reads (see the [themes guide](themes-guide.md) and the [theme reference](theme-reference.md)), so a theme made here loads in Achievement Tracker as it is, and any theme the program can load opens here.

## Running it

Build once (needs a JDK 17 or newer, no other libraries):

```
sh themeMaker/build.sh
java -jar themeMaker/theme-maker.jar
```

`java -jar themeMaker/theme-maker.jar my-theme.attheme` opens a theme straight away. `sh themeMaker/test.sh` runs its checks.

## The window

- **Left:** the sections: About the theme, Colours, Shape and buttons, Font, Layout, Cards and effects, Motion and start-up, Level ring, Pictures, Pointers, Sounds, Save and share.
- **Middle:** the options of the chosen section, in the same style as the program's Settings (switches, pill buttons, counters you can type in, and colour swatches).
- **Right:** a quick picture of the theme (colours, shapes, where the menu sits), the live preview controls, and **Notes** that list anything the program would ignore (a missing picture, an unknown value).

Anything you do not change keeps the built-in look and is left out of the file, so a small theme stays small. A colour left on the default shows a dimmed, crossed-out swatch; **Default** puts it back.

## The live preview

Press **Open live preview**. A second window opens: the real Achievement Tracker with a few pretend games, wearing your theme. It never touches your own data. It reloads a moment after every change.

- **Show page** jumps it to Profile, Library, Levels, Stats or Settings.
- **Play start-up** plays the theme's start-up animation full screen.
- **Colour-blind view** shows the window through the red-green or blue-yellow filter.
- The pretend games load their pictures from Steam when you are online; offline they show the plain card.

## What you can make

| Section | What it covers |
|---|---|
| Colours | Every theme colour, the game status dots, and (under Shape) title bar, side menu and taskbar gradients. |
| Shape and buttons | Corner roundness, frames, border width, drop shadow, button style and text format, chosen-menu style, progress bars, text boxes, scroll bars, title bars, window frame. |
| Font | Font names, size, letter case and spacing, crisp pixel text, text cursor, and a font file kept inside the theme. |
| Layout | Side menu left, right, top or bottom; top and status bar position; width and gaps; where every part of the window sits. |
| Cards and effects | Panel and game-card transparency, scanlines, dark corners, flicker, a rolling band. |
| Motion and start-up | Page change style and speed, switching single effects on or off, the start-up animation, boot log lines and beep. |
| Level ring | The ring style, thickness, size, glow and colours. |
| Pictures | Window, side menu, overlay and card pictures, the game card frame, logo, Start button icon, menu icons, level emblems. |
| Pointers | A picture for each kind of mouse pointer (128 pixels at most), and recolouring. |
| Sounds | Your own ping, finish, level-up and prestige sounds (WAV), with a Play button. |

## Opening, saving and sharing

| Button | What it does |
|---|---|
| New | Starts an empty theme. |
| Open... | Opens a `.attheme` package, a `theme.json` or `.json` file, or a theme folder. |
| Start from a built-in theme... | Copies one of the program's own themes, with its pictures and sounds, so you can change it. |
| Save | Saves a folder with `theme.json` and an `assets` folder (handy while you work), a `.attheme` package, or a single `.json`, depending on the name you give it. |
| Export package... | Makes a `.attheme` to give to someone. Only the pictures, fonts and sounds the theme really uses are included. |
| Copy / Paste share code | The one-line `ATTHEME1:...` text. Only for themes without pictures, fonts or sounds. |

To use a theme in the program: **Settings > Appearance > Themes > Import file** (or **Import code**).

Themes are data and never run anything, and the Theme Maker never runs code from a theme either. Each picture or sound is limited to 4 MB, like in the program.

## How it works

The Theme Maker is built from the program's own theme code (`Skin`, `Skins`, `ThemeGallery`, the start-up animations and the rest), so what you see is what the program draws. It edits a theme as plain data (`ThemeModel`) and hands it to the program's own reader after every change. The live window is a second copy of the program (`ThemePreview`) started on a scratch folder; the Theme Maker writes the theme there and the preview picks it up, so the Theme Maker's own look never changes while you work.
