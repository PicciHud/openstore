# OpenStore roadmap

Proposed features and reported issues. For audit findings see [AUDIT-BACKLOG.md](docs/AUDIT-BACKLOG.md).
For working notes see [NOTES.md](docs/NOTES.md). For released changes see [CHANGELOG.md](CHANGELOG.md).

IDs stay stable. **Status**: Proposed → Planned → In progress → Verified.
**Priority**: assigned by the maintainer (Low, Medium, High, Critical); TBD until assigned.

## Features

| ID | Feature | Scope | Complexity | Priority | Status |
|---|---|---|---|---|---|
| F-001 | Parallel repository sync | Sync multiple repositories concurrently. Keep progress and errors visible per repository. | High | TBD | Proposed |
| F-002 | Similar apps | Show related apps at the bottom of app details using local catalog data. | Medium-high | TBD | Proposed |

## Interface and navigation

| ID | Improvement | Scope | Complexity | Priority | Status |
|---|---|---|---|---|---|
| UI-001 | App details redesign | Reorganize the app details page, keeping OpenStore's visual identity. | High | TBD | Proposed |
| UI-014 | Catalog tiles on transparent padding | Some repository icons are a rounded tile on transparent padding; when the perimeter is a gradient the edge check fails and the tile stops at ~89% of the container. Improve edge recognition. | Medium | TBD | Proposed |
| UI-015 | Repository icons in filters | The repository filter shows a generic icon instead of the repository's custom icon. Reuse the repository list icon loading so filters and list behave the same, with the generic Android icon as fallback when no custom icon exists. | Low | TBD | Proposed |

## Reported issues

| ID | Issue | Scope | Complexity | Priority | Status |
|---|---|---|---|---|---|
| BUG-001 | Updates appear late | Reproduce cases where available updates do not appear immediately. Check sync completion, database visibility and list refresh timing. | TBD | TBD | Proposed |
| BUG-002 | Droid-ify links when sharing | Review Share links on app details. Remove unintended Droid-ify references while keeping existing links working. | Low-medium | TBD | Proposed |
| BUG-003 | Slow icon loading in Explore | Some app icons in the Explore list take long to appear. Check icon fetching, caching, repeated HTTP requests for the same icon, asynchronous loading and scroll handling; identify app-side bottlenecks first. | TBD | TBD | Proposed |
| BUG-004 | Slow app downloads | Downloads from some repositories (e.g. F-Droid, IzzyOnDroid) can be slow. Determine whether the cause is the app (connections, timeouts, HTTP client, download management), the repository servers or the network, comparing repositories; optimize only after identifying the cause. | TBD | TBD | Proposed |

## Quality and maintenance

| ID | Improvement | Scope | Complexity | Priority | Status |
|---|---|---|---|---|---|
| TECH-001 | Code review and simplification | Remove unused paths, consolidate duplicated logic, replace avoidable hardcoded values. | High | TBD | Proposed |
| TECH-002 | GitHub environment secrets | Move release signing secrets to a GitHub environment scoped to the release job. | Medium | TBD | Proposed |
| TECH-003 | Translation review | Review all locales for missing, outdated or inconsistent strings and unintended Droid-ify references. | High | TBD | Proposed |
| TECH-004 | Battery usage analysis | Check for excessive battery drain: background work that keeps running, repeated network requests, timers, observers or services active longer than needed, sync frequency, memory leaks or work not stopped in background. Identify the causes first, then propose optimizations without compromising functionality. | TBD | TBD | Proposed |

## Performance

See [NOTES.md](docs/NOTES.md) for verified sync measurements and confirmed on-device schema.
`download_stats_index(package_name)` is confirmed redundant — removal candidate (DB-01 in
[AUDIT-BACKLOG.md](docs/AUDIT-BACKLOG.md)). Fine-grained instrumentation, index changes and
parallel repository sync (F-001) remain Proposed.
