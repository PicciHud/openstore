package com.looker.droidify.utility.notifications

import android.app.Notification
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.R
import com.looker.droidify.installer.model.InstallState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class InstallNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun launcher(pkg: String) = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setClassName(pkg, "$pkg.MainActivity")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @Test
    fun `two completed installs open their own apps even in reverse order`() {
        val first = context.completedInstallNotification("example.one", "One", launcher("example.one"))
        val second = context.completedInstallNotification("example.two", "Two", launcher("example.two"))
        assertNotEquals(first.contentIntent, second.contentIntent)
        for ((notice, name) in listOf(second to "Two", first to "One")) {
            assertEquals(name, notice.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(context.getString(R.string.installed_tap_to_open), notice.extras.getCharSequence(Notification.EXTRA_TEXT))
            assertEquals(0L, notice.timeoutAfter)
            assertTrue(notice.flags and Notification.FLAG_AUTO_CANCEL != 0)
            val action = requireNotNull(notice.contentIntent)
            assertTrue(action.isImmutable)
            val intent = shadowOf(action).savedIntents.single()
            assertEquals(launcher("example.${name.lowercase()}").component, intent.component)
        }
    }

    @Test
    fun `missing or unrelated launch targets keep the informational notice`() {
        for (intent in listOf(null, Intent(Intent.ACTION_MAIN), launcher("example.other"))) {
            val notice = context.completedInstallNotification("example.plugin", "Plugin", intent)
            assertNull(notice.contentIntent)
            assertEquals("Plugin", notice.extras.getCharSequence(Notification.EXTRA_TEXT))
            assertEquals(SUCCESS_TIMEOUT, notice.timeoutAfter)
        }
    }

    @Test
    fun `uninstallation never offers to open the removed app`() {
        val notice = context.createInstallNotification("One", InstallState.Installed, isUninstall = true)
        assertNull(notice.contentIntent)
        assertEquals(SUCCESS_TIMEOUT, notice.timeoutAfter)
    }
}
