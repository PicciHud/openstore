# Technical backlog

Tasks from the read-only code, performance and quality audit of 2026-12-25 (branch `custom` at `b10557f7`, 120 commits reviewed over the last 7 days, ~30 functional commits in the last 3 days). Ordered by priority and technical dependencies. The original task IDs below belong to that audit. The follow-up work used a separate numbering scheme.

For feature proposals and issues reported during everyday use, see the [OpenStore roadmap](../ROADMAP.md).

## Current work list

All original audit items (01–09) are closed. The detailed table retains their findings and fixes.
[Release 37](../CHANGELOG.md#v078-openstore37) includes the fixes for audit items 01, 04 and 06, UI-BUG-03 and warnings W01–W03, W05 and W06.
[Release 38](../CHANGELOG.md#v078-openstore38) includes UI-BUG-01, UI-BUG-04 and SU-01 through SU-04. UI-BUG-02 and W04 remain deferred. See the [release checks](NOTES.md#release-38) for device verification status.

## Self-update checks

The maintainer confirmed the combined debug build and device checks for SU-01 through SU-04.

| ID | Change | Regression coverage |
| --- | --- | --- |
| SU-01 | Count numeric Retry-After seconds from response receipt. | SelfUpdateCheckerTest |
| SU-02 | Validate response ETags before saving either successful release result. | SelfUpdateCheckerTest |
| SU-03 | Clear the previous last check when an imported backup has no timestamp. | PreferenceSettingsRepositoryTest |
| SU-04 | Reapply the saved interval at startup to recover interrupted schedule changes. | SelfUpdateWorkerTest |

## Reported UI bugs

These IDs follow the maintainer's four reports in order and are separate from the original audit IDs.

| ID | Status | Issue |
| --- | --- | --- |
| UI-BUG-01 | Fixed | Predictive Back from New apps previews Explore. Back closes an open search first. The maintainer confirmed the build and phone checks. |
| UI-BUG-02 | Deferred | The back gesture moves the Update available page without showing Settings underneath. Restore the preview and handle cancellation. |
| UI-BUG-03 | Fixed | Download progress pushed the action button below the screen on the Update available page. The maintainer confirmed the debug build and device checks with progress and the button visible while notes scroll. |
| UI-BUG-04 | Fixed | Keep the bottom bar visible if hiding it would make Updates fit. The maintainer confirmed the build and phone checks, including stable navigation during small scrolls. |

## Compiler warnings

Warnings reported by the maintainer in the debug build at `b27f3fa7`. Locations are relative to the Kotlin source root. These IDs are independent of both audit lists.

| ID | Reported location | Status | Task |
| --- | --- | --- | --- |
| W01 | `MainActivity.kt:304` | Verified | Remove the redundant safe call on the non-null `Intent` when reading `EXTRA_CHECK_UPDATES`. |
| W02 | `compose/settings/components/SettingsBottomSheet.kt:24` | Verified | Migrate deprecated `rememberModalBottomSheetState` to `rememberBottomSheetState` with initial value `Hidden`. Preserve full expansion and dismissal behavior. |
| W03 | `ui/appDetail/ScreenshotPager.kt:54` | Verified | Replace deprecated `ViewCompat.LAYOUT_DIRECTION_RTL` and check paging in both layout directions. |
| W04 | `ui/selfUpdate/SelfUpdateFragment.kt:195` | Deferred | Replace deprecated `Intent.ACTION_INSTALL_PACKAGE` while preserving system confirmation for verified APKs across supported Android versions. |
| W05 | `ui/selfUpdate/SelfUpdateViewModel.kt:179` | Verified | Remove the redundant safe call on the non-null `SelfUpdateRelease` when comparing APK assets. |
| W06 | `ui/tabsFragment/TabsFragment.kt:391` | Verified | Remove the redundant safe call on the non-null `Bundle` when restoring search focus. |

## Follow-up work

| Follow-up ID | Status | Result | Reference |
| --- | --- | --- | --- |
| 01 | Done | Read complete self-update metadata within the 1 MiB limit. | `4842af5c` |
| 02 | Done | Validate the GitHub destination before following each self-update redirect. | `006fff8d` |
| 03 | Done | Serialize APK downloads and wait for cancellation before advancing. | `1d302184` |
| 04 | Done | Wait for backup exports to finish and report write and close failures. | `2ee2b05b` |
| 21A | Done | Only the matching app page may claim the finished download. | `faac9efb` |
| 21B | Done | Resume the matching confirmation from its notification and release the queue for other packages. | `dab3c950` |
| 21C | Done | Clear previous-boot sessions and revalidate cached Session APKs within one boot. | `e87cacfd` |
| 21D | Done | On manual retry, recheck and clear interrupted sessions of that app. Share a single install request across entry points and release Android callbacks on exit. | `aaa87de3` |

The maintainer reported a successful debug build and device checks for the complete Session flow, including offline reuse and invalidation after reboot. See [working notes](NOTES.md).

## Priority legend

- **P0 — Critical:** compromises stability, security or essential functionality. (None found.)
- **P1 — High:** significant regressions or evident performance/UX problems. (None found.)
- **P2 — Medium:** localized problems or technical improvements with concrete benefits.
- **P3 — Low:** secondary optimizations and maintenance.

The "Origin" column distinguishes problems introduced in the last 3 days, pre-existing problems, and recommended improvements not tied to a bug.

## Original audit tasks

| ID | Area | Problem | File / function | Evidence / commit | Priority | Proposed action | Origin |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 01 | Performance / Updates list | Cursor delivery and settings changes used to parse products, read preferences and query PackageManager on the main thread. | `ui/appList/UpdatesCursor.kt`, `database/QueryLoader.kt`, `database/CursorOwner.kt`, `ui/appList/AppListFragment.kt` | `UpdatesCursorTest`, `ListOrderTest` | P2 | The loader prepares metadata and totals before delivery. The maintainer confirmed the debug build and device checks. | Fixed |
| 02 | Tests / self-update | Coverage gaps: worker exception path and `InvalidResponse -> success`, ViewModel `onCleared`/double click, verifier `verify(file)` end-to-end and missing-digest branch, release digest prefix other than `sha256:` | `app/src/test/kotlin/com/looker/droidify/work/SelfUpdateWorkerTest.kt`, `ui/selfUpdate/SelfUpdateViewModelTest.kt`, `service/SelfUpdateApkVerifierTest.kt`, `model/SelfUpdateReleaseTest.kt` | Missing cases in the test files | P2 | ~~Add the listed test cases~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: worker exception + `InvalidResponse`, ViewModel `onCleared`/double tap, verifier `verify(file)` missing/wrong digest, non-`sha256:` digest prefix | Fixed |
| 03 | Reliability / self-update | An unexpected non-cancellation exception from `runAutomatic()` propagates out of `doWork()` (no try/catch): WorkManager marks the worker `failed`, no retry, no error log — silent until the next periodic run | `app/src/main/kotlin/com/looker/droidify/work/SelfUpdateWorker.kt:86`, `service/SelfUpdateManager.kt:86-97` (`runLockedAndRecord` rethrows) | `654f713e`, `8ea27397` | P3 | ~~Wrap `runAutomatic()` in `doWork()` with try/catch~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: `doWork()` catches non-cancellation exceptions, logs and returns `Result.success()` | Fixed |
| 04 | Performance / cold start | The activity used to block the main thread while reading theme settings. | `Droidify.kt`, `MainActivity.kt`, `StartupTheme.kt` | `86634ecd` (original), `StartupThemeTest` | P3 | The theme loads on IO before the first matching frame is shown. The maintainer confirmed the debug build and device checks with no visible flicker. | Fixed |
| 05 | Self-update / resources | Partial APK file is not deleted when the ViewModel is cleared: at scope cancellation `activeGeneration == generation`, so the `finally` does not delete it; the partial stays in `cache/releases/` until cache cleanup (~1 day). Known limitation already noted in `AGENTS.md` | `app/src/main/kotlin/com/looker/droidify/ui/selfUpdate/SelfUpdateViewModel.kt:139-143` | `8ea27397` | P3 | ~~Add `onCleared()` that bumps `activeGeneration` and deletes partial files of inactive generations~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: `onCleared()` invalidates the generation and deletes the tracked partial file | Fixed |
| 06 | Settings / bottom sheet | Rotation during dismissal could cancel the confirmed value callback. | `compose/settings/components/SettingsBottomSheet.kt` | `e29198ad` (original), `SettingsSheetDismissalTest` | P3 | The sheet dispatches the choice before dismissal animation. The maintainer confirmed the debug build and device checks for rotation, confirmation and cancellation. | Fixed |
| 07 | Self-update / APK verification | SHA-256 check is skipped when the GitHub asset has no `digest` (`release.apkSha256?.let`); only the certificate pin remains. `AGENTS.md` describes the hash check as unconditional | `app/src/main/kotlin/com/looker/droidify/service/SelfUpdateApkVerifier.kt:39-43` | `b06ad309` | P3 | ~~Make the digest mandatory (fail-closed)~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: `verify()` returns `Invalid.Hash` when the asset has no digest | Fixed |
| 08 | Self-update / persistence | The four DataStore writes (`pendingRelease`, `etag`, `lastSelfUpdateCheck`, `rateLimitReset`) are separate, non-atomic calls: an intermediate crash leaves a partial state, self-healing at the next check | `app/src/main/kotlin/com/looker/droidify/service/SelfUpdateManager.kt:122-163` | `7cc2f224`, `ebd4d559` | P3 | ~~Serialize the writes into a single DataStore `edit { }` update~~ **Done** on `feature/selfupdate-backlog-02-03-05-07-08`: new `SettingsRepository.recordSelfUpdateCheckResult` writes etag, pending release, last check and rate-limit reset in one transaction | Fixed |
| 09 | Security / cache provider | `File(cacheDir, uri.encodedPath)` without canonicalization: theoretical path traversal via the provider URI. Provider is `exported="false"` with per-URI grants, so not reachable by external apps | `app/src/main/kotlin/com/looker/droidify/utility/common/cache/Cache.kt:137-146` | Pre-existing (upstream) | P3 | ~~Canonicalize the path and verify it stays under `cacheDir/releases`~~ **Done** on `feature/upstream-v079-p3-reliability`: the provider canonicalizes the URI path and serves only files under `cacheDir/releases` | Pre-existing; fixed |

## Areas checked with no significant findings (2026-12-25 audit)

Animations and gestures (`PagePopGesture`, `ExpandingDotsIndicator`, `RecyclerFastScroller`, `ListFabController`, `NewAppsRail`, `LauncherShortcuts`, `CatalogIconTransformation`): no per-frame allocations, no competing animators, timers/listeners lifecycle-safe. Legacy installer removal: no dangling references in code, manifest, resources or translations. Manifest security: only `MainActivity` and `BootReceiver` exported; install intents guarded. No confirmed functional regressions in the last commits. No P0/P1 findings overall.

Verification note: the audit was read-only and static; no Gradle build, unit test or device check was run by the assistant (builds are the maintainer's step: `./gradlew testDebugUnitTest lintDebug installDebug`).
