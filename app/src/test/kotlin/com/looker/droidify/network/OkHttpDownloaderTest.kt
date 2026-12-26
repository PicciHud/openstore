package com.looker.droidify.network

import com.looker.droidify.network.header.authentication
import com.looker.droidify.network.header.ifModifiedSince
import com.looker.droidify.network.header.ifNoneMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OkHttpDownloaderTest {

    private val server = MockWebServer()

    private val client = OkHttpClient.Builder()
        .connectTimeout(500, TimeUnit.MILLISECONDS)
        .readTimeout(500, TimeUnit.MILLISECONDS)
        .build()

    private val downloader = OkHttpDownloader(client, Dispatchers.IO)

    @BeforeEach
    fun setup() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                when (request.url.encodedPath) {
                    "/success" -> MockResponse(code = 200, body = "success")
                    "/notfound" -> MockResponse(code = 404)
                    "/notmodified" -> MockResponse(code = 304)
                    "/large" -> MockResponse(code = 200, body = "x".repeat(LARGE_BODY_SIZE))
                    "/authenticate" -> MockResponse(code = 401)
                    "/etag" -> if (request.headers["If-None-Match"] == CURRENT_ETAG) {
                        MockResponse(code = 304)
                    } else {
                        MockResponse(code = 200, body = "fresh")
                    }
                    else -> TODO("Not implemented for: ${request.url.encodedPath}")
                }
        }
        server.start()
    }

    @AfterEach
    fun teardown() {
        server.close()
    }

    private fun url(path: String): String = server.url(path).toString()

    @Test
    fun `head call success`() = runTest {
        val response = downloader.headCall(url("/success"))
        assertIs<NetworkResponse.Success>(response)
    }

    @Test
    fun `head call if path not found`() = runTest {
        val response = downloader.headCall(url("/notfound"))
        assertIs<NetworkResponse.Error.Http>(response)
    }

    @Test
    fun `save text to file success`() = runTest {
        val file = File.createTempFile("test", "success")
        val response = downloader.downloadToFile(
            url("/success"),
            target = file,
        )
        assertIs<NetworkResponse.Success>(response)
        assertEquals("success", file.readText())
    }

    @Test
    fun `save text to read-only file`() = runTest {
        val file = File.createTempFile("test", "success")
        file.setReadOnly()
        val response = downloader.downloadToFile(
            url("/success"),
            target = file,
        )
        assertIs<NetworkResponse.Error.IO>(response)
    }

    @Test
    fun `save text to file with refused connection`() = runTest {
        val port = server.port
        server.close()
        val file = File.createTempFile("test", "success")
        val response = downloader.downloadToFile(
            "http://localhost:$port/success",
            target = file,
        )
        assertIs<NetworkResponse.Error.ConnectionTimeout>(response)
    }

    @Test
    fun `save text to file if not modified`() = runTest {
        val file = File.createTempFile("test", "success")
        val response = downloader.downloadToFile(
            url("/notmodified"),
            target = file,
            headers = {
                ifModifiedSince("")
            },
        )
        assertIs<NetworkResponse.Success>(response)
        assertEquals("", file.readText())
    }

    @Test
    fun `unchanged etag is not downloaded again`() = runTest {
        val file = File.createTempFile("test", "etag")
        val response = downloader.downloadToFile(
            url("/etag"),
            target = file,
            headers = { ifNoneMatch(CURRENT_ETAG) },
        )
        assertIs<NetworkResponse.Success>(response)
        assertEquals("", file.readText())
    }

    @Test
    fun `changed etag is downloaded`() = runTest {
        val file = File.createTempFile("test", "etag")
        val response = downloader.downloadToFile(
            url("/etag"),
            target = file,
            headers = { ifNoneMatch("\"old\"") },
        )
        assertIs<NetworkResponse.Success>(response)
        assertEquals("fresh", file.readText())
    }

    @Test
    fun `save text to file with wrong authentication`() = runTest {
        val file = File.createTempFile("test", "success")
        val response = downloader.downloadToFile(
            url("/authenticate"),
            target = file,
            headers = {
                authentication(
                    "iamlooker",
                    "sneakypeaky",
                )
            },
        )
        assertIs<NetworkResponse.Error.Http>(response)
    }

    @Test
    fun `cancelling stops the download at the next chunk`() = runTest {
        val file = File.createTempFile("test", "cancel")
        val progressCalls = AtomicInteger()
        val job = launch(Dispatchers.IO) {
            val self = coroutineContext.job
            downloader.downloadToFile(url("/large"), target = file) { _, _ ->
                progressCalls.incrementAndGet()
                self.cancel()
            }
        }
        job.join()
        assertTrue(job.isCancelled)
        assertEquals(1, progressCalls.get())
        assertTrue(file.length() < LARGE_BODY_SIZE)
    }

    @Test
    fun `cancelling interrupts a blocked call`() = runTest {
        val requestStarted = CountDownLatch(1)
        val releaseResponse = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestStarted.countDown()
                releaseResponse.await(5, TimeUnit.SECONDS)
                return MockResponse(code = 200, body = "late")
            }
        }
        val slowClient = client.newBuilder()
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
        val slowDownloader = OkHttpDownloader(slowClient, Dispatchers.IO)
        val file = File.createTempFile("test", "blocked")
        val finished = CountDownLatch(1)
        val job = launch(Dispatchers.IO) {
            slowDownloader.downloadToFile(url("/blocked"), target = file)
        }
        job.invokeOnCompletion { finished.countDown() }

        try {
            assertTrue(requestStarted.await(2, TimeUnit.SECONDS))
            job.cancel()
            assertTrue(finished.await(2, TimeUnit.SECONDS))
            assertTrue(job.isCancelled)
        } finally {
            releaseResponse.countDown()
            job.cancel()
        }
    }

    @Test
    fun `cancelling interrupts a blocked head call`() = runTest {
        val requestStarted = CountDownLatch(1)
        val releaseResponse = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestStarted.countDown()
                releaseResponse.await(5, TimeUnit.SECONDS)
                return MockResponse(code = 200)
            }
        }
        val slowClient = client.newBuilder()
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
        val slowDownloader = OkHttpDownloader(slowClient, Dispatchers.IO)
        val finished = CountDownLatch(1)
        val job = launch(Dispatchers.IO) {
            slowDownloader.headCall(url("/blocked-head"))
        }
        job.invokeOnCompletion { finished.countDown() }

        try {
            assertTrue(requestStarted.await(2, TimeUnit.SECONDS))
            job.cancel()
            // The call is cancelled at once, not after the 10 s read timeout.
            assertTrue(finished.await(2, TimeUnit.SECONDS))
            assertTrue(job.isCancelled)
        } finally {
            releaseResponse.countDown()
            job.cancel()
        }
    }

    private companion object {
        const val CURRENT_ETAG = "\"73ff6c74615547729ecedd240ad9f01d\""
        const val LARGE_BODY_SIZE = 1024 * 1024
    }
}
