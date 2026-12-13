# Changes from Droid-ify

OpenStore is a hard fork of Droid-ify 0.7.8 plus the Droid-ify development commits up to [`1e1550ba`](https://github.com/Droid-ify/client/commit/1e1550ba5b88a6be3025c732aada6434c5aff227) (2026-10-23). This file records what OpenStore changed and the behavior to preserve. Update it with every functional change.

## Approved changes

| Area | Behavior to preserve | Main files |
| --- | --- | --- |
| Home | Explore, Installed and Updates stay in the bottom bar during browsing and search. Selection follows taps, swipes and programmatic changes. Show more opens Favourites, Repositories and Settings. Back returns to the selected list. App details keep their own screen. On Android 11 and later, reserve the bottom inset before laying out the bar. | `ui/tabsFragment/TabsFragment.kt`, `tabs_content.xml` |
| Toolbar | Show the 24 dp launcher icon beside the title and hide it during search. Keep sorting, the category selector and sync progress where applicable. | `ui/tabsFragment/TabsFragment.kt`, `app/src/main/res/drawable/toolbar_app_logo.xml`, `tabs_toolbar.xml` |
| Search and scroll | The bottom-end search FAB opens toolbar search in Explore and Installed. Scrolling down with a swipe or the fast scroller animates the bar and FAB out of view and releases their space. Scrolling up or changing pages restores them. In Explore, the up arrow returns to the first row and disappears at the top. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt`, `ui/tabsFragment/TabsFragment.kt`, `widget/RecyclerFastScroller.kt` |
| Updates | Omit the search FAB. Keep upstream’s conditional Update all action at the bottom end with its 16 dp margin. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt` |
| Refresh | Pull down at the top of Explore to trigger manual sync. While the service is connecting, queue one request from the gesture or accessibility action. The activity retains it across navigation and restores an undelivered request from saved state. AndroidX shows drag feedback. A separate Material 3 Expressive indicator covers the wait and the sync, and clears on completion or binding failure. Keep the sync action out of the navigation. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt`, `ui/tabsFragment/TabsFragment.kt`, `MainActivity.kt`, `service/ManualRefreshViewModel.kt`, `service/Connection.kt`, `service/SyncService.kt` |
| Force sync | The Repositories toolbar menu restores upstream's force-sync command. Clear the RB log timestamp and the repository index validators (read and reset in one database transaction) before requesting a forced sync of enabled repositories. The download statistics keep their timestamp, so only the monthly files since the last download are fetched. If the sync service cannot be bound, the binding is released and a warning is logged. | `ui/repository/RepositoriesFragment.kt`, `Droidify.kt`, `database/Database.kt`, `service/SyncService.kt` |
| Theme | The View themes derive from the Material 3 Expressive themes of Material Components (component shapes, motion and sizes), with OpenStore's own colors, dynamic color on Android 12 and later, and the five theme choices unchanged. Settings (Compose) follow AMOLED as the View themes do: black background with static colors, black background and surfaces with dynamic colors. | `app/src/main/res/values/styles.xml`, `app/src/main/res/values*/base_theme.xml`, `compose/theme/Theme.kt`, `ui/settings/SettingsFragment.kt` |
| Title font | Toolbar titles, the app name in app details and the Compose display, headline and large title styles use one static instance of Roboto Flex (width 118, weight 800, optical size 36), reduced to Latin, Greek and Cyrillic, about 73 KB. It looks the same on every Android version; other scripts fall back to the system font. `tools/make_title_font.py` rebuilds it from the upstream release. Its OFL notice is in the third-party notices. | `app/src/main/res/font/roboto_flex_title.ttf`, `tools/make_title_font.py`, `app/src/main/res/values/styles.xml`, `compose/theme/Type.kt`, `app/src/main/res/raw/third_party_notices.txt` |

### Fixes from the 2026 code review

| Area | Behavior to preserve | Main files |
| --- | --- | --- |
| Sync cancellation | Cancelling or replacing a sync never blocks the main thread. The updater stops cooperatively through its coroutine job. The temporary tables are committed only if the repository is still enabled and not deleted, checked inside the commit transaction. Otherwise they are dropped, so a repository disabled or deleted during its sync stays that way and gets no products. | `service/SyncService.kt`, `index/RepositoryUpdater.kt`, `database/Database.kt` |
| Install requests | An install request that reaches `MainActivity` is accepted only for an APK file name that the database lists as a release of that package. Other requests are logged and ignored. | `MainActivity.kt`, `utility/common/cache/Cache.kt`, `database/Database.kt` |
| APK signer | A downloaded APK is accepted only if it has a single signer whose certificate hash, or an earlier certificate in its key rotation lineage (Android 9 and later), matches the signer that the repository index declares. If the index declares no signer, any single signer is accepted. | `service/ReleaseFileValidator.kt`, `utility/common/extension/PackageInfo.kt` |
| Proxy | An HTTP or SOCKS proxy with a blank host or a port outside 1-65535 blocks every request of the shared HTTP client (indexes, APKs, images, statistics) instead of connecting directly. Settings reject out-of-range ports. | `di/NetworkModule.kt`, `compose/settings/SettingsViewModel.kt` |
| Backup | The repository database (`droidify`, which holds repository credentials) and the legacy Room database `droidify_room` are excluded from cloud backup. Settings, product preferences and other files stay in it. Device-to-device transfer keeps the repository database on Android 9 and later. Android 8.1 and earlier never back it up. After a cloud restore, repositories return to the defaults: use repository export and import to move custom repositories. | `AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml-v28/backup_rules.xml` |
| Sync metrics | Debug builds log per-repository sync phases (download, lock wait, parse, merge, commit) under the `SyncMetrics` tag and add trace sections on Android 10 and later. Release builds log nothing. | `index/SyncMetrics.kt`, `index/RepositoryUpdater.kt`, `service/SyncService.kt` |
| Updates for multi-signer apps | The stored signer list of a product is `.a.b.`, so the updates query matches every signer. Rows written in the old `.a, .b.` format are rewritten at the repository's next index change, or at once by Force sync. No database version change. | `database/Database.kt` |
| Downloads and installs | A package is released from the install queue even when its item is skipped. A validated APK that cannot be moved into the release cache (rename, then copy and delete) reports an error instead of a success. A session installer that fails while writing or committing abandons its session. A cancelled download stops at the next chunk. | `installer/InstallManager.kt`, `service/DownloadService.kt`, `installer/installers/session/SessionInstaller.kt`, `network/OkHttpDownloader.kt` |
| Bad links and imports | A malformed view link shows "Can't open link" instead of crashing. A malformed settings or repository import file shows a snackbar. Cancelling the import file picker shows nothing. | `MainActivity.kt`, `compose/settings/SettingsScreen.kt`, `compose/settings/SettingsViewModel.kt`, `database/RepositoryExporter.kt` |
| Shizuku | The app page checks and requests the Shizuku permission from a coroutine, never blocking the main thread, and removes its result listener after the first answer. | `ui/appDetail/AppDetailFragment.kt`, `ui/appDetail/AppDetailViewModel.kt`, `installer/installers/InstallerPermission.kt` |
| Index revalidation | The stored ETag is sent as `If-None-Match`, so an unchanged index returns HTTP 304. | `network/header/Headers.kt` |
| Sync service | The sync queue, the current task and the started state change only on the main thread. The periodic job subscribes to the end of the sync before starting it. Settings are read inside the sync coroutines, and the HTTP client reads the proxy lazily, never with `runBlocking` on the main thread. Sync progress reaches the UI at most every 100 ms, plus at every stage change. The index `JarFile` is closed after use. | `service/SyncService.kt`, `service/ProgressThrottle.kt`, `di/NetworkModule.kt`, `index/RepositoryUpdater.kt` |
| Search | The query runs 300 ms after the last key; clearing the search or pressing Enter applies at once. Typed `%` and `_` are literal. From 3 characters, name, summary and package name are matched in memory ignoring case, accents and punctuation ("fdroid" finds "F-Droid"), with one typo tolerated (two from 8 characters). The description is matched exactly, with the lowest rank, and only from 3 characters. The in-memory index is built on the first search and dropped when products change. Debug builds log query times under the `SearchMetrics` tag, never the search text. | `ui/tabsFragment/TabsFragment.kt`, `utility/common/Debouncer.kt`, `database/Database.kt`, `database/FuzzySearch.kt`, `database/SearchMetrics.kt` |
| Custom buttons | `{{package_name}}` is URL-encoded like the other placeholders. | `datastore/model/CustomButton.kt` |
| Settings | The battery optimisation banner updates each time Settings resumes, so it disappears on return from the system dialog. **Credits → Third-party licenses** shows the notices of the bundled libraries from `res/raw/third_party_notices.txt`. Update that file when a dependency is added, removed or changes license. | `compose/settings/SettingsScreen.kt`, `compose/settings/components/LicensesDialog.kt`, `app/src/main/res/raw/third_party_notices.txt` |
| Bottom bar animation | Hiding and showing the bottom bar slide it with `translationY`. Its space is released at the end of the slide out and taken back before the slide in, so the tab content is laid out once per animation, not every frame. | `ui/tabsFragment/TabsFragment.kt` |
| Removed code | The unreachable Compose screens (all but Settings), the Room database, the v2 sync stack and their dependencies are removed. At start-up the app deletes the leftover `droidify_room` database and the `encryption_secret_key` preference, only if the key is present. The `droidify` database and other preferences are untouched. | `database/LegacyRoomCleanup.kt`, `Droidify.kt` |
| Minimum Android | Android 7.0 (API 24) or later, from the first release after the 2026 code review. Compose 1.13, which brings the stable Material 3 1.5.0 used by Settings, requires API 24. Android 6.0 devices keep the last earlier release, without further updates. | `app/build.gradle.kts`, `gradle/libs.versions.toml` |

Layout filenames are relative to `app/src/main/res/layout/`. Kotlin paths are relative to `app/src/main/kotlin/com/looker/droidify/`. `TabsFragment` keeps the Droid-ify selection, search and restore logic.

## Files changed for name and applicationId

OpenStore uses `com.dado.openstore` and launcher artwork from `assets/openstore.svg` (`feat: use the OpenStore launcher icon`).

- `metadata/en-US/images/icon.png`: F-Droid catalog icon, copied from `app/src/main/res/mipmap-xxhdpi/ic_launcher.png`.
- `app/src/main/res/drawable/tv_banner.xml`: Android TV launcher banner with the OpenStore launcher artwork and name on the launcher background.

Commits `feat: rename the app to Openstore` and `feat: rebrand the fork as OpenStore`:

- `app/build.gradle.kts`: applicationId; Kotlin namespace unchanged.
- `app/src/main/res/values/strings.xml`, `app/src/debug/res/values/strings.xml`: visible label (release/debug, all locales).
- `app/src/main/AndroidManifest.xml`, `receivers/CopyErrorReceiver.kt`: copy-error action derived from the variant ID.
- `compose/appList/AppListScreen.kt`, `compose/settings/SettingsScreen.kt`, `di/NetworkModule.kt`: Compose title, credits, export filenames, HTTP user agent.
- `README.md`: fork, maintainer and upstream license.

## Release checks

The release workflow builds the dispatch commit or the pushed tag's commit on `custom`. After a release, check the commit list in its notes and verify that updates through Obtainium and Tern retain settings. For submission status, see the [F-Droid record](FDROID.md).

## Review closed on 2026-12-08

This review predates the hard fork, when releases followed the upstream sync.

Seven findings were fixed. The maintainer accepted automatic signing of APKs built from synced upstream code.

- The maintainer confirmed a successful GitHub build and successful updates through Obtainium and Tern. On device, the maintainer also confirmed that forcing a repository sync refreshed the app list and that dragging the fast scroller hid the bottom bar on descent and restored it as soon as the list scrolled back up.
- Local workflow simulations covered a new stable tag without an OpenStore release and a stale publication retry. The new stable passed the version check, and retrying build 12 after build 13 was published left build 13 marked latest.
- The certificate check accepted the historical OpenStore release APK and rejected a valid debug signature. The queued refresh passed code review and a debug build. The Android TV banner was checked in a rendered preview and passed a debug build.
