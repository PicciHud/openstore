# Work notes

State on 2026-12-23: the annotated tag [`v0.7.8-openstore.31`](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.31) is pushed and points to `b52eac21` on `custom`. The release is verified on the public API: published, not a draft, workflow run completed with `success`, published notes matching the `.31` changelog, asset `OpenStore-0.7.8-openstore.31.apk` present (publication and asset checked directly by the assistant; workflow and notes checked by the maintainer with the verification block, who reported the expected output). Local and remote `custom` are at `7ab4e1eb`, and the checkout holds `custom` only: every feature branch is deleted, locally and remotely. The maintainer reports a successful build and update installation through Obtainium. [DA CONFERMARE] Only the device checks listed in the release 31 closeout remain (Updates with rows, Update all, fast scrolling during rotation, FABs in light and dark themes, preservation of settings, repositories and favourites after the Obtainium update). This recording of the verification result is on `feature/release31-result` and is not merged yet. F-Droid submission is suspended ([record](FDROID.md)).

Below is the record of the work, oldest first within each section: what changed, the decisions, the checks of every step and the commands the maintainer ran. Finding IDs (R-nn) and proposal IDs (L, S, X, M) refer to the maintainer's private review report, `REVIEW-PRIVATE.md`, untracked because the repository is public and some findings are not fixed. Items marked [DA CONFERMARE] are not verified yet.

## Current work (2026-12-25)

### Technical backlog from the 2026-12-25 audit

- A read-only audit of the whole project (code, performance, quality; the last 120 commits over 7 days, about 30 functional commits in the last 3) found no P0/P1 issue and no confirmed regression. The prioritized task list is [docs/AUDIT-BACKLOG.md](AUDIT-BACKLOG.md): two P2 items (main-thread work per row in the Updates list, pre-existing; missing self-update test cases) and seven P3 items, each with file, evidence and origin (last 3 days vs pre-existing). Areas explicitly checked clean: animations and gestures, legacy installer removal, manifest, launcher shortcuts, catalog icons.
- `feature/audit-backlog` was created from `custom` at `b10557f7` and holds `23026361` (`docs: add the technical backlog of the 2026-12-25 audit`, the new file) and the commit of this entry; it was fast-forward merged into `custom` and pushed, then deleted. Docs-only change: no build, test or device check was needed or run.

### Settings bottom sheets — completed and merged

- `feature/settings-bottom-sheet` was created from `custom` at `45e7a348`. The maintainer committed the implementation and documentation as `e29198ad` (`feat(settings): use bottom sheets for preferences`) and merged it into `custom` with `--ff-only`. The assistant verified read-only that the commit contains all nine expected files and that the merge was fast-forward.
- After explicit confirmation, the maintainer deleted `feature/settings-bottom-sheet` and created `feature/legacy-installer-removal` from `custom`. The assistant verified read-only that the new branch is clean at `e29198ad`, `custom` points to the same commit, and `feature/release-33-notes` is unchanged. `custom` is one commit ahead of `origin/custom`; no push, tag or remote branch deletion has been performed.
- `compose/settings/components/SettingsBottomSheet.kt` is new. `SelectionSettingItem.kt`, `TextInputSettingItem.kt` and `AutoUpdateExclusionsItem.kt` now use it instead of their previous `AlertDialog` implementations. It uses Material 3 `ModalBottomSheet` with `skipPartiallyExpanded = true`; confirmation hides before callbacks, and on Android 13+ the first predictive Back closes directly, including after rotation. Sheet visibility and proxy edited text use saveable state. Exclusions retain immediate per-app writes and refresh their count on dismissal; their list content has the same 24 dp horizontal margin as the title. `LicensesDialog.kt` intentionally remains an `AlertDialog`. No dependency was added, and temporary `SheetBackDebug` logging was removed.
- Assistant verification was read-only/static: repository/code comparison, Git state and `git diff --check` passed. The assistant did not run Gradle or device tests and did not execute the maintainer's commit, merge, branch deletion or branch creation commands.
- Maintainer-reported verification: debug builds succeeded after the shared refactor, text-input conversion and exclusions conversion; build/install OK was reported after the final alignment edit. Device reports covered the selection/language/theme sheets, predictive Back/cancel/rotation, proxy input/validation/persistence/keyboard, and exclusions tests 10–17 before the final alignment edit. After that edit the maintainer reported build/install, visual alignment, OK and Back checks as OK, then stated that the tests had been done. The maintainer also reported completing the provided commit, merge and branch commands; the assistant verified the resulting Git state read-only. These are maintainer results, not assistant-run build or device checks.
- [DA CONFERMARE] No separate device report was quoted for rotation after the final 24 dp alignment-only edit; earlier rotation checks were reported before that edit.

### Legacy Installer removal — verification checkpoint

- `feature/legacy-installer-removal` implements the approved removal in four commits: `3cd05593` (`fix(settings): migrate legacy installer to session`), `04fb03fb` (`refactor(installer): remove legacy installer`), `d98ab9bf` (`refactor(installer): remove obsolete legacy resources`) and `3b2a67d3` (`refactor(installer): remove unused Miui helper`).
- `InstallerType` now supports `SESSION`, `SHIZUKU` and `ROOT`; its default is `SESSION` on every device, and `fromStoredName` reads old `LEGACY` values as `SESSION`. `Settings.kt` no longer contains the legacy component field. Old preference keys and backup fields are ignored rather than destructively purged, and new exports omit the removed backup field.
- `InstallManager.kt` selects only the three supported installers. `Context.uninstallPackage` moved to `installer/installers/Installer.kt` for Root and Shizuku; Session keeps its own uninstall implementation. `LegacyInstaller.kt`, `LegacyInstallerComponent.kt`, `utility/common/device/Miui.kt` and 166 definitions of four obsolete strings across 55 XML files are removed.
- Assistant checks were read-only/static: commit and branch inspection, reference searches, `git diff --check`, XML parsing and resource-diff validation passed. The assistant did not run Gradle, device tests, commits, merges or pushes.
- Maintainer-reported verification: the full device checklist after code removal passed; the resource smoke test reported no crash; the final Miui-step report was OK. Shizuku was explicitly reported working and tested. Root, MIUI-specific behavior, automatic/silent updates and any other unreported device coverage remain [DA CONFERMARE].
- Closeout verified: the maintainer fast-forward merged `feature/legacy-installer-removal` into `custom` and pushed it. Read-only verification showed `custom` and `origin/custom` both at `e7568d52`, a clean working tree, and identical trees for `custom` and the feature branch. The push includes `e29198ad` (Settings bottom sheets) and the five Legacy Installer/documentation commits through `e7568d52`.
- The functional documentation is committed in `e7568d52`: `README.md`, `CHANGELOG.md`, `AGENTS.md`, `docs/CHANGES.md` and this file. `docs/FDROID.md` remains unchanged because submission is suspended.

### Release 34 closeout — publication verified, device checks open

- The maintainer confirmed publication of **`v0.7.8-openstore.34`**. The assistant independently checked the public latest-release API: `draft=false`, `prerelease=false`, `published_at=2026-12-25T17:12:20Z`, and target commit `e7568d5297ce0b089708d45d76f52467116a0ffe`. `git ls-remote` shows the tag at the same commit.
- The public Actions API verified **Build OpenStore release** run **34** (`workflow_dispatch`, run ID `51819502725`) on `custom` at `e7568d5297ce0b089708d45d76f52467116a0ffe`: `status=completed`, `conclusion=success`. Run: https://github.com/PicciHud/openstore/actions/runs/51819502725.
- The release asset is `OpenStore-0.7.8-openstore.34.apk`, state `uploaded`, size **6,113,442 bytes**, digest `sha256:f7b41039f55b83fe5ec4433720053a9de9f603ad048d68b3b844c066a8ba7d21`. The assistant compared the published user-facing notes with the tagged changelog's former `## Unreleased` section: they match exactly, including the Droid-ify base, the comparison with `.33`, and `openstoreBuildNumber=34`.
- `feature/release-closeout-docs` was fast-forward merged into `custom`, pushed, and then deleted locally and remotely after the maintainer's confirmation. The assistant verified a clean `custom` and `origin/custom` at `6fbfc9db3f2e0339dfd0e7eca2100281875b4a14`, with no local or remote closeout branch. The release source is `e7568d52`; current `custom` also contains the subsequent documentation commit `6fbfc9db`.
- [DA CONFERMARE] Install the signed GitHub release through Obtainium or Tern and check the update on the maintainer's phone, including preservation of settings, repositories and favourites.
- [DA CONFERMARE] Verify the APK version code and release certificate against `docs/SIGNING.md` before installation. Root, MIUI-specific behavior, automatic/silent updates and any other device coverage not explicitly reported remain unverified as noted above.
- Points 3 and 4 (predictive Back) remain deferred by the maintainer and are not part of this closeout. The local feature branches `feature/legacy-installer-removal`, `feature/release-33-notes` and `feature/release-34-closeout` were deleted on 2026-12-25 with `git branch -d` after verifying each was fully contained in `custom`; only `custom` remains, locally and remotely.

### Next step

1. Review this documentation-only update on `feature/release-34-closeout`; it changes only `CHANGELOG.md` and this file. The next Git step is a focused `docs:` commit, with merge and push requiring separate maintainer authorization.
2. Perform the Obtainium/Tern installation and device checks above, then report the actual results. Until then, those checks remain [DA CONFERMARE].
3. `CHANGELOG.md` now names the published section `## v0.7.8-openstore.34` and has a new empty `## Unreleased` above it. The workflow does not edit the changelog.

## Done

Commits on `chore/review-and-cleanup` after `custom` (`48eb108f`), oldest first. "Device" means the maintainer checked the change on a phone with a debug build.

| Commit | Item | Verification |
| --- | --- | --- |
| `7d6278e7` | README (phase 1) | Read by the maintainer |
| `ab7a5504` | L1: record the real Droid-ify base commit `1e1550ba` in the release workflow and docs | actionlint |
| `0acee8be` | L2: suppress a lint false positive in `tabs_toolbar.xml` | lint, tests, build |
| `8cdaf1a3` | M-0: debug-only sync timing metrics (`SyncMetrics`) | Tests, device baseline measurement |
| `15618d41` | X6a: characterization tests for deep links and update detection | Tests |
| `d20cabdc` | R-28: cancelling a sync no longer blocks the main thread; no commit for a repository disabled or deleted during its sync | Tests, device |
| `1cd2f77a` | S1: install requests accepted only for known release files | Tests, device |
| `d82b59da` | S2: enforce the index signer on downloaded APKs | Tests, device (installs and updates from F-Droid and IzzyOnDroid) |
| `04ba6df9` | Unique repository ids in legacy database tests (fixes a flaky test) | Tests |
| `268e0341` | L9: an invalid proxy blocks network access instead of connecting directly | Tests, device |
| `cc86c4fb`, `09565cc5` | Docs: review fixes, work notes, rule on complete commands | Read |
| `2ce45232` | Unit tests run with a plain Application (fixes random failures caused by app background work) | Tests 3 times in a row |
| `f1c31347` | Docs: test setup notes | Read |
| `aa818420` | S4: JitPack serves only PhotoView, StfalconImageViewer, QuickieExtended and libsu. No dependency verification metadata, by the maintainer's decision (Dependabot would need a manual update for every PR) | `--refresh-dependencies`, tests, lint, debug and release builds, device (screenshot viewer, QR scanner) |
| `2e7aa449` | S3: the repository database is excluded from cloud backup and kept for device-to-device transfer | Tests, lint, build, device backup and restore with the local transport (settings restored, database not) |
| `7ca36420` | Docs: S3, S4 and safer bundle alignment | Read |
| `aed2b866` | L3: a queued repository deleted or disabled during a sync is skipped instead of crashing the service or being synced anyway | Tests, device (force sync with a repository disabled mid-sync) |
| `297cc30f`, `126fdd2a` | Docs: L3, faster check command, maintainer decisions | Read |
| `ebf153ac` | L4: updates are detected for every signer of a multi-signer app. Stored rows are rewritten at each repository's next index change, or at once with Force sync (no database version bump, by the maintainer's decision) | 107 tests, lint, device |
| `4279353c` | L6: a skipped install no longer blocks later installs of the package; a failed move of the downloaded APK is reported; a failed install session is abandoned | Tests, device (install, update, reinstall) |
| `d4b0abcb` | L7: malformed links and import files show an error instead of crashing; cancelling the file picker shows nothing | Tests, device (bad `market://` link, malformed settings and repository files, cancelled picker) |
| `fa8ac2f6` | L8: the Shizuku permission is requested without blocking the main thread, and its listener is removed after the answer | Device with Shizuku (grant and deny) |
| `9a65cc1f` | L5: index revalidation sends the stored ETag as `If-None-Match` | Tests, device (200 on force sync, 304 on refresh) |
| `f92691a0` | X1a: the sync queue lives on the main thread; the periodic job cannot miss the end of a fast sync | Tests, device |
| `8070bcd3` | X1b: no `runBlocking` settings reads on the main thread; the proxy is read lazily; a cancelled download stops at the next chunk | Tests, device |
| `c1a1123d` | L11: search runs 300 ms after the last key; typed `%` and `_` are literal; debug builds log search times (`SearchMetrics`) | Tests, device timings |
| `b5dcd49e` | X3: fuzzy search on name, summary and package name from 3 characters (ignores case, accents and punctuation, tolerates typos); the description is matched exactly, from 3 characters | Tests, device |
| `6008e672` | L12: drop the unused `kotlinx-coroutines-guava` | Tests, build |
| `bfeca49a` | X4a: remove the unreachable Compose screens and their dependencies; Settings stays | Tests, lint, device (Settings) |
| `b9fb37ce` | X4b: remove the unused Room database and v2 sync stack; at start-up delete the leftover `droidify_room` database and `encryption_secret_key` preference | 151 tests, lint, device (no `droidify_room` after start) |
| `3e1df121` | X8: stable Material 3 through the Compose BOM, minSdk 24, no Kotlin deprecation warnings | 151 tests, lint, release manifest merge, device (languages, Shizuku install, app details) |
| `83aa4d3d` | Docs: Android 7.0 minimum, no personal data in docs | Read |
| `532a2735` | X5: the bottom bar slides with `translationY` instead of animating its margin | Tests, lint, device gfxinfo (one run each): janky frames 9.85% to 0.11%, 90th percentile 32 ms to 19 ms |
| `ecdd1b49` | X7: third-party license notices in Settings, Credits | 154 tests, lint, device (dialog, rotation) |
| `ef9359f9` | L10: `{{package_name}}` encoded in custom buttons; sync progress throttled to one update per 100 ms; index `JarFile` closed; a failed service bind on force sync is released and logged; force sync keeps the download statistics timestamp; the battery banner updates on return from the system dialog | 160 tests, lint, device (download statistics fetch 1 monthly file after force sync, sync progress bar, Exodus button, battery banner) |

