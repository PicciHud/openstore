package com.looker.droidify.database

import com.looker.droidify.model.CategoryGroup
import com.looker.droidify.model.ProductFilter
import com.looker.droidify.model.Repository
import com.looker.droidify.ui.appList.NEW_APPS_LIMIT
import com.looker.droidify.ui.appList.NewApp
import com.looker.droidify.ui.appList.RAIL_LIMIT
import com.looker.droidify.ui.appList.railColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class NewAppsQueryTest {
    private val day = 86_400_000L
    private val now = 100 * day
    private lateinit var repo: Repository

    @Before
    fun setUp() {
        initLegacyDatabase()
        repo = putTestRepository("https://example.org/new/repo")
    }

    private fun store(source: Repository, dates: List<Long>) {
        Database.UpdaterAdapter.createTemporaryTable()
        Database.UpdaterAdapter.putTemporary(
            dates.mapIndexed { index, date ->
                val release = testRelease(1, "aaaa").copy(added = now)
                testProduct(source.id, "com.example.app$index", listOf(release)).copy(
                    added = date,
                    updated = now,
                    categories = if (index == 0) listOf("Clock") else listOf("Games"),
                )
            },
        )
        Database.UpdaterAdapter.finishTemporary(source, true)
    }

    private fun query(filter: ProductFilter = ProductFilter.NONE, limit: Int? = null) =
        Database.ProductAdapter.newApps(filter, false, limit, now)

    @Test
    fun `a newly synced repository uses product dates and skips missing old and future dates`() {
        val boundary = now - 30 * day
        store(repo, listOf(0L, boundary, boundary - 1, now + 1, now))
        assertEquals(listOf(now, boundary), query().map { it.second })
    }

    @Test
    fun `a missing date in one repository does not hide an app dated elsewhere`() {
        val other = putTestRepository("https://example.org/other/repo")
        // The same package: no date in the first repository, added today in the second.
        store(repo, listOf(0L))
        store(other, listOf(now))
        assertEquals(listOf(now), query().map { it.second })
    }

    @Test
    fun `an app without any date stays out instead of falling back`() {
        val other = putTestRepository("https://example.org/other/repo")
        store(repo, listOf(0L))
        store(other, listOf(0L))
        assertTrue(query().isEmpty())
    }

    @Test
    fun `an app that was already in another repository is not new`() {
        val other = putTestRepository("https://example.org/other/repo")
        // The same package: years in the first repository, added again yesterday in the second.
        // Only the first appearance counts, also with the filter set on the second repository.
        store(repo, listOf(now - 400 * day))
        store(other, listOf(now - day))
        assertTrue(query().isEmpty())
        assertTrue(query(ProductFilter(repositoryId = other.id)).isEmpty())
    }

    @Test
    fun `filters and deduplication precede the limit`() {
        store(repo, (0..12).map { now - it * day })
        val other = putTestRepository("https://example.org/other/repo")
        store(other, listOf(now))
        assertEquals(13, query().size)
        val filtered = query(ProductFilter(CategoryGroup.GAMES, repo.id), RAIL_LIMIT)
        assertEquals((1..10).map { now - it * day }, filtered.map { it.second })
        assertEquals(1, query(ProductFilter(repositoryId = other.id)).size)
    }

    @Test
    fun `the limit of the full list keeps the newest apps by date`() {
        // Sixty apps inside the thirty days: the newest fifty survive, still newest first. They
        // are half a day apart so that the order has no ties before the limit is applied.
        val dates = (0 until 60).map { now - it * (day / 2) }
        store(repo, dates)
        assertEquals(60, query().size)
        val kept = query(limit = NEW_APPS_LIMIT)
        assertEquals(NEW_APPS_LIMIT, kept.size)
        assertEquals(dates.take(NEW_APPS_LIMIT), kept.map { it.second })
    }

    @Test
    fun `a local search honors filters and dates before returning newest first`() {
        store(repo, listOf(now - day, now - 31 * day, now))
        fun search(query: String, filter: ProductFilter = ProductFilter.NONE) =
            Database.ProductAdapter.newApps(filter, false, now = now, searchQuery = query)
                .map { it.first.packageName }

        assertEquals(listOf("com.example.app2", "com.example.app0"), search("app"))
        assertEquals(listOf("com.example.app0"), search("app", ProductFilter(CategoryGroup.TIME_TASKS)))
        assertTrue(search("p1").isEmpty())
    }

    @Test
    fun `columns end in a single see all slot after even and odd counts`() {
        store(repo, (0..9).map { now - it * day })
        val apps = query().map { (item, date) -> NewApp(item, date, repo) }
        assertTrue(railColumns(emptyList()).isEmpty())
        for (size in 1..10) {
            val pages = railColumns(apps.take(size))
            assertEquals(size / 2 + 1, pages.size)
            assertEquals(apps.take(size), pages.flatMap { listOfNotNull(it.top, it.bottom) })
            // The last slot holds the arrow: its own column when the count is even, the slot
            // under the single app when it is odd.
            assertNull(pages.last().bottom)
            assertEquals(size % 2 == 0, pages.last().top == null)
        }
    }
}
