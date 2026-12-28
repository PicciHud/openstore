# Technical backlog

Open items from code, performance and quality audits. For proposed features and reported
issues see [ROADMAP.md](../ROADMAP.md). For working notes see [NOTES.md](NOTES.md).

## Priority legend

- **P0 — Critical:** compromises stability, security or essential functionality.
- **P1 — High:** significant regressions or evident performance/UX problems.
- **P2 — Medium:** localized problems or technical improvements with concrete benefits.
- **P3 — Low:** secondary optimizations and maintenance.

## Open items

| ID | Area | Problem | File / function | Priority | Proposed action | Origin |
|---|---|---|---|---|---|---|
| A-01a | Performance / App details | `getPermissionInfo()` and `getPermissionGroupInfo()` for every permission run on the main thread in `setProducts()` | `ui/appDetail/AppDetailAdapter.kt:990,1082,1090` | P1 | Pre-compute permission data in the ViewModel on `Dispatchers.IO`; pass resolved data to the adapter | Pre-existing |
| A-01b | Performance / App details | Permission icons (`loadUnbadgedIcon`) and labels (`PackageItemResolver.loadLabel`) load on the main thread in `onBindViewHolder` during scroll | `ui/appDetail/AppDetailAdapter.kt:1787-1800` | P2 | Same refactoring as A-01a: pre-compute and cache | Pre-existing |
| A-02 | Performance / Sync | `handleNextTask()` queries `RepositoryAdapter.get()` on the main thread for each queued task | `service/SyncService.kt:548` | P2 | Separate read phase (IO) from queue modification phase (Main) across all five callers | Pre-existing |
| A-07a | Performance / Lists | `CursorRecyclerAdapter.cursor` setter calls `notifyDataSetChanged()` on every cursor change | `widget/CursorRecyclerAdapter.kt:20` | P2 | Evaluate DiffUtil or granular notifications; preserve scroll position | Pre-existing |
| A-07b | Performance / Lists | `AppListAdapter.repositories` setter calls `notifyDataSetChanged()` when icon sources change | `ui/appList/AppListAdapter.kt:256` | P3 | Notify only affected rows | Pre-existing |
| A-11 | Tests / Coverage | `ProductPreferences.kt`, `PrivacyRepository.kt` and Compose settings components lack dedicated tests | `content/ProductPreferences.kt`, `data/PrivacyRepository.kt`, `compose/settings/components/` | P3 | Add unit tests for preference serialization and Compose components | Improvement |
| DB-01 | Database / Optimization | `download_stats_index(package_name)` is redundant: the PK `(package_name, source, timestamp)` already covers queries by `package_name` | `database/Database.kt` (schema) | P3 | Benchmark write-side improvement, then remove the index | Confirmed 2026-12-28 |
| UI-BUG-02 | UI / Navigation | Predictive back has no preview for a deep stack (self-update release-notes page → Settings) | `ui/PagePopGesture.kt`, `ui/PageStack.kt` | P3 | Restore the preview and handle cancellation | Pre-existing |
| W04 | Compiler warning | Deprecated `Intent.ACTION_INSTALL_PACKAGE` in `SelfUpdateFragment.kt:195` | `ui/selfUpdate/SelfUpdateFragment.kt:195` | P3 | Replace while preserving system confirmation across supported Android versions | Pre-existing |

## Deferred decisions

- **F-001** parallel repository sync: Proposed, not approved. See [ROADMAP.md](../ROADMAP.md).
- **Fine-grained sync instrumentation**: not approved. Current `SyncMetrics` phase boundaries
  are coarse (see [NOTES.md](NOTES.md)).
- **TECH-001** code review and simplification: Proposed. See [ROADMAP.md](../ROADMAP.md).
- **TECH-002** GitHub environment secrets: Proposed. See [ROADMAP.md](../ROADMAP.md).
- **TECH-003** translation review: Proposed. See [ROADMAP.md](../ROADMAP.md).
