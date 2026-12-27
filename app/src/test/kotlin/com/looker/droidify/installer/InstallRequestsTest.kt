package com.looker.droidify.installer

import com.looker.droidify.data.model.PackageName
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.installer.model.InstallItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallRequestsTest {
    private val requests = InstallRequests()
    private val session = InstallerType.SESSION
    private fun item() = InstallItem(PackageName("example.a"), "release.apk")

    @Test
    fun `the notification selects one original request in the same process`() {
        val original = item()
        val token = requests.publish(original, session)
        assertNull(requests.resolve("example.b", token))
        assertNull(requests.resolve("example.a", "invalid"))
        assertNull(InstallRequests().resolve("example.a", token))
        assertSame(original, requests.resolve("example.a", token))
        assertFalse(requests.isCurrent(item()))
        assertTrue(requests.isCurrent(original))
        assertFalse(requests.claim(item(), session))
        assertTrue(requests.claim(original, session))
        assertFalse(requests.isCurrent(original))
        assertFalse(requests.claim(original, session))
        assertNull(requests.resolve("example.a", token))
    }

    @Test
    fun `a repeat download invalidates the previous grant even for the same file`() {
        val first = item()
        val token = requests.publish(first, session)
        val second = item()
        requests.publish(second, session)
        assertNull(requests.resolve("example.a", token))
        assertFalse(requests.claim(first, session))
        assertFalse(requests.claim(second, InstallerType.ROOT))
        assertFalse(requests.claim(second, InstallerType.SHIZUKU))
        requests.forget("example.a")
        assertFalse(requests.claim(second, session))
    }
}
