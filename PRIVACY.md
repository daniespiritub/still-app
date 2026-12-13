# Privacy — Still for Android

_Last updated: 13 December 2026. Applies to Still 0.4.0 and later, until this file changes._

Still runs entirely on your phone. It has no account, no analytics, no ads, no crash reporting
and no third-party tracking SDK. The developer does not receive any data from the app.

## What Still reads on your phone

| What | Why | Where it stays |
| --- | --- | --- |
| Spotify's media session (title, artist, cover art, playback state, Spotify's own "advertisement" flag and media ID) | To recognise when Spotify plays an ad, and to show what is playing | In memory; see "Stored on the phone" |
| Whether Spotify is installed | To guide the setup | Not stored |
| Wi-Fi state, Developer options and Wireless debugging state | To set up and keep the skip function working | Not stored |

**Notification access.** Android only lets an app read another app's media session if the
user grants *notification access*. That access technically allows reading all notifications.
Still does not read, store or process the content of any notification: it only uses Spotify's
media session.

Still does **not** use the Accessibility service, does not read the screen, contacts, messages,
location, microphone, camera or files, and does not use your Spotify account or password.

## What Still changes on your phone

To skip an ad, Still runs a few system commands with the shell rights you give it (Wireless
debugging paired to Still, Shizuku or root):

- closes Spotify (`am force-stop`) and starts it again;
- mutes and unmutes only Spotify (`appops PLAY_AUDIO`) while Spotify restarts, or for the
  whole ad when skipping is not possible;
- gives Spotify a temporary background-start allowance and, if Spotify was restricted from
  running in the background, allows it;
- runs a small helper process (`still_helper`) with shell rights until you stop it or the
  phone restarts;
- only if you turn on *Turn back on after a restart*: grants itself
  `WRITE_SECURE_SETTINGS`, so it can switch Wireless debugging back on after a reboot.

## Stored on the phone

In Still's private storage (other apps cannot read it; Android backup is disabled):

- settings (on/off, the chosen shell method, *Turn back on after a restart*);
- today's counters (ads skipped, muted, failed);
- a diagnostic log of the last 300 events, which may contain the **title of the song** that
  resumed after an ad and the ad's media ID;
- Still's own wireless-debugging key and certificate, and the secret shared with its helper.

Everything is deleted when you uninstall Still or clear its data
(Settings › Apps › Still › Storage › Clear data).

## Network

Still connects to the internet only to look for updates:

- at most every 6 hours, and when you tap *Check for updates*, it asks
  `https://api.github.com/repos/daniespiritub/still-app/releases/latest`;
- when you tap *Update*, it downloads `Still.apk` from GitHub.

These requests go to **GitHub** (GitHub, Inc., a Microsoft subsidiary) and, like any web
request, reveal your IP address and the app version (`User-Agent: Still/<version>`).
GitHub's privacy statement applies: <https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement>.

Still also talks to `127.0.0.1` (the phone itself) for Wireless debugging and its helper.
That traffic never leaves the phone.

The *Buy me a coffee* and *Instagram* buttons open Ko-fi and Instagram in your browser or app
only when you tap them; their own privacy policies apply from that moment.

## Questions

Still sends no personal data to the developer. If you have questions, open an issue at
<https://github.com/daniespiritub/still-app/issues>.

## Changes

Any change to what Still reads, stores or sends will be listed in this file and in
CHANGELOG.md before the version that introduces it is published.
