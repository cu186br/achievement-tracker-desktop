# Linux (Arch and others)

The program is a Java app, so it runs on Linux as it is. Two ways to install it:

## 1. Arch package (PKGBUILD)

`linux/PKGBUILD` installs the jar, a `achievement-tracker` command, a menu entry and the icon. It needs Java 21 or newer (`jre-openjdk`).

```sh
git clone https://github.com/cu186br/achievement-tracker-desktop
cd achievement-tracker-desktop/linux
makepkg -si
```

Update later by pulling the repository and running `makepkg -si` again. The program cannot replace itself when it is installed system-wide, so its own **Update now** is switched off there; the package manager does the updating.

## 2. A folder that carries its own Java

`sh linux/build-bundle.sh` (needs a JDK 21+ with `jpackage`) makes `linux/achievement-tracker-linux-x64.tar.gz`. Unpack it anywhere and run `bin/achievement-tracker`. Nothing else has to be installed. This copy is in a folder you can write to, so the in-program update works.

## What works on Linux

- **Data** is kept in `~/.achievement-tracker`, the same as on Windows (`data.json`, `backups`, `themes`, `images`). Copy the folder over to move from Windows.
- **Steam**: Play in Steam, store and community pages go through `xdg-open steam://...`. **Now playing** is read from Steam's `~/.steam/registry.vdf` (also the Flatpak and `~/.local/share/Steam` locations), with the Web API as a backup.
- **Notifications** use `notify-send` (package `libnotify`) when **Settings > Sound and notifications > Use the desktop's notifications** is ticked, and the tray pop-up otherwise. The Developer tools test says which one worked.
- **Tiling window managers** (Hyprland, i3, sway): the launcher sets `_JAVA_AWT_WM_NONREPARENTING=1`, which stops Java windows from coming up blank.
- **Emulators and non-Steam games**: pick the program with the file picker; no `.exe` is needed. Time is counted while a program with that name is running.
- **Not on Linux**: the Discord Rich Presence pipe and the Windows tray-icon behaviour depend on your desktop; a desktop with no tray (for example plain GNOME) simply shows no tray icon.

## Setup file for developers

`linux/make-pkgbuild.sh VERSION COMMIT` rewrites `linux/PKGBUILD` for a release (it fills in the commit and the checksums).
