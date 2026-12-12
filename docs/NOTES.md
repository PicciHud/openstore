# Work notes

State of the 2026 code review on branch `chore/review-and-cleanup` (created from `custom`). Finding IDs (R-nn) and proposal IDs (L, S, X, M) refer to the maintainer's private review report, `REVIEW-PRIVATE.md`. That report is not tracked because the repository is public and some findings are not yet fixed. Items marked [DA CONFERMARE] are not verified yet.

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

Final check with S2 and L9 together (maintainer, 2026-12-12): 101 unit tests green three times in a row, lint green, debug build installed on the phone.

Baseline M-0 (debug build, median of 3 runs, 2 repositories): cold sync 21.3 s, of which downloads are about 17%. Parsing, merging and committing dominate. Warm sync (HTTP 304) takes 0.2-0.5 s. Memory and network use are not measured yet.

## Still to do

In the agreed order. Each item follows the same cycle: characterization tests, change, debug build and device check by the maintainer, commit, then wait for "avanti".

1. L4, L6, L7, L8, L5: small correctness fixes. L4 changes the stored signer format, needs a one-time index revalidation and must flip the test `multi signer product misses the first signer today` in `ProductUpdatesQueryTest`. L6 also covers recovering an install that never gets a result and offering the install when an already downloaded app's page is opened.
2. X1: rest of the sync service rework (R-29, R-05, R-04, R-30, R-31).
3. L11 and X3: faster search with fuzzy matching.
4. X4 (dead code removal, with L12) and X8 (build hygiene and deprecation warnings).
5. X5, X7, L10.
6. Final docs update (AGENTS.md, docs/CHANGES.md, README).

Not tested: device-to-device transfer of S3, because the phone has no device-to-device test transport. [DA CONFERMARE]

Not planned: X2 (parallel downloads), because downloads are only about 17% of a cold sync. R-56 (one large third-party repository fails to sync), by the maintainer's decision.

## Decisions

- Security fixes are not reported to Droid-ify (maintainer, 2026-12-12).
- After all review patches: merge `chore/review-and-cleanup` into `custom`, then publish a release (maintainer, 2026-12-12). Push, merge and tag stay the maintainer's actions.
- Minimum Android raised to 7.0 (API 24), because Compose 1.13 with the stable Material 3 1.5.0 requires it (maintainer, 2026-12-12).
- Later work, not in this review: an FTS index on app descriptions, with a database migration and its tests, to speed up searches of 3 or more characters (maintainer, 2026-12-12).
- Docs name no person: "the maintainer" replaces the name (maintainer, 2026-12-12).
- L11 and X3 must add fuzzy search, not only a faster search (maintainer, 2026-12-12). Android's bundled SQLite has FTS but no fuzzy matching, so the design will be proposed before that step. [DA CONFERMARE]

## Open decisions

- L4: rewrite stored signer lists at each repository's next index change, or force a one-time full sync with a database version bump.
- Memory and network measurements for M-0 (optional).

## Next step

L4: updates of apps whose releases have more than one signer are detected only for the last signer, because the stored signer list uses the wrong separator. Fix the separator and decide how existing rows get rewritten (at the next index change of each repository, or with a one-time forced sync).

## Commands

Rule: every step that the maintainer runs comes with its complete commands, ready to paste, and the expected output after each block (see AGENTS.md).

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
