package com.looker.droidify.datastore

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.looker.droidify.datastore.model.AutoSync
import com.looker.droidify.datastore.model.SelfUpdateInterval
import com.looker.droidify.datastore.model.Theme
import com.looker.droidify.model.SelfUpdateRelease
import com.looker.droidify.utility.common.Exporter
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class PreferenceSettingsRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var repository: PreferenceSettingsRepository
    private lateinit var exporter: Exporter<Settings>

    @Before
    fun setup() {
        exporter = mockk(relaxed = true)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { File(tmpFolder.newFolder(), "test_settings.preferences_pb") },
        )
        repository = PreferenceSettingsRepository(dataStore, exporter)
    }

    @Test
    fun `getInitial returns default settings`() = runTest {
        val settings = repository.getInitial()
        assertEquals("system", settings.language)
        assertEquals(Theme.SYSTEM, settings.theme)
        assertEquals(AutoSync.WIFI_ONLY, settings.autoSync)
        assertFalse(settings.dynamicTheme)
    }

    @Test
    fun `setTheme updates theme setting`() = runTest {
        repository.setTheme(Theme.DARK)
        val settings = repository.getInitial()
        assertEquals(Theme.DARK, settings.theme)
    }

    @Test
    fun `setLanguage updates language`() = runTest {
        repository.setLanguage("de")
        val settings = repository.getInitial()
        assertEquals("de", settings.language)
    }

    @Test
    fun `toggleFavourites adds and removes package`() = runTest {
        repository.toggleFavourites("com.example.app")
        var settings = repository.getInitial()
        assertTrue(settings.favouriteApps.contains("com.example.app"))

        repository.toggleFavourites("com.example.app")
        settings = repository.getInitial()
        assertFalse(settings.favouriteApps.contains("com.example.app"))
    }

    @Test
    fun `setRepoEnabled manages enabled repos`() = runTest {
        repository.setRepoEnabled(1, true)
        repository.setRepoEnabled(2, true)
        assertTrue(repository.isRepoEnabled(1))
        assertTrue(repository.isRepoEnabled(2))

        repository.setRepoEnabled(1, false)
        assertFalse(repository.isRepoEnabled(1))
        assertTrue(repository.isRepoEnabled(2))
    }

    @Test
    fun `getEnabledRepoIds emits updated ids`() = runTest {
        repository.setRepoEnabled(5, true)
        repository.setRepoEnabled(10, true)

        repository.getEnabledRepoIds().test {
            val ids = awaitItem()
            assertTrue(ids.contains(5))
            assertTrue(ids.contains(10))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setAutoSync updates auto sync setting`() = runTest {
        repository.setAutoSync(AutoSync.NEVER)
        val settings = repository.getInitial()
        assertEquals(AutoSync.NEVER, settings.autoSync)
    }

    @Test
    fun `setDeleteApkOnInstall updates setting`() = runTest {
        repository.setDeleteApkOnInstall(true)
        val settings = repository.getInitial()
        assertTrue(settings.deleteApkOnInstall)
    }

    @Test
    fun `self update settings default to disabled daily`() = runTest {
        val settings = repository.getInitial()
        assertFalse(Settings().selfUpdateEnabled)
        assertFalse(settings.selfUpdateEnabled)
        assertEquals(SelfUpdateInterval.DAILY, settings.selfUpdateInterval)
        assertEquals(null, settings.lastSelfUpdateCheck)
        assertEquals(null, settings.selfUpdateRateLimitReset)
    }

    @Test
    fun `setSelfUpdateEnabled updates setting`() = runTest {
        repository.setSelfUpdateEnabled(true)
        val settings = repository.getInitial()
        assertTrue(settings.selfUpdateEnabled)
    }

    @Test
    fun `setSelfUpdateInterval updates setting`() = runTest {
        repository.setSelfUpdateInterval(SelfUpdateInterval.WEEKLY)
        val settings = repository.getInitial()
        assertEquals(SelfUpdateInterval.WEEKLY, settings.selfUpdateInterval)
    }

    @Test
    fun `import replaces the last check and clears it when absent`() = runTest {
        repository.setLastSelfUpdateCheck()
        val saved = repository.getInitial()
        assertTrue(saved.lastSelfUpdateCheck != null)
        coEvery { exporter.import(Uri.EMPTY) } returns Settings()
        repository.import(Uri.EMPTY)
        assertEquals(null, repository.getInitial().lastSelfUpdateCheck)
        coEvery { exporter.import(Uri.EMPTY) } returns saved
        repository.import(Uri.EMPTY)
        assertEquals(saved.lastSelfUpdateCheck, repository.getInitial().lastSelfUpdateCheck)
    }

    @Test
    fun `setLastSelfUpdateCheck updates timestamp`() = runTest {
        repository.setLastSelfUpdateCheck()
        val settings = repository.getInitial()
        assertTrue(settings.lastSelfUpdateCheck != null)
    }

    @Test
    fun `setSelfUpdateRateLimitReset persists and clears timestamp`() = runTest {
        repository.setSelfUpdateRateLimitReset(1_234L)
        assertEquals(1_234L, repository.getInitial().selfUpdateRateLimitReset)

        repository.setSelfUpdateRateLimitReset(null)
        assertEquals(null, repository.getInitial().selfUpdateRateLimitReset)
    }

    @Test
    fun `setSelfUpdateEtag updates etag`() = runTest {
        repository.setSelfUpdateEtag("etag-1")
        val settings = repository.getInitial()
        assertEquals("etag-1", settings.selfUpdateEtag)
    }

    @Test
    fun `setSelfUpdatePendingRelease persists and clears the release`() = runTest {
        val release = SelfUpdateRelease(
            tagName = "v0.7.8-openstore.33",
            assets = listOf(
                SelfUpdateRelease.Asset(
                    name = "OpenStore-0.7.8-openstore.33.apk",
                    downloadUrl = "https://objects.githubusercontent.com/openstore/app.apk",
                ),
            ),
        )
        repository.setSelfUpdatePendingRelease(release)
        val stored = repository.getInitial().selfUpdatePendingRelease
        assertEquals("v0.7.8-openstore.33", stored?.tagName)
        assertEquals("OpenStore-0.7.8-openstore.33.apk", stored?.apkAsset?.name)

        repository.setSelfUpdatePendingRelease(null)
        assertEquals(null, repository.getInitial().selfUpdatePendingRelease)
    }
}
