# Still

Still is a free, open-source Android app that notices when the Spotify app plays an audio ad
and **skips it on its own**: it restarts Spotify on your phone so the music comes back in about
a second and a half, while Spotify stays muted so the ad is not heard. You don't have to open
the app or tap anything.

> **Before you install.** Spotify's User Guidelines (item 10) forbid circumventing or blocking
> ads and creating or distributing tools designed to block them. Using Still breaches your
> agreement with Spotify and Spotify may suspend or close your account. The way to listen
> without ads that Spotify allows is Spotify Premium. Read [DISCLAIMER.md](DISCLAIMER.md).
>
> Still is an independent project, **not affiliated with, sponsored or endorsed by Spotify AB**.

**Italiano** · Scarica `Still.apk` dall'[ultima versione](https://github.com/daniespiritub/still-app/releases/latest).
Documentazione tecnica in italiano: [docs/README.it.md](docs/README.it.md).
**Español** · Descarga `Still.apk` desde la [última versión](https://github.com/daniespiritub/still-app/releases/latest).

## Download

Get `Still.apk` from the [latest release](https://github.com/daniespiritub/still-app/releases/latest).
Check the file before installing it: its SHA-256 is in the release notes, and the signing
certificate is listed in [SECURITY.md](SECURITY.md). After the first install, Still updates
itself from this page (About › Check for updates).

Requirements: Android 8.0 or later; the skip function needs Android 11 or later (Wireless
debugging), Shizuku, or root.

## How it works

| | What Still does | What it needs |
| --- | --- | --- |
| Recognise an ad | Reads Spotify's media session: Spotify's own ad flag, the ad's media ID, or the localised word "Advertisement" when the ID is not a song | Notification access |
| Skip | Closes Spotify (`am force-stop`), gives it a temporary background-start allowance, presses play as soon as the next song is loaded; Spotify is muted (`appops PLAY_AUDIO`) while it restarts | Wireless debugging paired inside Still, or Shizuku, or root |
| Plan B: mute | When skipping is not possible (no shell rights, Android Auto, three failed skips in a row), silences only Spotify until the ad ends | Same as above; without it, mutes the music volume |
| After a reboot | Off by default. If you turn on *Turn back on after a restart*, Still switches Wireless debugging back on (Wi-Fi needed) and restarts its helper | `WRITE_SECURE_SETTINGS`, held only while that option is on |

Still does **not** modify, patch or inject code into Spotify, does not touch Spotify's servers,
streams or DRM, does not use your Spotify account and does not unlock Premium features.

Wireless debugging needs a Wi-Fi network (it does not need internet) to start Still's helper,
once after each phone restart; after that Still also works on mobile data.

Read [SECURITY.md](SECURITY.md) for what the skip function enables on your phone (Developer
options, Wireless debugging, a helper process with shell rights that you can stop at any time)
and how to undo it.

## Build from source

Requirements: JDK 17 and the Android SDK (API 35).

```bash
./gradlew testDebugUnitTest assembleRelease
```

Without a `signing.properties` file the release APK is unsigned; sign it with your own key.
A build signed with your key is a different app for Android: it cannot update the official
Still, and the official updates cannot replace it.

The technical documentation (how Still uses Wireless debugging, the helper, tests on a real
phone) is in Italian: [docs/README.it.md](docs/README.it.md) and [docs/TEST.md](docs/TEST.md).

## Licence

Copyright (C) 2026 danivex

Still is free software under the **GNU General Public License v3.0 or later** ([LICENSE](LICENSE)),
with three **additional terms** allowed by section 7 of the GPL ([ADDITIONAL_TERMS.md](ADDITIONAL_TERMS.md)):

1. keep the credit *"Based on Still by danivex"*, also on the About or credits screen of your
   version if it has one;
2. mark modified versions clearly as modified, and don't present them as the original;
3. no rights to the name "Still" or its icon: your version needs its own name and icon.

If Still is useful to you or you build your own version, please give this repository a ⭐.
It's a request, not a condition.

Third-party components and their licences: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
and the [LICENSES](LICENSES) folder.

## Privacy

No account, no analytics, no ads, no tracking. The only network requests go to GitHub to check
for updates. Details in [PRIVACY.md](PRIVACY.md).

## Support

Still is free. If you like it, you can [buy me a coffee on Ko-fi](https://ko-fi.com/danivex)
· [Instagram](https://www.instagram.com/dani.bpe/)

Spotify is a trademark of Spotify AB. Ko-fi and Instagram logos are trademarks of their owners.
