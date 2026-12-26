package com.looker.droidify.network

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GitHubUrlsTest {

    @Test
    fun `https URLs on GitHub hosts are trusted`() {
        assertTrue(isTrustedSelfUpdateUrl("https://api.github.com/repos/PicciHud/openstore/releases/latest"))
        assertTrue(isTrustedSelfUpdateUrl("https://github.com/PicciHud/openstore/releases/download/v1/a.apk"))
        assertTrue(isTrustedSelfUpdateUrl("https://objects.githubusercontent.com/openstore/a.apk"))
        assertTrue(isTrustedSelfUpdateUrl("https://codeload.github.com/PicciHud/openstore/zip/a"))
        assertTrue(isTrustedSelfUpdateUrl("https://raw.githubusercontent.com/PicciHud/openstore/main/a.apk"))
        assertTrue(isTrustedSelfUpdateUrl("https://GITHUB.com/x/a.apk")) // host is case-insensitive
    }

    @Test
    fun `plain http, other hosts and malformed URLs are rejected`() {
        assertFalse(isTrustedSelfUpdateUrl("http://github.com/PicciHud/openstore/a.apk"))
        assertFalse(isTrustedSelfUpdateUrl("http://objects.githubusercontent.com/x/a.apk"))
        assertFalse(isTrustedSelfUpdateUrl("https://evil.example.com/a.apk"))
        assertFalse(isTrustedSelfUpdateUrl("https://github.com.evil.example.com/a.apk"))
        assertFalse(isTrustedSelfUpdateUrl("https://notgithubusercontent.com/a.apk"))
        assertFalse(isTrustedSelfUpdateUrl("ftp://github.com/a.apk"))
        assertFalse(isTrustedSelfUpdateUrl("not a url"))
        assertFalse(isTrustedSelfUpdateUrl(""))
    }
}
