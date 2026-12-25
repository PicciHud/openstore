package com.looker.droidify.datastore

import com.looker.droidify.datastore.model.SelfUpdateInterval
import org.junit.Assert.assertEquals
import org.junit.Test

class SelfUpdateIntervalTest {

    @Test
    fun `only supported intervals are selectable`() {
        assertEquals(
            listOf(
                SelfUpdateInterval.EVERY_12_HOURS,
                SelfUpdateInterval.DAILY,
                SelfUpdateInterval.WEEKLY,
            ),
            SelfUpdateInterval.entries,
        )
    }

    @Test
    fun `supported stored names are preserved`() {
        SelfUpdateInterval.entries.forEach { interval ->
            assertEquals(interval, SelfUpdateInterval.fromStoredName(interval.name))
        }
    }

    @Test
    fun `removed or unknown stored names fall back to daily`() {
        assertEquals(SelfUpdateInterval.DAILY, SelfUpdateInterval.fromStoredName("HOURLY"))
        assertEquals(SelfUpdateInterval.DAILY, SelfUpdateInterval.fromStoredName("EVERY_6_HOURS"))
        assertEquals(SelfUpdateInterval.DAILY, SelfUpdateInterval.fromStoredName("unknown"))
        assertEquals(SelfUpdateInterval.DAILY, SelfUpdateInterval.fromStoredName(null))
    }
}
