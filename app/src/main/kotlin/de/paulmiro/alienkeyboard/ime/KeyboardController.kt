package de.paulmiro.alienkeyboard.ime

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.layout.KeyAction
import de.paulmiro.alienkeyboard.core.layout.KeyboardLayout
import de.paulmiro.alienkeyboard.core.layout.Layouts
import de.paulmiro.alienkeyboard.core.message.Cell
import de.paulmiro.alienkeyboard.core.message.DisplayCell
import de.paulmiro.alienkeyboard.core.message.Wrapper
import de.paulmiro.alienkeyboard.core.numbers.Base7
import de.paulmiro.alienkeyboard.core.search.SearchIndex
import de.paulmiro.alienkeyboard.core.spoiler.SpoilerPolicy
import de.paulmiro.alienkeyboard.settings.Prefs
import de.paulmiro.alienkeyboard.util.guard

/** What the key area shows. */
sealed interface Screen {
    data object Main : Screen
    data class Category(val id: String) : Screen
    data object Numbers : Screen
    data object Decimal : Screen
    data object Search : Screen
}

/** Settings the keyboard UI reads; refreshed whenever the keyboard is shown. */
data class KeyboardConfig(
    val spoiler: SpoilerPolicy = SpoilerPolicy.SAFE,
    val lineWidth: Int = Prefs.DEFAULT_LINE_WIDTH,
    val keysPerRow: Int = Prefs.DEFAULT_KEYS_PER_ROW,
    val haptics: Boolean = true,
)

/**
 * The keyboard's state: the message being composed, the visible screen and search/number input.
 * Everything that touches the target app goes through [Host].
 */
class KeyboardController(private val prefs: Prefs, private val host: Host) {
    interface Host {
        /** Deletes one character in the target field (used when the message is empty). */
        fun deleteInField()
        /** Sends Enter / the editor action to the target field (used when the message is empty). */
        fun enterInField()
        fun send(cells: List<Cell>, lines: List<List<DisplayCell>>, lexicon: Lexicon)
        fun sendAsText(cells: List<Cell>, lexicon: Lexicon)
        fun showKeyboardPicker()
    }

    var lexicon by mutableStateOf<Lexicon?>(null)
        private set
    var layout by mutableStateOf<KeyboardLayout?>(null)
        private set
    var config by mutableStateOf(KeyboardConfig())
        private set
    var screen by mutableStateOf<Screen>(Screen.Main)
        private set
    val cells = mutableStateListOf<Cell>()

    var searchQuery by mutableStateOf("")
        private set
    var shift by mutableStateOf(false)
        private set
    var decimalInput by mutableStateOf("")
        private set

    private var searchIndex: SearchIndex? = null

    /** True when the glyph data couldn't be loaded; the UI then offers switching keyboards. */
    var loadError by mutableStateOf(false)
        private set

    fun loadFailed() { if (lexicon == null) loadError = true }

    /** Category recents, re-read when a panel opens. */
    var categoryRecents by mutableStateOf<List<String>>(emptyList())
        private set

    fun load(lexicon: Lexicon, config: KeyboardConfig) {
        loadError = false
        if (this.lexicon !== lexicon || layoutId != prefs.layoutId) {
            this.lexicon = lexicon
            layoutId = prefs.layoutId
            layout = guard("build layout", null) { Layouts.byId(layoutId).build(lexicon) }
                ?: guard("build default layout", null) { Layouts.all.first().build(lexicon) }
            searchIndex = null
            cells.removeAll { it is Cell.Glyph && lexicon[it.wordId] == null }
        }
        this.config = config
        // A category can disappear (e.g. fan-made glyphs turned off).
        val open = screen as? Screen.Category
        if (open != null && lexicon.category(open.id) == null) screen = Screen.Main
        // Leaving spoiler mode hides spoiler-only screens and forgets their input.
        if (!config.spoiler.enabled && (screen == Screen.Search || screen == Screen.Decimal)) {
            screen = Screen.Main
            searchQuery = ""
            decimalInput = ""
        }
    }

