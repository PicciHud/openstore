package com.looker.droidify.database

import android.content.Context
import android.database.MatrixCursor
import android.os.OperationCanceledException
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.content.ProductPreferences
import com.looker.droidify.datastore.model.SortOrder
import com.looker.droidify.model.InstalledItem
import com.looker.droidify.ui.appList.UpdatesCursor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class UpdatesCursorTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(Dispatchers.IO)
    private val app = "org.example.update"

    @Before
    fun setUp() {
        initLegacyDatabase()
        ProductPreferences.init(context, scope)
        val repo = putTestRepository("https://example.org/fdroid/repo")
        val product = testProduct(repo.id, app, listOf(testRelease(2, "aaaa")))
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(listOf(product))
        Database.UpdaterAdapter.finishTemporary(repo, true)
        Database.InstalledAdapter.put(InstalledItem(app, "v1", 1, "aaaa"))
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun load(checkSilent: Boolean): UpdatesCursor {
        val loader = QueryLoader(
            context,
            prepare = { cursor, signal -> UpdatesCursor(cursor, context, checkSilent, signal) },
        ) { signal ->
            Database.ProductAdapter.query(
                installed = true, updates = true, searchQuery = "", order = SortOrder.NAME,
                signal = signal,
            )
        }
        return runBlocking(Dispatchers.IO) { loader.loadInBackground() as UpdatesCursor }
    }

    @Test
    fun `rows and summary reflect the settings of each load`() {
        load(false).use {
            assertEquals(1 to 1L, it.summary)
            assertEquals("v2", it.infos.getValue(app).newVersion)
            assertFalse(it.infos.getValue(app).needsConfirmation)
            assertTrue(it.moveToFirst())
            assertEquals(app, Database.ProductAdapter.transformPackageName(it))
        }
        val revision = ProductPreferences.exclusionRevision.value
        load(true).use { previous ->
            assertTrue(previous.infos.getValue(app).needsConfirmation)
            ProductPreferences[app] = ProductPreferences[app].copy(excludeFromAutoUpdate = true)
            assertEquals(revision + 1, ProductPreferences.exclusionRevision.value)
            load(true).use {
                assertTrue(it.infos.getValue(app).manual)
                assertFalse(it.infos.getValue(app).needsConfirmation)
            }
            assertFalse(previous.infos.getValue(app).manual)
        }
    }

    @Test
    fun `cancellation during preparation closes the undelivered cursor`() {
        val rows = MatrixCursor(arrayOf("name")).apply { addRow(arrayOf(app)) }
        val loader = QueryLoader(
            context,
            prepare = { cursor, signal ->
                signal.cancel()
                UpdatesCursor(cursor, context, false, signal)
            },
        ) { rows }
        assertThrows(OperationCanceledException::class.java) { loader.loadInBackground() }
        assertTrue(rows.isClosed)
    }
}
