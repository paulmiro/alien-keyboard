package de.paulmiro.alienkeyboard.ime.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.paulmiro.alienkeyboard.R
import de.paulmiro.alienkeyboard.util.guard
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.data.Word
import de.paulmiro.alienkeyboard.core.layout.KeyboardLayout
import de.paulmiro.alienkeyboard.core.numbers.Base7
import de.paulmiro.alienkeyboard.ime.KeyboardController
import de.paulmiro.alienkeyboard.ime.Screen
import de.paulmiro.alienkeyboard.render.GlyphImage
import de.paulmiro.alienkeyboard.render.Palette

private val labelStyle = TextStyle(color = Palette.dim, fontSize = 9.sp, textAlign = TextAlign.Center)

/** A glyph with its English label in small text below; only used where spoilers are allowed. */
@Composable
private fun LabeledGlyph(word: Word, label: String?, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        GlyphImage(word.glyph, Modifier.weight(1f).fillMaxWidth())
        if (label != null) BasicText(label, style = labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Category panel: the category's glyph first, then all its words in stable order; recents pinned on top. */
@Composable
internal fun CategoryPanel(c: KeyboardController, lexicon: Lexicon, id: String, m: Metrics, haptics: (Boolean) -> Unit) {
    val category = lexicon.category(id) ?: return
    val spoiler = c.config.spoiler
    var preview by remember(id) { mutableStateOf<Word?>(null) }
    val recents = c.categoryRecents.mapNotNull { lexicon[it] }.distinctBy { it.id }.take((m.columns - 2).coerceAtLeast(0))
    val words = remember(category) { category.words.distinctBy { it.id } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(m.keyHeight), verticalAlignment = Alignment.CenterVertically) {
                IconKey(R.drawable.ms_arrow_back, "Back", haptics, Modifier.width(m.keyWidth * 1.5f).fillMaxHeight()) { c.back() }
                GlyphImage(category.glyphWord?.glyph, Modifier.width(m.keyWidth).fillMaxHeight(), color = Palette.accent)
                spoiler.categoryLabel(category)?.let {
                    BasicText(it, Modifier.padding(start = 4.dp), style = TextStyle(color = Palette.dim, fontSize = 13.sp))
                }
                if (recents.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.width(1.dp).fillMaxHeight(0.6f).background(Palette.faint))
                    Spacer(Modifier.width(4.dp))
                    recents.forEachIndexed { i, w ->
                        GlyphKey(w.glyph, spoiler.describe(w, i, recents.size), haptics,
                            Modifier.width(m.keyWidth).fillMaxHeight(), onLongClick = { preview = w }) { c.insert(w.id) }
                    }
                }
            }
            LazyVerticalGrid(GridCells.Fixed(m.columns), Modifier.fillMaxSize()) {
                itemsIndexed(words, key = { _, w -> w.id }) { i, w ->
                    GlyphKey(
                        w.glyph, spoiler.describe(w, i, words.size), haptics,
                        Modifier.height(m.keyHeight),
                        background = if (i == 0) Palette.keyControl else Palette.key,
                        onLongClick = { preview = w },
                    ) { c.insert(w.id) }
                }
            }
        }
        preview?.let { w -> Preview(w, spoiler.label(w), spoiler.meaning(w)) { preview = null } }
    }
}

/** Large view of one glyph; with spoiler mode also its ID and definition. Tap to close. */
@Composable
private fun Preview(word: Word, label: String?, meaning: String?, onDismiss: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Palette.background.copy(alpha = 0.92f)).clickable { guard("close preview") { onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlyphImage(word.glyph, Modifier.size(120.dp), stroke = 2.5.dp, fill = 0.85f)
            if (label != null) BasicText(label, style = TextStyle(color = Palette.stroke, fontSize = 16.sp))
            if (meaning != null) {
                BasicText(meaning, Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    style = TextStyle(color = Palette.dim, fontSize = 12.sp, textAlign = TextAlign.Center))
            }
        }
    }
}

/** Digits 0–6 and digits at places 1–3. Row hints and decimal input only with spoiler mode. */
@Composable
internal fun NumberPage(c: KeyboardController, lexicon: Lexicon, layout: KeyboardLayout, m: Metrics, haptics: (Boolean) -> Unit) {
    val page = layout.page(KeyboardLayout.NUMBERS) ?: return
    val spoiler = c.config.spoiler
    val hints = listOf("0–6", "×7¹", "×7²", "×7³")
    val keyH = (m.keyHeight * 1.15f)
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center) {
        for (row in 0 until (page.keys.size + page.columns - 1) / page.columns) {
            Row(Modifier.fillMaxWidth().height(keyH), verticalAlignment = Alignment.CenterVertically) {
                if (spoiler.numberRowHints) {
                    BasicText(hints.getOrElse(row) { "" }, Modifier.width(36.dp), style = labelStyle.copy(fontSize = 11.sp))
                }
                for (col in 0 until page.columns) {
                    val i = row * page.columns + col
                    val k = page.keys.getOrNull(i)
                    val word = k?.glyph?.let { lexicon[it] }
                    val mod = Modifier.weight(1f).fillMaxHeight()
                    if (k == null || word == null) Spacer(mod) else {
                        GlyphKey(word.glyph, spoiler.describe(word, i, page.keys.size), haptics, mod) { c.onKey(k.tap) }
                    }
                }
            }
        }
        if (spoiler.decimalNumbersAvailable) {
            TextKey("Decimal input", "Decimal input", haptics, Modifier.fillMaxWidth().height(40.dp).padding(top = 4.dp), fontSize = 14.sp) {
                c.show(Screen.Decimal)
            }
        }
    }
}

