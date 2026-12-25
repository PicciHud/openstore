# F-Droid submission

**Status: suspended.** The [New app MR](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/61091) stays closed. It was closed until OpenStore meets [Inclusion Policy, Quality Control §6](https://f-droid.org/docs/Inclusion_Policy/#quality-control), and OpenStore has since become a hard fork of Droid-ify with its own release flow. The maintainer will decide whether to resubmit once the hard fork has a public development history. The record below documents the submission as it was.

The maintainer submitted [New app: OpenStore (!61091)](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/61091) from the `com.dado.openstore` branch of the maintainer's fdroiddata fork to `fdroid/fdroiddata:master`. The recipe, `metadata/com.dado.openstore.yml`, lives in that fork. The maintainer confirmed that the fork is public, the source branch is unprotected and all pipelines passed, including the metadata formatting and lint checks. The maintainer checked both the fdroiddata and RFP issue trackers and found no related issues. The MR was closed. The [reviewer requested reopening it when ready](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/61091#note_4416103062).

The catalog icon in `metadata/en-US/images/icon.png` uses the OpenStore launcher artwork.

## Verified release and updates

- For `v0.7.8-openstore.33` (commit `b995b59f`), workflow run 33 completed successfully and the public API verified the uploaded APK asset and release notes. The maintainer reported a successful installation through Obtainium on 2026-12-25. [DA CONFERMARE] The F-Droid recipe has not been rerun for this release; submission remains suspended.
- For `v0.7.8-openstore.31` (commit `b52eac21`), the maintainer reported a successful build and update installation through Obtainium on 2026-12-21. [DA CONFERMARE] The F-Droid recipe has not been rerun for this release; submission remains suspended.
- The recipe builds `v0.7.8-openstore.2` from commit `70d968ec6d0097838946afe61297412d44087b1e`. In a test starting with metadata for release `.1`, `fdroid checkupdates --auto` detected the published `.2` tag and generated the correct build entry. For a tag ending in `-openstore.N`, the recipe sets the version code to `1000000 + N` and derives the Gradle property `openstoreBuildNumber` from that code.
- The recipe removes three index JAR fixtures under `app/src/androidTest/assets` during scanning. Its postbuild step uses `reproducible-apk-tools@v0.3.0` to align the unsigned APK before F-Droid copies the GitHub release signature. Once published by F-Droid, the verified APK can update an installation obtained through Obtainium, and vice versa, subject to Android version-code rules.
- Local verification used the F-Droid build container with fdroidserver 2.4.6 and the official Gradle 9.8.1 distribution checksum added to its wrapper. `fdroid build --verbose com.dado.openstore:1000002` matched the GitHub binary and confirmed the allowed signing certificate. The reproduced signed APK had SHA-256 `3250ff9965314c11515e65d30cbced137950533656fffa4f5defbcf21945e125`.

## Before resubmitting

- Get the maintainer's approval to resume the submission.
- Show active public development of the hard fork, or evidence for an applicable exception, such as public feedback from people using it.
- Check that the recipe still detects tags `v<versionName>-openstore.N` and reproduces the latest published release. Run `fdroid checkupdates --auto com.dado.openstore` in fdroiddata.
- Reopen !61091, answer reviewer feedback there and review outstanding checklist items and CI reports.
- Decide whether the in-app OpenStore self-update mechanism is compatible with a future F-Droid submission. Submission remains suspended and no recipe change is authorized.
