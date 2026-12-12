#!/bin/sh
# Compiles the core with plain javac and runs the tests. No libraries, no network.
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
javac -d "$OUT" app/src/main/java/app/achievementtracker/core/*.java core-tests/CoreTests.java
java -cp "$OUT" CoreTests