    private var layoutId: String? = null

    val wrappedLines: List<List<DisplayCell>>
        get() = guard("wrap", listOf(emptyList())) { Wrapper.wrap(cells.toList(), config.lineWidth.coerceAtLeast(1)) }

    // --- keys ---

    fun onKey(action: KeyAction) {
        when (action) {
            is KeyAction.Insert -> insert(action.word)
            is KeyAction.OpenCategory -> openCategory(action.category)
            KeyAction.None -> {}
        }
    }

    fun insert(wordId: String, fromCategory: String? = (screen as? Screen.Category)?.id) {
        if (lexicon?.get(wordId) == null) return
        cells += Cell.Glyph(wordId)
        guard("record use") { prefs.recordUse(wordId, fromCategory) }
    }

    fun openCategory(id: String) {
        if (lexicon?.category(id) == null) return
        categoryRecents = guard("recents", emptyList()) { prefs.recents(id) }.filter { lexicon?.get(it) != null }
        screen = Screen.Category(id)
    }

    fun show(target: Screen) {
        if ((target == Screen.Search && !config.spoiler.searchAvailable) ||
            (target == Screen.Decimal && !config.spoiler.decimalNumbersAvailable)
        ) return
        screen = target
    }

    fun back() {
        screen = when (screen) {
            Screen.Decimal -> Screen.Numbers
            else -> Screen.Main
        }
    }

    fun space() { cells += Cell.Blank }

    fun enter() {
        if (cells.isEmpty()) host.enterInField() else cells += Cell.LineBreak
    }

    fun backspace() {
        if (cells.isEmpty()) host.deleteInField() else cells.removeAt(cells.lastIndex)
    }

    fun clearMessage() = cells.clear()

    fun send() {
        val lex = lexicon ?: return
        if (cells.none { it is Cell.Glyph }) return
        host.send(cells.toList(), wrappedLines, lex)
    }

    fun sendAsText() {
        val lex = lexicon ?: return
        if (cells.none { it is Cell.Glyph }) return
        host.sendAsText(cells.toList(), lex)
    }

    fun onSent() {
        cells.clear()
        screen = Screen.Main
    }

    fun showKeyboardPicker() = host.showKeyboardPicker()

    // --- search (spoiler mode only) ---

    fun searchResults(): List<de.paulmiro.alienkeyboard.core.data.Word> {
        if (!config.spoiler.searchAvailable) return emptyList()
        val lex = lexicon ?: return emptyList()
        return guard("search", emptyList()) {
            val idx = searchIndex ?: SearchIndex(lex.words).also { searchIndex = it }
            idx.query(searchQuery, guard("recents", emptyList()) { prefs.recentAll() })
        }
    }

    fun searchType(c: Char) {
        if (searchQuery.length >= 40) return
        searchQuery += if (shift) c.uppercaseChar() else c
        shift = false
    }

    fun searchBackspace() {
        if (searchQuery.isNotEmpty()) searchQuery = searchQuery.dropLast(1) else backspace()
    }

    fun toggleShift() { shift = !shift }

    fun pickSearchResult(wordId: String) {
        insert(wordId, null)
        searchQuery = ""
    }

    fun pickFirstSearchResult() {
        searchResults().firstOrNull()?.let { pickSearchResult(it.id) }
    }

    // --- decimal numbers (spoiler mode only) ---

    val decimalValue: Long? get() = decimalInput.toLongOrNull()
    val decimalWords: List<String>? get() = decimalValue?.let { v -> guard("base 7", null) { Base7.words(v) } }

    fun decimalType(d: Char) {
        if (d !in '0'..'9') return
        if (decimalInput.length < 6) decimalInput = (decimalInput + d).trimStart('0').ifEmpty { "0" }
    }

    fun decimalBackspace() {
        if (decimalInput.isNotEmpty()) decimalInput = decimalInput.dropLast(1) else backspace()
    }

    fun decimalConfirm() {
        val words = decimalWords ?: return
        words.forEach { insert(it, null) }
        decimalInput = ""
    }
}
