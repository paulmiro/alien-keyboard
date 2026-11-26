package de.paulmiro.alienkeyboard.core.spoiler

import de.paulmiro.alienkeyboard.core.data.Category
import de.paulmiro.alienkeyboard.core.data.Word

/**
 * The single gate for everything that reveals what a glyph means.
 *
 * The game is about deciphering the language, so word IDs, meanings, category names, digit values
 * and English search are spoilers. They are only available when the user opted into spoiler mode.
 * All UI text derived from the word table must go through this class.
 */
class SpoilerPolicy(val enabled: Boolean) {
    val searchAvailable get() = enabled
    val decimalNumbersAvailable get() = enabled
    val numberRowHints get() = enabled

    /** Short English label for a word, or null when spoilers are hidden. */
    fun label(word: Word): String? = if (enabled) word.id else null

    fun meaning(word: Word): String? = if (enabled) word.meaning.ifBlank { null } else null

    fun categoryLabel(category: Category): String? = if (enabled) category.id else null

    /** Accessibility description that doesn't reveal meanings without spoiler mode. */
    fun describe(word: Word, position: Int, total: Int): String =
        if (enabled) word.id else "glyph ${position + 1} of $total"

    companion object {
        val SAFE = SpoilerPolicy(false)
    }
}
