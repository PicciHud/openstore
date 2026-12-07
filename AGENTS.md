# OpenStore maintenance guide

OpenStore is dado’s fork of the Droid-ify Android client for F-Droid repositories. The goal is to keep upstream behavior and settings compatibility while making the main lists easier to navigate with one hand. Maintain the fork as a small series of replayable commits. Preserve the GPL v3-or-later license, the LICENSE file and the original credits in the README and app settings.

## Original scope and approved changes

The original mockup moved Explore, Installed and Updates from the top tabs to a bottom bar, with a bottom-right search FAB and a toolbar containing the app title, sync, sorting and menu. Preserve all behavior outside the approved changes. The first implementation used the display name `Openstore` and the application ID suffix `.bottomnav`.

The maintainer’s subsequent addendum takes precedence. The current specification below uses **OpenStore**, `com.dado.openstore`, animated scroll behavior, search on Explore and Installed, the upstream Update all position, and pull-to-refresh on Explore. App details retain their own screen. Keep the patch small enough to rebase on Droid-ify and publish the resulting signed APK from source.

## Working with dado

- Explain each step briefly in Italian for a first-time Android developer. Write repository code, comments, documentation and Conventional Commit messages in English.
- For multi-step implementation, propose small, independently testable steps. After each step, report the files changed, verification result and next step. Wait for “avanti” before starting the next one. If a material requirement is ambiguous, ask one focused question.
- For a local build or file deletion, give dado the exact command to run. For functional changes, request a debug build and wait for its result before committing. Distinguish device tests reported by dado from checks performed by the agent.
- Keep one focused commit per working step. Always obtain explicit confirmation before file deletions or destructive Git operations, including a hard reset or force push. Push only on explicit instruction. The scheduled sync already has a narrowly scoped push configured in its workflow.
- Preserve unrelated work. Avoid incidental refactors, dependency upgrades and package renames. Keep builds reproducible from source, use open-source dependencies and keep credentials outside the repository.

## Delivery phases

The original phases are complete. Use the following procedure when planning comparable work.

1. **Exploration, before edits.** Inspect the checkout in read-only mode. Report the upstream default branch (main at the initial baseline), local branch, remotes, tracking and working-tree status. Identify language, UI toolkit, architecture, toolchain versions and SDK levels. Trace the active navigation entry point, Fragment stack or navigation graph, layouts, tab selection and search. At baseline the home used TabLayoutMediator to connect the top TabLayout to ViewPager2. MainActivity managed screen changes directly. For each proposed change, list the files, reasons and likely upstream conflicts. In particular, TabsFragment shares upstream selection, search and restore logic; a home-only layout has less overlap. Cover the UI risks listed below. Give dado the baseline debug build command before changing any files; use a temporary copy if the checkout must stay untouched. Report environment prerequisites or errors and propose small buildable steps. Stop for plan approval.
2. **Implementation, after approval.** Make one scoped change, give dado `./gradlew assembleDebug`, obtain the result, summarize the diff, then commit the working step. If compilation fails, diagnose and correct it or explain the blocker before proceeding. Wait for “avanti”. At the end, give emulator or USB installation instructions and the acceptance checks for the modified screens.
3. **CI/CD, after the feature works and dado approves.** Implement and verify the sync and signed-release workflows separately. Explain the signing setup to the maintainer. The deployed workflow behavior and key ownership are recorded below.

## Branches and identity

- Fork and release source: `https://github.com/PicciHud/openstore`. Work on **custom**, the default branch and the target of both workflows. The fork’s main branch is separate. A merge to main is unnecessary for publication.
- Upstream: `https://github.com/Droid-ify/client`, the GitHub mirror of the Codeberg project. Sync follows upstream HEAD to discover the default branch.
- The display name is **OpenStore**. The release application ID is `com.dado.openstore`; debug adds `.debug`. Android can install both alongside Droid-ify. Keep the Kotlin namespace, component class names and imports under `com.looker.droidify`.
- Derive app-specific provider authorities and intent actions from the application ID. Preserve upstream deep links, OEM repository directories, database formats and backup import behavior. The settings credits identify dado and acknowledge Droid-ify and FoxyDroid.
- [assets/openstore.svg](assets/openstore.svg) is the source artwork. Android packages its adaptive, monochrome and legacy launcher resources. The [README](README.md) uses the SVG and links to GitHub Releases and Obtainium. Preserve percent-encoding of the badge’s nested `r` URL. The decoded value is `obtainium://add/https://github.com/PicciHud/openstore`.

### Files changed for the name and application ID

For future identity changes, report every file touched. The initial naming change and final rebrand together affected the following files (commits `0f541743` and `1537066e`):

