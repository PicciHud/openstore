package com.looker.droidify.model

import com.looker.droidify.network.isTrustedSelfUpdateUrl
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The latest OpenStore release as returned by the GitHub API
 * (`/repos/PicciHud/openstore/releases/latest`). Only the fields the app uses are mapped;
 * unknown keys are ignored.
 */
@Serializable
data class SelfUpdateRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<Asset> = emptyList(),
) {

    @Serializable
    data class Asset(
        val name: String,
        @SerialName("browser_download_url") val downloadUrl: String,
        val size: Long = 0L,
        val digest: String? = null,
    )

    /** Build number N from a tag `v<base>-openstore.<N>`, null when the tag does not match. */
    val buildNumber: Int?
        get() = TAG_REGEX.matchEntire(tagName)?.groupValues?.get(1)?.toIntOrNull()

    /** Version code of this release: 1_000_000 + N, the scheme in app/build.gradle.kts. */
    val versionCode: Long?
        get() = buildNumber?.let { VERSION_CODE_BASE + it }

    /**
     * The APK asset `OpenStore-<versionName>.apk`, null when the release carries none or the
     * download URL is not a trusted GitHub HTTPS URL: an untrusted URL is never downloaded.
     */
    val apkAsset: Asset?
        get() {
            val expected = "OpenStore-${tagName.removePrefix("v")}.apk"
            return assets.firstOrNull {
                it.name == expected && isTrustedSelfUpdateUrl(it.downloadUrl)
            }
        }

    /** SHA-256 of the APK from the asset digest `sha256:<hex>`, when GitHub provides one. */
    val apkSha256: String?
        get() = apkAsset?.digest
            ?.takeIf { it.startsWith(SHA256_PREFIX) }
            ?.removePrefix(SHA256_PREFIX)

    /**
     * True when this release is newer than the installed app. A release whose tag does not
     * match the OpenStore scheme is never an update. Debug builds (versionCode 780) always
     * compare as older than any release, which is useful when testing the feature.
     */
    fun isNewerThan(installedVersionCode: Long): Boolean =
        versionCode?.let { it > installedVersionCode } == true

    companion object {
        private const val VERSION_CODE_BASE = 1_000_000L
        private const val SHA256_PREFIX = "sha256:"
        private val TAG_REGEX = Regex("^v[0-9.]+-openstore\\.(\\d+)$")
        private val json = Json { ignoreUnknownKeys = true }

        /** Parses the API response body, null when the JSON is invalid. */
        fun parse(body: String): SelfUpdateRelease? = try {
            json.decodeFromString<SelfUpdateRelease>(body)
        } catch (e: Exception) {
            null
        }

        /** Encodes the release as JSON for persistence. */
        fun encode(release: SelfUpdateRelease): String =
            json.encodeToString(serializer(), release)
    }
}
