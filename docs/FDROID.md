# F-Droid submission

Dado submitted [New app: OpenStore (!61091)](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/61091) from `dado94/fdroiddata:com.dado.openstore` to `fdroid/fdroiddata:master`. The [recipe](https://gitlab.com/dado94/fdroiddata/-/blob/com.dado.openstore/metadata/com.dado.openstore.yml) lives in the separate fdroiddata checkout. Dado confirmed that the fork is public, the source branch is unprotected and all pipelines passed, including the metadata formatting and lint checks. He checked both the fdroiddata and RFP issue trackers and found no related issues. The MR was closed. The [reviewer requested reopening it when ready](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/61091#note_4416103062).

The catalog icon in `metadata/en-US/images/icon.png` uses the OpenStore launcher artwork.

## Verified release and updates

- The recipe builds `v0.7.8-openstore.2` from commit `70d968ec6d0097838946afe61297412d44087b1e`. In a test starting with metadata for release `.1`, `fdroid checkupdates --auto` detected the published `.2` tag and generated the correct build entry. For a tag ending in `-openstore.N`, the recipe sets the version code to `1000000 + N` and derives the Gradle property `openstoreBuildNumber` from that code.
- The recipe removes three index JAR fixtures under `app/src/androidTest/assets` during scanning. Its postbuild step uses `reproducible-apk-tools@v0.3.0` to align the unsigned APK before F-Droid copies the GitHub release signature. Once published by F-Droid, the verified APK can update an installation obtained through Obtainium, and vice versa, subject to Android version-code rules.
- Local verification used the F-Droid build container with fdroidserver 2.4.6 and the official Gradle 9.8.1 distribution checksum added to its wrapper. `fdroid build --verbose com.dado.openstore:1000002` matched the GitHub binary and confirmed the allowed signing certificate. The reproduced signed APK had SHA-256 `3250ff9965314c11515e65d30cbced137950533656fffa4f5defbcf21945e125`.

## Remaining work

Keep the source branch while [Inclusion Policy, Quality Control §6](https://f-droid.org/docs/Inclusion_Policy/#quality-control) remains open. Document three months of active public development of OpenStore, or provide evidence for an applicable exception, such as public feedback from people using the fork. Revisit readiness with the reviewers once that evidence is available.

Before reopening !61091, follow the [recipe update instructions](../AGENTS.md#f-droid) and review outstanding checklist items and CI reports. After acceptance, confirm that F-Droid publishes the expected version.
