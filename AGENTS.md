# OpenStore maintenance guide

OpenStore is dado's fork of Droid-ify (Android client for F-Droid repositories). Goal: keep upstream behavior and settings compatibility, with bottom navigation for one-handed use. Maintain the fork as a small series of replayable commits so it rebases cleanly on upstream.

- [Fork patches](docs/PATCHES.md) documents the functional changes, expected behavior and affected files.
- [Release signing](docs/SIGNING.md) documents the maintainer’s key setup.

## Working with dado

- Explain each step briefly in Italian (dado is a first-time Android developer). Repository code, comments, docs and commit messages are in English.
- Work in small, independently testable steps. After each step report: files changed, verification result, next step. Wait for "avanti" before the next one.
- If a material requirement is ambiguous, ask ONE focused question.
- Do not run local builds or delete files yourself: give dado the exact command and wait for the result. Distinguish device tests reported by dado from checks you performed.
- One focused Conventional Commit per working step. For functional changes, wait for a successful debug build before committing.
- Ask for explicit confirmation before file deletions and destructive Git operations (hard reset, force push). Push only on explicit instruction. The scheduled sync workflow has its own scoped push.
- Preserve unrelated work. No incidental refactors, dependency upgrades or package renames.
- Keep builds reproducible from source and credentials out of the repo.
- At the end of every task, update the docs that the change affects: `docs/PATCHES.md` (fork changes), `docs/FDROID.md` (MR status, releases), and this file (commands, rules, Code map paths). After an upstream sync, check that the paths in Code map still exist.

## License and dependencies

- The project is free software under the GPL v3 license inherited from upstream (GPL-3.0-or-later). Never change or weaken it. Keep LICENSE, copyright notices and the original credits in the README and app settings.
- Use only free/open-source code and libraries with licenses compatible with GPL v3 (e.g. Apache-2.0, MIT, BSD, LGPL, GPL). Do NOT add proprietary or closed-source components: no Google Play Services or Firebase, no proprietary SDKs, analytics, ads or crash reporters, no new proprietary binaries.
- Before adding or upgrading any dependency, state its license and ask dado. Prefer no new dependency.
- Do not copy code from sources with an incompatible or unknown license.
- Everything must build from source with free tools.

## Build

Run from the project root (dado runs them):

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Toolchain versions: see `app/build.gradle.kts`, `gradle/libs.versions.toml` and the Gradle wrapper. Re-check them after every upstream sync.

Debug uses `.debug` suffix and its own data, and includes LeakCanary. Use the signed GitHub release for update tests with Obtainium and Tern. To reproduce the unsigned CI APK, run `./gradlew assembleRelease -PopenstoreBuildNumber=N` (replace N with the integer run number from the release notes).

## Identity

- Display name: **OpenStore**. Release applicationId: `com.dado.openstore` (debug: `.debug`). Installs alongside Droid-ify.
- Keep the Android TV banner in `app/src/main/res/drawable/tv_banner.xml` aligned with the OpenStore launcher artwork.
- Kotlin namespace, class names and imports stay under `com.looker.droidify`. Never rename the package.
- App-specific provider authorities and the private copy-error intent action derive from the applicationId. Preserve upstream deep links, OEM repo directories, database formats and backup import.
- Credits identify dado and acknowledge Droid-ify and FoxyDroid.
- README badge: keep the percent-encoding of the nested `r` URL (decoded: `obtainium://add/https://github.com/PicciHud/openstore`).
- For any identity change, list every file touched.

## Branches and upstream

- Fork and release source: `https://github.com/PicciHud/openstore`. Work on `custom` (default branch, target of the sync and release workflows). The fork's `main` is unused for publishing.
- Upstream: `https://github.com/Droid-ify/client` (GitHub mirror of Codeberg). Sync uses the tag from GitHub’s latest published stable release.

## Android architecture

Kotlin, Views/XML with View Binding, Compose in some screens. `MainActivity` manages the Fragment stack; `TabsFragment` hosts the ViewPager2 and child `AppListFragment`s. Preserve the pager, swipe preference, list position, search state, back navigation and notification entry into Updates.

After UI changes check: light/dark, portrait/landscape, narrow screens, gesture navigation, insets, keyboard. Use a scrollable catalog: FAB clears the bar, last row reachable, active list preserved after scrolling or returning from details. For sync changes test a successful refresh and an offline failure.

## Code map

