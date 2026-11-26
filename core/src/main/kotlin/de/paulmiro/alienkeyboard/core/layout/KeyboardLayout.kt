package de.paulmiro.alienkeyboard.core.layout

import de.paulmiro.alienkeyboard.core.data.Lexicon
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a key does when tapped or long-pressed. */
@Serializable
sealed interface KeyAction {
    @Serializable @SerialName("insert")
    data class Insert(val word: String) : KeyAction

    @Serializable @SerialName("openCategory")
    data class OpenCategory(val category: String) : KeyAction

    @Serializable @SerialName("none")
    data object None : KeyAction
}

/** One key: shows the glyph of [glyph] (a word ID), or nothing for a spacer. */
@Serializable
data class KeyDef(
    val glyph: String?,
    val tap: KeyAction,
    val longPress: KeyAction = KeyAction.None,
) {
    val isSpacer get() = glyph == null
}

@Serializable
data class KeyPage(val id: String, val columns: Int, val keys: List<KeyDef>)

/**
 * A keyboard layout: pages of glyph keys. The control row (space, backspace, send, …) is
 * the same for every layout and not part of it. Layouts are plain data, so new ones can be
 * added (generated from the lexicon or loaded from JSON) without touching the UI.
 */
@Serializable
data class KeyboardLayout(val id: String, val pages: List<KeyPage>) {
    fun page(id: String): KeyPage? = pages.firstOrNull { it.id == id }

    companion object {
        const val MAIN = "main"
        const val NUMBERS = "numbers"
    }
}

/** Something that can produce a layout for a lexicon. Shown in settings under [id]. */
interface LayoutProvider {
    val id: String
    fun build(lexicon: Lexicon): KeyboardLayout
}

/** Number page shared by layouts: digits 0–6, then 1–6 at places 1, 2 and 3. */
object NumberPage {
    fun build(lexicon: Lexicon): KeyPage {
        fun key(id: String) = if (lexicon[id] != null) KeyDef(id, KeyAction.Insert(id)) else KeyDef(null, KeyAction.None)
        val keys = (0..6).map { key("$it") } +
            (1..3).flatMap { place -> (1..6).map { key("${it}e$place") } + KeyDef(null, KeyAction.None) }
        return KeyPage(KeyboardLayout.NUMBERS, 7, keys)
    }
}

/**
 * The game's dictionary categories as keys, in the game's order. Tap opens the category panel,
 * long-press types the category's own glyph. Digit categories live on the number page.
 */
object CategoryLayout : LayoutProvider {
    override val id = "categories"
    private val EXCLUDED = setOf("token") + (0..6).map { "$it" }
    const val COLUMNS = 10

    override fun build(lexicon: Lexicon): KeyboardLayout {
        val keys = lexicon.categories
            .filter { it.id !in EXCLUDED && it.glyphWord != null && it.words.isNotEmpty() }
            .map { KeyDef(it.id, KeyAction.OpenCategory(it.id), KeyAction.Insert(it.id)) }
        return KeyboardLayout(id, listOf(KeyPage(KeyboardLayout.MAIN, COLUMNS, keys), NumberPage.build(lexicon)))
    }
}

object Layouts {
    val all: List<LayoutProvider> = listOf(CategoryLayout)
    fun byId(id: String?): LayoutProvider = all.firstOrNull { it.id == id } ?: CategoryLayout
}
