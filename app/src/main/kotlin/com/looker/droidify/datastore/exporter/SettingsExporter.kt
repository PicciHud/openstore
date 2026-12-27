package com.looker.droidify.datastore.exporter

import android.content.Context
import android.net.Uri
import com.looker.droidify.datastore.Settings
import com.looker.droidify.utility.common.Exporter
import com.looker.droidify.utility.common.writeBackup
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.IOException

@OptIn(ExperimentalSerializationApi::class)
class SettingsExporter(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
    private val json: Json,
) : Exporter<Settings> {

    override suspend fun export(item: Settings, target: Uri) {
        withContext(ioDispatcher) {
            context.contentResolver.writeBackup(target) { stream ->
                json.encodeToStream(item, stream)
            }
        }
    }

    override suspend fun import(target: Uri): Settings = withContext(ioDispatcher) {
        try {
            context.contentResolver.openInputStream(target).use {
                checkNotNull(it) { "Null input stream for import file" }
                json.decodeFromStream(it)
            }
        } catch (e: SerializationException) {
            e.printStackTrace()
            throw IllegalStateException(e.message)
        } catch (e: IOException) {
            e.printStackTrace()
            throw IllegalStateException(e.message)
        }
    }
}
