package com.looker.droidify.di

import com.looker.droidify.datastore.model.ProxyPreference
import com.looker.droidify.datastore.model.ProxyType
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.net.Proxy
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProxyPreferenceTest {

    @Test
    fun `direct preference uses no proxy`() {
        val proxy = ProxyPreference(type = ProxyType.DIRECT, host = "", port = 0).toProxy()
        assertEquals(Proxy.NO_PROXY, proxy)
    }

    @Test
    fun `valid socks preference builds a socks proxy`() {
        val proxy = ProxyPreference(type = ProxyType.SOCKS, host = "localhost", port = 9050).toProxy()
        assertEquals(Proxy.Type.SOCKS, proxy?.type())
        val address = proxy?.address() as InetSocketAddress
        assertEquals("localhost", address.hostString)
        assertEquals(9050, address.port)
    }

    @Test
    fun `valid http preference builds an http proxy`() {
        val proxy = ProxyPreference(type = ProxyType.HTTP, host = "10.0.0.1", port = 8080).toProxy()
        assertEquals(Proxy.Type.HTTP, proxy?.type())
    }

    @Test
    fun `out of range port fails closed`() {
        assertNull(ProxyPreference(type = ProxyType.SOCKS, host = "localhost", port = 70000).toProxy())
        assertNull(ProxyPreference(type = ProxyType.HTTP, host = "localhost", port = 0).toProxy())
        assertNull(ProxyPreference(type = ProxyType.HTTP, host = "localhost", port = -1).toProxy())
    }

    @Test
    fun `blank host fails closed`() {
        assertNull(ProxyPreference(type = ProxyType.SOCKS, host = "  ", port = 9050).toProxy())
    }

    @Test
    fun `port range bounds`() {
        assertTrue(isValidProxyPort(1))
        assertTrue(isValidProxyPort(65535))
        assertFalse(isValidProxyPort(0))
        assertFalse(isValidProxyPort(65536))
    }
}
