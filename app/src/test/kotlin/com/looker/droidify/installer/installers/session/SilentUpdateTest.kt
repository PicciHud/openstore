package com.looker.droidify.installer.installers.session

import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

/** Updates that the session installer can apply without asking (setRequireUserAction rules). */
class SilentUpdateTest {

    private val self = "com.dado.openstore"

    @Test
    fun `android 11 and older always ask`() {
        assertFalse(canUpdateWithoutUserAction(30, 36, self, self))
    }

    @Test
    fun `the update must target a recent enough sdk for the android version`() {
        assertTrue(canUpdateWithoutUserAction(31, 29, self, self))
        assertFalse(canUpdateWithoutUserAction(33, 29, self, self))
        assertTrue(canUpdateWithoutUserAction(34, 31, self, self))
        assertFalse(canUpdateWithoutUserAction(35, 32, self, self))
        assertTrue(canUpdateWithoutUserAction(36, 34, self, self))
        assertFalse(canUpdateWithoutUserAction(37, 34, self, self))
    }

    @Test
    fun `apps owned by another installer ask`() {
        assertFalse(canUpdateWithoutUserAction(34, 35, "com.android.vending", self))
        assertFalse(canUpdateWithoutUserAction(34, 35, null, self))
    }

    @Test
    fun `android versions newer than the known rules are reported as asking`() {
        assertFalse(canUpdateWithoutUserAction(38, 40, self, self))
    }
}
