package com.looker.droidify.service

import com.looker.droidify.service.SelfUpdateChecker.Result
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SelfUpdateCheckerTest {

    private val server = MockWebServer()

    private val client = OkHttpClient.Builder()
        .connectTimeout(500, TimeUnit.MILLISECONDS)
        .readTimeout(500, TimeUnit.MILLISECONDS)
        .build()

    private val checker = SelfUpdateChecker(client)

    @BeforeEach
    fun setup() {
        server.start()
    }

    @AfterEach
    fun teardown() {
        server.close()
    }

    private fun url(): String = server.url("/latest").toString()

    private fun releaseBody(tag: String, withApk: Boolean): String {
        val assets = if (withApk) {
            """[{"name": "OpenStore-${tag.removePrefix("v")}.apk",
                "browser_download_url": "https://objects.githubusercontent.com/openstore/app.apk",
                "size": 1000, "digest": "sha256:abc123"}]"""
        } else {
            "[]"
        }
        return """{"tag_name": "$tag", "body": "notes", "assets": $assets}"""
    }

    private fun enqueueRelease(tag: String, etag: String = "etag-1", withApk: Boolean = true) {
        server.enqueue(
            MockResponse(
                code = 200,
                headers = Headers.Builder().add("ETag", etag).build(),
                body = releaseBody(tag, withApk),
            ),
        )
    }

    @Test
    fun `oversized response ETags are discarded before either success result is stored`() = runTest {
        val oversized = "a".repeat(1025)
        enqueueRelease("v0.7.8-openstore.33", oversized)
        enqueueRelease("v0.7.8-openstore.33", oversized)
        assertEquals("", assertIs<Result.UpdateAvailable>(checker.check(url(), 1_000_032L, "")).etag)
        assertEquals("", assertIs<Result.UpToDate>(checker.check(url(), 1_000_033L, "")).etag)
    }

    @Test
    fun `newer release with APK is an update`() = runTest {
        enqueueRelease("v0.7.8-openstore.33")
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        val update = assertIs<Result.UpdateAvailable>(result)
        assertEquals("v0.7.8-openstore.33", update.release.tagName)
        assertEquals(1_000_033L, update.release.versionCode)
        assertEquals("etag-1", update.etag)
        assertEquals("abc123", update.release.apkSha256)
    }

    @Test
    fun `chunked release preserves long UTF-8 notes and the following APK asset`() = runTest {
        val notes = "Release notes 🚀 ".repeat(4096)
        val body = releaseBody("v0.7.8-openstore.33", withApk = true).replace("notes", notes)
        server.enqueue(MockResponse.Builder().chunkedBody(body, 257).build())

        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        val update = assertIs<Result.UpdateAvailable>(result)
        assertEquals(notes, update.release.body)
        assertEquals(1_000_033L, update.release.versionCode)
    }

    @Test
    fun `release at the byte limit is accepted`() = runTest {
        val body = releaseBody("v0.7.8-openstore.33", withApk = true).padEnd(1024 * 1024)
        server.enqueue(MockResponse(code = 200, body = body))

        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.UpdateAvailable>(result)
    }

    @Test
    fun `one extra byte rejects even a valid JSON prefix without Content-Length`() = runTest {
        val body = releaseBody("v0.7.8-openstore.33", withApk = true).padEnd(1024 * 1024 + 1)
        server.enqueue(MockResponse.Builder().chunkedBody(body, 8192).build())

        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.Error.InvalidResponse>(result)
    }

    @Test
    fun `same release is up to date`() = runTest {
        enqueueRelease("v0.7.8-openstore.32")
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.UpToDate>(result)
    }

    @Test
    fun `older release is up to date`() = runTest {
        enqueueRelease("v0.7.8-openstore.31")
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.UpToDate>(result)
    }

    @Test
    fun `release without APK asset is not offered`() = runTest {
        enqueueRelease("v0.7.8-openstore.33", withApk = false)
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.UpToDate>(result)
    }

    @Test
    fun `release with non matching tag is not offered`() = runTest {
        enqueueRelease("v9.9.9")
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.UpToDate>(result)
    }

    @Test
    fun `304 answers not modified`() = runTest {
        server.enqueue(MockResponse(code = 304))
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "etag-1")
        assertIs<Result.NotModified>(result)
    }

    @Test
    fun `stored etag is sent as If-None-Match`() = runTest {
        enqueueRelease("v0.7.8-openstore.33")
        checker.check(url(), installedVersionCode = 1_000_032L, etag = "etag-1")
        val request: RecordedRequest = server.takeRequest()
        assertEquals("etag-1", request.headers["If-None-Match"])
    }

    @Test
    fun `malformed etag is ignored`() = runTest {
        server.enqueue(MockResponse(code = 304))

        val result = checker.check(
            url(),
            installedVersionCode = 1_000_032L,
            etag = "bad\netag",
        )

        assertIs<Result.NotModified>(result)
        val request = server.takeRequest()
        assertNull(request.headers["If-None-Match"])
    }

    @Test
    fun `etag sanitizer validates length and header content`() {
        val valid = "\"abc123\""
        assertEquals(valid, SelfUpdateChecker.sanitizeEtag(valid))
        assertEquals("", SelfUpdateChecker.sanitizeEtag("bad\netag"))
        assertEquals("", SelfUpdateChecker.sanitizeEtag("a".repeat(1025)))
    }

    @Test
    fun `no If-None-Match header without a stored etag`() = runTest {
        enqueueRelease("v0.7.8-openstore.33")
        checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        val request: RecordedRequest = server.takeRequest()
        assertNull(request.headers["If-None-Match"])
    }

    @Test
    fun `http error is reported with its code`() = runTest {
        server.enqueue(MockResponse(code = 403))
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        val error = assertIs<Result.Error.Http>(result)
        assertEquals(403, error.code)
        assertNull(error.rateLimitReset)
    }

    @Test
    fun `the latest rate limit reset wins`() = runTest {
        server.enqueue(
            MockResponse(
                code = 403,
                headers = Headers.Builder()
                    .add("X-RateLimit-Reset", "2000")
                    .add("Retry-After", "30")
                    .build(),
            ),
        )

        val result = checker.check(
            url(),
            installedVersionCode = 1_000_032L,
            etag = "",
            nowMillis = { 1_000_000L },
        )

        val error = assertIs<Result.Error.Http>(result)
        assertEquals(2_000_000L, error.rateLimitReset)
    }

    @Test
    fun `retry after seconds start when the response arrives`() = runTest {
        var time = 1_000_000L
        val delayed = SelfUpdateChecker(client.newBuilder().addInterceptor { chain ->
            chain.proceed(chain.request()).also { time += 3_000L }
        }.build())
        server.enqueue(
            MockResponse(
                code = 429,
                headers = Headers.Builder().add("Retry-After", "120").build(),
            ),
        )

        val result = delayed.check(
            url(),
            installedVersionCode = 1_000_032L,
            etag = "",
            nowMillis = { time },
        )

        val error = assertIs<Result.Error.Http>(result)
        assertEquals(1_123_000L, error.rateLimitReset)
    }

    @Test
    fun `retry after HTTP date is parsed`() = runTest {
        server.enqueue(
            MockResponse(
                code = 503,
                headers = Headers.Builder()
                    .add("Retry-After", "Sun, 06 Nov 1994 08:49:37 GMT")
                    .build(),
            ),
        )

        val result = checker.check(
            url(),
            installedVersionCode = 1_000_032L,
            etag = "",
            nowMillis = { 1_000_000L },
        )

        val error = assertIs<Result.Error.Http>(result)
        assertEquals(784_111_777_000L, error.rateLimitReset)
    }

    @Test
    fun `invalid rate limit headers are ignored`() = runTest {
        server.enqueue(
            MockResponse(
                code = 403,
                headers = Headers.Builder()
                    .add("X-RateLimit-Reset", "not-a-number")
                    .add("Retry-After", "not-a-date")
                    .build(),
            ),
        )

        val result = checker.check(
            url(),
            installedVersionCode = 1_000_032L,
            etag = "",
            nowMillis = { 1_000_000L },
        )

        val error = assertIs<Result.Error.Http>(result)
        assertNull(error.rateLimitReset)
    }

    @Test
    fun `invalid JSON is an invalid response`() = runTest {
        server.enqueue(MockResponse(code = 200, body = "<html>not json</html>"))
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.Error.InvalidResponse>(result)
    }

    @Test
    fun `unreachable server is a connection error`() = runTest {
        val testUrl = url()
        server.close()
        val result = checker.check(testUrl, installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.Error.NoConnection>(result)
    }

    @Test
    fun `slow server is a timeout`() = runTest {
        server.enqueue(
            MockResponse(code = 200, body = "{}")
                .newBuilder()
                .headersDelay(2, TimeUnit.SECONDS)
                .build(),
        )
        val result = checker.check(url(), installedVersionCode = 1_000_032L, etag = "")
        assertIs<Result.Error.Timeout>(result)
    }
}
