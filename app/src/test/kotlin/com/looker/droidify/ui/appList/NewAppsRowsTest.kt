package com.looker.droidify.ui.appList

import com.looker.droidify.R
import com.looker.droidify.database.testProduct
import com.looker.droidify.database.testRelease
import com.looker.droidify.model.ProductFilter
import com.looker.droidify.model.Repository
import com.looker.droidify.widget.Segment
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewAppsRowsTest {
    private val zone = ZoneId.of("Europe/Rome")
    private val today = LocalDate.of(2026, 3, 30)
    private val repo = Repository.newRepository("https://example.org/repo", "", "")

    private fun app(days: Long): NewApp {
        val product = testProduct(1, "com.example.app$days", listOf(testRelease(1, "aaaa")))
        val added = today.minusDays(days).atStartOfDay(zone).toInstant().toEpochMilli()
        return NewApp(product.item(), added, repo)
    }

    @Test
    fun `only changes affecting the row or icon require a new bind`() {
        val original = app(1)
        val refreshed = original.copy(
            item = original.item.copy(installedVersion = "2", matchRank = 7),
            repository = repo.copy(name = "Renamed", timestamp = 42L),
        )
        assertTrue(original.sameRow(refreshed))
        assertFalse(original.sameRow(original.copy(item = original.item.copy(summary = "Changed"))))
        assertFalse(original.sameRow(original.copy(repository = repo.copy(address = "https://example.org/new"))))
        assertFalse(original.sameRow(original.copy(added = original.added + 1)))
    }

    @Test
    fun `local day boundaries include the 23 hour day and segment each group separately`() {
        val apps = listOf(0L, 1L, 2L, 3L, 6L, 7L).map(::app)
        val result = NewAppsResult(ProductFilter.NONE, "", apps)
        val headings = listOf(
            R.string.new_apps_today, R.string.new_apps_yesterday,
            R.string.new_apps_days, R.string.new_apps_week,
        )
        for (oldest in listOf(false, true)) {
            val rows = newAppsRows(result, oldest, zone, today)
            val shown = rows.filterIsInstance<NewAppsRow.App>()
            assertEquals(
                if (oldest) headings.reversed() else headings,
                rows.filterIsInstance<NewAppsRow.Heading>().map { it.title },
            )
            assertEquals(if (oldest) apps.reversed() else apps, shown.map { it.app })
            assertEquals(
                listOf(Segment.FIRST, Segment.MIDDLE, Segment.LAST),
                shown.filter { it.segment != Segment.SINGLE }.map { it.segment },
            )
            assertEquals(6, (rows.first() as NewAppsRow.Header).count)
        }
    }

    @Test
    fun `an empty search keeps the count and shows the search message`() {
        val result = NewAppsResult(ProductFilter.NONE, "missing", emptyList())
        val rows = newAppsRows(result, false, zone, today)
        assertEquals(0, (rows.first() as NewAppsRow.Header).count)
        assertEquals(NewAppsRow.Heading(R.string.no_matching_applications_found, true), rows.last())
    }
}
