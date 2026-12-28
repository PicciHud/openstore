<img src="assets/openstore.svg" width="128" height="128" alt="OpenStore icon">

# OpenStore

OpenStore is an Android client for F-Droid repositories. It is an independent hard fork of **[Droid-ify](https://github.com/Droid-ify/client)**, started from Droid-ify **0.7.8** plus the Droid-ify development commits up to [`1e1550ba`](https://github.com/Droid-ify/client/commit/1e1550ba5b88a6be3025c732aada6434c5aff227) (2026-10-23), and maintained independently. It does not track Droid-ify releases.

- Application ID `com.dado.openstore` (debug builds add `.debug`), so it installs alongside Droid-ify.
- Settings and repository backups use the Droid-ify format: files exported from Droid-ify import through **Settings → Backup and restore**.
- Minimum Android: **7.0 (API 24)**.

## Differences from Droid-ify

This section describes the `custom` branch. See [Unreleased](CHANGELOG.md#unreleased) for changes since the latest published APK. Full implementation details in [docs/CHANGES.md](docs/CHANGES.md).

- **Bottom navigation** with filled/outlined icons; gear menu (Favourites, Repositories, Settings); predictive back on Android 13+.
- **Floating search** with position restore; fuzzy matching from 3 characters.
- **Hide on scroll**: bottom bar and FABs hide when scrolling down, reappear scrolling up.
- **New apps carousel** in Explore (30-day window, auto-advancing, icon-tinted cards).
- **Explore filters**: categories and repositories bottom sheet, in-memory only.
- **Session installer** (default) with Shizuku and Root alternatives; interrupted install recovery.
- **Self-update** from GitHub Releases with digest and signature verification.
- **Material 3 Expressive** with Nunito typography, System/Light/Dark themes.
- **Installation notifications** open installed apps directly.
- **Repository sync status** badges and Last sync / Last error display.
- **Automatic update exclusions** per app; confirmation-required updates marked.
- **Download Live Update** on Android 16+.

See the [roadmap](ROADMAP.md) for proposed features and reported issues, the [changelog](CHANGELOG.md) for released changes and the [fork changes](docs/CHANGES.md) for implementation details.

## Download

<a href="https://github.com/PicciHud/openstore/releases/latest"><img src="https://raw.githubusercontent.com/vadret/android/master/assets/get-github.png" height="50" alt="Get OpenStore on GitHub"></a>
<a href="https://apps.obtainium.imranr.dev/redirect.html?r=obtainium%3A%2F%2Fadd%2Fhttps%3A%2F%2Fgithub.com%2FPicciHud%2Fopenstore"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="50" alt="Add OpenStore to Obtainium"></a>
<a href="https://tern.munzzyy.dev/add/#url=https://github.com/PicciHud/openstore"><img src="https://tern.munzzyy.dev/badge.png" height="50" alt="Add OpenStore to Tern"></a>

- **GitHub Releases:** download `OpenStore-<version>.apk` from the [latest release](https://github.com/PicciHud/openstore/releases/latest) and [verify it](#verify-the-download) before installing.
- **Obtainium** or **Tern:** use the badge on your Android device, or paste `https://github.com/PicciHud/openstore` into **Add App**.

Releases are named `<version>-openstore.<N>` (tag `v<version>-openstore.<N>`, asset `OpenStore-<version>-openstore.<N>.apk`, version code `1_000_000 + N`). OpenStore is not available on F-Droid.

## Verify the download

### Check the APK file

Open a terminal in the download folder. Replace `OpenStore.apk` with the file name of the APK you downloaded.

| System | Command |
| --- | --- |
| Linux | `sha256sum OpenStore.apk` |
| macOS | `shasum -a 256 OpenStore.apk` |
| Windows PowerShell | `Get-FileHash -Algorithm SHA256 .\OpenStore.apk` |

Compare the result with **APK SHA-256** in the [GitHub release notes](https://github.com/PicciHud/openstore/releases) for that exact version. Each APK has its own checksum. The workflow publishes this checksum starting with [release 37](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.37).

### Check the signing certificate

With Android SDK Build Tools on your PATH, run the following command.

```sh
apksigner verify --verbose --print-certs OpenStore.apk
```

Check that verification succeeds and reports exactly one signer. The signer's **certificate SHA-256 digest** must match the OpenStore release fingerprint below. Ignore capitalization and colons when comparing.

```text
441ce33e1bc82b42206a2e2cb0653fe2e10675e0f9597c65badfbca99a27d7f6
```

This public fingerprint identifies the signing certificate and stays the same across releases signed with this key. Sharing it does not expose the private signing key. Compare the file checksum with the release notes and the certificate digest with the fingerprint above. If verification fails or either value differs, do not install the APK.

## Build from source

Prerequisites, matching the release workflow:

- JDK 21
- Android SDK with platform `android-37.1` and build tools `36.0.0`, located through `ANDROID_HOME` or `sdk.dir` in `local.properties`

The Gradle wrapper downloads Gradle itself.

```sh
git clone --branch custom https://github.com/PicciHud/openstore.git
cd openstore
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It uses the application ID `com.dado.openstore.debug` and keeps its own data, so it installs next to a release build.

`./gradlew assembleRelease` builds an unsigned release APK in `app/build/outputs/apk/release/`. To reproduce the unsigned CI APK of release N, run `./gradlew assembleRelease -PopenstoreBuildNumber=N`. No signing key is needed or stored in the repository: official releases are signed in CI.

Run the checks before submitting a code change:

```sh
./gradlew testDebugUnitTest lintDebug installDebug
```

See [AGENTS.md](AGENTS.md) for the full development guide and [CONTRIBUTING.md](CONTRIBUTING.md) for how to contribute.

## License and credits

Credit for the original app goes to **LooKeR** and the Droid-ify contributors. **Droid-ify** is developed on [Codeberg](https://codeberg.org/droidify/client) and mirrored on [GitHub](https://github.com/Droid-ify/client). **Droid-ify** is based on [FoxyDroid](https://github.com/kitsunyan/foxy-droid). OpenStore is distributed under the [GNU General Public License, version 3 or later](LICENSE).

```
Droid-ify

Copyright (C) 2026 LooKeR
This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.
This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.
You should have received a copy of the GNU General Public License
along with this program.  If not, see <http://www.gnu.org/licenses/>.
```
