# OpenStore roadmap

This roadmap collects ideas for OpenStore and issues reported during everyday use. See the [technical backlog](docs/AUDIT-BACKLOG.md) for audit findings, the [working notes](docs/NOTES.md) for current work and the [changelog](CHANGELOG.md) for released changes.

The tables group proposals by area. IDs stay stable as work progresses. No proposal has a target release yet.

- **Complexity** estimates implementation effort, from Very low to High. An unknown estimate stays TBD until the issue is investigated.
- **Priority** is TBD until the maintainer assigns Low, Medium, High or Critical. It is independent of complexity.
- **Status** starts at Proposed. Planned means the maintainer has agreed to schedule the work. In progress and Blocked describe work already started. Verified means the debug build and device checks passed.

[Release 38](CHANGELOG.md#v078-openstore38) shipped F-003, UI-002, UI-003, UI-005 through UI-009 and BUG-003. See the [release checks](docs/NOTES.md#release-38) for signed APK verification and device results.

[Release 39](CHANGELOG.md#v078-openstore39) shipped UI-004, UI-010 through UI-013 and BUG-004 through BUG-006, plus the New apps card color and gradient icon fixes. See the [release notes](CHANGELOG.md#v078-openstore39) and [device checks](docs/NOTES.md#verified-since-release-38).

## Features

| ID | Feature | Scope | Complexity | Priority | Status |
| --- | --- | --- | --- | --- | --- |
| F-001 | Parallel repository sync | Sync multiple repositories concurrently to reduce the time needed to refresh the catalog. Keep progress and errors visible for each repository. | High | TBD | Proposed |
| F-002 | Similar apps | Show related apps at the bottom of the app details page using information already available in the local catalog. | Medium-high | TBD | Proposed |
| F-003 | Installation complete notification | Show the app name after a successful installation and let users open the app directly from the notification when it can be launched. | Low | TBD | Verified |

## Interface and navigation

| ID | Improvement | Scope | Complexity | Priority | Status |
| --- | --- | --- | --- | --- | --- |
| UI-001 | App details redesign | Reorganize the app details page, taking inspiration from Aurora Store while keeping OpenStore’s visual identity. | High | TBD | Proposed |
| UI-002 | Floating buttons during search | Hide floating buttons during search in Explore, Installed, Updates and New apps. When search closes, restore the buttons appropriate for the current scroll position. | Low | TBD | Verified |
| UI-003 | Categories icon | Replace the filled Categories icon with an outlined icon that matches the stroke and style of the Repositories icon. | Very low | TBD | Verified |
| UI-004 | Typography | Use Nunito across the catalog, details, navigation and settings. Keep the existing sizes and spacing, including with larger text. | Medium | TBD | Verified |
| UI-005 | Outline and filled navigation icons | Use SVG set B in the bottom bar and landscape rail with a compass for Explore, a four-tile grid for Installed and a download arrow over a tray for Updates. Match outline and filled shapes. Only the active icon is filled. Switch immediately or with a subtle transition, preserving icon bounds, alignment, labels, layout and navigation behavior. | Medium | TBD | Verified |
| UI-006 | Distinct pastel filter icons | Give category and repository icons distinct colors from one coordinated pastel palette. Keep each icon legible in light and dark themes. | Low | TBD | Verified |
| UI-007 | Themed filter selection | Use the active Material 3 color scheme for the background of selected category and repository chips, including Material You colors when enabled. Keep each icon’s distinctive color independent of the selection background. | Low | TBD | Verified |
| UI-008 | Smoother New apps carousel | As the last app page fades out to the right, fade the first page in from the right at the same time. Avoid a visible reset or flash. Keep the arrow page and full list manual only. Preserve normal paging, the five-second interval, indicators, card size and layout. | Medium | TBD | Verified |
| UI-009 | Stable New apps sort button | Keep the Newest first and Oldest first button the same width and height in both states. Allow room for both translated labels. | Low | TBD | Verified |
| UI-010 | Settings icon | Use the same outlined gear in the toolbar and home menu. | Very low | TBD | Verified |
| UI-011 | Circular Back buttons | Match the themed Back buttons in Settings, New apps, Repositories and Favourites. | Low | TBD | Verified |
| UI-012 | Settings choices | Highlight selected rows, show a check mark and support multiple automatic update exclusions. | Medium | TBD | Verified |
| UI-013 | Floating search | Separate results from catalog headings and restore the previous list position on close. | High | TBD | Verified |
| UI-014 | Catalog tiles on transparent padding keep a margin | Some repository icons (reported on the phone: Fread, HeliBoard, OpenJot, Obtainium) are a rounded tile on transparent padding; when the perimeter is a gradient the single-color edge check fails and the tile stops at about 89% of the rounded container, leaving a visible margin. Improve the edge recognition so such tiles fill the container like flat ones. | Medium | TBD | Proposed |

## Reported issues

The [UI bug list](docs/AUDIT-BACKLOG.md#reported-ui-bugs) records the verified New apps preview, the deferred Settings preview and the verified Updates bar fix. The download button fix (UI-BUG-03) shipped in [release 37](CHANGELOG.md#v078-openstore37).

| ID | Issue | Scope | Complexity | Priority | Status |
| --- | --- | --- | --- | --- | --- |
| BUG-001 | Updates appear late | Reproduce cases where available updates do not appear immediately in Updates. Check when sync finishes, when database changes become visible and when the list refreshes. | TBD | TBD | Proposed |
| BUG-002 | Droid-ify links when sharing | Review links generated by Share on the app details page, including the fallback for other repositories. Remove unintended Droid-ify references while keeping existing links working. | Low-medium | TBD | Proposed |
| BUG-003 | Screenshot gallery snaps back | Investigate why swiping to the last screenshot in some app details pages, including Droid-ify, snaps back to the previous position. Make the last screenshot reachable in both orientations. | TBD | TBD | Verified |
| BUG-004 | Clipped Update button | Keep both actions aligned when the version wraps. | Low | TBD | Verified |
| BUG-005 | Launch button flash | Finish press feedback when app details pause. | Medium | TBD | Verified |
| BUG-006 | Short landscape screenshots | Size each preview to the shared height and preserve its aspect ratio. | Medium | TBD | Verified |

## Quality and maintenance

| ID | Improvement | Scope | Complexity | Priority | Status |
| --- | --- | --- | --- | --- | --- |
| TECH-001 | Code review and simplification | Review code added since the fork. Remove unused paths, consolidate duplicated logic and replace avoidable hardcoded values where this improves maintainability. | High | TBD | Proposed |
| TECH-002 | GitHub environment secrets | Move release signing secrets from repository settings to a GitHub environment. Limit access to the release job that needs them. Keep the [public certificate fingerprint](README.md#check-the-signing-certificate) available for download verification. | Medium | TBD | Proposed |
| TECH-003 | Translation review | Review all supported languages for missing, outdated or inconsistent strings and unintended references to the original app. Include the two search hints added in UI-013. | High | TBD | Proposed |

Performance follow-up: see the [working notes](docs/NOTES.md) for the verified 2026-12-28 sync measurements, confirmed on-device schema and query plans. The permanent-delete path uses PK indexes correctly. `download_stats_index(package_name)` is confirmed redundant — removal candidate for a future optimization branch. Fine-grained instrumentation, index changes and parallel repository sync (F-001) remain Proposed.
