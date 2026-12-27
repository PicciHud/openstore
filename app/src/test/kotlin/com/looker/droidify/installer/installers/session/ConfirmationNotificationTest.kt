package com.looker.droidify.installer.installers.session

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.MainActivity
import com.looker.droidify.utility.common.getInstallPackageName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ConfirmationNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val confirmations = InstallConfirmations()

    private fun prompt(id: Int) = Intent("test.CONFIRM").setPackage("test.installer")
        .putExtra(PackageInstaller.EXTRA_SESSION_ID, id)

    private fun notification(id: Int, packageName: String): Notification {
        val request = requireNotNull(confirmations.register(id, packageName, prompt(id)))
        return confirmationNotification(context, request, "Example")
    }

    private fun details(notification: Notification): Intent {
        val intents = shadowOf(requireNotNull(notification.contentIntent)).savedIntents
        return intents.single()
    }

    @Test
    fun `taps in reverse order resolve only the matching prompt and allow another tap`() {
        val first = notification(11, "example.a")
        val second = notification(22, "example.b")
        assertNotEquals(first.contentIntent, second.contentIntent)
        assertTargets(second, "example.b", 22)
        assertTargets(first, "example.a", 11)
        assertTargets(second, "example.b", 22)
    }

    @Test
    fun `a different package or session and a missing token cannot select a prompt`() {
        val intent = details(notification(11, "example.a"))
        notification(22, "example.b")
        assertNull(confirmations.resolve(Intent(intent).setData("package:example.b".toUri())))
        assertNull(confirmations.resolve(Intent(intent).putExtra(PackageInstaller.EXTRA_SESSION_ID, 22)))
        assertNull(confirmations.resolve(Intent(intent).apply { removeExtra(InstallConfirmations.EXTRA_TOKEN) }))
        assertNull(confirmations.register(22, "example.b", prompt(11)))
    }

    @Test
    fun `a finished session cannot reopen and leaves other prompts available`() {
        val first = details(notification(11, "example.a"))
        val second = notification(22, "example.b")
        val request = requireNotNull(confirmations.resolve(first))
        confirmations.finish(11)
        assertFalse(confirmations.isPending(request))
        assertNull(confirmations.resolve(first))
        assertTargets(second, "example.b", 22)
    }

    private fun assertTargets(notification: Notification, packageName: String, id: Int) {
        assertEquals(0, notification.flags and Notification.FLAG_AUTO_CANCEL)
        val details = details(notification)
        assertEquals(MainActivity::class.java.name, details.component?.className)
        assertEquals(MainActivity.ACTION_INSTALL_DETAILS, details.action)
        assertEquals(packageName, details.getInstallPackageName)
        assertEquals(0, details.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val request = requireNotNull(confirmations.resolve(details))
        assertSame(request, confirmations.resolve(details))
        assertEquals(packageName, request.packageName)
        assertEquals("test.CONFIRM", request.prompt.action)
        assertEquals(id, request.prompt.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1))
    }
}
