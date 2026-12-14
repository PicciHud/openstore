<img src="assets/openstore.svg" width="128" height="128" alt="OpenStore icon">

# OpenStore

OpenStore is an Android client for F-Droid repositories. It is an independent hard fork of **[Droid-ify](https://github.com/Droid-ify/client)**, started from Droid-ify **0.7.8** plus the Droid-ify development commits up to [`1e1550ba`](https://github.com/Droid-ify/client/commit/1e1550ba5b88a6be3025c732aada6434c5aff227) (2026-10-23), and is maintained independently. It does not track Droid-ify releases.

OpenStore uses the application ID `com.dado.openstore`, so it installs alongside Droid-ify. Its settings and repository backup format is the one inherited from Droid-ify: backups exported there can be imported from **Settings → Backup and restore**.

> [!Warning]
> **Free and Open-Source Android is under threat.**
>
> Google will turn Android into a locked-down platform, restricting your essential freedom to install apps of your choice. Make your voice heard
>
> [**Keep Android Open**](https://keepandroidopen.org/).

## Differences from Droid-ify

- **Bottom navigation:** Explore, Installed and Updates are in a bottom bar. The gear at the top right opens a menu from the bottom with Favourites, Repositories and Settings, and Back returns to the selected tab.
- **Hide on scroll:** scrolling down hides the bottom bar and the search button; scrolling up shows them again.
- **Search button:** a floating button opens search in Explore and Installed. Updates keeps the **Update all** button instead.
- **Scroll to top:** in Explore, an up arrow returns to the first row.
- **Pull to refresh:** pulling down at the top of Explore refreshes repositories. **Force sync** in Repositories fetches fresh indexes for all enabled repositories.
- **Fuzzy search:** from three characters, search ignores case, accents and punctuation ("fdroid" finds F-Droid) and still finds an app with a typo ("signak" finds Signal). Results appear a moment after you stop typing.
- **Material 3 Expressive look:** a new theme (System, Light or Dark) with Roboto Flex titles, large screen titles and rounded, grouped lists. In landscape the bottom bar becomes a side rail.
- **Explore:** a **Repositories** chip to show one repository and an **All apps** chip to choose a category. The list shows the most recently updated apps first; Installed sorts apps by name.
- **App page:** the version, repository and license as chips; size, last update and minimum Android as tiles. **Install** and **Update** show the version, and **Uninstall** sits next to them. Anti-features, What's new, **Permissions** and **Source code** have their own cards and buttons.
- **Updates:** the number of updates and their total size, a card while updates run, and for each app the versions, size, changes and any new permissions. A card lists updates hidden because the signing key changed.
- **Automatic updates:** single apps can be kept out of them (switch on the app page, list in **Settings**). With automatic updates on, Updates marks the apps that Android will ask to confirm.
- **Third-party licenses:** **Settings → Credits → Third-party licenses** lists the libraries in the app and their licenses.
- **Identity:** OpenStore name, launcher icon, Android TV banner, application ID and release signing key.

### Fixes from the 2026 code review

- **Safer installs:** OpenStore installs only APK files that a repository lists as a release of that app, and only if the APK is signed by the key that the repository index declares.
- **Updates:** apps released with more than one signing key show their updates again.
- **Privacy:** an invalid proxy blocks network access instead of connecting without it. The repository database, which holds repository credentials, is left out of cloud backups.
- **Stability:** cancelling a sync or asking for the Shizuku permission no longer freezes the app. Malformed links and import files show an error instead of crashing. A repository disabled or deleted during a sync stays that way. Downloads and installs no longer get stuck in the queue.
- **Less data and smoother scrolling:** unchanged repository indexes are revalidated instead of downloaded again, and Force sync no longer downloads every month of download statistics again. The bottom bar slides without stutter.
- **Cleanup:** unused code and libraries inherited from Droid-ify are removed, and the data they left on the device is deleted at start-up.

The full list, with the affected files, is in [Changes from Droid-ify](docs/CHANGES.md).

## Download

<a href="https://github.com/PicciHud/openstore/releases/latest"><img src="https://raw.githubusercontent.com/vadret/android/master/assets/get-github.png" height="50" alt="Get OpenStore on GitHub"></a>
<a href="https://apps.obtainium.imranr.dev/redirect.html?r=obtainium%3A%2F%2Fadd%2Fhttps%3A%2F%2Fgithub.com%2FPicciHud%2Fopenstore"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="50" alt="Add OpenStore to Obtainium"></a>
<a href="https://tern.munzzyy.dev/add/#url=https://github.com/PicciHud/openstore"><img src="https://tern.munzzyy.dev/badge.png" height="50" alt="Add OpenStore to Tern"></a>

- **GitHub Releases:** download `OpenStore-<version>.apk` from the [latest release](https://github.com/PicciHud/openstore/releases/latest) and install it.
- **Obtainium:** tap the Obtainium badge on your Android device, or paste `https://github.com/PicciHud/openstore` into Obtainium's **Add App** screen. Tern works the same way with its badge.

**Requirements:** Android 7.0 (API 24) or later. This applies from the first release after the 2026 code review. Earlier releases also run on Android 6.0, but receive no further updates there.

Releases are named `<version>-openstore.<N>`. Each release's notes list the changes since the previous release. OpenStore is not available on F-Droid.

## Screenshots

<a href="assets/screenshots/launcher.png"><img src="assets/screenshots/launcher.png" width="185" alt="OpenStore icon on the Android home screen"></a>
<a href="assets/screenshots/explore.png"><img src="assets/screenshots/explore.png" width="185" alt="Explore with the search bar, category chips and the refresh indicator"></a>
<a href="assets/screenshots/installed.png"><img src="assets/screenshots/installed.png" width="185" alt="Installed list with its large title and sort order"></a>
<a href="assets/screenshots/app-details.png"><img src="assets/screenshots/app-details.png" width="185" alt="App page with chips, tiles, Install button, anti-features and What's new"></a>
<a href="assets/screenshots/app-details-update.png"><img src="assets/screenshots/app-details-update.png" width="185" alt="Installed app page with Update and Uninstall buttons and the update switches"></a>
<a href="assets/screenshots/updates.png"><img src="assets/screenshots/updates.png" width="185" alt="Updates with the total size and an update that asks for a new permission"></a>

## Why this fork?

I started OpenStore to try a few changes to **Droid-ify** on my own phone. Moving the tabs to the bottom made it easier to switch lists with one hand.

If you enjoy OpenStore and would like to give something back, please support **LooKeR**, the developer behind **Droid-ify** who made this fork possible.

<a href="https://buymeacoffee.com/looker"><img src="https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png" height="50" alt="Buy LooKeR a coffee"></a>

I developed OpenStore with help from two AI assistants, Astra and Claude.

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

`./gradlew assembleRelease` builds an unsigned release APK in `app/build/outputs/apk/release/`. No signing key is needed or stored in the repository: the maintainer signs official releases in CI.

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
