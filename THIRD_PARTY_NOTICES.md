# Third-party notices — Still for Android 0.4.0

Still is built with the components below. Each keeps its own licence and copyright; the full
licence texts are in the [`LICENSES/`](LICENSES) folder.

The list comes from the release build's runtime dependencies
(`./gradlew :app:dependencies --configuration releaseRuntimeClasspath`).

## Libraries inside the APK

| Component | Version | Copyright | Licence | Source |
| --- | --- | --- | --- | --- |
| AndroidX / Jetpack Compose (activity, compose runtime/ui/foundation/animation/material3, material-icons-extended, core, lifecycle, palette, savedstate, emoji2, profileinstaller, startup, tracing and their transitive AndroidX modules) | Compose BOM 2024.09.03 | The Android Open Source Project | Apache-2.0 | https://android.googlesource.com/platform/frameworks/support |
| Material Icons (vector icons used in the UI) | via material-icons-extended | Google LLC | Apache-2.0 | https://github.com/google/material-design-icons |
| Kotlin standard library | 2.0.21 | JetBrains s.r.o. and Kotlin contributors | Apache-2.0 | https://github.com/JetBrains/kotlin |
| kotlinx.coroutines | 1.7.3 | JetBrains s.r.o. and contributors | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| JetBrains annotations | 23.0.0 | JetBrains s.r.o. | Apache-2.0 | https://github.com/JetBrains/java-annotations |
| Guava ListenableFuture | 1.0 | The Guava Authors | Apache-2.0 | https://github.com/google/guava |
| libadb-android | 3.1.1 | © 2021 Muntashir Al-Islam | GPL-3.0-or-later **or** Apache-2.0 (dual) — used under Apache-2.0 | https://github.com/MuntashirAkon/libadb-android |
| spake2-java / spake2-android (Java part, and the native `libspake2.so`) | 2.2.1 (tag `2.2.1`, commit `7615ddd680b990e14513ebb66eac4cb0dbf82464`) | © Muntashir Al-Islam | LGPL-3.0 — see below | https://github.com/MuntashirAkon/spake2-java |
| spake2-c (compiled into `libspake2.so`) | commit `0d15933e5ba3e662cb01245a7ac0dc9fca3eac31` (as pinned by spake2-java 2.2.1) | Muntashir Al-Islam; portions © the fiat-crypto authors, © Google Inc., © Free Software Foundation, Inc. | LGPL-3.0-or-later; portions MIT, ISC-style, Apache-2.0 and LGPL-2.1-or-later ([notices](LICENSES/spake2-c-portions.txt)) | https://github.com/MuntashirAkon/spake2-c |
| Ed25519 code in spake2-java (modified from ed25519-java) | — | str4d and contributors | CC0-1.0 | https://github.com/str4d/ed25519-java |
| Bouncy Castle (bcprov, bcpkix, bcutil — jdk15to18) | 1.87 | © 2000-2026 The Legion of the Bouncy Castle Inc. | MIT | https://www.bouncycastle.org/about/license/ |
| AndroidHiddenApiBypass | 6.1 | © LSPosed | Apache-2.0 | https://github.com/LSPosed/AndroidHiddenApiBypass |
| Shizuku API (api, provider, aidl) | 13.1.5 | © 2021 RikkaW | MIT | https://github.com/RikkaApps/Shizuku-API |

## Graphics

| Asset | Copyright | Licence | Note |
| --- | --- | --- | --- |
| Still name, launcher icon and in-app mark | danivex | GPL-3.0-or-later as part of the source, **without trademark rights** | See [ADDITIONAL_TERMS.md](ADDITIONAL_TERMS.md) §3 |
| Ko-fi and Instagram glyphs (SVG paths) | Path data from Simple Icons 15.0.0 | CC0-1.0 | The logos are trademarks of Ko-fi Labs Ltd and Instagram / Meta Platforms, Inc., used only to link to the developer's own pages |
| Fonts | — | — | Still bundles no font files; it uses the phone's system font |

## LGPL-3.0 notice (spake2-java, spake2-c)

Still uses the SPAKE2 library, licensed under the GNU Lesser General Public License v3.0, to
pair with Android's Wireless debugging. In accordance with the LGPL:

- the library is used **unmodified**, at the version and commits listed above;
- its complete source code is published at the links above;
- the native part is a separate shared library (`lib/<abi>/libspake2.so`) loaded at run time;
- **Still's own source code is published in this repository under the GPL-3.0**, with the
  build instructions in the README: you can rebuild Still with a modified or different version
  of the library (change the dependency in `app/build.gradle.kts`);
- the full texts of the GNU LGPL v3 and GNU GPL v3 are in
  [`LICENSES/LGPL-3.0.txt`](LICENSES/LGPL-3.0.txt) and [`LICENSES/GPL-3.0.txt`](LICENSES/GPL-3.0.txt).

## Licence files

| File | Used by |
| --- | --- |
| [`GPL-3.0.txt`](LICENSES/GPL-3.0.txt) | Still itself (also in [LICENSE](LICENSE)); referenced by the LGPL |
| [`LGPL-3.0.txt`](LICENSES/LGPL-3.0.txt) | spake2-java, spake2-c |
| [`LGPL-2.1.txt`](LICENSES/LGPL-2.1.txt) | SHA-512 portion of spake2-c |
| [`Apache-2.0.txt`](LICENSES/Apache-2.0.txt) | AndroidX, Compose, Material Icons, Kotlin, kotlinx.coroutines, JetBrains annotations, Guava, libadb-android, AndroidHiddenApiBypass, spake2-c public header |
| [`MIT-BouncyCastle.txt`](LICENSES/MIT-BouncyCastle.txt) | Bouncy Castle |
| [`MIT-Shizuku-API.txt`](LICENSES/MIT-Shizuku-API.txt) | Shizuku API |
| [`CC0-1.0.txt`](LICENSES/CC0-1.0.txt) | Ed25519 code in spake2-java, Simple Icons path data |
| [`spake2-c-portions.txt`](LICENSES/spake2-c-portions.txt) | fiat-crypto (MIT), Google (ISC-style) and the other portions of spake2-c |

## Not part of Still

Spotify is a trademark of Spotify AB. Still is an independent project and is not affiliated
with, sponsored or endorsed by Spotify AB. Still includes no Spotify code, assets or API.
