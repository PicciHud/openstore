package com.looker.droidify.ui.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class RepositoryAddressTest {

    @Test
    fun `the address is shown without scheme and trailing slash`() {
        val cases = mapOf(
            "https://f-droid.org/repo" to "f-droid.org/repo",
            "http://example.org/fdroid/repo/" to "example.org/fdroid/repo",
            "onion.example/repo" to "onion.example/repo",
        )
        for ((address, shown) in cases) {
            assertEquals(shown, RepositoriesAdapter.displayAddress(address))
        }
    }
}
