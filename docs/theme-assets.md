# Theme assets

Every picture and sound the built-in themes use, and how big each kind of file can be. Use it when you make a theme of your own or touch up a built-in one. The keys that point at these files are in the [theme reference](theme-reference.md).

A theme is a folder with a `theme.json` and an `assets/` folder. File names are chosen by the theme (`theme.json` points at them); the names below are the ones the built-in themes use.

## Size limits

*Hard* means the program refuses or ignores anything outside the limit. *Best* is what looks right and is not enforced. Every picture has one hard limit: 16,000,000 pixels in total (width times height). Pictures are PNG (animated pointers may be GIF), and transparency works.

| Kind | Where | Hard limit | Best |
|---|---|---|---|
| Pointers | `assets/cursors/*.png` | 1x1 to 128x128 | 32x32 |
| Pointer frames | `wait0.png`, `wait1.png`, ... or one GIF | 1 picture (still) or 2 to 60 pictures; each stays 30 to 2000 ms (default 120) | 4 to 8 frames |
| Menu icons | `assets/nav/*.png` (profile, extras, levels, stats, library, other, social, settings) | none | 64x64, square, light colour |
| Level emblems | `assets/titles/0.png` to `9.png` | none; 10 slots (0 Newcomer to 9 Immortal) | 96x96, square |
| Logo | `assets/logo.png` | none (scaled to fit about 190x46) | 380x92 to 760x184 |
| Page background | `assets/<theme>.png` | none | 1920x1080 to 2560x1440 (at least 1600x900) |
| Sidebar picture | `assets/sidebar.png` | none | as wide as the sidebar (120 to 420) by 900 to 1440 tall |
| Panel picture | `assets/window.png` (stretched), `assets/frost.png` (tiled) | none | window 256x256 to 1024x1024; frost tile 64x64 to 256x256 |
| Card frame | `assets/card-frame.png` | none, but larger than twice its `cardFrameSlice` (8 to 16 in the built-in themes, so at least 33x33) | 48x48 to 96x96, middle transparent |
| Card fallback | `assets/no-picture.png` | none | 460x215, up to 920x430 |
| Start button | `assets/start.png` | none | 16x16 to 32x32 |
| Sounds | `assets/sounds/ping.wav`, `finish.wav`, `level.wav`, `prestige.wav` | WAV or AU, no size limit | keep them under about 3 seconds |

## Pointer hotspots and frames

The **hotspot** is the one pixel of a pointer picture that does the pointing. Set it in `assets` as `cursorHotspots`, an `[x, y]` pair in pixels from the picture's top-left corner (`[0, 0]` is the top-left pixel; a pointer with none uses `[0, 0]`):

```json
"cursorHotspots": { "default": [2, 2], "hand": [11, 3] }
```

All frames of one animated pointer share its hotspot and must be the same size. If you move or resize a pointer in your picture editor, update its hotspot. Give an animated pointer a list of 2 to 60 pictures or one GIF, and set the time per picture with `cursorFrameMs` (30 to 2000 ms). The built-in `wait` pointer has 1 picture in Aurora, DOS, DOS Menu, Terminal and the three Windows themes, 4 in Card Table, Blue Menu and Sixteen-Bit, and 8 in Summit.

## Start-up animations