- `app/build.gradle.kts` sets the application ID and retains the Kotlin namespace.
- `app/src/main/res/values/strings.xml` and `app/src/debug/res/values/strings.xml` set the visible label for release and debug across locales.
- `app/src/main/AndroidManifest.xml` and `receivers/CopyErrorReceiver.kt` derive the copy-error action from the variant ID. Provider authorities already used the application ID.
- `compose/appList/AppListScreen.kt`, `compose/settings/SettingsScreen.kt` and `di/NetworkModule.kt` cover the Compose title, credits, export filenames and HTTP user agent.
- `README.md` identifies the fork, maintainer and upstream license. Kotlin paths above are relative to `app/src/main/kotlin/com/looker/droidify/`.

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

### One-time signing setup (already completed)

For a new installation of the release tooling, restore the existing keystore from backup. The original setup below documents the commands for the maintainer. Generating another key for OpenStore would break the current update path.

1. For the original key only, dado created a private directory outside the checkout and ran:

   ```sh
   mkdir -p -m 700 "$HOME/.local/share/openstore-signing"
   keytool -genkeypair -storetype PKCS12 -alias openstore -keyalg RSA -keysize 3072 -validity 10000 \
     -keystore "$HOME/.local/share/openstore-signing/openstore.p12"
   ```

2. Save an encrypted backup of the keystore and retain its password in a password manager. On Linux, an authenticated maintainer can encode and transfer the **existing** keystore directly:

   ```sh
   base64 -w 0 "$HOME/.local/share/openstore-signing/openstore.p12" |
     gh secret set KEYSTORE_BASE64 --repo PicciHud/openstore
   ```

3. In GitHub repository Settings → Secrets and variables → Actions, set `KEY_ALIAS` to `openstore`, `KEYSTORE_PASSWORD` to the store password and `KEY_PASSWORD` to the private-key password (the same password for this PKCS12 setup). Treat the Base64 value as private key material.

## Milestones and remaining work

- **Completed:** baseline debug build; home navigation and search patch; scroll behavior; upstream Updates button restoration; Explore pull-to-refresh; final app identity, credits and launcher artwork.
- **Completed:** custom published as default branch; sync workflow successfully dispatched on GitHub; signed release built and installed alongside the original app; automatic release notes added.
- **Verified on the maintainer’s phone:** the new icon, importing Droid-ify settings, opening the README badge in Obtainium, and updating an installed OpenStore release through Obtainium with settings retained.
- **Next event:** wait for the next upstream change. On a failed sync, inspect the conflicting paths and propose a local resolution before changing remote history. On a successful new release, check the upstream base in its notes and the update in Obtainium.

## F-Droid submission

As of 2026-12-07, dado has opened **Draft: New app: OpenStore** from `dado94/fdroiddata:com.dado.openstore` to `fdroid/fdroiddata:master`. The [recipe](https://gitlab.com/dado94/fdroiddata/-/blob/com.dado.openstore/metadata/com.dado.openstore.yml) lives in the separate fdroiddata checkout. Dado confirmed that the fork is public, the source branch is unprotected and all pipelines passed, including the metadata formatting and lint checks. He checked both the fdroiddata and RFP issue trackers and found no related issues. The submission is awaiting review and inclusion.

### Verified release and updates

- The recipe builds `v0.7.8-openstore.2` from commit `70d968ec6d0097838946afe61297412d44087b1e`. In a test starting with metadata for release `.1`, `fdroid checkupdates --auto` detected the published `.2` tag and generated the correct build entry. For a tag ending in `-openstore.N`, the recipe sets the version code to `1000000 + N` and derives the Gradle property `openstoreBuildNumber` from that code.
- The recipe removes three index JAR fixtures under `app/src/androidTest/assets` during scanning. Its postbuild step uses `reproducible-apk-tools@v0.3.0` to align the unsigned APK before F-Droid copies the release signature.
- Local verification used the F-Droid build container with fdroidserver 2.4.6 and the official Gradle 9.8.1 distribution checksum added to its wrapper. `fdroid build --verbose com.dado.openstore:1000002` matched the GitHub binary and confirmed the allowed signing certificate. The reproduced signed APK had SHA-256 `3250ff9965314c11515e65d30cbced137950533656fffa4f5defbcf21945e125`.

### Remaining work

Keep the MR in Draft with [Inclusion Policy, Quality Control §6](https://f-droid.org/docs/Inclusion_Policy/#quality-control) open. Respond to maintainer feedback in the existing MR. Document three months of active public development of OpenStore, or provide evidence for an applicable exception, such as public feedback from people using the fork. Revisit readiness with the reviewers once that evidence is available.

If OpenStore publishes a newer release during review, run the update check in fdroiddata and keep the submission current. Before marking the MR ready, review outstanding checklist items and CI reports. After acceptance, confirm that F-Droid publishes the expected version.
