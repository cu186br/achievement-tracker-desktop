#!/bin/sh
# Starts Achievement Tracker. Needs Java 17 or newer.
exec java -Xmx2g -XX:G1PeriodicGCInterval=60000 -XX:MaxHeapFreeRatio=30 -XX:MinHeapFreeRatio=10 -jar "$(dirname "$0")/achievement-tracker.jar" "$@"
