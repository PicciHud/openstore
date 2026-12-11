package com.looker.droidify.utility.common

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Characterization tests: they record how deep links are parsed today. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class DeeplinksTest {

    private fun typeOf(uri: String?): DeeplinkType? =
        Intent(Intent.ACTION_VIEW).apply { data = uri?.let(Uri::parse) }.deeplinkType()

    private fun appDetail(uri: String): DeeplinkType.AppDetail {
        val type = typeOf(uri)
        assertTrue("$uri -> $type", type is DeeplinkType.AppDetail)
        return type as DeeplinkType.AppDetail
    }

    @Test
    fun `no data is not a deep link`() {
        assertNull(typeOf(null))
    }

    @Test
    fun `package scheme opens app details`() {
        val type = appDetail("package:com.example.app")
        assertEquals("com.example.app", type.packageName)
        assertNull(type.repoAddress)
    }

    @Test
    fun `market details opens app details`() {
        assertEquals("com.example.app", appDetail("market://details?id=com.example.app").packageName)
    }

    @Test
    fun `market search opens search`() {
        val type = typeOf("market://search?q=maps")
        assertTrue(type is DeeplinkType.AppSearch)
        assertEquals("maps", (type as DeeplinkType.AppSearch).query)
    }

    @Test
    fun `fdroidrepos becomes an https repository address`() {
        val type = typeOf("fdroidrepos://example.org/fdroid/repo?fingerprint=ABCD")
        assertTrue(type is DeeplinkType.AddRepository)
        assertEquals(
            "https://example.org/fdroid/repo?fingerprint=ABCD",
            (type as DeeplinkType.AddRepository).address,
        )
    }

    @Test
    fun `fdroidrepo also becomes https`() {
        val type = typeOf("fdroidrepo://example.org/repo") as DeeplinkType.AddRepository
        assertEquals("https://example.org/repo", type.address)
    }

    @Test
    fun `f-droid package page opens app details`() {
        assertEquals(
            "com.example.app",
            appDetail("https://f-droid.org/packages/com.example.app/").packageName,
        )
    }

    @Test
    fun `share url keeps the repository address`() {
        val type = appDetail(shareUrl("com.example.app", "https://example.org/repo"))
        assertEquals("com.example.app", type.packageName)
        assertEquals("https://example.org/repo", type.repoAddress)
    }

    @Test
    fun `unknown https host is ignored`() {
        assertNull(typeOf("https://example.com/packages/com.example.app"))
    }

    @Test
    fun `unknown scheme is ignored`() {
        assertNull(typeOf("ftp://f-droid.org/packages/com.example.app"))
    }

    // R-21: today an invalid link throws to the caller instead of being ignored.
    @Test
    fun `market details without id throws`() {
        assertThrows(InvalidDeeplink::class.java) { typeOf("market://details") }
    }

    @Test
    fun `unknown path on the share host throws`() {
        assertThrows(InvalidDeeplink::class.java) { typeOf("https://droidify.app/other/") }
    }
}
