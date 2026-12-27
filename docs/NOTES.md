# Working notes

Working notes for the selective porting from Droid-ify v0.7.9, the self-update backlog fixes
and the self-update download-source hardening, started 2026-12-26. Facts below are verified
(builds, tests and device checks run by the maintainer); anything not verified is marked
[DA CONFERMARE].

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
original audit IDs and the outstanding reconciliation of follow-up IDs 05–20.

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

## Observed, not a defect [DA CONFERMARE]

- The self-update notification appears on debug builds (versionCode 780 < any published
  release) but not on an up-to-date release install. Expected from the version scheme; whether
  the previous release shows the notification once the next one is published is still unobserved.

## Next step

1. When a release is wanted: run the `build-release.yml` workflow from the GitHub web UI on
   `custom` (run number = build number N; a tag instead must be `v0.7.8-openstore.<N>` with
   N = highest existing build number + 1). Follow the [download verification checklist](#download-verification) for the signed asset.
2. The maintainer confirmed the debug build (with `--no-build-cache`) and device checks for original audit item 01. The debug build and device checks for 04 also passed, with no visible theme flicker. The maintainer confirmed the debug build and all device checks for 06 (Settings dismissal). All original audit items are closed.

## Commands

```sh
cd ~/git/openstore
git push origin custom   # only when explicitly requested by the maintainer
```
