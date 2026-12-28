# Changelog

What changes in the app with each OpenStore release, from release 26. The notes of the earlier releases are on [GitHub](https://github.com/PicciHud/openstore/releases); the changes from Droid-ify, with the affected files, are in [docs/CHANGES.md](docs/CHANGES.md).

To [verify a download](https://github.com/PicciHud/openstore#verify-the-download), use the public signing certificate fingerprint in the README and the APK checksum in the [GitHub release notes](https://github.com/PicciHud/openstore/releases) for that version. The release workflow includes the APK checksum starting with [v0.7.8-openstore.37](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.37).

## Unreleased

## v0.7.8-openstore.40

### Fixed

- OpenStore reads the list of installed apps in the background during startup, so the first screen appears sooner.
- When a list request can be reused, changing theme or rotating the screen no longer reloads it unnecessarily; the New apps carousel and scroll position are preserved. A fresh process or a changed search or filter still loads normally.
- The navigation rail in landscape no longer flashes when switching themes.
- App details open faster: system app detection and launcher lookup now run in the background instead of blocking the interface.
- Repository sync starts and finishes without brief interface pauses: the repository list and update preferences are read in the background.
- Download progress in Updates refreshes smoothly even with many simultaneous downloads.
- The Updates list refreshes once per data change instead of twice.
- OpenStore declares the correct receiver flag for Android 14 and later, preventing a potential crash on package install or removal.
- SHA-256 hash computation is now safe when called from multiple threads at the same time.

## v0.7.8-openstore.39

### New

- OpenStore now uses Nunito throughout the interface, with rounded headings, bold app names and lighter descriptions.

- Search opens in a floating panel. Switch tabs to see matches in each list. Tap × to clear the text or the back arrow to return to your previous position without losing your filters.
- Settings highlights selected options with a check mark and your theme color. Tap anywhere on a row to select it. You can change several automatic update exclusions before closing the list.
- The Settings gear now has an outline. Back arrows have a circular background in Settings, New apps, Repositories and Favourites.

### Fixed

- Some app icons with gradients, including Mindwtr, now fill their rounded corners without a black or white frame.
- New apps cards now pick up soft background colors from icons even when a small, bright detail stands out.
- Long version numbers can wrap without cutting off the Update button.
- The Launch button no longer flashes when you return to OpenStore.
- Landscape screenshots in app details now match the height of portrait screenshots and keep their original proportions.

## v0.7.8-openstore.38

### New

- Installation notifications show the app name. Tap to open a newly installed or updated app directly. Apps without a launcher show a brief confirmation instead.
- Explore filters use distinct pastel icons. The Categories icon now has an outline that matches Repositories, and selected filters use your theme colors, including Material You.
- The bottom bar and side rail use a compass for Explore, a grid for Installed and a download arrow for Updates. Only the selected icon is filled.
- The New apps carousel fades from the last page into the first without a flash. The dots stay visible and the arrow opens the full list only when you use it.
- Floating buttons hide while search is open, even when you switch tabs. Closing search restores the buttons for your current scroll position.

### Fixed

- Swiping back from New apps now previews Explore on devices with predictive Back.
- The sort button in New apps keeps the same size when you switch between newest and oldest first.
- In app details, you can scroll to the last screenshot without the gallery snapping back.
- The bottom bar stays visible during small scrolls when Updates barely exceeds the screen height.
- Switching themes in landscape keeps the selected tab visible without flashing the navigation icons.
- OpenStore waits the full time requested by GitHub before checking again automatically and discards invalid cache identifiers in update responses.
- Restoring settings without a last update check clears the previous date so it cannot delay the next check.
- OpenStore reapplies your automatic update schedule at startup if a frequency change was interrupted.

## v0.7.8-openstore.37

### Fixed

- The download button stays visible when the progress bar appears while updating OpenStore.
- Rotating the screen while a settings panel closes no longer loses a confirmed choice or proxy entry.
- OpenStore now reads your theme in the background during startup and shows the first screen in your chosen colors.
- The Updates screen now loads app details in the background to keep the screen responsive when many updates are available.
- OpenStore now reports an error if it cannot save a settings or repository backup.
- Cancelling or restarting a download keeps the remaining apps in order. Removing a waiting app keeps the current download progress visible.
- With the Session installer, if you press Home during confirmation, tap the notification to reopen the same prompt over the correct app's details. Other apps can continue installing while you decide. Back returns to the list without cycling through earlier notifications.
- OpenStore clears unfinished Session installations after the device restarts. If only OpenStore closed, you can retry an interrupted installation from the app page in one tap. Session reuses verified APKs until the phone restarts, then downloads them again.
- Finishing a download while you browse another app's details no longer opens an installation prompt over that page.
- OpenStore now reads the complete update information from GitHub up to 1 MiB and checks each redirect before following it.

## v0.7.8-openstore.36

### Fixed

- Importing settings or repositories accepts backup files of any type, not only files labeled JSON: some file managers report `.json` files as octet-stream.
- No more crash on Android 13 when reading data passed between screens.
- Cache cleanup keeps the files it does not manage in the app cache folder and no longer fails when a cache entry is not a folder.
- Downloaded APKs are verified off the main thread, removing the pause before the install prompt.
- The Root installer escapes the APK path in its shell command.
- The updates notification now refreshes when an app is installed or uninstalled, instead of keeping a stale count.
- Install notifications now show the app name instead of the package name.
- Self-update: the downloaded APK is rejected when GitHub provides no file digest (fail closed), a failed automatic check no longer fails the background worker silently, and clearing the update screen deletes a partial download.
- Self-update: the update APK is downloaded only over HTTPS from GitHub hosts, and the release metadata answer is read with a size cap.

## v0.7.8-openstore.34

### New

- **Settings bottom sheets:** single-choice settings, proxy host/port input and automatic-update exclusions now open in shared Material 3 bottom sheets instead of dialogs. Saved choices and text are preserved, and on Android 13+ the first predictive Back closes the sheet directly, including after rotation. Third-party licenses keeps its existing dialog.
- **Installer:** the deprecated Legacy installer is removed. **Session** is now the default on every device, including MIUI; **Session**, **Shizuku** and **Root** remain available. Existing `LEGACY` settings and backups are read as **Session**, so older backups still import.

## v0.7.8-openstore.33

### New

- **OpenStore updates itself:** **Settings → OpenStore** adds **Check now**, which works even when automatic checks are off. Automatic checks are **off by default** and offer 12-hour, daily or weekly checks; enabling them asks about battery optimization. A found update shows the version and release notes. From the details page, the APK can be downloaded and verified (GitHub digest, package, version and release signature) before the usual system installer asks for confirmation. Failures offer **Retry**, and the pending row clears on return or restart after the app is updated.

## v0.7.8-openstore.32

### New

- **Predictive back:** on Android 13 and later, the page you are closing follows your finger, revealing the list underneath, and springs back when you cancel the gesture. The toolbar arrow and button navigation work as before.
- The **launcher shortcuts** have new vector icons: a black magnifier for Search and a black update arrow for Updates, on a white circle.
- The color OpenStore paints behind an app icon is now the **same in every screen** (list, app details and New apps) and better matches the icon's main color.

### Fixed

- Launcher shortcuts are written **only when they change** instead of on every app start, which also keeps the debug build from removing LeakCanary's shortcut.

## v0.7.8-openstore.31

### New

- **New apps** page dots now expand into a pill and follow the carousel continuously. Automatic page turns are slower and softer, and returning from the last page to the first uses a gentle fade instead of rewinding through the pages.
- The **Repositories** list shows a sync-status badge under each address: green after a successful sync, red after an error, and gray when the repository has never been synced.
- The repository details page shows **Last sync**, with the date of the latest attempt, and **Last error**, with **None** when there is no error.

### Fixed

- The fast-scrolling handle keeps a stable size while dragging, follows lists with headers and rows of different heights, and eases back to normal on release.
- Fast scrolling in Explore no longer freezes, and the handle is hidden when a list is empty or all its apps fit on the screen.
- Search and scroll-to-top FAB transitions are now fluid in Explore, Installed and New apps, in portrait and landscape; the landscape rail stays fixed.
- Pressing Enter or the keyboard search action returns the active list to its first result; typing alone keeps the current position.

## v0.7.8-openstore.30

### New

- The bottom bar is a little taller; the search button and the scroll-to-top arrow stay fully visible above it.
- **New apps** in Explore moves on by itself: one page every five seconds, and back to the first page after the last one of apps. Touching or dragging the carousel restarts the five seconds, so a page you chose stays as long as you read it. It advances only while the carousel is on screen, and it never opens the full list or an app.
- The arrow at the end of the carousel opens the full list, now up to **50 apps**, with a light vibration. It is there whatever the number of new apps.
- An app counts as new only when it first appeared in one of your enabled repositories during the last 30 days. An app that another repository has carried for years is no longer offered as new because a repository added it again.

### Fixed

- Touching the right edge of a list no longer jumps to that position: only the small handle starts the fast scrolling. The handle gives a light vibration when you take it, widens and takes the accent color while you drag, and goes back to normal when you let go; the back gesture from the edge keeps working.
- The **See all** text next to *New apps* is gone: the full list opens from the arrow at the end of the pages.

## v0.7.8-openstore.29

### New

- Three more repositories are suggested in **Repositories** (the gear menu), switched off until you enable them: **ByArchitect**, **Vela Maps** and **Restoid**. They appear on a new installation and after the update.

### Fixed

- Going back from Settings, Repositories, Favourites or an app page returns to the lists you left: they are no longer rebuilt, so the scroll position, the open tab and your search stay as they were.

## v0.7.8-openstore.28

### New

- Long-press the OpenStore icon to get **Search** and **Updates** shortcuts. Search opens Explore with the search ready to type; Updates opens the Updates tab and checks for new updates.

### Fixed

- The themed app icon (Android 13+) now shows both antennas.
- Updates started from the Updates tab now explain when Shizuku is selected but not running or not permitted, instead of failing without a message. Automatic updates are skipped with a notification in the same case.
- New installations no longer list Brave Browser Beta, Brave Browser Nightly, Cromite, Monerujo, NanoDroid, Netsyms, Total Commander, Wind Project and PeterCxy's F-Droid among the default repositories. On existing installations they are removed only where you had not enabled them.
- The "Ignore signature verification" option has been removed from Settings: Android already refuses updates signed with a different key. Old backups that contain the option still import correctly.

## v0.7.8-openstore.27

### New

- **New apps in Explore.** Browse apps added to repositories in the last 30 days. Tap **See all** to search the full list, grouped by date, or switch between newest and oldest first. Your Explore filters apply to both views.
- **Quick theme switch.** Tap the moon or sun in the top bar to switch between light and dark. Choose **System** in Settings to follow your device again.
- **Explore filters.** Colored category icons, check marks and red counters show your selections. Opening a filter section or switching themes gives a light vibration when touch feedback is enabled.
- App and repository icons now have rounded corners. Missing icons use an Android symbol in your theme colors.
- App names appear in bold. The chips in app details are centered when they fit and scroll sideways when they don’t. Settings have more space between titles and descriptions.

### Fixed

- When several repositories offer the same app, Favourites now shows the same version and icon as unfiltered Explore. The list refreshes after a sync and keeps your saved order.

## v0.7.8-openstore.26

### New

- **Filters in Explore:** a button next to "Recently updated" opens a menu with categories, in 14 groups with icons, and repositories. You can combine one of each, also with a search. Reset removes both. It replaces the two chips.
- **Scroll to top** is now in Installed too.
- **Wavy progress bars** for downloads, installs and repository sync.
- **Check for updates** gives a light vibration.

### Fixed

- In landscape, Explore could not be scrolled from the top.
- The scroll-to-top arrow was sometimes missing after rotating the phone.
- The bottom bar disappeared in Updates when there were no updates.
- A sync of unknown size showed a bar stuck at 0%.
