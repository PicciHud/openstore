package com.looker.droidify.datastore

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomButtonsCleanupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `deletes the custom buttons file only`() = runTest {
        val buttons = File(context.filesDir, CUSTOM_BUTTONS_FILE).apply { writeText("[]") }
        val other = File(context.filesDir, "other.json").apply { writeText("{}") }

        deleteCustomButtonsFile(context)

        assertFalse(buttons.exists())
        assertTrue(other.exists())
    }

    @Test
    fun `does nothing when the file is not there`() = runTest {
        deleteCustomButtonsFile(context)

        assertFalse(File(context.filesDir, CUSTOM_BUTTONS_FILE).exists())
    }
}
