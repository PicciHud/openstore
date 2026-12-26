# Working notes

Working notes for the selective porting from Droid-ify v0.7.9 and the self-update backlog work,
started 2026-12-26. Facts below are verified (builds, tests and device checks run by the
maintainer); anything not yet verified is marked [DA CONFERMARE].

## Context (verified)

- Fork base: Droid-ify commit `1e1550ba` (2026-10-23); OpenStore does not track upstream releases.
- Upstream after the fork: 63 commits on `main` (HEAD `82553dc6`), 19 non-translation, all in
  release **v0.7.9** (tag `v0.7.9`, 2026-12-26). Codeberg and GitHub mirrors are in sync.
- Audit outcome: no P0/P1; the security-relevant fixes (signer key rotation `bfabb18a`, install
  file-name check `ed761960`, mid-sync crash `048e2d8a`) were already present in OpenStore.

## Done (verified: maintainer ran `testDebugUnitTest lintDebug installDebug` green and the device checks)

18 commits on `custom` (local `custom` is 18 ahead of `origin/custom`):

- 13 commits porting Droid-ify v0.7.9 fixes, in three merged `feature/` branches (now deleted):
  - P2: root shell-escape, cache cleanup of unknown files, Android 13 Parcelable crash, import
    mime `*/*`, release validation off the main thread.
  - P3: cancellable `headCall`, updates-notification refresh on install/uninstall, cache-provider
    path canonicalization (backlog 09).
  - P3: app scope and sync download on `Dispatchers.IO`, app name in the session install
    notification.
- 5 commits fixing the self-update audit-backlog items 02, 03, 05, 07, 08 (worker exception,
  partial-APK cleanup on `onCleared`, digest fail-closed, atomic DataStore write, plus the
  missing tests). Branch `feature/selfupdate-backlog-02-03-05-07-08` merged and deleted.
- Device checks passed: import picker with any mime, update + root install, updates
  notification refresh after uninstall, repository add (headCall), self-update "Check now".
- Docs updated in the same commits: `CHANGELOG.md`, `docs/CHANGES.md`, `docs/AUDIT-BACKLOG.md`,
  `AGENTS.md` (known limitation removed).

## Open / [DA CONFERMARE]

- [DA CONFERMARE] `git push origin custom` not executed yet at writing time (local
  `origin/custom` is still 18 commits behind).
- [DA CONFERMARE] release build from GitHub (workflow dispatch on `custom`) not run yet;
  post-release checks pending: workflow green, published APK asset on the public API, updates via
  Obtainium/Tern keep settings, and the self-update notification appears on the previous release
  once the new one is published.
- [DA CONFERMARE] upstream `6286fa15` (separate `InstallActivity`): not ported; OpenStore
  validates install intents in `MainActivity` against the database. Only analyze if a concrete
  bug appears.
- Open maintainer decision: `c8666459` delete-APK-on-install default (upstream re-added it as
  default on; OpenStore keeps it off) — P4 cosmetic.
- Optional: `b181f8e0` `runInterruptible` around index parsing — P3, already covered equivalently by
  `job?.ensureActive()` in `RepositoryUpdater`.
- Still open in [docs/AUDIT-BACKLOG.md](AUDIT-BACKLOG.md): 01 (P2, Updates list per-row main
  thread work), 04 (P3 cold-start `runBlocking`), 06 (P3 bottom-sheet callback).

## Next step

1. Push `custom` (command below), then run the release workflow from the GitHub web UI on
   `custom` and verify the published release.
2. After publication, rename the `## Unreleased` section of `CHANGELOG.md` to the published tag
   and add a new empty `## Unreleased`.
3. Next work group: backlog item 01 (move `readUpdateInfos` off the main thread in the Updates
   list) on a new `feature/` branch.

## Commands to execute

```sh
cd ~/git/openstore
git push origin custom
```

Release: GitHub web UI → Actions → `build-release.yml` → Run workflow on `custom` (the run number
is the build number N; a tag instead must be `v0.7.8-openstore.<N>` with N = highest existing
build number + 1).
