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

- **Bottom navigation:** Explore, Installed and Updates are in a bottom bar. The gear at the top right opens a menu from the bottom with Favourites, Repositories and Settings, and Back returns to the list you left, with its scroll position, tab and search. On Android 13 and later, closing a page with the back gesture follows your finger and reveals the list underneath.
- **Hide on scroll:** scrolling down hides the bottom bar and the search button; scrolling up shows them again. In landscape the side rail stays fixed, while the search button follows the same scroll behavior. The bar stays in place when a list is empty. FAB transitions use smooth fading, scaling and movement.
- **Search button:** a floating button opens search in Explore, Installed and New apps. Updates keeps the **Update all** button instead.
- **Launcher shortcuts:** a long press on the app icon offers **Search** (opens Explore with the search ready) and **Updates** (opens the Updates tab and checks for new updates), on Android 7.1 and later, with vector icons: a black magnifier and a black update arrow on white circles.
- **Scroll to top:** in Explore, Installed and New apps, an up arrow returns to the first row. Pressing Enter or the keyboard search action also returns the active list to its first result; typing alone keeps the current position.
- **Fast scrolling:** a small handle on the edge of a list scrolls it quickly. Only a drag that starts on the handle does it, so a touch on the edge of a row does not jump to a far position and the back gesture from the edge keeps working. The handle gives a light vibration, widens and takes the accent color while you drag it, keeps a stable size even with headers and rows of different heights, and eases back to normal on release. It appears only when the apps overflow the screen and stays hidden in empty lists.
- **Pull to refresh:** pulling down at the top of Explore refreshes repositories. **Force sync** in Repositories fetches fresh indexes for all enabled repositories.
- **Fuzzy search:** from three characters, search ignores case, accents and punctuation ("fdroid" finds F-Droid) and still finds an app with a typo ("signak" finds Signal). Results appear a moment after you stop typing.
- **Material 3 Expressive look:** a new theme (System, Light or Dark) with Roboto Flex titles and rounded, grouped lists, also in **Settings**. Tap the moon or sun in the top bar to switch themes. Choose **System** in Settings to follow the device again. The bottom bar, the gear, the filter button, **Check for updates**, the handle of the fast scroller and the floating buttons give a light vibration when the system touch feedback is on. In landscape the bottom bar becomes a side rail. Progress bars are wavy and show the percentage when it is known.
- **Settings bottom sheets:** single-choice settings, proxy host/port input and the automatic-update exclusions list use a shared Material 3 bottom sheet instead of the previous dialogs. Saved choices and text are preserved, and on Android 13+ the first predictive Back closes the sheet directly, including after rotation. Third-party licenses keeps its existing dialog.
- **Installer choices:** the deprecated Legacy installer is removed. **Session**, **Shizuku** and **Root** remain available, and Session is the default on every device, including MIUI. A stored or imported `LEGACY` value is read as **Session**, so older settings and backups still import.
- **New apps in Explore** shows the apps that first appeared in one of your enabled repositories during the past 30 days, newest first: an app that another repository has carried for years does not come back as new. The carousel moves on by itself, one page every five seconds, with a slow, soft page turn; after the last app page it fades gently back to the first. The page dots expand into a pill and follow both dragging and automatic turns. Touching or dragging the carousel restarts the count. The arrow at the end opens a searchable list grouped by date, up to 50 apps, with a light vibration. The list and the preview use the same filters.
- **App icons** have rounded corners and a themed Android symbol when artwork is missing. The color behind an icon is the same in every screen and matches the icon's main color. Favourites follows the same version and icon choices as unfiltered Explore.
- **Explore:** a filter button opens a menu from the bottom with **Categories**, in 14 groups with an icon (plus Other) instead of more than a hundred names, and **Repositories**. One of each can be combined, also with a search; a second tap or **Reset** removes a choice. Colored icons, check marks and red counters show active choices, and the filters are gone when the app restarts. The list shows the most recently updated apps first; Installed sorts apps by name.
- **App page:** the version, repository and license appear in centered, scrollable chips. Tiles show size, last update and minimum Android version. **Install** and **Update** show the version, and **Uninstall** sits next to them. Screenshots move a page at a time, three per page (two on narrow screens, four in landscape). Anti-features, What's new, **Permissions** and **Source code** have their own cards and buttons. Tapping a version installs exactly that version.
- **Updates:** a badge on the tab with the number of updates, their total size, a card while updates run, and for each app the versions, size, changes and any new permissions. A card lists updates hidden because the signing key changed. Without updates, a **Check for updates** button refreshes the repositories. If Shizuku is the selected installer but is not running or not permitted, an update explains the problem instead of failing silently, and automatic updates are skipped with a notification.
- **Repositories:** the number of enabled repositories and a switch for each one in the list. The default list only keeps maintained repositories, plus a few suggested ones switched off (ByArchitect, Vela Maps and Restoid); on upgrade a removed repository is deleted only where it was not enabled.
- **Repository sync state:** the list shows a badge under each address: green after a successful attempt, red after an error and gray when never synced. The repository page shows **Last sync** and **Last error** (**None** when there is no error). Repository backups use the same format for this state.
- **Download notification:** on Android 16 and later the download can appear as a Live Update, with the percentage in the status bar and on the lock screen. Earlier versions keep the usual progress bar.
- **Automatic updates:** single apps can be kept out of them (switch on the app page, list in **Settings**). With automatic updates on, Updates marks the apps that Android will ask to confirm.
- **OpenStore updates itself:** **Settings → OpenStore** checks GitHub on demand with **Check now**, even when automatic checks are off. Automatic checks are **off by default**; when enabled, they run every 12 hours, every day or every week and ask about battery optimization. A found update shows the version and markdown release notes; from there the APK can be downloaded, verified against the GitHub digest and release signing certificate, and installed only through the usual system confirmation. Failures offer **Retry**, and the pending row clears on return or restart after the app is updated.
- **Fewer settings:** the sort order, the page swiping switch, the custom buttons, the black themes and the ignore signature verification option are gone. Backups that contain them can still be imported.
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

Releases are named `<version>-openstore.<N>`. From [release 27](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.27), GitHub release notes include the changes from the [changelog](CHANGELOG.md) and a link to the full commit comparison. OpenStore is not available on F-Droid.

## Screenshots

Screenshots will be added when the interface is final.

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
