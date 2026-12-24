# OpenStore maintenance guide

OpenStore is the maintainer's hard fork of Droid-ify (Android client for F-Droid repositories), started from Droid-ify 0.7.8 plus development commits up to `1e1550ba` (2026-10-23). It no longer syncs with upstream. Goal: keep settings compatibility with Droid-ify, with bottom navigation for one-handed use.

- [Changes from Droid-ify](docs/CHANGES.md) records the functional changes, expected behavior and affected files.
- [Release signing](docs/SIGNING.md) documents the maintainer’s key setup.
- [Work notes](docs/NOTES.md) record the state of the ongoing review and the next step.

## Working with the maintainer

- Explain each step briefly in Italian (the maintainer is a first-time Android developer). Repository code, comments, docs and commit messages are in English.
- Work in small, independently testable steps. After each step report: files changed, verification result, next step. Wait for "avanti" before the next one.
- Always work on a dedicated `feature/` branch created from `custom`, never directly on `custom`. Merge it back only at the end, when every step is verified, and delete it after the merge.
- A functional step is committed only after a successful debug build **and** the device checks on the maintainer's phone. Guide him through those checks one at a time, each with its expected result, and distinguish his device results from your own checks.
- Update the affected docs (`CHANGELOG.md`, `docs/CHANGES.md`, `docs/NOTES.md`, this file) on the same dedicated branch, before the merge.
- If a material requirement is ambiguous, ask ONE focused question.
- Do not run local builds or delete files yourself: give the maintainer the exact command and wait for the result.
- Every step that needs the maintainer's action must include the complete commands, ready to paste, one block at a time from `cd ~/git/openstore` onward, each followed by its expected output. Never reference commands from an earlier message or leave out a step. Distinguish device tests reported by the maintainer from checks you performed.
- Keep personal data out of tracked files: refer to "the maintainer", and never write names, e-mail addresses, home paths, device models or host names in docs, tests, fixtures or logs. The application ID `com.dado.openstore` and the repository URL are identity and stay as they are.
- One focused Conventional Commit per working step. For functional changes, wait for a successful debug build before committing.
- Ask for explicit confirmation before file deletions and destructive Git operations (hard reset, force push). Push only on explicit instruction.
- Preserve unrelated work. No incidental refactors, dependency upgrades or package renames.
- Keep builds reproducible from source and credentials out of the repo.
- The repository is public. Keep security review findings that are not yet fixed out of commits, docs and issues: they stay in the private, untracked report `REVIEW-PRIVATE.md` in the project root. That file, `measure/` and `*.log` are excluded through `.git/info/exclude`, not `.gitignore`.
- At the end of every task, update the docs that the change affects: `README.md` (user-visible behavior), `CHANGELOG.md` (what users notice, see CI/CD), `docs/CHANGES.md` (fork changes), `docs/NOTES.md` (work state, verification and next commands), `docs/FDROID.md` (submission status), and this file (commands, rules, Code map paths).

## License and dependencies

- The project is free software under the GPL v3 license inherited from upstream (GPL-3.0-or-later). Never change or weaken it. Keep LICENSE, copyright notices and the original credits in the README and app settings.
- Use only free/open-source code and libraries with licenses compatible with GPL v3 (e.g. Apache-2.0, MIT, BSD, LGPL, GPL). Do NOT add proprietary or closed-source components: no Google Play Services or Firebase, no proprietary SDKs, analytics, ads or crash reporters, no new proprietary binaries.
- Before adding or upgrading any dependency, state its license and ask the maintainer. Prefer no new dependency.
- When a bundled library is added, removed or changes license, update `app/src/main/res/raw/third_party_notices.txt` (shown in Settings → Credits → Third-party licenses): list entry, full license text and the copyright lines that MIT and BSD require. `ThirdPartyNoticesTest` checks the texts. Debug-only libraries are not listed.
- JitPack is limited to the groups listed in `settings.gradle.kts` (`exclusiveContent`). A new JitPack dependency needs its group added there, with the maintainer's approval.
- Dependabot (`.github/dependabot.yml`) opens weekly update PRs for Gradle and GitHub Actions on `custom`. The maintainer reviews and merges them. Updated actions keep the full commit SHA pin and its tag comment.
- Do not copy code from sources with an incompatible or unknown license.
- Everything must build from source with free tools.

