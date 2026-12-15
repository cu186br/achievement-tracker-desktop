#!/bin/sh
# Builds a Linux folder that carries its own Java, so nothing needs to be installed first:
#   sh linux/build-bundle.sh      ->  linux/achievement-tracker-linux-x64.tar.gz
# Needs a JDK 21+ with jpackage (Arch: the jdk-openjdk package). Run it on Linux.
set -e
cd "$(dirname "$0")/.."
sh desktop/build.sh >/dev/null
OUT=$(mktemp -d)
mkdir "$OUT/in"
cp desktop/achievement-tracker.jar "$OUT/in/"
jpackage --type app-image --dest "$OUT" --name achievement-tracker --input "$OUT/in" \
  --main-jar achievement-tracker.jar --main-class app.achievementtracker.desktop.DesktopApp \
  --icon linux/achievement-tracker.png --app-version "$(cut -d. -f1-3 desktop/res/version.txt)" \
  --add-modules java.desktop,java.logging,java.naming,java.net.http,java.prefs,java.sql,java.management,jdk.crypto.ec,jdk.unsupported \
  --java-options "-Xmx2g" --java-options "-XX:G1PeriodicGCInterval=60000" --java-options "-XX:MaxHeapFreeRatio=30" --java-options "-XX:MinHeapFreeRatio=10" --java-options "-Dawt.useSystemAAFontSettings=on" --java-options "-Dswing.aatext=true"
cp linux/achievement-tracker.desktop "$OUT/achievement-tracker/"
tar -C "$OUT" -czf linux/achievement-tracker-linux-x64.tar.gz achievement-tracker
echo "Built linux/achievement-tracker-linux-x64.tar.gz ($(du -h linux/achievement-tracker-linux-x64.tar.gz | cut -f1))"
