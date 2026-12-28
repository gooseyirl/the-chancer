# CLAUDE.md

Guidance for Claude Code when working in this repository.

## Project

The Chancer: a pass-and-play party game for one phone, based on the common
"imposter" game. Pick the number of players (3 to 20, remembered) and optionally name them
(menu fields, saved as `name_N` in prefs; empty means "Player N"). The phone
goes round: each numbered player holds the card to see the secret word and its
category, except one random player, the Chancer, whose card just says they are
the Chancer. A player can only pass the phone on after holding the card. Then
whoever got the phone first opens the discussion (one word each), and everyone votes in
turn, in the same order the phone went round, on the same screen by tapping a player (not themselves; "Undo last vote"
fixes a mis-tap). The most-voted player is shown as accused; tapping them
reveals the verdict (green "Caught!" or red "Wrong!" / "Got away!", naming the
real Chancer), plus the word. A tie goes to one runoff
between the tied players; a second tie means nobody is accused and the Chancer
gets away. No ads, no internet permission, no accounts.

Seating: `Game.order` is where everyone sits and the order the phone goes
round in (reveal and voting); it can change mid-round with the "Seats" button
(drag and drop, `SeatingDialog`) because people move about. Roles stay with
player numbers; the next player is the first in the new order who hasn't had
their turn. Each "Play again" starts one seat on (`Game.nextRound` rotates the
saved order), so the first round starts at the first seat, the next at the second. Saved as `order` in prefs, also editable from the menu.

Chancer hints (menu switch, `hints` pref, off by default): the Chancer's card
adds one very vague clue for the category from `game/Hints.kt`; a test checks
no hint contains a word from its category.

- Package `com.gooseco.thechancer`, Android app under `android/`, iOS app
  under `ios/` (SwiftUI, iPhone, iOS 17+, see `ios/README.md`). `ios/TheChancer/Game/`
  mirrors `game/` file for file: when changing rules, words, hints or screen
  text, change both apps
- AGP 9.5.3 with built-in Kotlin 2.4.21, Gradle 9.9.3, compileSdk 37,
  targetSdk 36, minSdk 24. Views + ViewBinding, no Compose

## Code map (`android/app/src/main/java/com/gooseco/thechancer/`)

- `game/Game.kt` one round: phases REVEAL, DISCUSS, VOTE, RESULT, the vote and
  runoff rules. Pure Kotlin, no Android imports
- `game/Topics.kt` the secret words by category
- `game/Hints.kt` the Chancer's vague hints by category
- `SeatingDialog.kt` drag-and-drop seating (RecyclerView + ItemTouchHelper)
- `MainActivity.kt` every screen (one ScrollView per phase in
  `activity_main.xml`), hold-to-reveal, Back asks before ending a round.
  Locked to portrait (Paul's call)

## Build and test

```bash
cd android
./gradlew testDebugUnitTest   # game rules (GameTest)
./gradlew assembleRelease     # R8 release APK
```

Cloud sessions can't reach dl.google.com, so verify builds with the
`Android build check` workflow. `Test APK` publishes an installable build as
the "Test build" pre-release on every push to main or a claude/ branch
(`-PtestBuild=true`: `com.gooseco.thechancer.test`, "The Chancer Test",
signed with a test key cached in Actions). Never commit keys or keystores.

## iOS

Cloud sessions can't build iOS: `iOS build check` (`ios-build.yml`) runs the
tests on a Mac simulator and prints every `-TCDemo` scene as `SHOT` lines.
`iOS App Store screenshots` commits the store set to `ios/screenshots/`;
`iOS App Store upload` archives and uploads (App Store Connect API key in
secrets `APPSTORE_KEY_ID`, `APPSTORE_ISSUER_ID`, `APPSTORE_KEY_P8`). `iOS App Store listing` pushes the
listing text in `ios/app-store/` and the screenshots to App Store Connect. iOS workflows run on `runs-on: xcode-27` and refuse
an older Xcode. Keep `MARKETING_VERSION` equal to Android's `versionName`.

App Review demo video (standard for every iOS app, answers Guideline 2.1):
`ios/TheChancerUITests/ReviewDemoUITests.swift` (ReviewDemo scheme only)
starts on the Home Screen, taps the icon and plays a seeded round (the
`.github/scripts/app_review_demo.sh` hook sets the `TCSeed` default: 3
players, Pizza, Player 2 is the Chancer), then How to play and the hints
switch. `bash .github/scripts/record_ios_review_demo.sh` (with `.github/app.env`
or `IOS_PROJECT` and `IOS_BUNDLE_ID` set) records it on the newest iPhone Pro
Max simulator to `ios/review-demo.mp4` (gitignored) and checks H.264, 20 to
35 s, under 100 MB. `iOS review demo video` does the same in CI on `v*` tags
and attaches it as an artifact. Answers to Apple's standard review questions
are in `ios/app-review-notes.txt` (App Review Information > Notes). When
screens or button labels change, keep the test's taps in step.

## Releases

See `.github/PLAY_RELEASE_SETUP.md`. `Release to Google Play`
(`play-release.yml`) signs with the upload key from repo secrets
(`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`,
`ANDROID_KEY_PASSWORD`) and uploads with `PLAY_SERVICE_ACCOUNT_JSON`;
`Promote to production` (`play-promote.yml`) moves a tested internal build to
production. `Release launch check` plays a whole round on the R8 build in an
emulator (`.github/scripts/launch_check.sh`, which taps through by button
text, so keep it in step when button labels change). Bump `versionCode` /
`versionName` in `android/app/build.gradle.kts` before each release. The repo
is public: keys and the service account JSON live only in secrets.

Play listing in `android/play/` (text in `listing/en-US/`, icon, feature
graphic, `screenshots/phone/`). `Store screenshots` retakes the screenshots
from the Demo.kt scenes and commits them; `Update Play store listing`
checks the files on push and uploads them when run by hand. Regenerate the
icon and feature graphic with `CHROMIUM=<chrome path> python3
tools/make_store_graphics.py android/play` (needs `pip install playwright`).

Regenerate the launcher icon (felt background, ivory card with the mask) with
`python3 tools/make_icon.py android/app/src/main/res`; it writes the vector
drawables and SVGs of the legacy PNG icons to render (e.g. with Playwright).
