package com.looker.droidify.datastore

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** File of the removed custom buttons of the app page. No code reads it any more. */
internal const val CUSTOM_BUTTONS_FILE = "custom_buttons.json"

/** Deletes [CUSTOM_BUTTONS_FILE] if an older version left it. Safe to run at every start. */
internal suspend fun deleteCustomButtonsFile(context: Context) {
    withContext(Dispatchers.IO) { context.deleteFile(CUSTOM_BUTTONS_FILE) }
}
