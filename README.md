<img src="assets/openstore.svg" width="128" height="128" alt="OpenStore icon">

# OpenStore

OpenStore is an Android client for F-Droid repositories. It is an independent hard fork of **[Droid-ify](https://github.com/Droid-ify/client)**, started from Droid-ify **0.7.8** plus the Droid-ify development commits up to [`1e1550ba`](https://github.com/Droid-ify/client/commit/1e1550ba5b88a6be3025c732aada6434c5aff227) (2026-10-23), and maintained independently. It does not track Droid-ify releases.

- Application ID `com.dado.openstore` (debug builds add `.debug`), so it installs alongside Droid-ify.
- Settings and repository backups use the Droid-ify format: files exported from Droid-ify import through **Settings → Backup and restore**.
- Minimum Android: **7.0 (API 24)**.

## Differences from Droid-ify

This section describes the `custom` branch. See [Unreleased](CHANGELOG.md#unreleased) for changes since the latest published APK.

- **Bottom navigation:** Explore, Installed and Updates are in a bottom bar (a side rail in landscape). In both orientations, the selected icon is filled and the other two are outlined. The outlined gear at the top right opens a menu from the bottom with Favourites, Repositories and Settings, and Back returns to the list you left, with its scroll position, tab and search. On Android 13 and later, the back gesture previews the tabs when you close a page directly above them. On devices with predictive Back, swiping back from New apps previews Explore. Settings, New apps, Repositories and Favourites have circular Back buttons. Update available → Settings still lacks a preview.
- **Hide on scroll:** scrolling down hides the bottom bar and the search button; scrolling up shows them again. The bar stays in place when a list is empty or when Updates would fit on screen with the bar hidden.
- **Floating search** opens from the search button in Explore, Installed and New apps. Start typing to see matches without the catalog headings. Switch tabs to search another list, including Updates. Opening an app and going back keeps your query and position in the results. Search in New apps stays within that list. Tap × to clear the text or the arrow to close the panel. Android Back hides the keyboard first, then closes the panel. Closing search restores your list position, filters and floating buttons.
- **Launcher shortcuts:** a long press on the app icon offers **Search** and **Updates** (Android 7.1+), with vector icons.
- **Scroll to top:** an up arrow returns to the first row in Explore, Installed and New apps. Pressing Enter or the keyboard search action also returns the active list to its first result; typing alone keeps the current position.
- **Fast scrolling:** a small handle on the edge of a list scrolls it quickly, only when the drag starts on the handle, and only when the list overflows the screen.
- **Pull to refresh:** close search and pull down at the top of Explore to refresh repositories. **Force sync** in Repositories fetches fresh indexes for all enabled repositories.
- **Startup and list recreation:** installed apps are read in the background during startup. Changing theme or rotating the screen reuses unchanged list requests when possible, preserving the New apps carousel and scroll position; a fresh process or changed search/filter still loads normally.
- **Fuzzy search:** from three characters, search ignores case, accents and punctuation and tolerates a typo.
- **Material 3 Expressive look:** System, Light and Dark themes with rounded Nunito lettering; tap the moon or sun in the top bar to switch. Progress bars are wavy and show the percentage when it is known.
- **Settings** highlights selected rows with a check mark. A single choice closes the list. In the automatic update exclusions list, each tap saves immediately, so you can change several apps before tapping ×. Confirmed choices and proxy edits survive rotation during dismissal. Third-party licenses opens in a dialog.
- **Installer choices:** **Session** (default on every device, including MIUI), **Shizuku** and **Root**. A stored or imported `LEGACY` value is read as **Session**.
- **Installation notifications:** After installing or updating a repository app, tap its completion notification to open it. Apps without a launcher show a brief confirmation instead.
- **Session installer:** After a device restart, OpenStore discards its unfinished regular installations. If only OpenStore closed, tap Install or Update on the app page to automatically clear an interrupted installation and retry. Session can reuse an available APK after checking it again, even if OpenStore was closed. After a device restart it downloads a fresh copy. The option to delete APKs after successful installation still applies.
- **New apps in Explore:** apps that first appeared in an enabled repository in the last 30 days, in an auto-advancing carousel. Card colors follow the app icons, including softly tinted backgrounds behind small bright details. The last page fades into the first automatically. The arrow at the end opens the full searchable list grouped by date (up to 50 apps).
- **Explore filter:** a bottom sheet with **Categories** (14 icon groups plus Other) and **Repositories**; one of each can be combined with the search. Selected filters use the current theme for the background, outline and check mark. Icons keep their individual colors. Filters are in memory only and reset when the app restarts.
- **App icons:** rounded corners, a themed fallback symbol when artwork is missing, and consistent backgrounds across screens. OpenStore can remove wide black or white margins around rounded gradient icons while keeping the original artwork.
- **App details** show portrait and landscape screenshots at the same height. Swipe across wide images or tap one to open it full screen. Long version numbers wrap inside the Update button.
- **Updates:** a badge on the tab with the number of updates, their total size, per-app versions, size, changes and new permissions, a card for updates hidden by a signer change, and a **Check for updates** button when the list is empty.
- **Repositories:** the number of enabled repositories, a switch for each one, a sync-status badge under each address (green success, red error, gray never synced) and **Last sync** / **Last error** on the repository page.
- **Download notification:** on Android 16 and later the download can appear as a Live Update with the percentage in the status bar and on the lock screen.
- **Automatic updates:** single apps can be excluded (switch on the app page, list in Settings); Updates marks the apps Android will ask to confirm.
- **Self-update:** **Settings → OpenStore** checks GitHub releases on demand with **Check now**; automatic checks are off by default (12 hours, daily or weekly) and ask about battery optimization. You can scroll through the versions and release notes while the download button and progress stay in view. The APK is downloaded, verified against the GitHub digest, package, version code and the release signing certificate, and installed only through the system confirmation.
- **Third-party licenses:** **Settings → Credits → Third-party licenses** lists the bundled libraries and their licenses.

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
