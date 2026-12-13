package com.looker.droidify.database

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Fuzzy matching of the app search (X3). */
class FuzzySearchTest {

    private fun score(query: String, field: String) =
        FuzzyScorer.score(SearchText(query), SearchText(field))

    @Test
    fun `punctuation and case are ignored`() {
        assertEquals("fdroid", SearchText("F-Droid").compact)
        assertEquals(listOf("f", "droid"), SearchText("F-Droid").words)
        assertEquals(FuzzyScorer.EXACT, score("fdroid", "F-Droid"))
        assertEquals(FuzzyScorer.EXACT, score("f-droid", "F Droid"))
    }

    @Test
    fun `accents are ignored`() {
        assertEquals(FuzzyScorer.EXACT, score("cafe", "Café"))
    }

    @Test
    fun `one typo still matches`() {
        assertEquals(FuzzyScorer.ONE_TYPO, score("signak", "Signal"))
        assertEquals(FuzzyScorer.ONE_TYPO, score("sigmal", "Signal Private Messenger"))
        // Swapped neighbours count as one typo.
        assertEquals(FuzzyScorer.ONE_TYPO, score("sginal", "Signal"))
    }

    @Test
    fun `a typo at the start of a longer word matches`() {
        assertEquals(FuzzyScorer.ONE_TYPO, score("singa", "Signal"))
    }

    @Test
    fun `two typos match only long queries`() {
        assertEquals(FuzzyScorer.TWO_TYPOS, score("mesenjer", "Messenger"))
        assertEquals(0, score("sgnak", "Signal"))
    }

    @Test
    fun `different words do not match`() {
        assertEquals(0, score("signal", "Single"))
        assertEquals(0, score("sig", "Big"))
    }

    @Test
    fun `match levels`() {
        assertEquals(FuzzyScorer.PREFIX, score("sign", "Signal"))
        assertEquals(FuzzyScorer.WORD_PREFIX, score("mess", "Signal Messenger"))
        assertEquals(FuzzyScorer.CONTAINS, score("gnal", "Signal"))
        assertEquals(FuzzyScorer.ALL_WORDS, score("open camera", "Camera Open"))
        assertEquals(FuzzyScorer.IN_ORDER, score("sgnl", "Signal"))
    }

    @Test
    fun `typo distance`() {
        assertEquals(0, FuzzyScorer.typos("signal", "signal", 2))
        assertEquals(1, FuzzyScorer.typos("signak", "signal", 2))
        assertEquals(1, FuzzyScorer.typos("abdc", "abcd", 2))
        assertEquals(3, FuzzyScorer.typos("kitten", "sitting", 3))
        assertEquals(2, FuzzyScorer.typos("kitten", "sitting", 1))
    }

    @Test
    fun `exact beats prefix beats typo, name beats package`() {
        val entries = listOf(
            SearchEntry("org.example.typo", "Sigmal", ""),
            SearchEntry("org.example.prefix", "Signal Backup", ""),
            SearchEntry("org.signal.other", "Other", ""),
            SearchEntry("org.example.exact", "Signal", ""),
            SearchEntry("org.example.none", "Calendar", ""),
        )
        assertEquals(
            listOf("org.example.exact", "org.example.prefix", "org.example.typo", "org.signal.other"),
            rankSearch("signal", entries, limit = 10).map { it.first },
        )
    }

    @Test
    fun `an app in two repositories keeps its best rank`() {
        val entries = listOf(
            SearchEntry("org.example.app", "Other name", "signal app"),
            SearchEntry("org.example.app", "Signal", ""),
        )
        val ranks = rankSearch("signal", entries, limit = 10)
        assertEquals(1, ranks.size)
        assertEquals(FuzzyScorer.EXACT * 10, ranks.single().second)
    }

    @Test
    fun `results are limited, best first`() {
        val entries = (1..20).map { SearchEntry("org.example.app$it", "Signal $it", "") } +
            SearchEntry("org.example.exact", "Signal", "")
        val ranks = rankSearch("signal", entries, limit = 5)
        assertEquals(5, ranks.size)
        assertEquals("org.example.exact", ranks.first().first)
        assertTrue(ranks.zipWithNext().all { (a, b) -> a.second >= b.second })
    }

    @Test
    fun `query without letters or digits matches nothing`() {
        assertEquals(emptyList(), rankSearch("---", listOf(SearchEntry("a.b", "A-B", "")), 10))
    }

    @Test
    fun `the index is built once and a query is ranked once until the products change`() {
        SearchIndex.invalidate()
        var loads = 0
        val load = {
            loads++
            listOf(SearchEntry("org.example.signal", "Signal", ""))
        }
        val first = SearchIndex.rank("signal", load)
        SearchIndex.warm(load)
        assertEquals(first, SearchIndex.rank("signal", load))
        assertEquals(1, loads)
        SearchIndex.invalidate()
        SearchIndex.rank("signal", load)
        assertEquals(2, loads)
        SearchIndex.invalidate()
    }
}
