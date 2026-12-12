package com.looker.droidify.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class LegacyRoomCleanupTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val otherKey = stringPreferencesKey("language")

    private fun newPreferences() = PreferenceDataStoreFactory.create(
        scope = testScope,
        produceFile = { File(tmpFolder.newFolder(), "settings.preferences_pb") },
    )

    private fun createDatabase(name: String): File {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { it.execSQL("CREATE TABLE t (x)") }
        return file
    }

    @Test
    fun `deletes the Room database and the AES key only`() = testScope.runTest {
        val room = createDatabase(LEGACY_ROOM_DATABASE)
        val live = createDatabase("droidify")
        val preferences = newPreferences()
        preferences.edit {
            it[LEGACY_ENCRYPTION_KEY] = ByteArray(32) { 1 }
            it[otherKey] = "it-IT"
        }

        deleteLegacyRoomData(context, preferences)

        assertFalse(room.exists())
        assertTrue(live.exists())
        val stored = preferences.data.first()
        assertFalse(LEGACY_ENCRYPTION_KEY in stored)
        assertEquals("it-IT", stored[otherKey])
    }

    @Test
    fun `does nothing when nothing is left`() = testScope.runTest {
        val preferences = newPreferences()
        preferences.edit { it[otherKey] = "system" }

        deleteLegacyRoomData(context, preferences)
        deleteLegacyRoomData(context, preferences)

        assertFalse(context.getDatabasePath(LEGACY_ROOM_DATABASE).exists())
        assertEquals("system", preferences.data.first()[otherKey])
    }
}
