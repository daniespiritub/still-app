# Security — Still for Android

## Reporting a vulnerability

Please do **not** open a public issue for security problems. Use GitHub's private
vulnerability reporting: <https://github.com/daniespiritub/still-app/security/advisories/new>.

You will get an answer within 14 days. Fixed issues are credited in CHANGELOG.md unless you
prefer otherwise.

## Supported versions

Only the latest release receives fixes. Still updates itself from this repository.

## How to verify a download

Every release lists the SHA-256 of `Still.apk` (GitHub also shows it next to the file).
Releases are signed with a single key. Its certificate fingerprint is:

```
SHA-256: E3:D3:CE:50:8D:19:BD:DD:71:78:75:52:FC:89:B1:A4:28:6F:16:52:4B:AA:FB:F5:16:81:46:88:35:10:A7:0F
```

Check it with `apksigner verify --print-certs Still.apk`. If the fingerprint differs, do not
install the file: it was not built by danivex. A version you build yourself from this source is
signed with your own key and cannot update, or be updated by, the official app.

Still's in-app updater installs a new version only if all of these hold: the release tag is
`vX.Y.Z` and newer, the file comes from this repository's releases, it matches GitHub's SHA-256
digest, it is the same package with a higher version code, and it is signed with the same key.
Android then asks you to confirm.

## What Still can do on your phone (threat model)

Still's skip function needs shell-level rights (ADB). Be aware that:

- with Wireless debugging, Still pairs like a computer and starts a helper process
  (`still_helper`) that runs with **shell rights until you stop it or the phone restarts**.
  While it runs, Still shows a silent notification and a card in the app, both with a
  **Stop** button;
- the helper listens only on `127.0.0.1`, answers only requests signed with a secret kept in
  Still's private storage (HMAC-SHA256 over a fresh random challenge), and runs **only a fixed
  list of named operations**: close and restart Spotify, press play, mute or unmute Spotify,
  check or allow Spotify's background start, and grant or revoke Still's own
  `WRITE_SECURE_SETTINGS`. It accepts no free-form commands;
- **"Turn back on after a restart" is off by default.** Only if you turn it on does Still
  grant itself `WRITE_SECURE_SETTINGS`, so it can switch Wireless debugging back on after a
  reboot when the phone is on Wi-Fi. Turning it off, or tapping Stop, gives the permission
  back. Android still asks before enabling debugging on a new network, and only paired
  devices can connect;
- Developer options must stay on. Some banking or corporate apps refuse to run while
  Developer options or debugging are enabled.

To remove everything: tap **Stop** (or uninstall Still: the helper exits by itself within
30 seconds), then in Developer options › Wireless debugging › Paired devices remove "Still",
and switch Wireless debugging off.
