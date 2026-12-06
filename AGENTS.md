# OpenStore maintenance guide

OpenStore is dado’s fork of the Droid-ify Android client for F-Droid repositories. The goal is to keep upstream behavior and settings compatibility while making the main lists easier to navigate with one hand. Maintain the fork as a small series of replayable commits. Preserve the GPL v3-or-later license, the LICENSE file and the original credits in the README and app settings.

## Working with dado

- Explain each step briefly in Italian for a first-time Android developer. Write repository code, comments, documentation and Conventional Commit messages in English.
- For multi-step implementation, propose small, independently testable steps. After each step, report the files changed, verification result and next step. Wait for “avanti” before starting the next one.
- For a local build or file deletion, give dado the exact command to run. For functional changes, request a debug build and wait for its result before committing. Distinguish device tests reported by dado from checks performed by the agent.
- Keep one focused commit per working step. Ask before destructive Git operations, including a hard reset or force push. Push only on explicit instruction. The scheduled sync already has a narrowly scoped push configured in its workflow.
- Preserve unrelated work. Avoid incidental refactors, dependency upgrades and package renames. Keep builds reproducible from source, use open-source dependencies and keep credentials outside the repository.

## Branches and identity

- Fork and release source: `https://github.com/PicciHud/openstore`. Work on **custom**, the default branch and the target of both workflows. The fork’s main branch is separate. A merge to main is unnecessary for publication.
- Upstream: `https://github.com/Droid-ify/client`, the GitHub mirror of the Codeberg project. Sync follows upstream HEAD to discover the default branch.
- The display name is **OpenStore**. The release application ID is `com.dado.openstore`; debug adds `.debug`. Android can install both alongside Droid-ify. Keep the Kotlin namespace, component class names and imports under `com.looker.droidify`.
- Derive app-specific provider authorities and intent actions from the application ID. Preserve upstream deep links, OEM repository directories, database formats and backup import behavior. The settings credits identify dado and acknowledge Droid-ify and FoxyDroid.
- [assets/openstore.svg](assets/openstore.svg) is the source artwork. Android packages its adaptive, monochrome and legacy launcher resources. The [README](README.md) uses the SVG and links to GitHub Releases and Obtainium. Preserve percent-encoding of the badge’s nested `r` URL. The decoded value is `obtainium://add/https://github.com/PicciHud/openstore`.

## Android implementation and acceptance criteria

The project uses Kotlin, Android Views/XML with View Binding, and Compose in some screens. MainActivity manages the Fragment stack. TabsFragment hosts the ViewPager2 and its child AppListFragments. Retain the pager, swipe preference, list position, search state, back navigation and notification entry into Updates.

| Area | Expected behavior | Main implementation |
| --- | --- | --- |
| Home | Bottom navigation shows Explore, Installed and Updates on the lists and during home search. Selection follows taps, swipes and programmatic page changes. App details keep their own screen. | TabsFragment.kt, tabs_content.xml |
| Toolbar | Show the app title, sorting and menu. Keep the category selector and sync progress where applicable. | TabsFragment.kt, tabs_toolbar.xml |
| Search and scroll | Explore and Installed have a bottom-end search FAB opening the existing toolbar search. Scrolling down hides the bar and search FAB with animation and releases the space. Scrolling up or changing pages restores the controls. | AppListFragment.kt, TabsFragment.kt |
| Updates | Show no search FAB, including after scrolling. Preserve upstream’s conditional Update all action, anchored bottom-end with its original 16 dp margin. | recycler_view_with_fab.xml, AppListFragment.kt |
| Repository refresh | Pull down at the top of Explore to request the existing manual sync. The refresh indicator follows service activity through completion or failure. Keep the gesture exclusive to Explore and omit the sync action from the navigation. | AppListFragment.kt, TabsFragment.kt, SyncService.kt |

After relevant UI changes, check light and dark themes, portrait and landscape, narrow screens, gesture navigation, system insets and the keyboard. Use a scrollable catalog to check that the FAB clears the bar, the last row is reachable, and scrolling or returning from details preserves the active list. For sync changes, test successful refresh and an offline failure.

## Local build and installation

At the original fork baseline the wrapper uses Gradle 9.8.1, AGP 9.4.1 and Kotlin 2.4.21. The daemon requests JetBrains JDK 21, with Java 17 source and target compatibility. The app builds against Android 37.1, supports API 23 and generated a target SDK of 37. Consult [app/build.gradle.kts](app/build.gradle.kts), [the version catalog](gradle/libs.versions.toml) and the Gradle wrapper/toolchain files after an upstream change.

Commands for dado to run from the project root:

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Debug includes LeakCanary and has its own app data. Use the signed release for Obtainium update tests. To reproduce the unsigned release for a specific CI run, pass its number with `./gradlew assembleRelease -PopenstoreBuildNumber=N`, replacing N with the number in the release notes.

## Sync, signing and publication

1. [Sync upstream](.github/workflows/sync-upstream.yml) runs Mondays at **04:17 UTC** and supports manual dispatch. It fetches upstream HEAD and rebases custom. A conflict fails the job and lists the affected paths. The push uses an explicit lease on the previous remote SHA to protect concurrent updates.
2. [Build OpenStore release](.github/workflows/build-release.yml) runs after a successful sync on custom, including a successful no-op sync, or via manual dispatch. It checks the current custom commit. An existing OpenStore release tag on that commit skips the build. A plain push alone does not publish an APK.
3. CI sets up Java and the Gradle cache, builds the release, checks alignment, signs with apksigner and verifies the signature. The release tag points to the exact source commit. GitHub Releases hosts the signed APK that Obtainium tracks.
4. Keep the accepted scheme: version name `<upstream version>-openstore.<run number>`, tag prefixed with `v`, asset `OpenStore-<version name>.apk`, and release version code `1_000_000 + run number`. Preserve the increasing counter when changing the workflow. Skipped runs can leave gaps.
5. Release notes identify the upstream base version and commit, and compare fork patches against the previous published OpenStore release. Equivalent patches replayed by a rebase should appear only once. If only upstream changed, say so.

Signing uses GitHub Actions repository secrets **KEYSTORE_BASE64**, **KEYSTORE_PASSWORD**, **KEY_ALIAS** and **KEY_PASSWORD**. The maintainer owns the release key and its encrypted backup. Keep the same signing identity for updates. Never generate a replacement on the maintainer’s behalf, print credentials, or commit a keystore, its Base64 encoding or passwords.

## Milestones and remaining work

- **Completed:** baseline debug build; home navigation and search patch; scroll behavior; upstream Updates button restoration; Explore pull-to-refresh; final app identity, credits and launcher artwork.
- **Completed:** custom published as default branch; sync workflow successfully dispatched on GitHub; signed release built and installed alongside the original app; automatic release notes added.
- **Verified on the maintainer’s phone:** the new icon, importing Droid-ify settings, opening the README badge in Obtainium, and updating an installed OpenStore release through Obtainium with settings retained.
- **Next event:** wait for the next upstream change. On a failed sync, inspect the conflicting paths and propose a local resolution before changing remote history. On a successful new release, check the upstream base in its notes and the update in Obtainium.
- **Deferred:** F-Droid publication. Keep the source buildable with free dependencies. Prepare submission metadata only when dado explicitly starts that phase.
