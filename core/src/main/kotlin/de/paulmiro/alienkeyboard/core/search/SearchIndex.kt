package de.paulmiro.alienkeyboard.core.search

import de.paulmiro.alienkeyboard.core.data.Word

/**
 * English search over word IDs and meanings. Only usable in spoiler mode: the IDs and meanings
 * are translations.
 */
class SearchIndex(private val words: List<Word>) {
    private class Entry(val word: Word, val id: String, val meaningTokens: List<String>, val meaning: String)

    private val entries = words.map { w ->
        val id = w.id.lowercase()
        val meaning = w.meaning.lowercase()
        Entry(w, id, meaning.split(' ', ';', ',').filter { it.isNotBlank() }, meaning)
    }

    fun query(raw: String, recent: Collection<String> = emptyList(), limit: Int = 60): List<Word> {
        val q = raw.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val recentRank = recent.withIndex().associate { (i, id) -> id to i }
        return entries.mapNotNull { e ->
            val score = when {
                e.id == q -> 0
                e.id.startsWith(q) -> 1
                q in e.meaningTokens -> 2
                e.meaningTokens.any { it.startsWith(q) } -> 3
                q in e.id -> 4
                q in e.meaning -> 5
                else -> return@mapNotNull null
            }
            Triple(e, score, recentRank[e.word.id] ?: Int.MAX_VALUE)
        }.sortedWith(
            compareBy<Triple<Entry, Int, Int>> { it.second }
                .thenBy { it.third }
                .thenBy { it.first.id.length }
                .thenBy { it.first.word.codepoint ?: Int.MAX_VALUE },
        ).take(limit).map { it.first.word }
    }
}
