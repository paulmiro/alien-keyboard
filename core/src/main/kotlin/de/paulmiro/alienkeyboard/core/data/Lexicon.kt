package de.paulmiro.alienkeyboard.core.data

import de.paulmiro.alienkeyboard.core.glyph.Glyph

/**
 * One word of the alien language.
 *
 * [id] is the game's internal word ID, which is English and therefore a **spoiler**: never show it
 * (or [meaning]) in the UI without going through [de.paulmiro.alienkeyboard.core.spoiler.SpoilerPolicy].
 */
class Word(
    val id: String,
    val codepoint: Int?,
    val categories: List<String>,
    val wordType: String,
    val meaning: String,
    val fanMade: Boolean,
    val glyph: Glyph,
) {
    override fun toString() = "Word($id)"
}

/** A dictionary category (the game's radical-based grouping). Its own glyph is the word with the same [id]. */
class Category(val id: String, val glyphWord: Word?, val words: List<Word>)

class Lexicon(
    val words: List<Word>,
    /** Category IDs in the game's dictionary order. */
    categoryOrder: List<String>,
    /** Xingyu commit the data came from, for the about screen. */
    val sourceVersion: String,
) {
    private val byId: Map<String, Word> = words.associateBy { it.id }
    private val byCodepoint: Map<Int, Word> = words.filter { it.codepoint != null }.associateBy { it.codepoint!! }

    val categories: List<Category> = categoryOrder.map { cat ->
        val own = byId[cat]
        val members = words.filter { cat in it.categories && it !== own }
            .sortedWith(compareBy<Word> { it.codepoint ?: Int.MAX_VALUE }.thenBy { it.id })
        Category(cat, own, listOfNotNull(own) + members)
    }

    private val categoryById = categories.associateBy { it.id }

    operator fun get(id: String): Word? = byId[id]
    fun byCodepoint(cp: Int): Word? = byCodepoint[cp]
    fun category(id: String): Category? = categoryById[id]

    /** A copy without fan-made words (words that are not in the game). */
    fun withoutFanMade(): Lexicon =
        Lexicon(words.filter { !it.fanMade }, categories.map { it.id }, sourceVersion)
}
