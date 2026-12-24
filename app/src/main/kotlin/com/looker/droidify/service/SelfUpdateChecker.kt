package com.looker.droidify.service

import com.looker.droidify.model.SelfUpdateRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject

/**
 * Checks GitHub for a newer OpenStore release. Uses the shared HTTP client, so the proxy
 * setting, the timeouts and the OpenStore User-Agent apply as everywhere else.
 *
 * The check is conditional: the caller passes the stored ETag and the server answers 304 when
 * nothing changed, which saves bandwidth and does not consume the GitHub rate limit. The caller
 * persists the new ETag returned in the result.
 */
class SelfUpdateChecker @Inject constructor(
    private val client: OkHttpClient,
) {

    sealed interface Result {
        /** A newer release with its APK asset; [etag] is the new ETag to store. */
        data class UpdateAvailable(val release: SelfUpdateRelease, val etag: String) : Result

        /** The latest release is not newer than the installed app; [etag] is the new ETag. */
        data class UpToDate(val etag: String) : Result

        /** The server answered 304: nothing changed since the stored ETag. */
        data object NotModified : Result

        sealed interface Error : Result {
            data object NoConnection : Error
            data object Timeout : Error
            data class Http(val code: Int) : Error
            data object InvalidResponse : Error
        }
    }

    suspend fun check(installedVersionCode: Long, etag: String): Result =
        check(LATEST_RELEASE_URL, installedVersionCode, etag)

    internal suspend fun check(url: String, installedVersionCode: Long, etag: String): Result =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .apply {
                    if (etag.isNotBlank()) header("If-None-Match", etag)
                }
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    when (response.code) {
                        HTTP_NOT_MODIFIED -> Result.NotModified
                        HTTP_OK -> {
                            val newEtag = response.header("ETag") ?: ""
                            val release = SelfUpdateRelease.parse(response.body.string())
                                ?: return@use Result.Error.InvalidResponse
                            // Without its APK asset a release cannot be installed: treat it as
                            // not an update instead of offering a broken download.
                            if (release.apkAsset != null &&
                                release.isNewerThan(installedVersionCode)
                            ) {
                                Result.UpdateAvailable(release, newEtag)
                            } else {
                                Result.UpToDate(newEtag)
                            }
                        }

                        else -> Result.Error.Http(response.code)
                    }
                }
            } catch (e: SocketTimeoutException) {
                Result.Error.Timeout
            } catch (e: IOException) {
                Result.Error.NoConnection
            }
        }

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/PicciHud/openstore/releases/latest"
        private const val HTTP_OK = 200
        private const val HTTP_NOT_MODIFIED = 304
    }
}