## Build

Run from the project root (the maintainer runs them):

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Checks before every commit of a code change:

```sh
./gradlew testDebugUnitTest lintDebug installDebug
```

`installDebug` builds the debug APK and installs it on the connected phone. While fixing a failure, run only the affected test class with `--tests '*ClassName'`. Add `--rerun` only to check a test for flakiness: Gradle already reruns tests when the code changes. If Gradle reports "Failed to load cache entry" after an interrupted build, run `./gradlew --stop` and delete `~/.gradle/caches/build-cache-1`.

Tests of the legacy database (`app/src/test/kotlin/com/looker/droidify/database/`) run under Robolectric with a plain `Application` (`app/src/test/resources/robolectric.properties`), so `Droidify.onCreate` and its background work never run in unit tests. Use `initLegacyDatabase()` (a fresh database per test) and `putTestRepository()` from `LegacyDbFixtures.kt`.

Toolchain versions: see `app/build.gradle.kts`, `gradle/libs.versions.toml` and the Gradle wrapper. minSdk is 24 (Android 7.0): Compose 1.13 requires it. Compose libraries take their versions from the Compose BOM; do not pin them one by one.

Debug uses `.debug` suffix and its own data, and includes LeakCanary. Use the signed GitHub release for update tests with Obtainium and Tern. To reproduce the unsigned CI APK, run `./gradlew assembleRelease -PopenstoreBuildNumber=N` (replace N with the integer run number from the release notes).

## Identity

- Display name: **OpenStore**. Release applicationId: `com.dado.openstore` (debug: `.debug`). Installs alongside Droid-ify.
- Keep the Android TV banner in `app/src/main/res/drawable/tv_banner.xml` aligned with the OpenStore launcher artwork.
- Kotlin namespace, class names and imports stay under `com.looker.droidify`. Never rename the package.
- App-specific provider authorities and the private copy-error intent action derive from the applicationId. Preserve Droid-ify deep links, OEM repo directories, database formats and backup import.
- Credits name the maintainer and acknowledge Droid-ify and FoxyDroid.
- README badge: keep the percent-encoding of the nested `r` URL (decoded: `obtainium://add/https://github.com/PicciHud/openstore`).
- For any identity change, list every file touched.

## Branches

- Repository and release source: `https://github.com/PicciHud/openstore`. `custom` is the default branch, the release source and the only permanent branch: never commit directly on it, work on a dedicated `feature/` branch created from it, merge back only when everything is verified, and delete that branch after the merge.
- Droid-ify (`https://github.com/Droid-ify/client`, mirror of Codeberg) is the historical base. The fork no longer syncs with it.

## Android architecture

Kotlin, Views/XML with View Binding and Material 3 Expressive styles, Compose only in Settings. `MainActivity` manages the Fragment stack; `TabsFragment` hosts the ViewPager2 and child `AppListFragment`s, with a bottom bar in portrait and a navigation rail in landscape (`layout-land/tabs_content.xml`). Preserve the pager, swiping between tabs, list position, search state, back navigation and notification entry into Updates.

After UI changes check: light/dark, portrait/landscape, narrow screens, gesture navigation, insets, keyboard. Use a scrollable catalog: FAB clears the bar, last row reachable, active list preserved after scrolling or returning from details. For sync changes test a successful refresh and an offline failure.

## Code map

Kotlin paths below are relative to `app/src/main/kotlin/com/looker/droidify/`. The home layouts are under `app/src/main/res/layout/`.

