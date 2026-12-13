package com.looker.droidify.ui.appList

import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

/** App names in the notice of updates hidden by a signer change. */
class SignerNamesTest {

    @Test
    fun `up to three names are listed`() {
        assertEquals("A", signerNames(listOf("A")))
        assertEquals("A, B, C", signerNames(listOf("A", "B", "C")))
    }

    @Test
    fun `more than three names end with an ellipsis`() {
        assertEquals("A, B, C, …", signerNames(listOf("A", "B", "C", "D")))
    }
}
