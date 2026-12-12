#!/bin/sh
# Makes a release: sh desktop/release.sh 1.1.0 "https://github.com/USER/REPO/releases/download/v1.1.0/achievement-tracker.jar" "What is new"
# Writes release/achievement-tracker.jar and release/latest.json. Upload both to a GitHub release (tag v1.1.0).
# The update link to give the program is then https://github.com/USER/REPO/releases/latest/download/latest.json
set -e
[ $# -ge 2 ] || { echo "usage: release.sh VERSION JAR_URL [NOTES]"; exit 1; }
cd "$(dirname "$0")/.."
echo "$1" > desktop/res/version.txt
sh desktop/build.sh >/dev/null
mkdir -p release
cp desktop/achievement-tracker.jar release/
SUM=$(sha256sum release/achievement-tracker.jar | cut -d' ' -f1)
printf '{"version":"%s","jar":"%s","sha256":"%s","notes":"%s"}\n' "$1" "$2" "$SUM" "${3:-}" > release/latest.json
echo "Done: release/achievement-tracker.jar and release/latest.json (sha256 $SUM)"
