# OpenStore repository guide

OpenStore is an Android client for F-Droid repositories: the maintainer's hard fork of Droid-ify, started from Droid-ify 0.7.8 plus the development commits up to `1e1550ba` (2026-10-23). It no longer syncs with upstream. Goal: keep settings compatibility with Droid-ify, with bottom navigation for one-handed use.

This file is the single reference for maintainers and AI agents working on the repository. `Agent.md` and `CLAUDE.md` just point here (`@AGENTS.md`); do not duplicate instructions in them.

Documentation map:

- [README.md](README.md) — what the app is, user-visible behavior, download, build from source.
- [CHANGELOG.md](CHANGELOG.md) — what changes in the app with each release (users).
- [ROADMAP.md](ROADMAP.md) — proposed features, reported issues and maintenance ideas. Keep published IDs stable and use the audit backlog for audit findings.
- [docs/CHANGES.md](docs/CHANGES.md) — every fork change from Droid-ify: behavior to preserve and affected files.
- [docs/SIGNING.md](docs/SIGNING.md) — release signing key setup and pinned certificate (maintainer only).
- [docs/FDROID.md](docs/FDROID.md) — F-Droid submission status and recipe record.
- [docs/AUDIT-BACKLOG.md](docs/AUDIT-BACKLOG.md) — current technical backlog from the latest audit.
- [docs/NOTES.md](docs/NOTES.md) — working notes: selective porting from Droid-ify v0.7.9 and open items.
- [CONTRIBUTING.md](CONTRIBUTING.md) — how to contribute.
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — community rules and contact.

## Working rules

- Communicate with the maintainer in Italian (he is a first-time Android developer); all repository code, comments, docs and commit messages are in English.
- Work in small, independently testable steps. After each step report: files changed, verification result, next step. Wait for "avanti" before the next one.
- Always work on a dedicated `feature/` branch created from `custom`, never directly on `custom`. Merge it back only at the end, when every step is verified, and delete it after the merge. `custom` is the default branch, the release source and the only permanent branch.
- A functional step is committed only after a successful debug build **and** the device checks on the maintainer's phone. Guide him through those checks one at a time, each with its expected result, and distinguish his device results from your own checks.
- Update the affected docs (`README.md`, `ROADMAP.md`, `CHANGELOG.md`, `docs/CHANGES.md`, `docs/FDROID.md`, this file) on the same dedicated branch, before the merge.
- If a material requirement is ambiguous, ask ONE focused question.
- Do not run local builds or delete files yourself: give the maintainer the exact command and wait for the result. Every step that needs the maintainer's action must include the complete commands, ready to paste, one block at a time from `cd ~/git/openstore` onward, each followed by its expected output. Never reference commands from an earlier message or leave out a step.
- Keep personal data out of tracked files: refer to "the maintainer", and never write names, e-mail addresses, home paths, device models or host names in docs, tests, fixtures or logs. The application ID `com.dado.openstore` and the repository URL are identity and stay as they are.
- One focused Conventional Commit per working step. For functional changes, wait for a successful debug build before committing.
- Ask for explicit confirmation before file deletions and destructive Git operations (hard reset, force push). Push only on explicit instruction.
- Preserve unrelated work. No incidental refactors, dependency upgrades or package renames.
- Keep builds reproducible from source and credentials out of the repo.
- The repository is public. Keep security review findings that are not yet fixed out of commits, docs and issues: they stay in the private, untracked report `REVIEW-PRIVATE.md` in the project root. That file, `measure/` and `*.log` are excluded through `.git/info/exclude`, not `.gitignore`.

## License and dependencies

- The project is free software under the GPL v3 license inherited from upstream (GPL-3.0-or-later). Never change or weaken it. Keep LICENSE, copyright notices and the original credits in the README and app settings.
- Use only free/open-source code and libraries with licenses compatible with GPL v3 (e.g. Apache-2.0, MIT, BSD, LGPL, GPL). Do NOT add proprietary or closed-source components: no Google Play Services or Firebase, no proprietary SDKs, analytics, ads or crash reporters, no new proprietary binaries.
- Before adding or upgrading any dependency, state its license and ask the maintainer. Prefer no new dependency.
- When a bundled library is added, removed or changes license, update `app/src/main/res/raw/third_party_notices.txt` (shown in Settings → Credits → Third-party licenses): list entry, full license text and the copyright lines that MIT and BSD require. `ThirdPartyNoticesTest` checks the texts. Debug-only libraries are not listed.
- JitPack is limited to the groups listed in `settings.gradle.kts` (`exclusiveContent`). A new JitPack dependency needs its group added there, with the maintainer's approval.
- Dependabot (`.github/dependabot.yml`) opens weekly update PRs for Gradle and GitHub Actions on `custom`. The maintainer reviews and merges them. Updated actions keep the full commit SHA pin and its tag comment.
- Do not copy code from sources with an incompatible or unknown license.
- Everything must build from source with free tools.

