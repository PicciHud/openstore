package com.looker.droidify.database

import android.content.Context
import android.database.MatrixCursor
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.datastore.model.SortOrder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class QueryLoaderTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val request = CursorOwner.Request.Installed(searchQuery = "", order = SortOrder.NAME)

    private fun loader(key: Any? = request) = QueryLoader(
        context,
        requestKey = key,
    ) { _ -> null }.apply {
        // Represent a stopped loader with a result, without launching a background query.
        ReflectionHelpers.setField(this, "mReset", false)
    }

    @Test
    fun `matching open result can be reused but a different request cannot`() {
        val loader = loader()
        val cursor = MatrixCursor(arrayOf("name"))
        loader.deliverResult(cursor)

        try {
            assertTrue(loader.canReuse(request.copy()))
            assertFalse(loader.canReuse(request.copy(searchQuery = "query")))
        } finally {
            cursor.close()
        }
    }

    @Test
    fun `pending loader is not reusable`() {
        assertFalse(loader().canReuse(request))
    }

    @Test
    fun `open cursor can be reused but a closed cursor cannot`() {
        val loader = loader()
        val cursor = MatrixCursor(arrayOf("name"))
        loader.deliverResult(cursor)

        try {
            assertTrue(loader.canReuse(request))
        } finally {
            cursor.close()
        }

        assertFalse(loader.canReuse(request))
    }

    @Test
    fun `null result is not reusable`() {
        val loader = loader()

        loader.deliverResult(null)

        assertFalse(loader.canReuse(request))
    }

    @Test
    fun `reset loader is not reusable`() {
        val loader = loader()
        val cursor = MatrixCursor(arrayOf("name"))
        loader.deliverResult(cursor)

        try {
            loader.reset()
            assertFalse(loader.canReuse(request))
        } finally {
            cursor.close()
        }
    }

    @Test
    fun `abandoned loader is not reusable`() {
        val loader = loader()
        val cursor = MatrixCursor(arrayOf("name"))
        loader.deliverResult(cursor)

        try {
            loader.abandon()
            assertFalse(loader.canReuse(request))
        } finally {
            cursor.close()
        }
    }
}
