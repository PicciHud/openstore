# Technical backlog

Tasks from the read-only code, performance and quality audit of 2026-12-25 (branch `custom` at `b10557f7`, 120 commits reviewed over the last 7 days, ~30 functional commits in the last 3 days). Ordered by priority and technical dependencies. No task has been implemented; this file is the work list for the next steps, one at a time.

## Priority legend

- **P0 — Critical:** compromises stability, security or essential functionality. (None found.)
- **P1 — High:** significant regressions or evident performance/UX problems. (None found.)
- **P2 — Medium:** localized problems or technical improvements with concrete benefits.
- **P3 — Low:** secondary optimizations and maintenance.

The "Origin" column distinguishes problems introduced in the last 3 days, pre-existing problems, and recommended improvements not tied to a bug.

## Tasks

| ID | Area | Problem | File / function | Evidence / commit | Priority | Proposed action | Origin |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 01 | Performance / Updates list | Per-row main-thread work on every cursor delivery: JSON parse of `ProductPreferences[packageName]` plus PackageManager binder calls (`getPackageInfoCompat`, `getPermissionInfo().loadLabel()`, `updateOwner`) for each update row; jank grows with the number of updates | `app/src/main/kotlin/com/looker/droidify/ui/appList/AppListFragment.kt:311` (`onCursorData`) and `:370-420` (`readUpdateInfos`, `newPermissionLabels`) | Code inspection; pre-existing | P2 | Move `readUpdateInfos` off the main thread (e.g. `Dispatchers.Default` inside the `CursorOwner`/loader path) and deliver the map together with the cursor | Pre-existing |
| 02 | Tests / self-update | Coverage gaps: worker exception path and `InvalidResponse -> success`, ViewModel `onCleared`/double click, verifier `verify(file)` end-to-end and missing-digest branch, release digest prefix other than `sha256:` | `app/src/test/kotlin/com/looker/droidify/work/SelfUpdateWorkerTest.kt`, `ui/selfUpdate/SelfUpdateViewModelTest.kt`, `service/SelfUpdateApkVerifierTest.kt`, `model/SelfUpdateReleaseTest.kt` | Missing cases in the test files | P2 | ~~Add the listed test cases~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: worker exception + `InvalidResponse`, ViewModel `onCleared`/double tap, verifier `verify(file)` missing/wrong digest, non-`sha256:` digest prefix | Fixed |
| 03 | Reliability / self-update | An unexpected non-cancellation exception from `runAutomatic()` propagates out of `doWork()` (no try/catch): WorkManager marks the worker `failed`, no retry, no error log — silent until the next periodic run | `app/src/main/kotlin/com/looker/droidify/work/SelfUpdateWorker.kt:86`, `service/SelfUpdateManager.kt:86-97` (`runLockedAndRecord` rethrows) | `654f713e`, `8ea27397` | P3 | ~~Wrap `runAutomatic()` in `doWork()` with try/catch~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: `doWork()` catches non-cancellation exceptions, logs and returns `Result.success()` | Fixed |
| 04 | Performance / cold start | `runBlocking { newSettings.first() }` on the main thread in `onCreate` to apply the theme; possible jank on cold start when DataStore is not cached | `app/src/main/kotlin/com/looker/droidify/MainActivity.kt:124-132` (`collectChange`) | `86634ecd` (2025-01-04) | P3 | Apply the theme from the first emission inside `lifecycleScope` without `runBlocking` | Pre-existing |
| 05 | Self-update / resources | Partial APK file is not deleted when the ViewModel is cleared: at scope cancellation `activeGeneration == generation`, so the `finally` does not delete it; the partial stays in `cache/releases/` until cache cleanup (~1 day). Known limitation already noted in `AGENTS.md` | `app/src/main/kotlin/com/looker/droidify/ui/selfUpdate/SelfUpdateViewModel.kt:139-143` | `8ea27397` | P3 | ~~Add `onCleared()` that bumps `activeGeneration` and deletes partial files of inactive generations~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: `onCleared()` invalidates the generation and deletes the tracked partial file | Fixed |
| 06 | Settings / bottom sheet | If the composition is disposed during the hide animation (e.g. rotation mid-animation), `scope.launch` is cancelled and `onHidden` — which performs the value write — may not run | `app/src/main/kotlin/com/looker/droidify/compose/settings/components/SettingsBottomSheet.kt:28-34` | `e29198ad` | P3 | Run the confirmation callback before `sheetState.hide()` (or in a guaranteed `onDismiss`) | Last 3 days |
| 07 | Self-update / APK verification | SHA-256 check is skipped when the GitHub asset has no `digest` (`release.apkSha256?.let`); only the certificate pin remains. `AGENTS.md` describes the hash check as unconditional | `app/src/main/kotlin/com/looker/droidify/service/SelfUpdateApkVerifier.kt:39-43` | `b06ad309` | P3 | ~~Make the digest mandatory (fail-closed)~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: `verify()` returns `Invalid.Hash` when the asset has no digest | Fixed |
| 08 | Self-update / persistence | The four DataStore writes (`pendingRelease`, `etag`, `lastSelfUpdateCheck`, `rateLimitReset`) are separate, non-atomic calls: an intermediate crash leaves a partial state, self-healing at the next check | `app/src/main/kotlin/com/looker/droidify/service/SelfUpdateManager.kt:122-163` | `7cc2f224`, `ebd4d559` | P3 | ~~Serialize the writes into a single DataStore `edit { }` update~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: new `SettingsRepository.recordSelfUpdateCheckResult` writes etag, pending release, last check and rate-limit reset in one transaction | Fixed |
| 09 | Security / cache provider | `File(cacheDir, uri.encodedPath)` without canonicalization: theoretical path traversal via the provider URI. Provider is `exported="false"` with per-URI grants, so not reachable by external apps | `app/src/main/kotlin/com/looker/droidify/utility/common/cache/Cache.kt:137-146` | Pre-existing (upstream) | P3 | ~~Canonicalize the path and verify it stays under `cacheDir/releases`~~ **Done** on `feature/upstream-v079-p3-reliability`: the provider canonicalizes the URI path and serves only files under `cacheDir/releases` | Pre-existing; fixed |

## Suggested order

1. **01 + 02 together** (both P2; 01 is the only concrete performance bottleneck, 02 covers the area with the most recent fixes).
2. **03–06 together** (all P3, same self-update/Settings area — one dedicated `feature/` branch).
3. **07–09** afterwards, at lower cadence.

## Areas checked with no significant findings (2026-12-25 audit)

Animations and gestures (`PagePopGesture`, `ExpandingDotsIndicator`, `RecyclerFastScroller`, `ListFabController`, `NewAppsRail`, `LauncherShortcuts`, `CatalogIconTransformation`): no per-frame allocations, no competing animators, timers/listeners lifecycle-safe. Legacy installer removal: no dangling references in code, manifest, resources or translations. Manifest security: only `MainActivity` and `BootReceiver` exported; install intents guarded. No confirmed functional regressions in the last commits. No P0/P1 findings overall.

Verification note: the audit was read-only and static; no Gradle build, unit test or device check was run by the assistant (builds are the maintainer's step: `./gradlew testDebugUnitTest lintDebug installDebug`).
