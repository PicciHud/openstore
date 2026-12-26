package com.looker.droidify.di

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Request
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

/** The HTTP client reads the proxy setting lazily, off the main thread (R-30). */
class HttpClientTest {

    private val server = MockWebServer()

    @BeforeEach
    fun setup() {
        server.start()
    }

    @AfterEach
    fun teardown() {
        server.close()
    }

    private fun get(client: okhttp3.OkHttpClient, url: String): Int =
        client.newCall(Request.Builder().url(url).build()).execute().use { it.code }

    @Test
    fun `building the client does not read the proxy setting`() {
        val reads = AtomicInteger()
        buildHttpClient {
            reads.incrementAndGet()
            Proxy.NO_PROXY
        }
        assertEquals(0, reads.get())
    }

    @Test
    fun `proxy setting is read once`() {
        val reads = AtomicInteger()
        val client = buildHttpClient {
            reads.incrementAndGet()
            Proxy.NO_PROXY
        }
        server.enqueue(MockResponse(code = 200))
        server.enqueue(MockResponse(code = 200))
        assertEquals(200, get(client, server.url("/one").toString()))
        assertEquals(200, get(client, server.url("/two").toString()))
        assertEquals(1, reads.get())
    }

    @Test
    fun `non-HTTPS requests to GitHub hosts are refused`() {
        val client = buildHttpClient { Proxy.NO_PROXY }
        assertThrows<IOException> { get(client, "http://github.com/PicciHud/openstore/releases") }
        assertThrows<IOException> { get(client, "http://objects.githubusercontent.com/x/a.apk") }
        assertThrows<IOException> { get(client, "http://raw.githubusercontent.com/x/a.apk") }
    }

    @Test
    fun `plain HTTP to non-GitHub hosts stays allowed for F-Droid repositories`() {
        val client = buildHttpClient { Proxy.NO_PROXY }
        server.enqueue(MockResponse(code = 200))
        assertEquals(200, get(client, server.url("/repo/index-v1.jar").toString()))
    }

    @Test
    fun `invalid proxy blocks every request`() {
        val client = buildHttpClient { null }
        val error = assertThrows<IOException> { get(client, server.url("/").toString()) }
        assertEquals("Invalid proxy configuration", error.message)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `http proxy is used`() {
        // example.invalid never resolves: the request can only arrive through the proxy.
        val client = buildHttpClient {
            Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved("localhost", server.port))
        }
        server.enqueue(MockResponse(code = 200))
        assertEquals(200, get(client, "http://example.invalid/index"))
        assertEquals(1, server.requestCount)
    }
}
