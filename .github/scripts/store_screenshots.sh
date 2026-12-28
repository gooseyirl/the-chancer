#!/usr/bin/env bash
# Takes the Play Store phone screenshots on the emulator from the debug build
# (the same app as release, plus the Demo.kt scenes, which set up a fixed round).
# Output: android/play/screenshots/phone/NN-name.png at 1080x1920 (9:16).
set -eu
PKG=com.gooseco.thechancer
OUT=android/play/screenshots/phone
mkdir -p "$OUT" work
rm -f "$OUT"/*.png

adb install -r app-debug.apk
# 9:16 so Play accepts them (it rejects screens longer than 2:1).
adb shell wm size 1080x1920

# Tidy status bar: fixed clock, full battery, no notifications.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 2030 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile hide >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

shot() {
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 - "$OUT/$1.png" "work/$1.jpg" <<'PY' && echo "SHOT $1 $(base64 -w0 "work/$1.jpg")"
import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert("RGB")
print("size", im.size, file=sys.stderr)
im.save(sys.argv[1])          # Play wants no alpha channel
im.thumbnail((400, 900))
im.save(sys.argv[2], quality=70)
PY
}

scene() {
  adb shell am start -S -W -n "$PKG/.MainActivity" --es demo "$1" >/dev/null
  sleep 3
  if [ -z "$(adb shell pidof $PKG)" ]; then
    echo "::error::The app crashed in scene $1"
    adb logcat -d -b crash
    exit 1
  fi
}

# Order matters: these are the store's first-to-last screenshots.
scene word;    shot 01-word
scene chancer; shot 02-chancer
scene vote;    shot 03-vote
scene caught;  shot 04-caught
scene table;   shot 05-seating
scene menu;    shot 06-menu

adb shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null
adb shell wm size reset
