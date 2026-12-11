package com.looker.droidify.utility.common.cache

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReleaseFileNameTest {

    @Test
    fun `names built from release hashes are accepted`() {
        assertTrue(Cache.isReleaseFileName("0f1e2d3c4b5a69788796a5b4c3d2e1f00f1e2d3c4b5a69788796a5b4c3d2e1f0.apk"))
        assertTrue(Cache.isReleaseFileName("ab+cd-ef=.apk"))
    }

    @Test
    fun `paths and other files are rejected`() {
        listOf(
            "../shared_prefs/settings.xml",
            "../../databases/droidify.apk",
            "releases/app.apk",
            "/data/data/com.dado.openstore/files/x.apk",
            "app.apk/..",
            "app.xml",
            ".apk",
            "",
        ).forEach { assertFalse(Cache.isReleaseFileName(it), it) }
    }
}
