@echo off
rem Starts Achievement Tracker. Needs Java 17 or newer (https://adoptium.net).
start "" javaw -Xmx2g -XX:G1PeriodicGCInterval=60000 -XX:MaxHeapFreeRatio=30 -XX:MinHeapFreeRatio=10 -jar "%~dp0achievement-tracker.jar"
