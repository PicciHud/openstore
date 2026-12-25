package com.looker.droidify.datastore

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.looker.droidify.datastore.model.AutoSync
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.di.DatastoreModule
import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings files from older versions still read when they hold removed settings. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemovedSettingsImportTest {

    private val oldFile =
        """{"sortOrder":"ADDED","autoSync":"NEVER","homeScreenSwiping":false,"ignoreSignature":true,"autoUpdate":true}"""

    private val legacyInstallerFile =
        """{"installerType":"LEGACY","autoSync":"NEVER","autoUpdate":true}"""

    @Test
    fun `a backup with a removed setting imports the other settings`() = runTest {
        val resolver = mockk<ContentResolver> {
            every { openInputStream(any()) } answers { oldFile.byteInputStream() }
        }
        val context = mockk<Context> { every { contentResolver } returns resolver }
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val exporter = DatastoreModule.provideSettingsExporter(context, TestScope(dispatcher), dispatcher)

        val settings = exporter.import(mockk<Uri>())

        assertEquals(AutoSync.NEVER, settings.autoSync)
        assertEquals(true, settings.autoUpdate)
    }

    @Test
    fun `the old settings file with a removed setting migrates the other settings`() = runTest {
        val settings = SettingsSerializer.readFrom(oldFile.byteInputStream())

        assertEquals(AutoSync.NEVER, settings.autoSync)
        assertEquals(true, settings.autoUpdate)
    }

    @Test
    fun `removed settings are not written again`() = runTest {
        val settings = SettingsSerializer.readFrom(oldFile.byteInputStream())
        val output = ByteArrayOutputStream()

        SettingsSerializer.writeTo(settings, output)

        val written = output.toString()
        assertTrue("autoSync" in written)
        assertFalse("sortOrder" in written)
        assertFalse("homeScreenSwiping" in written)
        assertFalse("ignoreSignature" in written)
    }

    @Test
    fun `a backup with legacy installer migrates to session and preserves other settings`() = runTest {
        val resolver = mockk<ContentResolver> {
            every { openInputStream(any()) } answers { legacyInstallerFile.byteInputStream() }
        }
        val context = mockk<Context> { every { contentResolver } returns resolver }
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val exporter = DatastoreModule.provideSettingsExporter(context, TestScope(dispatcher), dispatcher)

        val settings = exporter.import(mockk<Uri>())

        assertEquals(InstallerType.SESSION, settings.installerType)
        assertEquals(AutoSync.NEVER, settings.autoSync)
        assertTrue(settings.autoUpdate)

        val output = ByteArrayOutputStream()
        SettingsSerializer.writeTo(settings, output)
        val written = output.toString()
        assertTrue("\"installerType\":\"SESSION\"" in written)
        assertFalse("\"installerType\":\"LEGACY\"" in written)
    }
}
