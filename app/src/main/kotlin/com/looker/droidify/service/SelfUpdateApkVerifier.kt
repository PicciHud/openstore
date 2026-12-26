package com.looker.droidify.service

import android.content.Context
import com.looker.droidify.BuildConfig
import com.looker.droidify.data.encryption.sha256
import com.looker.droidify.data.model.hex
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.utility.common.extension.getPackageArchiveInfoCompat
import com.looker.droidify.utility.common.extension.signerHashes
import com.looker.droidify.utility.common.extension.versionCodeCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * Verifies a downloaded OpenStore APK before it is handed to the system installer. Every check
 * must pass: the SHA-256 against the GitHub asset digest (mandatory: a release without a digest
 * is rejected, fail closed), the package name, the version code and — the check that matters
 * most — the signature against the pinned release certificate, so an APK signed with any other
 * key is never offered for install.
 */
class SelfUpdateApkVerifier @Inject constructor(
    @ApplicationContext context: Context,
) {

    sealed interface Result {
        data object Valid : Result
        sealed interface Invalid : Result {
            data object Hash : Invalid
            data object NotAnApk : Invalid
            data object PackageName : Invalid
            data object VersionCode : Invalid
            data object Signature : Invalid
        }
    }

    private val packageManager = context.packageManager

    fun verify(file: File, release: SelfUpdateRelease): Result {
        // Fail closed: without the GitHub asset digest the APK cannot be hash-verified.
        val expected = release.apkSha256 ?: return Result.Invalid.Hash
        if (!sha256(file).hex().equals(expected, ignoreCase = true)) {
            return Result.Invalid.Hash
        }
        val info = packageManager.getPackageArchiveInfoCompat(file.path)
            ?: return Result.Invalid.NotAnApk
        return decide(
            packageName = info.packageName,
            versionCode = info.versionCodeCompat,
            signerHashes = info.signerHashes,
            release = release,
        )
    }

    companion object {
        /** The release applicationId: the debug suffix removed from the running build's id. */
        val RELEASE_PACKAGE_NAME: String = BuildConfig.APPLICATION_ID.removeSuffix(".debug")

        /**
         * SHA-256 of the OpenStore release certificate, from docs/SIGNING.md. The same signing
         * identity must be kept for updates; an APK signed with any other key is not ours.
         */
        const val RELEASE_CERT_SHA256 =
            "441ce33e1bc82b42206a2e2cb0653fe2e10675e0f9597c65badfbca99a27d7f6"

        /** The metadata checks, kept separate from APK parsing so they are unit testable. */
        internal fun decide(
            packageName: String?,
            versionCode: Long,
            signerHashes: List<String>,
            release: SelfUpdateRelease,
        ): Result {
            if (packageName != RELEASE_PACKAGE_NAME) {
                return Result.Invalid.PackageName
            }
            val expectedVersionCode = release.versionCode
            if (expectedVersionCode == null || versionCode != expectedVersionCode) {
                return Result.Invalid.VersionCode
            }
            if (signerHashes.none { it.equals(RELEASE_CERT_SHA256, ignoreCase = true) }) {
                return Result.Invalid.Signature
            }
            return Result.Valid
        }
    }
}
