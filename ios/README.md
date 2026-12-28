# The Chancer for iOS

A native SwiftUI port of the Android app: the same rules, words, hints,
screens and card table look. Bundle ID `com.gooseco.thechancer`, iOS 17 and
later, iPhone only, portrait.

## Run it

Open `ios/TheChancer.xcodeproj` in Xcode 16 or later, pick a simulator or your
phone, and press Run. Signing is automatic with the GooseCo team
(`RG72PZGLF9`). The project uses folder-synced groups, so new files dropped
into `TheChancer/` or `TheChancerTests/` are picked up without editing the
project.

## Layout (`ios/TheChancer/`)

- `Game/` plain Swift ports of the Android `game/` package (no UIKit):
  `Game.swift` (phases, vote, runoff, seating), `Topics.swift`, `Hints.swift`,
  and `Rand.swift`, a seedable random number generator for tests and demos.
  When changing the rules, words or hints, change both apps.
- `App/GameController.swift` what `MainActivity` does on Android: the menu
  settings (`players`, `order`, `hints`, `seating_table` in UserDefaults), the
  round, names and the result reveal. `App/Demo.swift` the demo scenes.
- `UI/` SwiftUI screens: `MenuView`, `RevealView` (hold to reveal),
  `VoteViews` (discuss, vote, tie), `ResultView`, `SeatingSheet` (table and
  list), `Theme` (colours, fonts, buttons), `Chips`.
- `Fonts/` static Playfair Display Bold and DM Sans Regular/Bold, cut from the
  Android variable fonts (OFL) with fontTools.
- App icon: `python3 tools/make_ios_icon.py ios/TheChancer/Assets.xcassets`
  (the Android icon art, rendered with Playwright).

Differences from Android: there is no Back button, so the top bar has an ✕
that asks before ending a round. The seating is a sheet rather than a dialog.

## Checks

`iOS build check` (`ios-build.yml`) runs on a Mac for every push that touches
`ios/`: unit tests on a simulator (`GameTests`, the same cases as the Android
`GameTest`), a Release build for devices, and screenshots of every screen,
printed as `SHOT <scene> <base64 jpeg>` log lines. Debug builds accept
`-TCDemo menu|cover|word|chancer|hint|discuss|vote|tie|accused|caught|wrong|table|list`.

## App Store

- Screenshots: `iOS App Store screenshots` (`ios-store-screenshots.yml`)
  shoots five demo scenes on a 6.9" iPhone and commits them to
  `ios/screenshots/iphone/`.
- Upload: `iOS App Store upload` (`ios-app-store.yml`, run by hand) archives,
  signs with automatic signing via an App Store Connect API key (Admin role)
  and uploads. Secrets: `APPSTORE_KEY_ID`, `APPSTORE_ISSUER_ID`,
  `APPSTORE_KEY_P8`. Its `version` input must match the version in App Store
  Connect; the build number is the run number. Keep `MARKETING_VERSION` equal
  to Android's `versionName`.
- Listing: `iOS App Store listing` (`ios-app-store-listing.yml`) pushes
  `ios/app-store/` and the screenshots to App Store Connect and attaches them
  as an artifact.
