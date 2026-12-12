#!/bin/sh
# Adds a 17-digit Steam ID (as a SHA-256 hash, not the ID) to the people who can see Developer tools.
# Usage: sh desktop/devuser.sh 76561198000000000
printf '%s' "$1" | grep -qE '^[0-9]{17}$' || { echo "Usage: sh desktop/devuser.sh <17-digit Steam ID>"; exit 1; }
H=$(printf '%s' "$1" | sha256sum | cut -d' ' -f1)
F="$(dirname "$0")/res/devusers.txt"
grep -q "$H" "$F" 2>/dev/null && { echo "Already listed."; exit 0; }
echo "$H" >> "$F" && echo "Added. Rebuild and release to apply."
