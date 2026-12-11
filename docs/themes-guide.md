# Themes: a guide

A theme changes how the whole program looks and feels: colours, shapes, borders, fonts, animations, sounds, pictures, and even where the buttons sit. The program comes with **full themes** and you can make or import your own.

## Using a theme

1. **Settings > Appearance > Themes.**
2. Pick one from the **Theme** list. The line below tells you who made it and what it is.
3. Press **Apply**. The window rebuilds in a second; no restart is needed.

Choose **Built-in look** to go back to the normal themes (Dark, Light, ...). Your accent colour and other Appearance settings still apply when no theme overrides them.

## The built-in themes

| Theme | What it is |
|---|---|
| **DOS Window** ![](images/theme-dos.jpg) | Blue and white text mode: double-line frames, `< Buttons >`, block progress bars, hard drop shadows, a pixel-style font, scanlines and a flicker. Uses almost every look key. |
| **DOS Menu Bar** ![](images/theme-dos-menu.jpg) | The same look, with a menu bar along the top (like EDIT.COM). Shows what the layout keys can do. |
| **Aurora Glass** ![](images/theme-aurora.jpg) | A night-sky picture behind frosted see-through panels, glowing card frames, a logo and menu icons. Shows pictures and transparency. |
| **Summit** | A pixel-art mountain at dusk behind sharp, see-through panels, a strawberry-pink accent, pixel menu icons, mountain level emblems and 8-bit sounds. Original artwork. |
| **Card Table** | A swirling red and blue table behind chunky dark-edged panels like playing cards, with suit-shaped menu icons, poker-chip level emblems and a spinner that deals the four suits. |
| **Blue Menu** | A classic console-RPG menu: blue gradient windows with pale borders over a night skyline, glowing orb menu icons, a white pointing glove and the menu on the right. |
| **Sixteen-Bit Blue** | A 16-bit RPG menu: stepped blue windows with white double borders, a pixel pointing glove, crystal icons and a snowy mountain night. |
| **Windows 95** ![](images/theme-win95.jpg) | Grey 3D buttons, sunken boxes, navy title bar, classic scroll bars, taskbar with a Start button that opens the page menu, pixel icons. |
| **Windows XP** ![](images/theme-winxp.jpg) | Blue Luna title bar with rounded top, glossy buttons with an orange glow, blue taskbar with a green Start button, blue side panel. |
| **Windows 7 Glass** ![](images/theme-win7.jpg) | Glassy light-blue title bar, soft glossy buttons, pale side panel, dark glass taskbar with a round Start button. |
| **Terminal** ![](images/theme-terminal.jpg) | Green on black, monospace font, a shell prompt for a name, `[ bracketed ]` buttons, block progress bars, a block cursor, faint scanlines. |
| **Hero's Menu** | An adventure-game pause screen: deep blue panels with gold double frames, cream serif text, a gold selection bar, and pages that turn like the faces of a box as you move through the menu. |
| **Cyberpunk** | A neon night city: near-black sharp-cornered panels, hot yellow edges, upper-case techno type, scanlines, a hacking-style boot log, and a choice of neon (yellow, cyan, magenta, green). |
| **Radial Menu** | The normal dark look with a half-circle menu in the bottom bar. Click the half circle and a round button with a symbol for every page fans out around it; point at one to see its name, and the page you are on sits inside the half circle. The menu folds away again when the mouse leaves. |
| **Catppuccin Mocha** | The dark Catppuccin palette: soft lavender on deep blue-grey, pill navigation, compact spacing and Catppuccin's own pointers (by a community contributor). |
| **Catppuccin Latte** | The light Catppuccin palette with the same layout and pointers: pale grey-blue panels with a blue-lavender accent. |

All artwork is original, except the Catppuccin themes' pointers, which are the official Catppuccin cursors (GPL v2, see the licence and attribution files in those theme folders). The Windows and DOS themes only imitate a style; they contain no Microsoft logos, wallpapers or sounds. Fonts such as Tahoma, Segoe UI and the DOS fonts are used only if they are installed on your computer; otherwise a similar font is used.