/** Type a decimal number, insert it as the game's base-7 glyphs (spoiler mode only). */
@Composable
internal fun DecimalPage(c: KeyboardController, lexicon: Lexicon, haptics: (Boolean) -> Unit) {
    val words = c.decimalWords
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(c.decimalInput.ifEmpty { "0–${Base7.MAX_SUPPORTED}" }, Modifier.width(72.dp),
                style = TextStyle(color = if (c.decimalInput.isEmpty()) Palette.faint else Palette.stroke, fontSize = 18.sp))
            Symbol(R.drawable.ms_arrow_forward, Palette.dim, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            when {
                words != null -> words.forEach { GlyphImage(lexicon[it]?.glyph, Modifier.size(36.dp)) }
                c.decimalInput.isNotEmpty() -> BasicText("only 0–${Base7.MAX_SUPPORTED} so far", style = TextStyle(color = Palette.dim, fontSize = 13.sp))
            }
        }
        val rows = listOf("123", "456", "789", "⌫0✓")
        for (r in rows) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                for (ch in r) {
                    val mod = Modifier.weight(1f).fillMaxHeight()
                    when (ch) {
                        '⌫' -> RepeatKey(R.drawable.ms_backspace, "Backspace", haptics, mod) { c.decimalBackspace() }
                        '✓' -> IconKey(R.drawable.ms_check, "Insert number", haptics, mod, background = if (words != null) Palette.accent else Palette.keyControl,
                            color = if (words != null) Palette.background else Palette.faint) { c.decimalConfirm() }
                        else -> TextKey("$ch", "$ch", haptics, mod, background = Palette.key) { c.decimalType(ch) }
                    }
                }
            }
        }
    }
}

/** English search with its own letter keys (spoiler mode only). */
@Composable
internal fun SearchPage(c: KeyboardController, lexicon: Lexicon, haptics: (Boolean) -> Unit) {
    val spoiler = c.config.spoiler
    val results = c.searchResults()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Symbol(R.drawable.ms_search, Palette.dim, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            BasicText(
                c.searchQuery.ifEmpty { "search in English" } + if (c.searchQuery.isNotEmpty()) "▏" else "",
                Modifier.weight(1f),
                style = TextStyle(color = if (c.searchQuery.isEmpty()) Palette.faint else Palette.stroke, fontSize = 16.sp),
                maxLines = 1,
            )
        }
        LazyRow(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp)) {
            items(results.distinctBy { it.id }, key = { it.id }) { w ->
                LabeledGlyph(
                    w, spoiler.label(w),
                    Modifier.width(56.dp).fillMaxHeight().padding(2.dp).clip(KeyShape).background(Palette.key)
                        .clickable { guard("pick search result") { haptics(false); c.pickSearchResult(w.id) } }
                        .padding(2.dp)
                        .semantics { contentDescription = spoiler.describe(w, 0, 1) },
                )
            }
        }
        val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 2.dp)) {
            rows.forEachIndexed { r, letters ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    if (r == 1) Spacer(Modifier.weight(0.5f))
                    if (r == 2) IconKey(if (c.shift) R.drawable.ms_shift_on else R.drawable.ms_shift, "Shift", haptics, Modifier.weight(1.5f).fillMaxHeight(),
                        background = if (c.shift) Palette.keyPressed else Palette.keyControl) { c.toggleShift() }
                    for (ch in letters) {
                        val shown = if (c.shift) ch.uppercaseChar() else ch
                        TextKey("$shown", "$shown", haptics, Modifier.weight(1f).fillMaxHeight(), background = Palette.key, fontSize = 17.sp) {
                            c.searchType(ch)
                        }
                    }
                    if (r == 1) Spacer(Modifier.weight(0.5f))
                    if (r == 2) RepeatKey(R.drawable.ms_backspace, "Backspace", haptics, Modifier.weight(1.5f).fillMaxHeight()) { c.searchBackspace() }
                }
            }
            Row(Modifier.fillMaxWidth().weight(1f)) {
                IconKey(R.drawable.ms_arrow_back, "Back to glyphs", haptics, Modifier.weight(1.5f).fillMaxHeight()) { c.back() }
                TextKey("", "Space", haptics, Modifier.weight(5f).fillMaxHeight()) { c.searchType(' ') }
                IconKey(R.drawable.ms_keyboard_return, "Insert first result", haptics, Modifier.weight(1.5f).fillMaxHeight(),
                    background = if (results.isNotEmpty()) Palette.accent else Palette.keyControl,
                    color = if (results.isNotEmpty()) Palette.background else Palette.faint) { c.pickFirstSearchResult() }
            }
        }
    }
}
