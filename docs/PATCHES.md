# Patches vs upstream (Droid-ify)

Update this file with every change. It is the checklist of what to preserve when resolving rebase conflicts.

## Approved changes

| Area | Behavior to preserve | Main files |
| --- | --- | --- |
| Home | Explore, Installed and Updates stay in the bottom bar during browsing and search. Selection follows taps, swipes and programmatic changes. Show more opens Favourites, Repositories and Settings. Back returns to the selected list. App details keep their own screen. On Android 11 and later, reserve the bottom inset before laying out the bar. | `ui/tabsFragment/TabsFragment.kt`, `tabs_content.xml` |
| Toolbar | Show the 24 dp launcher icon beside the title and hide it during search. Keep sorting, the category selector and sync progress where applicable. | `ui/tabsFragment/TabsFragment.kt`, `app/src/main/res/drawable/toolbar_app_logo.xml`, `tabs_toolbar.xml` |
| Search and scroll | The bottom-end search FAB opens toolbar search in Explore and Installed. Scrolling down with a swipe or the fast scroller animates the bar and FAB out of view and releases their space. Scrolling up or changing pages restores them. In Explore, the up arrow returns to the first row and disappears at the top. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt`, `ui/tabsFragment/TabsFragment.kt`, `widget/RecyclerFastScroller.kt` |
| Updates | Omit the search FAB. Keep upstream’s conditional Update all action at the bottom end with its 16 dp margin. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt` |
| Refresh | Pull down at the top of Explore to trigger manual sync. While the service is connecting, queue one request from the gesture or accessibility action. The activity retains it across navigation and restores an undelivered request from saved state. AndroidX shows drag feedback. A separate Material 3 Expressive indicator covers the wait and the sync, and clears on completion or binding failure. Keep the sync action out of the navigation. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt`, `ui/tabsFragment/TabsFragment.kt`, `MainActivity.kt`, `service/ManualRefreshViewModel.kt`, `service/Connection.kt`, `service/SyncService.kt` |
| Force sync | The Repositories toolbar menu restores upstream's force-sync command. Clear the RB log and download statistics timestamps and the repository index validators (read and reset in one database transaction) before requesting a forced sync of enabled repositories. | `ui/repository/RepositoriesFragment.kt`, `Droidify.kt`, `database/Database.kt`, `service/SyncService.kt` |

Layout filenames are relative to `app/src/main/res/layout/`. Kotlin paths are relative to `app/src/main/kotlin/com/looker/droidify/`. `TabsFragment` shares upstream selection, search and restore logic: expect conflicts there after upstream changes.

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

Before uploading release inputs, CI launches a test-signed copy of the release APK on a fresh offline Android 11 emulator. It checks the three bottom tabs in Explore, taps Updates and waits for the Updates-specific empty list message. On a populated debug device the test also accepts the Updates-only Update all button. The debug launcher lookup excludes the LeakCanary shortcut. Failure blocks signing and publication.

The release workflow pins the source to the dispatch commit or the commit recorded after sync. After a release, check the upstream base in its notes and verify that updates through Obtainium and Tern retain settings. For submission status, see the [F-Droid record](FDROID.md).

## Review closed on 2026-12-08

Seven findings were fixed. Dado accepted automatic signing of APKs built from synced upstream code.

- Dado confirmed a successful GitHub build and successful updates through Obtainium and Tern. On device, he also confirmed that forcing a repository sync refreshed the app list and that dragging the fast scroller hid the bottom bar on descent and restored it as soon as he scrolled back up.
- Local workflow simulations covered a new stable tag without an OpenStore release and a stale publication retry. The new stable passed the version check, and retrying build 12 after build 13 was published left build 13 marked latest.
- The certificate check accepted the historical OpenStore release APK and rejected a valid debug signature. The queued refresh passed code review and a debug build. The Android TV banner was checked in a rendered preview and passed a debug build.
