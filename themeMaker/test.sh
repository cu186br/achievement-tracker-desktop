#!/bin/sh
# Checks the Theme Maker's theme model against the program's own theme reader.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -d "$OUT" app/src/main/java/app/achievementtracker/core/*.java desktop/src/app/achievementtracker/desktop/*.java themeMaker/src/app/achievementtracker/desktop/*.java themeMaker/test/ThemeMakerTest.java 2>&1 | grep -v "^Note" || true
cp -r desktop/res/themes "$OUT/"
java -Djava.awt.headless=true -cp "$OUT" app.achievementtracker.desktop.ThemeMakerTest
