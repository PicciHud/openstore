package com.looker.droidify.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.looker.droidify.datastore.model.AutoSync
import com.looker.droidify.datastore.model.InstallerType
import com.looker.droidify.utility.common.Exporter
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Compatibility checks for installer settings stored by current and older versions. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class InstallerTypeSettingsCompatTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testScope = TestScope(UnconfinedTestDispatcher())

    private lateinit var dataStore: DataStore<Preferences>

    private lateinit var repository: PreferenceSettingsRepository

    @Before
    fun setup() {
        val exporter: Exporter<Settings> = mockk(relaxed = true)
        dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { File(tmpFolder.newFolder(), "test_settings.preferences_pb") },
        )
        repository = PreferenceSettingsRepository(dataStore, exporter)
    }

    @Test
    fun `installer type preference key keeps its name`() {
        assertEquals("key_installer_type", PreferenceSettingsRepository.INSTALLER_TYPE.name)
    }

    @Test
    fun `legacy and unknown stored names read as session`() {
        assertEquals(InstallerType.SESSION, InstallerType.Default)
        assertEquals(InstallerType.SESSION, InstallerType.fromStoredName("LEGACY"))
        assertEquals(InstallerType.SESSION, InstallerType.fromStoredName("UNKNOWN"))
        assertEquals(InstallerType.SESSION, InstallerType.fromStoredName(null))
    }

    @Test
    fun `current installer types keep their stored names`() {
        for (type in listOf(InstallerType.SESSION, InstallerType.SHIZUKU, InstallerType.ROOT)) {
            assertEquals(type, InstallerType.fromStoredName(type.name))
        }
    }

    @Test
    fun `a stored legacy installer preference reads as session`() = runTest {
        dataStore.edit { it[PreferenceSettingsRepository.INSTALLER_TYPE] = "LEGACY" }

        assertEquals(InstallerType.SESSION, repository.getInitial().installerType)
    }

    @Test
    fun `every supported installer type survives a round trip`() = runTest {
        for (type in listOf(InstallerType.SESSION, InstallerType.SHIZUKU, InstallerType.ROOT)) {
            repository.setInstallerType(type)

            assertEquals(type, repository.getInitial().installerType)
        }
    }

    @Test
    fun `export file names the installer field as before`() {
        val json = Json { encodeDefaults = true }
        val text = json.encodeToString(
            Settings.serializer(),
            Settings(installerType = InstallerType.SESSION),
        )

        assertTrue(text, text.contains("\"installerType\":\"SESSION\""))
    }

    @Test
    fun `an export file with a legacy installer imports as session`() {
        val settings = Json.decodeFromString(
            Settings.serializer(),
            """{"installerType":"LEGACY","autoSync":"NEVER","autoUpdate":true}""",
        )

        assertEquals(InstallerType.SESSION, settings.installerType)
        assertEquals(AutoSync.NEVER, settings.autoSync)
        assertTrue(settings.autoUpdate)
    }

    @Test
    fun `legacy installer fields are not written again after migration`() {
        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }
        val settings = json.decodeFromString(
            Settings.serializer(),
            """{"installerType":"LEGACY","legacyInstallerComponent":{"type":"old"}}""",
        )
        val text = json.encodeToString(Settings.serializer(), settings)

        assertTrue(text, text.contains("\"installerType\":\"SESSION\""))
        assertFalse(text, text.contains("\"installerType\":\"LEGACY\""))
        assertFalse(text, text.contains("legacyInstallerComponent"))
    }
}
