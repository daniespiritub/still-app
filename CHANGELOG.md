# Changelog

All notable changes to Still for Android. Versions follow `MAJOR.MINOR.PATCH`; the in-app
updater only considers releases tagged `vX.Y.Z`.

## [0.4.1] — 2026-12-13

### Added
- Info sheet: a "Give Still a ⭐ on GitHub" row under Instagram, opening the public
  repository. A request, not a condition.

## [0.4.0] — 2026-12-13

First public release. Source code published under the GPL-3.0-or-later with additional terms
(see ADDITIONAL_TERMS.md).

### Features
- Recognises Spotify audio ads from Spotify's own media session (ad flag, ad media ID,
  localised ad title only when the media ID is not a track).
- Skips ads on its own, even with the app closed: closes and restarts Spotify so the music
  resumes, in about 1.5 s on a Galaxy S21. Spotify stays muted while it restarts, so the ad is
  not heard.
- Falls back to muting only Spotify for the whole ad when skipping is not possible (no shell
  rights, car mode, or three failed skips in a row).
- Setup in three steps: notification access, skip permission (Wireless debugging paired inside
  Still, or Shizuku, or root), battery. A hint explains Android's "restricted settings" for
  apps installed from a file.
- Main screen built around what Spotify is playing: cover, title, live state and today's count.
- In-app updates from GitHub Releases, verified by SHA-256 digest and signing certificate.
- Interface in English, Italian and Spanish, following the phone's language.

### Security
- The helper is visible while it runs (notification and card, both with **Stop**) and runs
  only a fixed list of named operations.
- *Turn back on after a restart* is opt-in; Still holds `WRITE_SECURE_SETTINGS` only while
  it is on.
- Helper reachable only on 127.0.0.1 with HMAC-SHA256 challenge–response.
- APK signed with APK Signature Scheme v2 and v3.

### Known limitations
- Wireless debugging needs a Wi-Fi network (no internet required) to start the helper, once
  after each phone restart. The phone's own hotspot does not count. Without it Still mutes ads
  instead of skipping them.
