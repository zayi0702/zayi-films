package id.zayi.films.data

import java.text.Normalizer

/**
 * Typo-tolerant match for on-device search (queue #6).
 * Same rules as the Reader app local search and the server
 * `zayi_core::typo` module: one wrong, missing, extra, or
 * swapped letter in a word of four letters or more; two in
 * a word of seven letters or more. Every search word must
 * match. Callers run exact search first and use this only
 * when exact search finds nothing.
 */
fun typoMatches(query: String, haystack: String): Boolean {
    val queryTokens = searchTokens(query)
    if (queryTokens.isEmpty()) return false
    val hayTokens = searchTokens(haystack)
    return queryTokens.all { token ->
        hayTokens.any { word -> tokenScore(token, word) > 0 }
    }
}

private fun searchTokens(text: String): List<String> =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .split(Regex("[^a-z0-9]+"))
        .filter { it.isNotEmpty() }

private fun tokenScore(query: String, word: String): Int = when {
    query == word -> 100
    query.length >= 3 && word.startsWith(query) -> 82
    query.length >= 4 && word.contains(query) -> 64
    query.length >= 7 && editDistance(query, word, 2) <= 2 -> 48
    query.length >= 4 && editDistance(query, word, 1) <= 1 -> 58
    else -> 0
}

/** Letter distance with one swap counted as one step. */
private fun editDistance(a: String, b: String, max: Int): Int {
    if (kotlin.math.abs(a.length - b.length) > max) return max + 1
    var prevPrev = IntArray(b.length + 1)
    var prev = IntArray(b.length + 1) { it }
    var cur = IntArray(b.length + 1)
    for (i in 1..a.length) {
        cur[0] = i
        var rowMin = cur[0]
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var best = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                best = minOf(best, prevPrev[j - 2] + 1)
            }
            cur[j] = best
            if (best < rowMin) rowMin = best
        }
        if (rowMin > max) return max + 1
        val swap = prevPrev
        prevPrev = prev
        prev = cur
        cur = swap
    }
    return prev[b.length]
}
