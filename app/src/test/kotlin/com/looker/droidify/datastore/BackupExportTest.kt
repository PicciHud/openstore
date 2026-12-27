package com.looker.droidify.datastore

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.looker.droidify.database.RepositoryExporter
import com.looker.droidify.di.DatastoreModule
import com.looker.droidify.model.Repository
import io.mockk.every
import io.mockk.mockk
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class BackupExportTest {
    private val resolver = mockk<ContentResolver>()
    private val context = mockk<Context> { every { contentResolver } returns resolver }
    private val target = mockk<Uri>()
    private val settings = Settings(autoUpdate = true)
    private val repos = listOf(Repository.newRepository("https://example.org/repo", "fingerprint", ""))

    private fun TestScope.exports(): List<suspend () -> Unit> {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val preferences = DatastoreModule.provideSettingsExporter(context, dispatcher)
        val repositories = RepositoryExporter(context, dispatcher)
        return listOf<suspend () -> Unit>(
            { preferences.export(settings, target) },
            { repositories.export(repos, target) },
        )
    }

    @Test
    fun `settings and repositories are closed and readable when export returns`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val preferences = DatastoreModule.provideSettingsExporter(context, dispatcher)
        val repositories = RepositoryExporter(context, dispatcher)
        var closed = false
        val output = object : ByteArrayOutputStream() {
            override fun close() {
                closed = true
                super.close()
            }
        }
        every { resolver.openOutputStream(any(), "wt") } returns output
        every { resolver.openInputStream(any()) } answers { output.toByteArray().inputStream() }

        preferences.export(settings, target)
        assertTrue(closed)
        assertEquals(settings, preferences.import(target))

        output.reset()
        closed = false
        repositories.export(repos, target)
        assertTrue(closed)
        assertEquals(repos, repositories.import(target))
    }

    @Test
    fun `both exporters reject a null provider stream`() = runTest {
        every { resolver.openOutputStream(any(), "wt") } returns null
        for (export in exports()) assertFailsWith<IOException> { export() }
    }

    @Test
    fun `both exporters propagate revoked access`() = runTest {
        every { resolver.openOutputStream(any(), "wt") } throws SecurityException("Access revoked")
        for (export in exports()) assertFailsWith<SecurityException> { export() }
    }

    @Test
    fun `write failures reach the caller and the stream is closed`() = runTest {
        for (export in exports()) {
            var closed = false
            every { resolver.openOutputStream(any(), "wt") } returns object : OutputStream() {
                override fun write(b: Int) = throw IOException("Storage full")
                override fun close() {
                    closed = true
                }
            }
            assertFailsWith<IOException> { export() }
            assertTrue(closed)
        }
    }

    @Test
    fun `both exporters propagate failure to close a backup`() = runTest {
        every { resolver.openOutputStream(any(), "wt") } answers {
            object : ByteArrayOutputStream() {
                override fun close() = throw IOException("Close failed")
            }
        }
        for (export in exports()) assertFailsWith<IOException> { export() }
    }
}