## Build and test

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

Toolchain (see `app/build.gradle.kts`, `gradle/libs.versions.toml`, the Gradle wrapper and `.github/workflows/build-release.yml`):

- JDK 21 (CI uses Temurin 21); compile options target Java 17.
- Gradle 9.8.1 (wrapper), AGP 9.4.1, Kotlin 2.4.21.
- compileSdk `android-37.1`, build tools `36.0.0`, minSdk 24 (Android 7.0; Compose 1.13 requires it). Compose versions come from the Compose BOM (`compose-bom`); do not pin them one by one.
- Single module `:app`, namespace `com.looker.droidify`.

Debug uses the `.debug` application ID suffix and its own data, and includes LeakCanary. Use the signed GitHub release for update tests with Obtainium and Tern. To reproduce the unsigned CI APK of release N, run `./gradlew assembleRelease -PopenstoreBuildNumber=N`.

Tests of the legacy database (`app/src/test/kotlin/com/looker/droidify/database/`) run under Robolectric (SDK 34) with a plain `Application` (`app/src/test/resources/robolectric.properties`), so `Droidify.onCreate` and its background work never run in unit tests. Use `initLegacyDatabase()` (a fresh database per test) and `putTestRepository()` from `LegacyDbFixtures.kt`.

## Identity

- Display name: **OpenStore**. Release applicationId: `com.dado.openstore` (debug: `.debug`). Installs alongside Droid-ify.
- Keep the Android TV banner in `app/src/main/res/drawable/tv_banner.xml` aligned with the OpenStore launcher artwork (`assets/openstore.svg`).
- Kotlin namespace, class names and imports stay under `com.looker.droidify`. Never rename the package.
- App-specific provider authorities and the private copy-error intent action derive from the applicationId. Preserve Droid-ify deep links, OEM repo directories, database formats and backup import.
- Credits name the maintainer and acknowledge Droid-ify and FoxyDroid.
- README badge: keep the percent-encoding of the nested `r` URL (decoded: `obtainium://add/https://github.com/PicciHud/openstore`).
- For any identity change, list every file touched.

## Repository layout

- `app/` — the only module. Source in `app/src/main/kotlin/com/looker/droidify/`, resources in `app/src/main/res/`, unit tests in `app/src/test/`, instrumented tests in `app/src/androidTest/`, debug-only resources in `app/src/debug/`.
- `docs/` — fork changes, signing, F-Droid record, backlog (see the documentation map above).
- `.github/workflows/build-release.yml` — the only active workflow (`.github/workflows/notify.yml.disabled` is the inherited Droid-ify one and never runs). `.github/dependabot.yml` — weekly dependency PRs.
- `metadata/` — F-Droid store metadata and changelogs (see `docs/FDROID.md`).
- `tools/` — `release_notes.sh` (release notes for the workflow).

## Architecture and code map

Kotlin, Views/XML with View Binding and Material 3 Expressive styles; Compose only in Settings (`compose/settings/`). `MainActivity` manages the Fragment stack (`ui/PageStack.kt`); `ui/tabsFragment/TabsFragment.kt` hosts the ViewPager2 and the child `AppListFragment`s, with a bottom bar in portrait and a navigation rail in landscape (`layout-land/tabs_content.xml`). Preserve the pager, swiping between tabs, list position, search state, back navigation (including the predictive-back preview on Android 13+, `ui/PagePopGesture.kt`) and notification entry into Updates.

Kotlin paths below are relative to `app/src/main/kotlin/com/looker/droidify/`; layouts are under `app/src/main/res/layout/`. The full behavior-to-preserve table with all affected files is in [docs/CHANGES.md](docs/CHANGES.md); keep the two aligned.

