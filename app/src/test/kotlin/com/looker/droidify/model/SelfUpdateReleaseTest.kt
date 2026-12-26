package com.looker.droidify.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelfUpdateReleaseTest {

    private val validJson = """
        {
          "tag_name": "v0.7.8-openstore.32",
          "name": "OpenStore 0.7.8 openstore.32",
          "body": "## Changes since v0.7.8-openstore.31\n\nSome notes.",
          "published_at": "2026-12-23T16:20:19Z",
          "draft": false,
          "prerelease": false,
          "assets": [
            {
              "name": "OpenStore-0.7.8-openstore.32.apk",
              "browser_download_url": "https://github.com/PicciHud/openstore/releases/download/v0.7.8-openstore.32/OpenStore-0.7.8-openstore.32.apk",
              "size": 5994396,
              "digest": "sha256:abc123def456"
            },
            {
              "name": "source.zip",
              "browser_download_url": "https://example.com/source.zip",
              "size": 100
            }
          ],
          "unknown_field": "ignored"
        }
    """.trimIndent()

    @Test
    fun `parses a valid API response`() {
        val release = SelfUpdateRelease.parse(validJson)
        assertEquals("v0.7.8-openstore.32", release?.tagName)
        assertEquals("OpenStore 0.7.8 openstore.32", release?.name)
        assertEquals("2026-12-23T16:20:19Z", release?.publishedAt)
        assertEquals(2, release?.assets?.size)
    }

    @Test
    fun `parse returns null on invalid JSON`() {
        assertNull(SelfUpdateRelease.parse("not json"))
        assertNull(SelfUpdateRelease.parse("""{"tag_name": 42}"""))
        assertNull(SelfUpdateRelease.parse(""))
    }

    @Test
    fun `build number and version code come from the tag`() {
        val release = SelfUpdateRelease.parse(validJson)!!
        assertEquals(32, release.buildNumber)
        assertEquals(1_000_032L, release.versionCode)
    }

    @Test
    fun `non matching tags have no build number`() {
        assertNull(releaseWithTag("v0.7.8").buildNumber)
        assertNull(releaseWithTag("v0.7.8-openstore.x").buildNumber)
        assertNull(releaseWithTag("random-tag").buildNumber)
        assertNull(releaseWithTag("v0.7.8-openstore.32-extra").buildNumber)
    }

    @Test
    fun `apk asset is the one named after the version`() {
        val release = SelfUpdateRelease.parse(validJson)!!
        assertEquals("OpenStore-0.7.8-openstore.32.apk", release.apkAsset?.name)
        assertEquals(
            "https://github.com/PicciHud/openstore/releases/download/v0.7.8-openstore.32/OpenStore-0.7.8-openstore.32.apk",
            release.apkAsset?.downloadUrl,
        )
        assertEquals(5994396L, release.apkAsset?.size)
    }

    @Test
    fun `apk asset is null when the release carries no APK`() {
        val release = releaseWithTag("v0.7.8-openstore.32")
        assertNull(release.apkAsset)
    }

    @Test
    fun `apk sha256 comes from the digest`() {
        val release = SelfUpdateRelease.parse(validJson)!!
        assertEquals("abc123def456", release.apkSha256)
        assertNull(releaseWithTag("v0.7.8-openstore.32").apkSha256)
    }

    @Test
    fun `the apk asset is rejected unless its download URL is a trusted GitHub https URL`() {
        fun releaseWithUrl(url: String) = SelfUpdateRelease(
            tagName = "v0.7.8-openstore.32",
            assets = listOf(
                SelfUpdateRelease.Asset(
                    name = "OpenStore-0.7.8-openstore.32.apk",
                    downloadUrl = url,
                    digest = "sha256:abc123",
                ),
            ),
        )
        assertTrue(releaseWithUrl("https://objects.githubusercontent.com/openstore/app.apk").apkAsset != null)
        assertNull(releaseWithUrl("http://github.com/openstore/app.apk").apkAsset) // plain HTTP
        assertNull(releaseWithUrl("https://evil.example.com/app.apk").apkAsset) // wrong host
        assertNull(releaseWithUrl("not a url").apkAsset)
    }

    @Test
    fun `a digest with a different algorithm prefix is ignored`() {
        val release = SelfUpdateRelease(
            tagName = "v0.7.8-openstore.32",
            assets = listOf(
                SelfUpdateRelease.Asset(
                    name = "OpenStore-0.7.8-openstore.32.apk",
                    downloadUrl = "https://objects.githubusercontent.com/openstore/app.apk",
                    digest = "md5:abc123def456",
                ),
            ),
        )
        assertNull(release.apkSha256)
    }

    @Test
    fun `is newer than compares version codes`() {
        val release = SelfUpdateRelease.parse(validJson)!!
        assertTrue(release.isNewerThan(1_000_031L))
        assertFalse(release.isNewerThan(1_000_032L))
        assertFalse(release.isNewerThan(1_000_033L))
    }

    @Test
    fun `a release with a non matching tag is never newer`() {
        assertFalse(releaseWithTag("v0.7.8").isNewerThan(0L))
    }

    private fun releaseWithTag(tag: String): SelfUpdateRelease =
        SelfUpdateRelease(tagName = tag)
}
