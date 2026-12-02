#!/bin/sh
# Starts the friends server and runs two players through it (accounts, requests, sharing, removing).
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -d "$OUT" app/src/main/java/app/achievementtracker/core/*.java server/SocialServer.java server/SocialTest.java
java -cp "$OUT" SocialTest
