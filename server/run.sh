#!/bin/sh
# Starts the friends server: sh server/run.sh [port] [data file]. Needs a JDK (17 or newer), no libraries.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -d "$OUT" app/src/main/java/app/achievementtracker/core/Json.java server/app/achievementtracker/server/SocialServer.java
exec java -cp "$OUT" app.achievementtracker.server.SocialServer "$@"
