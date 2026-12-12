package com.looker.droidify.database

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** Search text is matched literally in LIKE patterns (R-36). */
class EscapeLikeTest {

    @Test
    fun `plain text is unchanged`() {
        assertEquals("signal", escapeLike("signal"))
    }

    @Test
    fun `wildcards and the escape character are escaped`() {
        assertEquals("100\\%", escapeLike("100%"))
        assertEquals("a\\_b", escapeLike("a_b"))
        assertEquals("c:\\\\x", escapeLike("c:\\x"))
    }
}
