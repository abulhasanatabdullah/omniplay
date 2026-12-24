#!/usr/bin/env bash
# Makes the files the :baselineprofile journey opens, and copies them to one emulator.
# Usage: scripts/make-profile-media.sh emulator-5596   (needs ffmpeg and adb; set FFMPEG to override)
set -euo pipefail
# Git Bash must not rewrite the paths on the device.
export MSYS_NO_PATHCONV=1
FF="${FFMPEG:-ffmpeg}"
SERIAL="${1:?usage: make-profile-media.sh EMULATOR_SERIAL}"
case "$SERIAL" in emulator-*) ;; *) echo "Only for an emulator, not a phone: $SERIAL" >&2; exit 1 ;; esac

DIR=build/profile-media
rm -rf "$DIR"
mkdir -p "$DIR/video" "$DIR/music"
"$FF" -v error -y -f lavfi -i testsrc2=size=640x360:rate=25:duration=30 -f lavfi -i sine=frequency=440:duration=30 \
    -c:v libx264 -preset veryfast -pix_fmt yuv420p -c:a aac -shortest "$DIR/clip.mp4"
"$FF" -v error -y -f lavfi -i sine=frequency=440:duration=60 -c:a libmp3lame "$DIR/song.mp3"
# Enough of them that the grid has something to scroll.
for i in $(seq -w 1 60); do cp "$DIR/clip.mp4" "$DIR/video/Profile clip $i.mp4"; done
for i in $(seq -w 1 30); do cp "$DIR/song.mp3" "$DIR/music/Profile song $i.mp3"; done

adb -s "$SERIAL" shell mkdir -p /sdcard/Movies/Profile /sdcard/Music/Profile
adb -s "$SERIAL" push "$DIR/video/." /sdcard/Movies/Profile/
adb -s "$SERIAL" push "$DIR/music/." /sdcard/Music/Profile/
adb -s "$SERIAL" shell content call --uri content://media --method scan_volume --arg external_primary
