package com.looker.droidify.utility.serialization

import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.Json
import com.looker.droidify.utility.common.extension.parseDictionary
import com.looker.droidify.utility.common.extension.writeDictionary
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

/** Repository state stored in the legacy database and in repository backup files. */
class RepositorySerializationTest {

    private fun parse(json: String): Repository =
        Json.factory.createParser(json).use { it.parseDictionary { repository() } }

    private fun write(repository: Repository): String =
        ByteArrayOutputStream().apply {
            Json.factory.createGenerator(this).use { it.writeDictionary(repository::serialize) }
        }.toString(Charsets.UTF_8.name())

    @Test
    fun `a repository saved before sync state keeps empty defaults`() {
        val repository = parse(
            """{"id":7,"address":"https://example.org/repo","name":"Repo","updated":123,"timestamp":456}""",
        )

        assertEquals(123L, repository.updated)
        assertEquals(456L, repository.timestamp)
        assertEquals(0L, repository.lastSync)
        assertEquals("", repository.lastError)
    }

    @Test
    fun `sync state survives a round trip`() {
        val repository = Repository.newRepository(
            address = "https://example.org/repo",
            fingerprint = "fingerprint",
            authentication = "",
        ).copy(lastSync = 1_234L, lastError = "HTTP 404")

        // Repository backups use id = -1; the database cursor restores stored ids separately.
        assertEquals(repository, parse(write(repository)))
    }
}
