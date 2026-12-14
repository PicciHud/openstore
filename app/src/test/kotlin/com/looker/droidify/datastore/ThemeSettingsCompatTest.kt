package com.looker.droidify.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.utility.common.Exporter
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Characterization of how the theme settings are stored and exported, so that the redesign keeps
 * settings, backups and export files compatible with earlier versions and with Droid-ify.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ThemeSettingsCompatTest {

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
    fun `theme values are stored by these names`() {
        assertEquals(listOf("SYSTEM", "LIGHT", "DARK"), Theme.entries.map { it.name })
    }

    @Test
    fun `stored black themes read as dark and system`() {
        assertEquals(Theme.DARK, Theme.fromStoredName("AMOLED"))
        assertEquals(Theme.SYSTEM, Theme.fromStoredName("SYSTEM_BLACK"))
        assertEquals(Theme.SYSTEM, Theme.fromStoredName("UNKNOWN"))
        assertEquals(Theme.SYSTEM, Theme.fromStoredName(null))
        for (theme in Theme.entries) assertEquals(theme, Theme.fromStoredName(theme.name))
    }

    @Test
    fun `a stored black theme preference reads without errors`() = runTest {
        dataStore.edit { it[PreferenceSettingsRepository.THEME] = "AMOLED" }
        assertEquals(Theme.DARK, repository.getInitial().theme)
        dataStore.edit { it[PreferenceSettingsRepository.THEME] = "SYSTEM_BLACK" }
        assertEquals(Theme.SYSTEM, repository.getInitial().theme)
    }

    @Test
    fun `theme preference keys keep their names`() {
        assertEquals("key_theme", PreferenceSettingsRepository.THEME.name)
        assertEquals("key_dynamic_theme", PreferenceSettingsRepository.DYNAMIC_THEME.name)
    }

    @Test
    fun `every theme and the dynamic switch survive a round trip`() = runTest {
        for (theme in Theme.entries) {
            for (dynamic in listOf(false, true)) {
                repository.setTheme(theme)
                repository.setDynamicTheme(dynamic)
                val settings = repository.getInitial()
                assertEquals(theme, settings.theme)
                assertEquals(dynamic, settings.dynamicTheme)
            }
        }
    }

    @Test
    fun `export file names the theme fields as before`() {
        val json = Json { encodeDefaults = true }
        val text = json.encodeToString(
            Settings.serializer(),
            Settings(theme = Theme.DARK, dynamicTheme = true),
        )
        assertTrue(text, text.contains("\"theme\":\"DARK\""))
        assertTrue(text, text.contains("\"dynamicTheme\":true"))
    }

    @Test
    fun `an export file with only the theme fields imports`() {
        val settings = Json.decodeFromString(
            Settings.serializer(),
            """{"theme":"SYSTEM_BLACK","dynamicTheme":true}""",
        )
        assertEquals(Theme.SYSTEM, settings.theme)
        assertEquals(true, settings.dynamicTheme)
        assertEquals(Settings().autoSync, settings.autoSync)
    }
}