Kotlin paths below are relative to `app/src/main/kotlin/com/looker/droidify/`. The home layouts are under `app/src/main/res/layout/`.

- Keep the launcher icon beside the home title and hide it during search. Navigation and toolbar search use `MainActivity.kt` and `ui/tabsFragment/TabsFragment.kt`.
- List scrolling, the search FAB, the Explore scroll-to-top button and pull-to-refresh use `ui/appList/AppListFragment.kt`.
- Fast-scroller gestures in `widget/RecyclerFastScroller.kt` report their direction to the active app list.
- Repository sync runs in `service/SyncService.kt`. `service/ManualRefreshViewModel.kt` owns the pending manual request for `MainActivity.kt`.
- The force-sync command in `ui/repository/RepositoriesFragment.kt` calls `Droidify.kt` to reset the privacy data timestamps before forcing a repository sync.
- Settings and credits live in `compose/settings/SettingsScreen.kt`.

## CI/CD

- Pin external actions to a verified full commit SHA and include the release tag in a comment.
- Keep the upstream notification workflow at `.github/workflows/notify.yml.disabled` to prevent upstream notifications and Codeberg publication.
- `.github/workflows/sync-upstream.yml`: Daily at 04:17 UTC and on manual dispatch. Rebase `custom` onto the stable release commit when needed. A conflict fails the job and lists the paths. Push uses an explicit lease on the previous remote SHA. On conflict, propose a local resolution and obtain dado’s approval before changing remote history.
- `.github/workflows/build-release.yml`: After a successful sync, build only if the stable release lacks a corresponding OpenStore release. Check again after a failed build, even if the next sync has nothing to rebase. Manual dispatch on `custom` can publish fork-only changes. For a tagged commit, skip only after verifying that each OpenStore release is published with its expected APK. Fail if verification fails. Manual builds use the dispatch SHA. Automatic builds use the commit recorded by the successful sync run and attempt, including when a job is retried. A plain push does not publish.
- Before uploading release inputs, run the launcher smoke test on the release APK. To check a debug install on an unlocked English or Italian device, run `python3 .github/scripts/test-home-navigation.py com.dado.openstore.debug` after installing the debug APK.
- Before the first automatic build for a stable tag, check that the fork's numeric base `versionName` matches that tag. The separate assignment that appends the OpenStore suffix must not enter this comparison.
- The maintainer has chosen automatic signing and publication after a successful stable sync and build. This trusts the upstream application code included in the release.
- Build the unsigned APK with read-only repository access. Sign on a separate runner using the artifact from that build. Keep signing secrets scoped to the signing step and keep checkout and Gradle out of the signing job.
- Release scheme (keep it): version name `<upstream version>-openstore.<run number>`, tag `v<version name>`, asset `OpenStore-<version name>.apk`, versionCode `1_000_000 + run number`. Never break the increasing counter.
- Immediately before publishing, check all published OpenStore release numbers. Fail a stale retry before creating a release or modifying a draft if a higher number is already public.
- Release notes state the upstream base version/commit and list fork patches vs the previous OpenStore release (patches replayed by rebase appear once; if only upstream changed, say so).

## Signing (rules)

- Secrets (GitHub Actions): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- The maintainer owns the key and its backup. The same signing identity must be kept for updates.
- CI must verify the signed APK against the single release certificate pinned in the workflow before publication. See [Release signing](docs/SIGNING.md) for its public fingerprint.
- Never generate a replacement key, print credentials, or commit a keystore, its Base64 or passwords.

## F-Droid

- Maintain `metadata/com.dado.openstore.yml` in the separate fdroiddata checkout. See the [submission record](docs/FDROID.md) for the status of the “New app: OpenStore” MR.
- The recipe detects tags matching `v<upstream>-openstore.N`, computes versionCode as `1000000 + N` and passes N to Gradle via `openstoreBuildNumber` to reproduce the release. Obtain dado’s approval before changing this scheme, the signing identity, or anything affecting reproducibility, including the Gradle wrapper, toolchain and build configuration.
- Reopen the existing MR once [Inclusion Policy, Quality Control §6](https://f-droid.org/docs/Inclusion_Policy/#quality-control) is satisfied. Answer reviewer feedback in the existing MR.
- While the MR is closed, intermediate releases can wait. Before reopening it, run `fdroid checkupdates --auto com.dado.openstore` in fdroiddata and ensure the MR contains the recipe for the latest published OpenStore release.
