#!/bin/sh
# Checks that the data file saves and loads (including 100,000 games).
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -d "$OUT" app/src/main/java/app/achievementtracker/core/*.java desktop/src/app/achievementtracker/desktop/FileStore.java desktop/test/FileStoreTest.java
java -cp "$OUT" FileStoreTest
javac -d "$OUT" -cp "$OUT" desktop/src/app/achievementtracker/desktop/DevAccess.java desktop/src/app/achievementtracker/desktop/DesktopHttp.java desktop/test/DevAccessTest.java 2>&1 | tail -5
java -cp "$OUT" app.achievementtracker.desktop.DevAccessTest
javac -d "$OUT" -cp "$OUT" server/app/achievementtracker/server/*.java desktop/src/app/achievementtracker/desktop/Hub.java desktop/test/HubTest.java
java -cp "$OUT" app.achievementtracker.desktop.HubTest
javac -d "$OUT" -cp "$OUT" -sourcepath desktop/src desktop/src/app/achievementtracker/desktop/Skin.java desktop/src/app/achievementtracker/desktop/Skins.java desktop/src/app/achievementtracker/desktop/Arrange.java desktop/test/SkinTest.java 2>&1 | grep -v "^Note" | tail -5
cp -r desktop/res/themes "$OUT/"
java -cp "$OUT" app.achievementtracker.desktop.SkinTest
javac -d "$OUT" -cp "$OUT" desktop/src/app/achievementtracker/desktop/Presence.java desktop/test/PresenceTest.java 2>&1 | grep -v "^Note" | tail -5
java -cp "$OUT" app.achievementtracker.desktop.PresenceTest
javac -d "$OUT" -cp "$OUT" -sourcepath desktop/src desktop/src/app/achievementtracker/desktop/EasterEgg.java desktop/test/EggTest.java 2>&1 | grep -v "^Note" | tail -5
java -Djava.awt.headless=true -cp "$OUT" app.achievementtracker.desktop.EggTest
