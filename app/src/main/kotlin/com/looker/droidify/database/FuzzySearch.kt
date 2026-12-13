package com.looker.droidify.database

import java.text.Normalizer
import java.util.Locale

/**
 * Text prepared for search: lower case, without accents, with every other character than letters
 * and digits treated as a word break. [compact] is the text without breaks, so "F-Droid" and
 * "fdroid" compare equal.
 */
internal class SearchText(raw: String) {
    val words: List<String> = normalizeForSearch(raw).split(' ').filter { it.isNotEmpty() }
    val compact: String = words.joinToString(separator = "")
}

private val combiningMarks = Regex("\\p{Mn}+")

internal fun normalizeForSearch(text: String): String {
    val decomposed = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(combiningMarks, "")
    return buildString(decomposed.length) {
        for (char in decomposed) append(if (char.isLetterOrDigit()) char else ' ')
    }
}

/**
 * Scores how well a search query matches one text field; 0 means no match. Higher is better:
 * exact text, then prefix, word prefix, substring, every query word present, one or two typos,
 * and finally the query letters in order.
 */
internal object FuzzyScorer {
    const val EXACT = 100
    const val PREFIX = 90
    const val WORD_PREFIX = 80
    const val CONTAINS = 70
    const val ALL_WORDS = 60
    const val ONE_TYPO = 50
    const val TWO_TYPOS = 40
    const val IN_ORDER = 30

    /** Typos are only tolerated from this query length: shorter queries match too much. */
    const val MIN_TYPO_LENGTH = 4
    private const val TWO_TYPOS_LENGTH = 8
    private const val MIN_IN_ORDER_LENGTH = 3

    fun score(query: SearchText, field: SearchText): Int {
        val q = query.compact
        if (q.isEmpty() || field.compact.isEmpty()) return 0
        val text = field.compact
        return when {
            text == q -> EXACT
            text.startsWith(q) -> PREFIX
            field.words.any { it.startsWith(q) } -> WORD_PREFIX
            text.contains(q) -> CONTAINS
            query.words.size > 1 && query.words.all { word -> text.contains(word) } -> ALL_WORDS
            else -> typoScore(q, field).takeIf { it > 0 } ?: inOrderScore(q, field)
        }
    }

    private fun typoScore(q: String, field: SearchText): Int {
        if (q.length < MIN_TYPO_LENGTH) return 0
        val maxTypos = if (q.length >= TWO_TYPOS_LENGTH) 2 else 1
        var best = Int.MAX_VALUE
        for (candidate in field.words + field.compact) {
            // The whole word, or its start when the query is shorter ("signa" for "signal").
            best = minOf(best, typos(q, candidate, maxTypos))
            if (candidate.length > q.length) {
                best = minOf(best, typos(q, candidate.substring(0, q.length), maxTypos))
            }
            if (best <= 1) break
        }
        return when (best) {
            0 -> PREFIX
            1 -> ONE_TYPO
            2 -> if (maxTypos >= 2) TWO_TYPOS else 0
            else -> 0
        }
    }

    private fun inOrderScore(q: String, field: SearchText): Int {
        if (q.length < MIN_IN_ORDER_LENGTH) return 0
        // Anchored on a word start, so "fdrd" finds "F-Droid" but random letters do not.
        return if (field.words.any { it.first() == q.first() } && isSubsequence(q, field.compact)) {
            IN_ORDER
        } else {
            0
        }
    }

    private fun isSubsequence(q: String, text: String): Boolean {
        var i = 0
        for (char in text) {
            if (i < q.length && char == q[i]) i++
        }
        return i == q.length
    }

    /**
     * Optimal string alignment distance (insertions, deletions, substitutions and swaps of two
     * neighbours), or [limit] + 1 as soon as it is known to exceed [limit].
     */
    internal fun typos(a: String, b: String, limit: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
        var previous2 = IntArray(b.length + 1)
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            var rowMin = current[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var value = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    value = minOf(value, previous2[j - 2] + 1)
                }
                current[j] = value
                if (value < rowMin) rowMin = value
            }
            if (rowMin > limit) return limit + 1
            val recycled = previous2
            previous2 = previous
            previous = current
            current = recycled
        }
        return minOf(previous[b.length], limit + 1)
    }
}

