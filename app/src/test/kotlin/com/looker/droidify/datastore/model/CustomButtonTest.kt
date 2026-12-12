package com.looker.droidify.datastore.model

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomButtonTest {

    private fun button(template: String) = CustomButton(id = "t", label = "t", urlTemplate = template)

    private fun CustomButton.resolve(packageName: String) =
        resolveUrl(packageName, appName = "My App", authorName = "A B", sourceCode = "https://x/y")

    @Test
    fun `a valid package name is unchanged`() {
        val exodus = CustomButton.TEMPLATES.first { it.id == "exodus" }
        assertEquals(
            "https://reports.exodus-privacy.eu.org/en/reports/org.fdroid.fdroid/latest/",
            exodus.resolve("org.fdroid.fdroid"),
        )
    }

    @Test
    fun `a package name from an index cannot change the URL structure`() {
        val url = button("https://example.org/apps/{{package_name}}/info").resolve("a/../b?x=1#y")
        assertEquals("https://example.org/apps/a%2F..%2Fb%3Fx%3D1%23y/info", url)
    }

    @Test
    fun `the spaced placeholder is encoded too`() {
        val url = button("https://example.org/?id={{ package_name }}&n={{app_name}}").resolve("a&b")
        assertEquals("https://example.org/?id=a%26b&n=My%20App", url)
    }
}
