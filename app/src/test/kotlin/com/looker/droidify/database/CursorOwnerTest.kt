package com.looker.droidify.database

import android.database.Cursor
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import com.looker.droidify.database.CursorOwner.Request
import com.looker.droidify.datastore.model.SortOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class CursorOwnerTest {
    private val request = Request.Installed(searchQuery = "", order = SortOrder.NAME)
    private lateinit var owner: CursorOwner
    private lateinit var loaderManager: LoaderManager
    private lateinit var loader: Loader<Cursor>

    @Before
    fun setUp() {
        owner = CursorOwner()
        loaderManager = mockk()
        loader = loader()
        mockkStatic(LoaderManager::class)
        every { LoaderManager.getInstance(owner) } returns loaderManager
        every { loaderManager.getLoader<Cursor>(request.id) } returns null
        every { loaderManager.restartLoader(request.id, null, owner) } returns loader
    }

    @After
    fun tearDown() {
        unmockkStatic(LoaderManager::class)
    }

    private fun loader(): Loader<Cursor> {
        val result = mockk<Loader<Cursor>>()
        every { result.id } returns request.id
        return result
    }

    private fun cursor(closed: Boolean = false): Cursor {
        val result = mockk<Cursor>()
        every { result.isClosed } returns closed
        return result
    }

    private class RecordingCallback : CursorOwner.Callback {
        val events = mutableListOf<Pair<Request, Cursor?>>()

        override fun onCursorData(request: Request, cursor: Cursor?) {
            events.add(request to cursor)
        }
    }

    @Test
    fun `same in-flight request is not restarted by a second attach`() {
        val callback = RecordingCallback()

        owner.attach(callback, request)
        owner.attach(callback, request)

        verify(exactly = 1) { loaderManager.restartLoader(request.id, null, owner) }
        assertTrue(callback.events.isEmpty())
    }

    @Test
    fun `changed request still restarts the loader`() {
        val callback = RecordingCallback()
        val changed = request.copy(searchQuery = "query")

        owner.attach(callback, request)
        owner.attach(callback, changed)

        verify(exactly = 2) { loaderManager.restartLoader(request.id, null, owner) }
    }

    @Test
    fun `completed null result permits a later retry`() {
        val callback = RecordingCallback()

        owner.attach(callback, request)
        owner.onLoadFinished(loader, null)
        owner.attach(callback, request)

        verify(exactly = 2) { loaderManager.restartLoader(request.id, null, owner) }
        assertEquals(1, callback.events.size)
        assertNull(callback.events.single().second)
    }

    @Test
    fun `same callback does not receive an open cursor twice`() {
        val callback = RecordingCallback()
        val cursor = cursor()

        owner.attach(callback, request)
        owner.onLoadFinished(loader, cursor)
        owner.attach(callback, request)

        verify(exactly = 1) { loaderManager.restartLoader(request.id, null, owner) }
        assertEquals(1, callback.events.size)
        assertSame(cursor, callback.events.single().second)
    }

    @Test
    fun `new callback receives an existing cursor without a restart`() {
        val first = RecordingCallback()
        val second = RecordingCallback()
        val cursor = cursor()

        owner.attach(first, request)
        owner.onLoadFinished(loader, cursor)
        owner.attach(second, request)

        verify(exactly = 1) { loaderManager.restartLoader(request.id, null, owner) }
        assertEquals(listOf(request to cursor), second.events)
        assertNull(first.events.last().second)
    }

    @Test
    fun `detach and reattach during loading preserves the in-flight load`() {
        val first = RecordingCallback()
        val second = RecordingCallback()
        val cursor = cursor()

        owner.attach(first, request)
        owner.detach(first)
        owner.attach(second, request)
        owner.onLoadFinished(loader, cursor)

        verify(exactly = 1) { loaderManager.restartLoader(request.id, null, owner) }
        assertTrue(first.events.isEmpty())
        assertEquals(listOf(request to cursor), second.events)
    }

    @Test
    fun `closed cursor is not reused`() {
        val callback = RecordingCallback()
        val cursor = cursor()

        owner.attach(callback, request)
        owner.onLoadFinished(loader, cursor)
        every { cursor.isClosed } returns true
        owner.attach(callback, request)

        verify(exactly = 2) { loaderManager.restartLoader(request.id, null, owner) }
    }

    @Test
    fun `new owner accepts synchronous redelivery from a reusable retained loader`() {
        val callback = RecordingCallback()
        val retainedLoader = mockk<QueryLoader>()
        val cursor = cursor()
        every { retainedLoader.id } returns request.id
        every { retainedLoader.canReuse(request) } returns true
        every { loaderManager.getLoader<Cursor>(request.id) } returns retainedLoader
        every { loaderManager.initLoader(request.id, null, owner) } answers {
            owner.onLoadFinished(retainedLoader, cursor)
            retainedLoader
        }

        owner.attach(callback, request)
        owner.attach(callback, request)

        verify(exactly = 1) { loaderManager.initLoader(request.id, null, owner) }
        verify(exactly = 0) { loaderManager.restartLoader(request.id, null, owner) }
        assertEquals(listOf(request to cursor), callback.events)
    }

    @Test
    fun `new owner restarts a retained loader that cannot be reused`() {
        val callback = RecordingCallback()
        val retainedLoader = mockk<QueryLoader>()
        every { retainedLoader.canReuse(request) } returns false
        every { loaderManager.getLoader<Cursor>(request.id) } returns retainedLoader

        owner.attach(callback, request)

        verify(exactly = 0) { loaderManager.initLoader(request.id, null, owner) }
        verify(exactly = 1) { loaderManager.restartLoader(request.id, null, owner) }
        assertTrue(callback.events.isEmpty())
    }

    @Test
    fun `late result from an old loader cannot overwrite a changed request`() {
        val callback = RecordingCallback()
        val oldLoader = loader()
        val newLoader = loader()
        val oldCursor = cursor()
        val newCursor = cursor()
        var restarts = 0
        every { loaderManager.restartLoader(request.id, null, owner) } answers {
            if (restarts++ == 0) oldLoader else newLoader
        }
        val changed = request.copy(searchQuery = "query")

        owner.attach(callback, request)
        owner.attach(callback, changed)
        owner.onLoadFinished(oldLoader, oldCursor)
        owner.onLoadFinished(newLoader, newCursor)

        assertEquals(listOf(changed to newCursor), callback.events)
    }
}