/** One app in the search index; an app in several repositories has one entry per repository. */
internal class SearchEntry(val packageName: String, name: String, summary: String) {
    val name = SearchText(name)
    val summary = SearchText(summary)
    val pkg = SearchText(packageName)
}

/**
 * Ranks [entries] for [query]: the name weighs most, then the summary, then the package name.
 * Returns at most [limit] package names with their rank, best first.
 */
internal fun rankSearch(query: String, entries: List<SearchEntry>, limit: Int): List<Pair<String, Int>> {
    val searchText = SearchText(query)
    if (searchText.compact.isEmpty()) return emptyList()
    val best = HashMap<String, Int>()
    for (entry in entries) {
        val rank = maxOf(
            FuzzyScorer.score(searchText, entry.name) * NAME_WEIGHT,
            FuzzyScorer.score(searchText, entry.summary) * SUMMARY_WEIGHT,
            FuzzyScorer.score(searchText, entry.pkg) * PACKAGE_WEIGHT,
        )
        if (rank > 0 && rank > (best[entry.packageName] ?: 0)) best[entry.packageName] = rank
    }
    return best.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(limit)
        .map { it.key to it.value }
}

private const val NAME_WEIGHT = 10
private const val SUMMARY_WEIGHT = 7
private const val PACKAGE_WEIGHT = 5

/** Shorter queries keep the plain substring search: fuzzy matching would match almost anything. */
internal const val MIN_FUZZY_QUERY_LENGTH = 3

/** Most apps a fuzzy search returns, best first. */
internal const val MAX_FUZZY_MATCHES = 500

/** Only names of this form are written into the search SQL as literals. */
internal val packageNameRegex = Regex("[A-Za-z0-9._]+")

/**
 * The search index of the legacy database, built on the first search (or when the search opens)
 * and dropped whenever the products change. Thread safe: the app lists search in parallel, so the
 * index is built once and each query is ranked once for all of them.
 */
internal object SearchIndex {
    private val lock = Any()
    private val buildLock = Any()
    private val rankLock = Any()
    private var entries: List<SearchEntry>? = null
    private var generation = 0
    private var lastRank: RankResult? = null

    private class RankResult(
        val generation: Int,
        val query: String,
        val matches: List<Pair<String, Int>>,
    )

    fun invalidate() {
        synchronized(lock) {
            generation++
            entries = null
            lastRank = null
        }
    }

    /** Builds the index ahead of the first search, so typing does not wait for it. */
    fun warm(load: () -> List<SearchEntry>) {
        entries(load)
    }

    fun rank(query: String, load: () -> List<SearchEntry>): List<Pair<String, Int>> =
        // The lists ask for the same query at the same time: the first ranks, the others reuse it.
        synchronized(rankLock) {
            val current = synchronized(lock) { generation }
            lastRank?.takeIf { it.generation == current && it.query == query }?.let {
                return it.matches
            }
            val matches = rankSearch(query, entries(load), MAX_FUZZY_MATCHES)
            synchronized(lock) {
                if (generation == current) lastRank = RankResult(current, query, matches)
            }
            matches
        }

    private fun entries(load: () -> List<SearchEntry>): List<SearchEntry> {
        synchronized(lock) { entries?.let { return it } }
        // One build at a time; the others wait for it instead of building their own. Never hold
        // [lock] while reading the database: a writer that holds a transaction calls invalidate().
        synchronized(buildLock) {
            val builtFor = synchronized(lock) {
                entries?.let { return it }
                generation
            }
            val built = load()
            synchronized(lock) {
                // Keep the result only if the products did not change while it was being built.
                if (builtFor == generation && entries == null) entries = built
            }
            return built
        }
    }
}
