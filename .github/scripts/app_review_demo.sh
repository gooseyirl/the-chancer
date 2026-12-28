#!/usr/bin/env bash
# The Chancer's review demo hook (run by record_ios_review_demo.sh after
# install): seed the round so ReviewDemoUITests always gets 3 players (after the test taps Fewer),
# the word Pizza and Player 2 as the Chancer (GameController.newGame, Debug only).
set -euo pipefail
xcrun simctl spawn "$UDID" defaults write "$IOS_BUNDLE_ID" TCSeed -int 2
xcrun simctl spawn "$UDID" defaults write "$IOS_BUNDLE_ID" players -int 4
xcrun simctl spawn "$UDID" defaults write "$IOS_BUNDLE_ID" hints -bool false
