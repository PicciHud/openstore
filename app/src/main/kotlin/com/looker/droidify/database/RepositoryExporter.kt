package com.looker.droidify.database

import android.content.Context
import android.net.Uri
import com.fasterxml.jackson.core.JsonGenerator
import com.fasterxml.jackson.core.JsonToken
import com.looker.droidify.di.IoDispatcher
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.Exporter
import com.looker.droidify.utility.common.extension.Json
import com.looker.droidify.utility.common.extension.forEach
import com.looker.droidify.utility.common.extension.forEachKey
import com.looker.droidify.utility.common.extension.parseDictionary
import com.looker.droidify.utility.common.extension.writeArray
import com.looker.droidify.utility.common.extension.writeDictionary
import com.looker.droidify.utility.common.writeBackup
import com.looker.droidify.utility.serialization.repository
import com.looker.droidify.utility.serialization.serialize
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RepositoryExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : Exporter<List<Repository>> {
    override suspend fun export(item: List<Repository>, target: Uri) {
        withContext(ioDispatcher) {
            context.contentResolver.writeBackup(target) { stream ->
                Json.factory.createGenerator(stream).use { generator ->
                    // writeBackup owns the stream even if generator creation or flushing fails.
                    generator.disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET)
                    generator.writeDictionary {
                        writeArray("repositories") {
                            item.forEach { repo ->
                                val backup = repo.copy(
                                    id = -1,
                                    mirrors = if (repo.enabled) repo.mirrors else emptyList(),
                                    lastModified = "",
                                    entityTag = "",
                                )
                                writeDictionary { backup.serialize(this) }
                            }
                        }
                    }
                }
            }
        }
    }

    override suspend fun import(target: Uri): List<Repository> = withContext(ioDispatcher) {
        val list = mutableListOf<Repository>()
        val stream = checkNotNull(context.contentResolver.openInputStream(target)) {
            "Null input stream for import file"
        }
        Json.factory.createParser(stream).use { generator ->
            generator?.parseDictionary {
                forEachKey {
                    if (it.array("repositories")) {
                        forEach(JsonToken.START_OBJECT) {
                            val repo = repository()
                            list.add(repo)
                        }
                    }
                }
            }
        }
        list
    }
}