## Importing and sharing

| Form | How |
|---|---|
| One file | `my-theme.json` in the themes folder. No pictures, fonts or sounds. |
| A package | `my-theme.attheme`, a zip with `theme.json` at the top and an `assets/` folder. |
| A folder | `my-theme/theme.json` plus `assets/`. Handy while you work on it. |
| A share code | `ATTHEME1:...`, the whole theme as one line of text. Only for themes without pictures, fonts or sounds. |

In Settings > Appearance > Themes:

- **Open themes folder** shows where themes live. Drop files in and they appear in the list.
- **Import file** and **Import code** add a theme.
- **Export** makes a `.attheme` package to give to someone.
- **Copy share code** copies the one-line code.
- **Save a template** writes a file listing every key with its default.

Themes are data, never code. A theme cannot run anything, read your files or reach the network, so importing one from a friend is safe. Files are read in memory, a path inside a theme cannot leave it, and each file is capped at 4 MB.

## Making your own

The easy way is the [Theme Maker](theme-maker.md), a web page with pickers and a live preview, nothing to install. The rest of this section is about writing the file by hand.

1. **Save a template** (Settings > Appearance > Themes). It writes a file listing every key with its default.
2. Trim it down to what you want to change. Everything is optional: whatever you leave out keeps the built-in look, so a theme can be three lines long:

   ```json
   { "name": "Mint", "colors": { "bg": "#0e1a17", "accent": "#7ee8c0" } }
   ```
3. Put it in the themes folder, choose it, press **Apply**. Edit, Apply again.
4. Read the notes shown under the theme list. They name anything that was ignored (a misspelled key, an out-of-range number, a missing picture).
5. **Export** to share it.

### What a theme can change

| Area | Examples |
|---|---|
| **Colours** | Page, sidebar, cards, text, accent, status dots, 3D frame colours, selection, title bar text, taskbar |
| **Shape** | Corner roundness, frames (line, double, 3D bevel), border width, drop shadows, button styles (flat, bevel, shadow, outline, text, Windows 95, glossy gradient), menu selection styles, progress bar styles, scroll bars, sunken fields, title bar gradients, window frame, hiding the system title bar |
| **Font** | Family, a font file in the theme, size, upper/lower case, letter spacing, crisp pixel text, caret style |
| **Cards** | Transparency, a picture or texture inside panels, a fallback picture, a stretchable frame picture over game cards |
| **Layout** | Sidebar left, right, top or bottom; header and status bar top or bottom; every part (title, search, filter, buttons, tabs, brand, menu, level box, status text, totals) can go in any area |
| **Motion** | Page transitions (fade, wipe, a turning box, none), turning off the start-up, a full-screen start-up animation (a typed boot log with your own lines and an optional beep, a rising mountain, a card deal, a game title screen or a glitch title), scrolling, intro, confetti and level-up effects |
| **Effects** | Scanlines, vignette, flicker, a rolling refresh band, a blinking cursor after the program name |
| **Assets** | Background and sidebar pictures, overlay, logo, menu icons, level title icons, a Start button icon, sounds |

Every key, with its values, is in the [theme reference](theme-reference.md). Every picture and sound the built-in themes use, with the size each kind of file can be, is listed in [Theme assets](theme-assets.md). The best worked examples are the built-in themes: `desktop/res/themes` in the source holds their files.

### Tips

- Work in a **folder** while you edit, and export a package when you are done.
- Use `accentLocked: true` if your theme's accent must win over the accent picked in Settings.
- Pictures with transparency (PNG) work best for card frames, icons and logos.
- The Accessibility settings still win: colour-blind mode overrides your good/bad colours, the reading font overrides your font, and "Turn off all animations" overrides your motion settings.
