# App Store listing text

The `iOS App Store listing` workflow pushes all of this, plus the iPhone
screenshots in `ios/screenshots/iphone/`, to App Store Connect, and attaches
it as the `app-store-listing` artifact (run it with push off to only get the
artifact). Edit the files here, then run the workflow.

- `name.txt` App name (30 characters max)
- `subtitle.txt` Subtitle (30 max)
- `promotional_text.txt` Promotional Text (170 max)
- `keywords.txt` Keywords (100 max, comma separated)
- `description.txt` Description
- `support_url.txt` Support URL
- `privacy_url.txt` Privacy Policy URL
- `price.txt` Price in euros (Ireland is the base territory; Apple matches it elsewhere)

Set by the workflow too: categories (Games: Word, Family) and a 4+ age
rating. Only by hand in App Store Connect (Apple's API can't):

- App Privacy: Data Not Collected
- The Paid Apps Agreement (Business section), needed before a paid app can go on sale

Export compliance is answered by Info.plist (no encryption).
