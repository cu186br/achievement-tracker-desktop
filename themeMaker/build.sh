#!/bin/sh
# Builds themeMaker/theme-maker.jar: the Theme Maker plus the program's own theme code, so the preview is the real thing. Needs a JDK (17 or newer). No libraries.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac --release 17 -d "$OUT" app/src/main/java/app/achievementtracker/core/*.java desktop/src/app/achievementtracker/desktop/*.java themeMaker/src/app/achievementtracker/desktop/*.java
printf 'Main-Class: app.achievementtracker.desktop.ThemeMaker\n' > "$OUT/manifest.txt"
cp desktop/res/icon*.png desktop/res/prestige*.png desktop/res/version.txt desktop/res/feed.txt desktop/res/devusers.txt "$OUT/"
cp CHANGELOG.md "$OUT/" 2>/dev/null || true
cp -r desktop/res/themes "$OUT/" 2>/dev/null || true
jar cfm themeMaker/theme-maker.jar "$OUT/manifest.txt" -C "$OUT" .
echo "Built themeMaker/theme-maker.jar"
