#!/usr/bin/env bash
# Installs the release APK, opens it, plays a whole 3-player round by tapping
# through the real screens (hold to reveal, pass on, vote, reveal the
# Chancer), then Play again, Back and a relaunch, and records any crash.
# Screenshots go to screenshots/ and into the log as "SHOT <name> <base64>".
set -u
PKG=com.gooseco.thechancer
mkdir -p screenshots
shot() {
  adb exec-out screencap -p > "screenshots/$1.png" || return 0
  python3 - "screenshots/$1.png" "screenshots/$1.jpg" <<'PY' && echo "SHOT $1 $(base64 -w0 "screenshots/$1.jpg")"
import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert("RGB")
im.thumbnail((400, 900))
im.save(sys.argv[2], quality=70)
PY
}
check() {
  echo "----- crash buffer ($1) -----"
  adb logcat -d -b crash | tee -a crash.txt
  if adb shell pidof "$PKG" >/dev/null; then echo "RESULT $1: running"; else echo "RESULT $1: NOT RUNNING"; fi
}
dump() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml ui.xml >/dev/null 2>&1 || true
}
# tap_text "Start game" taps the first view whose text starts with it.
tap_text() {
  dump
  if P=$(python3 .github/scripts/ui_find.py ui.xml text "$1"); then
    adb shell input tap $P
    sleep 1.5
  else
    echo "No view with text $1"
    return 1
  fi
}

adb install -r new.apk
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb logcat -c
adb shell am start -W -n "$PKG/.MainActivity" || true
sleep 6
shot menu
check launch

# Three players (the menu remembers the count; tap minus until it stops).
dump
for i in $(seq 1 20); do
  P=$(python3 .github/scripts/ui_find.py ui.xml text "−") || break
  adb shell input tap $P
done
sleep 1
tap_text "Start game"
shot reveal

# Play the round: react to whatever screen is showing until the result.
played=0
first=1
for step in $(seq 1 30); do
  dump
  if P=$(python3 .github/scripts/ui_find.py ui.xml text "Hold to reveal"); then
    adb shell input swipe $P $P 1500   # a long hold in one place
    sleep 1
    [ "$first" = 1 ] && shot after-hold && first=0
    tap_text "Pass to|Everyone" || true
  elif P=$(python3 .github/scripts/ui_find.py ui.xml text "Start voting"); then
    shot discuss
    adb shell input tap $P; sleep 1.5
  elif P=$(python3 .github/scripts/ui_find.py ui.xml text "Vote again"); then
    shot tie
    adb shell input tap $P; sleep 1.5
  elif P=$(python3 .github/scripts/ui_find.py ui.xml text "Tap to"); then
    shot accused
    adb shell input tap $P; sleep 2
    shot verdict
    played=1
    break
  elif P=$(python3 .github/scripts/ui_find.py ui.xml vote); then
    adb shell input tap $P; sleep 1.5
  else
    echo "Step $step: nothing to tap"
    sleep 2
  fi
done
[ "$played" = 1 ] && echo "RESULT round: played to the verdict" || echo "RESULT round: DID NOT REACH THE VERDICT"
check round

# Play again, then Back mid-round (asks before ending it) and keep playing.
tap_text "Play again" || true
shot play-again
adb shell input keyevent KEYCODE_BACK
sleep 1.5
shot back-dialog
tap_text "Keep playing" || true
check back

# Relaunch from cold.
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" || true
sleep 5
shot relaunch
check relaunch
[ "$played" = 1 ] || exit 1
