# Patches vs upstream (Droid-ify)

Update this file with every change. It is the checklist of what to preserve when resolving rebase conflicts.

## Approved changes

1. Bottom navigation (Explore, Installed, Updates) replaces the top tabs. The bottom overflow menu opens Favourites, Repositories and Settings. Back returns to the selected list. On Android 11 and later, reserve the current bottom inset before laying out the bar.
2. Toolbar keeps app title and sorting; category selector and sync progress stay where applicable. No sync action in the navigation.
3. Search FAB (bottom-end) on Explore and Installed only, opening the existing toolbar search. In Explore, a floating up arrow returns to the first row when the list is scrolled.
4. Scrolling down hides bottom bar and search FAB with animation and releases the space; scrolling up or changing page restores them.
5. Updates: no search FAB. Upstream's conditional "Update all" keeps its original bottom-end position and 16 dp margin.
6. Pull-to-refresh on Explore only, triggering the existing manual sync. A Material 3 Expressive loading indicator follows service activity through completion or failure.
7. Rebrand: name OpenStore, applicationId `com.dado.openstore`, credits, launcher resources based on `assets/openstore.svg` (commit `feat: use the OpenStore launcher icon`).

## Expected behavior and main files

| Area | Expected behavior | Files |
| --- | --- | --- |
| Home | Bottom bar on lists and during home search; selection follows taps, swipes and programmatic page changes. App details keep their own screen. | `ui/tabsFragment/TabsFragment.kt`, `tabs_content.xml` |
| Toolbar | A 24 dp launcher icon beside the home title and sorting. | `ui/tabsFragment/TabsFragment.kt`, `res/drawable/toolbar_app_logo.xml`, `tabs_toolbar.xml` |
| Search and scroll | The search FAB hides on downward scroll. The Explore up arrow stays available until the first row is back at the top. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt`, `ui/tabsFragment/TabsFragment.kt` |
| Updates | No search FAB, even after scrolling; upstream Update all position. | `recycler_view_with_fab.xml`, `ui/appList/AppListFragment.kt` |
| Refresh | Pull-down at top of Explore only. | `ui/appList/AppListFragment.kt`, `ui/tabsFragment/TabsFragment.kt`, `service/SyncService.kt` |

Layout filenames are relative to `app/src/main/res/layout/`. Kotlin paths are relative to `app/src/main/kotlin/com/looker/droidify/`. `TabsFragment` shares upstream selection, search and restore logic: expect conflicts there after upstream changes.

## Files changed for name and applicationId

Commits `feat: rename the app to Openstore` and `feat: rebrand the fork as OpenStore`:

- `app/build.gradle.kts`: applicationId; Kotlin namespace unchanged.
- `app/src/main/res/values/strings.xml`, `app/src/debug/res/values/strings.xml`: visible label (release/debug, all locales).
- `app/src/main/AndroidManifest.xml`, `receivers/CopyErrorReceiver.kt`: copy-error action derived from the variant ID.
- `compose/appList/AppListScreen.kt`, `compose/settings/SettingsScreen.kt`, `di/NetworkModule.kt`: Compose title, credits, export filenames, HTTP user agent.
- `README.md`: fork, maintainer and upstream license.

## Status

- Keep the upstream notification workflow at `.github/workflows/notify.yml.disabled` so OpenStore releases do not trigger upstream notifications or Codeberg publication.

- Completed: all changes above, custom as default branch, sync workflow, signed release, automatic release notes.
- Verified on device: launcher icon, home toolbar icon hidden during search, Droid-ify settings import, README badge in Obtainium, Obtainium update with settings retained.
- For the F-Droid submission and reopening criteria, see [the submission record](FDROID.md).
- Next: wait for the next upstream change; check the upstream base in release notes and the Obtainium update.