Final check with S2 and L9 together (maintainer, 2026-12-12): 101 unit tests green three times in a row, lint green, debug build installed on the phone.

Baseline M-0 (debug build, median of 3 runs, 2 repositories): cold sync 21.3 s, of which downloads are about 17%. Parsing, merging and committing dominate. Warm sync (HTTP 304) takes 0.2-0.5 s. Memory and network use are not measured yet.

## Later work

Not part of this review. Each item needs its own characterization tests and device check.

- L6b: recover an install that never gets a result, and offer the install when the page of an app with an already downloaded APK is opened. Postponed by the maintainer because the stuck install was not reproduced.
- An FTS index on app descriptions, with a database migration and its tests, to speed up searches of 3 or more characters.
- Replace the deprecated `Shizuku.newProcess` in `installer/installers/shizuku/ShizukuInstaller.kt` with a Shizuku UserService. The warning is suppressed there until then.
- A Gradle plugin uses the deprecated `Configuration.setVisible`. Which plugin is not verified. [DA CONFERMARE]
- Memory and network measurements for M-0 (optional).
- **Resolved** in `2e8a66de`, released in `v0.7.8-openstore.29`: Back returns to the kept tabs page, with its tab, scroll position, search and filters; see "Keep the tabs alive" for the implementation, tests and device checks. The original report (2026-12-14/15) measured about 0.67 s for the first opening of Settings and 0.31 s for the second, and 0.22 s for Repositories, in a debug build; every return recreated the tabs page and its lists. The resolution also handles the Back callback, toolbar arrow, update-notification blocker, deep links, rotation and process death.
- Other findings stay in the private report until they are fixed, because the repository is public.

Not tested: device-to-device transfer of S3, because the phone has no device-to-device test transport. [DA CONFERMARE]

Not done in this review:

- X2 (parallel downloads of repository indexes), on Claude's recommendation, not a maintainer decision. Downloads are only about 17% of a cold sync (M-0), so overlapping them saves at most about 1.6 s (7%) on a 21 s cold sync, and nothing on a warm sync. It stays possible later work.
- R-56 (one large third-party repository fails to sync), by the maintainer's decision.
- Search memoization (ranking a query once and sharing it across the three app lists): tried and discarded by the maintainer during the review. The Expressive redesign brought it back after measurements on the device, with the index built once and prepared when the search opens; the maintainer accepted the result (2026-12-13).
- R-42 (stable list item ids) needs no change: `CursorRecyclerAdapter` already has stable ids.

## Decisions

- Security fixes are not reported to Droid-ify (maintainer, 2026-12-12).
- After all review patches: merge `chore/review-and-cleanup` into `custom`, then publish a release (maintainer, 2026-12-12). Push, merge and tag stay the maintainer's actions.
- L4: existing signer rows are rewritten at the next index change of each repository, without a database version bump (maintainer, 2026-12-12).
- Search is fuzzy, not only faster. The description is searched only from 3 characters (maintainer, 2026-12-12).
- The leftover Room database `droidify_room` is deleted at start-up (maintainer, 2026-12-12).
- Minimum Android raised to 7.0 (API 24), because Compose 1.13 with the stable Material 3 1.5.0 requires it (maintainer, 2026-12-12).
- Later work, not in this review: an FTS index on app descriptions, with a database migration and its tests, to speed up searches of 3 or more characters (maintainer, 2026-12-12).
- Docs name no person: "the maintainer" replaces the name (maintainer, 2026-12-12).

## Next step

The `v0.7.8-openstore.31` tag is pushed from `custom` at `b52eac21`, and the maintainer reports a successful build and Obtainium installation. The carousel (`1368cb3d`), fast-scroller (`f78c13b9`) and shared list-controls (`bd707c1f`) steps are merged and verified on device. The release is verified public on the API: workflow run with `success`, notes matching the changelog, APK asset present (2026-12-23). [DA CONFERMARE] Only the device checks listed in the closeout below remain. The remaining feature queue, each item with its own tests and device check and waiting for the maintainer's `avanti`, is:

1. [x] Stabilize the fast-scroller handle in the full New apps list and the other app lists (`f78c13b9`).
2. [x] Make the shared search and scroll-to-top FAB transitions fluid in every list, on the same animation branch (`bd707c1f`).
3. Two panes on tablets and foldables: list and app page together.
4. An accent color to choose, for those who do not use Material You.
5. Phase 8: advanced search filters (license, repository, anti-features, minimum Android, size) with a database migration, and a local search history in DataStore with a clear button.
6. Phase 9: landscape. The app page has little room and large buttons; Explore's large title and category menu in landscape.

A new default repository follows "Default repositories" below: the entry in `Repository.newRepos()` with the owner's fingerprint, then `DB_LEGACY_VERSION` raised. F-Droid submission stays suspended.

Screenshots come back when the interface is final.

## Commands

Rule: every step that the maintainer runs comes with its complete commands, ready to paste, and the expected output after each block (see AGENTS.md).

No GitHub CLI is installed on the maintainer's machine: releases are started and followed from the Actions page of the repository, a release body is edited from the browser, and a published release is checked with `curl` on the public API (no login needed). Commands in these notes use git, `curl` and the browser only.

Align a local clone with a review bundle (the maintainer runs these; the bundle is delivered next to the project):

First check the bundle and the local state. Continue only if the hash printed by `list-heads` is the one Claude gave and the working tree holds only the bundle:

```sh
cd ~/git/openstore
git bundle list-heads review-phase4.bundle
git log --oneline -1
git status --short
git stash list
```

Then fast-forward:

```sh
cd ~/git/openstore
git fetch ./review-phase4.bundle chore/review-and-cleanup
git merge --ff-only FETCH_HEAD
git log --oneline -2
rm review-phase4.bundle
git status --short
```

If local uncommitted copies of the same change are present, stash them first (`git stash push -u -m local -- app docs`) and drop the stash only after checking that the merged commit contains them.

Checks before each commit, installing on the phone in the same run:

```sh
cd ~/git/openstore
./gradlew testDebugUnitTest lintDebug installDebug
```

While fixing a failure, run only the affected test class, for example `./gradlew testDebugUnitTest --tests '*NextSyncTaskTest'`. Add `--rerun` only to check a test for flakiness.

Sync timings from a debug build:

```sh
adb logcat -c
# run a sync on the phone, then:
adb logcat -d -v time -s SyncMetrics
```

## Merge and release

The maintainer runs these after the last review commit, one block at a time. Stop and report the output if a result differs from the expected one.

1. Check the local state and the remote:

```sh
cd ~/git/openstore
git fetch origin --tags
git status --short
git log --oneline -1 chore/review-and-cleanup
git log --oneline -1 origin/custom
git merge-base --is-ancestor origin/custom chore/review-and-cleanup && echo FF-OK
git tag --list 'v*-openstore.*' | sed -nE 's/^v[0-9.]+-openstore\.([0-9]+)$/\1/p' | sort -n | tail -1
```

Expected: empty status (the excluded files do not appear), the last review commit, `FF-OK`, and the highest published build number. Without `FF-OK`, `custom` moved on GitHub (for example a Dependabot merge): do not continue.

2. Fast-forward `custom` to the review branch:

```sh
cd ~/git/openstore
git switch custom
git merge --ff-only origin/custom
git merge --ff-only chore/review-and-cleanup
git log --oneline -1
```

Expected: `Fast-forward`, and the last review commit at the top.

3. Push `custom`:

```sh
cd ~/git/openstore
git push origin custom
```

Expected: `<old>..<new>  custom -> custom`. The push of `custom` alone starts no release.

4. Compute the next tag and check it:

```sh
cd ~/git/openstore
BASE=$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([0-9.]+)"[[:space:]]*$/\1/p' app/build.gradle.kts)
LAST=$(git tag --list 'v*-openstore.*' | sed -nE 's/^v[0-9.]+-openstore\.([0-9]+)$/\1/p' | sort -n | tail -1)
TAG="v$BASE-openstore.$((LAST + 1))"
echo "$TAG"
```

Expected: `v<versionName>-openstore.<highest number + 1>`.

5. Tag `custom` and push the tag, which starts the release workflow:

```sh
cd ~/git/openstore
git tag "$TAG" custom
git push origin "$TAG"
```

Expected: `* [new tag]  <tag> -> <tag>`. Run this block in the same terminal as block 4, which sets `TAG`. Then follow the run under GitHub Actions, "Build OpenStore release". When it ends, the release page lists `OpenStore-<version>.apk`, and its notes list the commits since the previous release. Check the update over the previous release with Obtainium or Tern (settings kept).

## Expressive redesign

Branch `feature/expressive-ui`, created from `custom`. Visual redesign with Material 3 Expressive and new features, planned in phases. The maintainer's mockups and the analysis report are kept outside the repository (`local/`, excluded through `.git/info/exclude`).

### Baseline

- Release APK (`assembleRelease`, unsigned, minified) before the redesign: 5,736,570 bytes (maintainer, 2026-12-13). The size is measured again at the end of the redesign, not at every phase (maintainer, 2026-12-13).
- Characterization tests for theme selection and theme settings storage: `ThemeResolutionTest`, `ThemeSettingsCompatTest`.
- Reference screenshots of the current screens, light and dark, taken by the maintainer (not tracked).

### Decisions (maintainer, 2026-12-13)

- Toolkit: Views with Material Components 1.14 Expressive styles. No migration to Compose, no new UI dependencies.
- Explore keeps the full catalog. (Superseded by the simplified navigation: fixed orders, no sort choice.) Chips filter by category; repositories move to a filter. The navigation bar follows the theme (light or dark). The search bar sits at the top and the floating search button stays, opening the search.
- Installed keeps its own tab and list, restyled like Explore (no chips).
- App details show "Update" when an update is available, as today.
- Font: a reduced Roboto Flex (OFL-1.1) for titles only. Dropped if it adds more than about 150 KB to the APK. minSdk stays 24. Implemented as one static instance (width 118, weight 800), about 73 KB, the same on every Android version, so no fallback below Android 8.0 is needed. Weight 600 since the UI polish.
- Signature: a notice when an update is hidden because the signer changed, instead of a per-app pin.
- Advanced search filters (license, repository, anti-features, minimum Android, size) use an additive database migration. Search history stays on the device only, in DataStore, with a clear button.
- The installer confirmation prompt will stop declaring `com.android.vending` as installer (`SessionInstallerReceiver.kt`), in a separate small change.
- Postponed: list-detail layout for tablets and foldables; shared element transitions reduced to `MaterialContainerTransform` and an icon shape change during installation.
- Dropped: UnifiedPush (repositories have no push source), download pause and time remaining, user-selectable accent color.

### Phases

0. Baseline (done).
1. Theme foundations (done).
2. Font (done).
3. Repositories screen (done). The Sync action was removed on the maintainer's request: a normal sync is the pull to refresh of Explore. No code was left that only that action used (checked 2026-12-13).
4. Updates screen and changelog in the list (done).
5. App details screen (done).
6. Explore and Installed (done, landscape apart). 6a lists and sort header (done); in landscape a navigation rail replaces the bottom bar and the large title is hidden below 480dp of height. 6b-1 category chips and repository filter, sort menu removed from the toolbar (done). 6b-2 search bar at the top of Explore (done). The top bar that scrolls away moves to phase 9 (landscape).
   - Landscape, solved on 2026-12-17 in `87909269` (section "Explore filters"). As first reported (tests by the maintainer, 2026-12-13): at the top of Explore the list neither scrolls nor opens apps; away from the top it works, and Installed works. The view hierarchy (`dumpsys activity`) shows no view over the rows. With pull to refresh disabled (during a sync) taps work but scrolling still does not, so the pull to refresh `SwipeRefreshLayout` takes the taps and something else in the nested scrolling chain (`CoordinatorLayout`, app bar) takes the scroll. Not yet checked: whether the release build before the redesign has the same issue.
7. Independent features: installer declaration fix (done), signer change notice (done), permission diff (done), auto-update exclusions (7d-1 switch on the app page, done; 7d-2 list in the settings and Manual label in Updates, done), background install check (done). Phase 7 done.
   - Performance checked on the device (debug build, 2026-12-13): fuzzy search 380-584 ms instead of 1464-1732 ms; returning from an app page no longer skips about 32 frames (one skip of 38 frames was still logged once, action not identified).
8. Advanced search filters with the database migration, and the local search history. Postponed to a later cycle, after the merge of this branch (maintainer, 2026-12-13).
9. Landscape, postponed to a later cycle, after the merge of this branch (maintainer, 2026-12-13): the Explore issue above, the category menu (hidden or scrolling away), and App details, where the content has little room and the buttons are too large.
Closing (done unless marked): release APK (`assembleRelease`, unsigned, minified) 5,897,948 bytes, 161,378 bytes (2.8%) more than the baseline; the title font accounts for about 74 KB, the rest is new code and layouts (maintainer, 2026-12-13). Docs, README and screenshots updated (`assets/screenshots/`: explore, installed, app-details, app-details-update, updates; refresh, search and menu removed). Resources left unused by the redesign removed: `drawable/ic_sort.xml`, style `Shape.Small`, strings `changes` and `version` in every language; lint no longer reports them [DA CONFERMARE]. Merge of `feature/expressive-ui` into `custom` with `--no-ff` and push of `custom` by the maintainer [DA CONFERMARE].

### Open items after the merge

