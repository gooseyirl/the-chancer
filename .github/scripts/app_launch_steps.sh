#!/usr/bin/env bash
# The Chancer's own launch-check steps (sourced by launch_check.sh after the
# first launch): plays a whole 3-player round by tapping through the real
# screens (hold to reveal, pass on, vote, reveal the Chancer), then Play
# again and Back mid-round. Uses shot, check, dump, tap_text and FAILED.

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

[ "$played" = 1 ] || FAILED=1
