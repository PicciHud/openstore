package com.looker.droidify.service

import android.content.Context
import androidx.annotation.StringRes
import com.looker.droidify.data.encryption.sha256
import com.looker.droidify.data.model.hex
import com.looker.droidify.model.Release
import com.looker.droidify.network.validation.FileValidator
import com.looker.droidify.network.validation.ValidationResult
import com.looker.droidify.utility.common.extension.getPackageArchiveInfoCompat
import com.looker.droidify.utility.common.extension.signerHashes
import com.looker.droidify.utility.common.extension.versionCodeCompat
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.looker.droidify.R.string as strings

class ReleaseFileValidator(
    private val context: Context,
    private val packageName: String,
    private val release: Release,
) : FileValidator {

    // Hashing and PackageManager parsing are blocking: run them off the main thread.
    override suspend fun validate(file: File): ValidationResult = withContext(Dispatchers.IO) {
        val checksum = sha256(file).hex()
        if (!checksum.equals(release.hash, ignoreCase = true)) {
            return@withContext invalid(strings.integrity_check_error_DESC)
        }
        val packageInfo = context.packageManager.getPackageArchiveInfoCompat(file.path)
            ?: return@withContext invalid(strings.file_format_error_DESC)
        if (packageInfo.packageName != packageName ||
            packageInfo.versionCodeCompat != release.versionCode
        ) {
            return@withContext invalid(strings.invalid_metadata_error_DESC)
        }

        if (!isSignerAccepted(release.signature, packageInfo.signerHashes)) {
            return@withContext invalid(strings.invalid_signature_error_DESC)
        }

        val permissions = packageInfo.permissions
            ?.map { it.name }
            ?.toSet()
            .orEmpty()
        if (!release.permissions.containsAll(permissions)) {
            return@withContext invalid(strings.invalid_permissions_error_DESC)
        }
        ValidationResult.Valid
    }

    private fun invalid(@StringRes id: Int): ValidationResult.Invalid =
        ValidationResult.Invalid(context.getString(id))
}

/**
 * True when the APK has a usable signer and, if the index names the release signer, the APK is
 * signed by it or by a later key in the same rotation lineage. An index without a signer only
 * requires a usable signer, as before (R-02).
 */
internal fun isSignerAccepted(expectedSigner: String, apkSigners: Collection<String>): Boolean {
    val signers = apkSigners.filter { it.isNotBlank() }
    if (signers.isEmpty()) return false
    if (expectedSigner.isBlank()) return true
    return signers.any { it.equals(expectedSigner, ignoreCase = true) }
}
