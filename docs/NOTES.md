# Working notes

Operational notes for OpenStore development. For proposed features see [ROADMAP.md](../ROADMAP.md).
For audit findings see [AUDIT-BACKLOG.md](AUDIT-BACKLOG.md).

## Build and test

```sh
cd ~/git/openstore
./gradlew testDebugUnitTest lintDebug installDebug
```

Expected: `BUILD SUCCESSFUL` and debug APK installed on the connected phone.

## Database schema (confirmed 2026-12-28)

On-device schema verified via `adb shell run-as com.dado.openstore.debug sqlite3 -readonly databases/droidify`:

| Table | Primary key | Secondary indexes |
|---|---|---|
| `product` | `(repository_id, package_name)` | `product_index(package_name)` |
| `category` | `(repository_id, package_name, name)` | `category_index(package_name, name)` |
| `download_stats` | `(package_name, source, timestamp)` | `download_stats_index(package_name)` — **redundant** |
| `rblog` | `(hash, package_name, timestamp)` | `rblog_index(package_name)` |
| `repository` | `(_id)` | none |

Permanent-delete query plans use PK indexes correctly (no full scans).

**`download_stats_index(package_name)` is redundant**: the PK `(package_name, source, timestamp)`
already covers queries by `package_name` alone via the autoindex. Removal candidate — needs a
benchmark before removal.

To re-verify the schema:

```sh
cd ~/git/openstore
echo "SELECT type, name, sql FROM sqlite_master WHERE type IN ('table','index') ORDER BY type, name;" | adb shell run-as com.dado.openstore.debug sqlite3 -readonly databases/droidify
```

## Sync performance (measured 2026-12-28)

Three Force sync queues with 15 repositories: 31309, 28277, 27213 ms (mean 28933 ms).
Warm queue: 5384 ms (13 repos returned 304).

Phase boundaries are coarse: `parse` includes parser callbacks, JSON serialization and merger
database writes; `merge` includes JSON deserialization, `transformProduct` and temporary-table
writes; `commit` includes permanent deletes/copies, repository update, temporary-table cleanup
and notification dispatch. Fine-grained phase breakdown is not yet approved.

## Open decisions

- **A-01a + A-01b** (AppDetail permission refactoring, formerly "fix 1b+1c" of audit item A-01):
  fix 1a (`2b048ace`) already moved `isSystemApplication()`/`getLauncherActivities()` off the
  main thread. The remaining parts still call PackageManager on Main in `setProducts()`
  (A-01a) and `onBindViewHolder` (A-01b): pre-compute permission labels/icons in the ViewModel
  on IO. Requires a dedicated `feature/` branch.
- **A-02** (`handleNextTask` threading, formerly "fix#2" of audit item A-02): fix#1 and #3
  (`0767eff2`) already moved `Binder.sync()` and `handleUpdates()` reads off the main thread.
  `handleNextTask()` still queries `RepositoryAdapter.get()` on Main: separate read phase (IO)
  from queue modification phase (Main). Requires a dedicated `feature/` branch.
- **`download_stats_index` removal**: confirmed redundant; needs a benchmark first.
- **Upstream `6286fa15`** (separate `InstallActivity`): not ported; OpenStore validates install
  intents in `MainActivity` against the database. Analyze only if a concrete bug appears.
- **`c8666459`** delete-APK-on-install default: OpenStore keeps it off — maintainer's choice.
- **F-001** parallel repository sync: Proposed, not approved.
- **UI-BUG-02**: predictive back has no preview for a deep stack (self-update → Settings).
- **W04**: deprecated `Intent.ACTION_INSTALL_PACKAGE` in `SelfUpdateFragment.kt:195`.
- **TECH-003**: translation review of all supported locales, including search hints.

## Useful commands

Verify installed release on a connected phone:

```sh
adb shell dumpsys package com.dado.openstore | grep -E 'versionCode=|versionName='
```

List search hint strings across locales:

```sh
git grep -nE 'name="search_(apps|new_apps)"' -- 'app/src/main/res/values*/strings.xml'
```

Verify APK signature and checksum (in the download directory):

```sh
sha256sum OpenStore.apk
apksigner verify --verbose --print-certs OpenStore.apk
```

Compare the SHA-256 with the release notes and the certificate digest with the
[README fingerprint](../README.md#check-the-signing-certificate).