- Release: not published yet [DA CONFERMARE].
- Phase 8 (advanced search filters, local search history) and phase 9 (landscape), postponed to a later cycle.
- Resources unused already before the redesign (lint `UnusedResources`): cleaned up in `49e581b5` (see "UI polish").
- One "Skipped 38 frames" message after the performance fixes, action not identified [DA CONFERMARE].
- Device checks not yet reported: the release APK installed over the previous release keeps settings, repositories and per-app choices [DA CONFERMARE].

### Release

`.github/workflows/build-release.yml` runs from a pushed `v*` tag or from a manual dispatch, and either way it creates the tag and the release with the notes of the changes since the previous release. A dispatch takes the run number as the build number, so start a new run instead of re-running an old one; the tag is the one named in the workflow output. No GitHub CLI is installed, so a run is started and followed from the repository's Actions page: `Build OpenStore release`, `Run workflow` on `custom`, then the run itself with the jobs `build` and `sign-release`.

The tag route is the one in "Merge and release" above, because the tag fixes the build number. To check the published release without logging in:

```sh
cd ~/git/openstore
curl -s https://api.github.com/repos/PicciHud/openstore/releases/latest | grep -E '"(tag_name|name|published_at)"'
```

Expected: the new tag, `OpenStore-<version>.apk` and the publication date.

## Simplified navigation

Branch `feature/simplify-navigation`, created from `custom` (`14574041`). The maintainer's annotated mockups are in `local/mockups/` (not tracked).

### Done (2026-12-14)

| Commit | Change |
| --- | --- |
| `f997862c` | Fixed list orders: Explore by last update (newest first), Installed and Updates by name with the device collation. No See all, no sort choice. |
| `9ccfc18d` | Sort order setting removed. Backups and the old settings file with `sortOrder` import the other settings (unknown keys ignored). Strings `see_all`, `sorting_order` removed in every language. |
| `7720cf2d` | Themes System, Light and Dark only. Stored or imported AMOLED reads as Dark, SYSTEM_BLACK as System. Black styles, overlay, colors, Compose black scheme and string `amoled` removed. |
| `eff14b3b` | Show more left the bottom bar and the rail. A gear in the home toolbar opens a bottom sheet with Favourites, Repositories and Settings. |
| `621a4ec4` | Review cleanup. |

Verification (maintainer, 2026-12-14): unit tests, lint and debug build green; device checks passed, including the update from a build with the Black and System black themes and the import of a backup with Black.

### Decisions (maintainer, 2026-12-14)

- Updates sorts by name (it followed the shared sort order before).
- AMOLED becomes Dark and System black becomes System, for stored settings and imported backups.
- The order by name uses the language at database opening: after a language change it applies at the next start of the app.
- The search bar, category chips and repository filter of Explore stay.

### Open items

- Doubtful cleanup: decided on the `feature/ui-refinements` branch (see UI refinements).

## UI refinements

Branch `feature/ui-refinements`, created from `custom` (`c0e4261b`), after `feature/simplify-navigation` was merged. The maintainer's annotated mockups are in `local/mockups/ui-refinements/` (not tracked).

### Done (2026-12-14)

- The search bar at the top of Explore is removed; the search button and the toolbar search stay.
- Categories are chosen from an All apps chip that opens a single choice, like the Repositories chip; the chip per category is gone.
- App details: screenshots in a carousel that moves a page at a time (3 per page, 2 below 360dp, 4 from 600dp), larger, with more space under the action buttons.
- Download notification: a Live Update with `ProgressStyle` on Android 16 and later (`POST_PROMOTED_NOTIFICATIONS`, approved by the maintainer); the classic progress bar before.

Verification (maintainer, 2026-12-14): unit tests, lint and debug build green; device checks passed after dropping the predictive back preview and the hiding top area.

### Decisions (maintainer, 2026-12-14)

- One category or one repository at a time, as before.
- Predictive back preview: tried and dropped (too little visible, slow return). Back works as before; the system return to the home screen at the tabs is unchanged.
- Hiding the top area of Explore (toolbar and chips) on scroll: tried and dropped (scrolling not smooth: 2.99% janky frames, 90th percentile 21 ms in a debug build). The top area stays fixed as before; the bottom bar still hides on scroll.
- Doubtful cleanup from the simplified navigation: the unused medium and high contrast Compose color schemes are removed; the stored `key_sort_order` preference stays on updated devices (harmless, not read); the Material Design icons are listed in the third-party notices.
- Screenshots are removed from the README and from `assets/screenshots/`. The maintainer adds new ones when the interface is final.

### Open items