- The home toolbar shows the launcher icon and the name of the current tab (`updateTitle` in `TabsFragment.kt`); search hides both. Navigation and toolbar search use `MainActivity.kt` and `ui/tabsFragment/TabsFragment.kt`. The gear in the home toolbar opens `ui/tabsFragment/HomeMenuSheet.kt` (Favourites, Repositories, Settings).
- `ui/PageStack.kt` stacks the screens: the tabs are added once and hidden under the page that covers them, which is rebuilt from its saved state. `MainActivity.kt` keeps the intent handling, the Back callback and the toolbar arrow (`pages.canGoBack`); `TabsFragment` turns its own Back callback and the updates notification blocker off while it is hidden. A predictive back gesture makes the top page follow the finger through `ui/PagePopGesture.kt` (`PagePopMotion` is the pure mapping, with `PagePopMotionTest`): the page slides and shrinks, `PageStack.revealHomeForPreview` shows the tabs under one page for the gesture, the commit closes with the same motion and a cancel springs back and hides the tabs again. The tabs take Back only while they are visible and no page is on top (`MainActivity.hasPageOnTop`), and `MainActivity` makes them re-evaluate after every page change: a preview can close a page without a hidden change. Below Android 13, or with button navigation, nothing changes.
- Launcher shortcuts (long press on the app icon: Search and Updates) are published once per process by `utility/LauncherShortcuts.kt`, in the background and only when the live shortcuts differ: ids, labels, intents and an icon marker carried in the shortcut categories. Only the app's own ids are replaced, so the LeakCanary shortcut of a debug build survives; bump the marker when the artwork changes. `MainActivity.kt` handles `ACTION_SEARCH` (selects Explore, opens an empty search) and `ACTION_UPDATES` (closes the search; with `EXTRA_CHECK_UPDATES`, only from the shortcut, starts a manual sync). Shortcut icons are the vector resources `ic_shortcut_search`/`ic_shortcut_updates` with explicit colors: the launcher cannot resolve theme attributes, so no bitmap is drawn.
- Themes are System, Light and Dark. `datastore/model/Theme.kt` reads the removed black themes of older settings and backups as Dark and System; keep that mapping.
- The home toolbar uses `widget/ThemeToggle.kt` and `toolbar_theme_button.xml`. The shortcut reads the applied theme and writes the opposite explicit choice through `TabsViewModel` to the same preference as Settings. Hide it together with the gear during search.
- Explore, Installed and New apps share the search FAB and scroll-to-top button in `ui/appList/ListControls.kt` and `ui/appList/ListFabController.kt`. The controller keeps hidden FABs `INVISIBLE`, not `GONE`, animates only alpha, scale and `translationY` when state changes, coalesces scroll callbacks and compensates container-bottom changes without a layout pass per frame. The arrow and explicit search submit share `scrollListToTop()`; typing alone keeps the list position. List scrolling and pull-to-refresh in the tabs use `ui/appList/AppListFragment.kt`. `hidesNavigation` there keeps the bottom bar visible at the top and in empty lists.
- In `layout-land/tabs_content.xml` keep `baselineAligned="false"`, and keep hidden FABs `invisible`, not `gone`: both avoid layout problems that only show in landscape or after a rotation (`TabsContentLayoutTest`, `ScrollToTopLayoutTest`, `ListFabStateTest`). The rail never hides, but `TabsFragment.setNavigationHidden` updates the FABs before returning for a `NavigationRailView`, so their scroll behavior matches portrait.
- Fast-scroller gestures in `widget/RecyclerFastScroller.kt` report their direction to the active app list, and start only for a drag that begins on the handle: a touch on the edge belongs to the list, and the back gesture keeps working. The press gives one tick. Geometry is item-based and frozen per visible session; dragging uses `LinearLayoutManager.scrollToPositionWithOffset` with a small in-row offset, never a uniform `itemHeight` or a long `scrollBy` pixel chain. The pressed handle stays fixed at 12dp with the accent color; release or cancel crossfades it to 8dp and the outline color in 150 ms (`drawable/scrollbar_thumb.xml`). `ui/appList/ListControls.kt` passes each list's `hasApps` state: the handle is drawn only when apps overflow the viewport, and empty or short lists clear stale geometry immediately. Keep `FastScrollerHandleTest` and `FastScrollerGeometryTest` aligned when changing this.
- Repository sync runs in `service/SyncService.kt`. `service/ManualRefreshViewModel.kt` owns the pending manual request for `MainActivity.kt`.
- The force-sync command in `ui/repository/RepositoriesFragment.kt` calls `Droidify.kt` to reset the privacy data timestamps before forcing a repository sync.
- Repository sync state is stored in `model/Repository.kt` as `lastSync` and `lastError`, serialized by `utility/serialization/RepositorySerialization.kt`. Older JSON and backups default `lastSync` to 0 and `lastError` to an empty string; repository export/import uses the same serializer, existing repositories keep their current `lastSync` and `lastError` on import, and a newly imported repository can carry the file values. `index/RepositoryUpdater.kt` reports each completed attempt through `index/RepositorySyncState.kt`. For enabled, non-deleted rows, success (including HTTP 304) clears the error, an error stores a message, and cancellation writes nothing. `Database.RepositoryAdapter.recordSyncResult` performs that update in a transaction, preserving newer index metadata; no `DB_LEGACY_VERSION` bump is needed for these fields. `ui/repository/RepositoryStateFormatter.kt` formats the state. `ui/repository/RepositoriesAdapter.kt` shows the badge under the address (green success, red error, gray never synced), and `ui/repository/RepositoryFragment.kt` shows Last sync and Last error. `colorSyncSuccess` in `app/src/main/res/values/attrs.xml` and the Light/Dark styles keeps success green independently of the dynamic accent. Keep `RepositorySerializationTest`, `RepositorySyncStateTest`, `RepositoryStateFormatterTest` and `RepositorySyncColorTest` aligned when changing this.
- The filter of Explore (`model/ProductFilter.kt`: one category group and one repository) is in memory only, in `ui/tabsFragment/ExploreFilterViewModel.kt`, scoped to the activity. The button in the list header opens `ui/tabsFragment/FilterSheet.kt`. Opening a section uses `performTickFeedback()`. Keep the immediate, single choice per section and the paired colors in `ui/tabsFragment/FilterColors.kt`. `model/CategoryGroup.kt` maps the category names of the repositories to the groups and their icons: add new category names there; the unlisted ones are in Other. Use `CategoryGroup.iconResId` in every category picker. The toolbar gear and Explore globe have separate artwork.
- The hiding bottom bar is in `ui/tabsFragment/TabsFragment.kt`; `tabs_toolbar.xml` holds only the sync progress. The bar keeps 4dp above and below its items in `layout/tabs_content.xml` (88dp in total): keep the two paddings equal, so icons and labels stay centered, and check that the search button, the scroll-to-top arrow and the last row of a list are still fully visible.
- Progress bars use the style `Widget.OpenStore.WavyProgress` and `showProgress` in `widget/ProgressIndicators.kt` (null for an unknown percentage).
- New apps in Explore uses `ui/appList/NewAppsRail.kt` and `NewAppsPager.kt` in the same header as the filter. `Database.ProductAdapter.newApps` dates an app by its first appearance in any enabled repository (`MIN` of `product.added`, zeros ignored) inside the last 30 days; the same expression orders the rows, and the joined column needs `CAST(? AS INTEGER)` because it carries no type affinity. The last slot fills the preview space and holds the arrow, which the header no longer repeats as "See all": a tap or a forward drag that ends on its page opens the full list with one tick. Limit the rail to 10 packages and keep the full list in `ui/appList/NewAppsFragment.kt` to the newest 50. The rail advances by itself one page every 5 seconds and never onto the arrow's page; a drag or a fling restarts the countdown, and the timer runs only while the rail is at least half on screen, in a started lifecycle, with two pages of apps, bound to the attachment of its view. `ui/appList/ExpandingDotsIndicator.kt` draws the dots on canvas: the active page is an 18dp pill, the others are 6dp circles with alpha 0.32, and the continuous LTR/RTL rail position drives the expansion without layout passes. Automatic turns take 900ms with a soft start and end; the wrap from the last app page to the first uses a 500ms fade-through, never a rewind, and a touch, data bind or detached header cancels it. Manual drag and fling keep the snap helper's timing. Keep `NewAppsPagesTest` and `ExpandingDotsIndicatorTest` aligned when changing this. `TabsFragment` hosts New apps over the pager, sharing the toolbar, filters and bottom navigation. Keep its search local and group the rows by local calendar day in `ui/appList/NewAppsAdapter.kt`.
- Use `loadAppIcon` and `loadRepositoryIcon` in `utility/common/extension/AppIcon.kt` with `Shape.CatalogIcon`. Coil runs `widget/CatalogIconTransformation.kt` for downloaded artwork: every color is measured on a canonical 128px probe of the source, so the same icon yields the same colors at any requested size (list, detail, New apps); the fill behind a logo is the representative color (the chromatic content wins over a flat backdrop, with a guard against tiny details), and `catalogColor` shares the same mapping on the rendered tile. Keep `CatalogIconTest` aligned when changing this. Keep `sameIconSource` aligned with the URL and authentication used for icon requests. The themed fallback is `app/src/main/res/drawable/ic_app_fallback.xml`, from `assets/android-icon.svg`.
- Favourites uses `Database.ProductAdapter.getFavouritesStream` and `ui/favourites/FavouritesViewModel.kt`. Keep the saved package order and the same product selection as unfiltered Explore (`FavouritesQueryTest`).
- List rows are segmented by `widget/Segments.kt`. Explore and Installed have `ui/appList/ListHeaderAdapter.kt` (the name of the fixed order set by `AppListFragment.Source` and, in Explore, the filter button); Updates has `ui/appList/UpdatesHeaderAdapter.kt` (summary, updates in progress, updates hidden by a signer change) and, without updates, the empty state `updates_empty.xml` with the Check for updates button. An Updates row shows `ui/appList/UpdateInfo.kt`: versions, size, changes, new permissions, and Manual or Asks to confirm.
- `installer/installers/session/SilentUpdate.kt` holds the rules under which Android installs an update without confirmation; update them when a new Android version changes the target SDK requirement.
- Per-app choices (ignore updates, ignore a version, skip in automatic updates) are JSON in SharedPreferences: `content/ProductPreferences.kt`, `model/ProductPreference.kt`. New fields need a default so older saved values still read.
- App details: `ui/appDetail/AppDetailAdapter.kt` (header with `widget/ScallopDrawable.kt`, chips and tiles, action buttons, cards for anti-features, changes and quick links) and `ui/appDetail/AppDetailFragment.kt`.
- Settings and credits live in `compose/settings/SettingsScreen.kt`. It is the only Compose screen. Its sections are `settingsGroup` blocks (`compose/settings/components/SettingsGroup.kt`), segmented like the lists. The third-party licenses dialog is `compose/settings/components/LicensesDialog.kt`; the list of apps skipped in automatic updates is `compose/settings/components/AutoUpdateExclusionsItem.kt`.
- Search: `database/Database.kt` builds the queries, `database/FuzzySearch.kt` ranks name, summary and package name from 3 characters (its index is built once, when the search opens, and each query is ranked once for all lists), and `database/SearchMetrics.kt` logs the time of every list query in debug builds (logcat tag `SearchMetrics`). `TabsFragment` returns the active list to the top only on explicit submit (Enter or the keyboard search action), through the shared `ListFabController.scrollListToTop()`; ordinary typing preserves the position.
- The app's only database is the SQLiteOpenHelper database `droidify` (`database/Database.kt`). `database/LegacyRoomCleanup.kt` deletes the leftover Room database `droidify_room` at start-up. A default repository that must also reach existing installations goes in `Repository.newRepos()`, never in both lists (a new installation stores `defaultRepositories + newRepos()`, so an address in both is stored twice), and `DB_LEGACY_VERSION` is raised so `DatabaseHelper.onUpgrade` applies it; an address the user already has is left untouched.
- `index/RepositoryUpdater.kt` downloads and parses an index into temporary tables. `Database.UpdaterAdapter.finishTemporary` commits them only for an enabled, non-deleted repository. `index/SyncMetrics.kt` logs sync timings in debug builds (logcat tag `SyncMetrics`).
- `service/DownloadService.kt` downloads APKs one at a time under a foreground notification, a Live Update with `ProgressStyle` on Android 16 and later. `service/ReadyDownloads.kt` announces a finished download and hands it to the installer once.
- `service/ReleaseFileValidator.kt` checks a downloaded APK (hash, package name, version, signer, permissions) before installation.
- `di/NetworkModule.kt` builds the shared HTTP client and its proxy. An invalid proxy blocks all requests.
- Themes: View styles in `app/src/main/res/values/styles.xml` (Material 3 Expressive parents), Compose theme in `compose/theme/`. Toolbar titles use `app/src/main/res/font/roboto_flex_title.ttf`, rebuilt with `tools/make_title_font.py`. App names use the bold system styles in `app/src/main/res/values/typography.xml`.
- Self-update (OpenStore's own updates, separate from repository apps): `service/SelfUpdateChecker.kt` fetches the latest GitHub release with a conditional ETag request; `model/SelfUpdateRelease.kt` parses it (tag `v<base>-openstore.<N>` → versionCode `1_000_000 + N`, APK asset, SHA-256 digest); `service/SelfUpdateManager.kt` runs one check end to end and persists the ETag, last check time and pending release in Settings (`selfUpdateEnabled`, `selfUpdateInterval`, `lastSelfUpdateCheck`, `selfUpdateEtag`, `selfUpdatePendingRelease`); `work/SelfUpdateWorker.kt` is the periodic worker, scheduled from `Droidify.kt` only while enabled, with a network constraint and an enabled re-check inside. The Settings section lives in `compose/settings/SettingsScreen.kt`; the detail page is `ui/selfUpdate/SelfUpdateFragment.kt` with `ui/selfUpdate/SelfUpdateViewModel.kt` (download → verify → install). `service/SelfUpdateApkVerifier.kt` checks the downloaded APK (SHA-256 against the GitHub asset digest, package name, version code, signature against the release certificate pinned in `docs/SIGNING.md`) before `ACTION_INSTALL_PACKAGE` hands it to the system installer — never silent. The notification is `utility/notifications/SelfUpdateNotification.kt` (channel `self_update`), posted only for versions not already known; `MainActivity.kt` handles `ACTION_SELF_UPDATE`. Release notes render as markdown with Markwon (`io.noties.markwon:core`, Apache-2.0).

## CI/CD

- Pin external actions to a verified full commit SHA and include the release tag in a comment.
- Keep the inherited Droid-ify notification workflow at `.github/workflows/notify.yml.disabled` so it never runs.
- `.github/workflows/build-release.yml` runs on manual dispatch from `custom` and on a pushed `v*` tag. A dispatch uses the run number as build number. A tag must be named `v<versionName>-openstore.<N>`, with N equal to the highest existing OpenStore build number plus one, and point to a commit on `custom`. For a commit or tag that already has a release, skip only after verifying that each release is published with its expected APK. Fail if verification fails.
- Build the unsigned APK with read-only repository access. Sign on a separate runner using the artifact from that build. Keep signing secrets scoped to the signing step and keep checkout and Gradle out of the signing job.
- Release scheme (keep it): version name `<versionName>-openstore.<N>`, where `<versionName>` is the numeric base in `app/build.gradle.kts` (0.7.8 at the fork), tag `v<version name>`, asset `OpenStore-<version name>.apk`, versionCode `1_000_000 + N`. Never break the increasing counter.
- Immediately before publishing, check all published OpenStore release numbers. Fail a stale retry before creating a release or modifying a draft if a higher number is already public.
- Release notes name the Droid-ify release the fork started from, then give the Unreleased section of `CHANGELOG.md` and a link to all the commits. `tools/release_notes.sh <previous tag>` prints that part, also locally. Without new text it falls back to the `feat`, `fix` and `perf` commits.
- `CHANGELOG.md` is for users: under `## Unreleased`, with the headings `### New` and `### Fixed`, write in plain English only what changes in the app compared with the last release. Leave out docs, refactors and fixes of features not yet released. After confirming that the release is public, compare its notes with the preview and check the APK asset. Rename the section to the published tag and add a new empty `## Unreleased` above it. The workflow never edits the changelog. A release body is written by the workflow from the tagged changelog and is not edited by hand, so wording corrected afterwards applies from the next release; no GitHub CLI is installed, so releases are started, followed and checked from the browser (`curl` on the public API).
- After publication, record the workflow conclusion, public API asset/notes check and the maintainer's Obtainium/Tern result in `docs/NOTES.md`; a pushed tag alone is not verification. Mark every unperformed check `[DA CONFERMARE]`.

## Signing (rules)

- Secrets (GitHub Actions): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- The maintainer owns the key and its backup. The same signing identity must be kept for updates.
- CI must verify the signed APK against the single release certificate pinned in the workflow before publication. See [Release signing](docs/SIGNING.md) for its public fingerprint.
- Never generate a replacement key, print credentials, or commit a keystore, its Base64 or passwords.

## F-Droid

Submission is suspended. See the [submission record](docs/FDROID.md). Do not reopen the MR or change the fdroiddata recipe without the maintainer's approval.