The start-up animations (boot log, Summit, Card Table, the Final Fantasy title screen and Cyberpunk's glitch) are drawn by program code, not from files, so they have no assets. Choose one with `motion.startup` in `theme.json`: `boot`, `summit`, `cards`, `title` or `glitch`. The boot log's text is `motion.bootLines`.

## Files in each built-in theme

Pixel sizes for pictures, bytes for sounds.

### Aurora Glass (`aurora`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/aurora.png` | 1600x900 |
| `assets/card-frame.png` | 48x48 |
| `assets/cursors/default.png` | 26x26 |
| `assets/cursors/hand.png` | 26x26 |
| `assets/cursors/move.png` | 26x26 |
| `assets/cursors/resizeDiagDown.png` | 26x26 |
| `assets/cursors/resizeDiagUp.png` | 26x26 |
| `assets/cursors/resizeH.png` | 26x26 |
| `assets/cursors/resizeV.png` | 26x26 |
| `assets/cursors/text.png` | 26x26 |
| `assets/cursors/wait.png` | 26x26 |
| `assets/frost.png` | 96x96 |
| `assets/logo.png` | 440x130 |
| `assets/nav/extras.png` | 64x64 |
| `assets/nav/levels.png` | 64x64 |
| `assets/nav/library.png` | 64x64 |
| `assets/nav/other.png` | 64x64 |
| `assets/nav/profile.png` | 64x64 |
| `assets/nav/settings.png` | 64x64 |
| `assets/nav/social.png` | 64x64 |
| `assets/nav/stats.png` | 64x64 |
| `assets/no-picture.png` | 460x215 |

</details>

### Card Table (`balatro`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/balatro.png` | 1920x1080 |
| `assets/card-frame.png` | 48x48 |
| `assets/cursors/default.png` | 24x24 |
| `assets/cursors/hand.png` | 28x24 |
| `assets/cursors/move.png` | 24x24 |
| `assets/cursors/resizeDiagDown.png` | 24x24 |
| `assets/cursors/resizeDiagUp.png` | 24x24 |
| `assets/cursors/resizeH.png` | 24x24 |
| `assets/cursors/resizeV.png` | 24x24 |
| `assets/cursors/text.png` | 24x24 |
| `assets/cursors/wait0.png` | 24x24 |
| `assets/cursors/wait1.png` | 24x24 |
| `assets/cursors/wait2.png` | 24x24 |
| `assets/cursors/wait3.png` | 24x24 |
| `assets/logo.png` | 439x130 |
| `assets/nav/extras.png` | 64x64 |
| `assets/nav/levels.png` | 64x64 |
| `assets/nav/library.png` | 64x64 |
| `assets/nav/other.png` | 64x64 |
| `assets/nav/profile.png` | 64x64 |
| `assets/nav/settings.png` | 64x64 |
| `assets/nav/social.png` | 64x64 |
| `assets/nav/stats.png` | 64x64 |
| `assets/no-picture.png` | 460x215 |
| `assets/sounds/finish.wav` | 37970 bytes |
| `assets/sounds/level.wav` | 55608 bytes |
| `assets/sounds/ping.wav` | 16802 bytes |
| `assets/sounds/prestige.wav` | 67516 bytes |
| `assets/titles/0.png` | 96x96 |
| `assets/titles/1.png` | 96x96 |
| `assets/titles/2.png` | 96x96 |
| `assets/titles/3.png` | 96x96 |
| `assets/titles/4.png` | 96x96 |
| `assets/titles/5.png` | 96x96 |
| `assets/titles/6.png` | 96x96 |
| `assets/titles/7.png` | 96x96 |
| `assets/titles/8.png` | 96x96 |
| `assets/titles/9.png` | 96x96 |

</details>

### Blue Menu (`blue-menu`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/blue-menu.png` | 1920x1080 |
| `assets/card-frame.png` | 48x48 |
| `assets/cursors/default.png` | 32x32 |
| `assets/cursors/hand.png` | 32x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait0.png` | 30x30 |
| `assets/cursors/wait1.png` | 30x30 |
| `assets/cursors/wait2.png` | 30x30 |
| `assets/cursors/wait3.png` | 30x30 |
| `assets/logo.png` | 440x128 |
| `assets/nav/extras.png` | 64x64 |
| `assets/nav/levels.png` | 64x64 |
| `assets/nav/library.png` | 64x64 |
| `assets/nav/other.png` | 64x64 |
| `assets/nav/profile.png` | 64x64 |
| `assets/nav/settings.png` | 64x64 |
| `assets/nav/social.png` | 64x64 |
| `assets/nav/stats.png` | 64x64 |
| `assets/no-picture.png` | 460x215 |
| `assets/sounds/finish.wav` | 37970 bytes |
| `assets/sounds/level.wav` | 55608 bytes |
| `assets/sounds/ping.wav` | 16802 bytes |
| `assets/sounds/prestige.wav` | 67516 bytes |
| `assets/titles/0.png` | 96x96 |
| `assets/titles/1.png` | 96x96 |
| `assets/titles/2.png` | 96x96 |
| `assets/titles/3.png` | 96x96 |
| `assets/titles/4.png` | 96x96 |
| `assets/titles/5.png` | 96x96 |
| `assets/titles/6.png` | 96x96 |
| `assets/titles/7.png` | 96x96 |
| `assets/titles/8.png` | 96x96 |
| `assets/titles/9.png` | 96x96 |
| `assets/window.png` | 256x256 |

</details>

### Hero's Menu (`hero`)

Pointers only, all 32x32: `default`, `hand`, `text`, `move`, `resizeH`, `resizeV`, `resizeDiagDown`, `resizeDiagUp` and an 8-picture `wait` animation (`wait0.png` to `wait7.png`, 90 ms each, a turning four-pointed star). They are drawn in white with a black edge and recoloured with the theme's gold (`cursorTint: accent`). Made for this program.

### Cyberpunk (`cyberpunk`)

Pointers only, all 32x32: `default`, `hand`, `text`, `move`, `resizeH`, `resizeV`, `resizeDiagDown`, `resizeDiagUp` and an 8-picture `wait` animation (`wait0.png` to `wait7.png`, 90 ms each). They are drawn in white with a black edge and recoloured with the theme's neon (`cursorTint: accent`), so they follow the Neon colour setting. Made for this program.

### Catppuccin Mocha and Latte (`catppuccin-mocha`, `catppuccin-latte`)

Pointers only, all 32x32: `default`, `hand`, `text`, `move`, `resizeH`, `resizeV`, `resizeDiagDown`, `resizeDiagUp` and a 12-picture `wait` animation (`wait0.png` to `wait11.png`, 60 ms each). From the official Catppuccin cursors (GPL v2); the licence, authors and attribution files sit beside them.

### DOS Window (`dos`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/cursors/default.png` | 32x32 |
| `assets/cursors/hand.png` | 32x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait.png` | 32x32 |
| `assets/finish.wav` | 20768 bytes |
| `assets/level.wav` | 28268 bytes |
| `assets/ping.wav` | 7098 bytes |
| `assets/sidebar.png` | 220x900 |

</details>

### DOS Menu Bar (`dos-menu`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/cursors/default.png` | 32x32 |
| `assets/cursors/hand.png` | 32x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait.png` | 32x32 |
| `assets/finish.wav` | 20768 bytes |
| `assets/level.wav` | 28268 bytes |
| `assets/ping.wav` | 7098 bytes |

</details>

### Sixteen-Bit Blue (`sixteen-bit`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/card-frame.png` | 48x48 |
| `assets/cursors/default.png` | 36x32 |
| `assets/cursors/hand.png` | 36x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait0.png` | 32x32 |
| `assets/cursors/wait1.png` | 32x32 |
| `assets/cursors/wait2.png` | 32x32 |
| `assets/cursors/wait3.png` | 32x32 |
| `assets/logo.png` | 441x129 |
| `assets/nav/extras.png` | 64x64 |
| `assets/nav/levels.png` | 64x64 |
| `assets/nav/library.png` | 64x64 |
| `assets/nav/other.png` | 64x64 |
| `assets/nav/profile.png` | 64x64 |
| `assets/nav/settings.png` | 64x64 |
| `assets/nav/social.png` | 64x64 |
| `assets/nav/stats.png` | 64x64 |
| `assets/no-picture.png` | 460x215 |
| `assets/sixteen-bit.png` | 1920x1080 |
| `assets/sounds/finish.wav` | 37970 bytes |
| `assets/sounds/level.wav` | 55608 bytes |
| `assets/sounds/ping.wav` | 16802 bytes |
| `assets/sounds/prestige.wav` | 67516 bytes |
| `assets/titles/0.png` | 96x96 |
| `assets/titles/1.png` | 96x96 |
| `assets/titles/2.png` | 96x96 |
| `assets/titles/3.png` | 96x96 |
| `assets/titles/4.png` | 96x96 |
| `assets/titles/5.png` | 96x96 |
| `assets/titles/6.png` | 96x96 |
| `assets/titles/7.png` | 96x96 |
| `assets/titles/8.png` | 96x96 |
| `assets/titles/9.png` | 96x96 |
| `assets/window.png` | 256x256 |

</details>

### Summit (`summit`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/card-frame.png` | 48x48 |
| `assets/cursors/default.png` | 24x24 |
| `assets/cursors/hand.png` | 28x24 |
| `assets/cursors/move.png` | 24x24 |
| `assets/cursors/resizeDiagDown.png` | 24x24 |
| `assets/cursors/resizeDiagUp.png` | 24x24 |
| `assets/cursors/resizeH.png` | 24x24 |
| `assets/cursors/resizeV.png` | 24x24 |
| `assets/cursors/text.png` | 24x24 |
| `assets/cursors/wait0.png` | 24x24 |
| `assets/cursors/wait1.png` | 24x24 |
| `assets/cursors/wait2.png` | 24x24 |
| `assets/cursors/wait3.png` | 24x24 |
| `assets/cursors/wait4.png` | 24x24 |
| `assets/cursors/wait5.png` | 24x24 |
| `assets/cursors/wait6.png` | 24x24 |
| `assets/cursors/wait7.png` | 24x24 |
| `assets/logo.png` | 441x129 |
| `assets/nav/extras.png` | 64x64 |
| `assets/nav/levels.png` | 64x64 |
| `assets/nav/library.png` | 64x64 |
| `assets/nav/other.png` | 64x64 |
| `assets/nav/profile.png` | 64x64 |
| `assets/nav/settings.png` | 64x64 |
| `assets/nav/social.png` | 64x64 |
| `assets/nav/stats.png` | 64x64 |
| `assets/no-picture.png` | 460x215 |
| `assets/sounds/finish.wav` | 37970 bytes |
| `assets/sounds/level.wav` | 55608 bytes |
| `assets/sounds/ping.wav` | 16802 bytes |
| `assets/sounds/prestige.wav` | 67516 bytes |
| `assets/summit.png` | 1920x1080 |
| `assets/titles/0.png` | 96x96 |
| `assets/titles/1.png` | 96x96 |
| `assets/titles/2.png` | 96x96 |
| `assets/titles/3.png` | 96x96 |
| `assets/titles/4.png` | 96x96 |
| `assets/titles/5.png` | 96x96 |
| `assets/titles/6.png` | 96x96 |
| `assets/titles/7.png` | 96x96 |
| `assets/titles/8.png` | 96x96 |
| `assets/titles/9.png` | 96x96 |

</details>

### Terminal (`terminal`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/cursors/default.png` | 32x32 |
| `assets/cursors/hand.png` | 32x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait.png` | 32x32 |

</details>

### Windows 7 Glass (`win7`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/cursors/default.png` | 32x32 |
| `assets/cursors/hand.png` | 32x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait.png` | 32x32 |
| `assets/nav/extras.png` | 32x32 |
| `assets/nav/levels.png` | 32x32 |
| `assets/nav/library.png` | 32x32 |
| `assets/nav/other.png` | 32x32 |
| `assets/nav/profile.png` | 32x32 |
| `assets/nav/settings.png` | 32x32 |
| `assets/nav/social.png` | 32x32 |
| `assets/nav/stats.png` | 32x32 |
| `assets/start.png` | 32x32 |

</details>

### Windows 95 (`win95`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/cursors/default.png` | 32x32 |
| `assets/cursors/hand.png` | 32x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait.png` | 32x32 |
| `assets/nav/extras.png` | 32x32 |
| `assets/nav/levels.png` | 32x32 |
| `assets/nav/library.png` | 32x32 |
| `assets/nav/other.png` | 32x32 |
| `assets/nav/profile.png` | 32x32 |
| `assets/nav/settings.png` | 32x32 |
| `assets/nav/social.png` | 32x32 |
| `assets/nav/stats.png` | 32x32 |
| `assets/start.png` | 32x32 |

</details>

### Windows XP (`winxp`)

<details><summary>{len(files)} files</summary>

| File | Size |
|---|---|
| `assets/cursors/default.png` | 32x32 |
| `assets/cursors/hand.png` | 32x32 |
| `assets/cursors/move.png` | 32x32 |
| `assets/cursors/resizeDiagDown.png` | 32x32 |
| `assets/cursors/resizeDiagUp.png` | 32x32 |
| `assets/cursors/resizeH.png` | 32x32 |
| `assets/cursors/resizeV.png` | 32x32 |
| `assets/cursors/text.png` | 32x32 |
| `assets/cursors/wait.png` | 32x32 |
| `assets/nav/extras.png` | 32x32 |
| `assets/nav/levels.png` | 32x32 |
| `assets/nav/library.png` | 32x32 |
| `assets/nav/other.png` | 32x32 |
| `assets/nav/profile.png` | 32x32 |
| `assets/nav/settings.png` | 32x32 |
| `assets/nav/social.png` | 32x32 |
| `assets/nav/stats.png` | 32x32 |
| `assets/start.png` | 32x32 |

</details>
