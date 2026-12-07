# OpenStore maintenance guide

OpenStore is dado's fork of Droid-ify (Android client for F-Droid repositories). Goal: keep upstream behavior and settings compatibility, with bottom navigation for one-handed use. Maintain the fork as a small series of replayable commits so it rebases cleanly on upstream. Free software under GPL v3 (see License and dependencies). Keep LICENSE and the original credits (README, app settings).

See the following guides.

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
- At the end of every task, update `docs/PATCHES.md` and this file if commands, rules or structure changed.

## License and dependencies

- The project is free software under the GPL v3 license inherited from upstream (GPL-3.0-or-later). Never change or weaken it. Keep the LICENSE file and copyright notices intact.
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

Debug uses `.debug` suffix and its own data, and includes LeakCanary. Use the signed release for Obtainium update tests. To reproduce the unsigned CI APK, run `./gradlew assembleRelease -PopenstoreBuildNumber=N` (replace N with the integer run number from the release notes).

## Identity

- Display name: **OpenStore**. Release applicationId: `com.dado.openstore` (debug: `.debug`). Installs alongside Droid-ify.
- Kotlin namespace, class names and imports stay under `com.looker.droidify`. Never rename the package.
- App-specific provider authorities and the private copy-error intent action derive from the applicationId. Preserve upstream deep links, OEM repo directories, database formats and backup import.
- Credits identify dado and acknowledge Droid-ify and FoxyDroid.
- README badge: keep the percent-encoding of the nested `r` URL (decoded: `obtainium://add/https://github.com/PicciHud/openstore`).
- For any identity change, list every file touched.

## Branches and upstream

- Fork and release source: `https://github.com/PicciHud/openstore`. Work on `custom` (default branch, target of the sync and release workflows). The fork's `main` is unused for publishing.
- Upstream: `https://github.com/Droid-ify/client` (GitHub mirror of Codeberg). Sync follows upstream HEAD to find the default branch.

## Android architecture

Kotlin, Views/XML with View Binding, Compose in some screens. `MainActivity` manages the Fragment stack; `TabsFragment` hosts the ViewPager2 and child `AppListFragment`s. Preserve the pager, swipe preference, list position, search state, back navigation and notification entry into Updates.

After UI changes check: light/dark, portrait/landscape, narrow screens, gesture navigation, insets, keyboard. Use a scrollable catalog: FAB clears the bar, last row reachable, active list preserved after scrolling or returning from details. For sync changes test a successful refresh and an offline failure.

## Code map

Kotlin paths below are relative to `app/src/main/kotlin/com/looker/droidify/`. The home layouts are under `app/src/main/res/layout/`.

- Navigation and toolbar search use `MainActivity.kt` and `ui/tabsFragment/TabsFragment.kt`.
- List scrolling, the search FAB and pull-to-refresh use `ui/appList/AppListFragment.kt`.
- Repository sync runs in `service/SyncService.kt`.
- Settings and credits live in `compose/settings/SettingsScreen.kt`.

## CI/CD

- `.github/workflows/sync-upstream.yml`: Mondays 04:17 UTC + manual. Rebases `custom` on upstream HEAD. A conflict fails the job and lists the paths. Push uses an explicit lease on the previous remote SHA.
- `.github/workflows/build-release.yml`: runs after a successful sync (including no-op) or manually. Skips if the current `custom` commit already has an OpenStore release tag. A plain push does not publish.
- Release scheme (keep it): version name `<upstream version>-openstore.<run number>`, tag `v<version name>`, asset `OpenStore-<version name>.apk`, versionCode `1_000_000 + run number`. Never break the increasing counter.
- Release notes state the upstream base version/commit and list fork patches vs the previous OpenStore release (patches replayed by rebase appear once; if only upstream changed, say so).

## Signing (rules)

- Secrets (GitHub Actions): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- The maintainer owns the key and its backup. The same signing identity must be kept for updates.
- Never generate a replacement key, print credentials, or commit a keystore, its Base64 or passwords.

## Failed sync

Inspect the conflicting paths and propose a local resolution. Do not touch remote history before dado approves.

## F-Droid submission

As of 2026-12-07, dado has opened **Draft: New app: OpenStore** from `dado94/fdroiddata:com.dado.openstore` to `fdroid/fdroiddata:master`. The [recipe](https://gitlab.com/dado94/fdroiddata/-/blob/com.dado.openstore/metadata/com.dado.openstore.yml) lives in the separate fdroiddata checkout. Dado confirmed that the fork is public, the source branch is unprotected and all pipelines passed, including the metadata formatting and lint checks. He checked both the fdroiddata and RFP issue trackers and found no related issues. The submission is awaiting review and inclusion.

### Verified release and updates

- The recipe builds `v0.7.8-openstore.2` from commit `70d968ec6d0097838946afe61297412d44087b1e`. In a test starting with metadata for release `.1`, `fdroid checkupdates --auto` detected the published `.2` tag and generated the correct build entry. For a tag ending in `-openstore.N`, the recipe sets the version code to `1000000 + N` and derives the Gradle property `openstoreBuildNumber` from that code.
- The recipe removes three index JAR fixtures under `app/src/androidTest/assets` during scanning. Its postbuild step uses `reproducible-apk-tools@v0.3.0` to align the unsigned APK before F-Droid copies the release signature.
- Local verification used the F-Droid build container with fdroidserver 2.4.6 and the official Gradle 9.8.1 distribution checksum added to its wrapper. `fdroid build --verbose com.dado.openstore:1000002` matched the GitHub binary and confirmed the allowed signing certificate. The reproduced signed APK had SHA-256 `3250ff9965314c11515e65d30cbced137950533656fffa4f5defbcf21945e125`.

### Remaining work

Keep the MR in Draft with [Inclusion Policy, Quality Control §6](https://f-droid.org/docs/Inclusion_Policy/#quality-control) open. Respond to maintainer feedback in the existing MR. Document three months of active public development of OpenStore, or provide evidence for an applicable exception, such as public feedback from people using the fork. Revisit readiness with the reviewers once that evidence is available.

If OpenStore publishes a newer release during review, run the update check in fdroiddata and keep the submission current. Before marking the MR ready, review outstanding checklist items and CI reports. After acceptance, confirm that F-Droid publishes the expected version.
