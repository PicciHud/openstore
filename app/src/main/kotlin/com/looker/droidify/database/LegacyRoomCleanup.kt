package com.looker.droidify.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Room database of the removed v2 sync stack (X4b). No code opens it any more. */
internal const val LEGACY_ROOM_DATABASE = "droidify_room"

/** Preference that held the AES key for repository credentials in [LEGACY_ROOM_DATABASE]. */
internal val LEGACY_ENCRYPTION_KEY = byteArrayPreferencesKey("encryption_secret_key")

/**
 * Deletes what the removed Room stack may have left on the device: the [LEGACY_ROOM_DATABASE]
 * file with its journal, WAL and SHM files, and [LEGACY_ENCRYPTION_KEY] in the preferences.
 *
 * It never touches the live database (`droidify`) or any other preference. It is safe to run
 * at every start: when nothing is left, it only reads the preferences and writes nothing.
 */
internal suspend fun deleteLegacyRoomData(
    context: Context,
    preferences: DataStore<Preferences>,
) {
    withContext(Dispatchers.IO) { context.deleteDatabase(LEGACY_ROOM_DATABASE) }
    if (LEGACY_ENCRYPTION_KEY in preferences.data.first()) {
        preferences.edit { it.remove(LEGACY_ENCRYPTION_KEY) }
    }
}
