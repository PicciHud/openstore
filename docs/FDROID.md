# F-Droid submission

**Status: suspended.** The [New app MR](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/61091) stays closed until OpenStore meets the [Inclusion Policy, Quality Control §6](https://f-droid.org/docs/Inclusion_Policy/#quality-control) and the maintainer decides to resubmit. Do not reopen the MR or change the fdroiddata recipe without the maintainer's approval.

## Recipe record

- The recipe `metadata/com.dado.openstore.yml` lives in the maintainer's fdroiddata fork, on the `com.dado.openstore` branch; the MR was submitted from there to `fdroid/fdroiddata:master`. All pipelines passed (metadata formatting and lint checks).
- The catalog icon in `metadata/en-US/images/icon.png` uses the OpenStore launcher artwork.
- For a tag ending in `-openstore.N`, the recipe sets the version code to `1000000 + N` and derives the Gradle property `openstoreBuildNumber` from that code.
- The recipe removes three index JAR fixtures under `app/src/androidTest/assets` during scanning. Its postbuild step uses `reproducible-apk-tools@v0.3.0` to align the unsigned APK before F-Droid copies the GitHub release signature.
- The recipe's `AllowedAPKSigningKeys` matches the release certificate pinned in [SIGNING.md](SIGNING.md). Once published by F-Droid, the verified APK can update an installation obtained through Obtainium, and vice versa, subject to Android version-code rules.

## Before resubmitting

- Get the maintainer's approval to resume the submission.
- Show active public development of the hard fork, or evidence for an applicable exception, such as public feedback from people using it.
- Check that the recipe still detects tags `v<versionName>-openstore.N` and reproduces the latest published release: run `fdroid checkupdates --auto com.dado.openstore` in fdroiddata.
- Reopen !61091, answer reviewer feedback there and review outstanding checklist items and CI reports.
- Decide whether the in-app OpenStore self-update mechanism is compatible with a future F-Droid submission.
