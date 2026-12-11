<img src="assets/openstore.svg" width="128" height="128" alt="OpenStore icon">

# OpenStore

OpenStore is an Android client for F-Droid repositories, forked from **[Droid-ify](https://github.com/Droid-ify/client)** and maintained by dado. Explore, Installed and Updates are within thumb’s reach in the bottom navigation bar. OpenStore installs alongside **Droid-ify** and can import its settings.

> [!Warning]
> **Free and Open-Source Android is under threat.**
>
> Google will turn Android into a locked-down platform, restricting your essential freedom to install apps of your choice. Make your voice heard
>
> [**Keep Android Open**](https://keepandroidopen.org/).

## 📥 Download

<a href="https://github.com/PicciHud/openstore/releases/latest"><img src="https://raw.githubusercontent.com/vadret/android/master/assets/get-github.png" height="50" alt="Get OpenStore on GitHub"></a>
<a href="https://apps.obtainium.imranr.dev/redirect.html?r=obtainium%3A%2F%2Fadd%2Fhttps%3A%2F%2Fgithub.com%2FPicciHud%2Fopenstore"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="50" alt="Add OpenStore to Obtainium"></a>
<a href="https://tern.munzzyy.dev/add/#url=https://github.com/PicciHud/openstore"><img src="https://tern.munzzyy.dev/badge.png" height="50" alt="Add OpenStore to Tern"></a>

Download the signed APK from GitHub Releases. To track updates with Obtainium or Tern, tap the badge for the app you use on your Android device. You can also paste `https://github.com/PicciHud/openstore` into Obtainium’s **Add App** screen.

## Navigation

- Switch between **Explore**, **Installed** and **Updates** in the bottom bar. Scroll down to hide the bar and up to show it again.
- Tap **Show more** (⋮) for Favourites, Repositories or Settings. Back returns to the selected tab.
- Use the floating search button in Explore or Installed. In Updates, tap **Update all** to install available updates.
- In Explore, tap the up arrow to return to the top of the list.
- Pull down at the top of Explore to refresh repositories. The animated Material 3 Expressive indicator disappears when sync finishes. To fetch fresh indexes for all enabled repositories, open **Repositories** and choose **Force sync repositories** from the toolbar menu.

## Screenshots

<a href="assets/screenshots/launcher.png"><img src="assets/screenshots/launcher.png" width="185" alt="OpenStore icon on the Android home screen"></a>
<a href="assets/screenshots/refresh.png"><img src="assets/screenshots/refresh.png" width="185" alt="Explore syncing repositories with the animated refresh indicator"></a>
<a href="assets/screenshots/search.png"><img src="assets/screenshots/search.png" width="185" alt="Search field and keyboard open in Explore"></a>
<a href="assets/screenshots/menu.png"><img src="assets/screenshots/menu.png" width="185" alt="Show more menu with Favourites, Repositories and Settings"></a>

## Why this fork?

I started OpenStore out of curiosity. I already loved using **Droid-ify** and wanted to try a few small changes on my own phone. Moving the tabs to the bottom made it easier to switch lists with one hand.

If you enjoy OpenStore and would like to give something back, please support **LooKeR**, the developer behind **Droid-ify** who made this fork possible.

<a href="https://buymeacoffee.com/looker"><img src="https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png" height="50" alt="Buy LooKeR a coffee"></a>

I developed OpenStore with help from two AI assistants, Astra and Claude.

## Build from source

With JDK 21 and the Android SDK installed, run:

```sh
git clone --branch custom https://github.com/PicciHud/openstore.git
cd openstore
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Origin, credits and license

OpenStore is a hard fork of **Droid-ify 0.7.8** ([`ff1453ed`](https://github.com/Droid-ify/client/commit/ff1453ed957f3b2382abce9a7eb9a9db8def3a3a)) and no longer follows Droid-ify releases. Development happens on the `custom` branch. Each release is named `<version>-openstore.<N>` and its notes list the changes since the previous OpenStore release. See [Changes from Droid-ify](docs/CHANGES.md) for what OpenStore changed.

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
