#!/bin/sh
# Builds desktop/achievement-tracker.jar from the shared core and the desktop sources. Built for Java 17 and newer. No libraries.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac --release 17 -d "$OUT" app/src/main/java/app/achievementtracker/core/*.java desktop/src/app/achievementtracker/desktop/*.java
printf 'Main-Class: app.achievementtracker.desktop.DesktopApp\n' > "$OUT/manifest.txt"
[ -f desktop/res/devusers.txt ] || : > desktop/res/devusers.txt          # the list of developer accounts is not published; an empty one is fine
cp desktop/res/icon*.png desktop/res/prestige*.png desktop/res/version.txt desktop/res/feed.txt desktop/res/devusers.txt "$OUT/"
cp CHANGELOG.md "$OUT/" 2>/dev/null || true
cp -r desktop/res/themes "$OUT/" 2>/dev/null || true
jar cfm desktop/achievement-tracker.jar "$OUT/manifest.txt" -C "$OUT" .
echo "Built desktop/achievement-tracker.jar"