- Home and navigation: `MainActivity.kt`, `ui/tabsFragment/TabsFragment.kt`, `ui/tabsFragment/HomeMenuSheet.kt` (gear menu: Favourites, Repositories, Settings), `ui/PageStack.kt`, `ui/PagePopGesture.kt`, `widget/ThemeToggle.kt` (toolbar theme button), `utility/LauncherShortcuts.kt` (Search/Updates shortcuts, published once per process and only when they change; vector icons `ic_shortcut_search`/`ic_shortcut_updates` with explicit colors).
- Lists: `ui/appList/` (`AppListFragment.kt`, `AppListAdapter.kt`, `ListHeaderAdapter.kt`, `UpdatesHeaderAdapter.kt`, `UpdatesLayoutManager.kt` (hide the bottom bar only if Updates would still scroll, see `UpdatesLayoutManagerTest`), `UpdateInfo.kt`, `UpdatesCursor.kt` (prepare row metadata and totals in `QueryLoader` before delivery, covered by `UpdatesCursorTest` and `ListOrderTest`), `ListControls.kt`, `ListFabController.kt` — hidden FABs stay `INVISIBLE`, never `GONE`; `layout-land/tabs_content.xml` keeps `baselineAligned="false"`), `widget/RecyclerFastScroller.kt` (drag starts only on the handle; `drawable/scrollbar_thumb.xml`), `widget/Segments.kt`, `widget/ProgressIndicators.kt` (style `Widget.OpenStore.WavyProgress`).
- New apps: `ui/tabsFragment/NewAppsBackPreview.kt` uses `PagePopGesture` over the existing Explore pager. Close search first and restore the list on cancellation (see `NewAppsBackPreviewTest`). `ui/appList/NewAppsRail.kt`, `NewAppsPager.kt`, `NewAppsFragment.kt`, `NewAppsAdapter.kt`, `ExpandingDotsIndicator.kt` (rail: max 10 packages, auto-advance every 5 s, arrow page; full list: newest 50, grouped by local day).
- List recreation: `database/CursorOwner.kt` and `database/QueryLoader.kt` reuse a retained loader and open cursor across owner recreation only for an equal complete request; a new owner publishes loader identity before `initLoader()` because delivery can be synchronous, and late results from an old loader are ignored. Other loaders keep the restart path. `ui/appList/AppListViewModel.kt` retains the exact filter/query/limit New apps result, while `AppListFragment.kt` saves the first visible position and `ListHeaderAdapter.kt` defers an offscreen rail bind until restore. Position 0 includes a partially visible header. See `CursorOwnerTest`, `CursorOwnerRecreationTest`, `QueryLoaderTest`, `NewAppsResultCacheTest` and `ListHeaderAdapterTest`.
- Explore filter: `model/ProductFilter.kt`, `model/CategoryGroup.kt`, `ui/tabsFragment/ExploreFilterViewModel.kt`, `FilterSheet.kt`, `FilterColors.kt` (in memory only, one category group and one repository). Reserve category colors before repository positions. Keep icon colors separate from the checked state of `Widget.OpenStore.FilterChip`. Check both themes in `FilterColorsTest`.
- Navigation buttons: share `drawable/ic_settings.xml` between the toolbar and `home_menu_sheet.xml`. Keep `compose/components/BackButton.kt` in Settings aligned with `ui/ScreenFragment.kt` (`showCircularBackButton` in New apps, Repositories and Favourites).
- Floating search: `ui/tabsFragment/TabsFragment.kt`, `TabsViewModel.kt`, `widget/FocusSearchView.kt`, `floating_search.xml`, `drawable/background_search_panel.xml`. Keep the pager attached, hide list headers in results, preserve the pre-search position and close search before clearing filters. Keep New apps search local. Save the field text even if the 300 ms delay has not elapsed. The clear button leaves the panel open. Android Back hides the keyboard before closing the panel. Keep `search_apps` and `search_new_apps` in each supported locale. See `FloatingSearchTest` and `TabsContentLayoutTest`.
- Search: `database/Database.kt`, `database/FuzzySearch.kt` (from 3 characters; index built once when the search opens; each query ranked once for all lists), `database/SearchMetrics.kt` (debug logcat tag `SearchMetrics`). Explicit submit (Enter/keyboard action) scrolls the active list to the top via `ListFabController.scrollListToTop()`; editing a nonempty catalog query keeps the results position.
- Database: the only database is the SQLiteOpenHelper database `droidify` (`database/Database.kt`); `database/LegacyRoomCleanup.kt` deletes the leftover Room database `droidify_room` at start-up. A default repository that must also reach existing installations goes in `Repository.newRepos()` only (never in both lists) and `DB_LEGACY_VERSION` is raised so `DatabaseHelper.onUpgrade` applies it.
- Sync: `service/SyncService.kt`, `service/ManualRefreshViewModel.kt`, `index/RepositoryUpdater.kt` (temporary tables committed only for an enabled, non-deleted repository), `index/SyncMetrics.kt` (debug logcat tag `SyncMetrics`), `index/RepositorySyncState.kt`. Sync state (`lastSync`/`lastError`) lives in `model/Repository.kt`, serialized by `utility/serialization/RepositorySerialization.kt`, shown by `ui/repository/RepositoriesAdapter.kt` (badge) and `ui/repository/RepositoryFragment.kt` (Last sync / Last error); `colorSyncSuccess` in `app/src/main/res/values/attrs.xml` keeps success green. `SyncMetrics` phase boundaries are coarse: `parse` includes parser callbacks, JSON serialization and merger database writes; `merge` includes JSON deserialization, `transformProduct` and temporary-table writes; `commit` includes permanent deletes/copies, repository update, temporary-table cleanup and notification dispatch. See [docs/NOTES.md](docs/NOTES.md) for the verified 2026-12-28 measurements, confirmed on-device schema and query plans. The permanent-delete path uses PK indexes correctly; `download_stats_index(package_name)` is confirmed redundant (removal candidate for a future optimization branch).
- Backup exports: `datastore/exporter/SettingsExporter.kt` and `database/RepositoryExporter.kt` use `utility/common/Exporter.kt` to close the output stream before returning. Errors propagate to `compose/settings/SettingsViewModel.kt` (`launchFileAction`). See `BackupExportTest`.
- Force sync: `ui/repository/RepositoriesFragment.kt` calls `Droidify.kt` to reset the privacy data timestamps before forcing a repository sync.
- Downloads and installs: `service/DownloadService.kt` (one APK at a time, foreground notification, Live Update with `ProgressStyle` on Android 16+), `service/DownloadQueue.kt` (queue mutations on main, wait for the cancelled job to finish before starting the next APK), `service/ReadyDownloads.kt`, `service/ReleaseFileValidator.kt` (hash, package, version, signer, permissions), `network/OkHttpDownloader.kt` (cancels the `Call` on caller cancellation), `installer/InstallManager.kt`, `installer/installers/` (`session/`, `shizuku/`, `root/`). Only `SESSION`, `SHIZUKU` and `ROOT` exist (`datastore/model/InstallerType.kt`); `SESSION` is the default everywhere and old `LEGACY` values read as `SESSION`. `installer/installers/session/SilentUpdate.kt` holds the rules for confirmation-free Android updates. Per-app choices are JSON in SharedPreferences (`content/ProductPreferences.kt`, `model/ProductPreference.kt`); new fields need a default so older saved values still read.
- Installation notifications: `utility/notifications/InstallNotification.kt` handles success taps. Session reports success in `SessionInstallerReceiver.kt`, Root and Shizuku in `InstallManager.kt`. Keep the confirmation and completion intents separate (see `ConfirmationNotificationTest` and `InstallNotificationTest`).
- Session lifecycle: `installer/installers/session/SessionInventory.kt` and `receivers/BootReceiver.kt` distinguish a device reboot from process death using the boot count outside backups. Discard old ordinary sessions after reboot. Within the same boot only a manual retry from the app page may clear interrupted sessions of that package. Recheck inactive, ordinary IDs from process startup and protect live confirmations. Reuse complete Session APKs only during the same device boot and revalidate them before reuse. Use `installer/InstallRequests.kt` to share a single download request between the installer queue, notifications and app pages. Keep `InstallRequestsTest`, `SessionInventoryTest` and `SessionApkCacheTest` aligned.
- App details: `ui/appDetail/AppDetailAdapter.kt`, `AppDetailFragment.kt`, `widget/ScallopDrawable.kt`, `ScreenshotsAdapter.kt`, `ScreenshotPager.kt`. Fit previews to a common height and cache their aspect ratios. Keep the final page reachable in both directions and allow panning across wide images (`ScreenshotPagerTest`). In `install_button.xml`, match the taller action without baseline alignment (`InstallButtonLayoutTest`). Finish press feedback on pause (`DetailPressFeedbackTest`).
- Favourites: `database/Database.kt` (`getFavouritesStream`), `ui/favourites/FavouritesViewModel.kt` — same product selection as unfiltered Explore, saved package order.
- Icons: `utility/common/extension/AppIcon.kt` (`loadAppIcon`/`loadRepositoryIcon`, `Shape.CatalogIcon`), `widget/CatalogIconTransformation.kt` (colors measured on a canonical 128px probe), fallback `app/src/main/res/drawable/ic_app_fallback.xml`. Only crop gradient margins after the existing edge check fails. Preserve the source pixels, the rounded mask and ambiguous outlines. Keep the muted background check in `catalogColor()` exclusive to New apps cards. It reads the rendered tile and leaves the icon fill unchanged. See `CatalogIconTest` and `NewAppsRailTest`.
- Networking: `di/NetworkModule.kt` builds the shared HTTP client and its proxy; an invalid proxy blocks all requests, and non-HTTPS requests to GitHub hosts (including redirects) are refused while plain-HTTP repository hosts stay allowed.
- Settings sheets: `compose/settings/components/SettingsBottomSheet.kt` clears saved visibility and dispatches confirmed choices before the hide animation. Only the animation can be cancelled by rotation. `SelectionSettingItem.kt` and `AutoUpdateExclusionsItem.kt` share `SelectionRow.kt` and the segments in `SettingsGroup.kt`. Preserve single-choice and multiple-choice accessibility semantics. Exclusions save immediately. See `SettingsSheetDismissalTest`.
- Themes: `Droidify.kt` starts the theme flow on IO. `MainActivity.kt` applies its current value before restoring fragments. `StartupTheme.kt` gates the first draw if settings arrive late (see `StartupThemeTest`). View styles in `app/src/main/res/values/styles.xml`, Compose theme in `compose/theme/`. System, Light, Dark; `datastore/model/Theme.kt` reads the removed black themes of older settings/backups as Dark/System. Keep the Nunito weights in `values/typography.xml` and `compose/theme/Type.kt` aligned (see `TypographyTest`). Use 400 for body text, 500 for versions, 600 for headings and actions, and 700 for catalog app names. Preserve monospace for fingerprints and code.
- Self-update (OpenStore's own updates from GitHub Releases, separate from repository apps): `service/SelfUpdateChecker.kt` (conditional ETag request to the hardcoded `https://api.github.com/...` URL; response and stored ETags sanitized with OkHttp header validation and a 1024-character limit; response body read with a 1 MB cap), `model/SelfUpdateRelease.kt` (tag `v<base>-openstore.<N>` → versionCode `1_000_000 + N`, APK asset offered only when its download URL is HTTPS on a GitHub host via `network/GitHubUrls.kt`, SHA-256 digest), `service/SelfUpdateManager.kt` (manual/automatic checks serialized by a `Mutex`; persists ETag, last check, pending release and rate-limit reset in Settings; only `EVERY_12_HOURS`/`DAILY`/`WEEKLY` selectable, unknown values read as `DAILY`; `X-RateLimit-Reset`/`Retry-After` pause automatic checks until the persisted reset; `reconcilePendingRelease()` runs at process start and on `MainActivity` resume), `work/SelfUpdateWorker.kt` (unique periodic worker, updated at process start and on interval changes only while enabled, `SyncPreference(NetworkType.CONNECTED).toWorkConstraints()`), `service/SelfUpdateApkVerifier.kt` (SHA-256 vs the GitHub asset digest, fail-closed when the digest is missing, package, version code, signature vs the certificate pinned in `docs/SIGNING.md`; always hands the APK to the system installer), `ui/selfUpdate/SelfUpdateFragment.kt` + `SelfUpdateViewModel.kt` (each job and file belongs to an APK asset and a unique generation), `utility/notifications/SelfUpdateNotification.kt` (channel `self_update`). In `self_update_page.xml`, only versions and release notes scroll. Keep progress and the action button above the system bars (see `SelfUpdatePageLayoutTest`). Release notes render as markdown with Markwon (`io.noties.markwon:core`, Apache-2.0).

Keep the named tests aligned with the behavior they cover (e.g. `TabsContentLayoutTest`, `ScrollToTopLayoutTest`, `ListFabStateTest`, `FastScrollerHandleTest`, `FastScrollerGeometryTest`, `NewAppsPagesTest`, `ExpandingDotsIndicatorTest`, `CatalogIconTest`, `FavouritesQueryTest`, `RepositorySerializationTest`, `RepositorySyncStateTest`, `RepositoryStateFormatterTest`, `RepositorySyncColorTest`, `InstallerTypeSettingsCompatTest`, `RemovedSettingsImportTest`, `OkHttpDownloaderTest`, `ThirdPartyNoticesTest`, `CursorOwnerTest`, `CursorOwnerRecreationTest`, `QueryLoaderTest`, `NewAppsResultCacheTest`, `ListHeaderAdapterTest`, `PagePopMotionTest`, and the `SelfUpdate*` tests plus the self-update cases in `PreferenceSettingsRepositoryTest`).

After UI changes check: light/dark, portrait/landscape, narrow screens, gesture navigation, insets, keyboard. Use a scrollable catalog: FAB clears the bar, last row reachable, active list preserved after scrolling or returning from details. For sync changes test a successful refresh and an offline failure.

## CI/CD and release

- Pin external actions to a verified full commit SHA and include the release tag in a comment.
- Keep the inherited Droid-ify notification workflow at `.github/workflows/notify.yml.disabled` so it never runs.
- `.github/workflows/build-release.yml` runs on manual dispatch from `custom` and on a pushed `v*` tag. A dispatch uses the run number as build number. A tag must be named `v<versionName>-openstore.<N>`, with N equal to the highest existing OpenStore build number plus one, and point to a commit on `custom`. For a commit or tag that already has a release, skip only after verifying that each release is published with its expected APK. Fail if verification fails.
- Build the unsigned APK with read-only repository access (`./gradlew assembleRelease -PopenstoreBuildNumber=N`). Sign on a separate runner using the artifact from that build. Keep signing secrets scoped to the signing step and keep checkout and Gradle out of the signing job.
- Release scheme (keep it): version name `<versionName>-openstore.<N>`, where `<versionName>` is the numeric base in `app/build.gradle.kts` (0.7.8), tag `v<version name>`, asset `OpenStore-<version name>.apk`, versionCode `1_000_000 + N`. Never break the increasing counter.
- Immediately before publishing, check all published OpenStore release numbers. Fail a stale retry before creating a release or modifying a draft if a higher number is already public.
- Release notes name the Droid-ify release the fork started from, then give the Unreleased section of `CHANGELOG.md` and a link to all the commits. `tools/release_notes.sh <previous tag>` prints that part, also locally. Without new text it falls back to the `feat`, `fix` and `perf` commits.
- `CHANGELOG.md` is for users: under `## Unreleased`, with the headings `### New` and `### Fixed`, write in plain English only what changes in the app compared with the last release. Leave out docs, refactors and fixes of features not yet released. After confirming that the release is public, rename the section to the published tag and add a new empty `## Unreleased` above it. After verifying the signature, the workflow appends the signed APK SHA-256 and a link to [Verify the download](README.md#verify-the-download) to the release notes. The workflow never edits the changelog; a release body is written by the workflow and not edited by hand. No GitHub CLI is installed on the maintainer's machine: start a release by pushing the version tag or dispatching the workflow from the browser. Follow the run in the browser or use `curl` with the public API.

## Signing (rules)

- Secrets (GitHub Actions): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- The maintainer owns the key and its backup. The same signing identity must be kept for updates.
- CI verifies the signed APK against the single release certificate pinned in the workflow before publication. Keep the public certificate fingerprint in [README.md](README.md#check-the-signing-certificate) and [docs/SIGNING.md](docs/SIGNING.md) aligned with the workflow pin. The changelog links to verification instructions. The workflow publishes each signed APK checksum in its GitHub release notes.
- Never generate a replacement key, print credentials, or commit a keystore, its Base64 or passwords.

## F-Droid

Submission is suspended. See the [submission record](docs/FDROID.md). Do not reopen the MR or change the fdroiddata recipe without the maintainer's approval.

## Known limitations (accepted, tracked)

- Predictive back has no preview for a deep stack (self-update release-notes page → Settings, UI-BUG-02).
- See [the technical backlog](docs/AUDIT-BACKLOG.md) for deferred UI-BUG-02 and compiler warning W04.
