# Changes from Droid-ify

OpenStore is a hard fork of Droid-ify 0.7.8 plus development commits up to `1e1550ba` (2026-10-23).
This file records fork-specific behavior to preserve. Kotlin paths are relative to
`app/src/main/kotlin/com/looker/droidify/`. Layout files are in `app/src/main/res/layout/`.

## Behavior reference

| Area | Key files | Behavior to preserve |
|---|---|---|
| Navigation | `ui/tabsFragment/TabsFragment.kt`, `ui/PageStack.kt`, `ui/PagePopGesture.kt` | Bottom bar (portrait) / navigation rail (landscape); pager, swiping, list position, search state, predictive back; both bar and rail fade in after layout (`alpha=0` → `1`) |
| Home menu | `ui/tabsFragment/HomeMenuSheet.kt` | Gear opens bottom sheet with Favourites, Repositories, Settings |
| Floating search | `ui/tabsFragment/TabsFragment.kt`, `widget/FocusSearchView.kt`, `floating_search.xml` | Panel stays attached; Back hides keyboard first; position restored on close; New apps search is local |
| List recreation | `database/CursorOwner.kt`, `database/QueryLoader.kt`, `ui/appList/AppListViewModel.kt` | Retained loader + cursor reused for equal requests; scroll/carousel position preserved across recreation |
| Updates list | `ui/appList/UpdatesCursor.kt`, `ui/appList/AppListAdapter.kt` | Row metadata prepared in `QueryLoader` before delivery; progress uses cached package→position map; single `notifyDataSetChanged()` per cursor delivery |
| New apps rail | `ui/appList/NewAppsRail.kt`, `ui/appList/NewAppsPager.kt` | Max 10 packages, auto-advance 5s, arrow page; full list newest 50 grouped by day; tones cache scoped to rail instance |
| Explore filter | `model/ProductFilter.kt`, `ui/tabsFragment/FilterSheet.kt`, `FilterColors.kt` | In-memory only; one category group + one repository; category colors reserved before repository positions |
| App icons | `utility/common/extension/AppIcon.kt`, `widget/CatalogIconTransformation.kt` | Canonical 128px probe for colors; gradient margin cropping after edge check fails; block pixel reads (`getPixels()`) |
| App details | `ui/appDetail/AppDetailAdapter.kt`, `AppDetailFragment.kt`, `widget/ScallopDrawable.kt` | Screenshot previews at common height with cached aspect ratios; PackageManager IPC for `isSystemApplication`/`getLauncherActivities` on IO; permission resolution still on main thread (A-01a/b in backlog) |
| Favourites | `database/Database.kt` (`getFavouritesStream`), `ui/favourites/FavouritesViewModel.kt` | Same product selection as unfiltered Explore, saved package order |
| Sync | `service/SyncService.kt`, `index/RepositoryUpdater.kt` | Temporary tables committed only for enabled, non-deleted repos; `Binder.sync()` reads repos on IO; `handleUpdates()` wraps SharedPreferences/notification/Shizuku in IO; `handleNextTask()` still queries DB on main thread (A-02 in backlog) |
| Downloads | `service/DownloadService.kt`, `service/DownloadQueue.kt` | One APK at a time; queue mutations on main; wait for cancelled job before next; Live Update on Android 16+ |
| Installers | `installer/InstallManager.kt`, `installer/installers/` | Only SESSION, SHIZUKU, ROOT; SESSION default; old LEGACY reads as SESSION; session lifecycle managed by boot count |
| Installation notifications | `utility/notifications/InstallNotification.kt` | Success tap opens app; confirmation and completion intents separate |
| Self-update | `service/SelfUpdateChecker.kt`, `SelfUpdateManager.kt`, `SelfUpdateApkVerifier.kt`, `work/SelfUpdateWorker.kt` | ETag conditional requests; 1MB body cap; HTTPS-only GitHub; SHA-256 + signature verification (fail-closed); `sha256()` synchronized |
| Backup | `datastore/exporter/SettingsExporter.kt`, `database/RepositoryExporter.kt` | Output stream closed before returning; errors propagate to ViewModel |
| Themes | `Droidify.kt`, `MainActivity.kt`, `StartupTheme.kt` | Theme flow on IO; first draw gated if settings arrive late; System/Light/Dark; old black themes read as Dark/System |
| Typography | `res/values/typography.xml`, `compose/theme/Type.kt` | Nunito: 400 body, 500 versions, 600 headings, 700 app names; monospace for fingerprints |
| Settings | `compose/settings/` | Bottom sheets dispatch choices before hide animation; single/multiple choice accessibility preserved |
| Networking | `di/NetworkModule.kt` | Invalid proxy blocks all requests; non-HTTPS to GitHub refused (redirects included); plain-HTTP repo hosts allowed |
| Receiver | `Droidify.kt` | `ContextCompat.registerReceiver` with `RECEIVER_NOT_EXPORTED` for package broadcasts (Android 14+) |
| SHA-256 | `data/encryption/Sha256.kt` | All variants synchronized on shared `MessageDigest`; covered by `Sha256Test` |
| Database schema | `database/Database.kt` | Single SQLiteOpenHelper db `droidify`; PK indexes cover permanent deletes; `download_stats_index` redundant (DB-01 in backlog) |

## Identity

- Display name: **OpenStore**. Release applicationId: `com.dado.openstore` (debug: `.debug`).
- Kotlin namespace stays `com.looker.droidify`. Never rename the package.
- Provider authorities and copy-error intent action derive from the applicationId.
- Preserve Droid-ify deep links, OEM repo directories, database formats and backup import.
- README badge keeps percent-encoding of the nested `r` URL.

## Release scheme

- Version name: `<versionName>-openstore.<N>` (base `0.7.8` in `app/build.gradle.kts`)
- Tag: `v<versionName>-openstore.<N>`; asset: `OpenStore-<versionName>-openstore.<N>.apk`
- versionCode: `1_000_000 + N`; never break the increasing counter
- Build unsigned: `./gradlew assembleRelease -PopenstoreBuildNumber=N`
- Sign in CI with secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`
