# Work notes

State of the 2026 code review on branch `chore/review-and-cleanup` (created from `custom`). Finding IDs (R-nn) and proposal IDs (L, S, X, M) refer to the maintainer's private review report, `REVIEW-PRIVATE.md`. That report is not tracked because the repository is public and some findings are not yet fixed. Items marked [DA CONFERMARE] are not verified yet.

## Done

Commits on `chore/review-and-cleanup` after `custom` (`48eb108f`), oldest first. "Device" means dado checked the change on a phone with a debug build.

| Commit | Item | Verification |
| --- | --- | --- |
| `7d6278e7` | README (phase 1) | Read by dado |
| `ab7a5504` | L1: record the real Droid-ify base commit `1e1550ba` in the release workflow and docs | actionlint |
| `0acee8be` | L2: suppress a lint false positive in `tabs_toolbar.xml` | lint, tests, build |
| `8cdaf1a3` | M-0: debug-only sync timing metrics (`SyncMetrics`) | Tests, device baseline measurement |
| `15618d41` | X6a: characterization tests for deep links and update detection | Tests |
| `d20cabdc` | R-28: cancelling a sync no longer blocks the main thread; no commit for a repository disabled or deleted during its sync | Tests, device |
| `1cd2f77a` | S1: install requests accepted only for known release files | Tests, device |
| `d82b59da` | S2: enforce the index signer on downloaded APKs | Tests, device (installs and updates from F-Droid and IzzyOnDroid) |
| `04ba6df9` | Unique repository ids in legacy database tests (fixes a flaky test) | Tests |
| `cc86c4fb`, `09565cc5` | Docs: review fixes, work notes, rule on complete commands | Read |
| `2ce45232` | Unit tests run with a plain Application (fixes random failures caused by app background work) | Tests 3 times in a row |
| `268e0341` | L9: an invalid proxy blocks network access instead of connecting directly | Tests, device |

Final check with S2 and L9 together (dado, 2026-12-12): 101 unit tests green three times in a row, lint green, debug build installed on the phone.

Baseline M-0 (debug build, median of 3 runs, 2 repositories): cold sync 21.3 s, of which downloads are about 17%. Parsing, merging and committing dominate. Warm sync (HTTP 304) takes 0.2-0.5 s. Memory and network use are not measured yet.

## Still to do

In the agreed order. Each item follows the same cycle: characterization tests, change, debug build and device check by dado, commit, then wait for "avanti".

1. S4: dependency repository content filters and Gradle dependency verification metadata.
2. S3: backup rules. Decision taken: the repository database is excluded from cloud backup only, kept in device-to-device transfer, and settings stay in the backup.
3. L3, L4, L6, L7, L8, L5: small correctness fixes. L4 changes the stored signer format, needs a one-time index revalidation and must flip the test `multi signer product misses the first signer today` in `ProductUpdatesQueryTest`. L6 also covers recovering an install that never gets a result and offering the install when an already downloaded app's page is opened.
4. X1: rest of the sync service rework (R-29, R-05, R-04, R-30, R-31).
5. L11 and X3: search performance.
6. X4 (dead code removal, with L12) and X8 (build hygiene and deprecation warnings).
7. X5, X7, L10.
8. Final docs update (AGENTS.md, docs/CHANGES.md, README).

Not planned: X2 (parallel downloads), because downloads are only about 17% of a cold sync. R-56 (one large third-party repository fails to sync), by dado's decision.

## Open decisions

- Whether to report the security findings fixed here to Droid-ify before pushing this branch, since the commits describe them. [DA CONFERMARE]
- When and how to merge `chore/review-and-cleanup` into `custom` and publish a release. [DA CONFERMARE]
- Memory and network measurements for M-0 (optional).

## Next step

S4 (dependency repository content filters and verification metadata), after dado's "avanti".

## Commands

Rule: every step that dado runs comes with its complete commands, ready to paste, and the expected output after each block (see AGENTS.md).

Align a local clone with a review bundle (dado runs these; the bundle is delivered next to the project):

```sh
cd ~/git/openstore
git stash push -u -m local -- app
git fetch ./review-phase4.bundle chore/review-and-cleanup
git merge --ff-only FETCH_HEAD
git stash drop
rm review-phase4.bundle
```

Checks before each commit, then install on the phone:

```sh
./gradlew testDebugUnitTest --rerun && ./gradlew lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Sync timings from a debug build:

```sh
adb logcat -c
# run a sync on the phone, then:
adb logcat -d -v time -s SyncMetrics
```
