# Working notes

## Verified since release 38

Merge `805b520c` brought the seven interface changes and their documentation into `custom`. The maintainer reported successful debug builds, unit tests, lint, installation and phone checks for all seven changes. These changes shipped in [release 39](../CHANGELOG.md#v078-openstore39).

- UI-010 (`52bb3d9a`) and UI-011 (`656a25cd`) cover the outlined gear and the circular Back buttons on all four screens.
- BUG-004 (`40e6ccad`) and BUG-005 (`de20afb6`) cover the multiline Update button and returning from Vela Maps without a flash.
- UI-012 (`a59e4a67`) covers the Settings sheets, including multiple exclusions.
- BUG-006 (`79be2a6c`) covers equal preview heights and scrolling in Duorem.
- UI-013 (`750857ae`) passed all 20 search checks, including keyboard and Back behavior, tab changes, filters, New apps, rotation, themes, launcher entry, scrolling and returning from details. Both search hints are present in all 58 resource sets. Native-language review remains part of TECH-003.

### List recreation and New apps restore

The maintainer reported successful debug builds, unit tests, lint, installation and phone checks for the retained-loader and carousel/restore work. Explore and Installed theme-change logs showed `delivered reused=true time=0ms` without a reload; the residual Updates, changed-query/filter, pending-load, mid-list/partial-carousel rotation and final graphics checks also passed. The checks covered both theme directions, stable rows and scroll positions, and preservation of the carousel page. A fresh process or a request that is not exactly reusable still follows the normal query path.

### Sync performance analysis (2026-12-28)

**Done (verified):** the maintainer reported successful debug builds, unit tests, lint, installation and phone checks for the startup and list-recreation work (points 1 and 2), integrated into `custom` by merge `8f2ecdb5`. Point 3 used the existing debug `SyncMetrics` instrumentation without source changes. Three Force sync queues, each with 15 repositories, took `31309`, `28277` and `27213 ms` (mean `28933 ms`). The subsequent normal warm queue total was `5384 ms`: 13 repositories returned 304, while repo=1 and repo=17 returned 200 and together spent 37 ms in parse, merge and commit.

For repo=10 (`19434064` bytes in all three full runs), parse+merge took `12577`, `10289` and `10103 ms`, respectively `68.9%`, `67.2%` and `72.5%` of that repository's total; mean parse was `5395.0 ms` and mean merge `5594.7 ms`. For repo=18 (`4068939` bytes), parse+merge shares were `60.0%`, `49.1%` and `38.2%`, and download time varied substantially. The older baseline has different repository IDs, byte counts and only two repositories, so these results do not establish a causal before/after improvement.

Point 6 was a read-only index inventory; no code, schema or index changed. `repository` has only its integer primary key (15 repositories in the measured set). `product` has PK `(repository_id, package_name)` plus `product_index(package_name)`; `category` has PK `(repository_id, package_name, name)` plus `category_index(package_name, name)`. Updater temporary tables have only their PKs: current `REPLACE` conflict checks use those PKs and `INSERT SELECT` copies intentionally scan the full temporary tables. `IndexMerger` uses `package_name` PKs; an in-memory SQLite model showed `SCAN product` and `SEARCH releases USING INDEX sqlite_autoindex_merger_releases_1` for its LEFT JOIN. These model results are not phone-verified plans. `download_stats` also has a secondary `package_name` index; possible redundancy is only a review candidate, not proof that it is unnecessary.

The metric boundaries matter: `parse` includes parser callbacks, JSON serialization and merger database writes; `merge` includes JSON deserialization, `transformProduct` and temporary-table writes; `commit` includes permanent deletes/copies, repository update, temporary-table cleanup and notification dispatch. JSON/transformation/per-row writes are therefore hypotheses for finer measurement, not proven optimization targets. Points 3 and 6 were analysis only, so they add no user-facing changelog entry.

**Missing / open:** the actual on-device schema and permanent-delete `EXPLAIN QUERY PLAN` results are now **confirmed** (see below). No fine-grained sync phase breakdown or sync index/code optimization has been approved or implemented. Any catalog `TEMP B-TREE ORDER BY/DISTINCT` review needs list-query evidence. `download_stats_index(package_name)` is confirmed redundant (see below) — removal candidate for a future optimization branch. F-001 parallel repository sync remains Proposed. No push was performed for this work.

**Open decisions:** whether to approve fine-grained instrumentation, a catalog-only query review, removal of the redundant `download_stats_index`, or a separate optimization branch.

**Next step:** the maintainer reviews these results and decides whether to approve a new `feature/` branch for fine-grained sync measurement or optimization. This documentation-only step needs no new device check.

### Actual device schema and query plans (confirmed 2026-12-28)

The maintainer ran the read-only check on the debug app. Results:

**Tables and indexes:**
- `product`: PK `(repository_id, package_name)` + `product_index(package_name)`
- `category`: PK `(repository_id, package_name, name)` + `category_index(package_name, name)`
- `download_stats`: PK `(package_name, source, timestamp)` + `download_stats_index(package_name)`
- `rblog`: PK `(hash, package_name, timestamp)` + `rblog_index(package_name)`
- `repository`: PK `(_id)` only

**Permanent-delete query plans:**
- `DELETE FROM product WHERE repository_id = 1` → `SEARCH product USING INDEX sqlite_autoindex_product_1 (repository_id=?)`
- `DELETE FROM category WHERE repository_id = 1` → `SEARCH category USING INDEX sqlite_autoindex_category_1 (repository_id=?)`

Both DELETEs use the primary key index — no full table scans. The permanent-delete path is correctly indexed.

**New finding — `download_stats_index(package_name)` is redundant:** the PK of `download_stats` is `(package_name, source, timestamp)`, so the autoindex `sqlite_autoindex_download_stats_1` already covers any query filtering by `package_name` alone (it is the first PK column). The secondary index adds write overhead and storage cost with no query benefit. Candidate for removal in a future optimization branch — needs a benchmark to confirm the write-side improvement.

The working command (pipe from `echo`, avoids nested quote escaping):

```sh
cd ~/git/openstore
echo "SELECT type, name, sql FROM sqlite_master WHERE type IN ('table','index') ORDER BY type, name;" | adb shell run-as com.dado.openstore.debug sqlite3 -readonly databases/droidify
echo "EXPLAIN QUERY PLAN DELETE FROM product WHERE repository_id = 1;" | adb shell run-as com.dado.openstore.debug sqlite3 -readonly databases/droidify
echo "EXPLAIN QUERY PLAN DELETE FROM category WHERE repository_id = 1;" | adb shell run-as com.dado.openstore.debug sqlite3 -readonly databases/droidify
```

The transient updater and merger plans still require an approved way to capture them during sync; no result is claimed here.

For any future approved code change, run the standard verification. Expected: `BUILD SUCCESSFUL` and installation of the debug APK.

```sh
cd ~/git/openstore
./gradlew testDebugUnitTest lintDebug installDebug
```

Only after such a future sync change, repeat the completed measurement session; it is not needed for this documentation commit. Expected: one queue row per completed run, with full runs normally showing status 200 and parse/merge/commit phases and the warm run often showing 304. Timings and repository counts can vary.

```sh
cd ~/git/openstore &&
adb shell am force-stop com.dado.openstore.debug &&
read -p "Open OpenStore debug, wait for loading, open the gear menu > Repositories, wait for the list and press Enter..." _ &&
adb logcat -c &&
read -p "Press Force sync in the Repositories toolbar; wait for synchronization to finish and press Enter..." _ &&
read -p "Press Force sync again; wait for synchronization to finish and press Enter..." _ &&
read -p "Press Force sync a third time; wait for synchronization to finish and press Enter..." _ &&
read -p "Return to Explore with search closed, perform a normal pull-to-refresh (not Force sync), wait for it to finish and press Enter..." _ &&
sleep 2 &&
adb logcat -d -s SyncMetrics:I | tee measure/sync_point3_followup.log
```

### UI-004 typography

The maintainer reported a successful debug build, unit tests, lint and installation with Nunito 3.602. All visual checks passed on the phone, including light and dark themes, both orientations, larger text, search with the keyboard open, navigation, catalog scrolling, app details, settings and third-party notices.

### New apps card colors

The maintainer reported a successful debug build, unit tests, lint and installation. On the phone, S File Encryptor now has a blue-gray card. FeatherTranscript, Focus Fence and Scottish Tides kept their previous colors. Checks passed in both themes and orientations, including paging, animations, navigation, restart and unchanged icon rendering.

### Gradient icon margins (merge `b4b38c48`)

**Done (verified):** `37d3d7c7` was merged into `custom` as `b4b38c48` and pushed. The maintainer reported a successful debug build, unit tests, lint, installation and phone checks: rounded gradient icons (Mindwtr) fill their corners without a black or white frame; other icons are unchanged. Documentation was aligned in the same merge (CHANGELOG, README, docs/CHANGES.md, AGENTS.md). These changes shipped in [release 39](../CHANGELOG.md#v078-openstore39).

**Missing / open:** other repository icons (reported by the maintainer on the phone: Fread, HeliBoard, OpenJot, Obtainium) are a rounded tile on transparent padding and still show a margin. Verified by analyzing the actual F-Droid icon files (icons-480 and icons-640 buckets): at 192 px the perimeter is a gradient, the dominant-color edge check fails and the logo stops at about 89% of the container. Tracked as [UI-014](../ROADMAP.md) (Proposed). **[DA CONFERMARE]** the overall picture across more icons and both themes on the phone.

**Open decisions:** tried and discarded in this session (reset with `git reset --hard 37d3d7c7`): dynamic per-pixel logo sizing (cacheKey `v6`) and removing the rounded-square shaping entirely. Adaptive icons from PackageManager stay intentionally unused; only repository icons are used, as per [AGENTS.md](../AGENTS.md).

**Next step:** push the documentation commits to `custom`; if UI-014 is taken up, open a new `feature/` branch from `custom`.

**Commands:**

```sh
cd ~/git/openstore
git push origin custom
```

### Follow-up checks

The interface work is complete. No further debug build or phone test is pending for these changes. The separate [release 38 checks](#release-38) below concern the signed app.

**[DA CONFERMARE]** The wording of the translated search hints still needs review. As part of [TECH-003](../ROADMAP.md#quality-and-maintenance), compare the wording of both hints in each locale. This read-only command lists the source strings.

```sh
cd ~/git/openstore
git grep -nE 'name="search_(apps|new_apps)"' -- 'app/src/main/res/values*/strings.xml'
```

Expect two entries per resource set, 116 entries across 58 sets. This count checks coverage only.

## Release 38

- [GitHub Actions](https://github.com/PicciHud/openstore/actions/runs/52176458725) built and published [v0.7.8-openstore.38](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.38) from `6a8f1a2e`. See the [changelog](../CHANGELOG.md#v078-openstore38).
- The maintainer verified the debug builds and phone behavior for UI-002, UI-003, UI-005 through UI-009, BUG-003, UI-BUG-01, UI-BUG-04, SU-01 through SU-04 and F-003.
- The downloaded APK has package `com.dado.openstore`, version code `1000038` and one signer matching the pinned certificate. Its SHA-256 matched both the release notes and GitHub asset metadata. The published changes matched the changelog.
- The maintainer confirmed that the signed release 38 installed successfully on the phone through Obtainium.
- **[DA CONFERMARE]** For release 38 specifically, check that settings, repositories and favourites are intact. An upgrade through Tern still needs confirmation on a device with an earlier signed version. If none is available, defer that check to the next release.

To verify the installed release with a connected phone, run this read-only check.

```sh
cd ~/git/openstore
adb shell dumpsys package com.dado.openstore | grep -E 'versionCode=|versionName='
```

Expect `versionCode=1000038` and `versionName=0.7.8-openstore.38`. Compare settings, repositories and favourites in the app.

## Release 37

- [GitHub Actions](https://github.com/PicciHud/openstore/actions/runs/52162579555) built and published [v0.7.8-openstore.37](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.37) from `5e2fc752`. Commit `10627c78` recorded the release and reopened Unreleased.
- The maintainer confirmed the debug builds and phone checks for Updates metadata (`62fba81e`), startup theme (`b27f3fa7`), Settings dismissal (`c1a19381`), warning fixes (`f58a5bca`, `2e36b916`) and download controls (`cecee3a6`). All original audit items are closed.
- The [roadmap](../ROADMAP.md) records the approved proposals UI-003 and UI-006 through UI-008. The [backlog](AUDIT-BACKLOG.md) lists the deferred items.

### Earlier signed upgrade checks

Before release 38, the maintainer confirmed successful in-place upgrades with Obtainium and Tern, notification delivery and preservation of settings, repositories and favourites. See [download verification](#download-verification) for the separate APK checks.

## Context (verified)

- Fork base: Droid-ify commit `1e1550ba` (2026-10-23); OpenStore does not track upstream releases.
- Upstream after the fork: 63 commits on `main` (HEAD `82553dc6`), 19 non-translation, all in
  release **v0.7.9** (tag `v0.7.9`, 2026-12-26). Codeberg and GitHub mirrors are in sync.
- Audit outcome: no P0/P1; the security-relevant fixes (signer key rotation `bfabb18a`, install
  file-name check `ed761960`, mid-sync crash `048e2d8a`) were already present in OpenStore.

## Verified milestone (2026-12-26)

The following 22 commits were merged and pushed to `custom` by `f7a9fe13` (excluding the initial notes in `1f6d2b1b`):

- 13 commits porting Droid-ify v0.7.9 fixes, in three merged `feature/` branches (deleted):
  - P2: root shell-escape, cache cleanup of unknown files, Android 13 Parcelable crash, import
    mime `*/*`, release validation off the main thread.
  - P3: cancellable `headCall`, updates-notification refresh on install/uninstall, cache-provider
    path canonicalization (backlog 09).
  - P3: app scope and sync download on `Dispatchers.IO`, app name in the session install
    notification.
- 5 commits fixing the self-update audit-backlog items 02, 03, 05, 07, 08 (worker exception,
  partial-APK cleanup on `onCleared`, digest fail-closed, atomic DataStore write, plus the
  missing tests).
- 4 commits of self-update download-source hardening: APK offered only from HTTPS GitHub
  hosts (`network/GitHubUrls.kt`, checked in `SelfUpdateRelease.apkAsset`), non-HTTPS requests
  to GitHub hosts refused by the shared client (redirects included; plain-HTTP F-Droid repos
  unaffected), release metadata body capped at 1 MB.
- Every group passed the maintainer's `./gradlew testDebugUnitTest lintDebug installDebug` and the
  device checks (import picker, update + root install, notification refresh after uninstall,
  repository add, self-update "Check now"); no crashes.
- Docs updated in the same commits: `CHANGELOG.md`, `docs/CHANGES.md`, `docs/AUDIT-BACKLOG.md`,
  `AGENTS.md`.
- Security review of the self-update flow (2026-12-26): no tokens or secrets in the repo or CI;
  install always goes through the system confirmation; the pinned release certificate is the
  final anchor. The three hardening points above came out of it.

## Follow-up work (2026-12-27)

- 01–02: read complete release metadata within the 1 MiB limit (`4842af5c`) and validate each GitHub redirect before following it (`006fff8d`).
- 03–04: serialize APK downloads through cancellation (`1d302184`) and report backup write and close failures (`2ee2b05b`).

### Session installer follow-up (21A–21D)

The maintainer reported that the debug build and phone checks passed. The checks covered
multiple downloads, Home during confirmation, notification order, Back navigation, process
death, selective retry, and APK reuse offline before and after a device restart.

- During the same boot, a stale notification can lead back to the app page. Only a manual
  retry there can discard interrupted ordinary sessions for that package. Recheck the
  remaining IDs before each removal and stop if a confirmation becomes live.
- A download request belongs to one process and installer. Its notification carries a token.
  A new download supersedes the earlier request even when the file name is identical.
- A reboot invalidates old cache entries immediately. Physical cleanup can run later.
  The first launch handles previous-boot sessions if the boot broadcast was delayed.

Follow-up 01–04 and 21 are complete. See the [backlog](AUDIT-BACKLOG.md) for the separate
original audit IDs.

## Download verification

- Completed in `e8af3072`: the workflow calculates the signed APK checksum after checking the signer. The README publishes the certificate fingerprint. The changelog links to the verification instructions. The checksum step was tested locally with a sample file.
- Verified on [v0.7.8-openstore.37](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.37) from `5e2fc752`. The downloaded APK matched the SHA-256 in both the release notes and the GitHub asset metadata. Android Build Tools verified a single signer matching the pinned certificate, package `com.dado.openstore` and version code `1000037`.
- For future releases, download the signed APK from the release being checked. In the download directory, substitute its actual file name for `OpenStore.apk` and run the following commands with Android SDK Build Tools on the path.

```sh
sha256sum OpenStore.apk
apksigner verify --verbose --print-certs OpenStore.apk
```

Compare the first result with **APK SHA-256** for the same asset in the release notes. Check that signature verification succeeds with one signer and compare its certificate digest with the [README fingerprint](../README.md#check-the-signing-certificate). These checks run on the computer.

## Planning

The [roadmap](../ROADMAP.md) tracks feature proposals, reported issues and maintenance ideas. Keep its IDs separate from the [technical backlog](AUDIT-BACKLOG.md). Record user-visible changes in the [changelog](../CHANGELOG.md) when they are ready for release.

## Open decisions

- Upstream `6286fa15` (separate `InstallActivity`): not ported; OpenStore validates install
  intents in `MainActivity` against the database. Analyze only if a concrete bug appears.
- `c8666459` delete-APK-on-install default (upstream re-added it default on; OpenStore keeps it
  off) — P4 cosmetic, maintainer's choice.
- Optional: `b181f8e0` `runInterruptible` around index parsing — P3, already covered equivalently by
  `job?.ensureActive()` in `RepositoryUpdater`.

## Audit follow-up 2026-12-28 (merged `70a16740`)

Thirteen commits from `feature/audit-followup-2026-12-28` merged into `custom`. All functional
changes passed the maintainer's `./gradlew testDebugUnitTest lintDebug installDebug` and the
device checks listed below.

### Done (verified)

- **A-03** `c9ab1fef`: `ContextCompat.registerReceiver` with `RECEIVER_NOT_EXPORTED` in
  `Droidify.kt`. Device check: Installed list updates on package add/remove.
- **A-04** `fdcfe9ac`: `gradientTile()` block-reads pixels with `getPixels()` instead of ~85
  `getPixel()` JNI calls. Device check: New apps carousel icons render correctly.
- **A-05** `a20d7608`: navigation rail starts with `alpha=0` and fades in after layout, same as
  the portrait bottom bar. Device check: no flash on theme change in either orientation.
- **A-02** `0767eff2` (partial): `Binder.sync()` reads repositories on IO; `handleUpdates()`
  wraps SharedPreferences reads, notification building and Shizuku checks in
  `withContext(Dispatchers.IO)`. Device check: force sync starts and finishes without errors.
- **A-01** `2b048ace` (partial): `isSystemApplication()` and `getLauncherActivities()` run in
  `withContext(Dispatchers.IO)` in `AppDetailFragment`. Device check: app details open without
  visible stutter.
- **A-09** `f9426407`: on-device schema and query plans confirmed. Permanent DELETEs use PK
  indexes. `download_stats_index(package_name)` confirmed redundant (PK already covers
  `package_name` as first column).
- **A-10** `6427ec8d`: `tones` LruCache moved from top-level to `NewAppsRail` instance property.
  Device check: carousel card colors consistent.
- **A-08** `1bd05aa5`: `setProgress()` uses a pre-built package→position map instead of iterating
  the cursor every 250 ms. Device check: download progress smooth with multiple downloads.
- **A-12** `a85b8f4b` (new finding): `sha256()` variants wrapped in `synchronized(DIGEST)`;
  previously only the `InputStream` variant was synchronized. Added `Sha256Test` with known-value
  and concurrency tests.
- **A-07** `2f1f037a` (partial): removed redundant `notifyDataSetChanged()` from `updateInfos`
  setter; the cursor setter already triggers the rebind. Device check: Updates list refreshes
  without flicker.

### Missing / open (deferred to a future branch)

- **A-01 fix 1b**: `getPermissionInfo()` / `getPermissionGroupInfo()` in
  `AppDetailAdapter.setProducts()` still run on the main thread. Requires pre-computing permission
  data in the ViewModel on IO.
- **A-01 fix 1c / A-06**: permission icons and labels in `AppDetailAdapter.onBindViewHolder()`
  still run on the main thread during scroll. Same refactoring as fix 1b.
- **A-02 fix#2**: `handleNextTask()` still queries `RepositoryAdapter.get()` on the main thread.
  Requires separating the read phase (IO) from the queue modification phase (Main) across all
  five callers.
- **A-07 remaining**: `CursorRecyclerAdapter.cursor` setter and `AppListAdapter.repositories`
  setter still call `notifyDataSetChanged()`. DiffUtil with stateful cursors needs design.
- **A-11 remaining**: `ProductPreferences.kt`, `PrivacyRepository.kt` and Compose settings
  components still lack dedicated tests.
- **`download_stats_index` removal**: confirmed redundant; needs a benchmark before removal.

### Open decisions

- Whether to approve a dedicated branch for the AppDetail permission refactoring (A-01 fix 1b+1c).
- Whether to approve a dedicated branch for the SyncService threading refactoring (A-02 fix#2).
- Whether to benchmark and remove `download_stats_index`.

### Next step

The maintainer decides which deferred item to take up next. Each needs a new `feature/` branch
from `custom`.