- Merged into `custom`, pushed and released as `v0.7.8-openstore.24` (`23bdc247`, checked against `origin`, 2026-12-15).
- `metadata/en-US/images/phoneScreenshots/`: the four pre-redesign screenshots were removed in `94c19463` (maintainer's decision, 2026-12-20). New ones go in when the interface is final and the submission resumes.
- Resolved later: the tabs page is kept alive (`2e8a66de`, released in `v0.7.8-openstore.29`; see "Keep the tabs alive").

### Commands

Final check of the commits after the merge, with the phone connected:

```sh
cd ~/git/openstore
git switch custom
./gradlew testDebugUnitTest lintDebug installDebug
```

Expected: `BUILD SUCCESSFUL` and `Installed on 1 device.`

Push of `custom` (maintainer):

```sh
cd ~/git/openstore
git fetch origin
git status --short
git log --oneline origin/custom..custom
git push origin custom
```

Expected: empty status, the three commits after `adec49ff`, then `adec49ff..<new>  custom -> custom`. The push of `custom` starts no workflow: `build-release.yml` runs only on a `v*` tag or a manual dispatch.

## UI polish

Branch `feature/ui-polish`, created from `custom` (`23bdc247`). The maintainer's annotated mockups are in `local/mockups/ui-polish/` (not tracked). One commit per step; the maintainer builds and checks each step after its commit.

Steps, in order: A bottom bar after scroll to top; B haptic feedback on the bar; E custom buttons and page swiping setting removed; C tab title in the toolbar; D empty state of Updates; F Settings in the style of the lists; G the chosen version is the one installed; H review, cleanup and docs.

### Decisions (maintainer, 2026-12-15)

- B: feedback on a tap only, not on the selected item and not on swipes.
- C: the name of the list order (Recently updated) stays under the toolbar.
- E: the custom buttons and the Page swiping setting are removed. The leftover `custom_buttons.json` is deleted at start-up. Swiping between pages stays on.
- Titles: weight 600 instead of 800, built from the Roboto Flex 3.000 that Android Studio ships (no downloads).
- G: done last. The maintainer confirmed the case where a tap on the signature in a version row copies it instead of installing that version.
- Haptic feedback also on the gear, the search and Update all buttons and the scroll-to-top arrow.

### Done (2026-12-15)

| Commit | Step | Verification |
| --- | --- | --- |
| `0a71e0c7` | A: bottom bar back after scroll to top | Tests, lint, device |
| `27aa9df2` | B: haptic feedback on the bottom bar | Tests, lint, device |
| `2f72c441` | E: custom buttons and page swiping setting removed | Tests, lint, device |
| `89e2d084` | C: tab name in the toolbar | Tests, lint, device |
| `7ed69644` | D: empty state of Updates with Check for updates | Tests, lint, device |
| `09ea92aa` | F: segmented Settings | Build, device; the maintainer saw flashes on opening, fixed in `f11e2986` |
| `cd91b9c5`, `f11e2986`, `45a6524b` | Haptic feedback on the gear, no flashes in Settings, title weight 600 | Confirmed by the maintainer |
| `63612220` | Haptic feedback on the search and Update all buttons and the arrow | Tests (172), lint, build; device check only partly reported [DA CONFERMARE] |
| `9949700b`, `fd65526f` | G: the chosen version is the one installed, tests first | Tests (172), lint, build; device check only partly reported [DA CONFERMARE] |
| `ca8c141e` | Shizuku permission asked also when a version is chosen | Tests (172), lint, build; device check only partly reported [DA CONFERMARE] |
| `fba339af` | Edge cases of the downloads on the app page | Tests (172), lint (0 errors), build; device check not reported [DA CONFERMARE] |

Causes of G: the signature of a version row had its own tap that copied it; a finished download was announced in two updates, and the first still held the previous version; the last finished download stayed in the state, so a page built again installed it again.

Review of the branch (H): every changed file read again; no unused import, string, layout or drawable left by the removed features; no string missing from the default file. A second reading before the release (2026-12-15) found three edge cases on the app page, fixed in `fba339af`: a page offered the install of another app whose download had finished before; the progress, and with it the disabled version rows, could stay when the next download of the queue started at once; a tap during a rebuild of the list could crash.

### Open items

- Revoking the Shizuku permission while the app is open restarts the app (seen by the maintainer on the device).
- Older unused resources: removed in `49e581b5` after checking each one against all of main and the tests (8 drawables, 11 strings, the `kotlinx.coroutines.cancel` import in `Droidify.kt`). `mipmap/ic_launcher_round` is unreferenced too but kept voluntarily, to preserve the dedicated round launcher icon (maintainer's decision, 2026-12-20).

### Release

State on 2026-12-15, checked against `origin`: `custom` was fast-forwarded to `fba339af` and pushed, and the tag `v0.7.8-openstore.25` on the same commit started `build-release.yml`. The release was published on the same day (checked on 2026-12-17 with the GitHub API).

### Checks left

All done by the maintainer on 2026-12-20, on the device:

- Haptic feedback on the search button, the scroll-to-top arrow and Update all: tick present on all three.
- An app with several versions (Anemo): choose, cancel, choose another, cancel, choose the first again; each time the chosen one starts. Rotation and reopening start nothing by themselves. A tap on a signature installs, a long press copies. Update over an older version works.
- Shizuku: first request shows the system dialog, grant installs and deny shows the app dialog with no download; Shizuku stopped shows the service dialog; the session installer is unchanged.
- After the release: the update through Obtainium keeps settings and repositories (already verified with the update from release 26 to 27).
- Opening Settings and Repositories and going back in the release build: checked on a build APK, no issue reported.

### Commands

Check the release (no login needed):

```sh
curl -s https://api.github.com/repos/PicciHud/openstore/releases/latest | grep -E '"(tag_name|name|published_at)"'
```

Expected: `v0.7.8-openstore.25` and `OpenStore-0.7.8-openstore.25.apk`.

Push the notes committed after the tag (starts no workflow):

```sh
cd ~/git/openstore
git switch custom
git log --oneline origin/custom..custom
git push origin custom
```

Expected: the `docs:` commits after `fba339af`, then `fba339af..<new>  custom -> custom`.

## Explore filters

Branch `feature/explore-filters`, created from `custom` (`bdaa7a42`), merged into it with a fast-forward and pushed by the maintainer on 2026-12-17 (`d1b6df9e`). The maintainer's reference screenshots are in `local/mockups/explore-filters/` (not tracked). One commit per step; the maintainer builds and checks each step after its commit.

### Decisions (maintainer, 2026-12-17)

- One button and one sheet instead of the two chips. Single choice in each section, combined with AND; a second tap removes a choice. No result counter.
- The categories are grouped: the repositories define more than a hundred. Names that no group lists go to Other.
- The active filter is shown by the color of the button. The filters are never stored.
- The filter applies during a search too. Back clears both filters, then closes the search.
- One icon for all the repositories. The icons are Material Icons (Apache-2.0) as vector drawables, already covered by the third-party notices: no new dependency.
- One section of the sheet open at a time.
- Wavy progress bars everywhere a bar was used; circular indicators stay.

### Done (2026-12-17)

| Commit | Step | Verification |
| --- | --- | --- |
| `66805568` | A: a category and a repository together | Tests, lint, device |
| `5cc50b64` | B: category groups and filter sheet | Tests, lint, device |
| `005afc36` | C: an icon for each group | Tests, lint, device |
| `ef2771d2`, `f4648ce7` | D: filter button in the list header, icon centered | Tests, lint, device |
| `e3f5f066` | E: Reset | Tests, lint, device |
| `67bcfbd5` | F: the two chips removed | Tests, lint, device |
| `67d5364b` | G: scroll-to-top arrow in Installed | Tests, lint, device |
| `02c16c28` | H: haptic feedback on Check for updates | Tests, lint, device |
| `87909269` | J: scrolling in landscape, test first | Tests, lint, device |
| `c96fba51` | Scroll-to-top arrow after a rotation | Tests, lint, device |
| `4863ad3d` | K: bottom bar with an empty list | Tests, lint, device |
| `ba1e43ef` | L: wavy progress bars | Tests, lint, device |
| `c6af2f02`, `532d89f2` | One section open at a time, without a flash | Tests, lint, device |

Cause of J: the horizontal `LinearLayout` aligned baselines, so each layout first measured the weighted list area without a height. The lists were laid out with no height, dropped their rows, cancelled the touch and went back to the first row. Pull to refresh asks for a layout at each touch at the top, and so did the scroll-to-top arrow when it appeared: that is why Explore did not scroll and Installed stopped when it got the arrow in step G.

Review of the branch (I): every changed file read again, no error found. A text search gives the same unused resources as on `custom`: the branch leaves none.

Final check (maintainer, 2026-12-17): build, lint and the whole device checklist passed; 198 unit tests, no failure. Release APK (`assembleRelease`, unsigned, minified) 5,865,325 bytes, 32,623 bytes (0.6%) less than the 5,897,948 of 2026-12-13. The difference includes the UI polish, so it is not the share of this branch: the signed APK of release 26 is 38,036 bytes (0.6%) larger than that of release 25.

### Release (2026-12-17)

`v0.7.8-openstore.26` published from `custom` (`5b63dec6`) by a manual dispatch of `build-release.yml`, which ended with success; asset `OpenStore-0.7.8-openstore.26.apk`, 5,948,496 bytes, signed (checked with the GitHub API). The maintainer updated the app on a device through Obtainium with success and closed this check (2026-12-17).

After it the maintainer deleted the merged branches and `main`, which stood at the Droid-ify base `1e1550ba`: `custom` contains all of them and is the only branch left.

### Open items

- With the system animations off, a bar with an unknown percentage shows only its empty track: this is how Material draws it.
- The category names come from the maintainer's device (F-Droid) and from the test data (IzzyOnDroid, whose site could not be reached). A new name works, under Other, until it is added to `CategoryGroup.kt`.
- Unused resources older than this branch: strings `monthly` and `repository_not_synced_or_enabled` removed in `49e581b5`; `mipmap/ic_launcher_round` kept voluntarily (see "UI polish").
- App details in landscape: little room for the content and large buttons (phase 9 of the redesign).

## Release notes

Work on `custom`, commit `012cccce`, pushed by the maintainer. The app does not change.

- Done: the notes of a release give the Unreleased section of `CHANGELOG.md` and a link to all the commits; without new text they list the `feat`, `fix` and `perf` commits (`tools/release_notes.sh`, called by `build-release.yml`). The maintainer rewrote the notes of release 26 on GitHub with the same text.
- Decision (maintainer, 2026-12-17): a written changelog, with the filtered commits as a fallback.
- Checked locally, in a temporary clone: new text, no text, text already published, documentation commits only, and the workflow step with a simulated previous release.
- The first GitHub run with the written notes succeeded for release 27.
- After each release: rename `## Unreleased` to the tag and add a new empty one above it.

### Release 27

- Done on 2026-12-18. The [tag workflow](https://github.com/PicciHud/openstore/actions/runs/50394147536) succeeded. [Release 27](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.27) is public and lists `OpenStore-0.7.8-openstore.27.apk` (5,986,204 bytes). Its notes contain the written New and Fixed sections and the tag's source commit (`1e2313f2`).
- The merged changes cover New apps, the quick theme switch, filters, catalog icons, Favourites, app detail chips and typography. See [Changes](CHANGES.md). The source icon was renamed to `assets/android-icon.svg` after publication in `74241132`. The release tag remains unchanged.
- The maintainer successfully updated from release 26 to 27 through Obtainium on the device. Settings, repositories and favourites were preserved.
- [DA CONFERMARE] Check New apps, search, filters, theme switching and Back on the signed build.

To inspect the installed version on a connected device:

```sh
cd ~/git/openstore
adb shell dumpsys package com.dado.openstore | grep -E 'versionCode=|versionName='
```

Expected for release 27: `versionCode=1000027` and `versionName=0.7.8-openstore.27`.

Preview the next release after adding new Unreleased text:

```sh
cd ~/git/openstore
bash tools/release_notes.sh v0.7.8-openstore.27
```

Expected: the new text. An empty section triggers the commit fallback.

## Default repositories

Requested by the maintainer on 2026-12-17. Steps 1-3 are done on `feature/default-repositories` (`491822a8`, `d2f8e0e9`, device checks passed); step 4 is done on `feature/keep-tabs-alive` with three repositories, on 2026-12-20. The list was `defaultRepositories` in `model/Repository.kt`: 44 entries, 43 addresses (Cromite was there twice). Now 34 entries, 34 addresses, no duplicates, plus three in `newRepos()`; the two lists together repeat no address. Only F-Droid and IzzyOnDroid are enabled on a new installation, and the three added ones stay disabled.

### Steps

1. [x] Remove from the defaults the repositories named by the maintainer (`491822a8`):
   - Brave Browser Beta: `https://brave-browser-apk-beta.s3.brave.com/fdroid/repo`
   - Brave Browser Nightly: `https://brave-browser-apk-nightly.s3.brave.com/fdroid/repo`
   - Cromite, both entries: `https://www.cromite.org/fdroid/repo`

   The three addresses are now in `addressesToRemove()`, `DB_LEGACY_VERSION` is 7 and `removeRepositories` skips the enabled ones. Device checks passed (maintainer): on upgrade the listed repositories that were not enabled disappear, the enabled ones stay, and a new installation does not list them.
2. [x] Check every other address (done 2026-12-20, read-only, three passes from the assistant's environment): 38 of 40 signatures match the fingerprints in the code. Monerujo and TwinHelix unreachable (connection refused, three attempts); NanoDroid, Netsyms and Total Commander answer only with the old `index.xml` v1 and are years old (last modified 2021, 2023, 2022-2024); Wind Project (timestamp 2025-01) and PeterCxy (2024-10) not updated in about two years. MM20 and Fcitx5 did not resolve in the local DNS but exist and answer 200 with matching signatures. PurpleI2P, MM20 and Fcitx5 have no `index-v2.jar` but a signed `index.jar` with the expected fingerprint. Full results are not tracked in the repo.
3. [x] Remove those discontinued or not working, after the maintainer approves the list (`d2f8e0e9`): removed Monerujo, NanoDroid, Netsyms, Total Commander, Wind Project and PeterCxy. TwinHelix stays by the maintainer's decision: he knows it works from his phone. Device checks passed (maintainer).
4. [x] Add new repositories, given by the maintainer on 2026-12-20 (`newRepos()`, disabled, tests in `RepositoryAdditionsTest`):
   - ByArchitect: `https://fdroid.byarchitect.org/fdroid/repo`, fingerprint `50941BDAC56B056A520ABFA3FC7DAAB789DEE5B83B295DA54A1961C7BC8A91C9` (from the repository link the maintainer sent);
   - Vela Maps: `https://pimpinpumpkin.github.io/Vela/repo`, fingerprint `F374920F2F5F38D7508D0B042125B8EAF23CF0F06FA7490280FB77115BB091DE` (from the project's F-Droid page; the maintainer sent the documentation page, so checking it on the device is worth the trouble);
   - Restoid: `https://fdroid.hddq.org/repo`, fingerprint `A0B4263C095D99C34423F4171D458930CD4167C154A79D38DFC9F6EC0925A595` (from the repository link the maintainer sent).

   Not added: F-Droid Nightly, dropped by the maintainer. Langis needed no entry: its repository is `https://thecapslock.gitlab.io/fdroid-patched-apps/fdroid/repo`, already a default named "Patched Apps" with the fingerprint the maintainer sent. No repository page could be read from the assistant's environment (network requests blocked), so the names and descriptions come from the links the maintainer sent and two web searches. A wrong fingerprint makes the repository fail with "Certificate fingerprints do not match": nothing is installed from it.
5. [x] Tests first for new installations and for updates, then `CHANGELOG.md` and `docs/CHANGES.md`, for the removals (`RepositoryCleanupTest`, device checks, docs). It applies again to any addition of step 4.

### How the code works

- A change to `defaultRepositories` reaches only new installations (`DatabaseHelper.onCreate`).
- For existing installations, `addressesToRemove()` (nine addresses) and `newRepos()` (the three added ones, disabled) are applied in `DatabaseHelper.onUpgrade`, which runs only if `DB_LEGACY_VERSION` (now 9) increases. `onCreate` inserts `defaultRepositories + newRepos()`, so an address must be in one of the two lists only: in both, it would be stored twice. `addNewlyAddedRepositories` skips an address the user already has, so a copy he enabled stays as it is.
- `removeRepositories` marks as deleted only a repository with a listed address that is **not enabled**; an enabled one stays (`491822a8`).

### Decision (maintainer, 2026-12-17)

- On existing installations, remove a repository only where it is not enabled; an enabled one stays. `removeRepositories` must change for this: it now ignores whether the repository is enabled. Implemented in `491822a8` and `d2f8e0e9`.

## Feature plan

Chosen by the maintainer on 2026-12-17 from a list of proposals. Checked items are merged; the maintainer chooses the order of the remaining items. They complement the work recorded above. Each item needs its own branch or commit, tests and device check.

### Explore and app page

- [x] "New apps" section in Explore, separate from the apps that were only updated (`73227b52`, `b473cb5d`, released in `v0.7.8-openstore.27`; the rail and full list were refined through `v0.7.8-openstore.30`). The database already has the date an app was added (`ROW_ADDED`).
- [ ] Other apps by the same author, on the app page. The author is only inside the serialized product (`Product.author`), not in a column: find a fast way to query it.
- [ ] Similar apps at the bottom of the app page. Decided (maintainer, 2026-12-17): computed on the device from shared categories and words, without sending data to anyone.
- [ ] Faster search in the descriptions with a dedicated index (the FTS index of "Later work"): needs a database migration and its tests.

### Repositories

- [x] State of each repository: last sync and last error, to recognize the discontinued ones. Implemented in `050b91df`, `a3dd5d9b` and `5789f396`, then merged into `custom` at `82f3133f` after device verification. The state is in `lastSync` and `lastError`; `updated` and `timestamp` retain their index meanings. See "Repository sync state" below.

### Look and navigation

- [x] Launcher shortcuts (`2c010597`, device checks passed 2026-12-20): long press on the icon for Search and Updates. Dynamic shortcuts (API 25+), because the intent action derives from the applicationId and static XML would break the debug build. Search selects Explore and opens an empty search; Updates closes any open search, selects the Updates tab and starts a manual sync (the updates notification does not sync). Icons rendered to a bitmap on a green circle: the launcher cannot resolve the vectors' theme attributes and the white glyph alone is invisible on light backgrounds.
- [x] Themed icon (`a8f56817`, device check passed 2026-12-20): the adaptive icon already had a `monochrome` layer; the right antenna was drawn out of place by a relative moveto and is fixed. Geometry verified against the foreground (identical antenna points and bounding box).
- [ ] Two panes on tablets and foldables: list and app page together.
- [ ] Accent color to choose, for those who do not use Material You.
- [x] Keep the tabs page alive, so that Back does not rebuild it (`2e8a66de`, released in `v0.7.8-openstore.29`; details in "Keep the tabs alive").

### Security and cleanup

- [x] Remove the option "Ignore signature verification" (`013b0e45`, device checks passed 2026-12-20). Decided (maintainer, 2026-12-17): Android normally refuses an update signed with a different key anyway, so the option is of little use and can confuse. Settings and backups that contain it are still read (the key is ignored, `RemovedSettingsImportTest`), and its strings are gone from all the translations.
- [x] Unused resources left from Droid-ify (`49e581b5`, device checks passed 2026-12-20): each one checked before removing it; `ic_launcher_round` kept voluntarily.

## Shizuku update errors

Branch `feature/shizuku-update-error`, created from `custom`. Commits `a8f65642` (code) and `a19536e6` (docs), merged into `custom` and released in `v0.7.8-openstore.28`; see "Session 2026-12-20" below.

- Done: an update started from the Updates tab (single or Update all) runs the same Shizuku check as the app page before downloading. The check moved from `AppDetailViewModel` to `checkShizuku` in `installer/installers/ShizukuState.kt`, shared with `TabsFragment.whenShizukuReady`; the dialog is the existing `ui/appDetail/ShizukuErrorDialog.kt` (Open Shizuku, Switch to default, Cancel). The app page behavior is unchanged.
- Done: automatic updates in `SyncService.handleUpdates` are skipped with the notification `shizukuAutoUpdateBlockedNotification` (opens the Updates tab) when `shizukuBlocksAutoUpdate` holds: Shizuku selected, not running or not granted, no Sui. No interactive permission request in background. New strings `auto_update_shizuku_blocked` and `auto_update_shizuku_blocked_DESC`, default language only.
- Decision (maintainer): dialog before the download on the Updates tab, notification for automatic updates, instead of a message only after a failed install.
- Verification: `ShizukuStateTest` (5 tests), lint and debug build green; device checks passed (maintainer): single update and Update all show the dialog and download nothing, Shizuku stopped shows the service dialog, Switch to default changes the installer, automatic updates notify and skip, the app page is unchanged, a granted permission updates normally.
- Still open from "UI polish": revoking the Shizuku permission while the app is open restarts the app.

## Session 2026-12-20

Confirmed steps, each verified with debug build, unit tests, lint and device checks by the maintainer, on stacked feature branches (each created from the previous one):

- `feature/shizuku-update-error`: `a8f65642`, `a19536e6` — Shizuku errors on Updates and automatic updates; working rules recorded in AGENTS.md.
- `feature/default-repositories`: `491822a8`, `31600d12`, `d2f8e0e9`, `3c5521be`, `a9f70180` — default repository checks and removals; UI polish device checks completed.
- `feature/remove-ignore-signature`: `013b0e45`, `3fee973a` — the ignore-signature option removed, old backups still import.
- `feature/unused-resources`: `49e581b5`, `bda08421` — unused resources cleanup; `ic_launcher_round` kept voluntarily.
- `feature/fdroid-screenshots`: `94c19463`, `afa6fc0c` — pre-redesign F-Droid phone screenshots removed.
- `feature/launcher-shortcuts`: `2c010597`, `a8f56817`, `ffd2fd67` — Search/Updates launcher shortcuts; themed icon right antenna fixed (geometry verified against the foreground).

Merge into `custom` is a fast-forward to `feature/launcher-shortcuts`, which contains all the others. Merge, push and tag are the maintainer's actions:

```sh
cd ~/git/openstore
git switch custom
git merge --ff-only feature/launcher-shortcuts
./gradlew testDebugUnitTest lintDebug installDebug
```

Expected: `Fast-forward`, then `BUILD SUCCESSFUL` and `Installed on 1 device`. Then push `custom`, tag `v0.7.8-openstore.28` (highest published number 27 + 1, versionName base 0.7.8) and push the tag to start the release workflow. Delete the merged feature branches after the release is published. After the release: rename `## Unreleased` in CHANGELOG.md to the published tag and add a new empty one above it.

Outcome (verified against GitHub on 2026-12-20):

- The merge fast-forwarded `custom`; the final build, lint, unit tests and device checks passed on `custom`, and `custom` was pushed.
- Release [v0.7.8-openstore.28](https://github.com/PicciHud/openstore/releases/tag/v0.7.8-openstore.28) is published with `OpenStore-0.7.8-openstore.28.apk`. Its tag points to `69e14482`; `custom` is ahead of it (`03810f89`, the changelog blank-line fix, then `0db3cbb5`, the docs of the release).
- CHANGELOG.md: `## Unreleased` was renamed to `## v0.7.8-openstore.28` and a new empty one added above it. README.md now documents the launcher shortcuts, the removed ignore-signature option, the reduced default repositories and the Shizuku error behavior.
- Update on the device from release 27 to 28 through Obtainium succeeded, with settings, repositories and favourites preserved (confirmed by the maintainer, 2026-12-20).
- The published notes of release 28 were rewritten from the browser on 2026-12-20, as done for release 26, with the body the workflow prints from the changelog section `## v0.7.8-openstore.28`: the stray blank line between two Fixed entries is gone and the tag was not moved (checked on the public API, a single line break between the two entries).
- The six merged feature branches were deleted locally and `custom` was pushed, so the checkout holds `custom` only and matches `origin`. On GitHub only `custom` exists, so there was no remote feature branch to delete.

## Keep the tabs alive

Branch `feature/keep-tabs-alive`, created from `custom` (`0db3cbb5`). Decided by the maintainer on 2026-12-20 ("Next step", item 2). It follows the notes of release 28 and comes before the new default repositories.

- What changes: the tabs page is added once and hidden under a page instead of being replaced, so Back returns to the same instance with its tab, scroll position, search and filters. A page over the tabs is still rebuilt from its descriptor, as before, so two pages deep behave as they did.
- `ui/PageStack.kt` holds the screens, their descriptors and the saved state, replacing the private stack that `MainActivity.kt` kept. `MainActivity.kt` keeps the intent handling, the Back callback and the toolbar arrow, through `pages.canGoBack`. `TabsFragment` turns its own Back callback and the updates notification blocker off while it is hidden (`onHiddenChanged`) and puts both back when the page closes.
- Tests: `PageStackTest`, eight tests under Robolectric with a plain `FragmentActivity` (no Hilt): the first page hides the tabs, Back returns the same tabs, a page under another one is rebuilt, a shortcut closes every page, at the tabs there is nothing to close, opening a page leaves the tabs unsaved, the descriptors are saved with the activity state, and a restart restores the tabs with the page over them.
- Pitfall found on the device (2026-12-20): pushing a page saved the state of the tabs with `saveFragmentInstanceState`, which marks their child fragment manager as saved; the gear menu and the filter sheet are shown through that manager, so they threw `Can not perform this action after onSaveInstanceState`. A rebuilt page hid this, because the flag is cleared when the fragment starts or resumes again. The state of the tabs is no longer saved; the test `opening a page does not mark the tabs as saved` holds it down.
- Checks (maintainer, 2026-12-20): 251 unit tests, `lintDebug` and the debug build green, installed on the phone, and the ten device checks below all passed.
- To watch on the device: the tabs stay RESUMED while they are covered, so their lists keep listening to the database; and the page may now fade in over an empty surface instead of over the list it covers, because the covered page is no longer drawn.

Device checks, one at a time (maintainer, 2026-12-20: all passed). The first run crashed when the gear opened its sheet; the pitfall above was the cause, and the checks were repeated after the fix.

1. Explore scrolled far down, open an app, press Back: the same position, no reload of the lists.
2. Explore with a search typed, open an app, Back: the search is still there with its results.
3. Installed and Updates: the selected tab is the one that comes back.
4. With a filter active in Explore, open Settings from the gear and press Back: the filter and its colored button are still on, and the gear opens its sheet again and the filter sheet opens (both threw before the 2026-12-20 fix).
5. With the search open, open an app: Back closes the app page only, it does not close the search; a second Back closes the search.
6. Updates tab with the tab open, open an app page: the update notification is no longer held back from there (notification arrives or stays), and it is held back again after Back.
7. Rotate the phone on an app page, then Back: the tabs come back on the same tab with their position.
8. From the app icon shortcut (Search and Updates) while an app page is open: the tabs come back and the shortcut applies.
9. Kill the app from the recent apps on an app page, reopen it from its icon: it starts at the tabs.
10. Landscape with a page open, Back: the same behavior, with the rail in place.

### Closing

Merged into `custom` with a fast-forward. The branch carries, oldest first: the notes of release 28 (`def65c26`), the commands without the GitHub CLI (`77725538`), the kept tabs page and its docs (`2e8a66de`, `a441d49a`), and the three added repositories with theirs. The final check runs on `custom` before the push, as in "Merge and release" above.

The release is `v0.7.8-openstore.29` (highest published 28 plus one), tagged on `custom` (`6db6ee87`) and pushed; the tag started `build-release.yml`, followed from the repository's Actions page because no GitHub CLI is installed. It is published (verified on the public API on 2026-12-20, published at 16:20:19Z) with `OpenStore-0.7.8-openstore.29.apk`. The maintainer updated from release 28 to 29 through Obtainium on the device, with settings, repositories and favourites preserved (confirmed 2026-12-20).

The notes the workflow printed came from the tagged `CHANGELOG.md`, which said "under Settings → Repositories" for repositories that open from the gear menu, and "the catalog is no longer built again". Both are fixed in `CHANGELOG.md` after the release, together with the rename of the section to the published tag and a new empty `## Unreleased` above it. The published body keeps the two original phrases: the workflow writes it from the tagged changelog and release bodies are not edited by hand (maintainer, 2026-12-20), so the section of release 29 in the changelog differs from its notes in those two lines.

## Explore rail and navigation (2026-12-20)

Branch `feature/explore-rail-navigation` from `custom`, one functional step per commit. Each step was built, tested and checked on the phone by the maintainer before the next one started, as the working rules require.

| Commit | Step | Checks |
| --- | --- | --- |
| `e35cb61f` | The bottom bar keeps 4dp above and below its items | 255 tests, lint, device: icons and labels centered, search button and scroll-to-top arrow above the bar, last row reachable, hide and show unchanged |
| `9762ed33` | The fast scroller starts only on the handle, with one tick and a wider accent handle while dragged | 259 tests, lint, device: touches on the edge no longer jump, the back gesture works, one tick, the handle returns to normal |
| `827e4669` | The "See all" label and arrow leave the New apps header | 259 tests, lint, device: title fills the header, filter button in place, dots and carousel unchanged |
| `8b417c84` | One tick when the arrow opens the full list | 259 tests, lint, device: tap and forward drag give one tick each, a normal scroll opens nothing |
| `ee7dd49b` | The rail advances one page every 5 seconds | 263 tests, lint, device: five full seconds after a drag, stops off screen and in background, never opens the list or an app |
| `c69b77b3` | The full list keeps 30 apps | 264 tests, lint, device |
| `bbbb432e` | The full list keeps 50 apps (maintainer's decision) | 264 tests, lint, device |
| `d501fffd` | An app is new from its first appearance in any enabled repository | 267 tests, lint, device: known apps disappear, nightly builds stay because they are separate packages |

Decisions taken during the work:

- The limit of the full list is 50, not 30 (maintainer, 2026-12-20). The rail keeps its 10.
- An app is dated by its first appearance in any enabled repository, not by the repository that offers the highest version, so an app one repository has carried for years does not come back as new when another one adds it.
- The expanding dots were tried twice and dropped (maintainer, 2026-12-20): the dots kept the plain look, one accent circle per page with alpha 1 for the current page and 0.32 for the others. This decision was superseded by `1368cb3d` on 2026-12-21, when the maintainer explicitly requested the expanding indicator.

Pitfalls found, worth remembering:

- A column of a joined table carries no type affinity, and `QueryBuilder` binds every argument as text. `BETWEEN 'a' AND 'b'` on such a column therefore matches nothing, because SQLite sorts every integer before every text: the range needs `CAST(? AS INTEGER)` on both bounds. Reproduced on a plain SQLite database before the fix, and the test `a newly synced repository uses product dates and skips missing old and future dates` now holds it down.
- A repository writes zero when its index does not date a product. `MIN(added)` over all repositories turned every app into "added in 1970" and emptied the list: the minimum ignores the zeros (`NULLIF(added, 0)`).
- Material has no `colorPrimary` or `colorOutline` attribute of its own: reading them from `com.google.android.material.R` does not compile. `androidx.appcompat.R.attr.colorPrimary` is the one the app already used.

### Closing

Merged into `custom` with a fast-forward and the branch deleted; `custom` was pushed and now matches `origin/custom`. The tag `v0.7.8-openstore.30` points to `e8fbcce0` (the docs commit of the batch, so it carries all nine commits), with version name `0.7.8-openstore.30` and versionCode `1_000_030`.

The release is published with `OpenStore-0.7.8-openstore.30.apk`. The maintainer confirmed the publication and its notes, and installed the release on the phone through Obtainium, which also proves the asset and the signature of the signed build (maintainer, 2026-12-20). The section of `CHANGELOG.md` is renamed to the published tag, with a new empty `## Unreleased` above it, and this closing is the documentation commit that follows.

Open points, not decided:

- [DA CONFERMARE] Nightly builds still appear in New apps. They are separate packages (`Kvaesitso Nightly`) whose first appearance can be recent, so the criterion is respected; filtering them out by name would be a new decision, and the maintainer does not consider it a problem for now.
- [DA CONFERMARE] The window is 30 days. Widening it to 60 or 90 is one constant in `Database.ProductAdapter.newApps` if the list looks too short on the device.

Next step proposed on 2026-12-20: the pending items of the feature plan below, in the order the maintainer chooses. The nearest candidates were the two panes on tablets, the accent color for those who do not use Material You, and the state of each repository (last sync and last error). The repository state item was chosen and implemented on 2026-12-21; see "Repository sync state" below.

## Repository sync state (2026-12-21)

Branch `feature/notes-and-repository-state`, created from `custom` (`1d0ae353`). The same branch first corrected these notes (`7c657813`). The implementation was merged into `custom` at `82f3133f`; this closeout records that merge and the post-merge checks. No push, tag, release or branch deletion was performed as part of the merge.

### Decisions (maintainer, 2026-12-21)

- Show the last sync **attempt**, not only the last successful index change, together with the last error. The first chosen UI was the repository details page.
- After seeing that page, the maintainer requested a status badge in the repository list too, under the address. Text and border surround the badge itself, not the whole row: green for a successful attempt, red for an error and gray for never synced.
- A successful retry must clear the previous error. A repository that has never been attempted stays gray even if an imported error string is present.

### Implementation

- `050b91df` adds `lastSync` and `lastError` at the end of `Repository`, with defaults, and serializes them in the existing repository JSON. Older data reads zero and an empty string; no `DB_LEGACY_VERSION` bump is needed. Repository backups use the same serializer.
- `a3dd5d9b` reports every completed attempt through `index/RepositorySyncState.kt`. For an enabled, non-deleted repository, success (a changed index or HTTP 304) clears the error and an error stores a readable message; cancellation writes nothing. `Database.RepositoryAdapter.recordSyncResult` reads and updates the latest row in a transaction, so newer index metadata is not overwritten. A repository disabled or deleted during the attempt is left unchanged.
- `5789f396` adds Last sync and Last error to `ui/repository/RepositoryFragment.kt` and the list badge to `ui/repository/RepositoriesAdapter.kt`. `ui/repository/RepositoryStateFormatter.kt` keeps the existing Recently updated format and its Unknown empty label; Last sync uses Never and Last error uses None.
- `colorSyncSuccess` is a dedicated theme attribute with Light and Dark colors, independent of the dynamic accent. It is defined in `app/src/main/res/values/attrs.xml`, `styles.xml` and the Light/Night base themes; Dynamic Light and Dark inherit it. The list text and MaterialCardView stroke use the same status color.
- New labels are in the default English resources, with the usual fallback for untranslated locales.

### Verification

| Commit | Report checks (assistant) | Device checks (maintainer) |
| --- | --- | --- |
| `050b91df` | 269 tests, 0 failures; lint 0 errors; debug APK built | Repositories opened and sync still worked |
| `a3dd5d9b` | 275 tests, 0 failures; lint 0 errors; debug APK built | Successful refresh and offline failure passed |
| `5789f396` | 282 tests, 0 failures; lint 0 errors; debug APK built | All UI checks below passed |

Final report details for `5789f396`: `RepositoryStateFormatterTest` has 5 passing tests and `RepositorySyncColorTest` has 2; the whole run has 282 tests with no failures or errors. Lint reports 0 errors, 87 existing warnings and 1 hint. An earlier APK-only refresh was not accepted as final verification: the maintainer reran `./gradlew testDebugUnitTest lintDebug installDebug` after the latest files, with `BUILD SUCCESSFUL` and installation on one device.

Device checks reported by the maintainer:

- Last sync is visible in the repository details; a successful retry shows a recent attempt and Last error = None.
- The list badge is green and clearly visible in both Light and Dark themes.
- Offline, the failed repository shows Last error with red text and border, without a crash and with existing data preserved.
- After a successful retry, the badge returns to green and the details page shows Last error = None.
- ByArchitect and Vela Maps show Never synced with gray text and border.
- Row taps still open the details. Portrait/landscape rotation, system insets, the last row and floating buttons, the Back gesture and the largest system font size all passed without overlap.

### Merge and final check

- Before the merge, the assistant verified a clean tree, `custom = origin/custom = 1d0ae353`, five commits ahead and no commits behind, with fast-forward checks passing for both local and remote `custom`. The maintainer requested the merge; `custom` fast-forwarded to `82f3133f`, without a merge commit, push, tag or branch deletion.
- After the merge, the maintainer ran `git branch --show-current`, `git status --short` and `./gradlew testDebugUnitTest lintDebug installDebug`. Results: `custom`, empty status, `BUILD SUCCESSFUL` and installation on one device. Report checks by the assistant: 282 tests with no failures or errors, and lint with 0 errors, 87 existing warnings and 1 hint.
- The post-merge device smoke check reported by the maintainer passed: the chosen repository details showed Last sync and Last error, a successful pull-to-refresh completed, the list badge was green with the updated attempt, and Last error was None.
- This closeout is a documentation-only commit on the feature branch for a fast-forward merge; no commit is made directly on `custom`.

### Push and backup verification

- On the maintainer's instruction, `custom` was pushed from `1d0ae353` to `df67fab3`; local `custom`, `origin/custom` and the remote ref were verified at the same commit. No tag or release was created, and the release was explicitly deferred.
- The maintainer reported that repository backup export/import works on device (2026-12-21). This closes the previous backup verification open point; serializer round-trip and old-JSON unit coverage also pass.

### Open points

- [DA CONFERMARE] Release date: deferred by the maintainer; no date has been chosen.
- The order of future feature-plan items remains a maintainer decision. The existing New apps nightly-build and 30-day-window questions above remain [DA CONFERMARE].

## Documentation closeout (2026-12-21)

### Done

- Repository sync state, its UI, tests and earlier documentation were merged and pushed at `df67fab3`; local `custom` matched `origin/custom` at this closeout.
- Post-merge build and installation, 282 unit tests, lint with 0 errors and the device smoke checks passed.
- The maintainer verified repository backup export/import on device, closing the previous backup open point.
- This branch updates `README.md`, `AGENTS.md`, `docs/CHANGES.md` and this file only; no application code or other files are changed.

### Missing

- At this closeout, the documentation branch still needs a fast-forward merge into `custom` and a push. It has not been pushed.
- No tag or release has been created; the release is deferred by the maintainer.
- Future feature-plan items, final screenshots and the suspended F-Droid submission remain open as described above.
- [DA CONFERMARE] After a future release is published, the maintainer still needs to check the device update through Obtainium or Tern, including preserved settings, repositories and favourites.

### Open decisions

- [DA CONFERMARE] Release date and whether any further changes should be included before it.
- [DA CONFERMARE] Order of the future feature-plan items. Existing New apps nightly-build and 30-day-window questions also remain open above.

### Next step

1. Review the documentation-only diff and run the verification block below. Continue only if its output matches the expected result.
2. Run the merge/push block. It updates `custom` only; it creates no tag and starts no release.
3. Delete `feature/documentation-closeout` only after the merge and a separate explicit confirmation.
4. Handle the release later, only on a new explicit maintainer instruction and following AGENTS.md.

### Commands

Verification block:

```sh
cd ~/git/openstore
git fetch origin
git status --short
git rev-list --left-right --count origin/custom...custom
git log --oneline origin/custom..feature/documentation-closeout
```

Expected: empty status, `0` behind and `0` ahead for `origin/custom...custom`, and only the documentation commit in the log. If the status is not clean or the counts are not `0` and `0`, stop and report the output.

Merge/push block, only after the expected verification output:

```sh
cd ~/git/openstore
git switch custom
git merge --ff-only feature/documentation-closeout
git push origin custom
```

Expected: `Fast-forward`, then `<old>..<new>  custom -> custom`. If the merge or push fails, stop and report the output; do not force push. No Gradle build is needed for these documentation-only edits because the application code was already verified at `df67fab3`.

## New apps carousel animations (2026-12-21)

Branch `feature/animation-polish`, created from `custom` at `68a38412`. The functional step is `1368cb3d` (`feat(explore): smooth New apps carousel transitions`); no merge, push, tag or release has been made.

### Implementation

- `ui/appList/ExpandingDotsIndicator.kt` draws the page dots on canvas. The active page is an 18dp pill and the others are 6dp circles with alpha 0.32. Its measured width reserves the expanded pill, so following the scroll invalidates the drawing without requesting layout.
- `ui/appList/NewAppsRail.kt` converts the snap view and its start distance into a continuous LTR/RTL page position. The outgoing and incoming dots share the expansion during manual drags and automatic turns.
- Automatic forward turns use a dedicated `LinearSmoothScroller`: 900 ms per page, proportional to distance, with `AccelerateDecelerateInterpolator` and the same final snap distances as `PagerSnapHelper`. Manual drag and fling timing is unchanged.
- The wrap from the last app page to the first does not rewind through the intermediate pages. A 500 ms `ValueAnimator` fades the rail and dots from 1 to 0 to 1 and restores the first page at the midpoint. A touch, a data bind or detaching the header cancels the animator and restores full opacity; the automatic countdown waits for the fade to finish.
- `explore_header.xml` hosts the custom indicator. `NewAppsPagesTest` covers continuous positions, automatic duration and wrap selection; `ExpandingDotsIndicatorTest` covers expansion weights and layout/width stability.

### Verification

- The maintainer ran `./gradlew testDebugUnitTest lintDebug installDebug` after the final fade change and reported the result as perfect. The assistant read the resulting reports, without rerunning them: 288 tests, 0 failures and 0 errors; lint 0 errors, 87 existing warnings and 1 hint. The debug APK and test reports are newer than the application sources.
- Device checks reported by the maintainer: manual dot transitions perfect; 900 ms automatic forward turns perfect; wrap direction correct; final 500 ms fade perfect, including rotation.
- The maintainer subsequently confirmed both a touch interrupting the 500 ms fade and the explicit light/dark check (2026-12-21).

### Next step

The fast-scroller step was followed by the shared FAB step, recorded in "Shared FAB transitions and search submit" below.

## Fast scroller stabilization (2026-12-21)

Branch `feature/animation-polish`. The functional step is `f78c13b9` (`fix(widget): stabilize fast scroller across lists`); no merge, push, tag or release has been made.

### Causes and implementation

- The previous code recomputed a uniform `itemHeight` from the first child on every move and draw. Date headers and multiline rows changed the range, thumb height and offset together, producing a feedback loop with size and position jumps. The pressed selector also switched its intrinsic width immediately, and the release had no gradual return.
- A pixel-delta `scrollBy` approach was discarded after the maintainer reported an Explore ANR. The log showed input dispatching timeouts and high main-thread CPU use, so the final implementation uses direct adapter scrolling instead of long pixel-scroll layout chains.
- Final geometry is item-based and frozen for each visible session. The current offset uses the first visible position plus its in-row fraction; a drag maps the handle fraction to an adapter position and a small in-row offset through `LinearLayoutManager.scrollToPositionWithOffset`. Headers and rows of different heights no longer drive a uniform-height calculation.
- The pressed handle stays fixed at 12dp with the accent color during the drag. Release or cancel uses one 150 ms animator to interpolate the width and crossfade two independent, mutated drawable instances back to 8dp and the outline color.
- `ui/appList/ListControls.kt` supplies `hasApps` from `AppListFragment` and `NewAppsFragment`. The handle is drawn only when apps overflow the viewport, even by one row; empty and short lists clear stale geometry and hide it immediately. `FastScrollerGeometryTest` adds six tests for geometry, overflow, item mapping and width interpolation.

### Verification

- The maintainer ran `./gradlew testDebugUnitTest lintDebug installDebug` on the final code. The assistant read the reports without rerunning them: 294 tests, 0 failures and 0 errors; lint 0 errors, 87 existing warnings and 1 hint. The debug APK and reports are newer than the application sources.
- Device checks reported by the maintainer: Explore dragging without freeze, ANR or crash; rapid direction changes in Explore; Explore pull-to-refresh after a fast scroll; stable New apps dragging and gradual release; Installed dragging and release; Updates with an empty list showing no handle.
- [DA CONFERMARE] Updates with rows and fast-scroller behavior during rotation were not tested: Updates was empty and rotation was not separately reported for this step.

### Next step

The shared FAB step is committed at `bd707c1f`; see the next section for implementation, verification and merge commands.

## Shared FAB transitions and search submit (2026-12-21)

Branch `feature/animation-polish`. The functional step is `bd707c1f` (`fix(ui): smooth shared list controls`), committed after the successful debug build and the device checks below. The maintainer has explicitly requested merge, push and release after the documentation closeout.

### Causes and implementation

- The search FAB used Material `show()`/`hide()` and became `GONE`; the arrow was constrained to it, so ConstraintLayout moved the arrow during scrolling. The arrow visibility was also written from `onScrolled`, and the bottom bar changed the container height at the ends of its own animation.
- `ListFabController` now owns the shared state and one cancellable `ValueAnimator` per FAB. It animates only alpha, scale and `translationY`, starts only for a changed per-view target, reverses from the current values and coalesces the callbacks of each scroll event. Hidden FABs stay `INVISIBLE`; the arrow has the search slot as its base and moves above it only when both are visible. Container-bottom deltas are compensated graphically.
- `recycler_view_with_fab.xml` gives both FABs the same bottom/end constraints and margins. `ListFabStateTest` covers top, down, up, disabled and empty states plus the arrow resting position; `ScrollToTopLayoutTest` covers equal slots, retained sizes and visibility changes without layout requests.
- `TabsFragment.setNavigationHidden` updates the FABs before returning for a `NavigationRailView`: the landscape rail stays fixed, while the FAB behavior matches portrait. Explicit search submit (Enter or the keyboard action) calls the same `scrollListToTop()` as the arrow on the active list; ordinary typing keeps its position.

### Verification

- Final reports read by the assistant, without rerunning Gradle: **300 tests, 0 failures and 0 errors**; lint **0 errors**, 87 existing warnings and 1 hint. The debug APK and reports are newer than the application sources.
- Device checks reported by the maintainer: Explore down/up transitions, rapid direction changes, arrow tap and rotation; Installed transitions; full New apps transitions and search submit; landscape behavior after the rail fix; Explore and New apps search submit returning to the first row; typing without submit preserving position; Updates with no updates deferred by the maintainer.
- [DA CONFERMARE] Updates with rows, Update all and fast-scroller behavior during rotation were not tested in this step because the maintainer had no updates and explicitly postponed that check. No light/dark FAB-specific check was reported; the earlier carousel light/dark check is not counted as FAB verification.

### Verification and merge commands used

The following blocks record the final verification and merge preparation used for this step. The annotated tag `v0.7.8-openstore.31` was subsequently created on `custom` at `b52eac21` and pushed.

Final verification, after the documentation commit:

```sh
cd ~/git/openstore
git branch --show-current
git status --short
./gradlew testDebugUnitTest lintDebug installDebug
```

Expected: `feature/animation-polish`, empty status (excluded files do not appear), `BUILD SUCCESSFUL` and installation on one device.

Pre-merge check:

```sh
cd ~/git/openstore
git fetch origin
git status --short
git rev-list --left-right --count origin/custom...HEAD
git rev-parse custom origin/custom
git log --oneline origin/custom..feature/animation-polish
```

Expected: empty status, zero behind and only the animation branch commits ahead; the two `rev-parse` lines are identical. If `custom` moved or the status is not clean, stop and report the output.

Merge and push, only after the expected pre-merge output:

```sh
cd ~/git/openstore
git switch custom
git merge --ff-only origin/custom
git merge --ff-only feature/animation-polish
git push origin custom
```

Expected: fast-forward merges and `<old>..<new>  custom -> custom`. Do not force push. The tag/release block follows only after the merged `custom` and the public release numbers have been checked.

## Release 31 closeout (2026-12-21)

### Done

- `custom` was merged and pushed at `b52eac21`; local `HEAD`, `custom`, `origin/custom` and the remote branch were verified at that commit. The annotated tag `v0.7.8-openstore.31` was pushed on the same commit with message `OpenStore 0.7.8 openstore.31`.
- The final debug verification reported `BUILD SUCCESSFUL` and installation on one device. Reports read by the assistant: 300 tests, 0 failures/errors; lint 0 errors, 87 existing warnings and 1 hint.
- The maintainer reported a successful release build and update installation through Obtainium. This is a maintainer device result, not a direct API verification by the assistant.
- This closeout changes documentation only: `CHANGELOG.md` renames the released section to `v0.7.8-openstore.31` and adds a new empty `## Unreleased`; `README.md`, `AGENTS.md`, `docs/CHANGES.md`, `docs/FDROID.md` and this file record the release state and remaining checks.

### Open points and decisions

- Closed (2026-12-23): the release is published, not a draft, with the asset `OpenStore-0.7.8-openstore.31.apk` (5,994,396 bytes); the maintainer ran the verification block below and reported the expected output — the tag run is `completed` with `conclusion=success` at `b52eac21`, and the published body carries the `.31` changelog entries. The publication and the asset were also checked directly on the public API by the assistant.
- [DA CONFERMARE] Preservation of settings, repositories and favourites after the Obtainium update was not separately reported.
- [DA CONFERMARE] Updates with rows, Update all and fast-scroller behavior during rotation remain untested because there were no updates. No FAB-specific light/dark check was reported.
- `feature/animation-polish` is deleted, locally and remotely (verified 2026-12-23). `feature/documentation-closeout` and `feature/release31-verification` are deleted too, with the maintainer's explicit confirmation: the checkout holds `custom` only, matching the remote. F-Droid submission stays suspended. No application code is changed by this closeout.

### Next step and commands

1. Done: the documentation commit is pushed and the public verification block returned the expected output (maintainer, 2026-12-23).
2. [DA CONFERMARE] On the device, check Updates with rows when available, Update all, fast scrolling during rotation, FABs in both light and dark themes, and preservation of settings/repositories/favourites after the Obtainium update.
3. Done: with the maintainer's explicit confirmation, `feature/documentation-closeout` and `feature/release31-verification` are deleted; the checkout holds `custom` only. The next feature remains the maintainer's choice from the queue above.

Documentation push:

```sh
cd ~/git/openstore
git branch --show-current
git status --short
git log --oneline -3
git push origin custom
```

Expected: `custom`, empty status, `docs: close release 31 documentation` at the top, then `<old>..<new>  custom -> custom`.

Public workflow and release verification:

```sh
cd ~/git/openstore
curl -fsSL 'https://api.github.com/repos/PicciHud/openstore/actions/runs?per_page=10' | python3 -c '
import json, sys
for run in json.load(sys.stdin).get("workflow_runs", []):
    print(run.get("id"), run.get("name"), run.get("status"), run.get("conclusion"), run.get("head_sha"), run.get("html_url"))
'
curl -fsSL 'https://api.github.com/repos/PicciHud/openstore/releases/tags/v0.7.8-openstore.31' | python3 -c '
import json, sys
release = json.load(sys.stdin)
print("tag", release.get("tag_name"), "draft", release.get("draft"), "target", release.get("target_commitish"))
print("body:\n" + (release.get("body") or ""))
for asset in release.get("assets", []):
    print("asset", asset.get("name"), asset.get("size"), asset.get("digest"), asset.get("browser_download_url"))
'
```

Expected: the tag run is `completed` with `conclusion=success` and SHA `b52eac21…`; the release is not a draft, its body contains the `.31` changelog entries, and the APK asset is `OpenStore-0.7.8-openstore.31.apk`. Any mismatch stays `[DA CONFERMARE]` and must be reported before another release attempt.

## Release 31 verification (2026-12-23)

Branch `feature/release31-verification`, created from `custom` (`fdd20e11`). Documentation only: this section records what the assistant verified after the maintainer pushed the release 31 closeout. No application code changes, so no Gradle build is needed.

### Verified by the assistant (2026-12-23)

- Public API: the release of the tag `v0.7.8-openstore.31` is published, not a draft, target `custom`, with the asset `OpenStore-0.7.8-openstore.31.apk` (5,994,396 bytes). Its body opens with the fork intro ("Hard fork of Droid-ify **0.7.8** plus development commits up to `1e1550ba`") and the heading `## Changes since v0.7.8-openstore.30`.
- Repository: local `custom` and `origin/custom` are both at `fdd20e11`, with a clean working tree; the only remote branch is `custom`. `feature/animation-polish` is deleted, locally and remotely. `feature/documentation-closeout` still exists locally at `68a38412`, an ancestor of `custom`: already merged, deletable.

### Still open

- [DA CONFERMARE] Device checks: Updates with rows, Update all, fast scrolling during rotation, FABs in both light and dark themes, and preservation of settings, repositories and favourites after the Obtainium update.

### Commands (maintainer)

Verify the public workflow and release (no login needed):

```sh
cd ~/git/openstore
curl -fsSL 'https://api.github.com/repos/PicciHud/openstore/actions/runs?per_page=10' | python3 -c '
import json, sys
for run in json.load(sys.stdin).get("workflow_runs", []):
    print(run.get("id"), run.get("name"), run.get("status"), run.get("conclusion"), run.get("head_sha"), run.get("html_url"))
'
curl -fsSL 'https://api.github.com/repos/PicciHud/openstore/releases/tags/v0.7.8-openstore.31' | python3 -c '
import json, sys
release = json.load(sys.stdin)
print("tag", release.get("tag_name"), "draft", release.get("draft"), "target", release.get("target_commitish"))
print("body:\n" + (release.get("body") or ""))
for asset in release.get("assets", []):
    print("asset", asset.get("name"), asset.get("size"), asset.get("digest"), asset.get("browser_download_url"))
'
```

Expected: the tag run is `completed` with `conclusion=success` and SHA `b52eac21…`; the release is not a draft, its body contains the `.31` changelog entries, and the APK asset is `OpenStore-0.7.8-openstore.31.apk`. Report the output so it can be recorded here; any mismatch stays `[DA CONFERMARE]` and must be reported before another release attempt.

Pre-merge check of this documentation branch:

```sh
cd ~/git/openstore
git fetch origin
git status --short
git rev-list --left-right --count origin/custom...custom
git log --oneline origin/custom..feature/release31-verification
```

Expected: empty status, `0	0`, and only the documentation commit in the log. If the status is not clean or the counts are not `0` and `0`, stop and report the output.

Merge and push, only after the expected pre-merge output:

```sh
cd ~/git/openstore
git switch custom
git merge --ff-only feature/release31-verification
git push origin custom
```

Expected: `Fast-forward`, then `<old>..<new>  custom -> custom`. Do not force push. The push of `custom` starts no workflow.

Branch cleanup, only after a separate explicit confirmation (`-d` deletes only branches already merged into `custom`):

```sh
cd ~/git/openstore
git branch --list
git branch -d feature/documentation-closeout feature/release31-verification
git branch --list
```

Expected: the first list shows `custom`, `feature/documentation-closeout` and `feature/release31-verification`; then two `Deleted branch …` lines; the second list shows `custom` only.

### Result (2026-12-23)

- The maintainer ran the four blocks in order and reported that every output matched the expected one: the tag run is `completed` with `conclusion=success` at `b52eac21`, the release is not a draft, its body carries the `.31` changelog entries, and the asset is `OpenStore-0.7.8-openstore.31.apk`. This closes the workflow and notes [DA CONFERMARE] items above; the release-side verification of release 31 is complete.
- The documentation branch was fast-forwarded into `custom` and pushed; the assistant verified local and remote `custom` at `7ab4e1eb`, with a clean working tree.
- With the maintainer's explicit confirmation, `feature/documentation-closeout` and `feature/release31-verification` were deleted; the assistant verified that the checkout and the remote hold `custom` only.
- This result section is documentation only, committed on `feature/release31-result` from `custom` (`7ab4e1eb`) and not merged yet.

## Launcher, icons and predictive back (2026-12-23)

Branch `feature/back-shortcuts-icons`, created from `custom` (`8b42039c`). One functional commit per step, each verified with `./gradlew testDebugUnitTest lintDebug installDebug` (the assistant read the reports: 319 tests, 0 failures, 0 errors; lint 0 errors) and with device checks by the maintainer, before its commit.

| Commit | Step | Device checks (maintainer) |
| --- | --- | --- |
| `85d43e4e` | Launcher shortcuts published only when they change: skip by ids, labels, intents and an icon marker in the categories, off the main thread, replacing only the app's own ids; `LauncherShortcutsTest` (9 tests) | Shortcuts present at first start and after restarts; logcat tag `LauncherShortcuts` prints `published` once and `unchanged` later; LeakCanary's `Leaks` shortcut survives |
| `5b45cb74` | Vector shortcut icons: `ic_shortcut_search`/`ic_shortcut_updates`, black glyph on a white circle, no border, `Icon.createWithResource` | Icons legible on light and dark launchers; both shortcuts work; marker bumped through `v2`-`v4` after the maintainer asked for white background, no border, a new `ic_update` glyph and larger glyphs (80% of the circle) |
| `d1ed9e74` | Size-independent catalog icon colors: analysis on a canonical 128px probe; the same icon now paints the same background in list, detail and rail | Immich shows the same color in every screen |
| `76173287` | Representative icon color: chroma-weighted hue bins for the fill behind a logo, with the tiny-detail guard; `catalogColor` shares the mapping | Somn, Photo Light Meter and CamsDanXi show the icon's characteristic color; catalog scroll without regressions |
| `19727f02` | Predictive back for the page close: the page slides two fifths of its width and shrinks, the tabs are revealed under one page, commit continues the motion, cancel springs back; `PagePopMotionTest` (3) and two `PageStackTest` preview tests | Preview and cancel, full close, toolbar arrow, two pages, sheets, double back, rotation |

### Decisions (maintainer, 2026-12-23)

- Version marker in the shortcut categories (no extra stored state); publication also in a background coroutine.
- Shortcut look: black glyphs on a white circle without border, vector, with the same search magnifier and the existing `ic_update` glyph, enlarged after the first device check.
- Icon colors: canonical 64px analysis was planned, the implementation measures a 128px probe; the maintainer accepted that some tiles change color.
- Predictive back confirmed, superseding the drop of 2026-12-14; larger movement and pre-show of the underlying content requested after the first device round.

### Pitfalls found, worth remembering

- `ShortcutInfo` does not expose `getIcon()` publicly: the shortcut test asserts the icon through `buildIcon`, not through the published info.
- `ShortcutManager.setDynamicShortcuts` replaces the whole list, which removed LeakCanary's debug shortcut at every start; the skip check must also ignore foreign ids (LeakCanary republishes its own).
- `setDynamicShortcuts` publishes even when nothing changes, but `getDynamicShortcuts` returns everything the package published, so the comparison must be scoped to the app's own ids.
- The pre-show of the tabs during a back gesture makes the tabs visible while a page is still on top: without a rule, the tabs would claim Back mid-gesture and the system would cancel it. The tabs now take Back only while no page is on top, and `MainActivity` makes them re-evaluate after every page change, because closing a pre-shown page causes no hidden change — that missing refresh made Back close the app instead of the search (fixed and device-verified).
- Resampling an icon blends its edges, so a color measured on the upscaled probe is no longer exactly the source color: the rail reads the rendered tile, which is at one fixed size, and exact expectations stay exact.

### Open items

- The sheet dismiss with the back gesture was part of the device checks; the maintainer reported everything fine but did not name the sheets separately. [DA CONFERMARE]
- No release for this work yet: the tag and the release checks follow the maintainer's instruction.

### Status and next step

Done: the five functional steps and their documentation (`85d43e4e`..`f2cc1a2d` on `feature/back-shortcuts-icons`), each one verified with `./gradlew testDebugUnitTest lintDebug installDebug` (the assistant read the reports: 319 tests, 0 failures; lint 0 errors) and with device checks by the maintainer before its commit. The maintainer then fast-forwarded `custom` to the branch, verified by the assistant: the branch is an ancestor of `custom`, which is 7 commits ahead of `origin/custom` and 0 behind. The closeout documentation was committed on `custom` (`33d51b2d`), as the release 31 closeout was. Not done: the push, the deletion of `feature/back-shortcuts-icons`, and a release. Open: the sheet check below and, only if a release is published, the update check through Obtainium. Next step: the maintainer pushes `custom` and decides whether to tag the release with the blocks below.

### Merge, push and release

The pre-merge check and the fast-forward merge below were run by the maintainer on 2026-12-23; the blocks stay as the record of the procedure. The push and the release follow.
Pre-merge check:

```sh
cd ~/git/openstore
git fetch origin
git status --short
git rev-list --left-right --count origin/custom...custom
git log --oneline origin/custom..feature/back-shortcuts-icons
```

Expected: empty status, `0	0`, and the seven commits of the branch (five functional and two documentation). If anything differs, stop and report the output.

Merge and final check:

```sh
cd ~/git/openstore
git switch custom
git merge --ff-only feature/back-shortcuts-icons
./gradlew testDebugUnitTest lintDebug installDebug
```

Expected: `Fast-forward`, then `BUILD SUCCESSFUL` and `Installed on 1 device`. The documentation reaches the public repository through this push of `custom`; there is no separate push of the feature branch.

Push of `custom` (starts no workflow: `build-release.yml` runs only on a `v*` tag or a manual dispatch):

```sh
cd ~/git/openstore
git push origin custom
```

Expected: `<old>..<new>  custom -> custom`.

Tag for the release (highest published number 31 plus one), which starts `build-release.yml` on GitHub:

```sh
cd ~/git/openstore
BASE=$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([0-9.]+)"[[:space:]]*$/\1/p' app/build.gradle.kts)
LAST=$(git tag --list 'v*-openstore.*' | sed -nE 's/^v[0-9.]+-openstore\.([0-9]+)$/\1/p' | sort -n | tail -1)
TAG="v$BASE-openstore.$((LAST + 1))"
echo "$TAG"
```

Expected: `v0.7.8-openstore.32`. Run this block in the same terminal as the next one, which uses `TAG`:

```sh
cd ~/git/openstore
git tag "$TAG" custom
git push origin "$TAG"
```

Expected: `* [new tag]  v0.7.8-openstore.32 -> v0.7.8-openstore.32`. The tag push starts the workflow **Build OpenStore release** under the repository's Actions page (no GitHub CLI is installed): follow the run there, with its `build` and `sign-release` jobs. When it ends, the release page lists `OpenStore-0.7.8-openstore.32.apk` with notes taken from the `## Unreleased` section committed above.

Public check after the run, then the update on the device through Obtainium or Tern:

```sh
cd ~/git/openstore
curl -s https://api.github.com/repos/PicciHud/openstore/releases/latest | grep -E '"(tag_name|name|published_at)"'
```

Expected: the new tag, `OpenStore-0.7.8-openstore.32.apk` and the publication date. Only after the release is public, rename `## Unreleased` in `CHANGELOG.md` to the published tag and add a new empty `## Unreleased` above it, in a documentation commit on `custom` after the maintainer's approval of the flow.

### Release 32 outcome (2026-12-23)

- The maintainer pushed `custom` (verified by the assistant: `origin/custom` and `custom` at `0632111b`, 0 commits apart) and the annotated tag `v0.7.8-openstore.32`, which started the release workflow on GitHub.
- The maintainer reports a successful build and a successful update installation through Obtainium. An Obtainium installation proves the published APK asset and its signature; it is a maintainer device result, not a direct check by the assistant.
- [DA CONFERMARE] Direct public-API verification of the workflow conclusion and of the release body against the changelog preview: the network filter of the assistant's environment blocked the API this time. The maintainer can run the `curl` block above (expected: the new tag, `OpenStore-0.7.8-openstore.32.apk`, the publication date) and report the output.
- [DA CONFERMARE] The sheet dismiss with the back gesture was never named separately in the device reports.
- This closeout renames `## Unreleased` in `CHANGELOG.md` to the published tag and adds a new empty `## Unreleased` above it; it changes documentation only.
- The merged branch `feature/back-shortcuts-icons` (last commit `f2cc1a2d`) was deleted by the maintainer with his explicit confirmation and verified by the assistant: the checkout and the remote hold `custom` only, at the same commit, with the release 32 documentation pushed.
- Remaining: the queue of the feature-plan items, in the order the maintainer chooses.

## Self-update (2026-12-24)

Branch `feature/self-update`, created from `custom` (`1607f0cb`). OpenStore checks its own updates on GitHub Releases, separate from the F-Droid repository apps. The original six functional commits below were each verified with `./gradlew testDebugUnitTest lintDebug installDebug` (maintainer) and device checks before the next one started. The later review fixes changed some initial behavior; the final state is recorded in the hardening table and decisions below.

| Commit | Step | Verification |
| --- | --- | --- |
| `7bc6f37c` | Settings persistence: `SelfUpdateInterval` enum, `selfUpdateEnabled`, `selfUpdateInterval`, `lastSelfUpdateCheck` | Build, 4 new tests |
| `7dfda07f` | `SelfUpdateRelease` model + `SelfUpdateChecker` (conditional ETag request, typed errors) + `selfUpdateEtag` | Build, 22 new tests (MockWebServer) |
| `142f5dea` | `SelfUpdateManager` (one check end to end, persists ETag/last check/pending release) + Settings section with switch, frequency and Check now | Build, 9 new tests; device: section, switch, frequency dialog, manual check snackbar "Update available: 0.7.8-openstore.32" (debug versionCode 780 compares older than every release, on purpose for testing), persistence after restart, rotation |
| `27229e4e` | `SelfUpdateWorker` (periodic, network constraint, enabled re-check, retry only on connection/timeout) + `self_update` notification channel, posted only for versions not already known + scheduling observer in `Droidify.kt` | Build, 7 new tests; device: logcat shows cancel on switch off, immediate first run after scheduling, `new: true` on fresh state |
| `22446313` | `SelfUpdateFragment` detail page (versions + markdown release notes via Markwon, Apache-2.0, maintainer approved) + `ACTION_SELF_UPDATE` + tappable Settings row | Build (debug and release), 0 new tests; device: row, page, formatted notes with clickable link, Markwon in third-party licenses, rotation and themes |
| `b06ad309` | Download-verify-install flow: `SelfUpdateViewModel` + `SelfUpdateApkVerifier` (SHA-256 vs GitHub asset digest, package name, version code, signature vs the release certificate pinned from SIGNING.md) + `ACTION_INSTALL_PACKAGE` with FileProvider URI | Build, 9 new tests; device: button, progress, system install dialog, cancel and retry path |

### Review hardening (2026-12-24/25)

| Commit | Final change | Verification |
| --- | --- | --- |
| `c0722d2e` | Initial settings emission keeps existing periodic work (`KEEP`); real preference changes use `UPDATE`, avoiding process-start schedule resets and immediate duplicate checks | Maintainer device: two restarts logged `KEEP` without `Running self-update check`; a frequency change logged `UPDATE`. Two scheduling tests initially failed because the WorkManager companion was mocked statically; fixed by `f9d30b86` |
| `f9d30b86` | Test-only fix: mock `WorkManager.Companion` with `mockkObject`, matching the Kotlin call path | Focused tests and full maintainer build passed |
| `e8caac07` | `SelfUpdateManager` mutex serializes manual and automatic checks; automatic enabled/due state is rechecked inside the same lock, suppressing duplicates | 26 focused tests and full maintainer build passed; device: manual check with automatic OFF worked, and re-enabling after a recent check logged `Automatic check not due, skipping` |
| `98b2ffaa` | Automatic checks default OFF; only 12 hours/daily/weekly are selectable and legacy or unknown stored values fall back to daily; opt-in uses the existing battery-freedom request/banner and the worker reuses `SyncPreference` constraints | Full maintainer build/install and device checks passed: three frequencies, 12-hour `UPDATE`, battery popup **Allow** dismisses the banner, fresh state OFF cancels the worker, manual check still works |
| `7cc2f224` | Persists `selfUpdateRateLimitReset`; parses `X-RateLimit-Reset` and `Retry-After` as seconds or HTTP date; automatic checks skip until the reset, successful responses clear it, manual checks ignore backoff | 62 focused tests and full maintainer build/install passed; device imported a future reset: OFF → ON logged `Automatic check not due, skipping`, while manual check returned **Update available**. Temporary files were removed and settings restored |
| `ebd4d559` | Sanitizes persisted ETags with OkHttp header validation and a 1024-character limit; invalid values are cleared; request construction is inside `try`; manual SettingsViewModel uses `try/catch/finally` and always clears its busy state | 38 focused tests and full maintainer build/install passed; device imported an invalid newline ETag: manual checks succeeded and the button became reusable, with no worker logs while automatic checks were OFF. The arbitrary-exception path remains an open device check below |
| `ae028a36` | Download job, file and install event belong to a release version code; pending-release change/removal cancels obsolete work and deletes its stale file; the fragment rechecks identity before opening the installer | 4 focused tests and full maintainer build/lint/install passed; device: normal download → verification → system installer succeeded and installation was cancelled. Race cases are covered by unit tests; device reproduction remains open below |
| `034d10b9` | The ViewModel observes `settingsRepository.data` while the fragment is paused; stored pending state is re-read after verification and before every fragment installer handoff | 5 focused ViewModel tests and full maintainer build/lint/install passed; device: normal download → verification → installer and cancellation succeeded. Background device race not forced |
| `d4c7aed9` | A completion generation inside the manager mutex suppresses an automatic call that waited for any completed check, including a failure; later calls follow normal due/retry rules | 22 Manager + 12 Worker focused tests and full maintainer build/lint/install passed; device: manual check, reusable button and no crash. A real 403 race was not forced |
| `4dfa3e8d` | `reconcilePendingRelease()` uses the manager mutex and runs at process start and on `MainActivity` resume, clearing a pending release no longer newer than the installed app without network | 24 Manager tests and full maintainer build/lint/install passed; device: startup and manual check succeeded, and the newer debug pending release was retained. Actual signed self-update clearing was not forced |
| `8ea27397` | Download/verification exceptions delete the file and expose an error/retry state; `CancellationException` is rethrown; added a verification-error message | 7 ViewModel tests and full maintainer build/lint/install passed; device: offline **Download failed/Retry**, then online retry → verification → installer succeeded and installation was cancelled. Verifier `IOException` was not forced on device |
| `624d5ac7` | Normal outcomes and non-cancellation exceptions advance the completion generation inside the manager mutex; cancellation does not. This closes the exceptional-manual waiter duplicate found by the follow-up review | 25 Manager + 12 Worker focused tests (37 total) and full maintainer build/lint/install passed; device: manual check succeeded |
| `654f713e` | Download identity now includes the APK asset and a UUID generation; job, progress, verification and failure guards use that generation and filenames are unique, covering same-version replacements and A → B → A sequences | 9 ViewModel tests and full maintainer build/lint/install passed; device: normal download → verification → installer succeeded. Same-version and A → B → A device reproduction was not forced |
| `3d0e3f46` | Shared `OkHttpDownloader` uses `supervisorScope`/`async`; caller cancellation calls `Call.cancel()` in `finally`, while ordinary network errors keep their existing `NetworkResponse` mapping | 11 downloader + 9 ViewModel focused tests (20 total) and full maintainer build/lint/install passed; device: self-update succeeded, online repository sync succeeded and offline sync showed a failure notification without crashing. The final approach replaced a completion handler that fired too late |

The branch now adds **93 unit tests** in total: 92 self-update tests and one shared downloader test. The final full maintainer build at `3d0e3f46` passed all tests, lint and debug installation.

### Decisions (maintainer, 2026-12-24/25)

- Version comparison uses the version code (`1_000_000 + N` parsed from the tag), not the version name; debug builds (versionCode 780) therefore always see a release as newer, which is used to test the flow.
- The notification is posted only when the found release was not already known (`isNew`), so the same version is never re-notified at every periodic run.
- Release notes render as markdown with Markwon (`io.noties.markwon:core`, Apache-2.0, Maven Central, no JitPack), approved by the maintainer; the third-party notices list gained the entry.
- The README "Current release" line was removed at the maintainer's request: it went stale at every release.
- Installation always goes through the system confirmation (`ACTION_INSTALL_PACKAGE`); the verified APK is handed over only while it still belongs to the displayed pending release. On debug builds the release APK installs as a separate app (different package name), on release builds it is a true update.
- The maintainer chose automatic checks **off by default**, only **12-hour, daily and weekly** frequencies, and a manual check that remains available in every state.
- On opt-in the maintainer chose to open the existing battery-optimization popup; the existing Settings banner and `SyncPreference` work constraints are reused rather than duplicated.
- The maintainer approved all four pre-merge review fixes: scheduling/duplicate checks, GitHub rate-limit backoff, invalid-ETag/manual-failure robustness and stale-download invalidation.
- After the second review, the maintainer chose an **essential-fix scope**: stale installs after background pending changes, duplicate automatic checks after failed manual checks, stale pending releases after installation, and download/verification exceptions. Other observations remain explicitly deferred below.
- After the asset/generation and blocking-call fixes, the maintainer explicitly accepted a local merge with the remaining minor issues and both predictive-back gaps deferred to follow-up work. Push, tag and branch deletion were not included in that approval.

### Pre-merge review

- On the pre-fix diff, Sunfire completed **29/29 files with 15 sub-agents and 0 security findings**. Manual review found the original four correctness/rate-limit issues recorded above. A second independent targeted review then found additional correctness/robustness issues: the four approved essential fixes are recorded in the table, and the remaining observations are listed under **Deferred findings** rather than presented as fixed. The follow-up review found one exceptional-completion blocker in `d4c7aed9`; `624d5ac7` fixes it with a regression test and a successful full build. No additional blockers were reported in the other essential paths. Final independent review of `654f713e` and `3d0e3f46` found no blockers. Builds and device checks ran on the same working tree immediately before `3d0e3f46`; no code changed afterward. The maintainer explicitly accepted the remaining deferred items for follow-up.
- No token, password or private key was found in the changed files. The pinned release certificate SHA-256 is public identity, not a secret. Generic workspace credential scans were blocked by the environment's approval policy, so a complete automated secret scan is **not** claimed.
- Unauthenticated GitHub REST quota is **60 requests/hour per egress IP**; conditional 304 responses do not consume the primary quota. Opt-in frequencies, duplicate suppression and persistent backoff reduce repeated requests, and no GitHub token is embedded in the app.

### Open points

- [DA CONFERMARE] The self-update notification was never seen on the maintainer's device: the worker runs, finds the update (`new: true`) and calls `notify()` without errors (instrumented logging proved the call completes), but the system registers no notification record (id 8) and the shade shows nothing. The app-side call completes and a Robolectric test records the posting; the `self_update` channel exists with importance LOW and is not blocked, POST_NOTIFICATIONS is granted, app importance is DEFAULT and appops allows it. Other notifications from the same debug app (channel `updates`, posted by SyncService) do appear. End-to-end device posting therefore remains unverified. Left aside at the maintainer's request; re-verify on a release build without LeakCanary and, if it still does not show, capture `NotificationService:V` logs during a fresh posting.
- [DA CONFERMARE] A real GitHub 403/429 response with rate-limit headers was not forced on the device. Header parsing and backoff are unit-tested; device verification used an imported future reset and confirmed both automatic skipping and a successful manual check. The failed-manual/automatic-waiter race is also unit-tested but was not reproduced with a real 403.
- [DA CONFERMARE] The arbitrary-exception path of `SettingsViewModel.checkSelfUpdate()` was not forced on the device. Its `try/catch/finally` is statically verified, and the invalid-ETag device checks confirmed that the manual button becomes reusable.
- [DA CONFERMARE] Background pending changes, same-version asset replacement, A → B → A and installer-handoff races were not forced on the device. Nine ViewModel unit tests passed, including repository-driven changes, asset identity, unique generations and the latest-stored-pending recheck; normal device download → verification → installer and offline/retry flows succeeded. The shared downloader also passed 11 unit tests, including blocked-call cancellation, plus online and offline device sync checks.
- [DA CONFERMARE] A verifier `IOException` was not forced on the device. Its unit test proves the error state and file deletion; the device separately proved offline **Download failed/Retry** and a successful online retry.
- [DA CONFERMARE] Cancellation while `BufferedSource.read()` is blocked, explicit response/sink closure, cancellation through every shared downloader consumer and a real old OkHttp call during same-version or A → B → A replacement were not integration-tested. `headCall()` is unchanged and outside the new cancellation wrapper.
- [DA CONFERMARE] A signed release build updating an existing release installation has not been tested with this feature yet, including pending-row clearing after the update. The debug device check passed; because the package name differs, Android showed the release APK as a separate app and the maintainer cancelled the installation.
- [DA CONFERMARE] F-Droid submission stays suspended; whether a self-update mechanism conflicts with a future F-Droid submission is an open question for the maintainer (F-Droid policy on self-updating apps), not decided here.

### Deferred findings (accepted for follow-up)

- Deep-stack predictive back from the self-update release-notes page to Settings has no real destination preview: `PageStack` removes the previous page and `revealHomeForPreview()` only handles `records.size == 1`. The follow-up fix belongs in `PageStack` and must coordinate previous-page preview with commit and cancel; simply removing the size guard would show the wrong destination.
- The full New apps screen is a child of `TabsFragment`, with intentional search-first ordinary Back, but it has no predictive callbacks toward Explore. The follow-up fix belongs in `TabsFragment`, should preserve search-first Back and should be done on a dedicated branch.
- Clearing the ViewModel without a pending-release change can leave a partial APK; no `onCleared()` cleanup was added.
- Numeric `Retry-After` is measured from request start, new response ETags are sanitized only on the next read, and importing a null `lastSelfUpdateCheck` does not remove the previous key.
- Process death between an interval commit and its `UPDATE` can retain the previous periodic interval because startup uses `KEEP` without reconciling the existing request.

The maintainer explicitly accepted deferring these items for follow-up and a local merge. They remain open work, not fixed behavior or merely untested cases; they are not claims of a signature bypass or leaked credentials.

### Merge verification (2026-12-25)

- The maintainer ran `git checkout custom`, `git merge --ff-only feature/self-update` and `./gradlew testDebugUnitTest lintDebug installDebug`, and reported that everything succeeded. The build result is maintainer-reported, not a build run by the assistant.
- The assistant subsequently verified a clean working tree with `custom` and `feature/self-update` both at `c97632cf`. At that point `custom` was 23 commits ahead of `origin/custom`; no push, tag or branch deletion had been performed.

### Release 33 outcome (2026-12-25)

- The maintainer started **Build OpenStore release** from `custom` and reported a successful installation through Obtainium on his phone. This is a maintainer device result, not an assistant-run device check.
- The assistant verified through the public Actions API that run **33** (`workflow_dispatch`) completed with **success** on `b995b59f`: https://github.com/PicciHud/openstore/actions/runs/51776109565.
- The public latest-release API verified tag `v0.7.8-openstore.33`, `draft=false`, `prerelease=false`, and asset `OpenStore-0.7.8-openstore.33.apk` in `uploaded` state, size **6,076,578 bytes**. The tag points to `b995b59f`.
- The published notes contain the self-update section, the comparison `v0.7.8-openstore.32...b995b59f` and `Built from b995b59f... with openstoreBuildNumber=33`, matching the changelog preview and the tagged commit.
- On the release 33 phone, the maintainer reported **Settings → OpenStore → Check now** returning **OpenStore is up to date**, with no pending-update row, a reusable button and no crash. This verifies the installed-version comparison and pending cleanup on the signed build; downloading and installing a newer release in-app remains `[DA CONFERMARE]`.

### Next step

Merge this release-documentation branch back to `custom` with a fast-forward:

```sh
cd ~/git/openstore
git checkout custom
git merge --ff-only feature/release-33-notes
```

Expected: fast-forward to the documentation commit. Any further push requires separate approval. The release 33 manual check has been completed successfully; a signed release-to-release in-app self-update remains `[DA CONFERMARE]` until a newer release is available, and all deferred findings remain follow-up work.
