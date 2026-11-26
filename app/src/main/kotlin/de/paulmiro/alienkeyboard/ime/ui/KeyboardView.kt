package de.paulmiro.alienkeyboard.ime.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.layout.KeyboardLayout
import de.paulmiro.alienkeyboard.core.message.DisplayCell
import de.paulmiro.alienkeyboard.ime.KeyboardController
import de.paulmiro.alienkeyboard.ime.Screen
import de.paulmiro.alienkeyboard.render.GlyphImage
import de.paulmiro.alienkeyboard.render.Palette
import kotlin.math.ceil

/** Sizes shared by all screens, so the keyboard height doesn't jump between them. */
internal data class Metrics(val keyWidth: Dp, val keyHeight: Dp, val areaHeight: Dp, val columns: Int)

@Composable
fun KeyboardView(c: KeyboardController) {
    val lexicon = c.lexicon ?: return
    val layout = c.layout ?: return
    val haptics = rememberHaptics(c.config.haptics)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .background(Palette.background)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        val columns = c.config.keysPerRow
        val keyWidth = maxWidth / columns
        val keyHeight = (keyWidth * 0.95f).coerceIn(30.dp, 48.dp)
        val mainKeys = layout.page(KeyboardLayout.MAIN)?.keys?.size ?: 0
        val mainRows = ceil(mainKeys / columns.toDouble()).toInt().coerceAtLeast(4)
        val metrics = Metrics(keyWidth, keyHeight, max(keyHeight * mainRows, 232.dp), columns)
        Column(Modifier.fillMaxWidth()) {
            ComposeStrip(c, lexicon, haptics)
            Box(Modifier.fillMaxWidth().height(if (c.screen == Screen.Search) metrics.areaHeight + 48.dp else metrics.areaHeight)) {
                when (val s = c.screen) {
                    Screen.Main -> MainPage(c, lexicon, layout, metrics, haptics)
                    is Screen.Category -> CategoryPanel(c, lexicon, s.id, metrics, haptics)
                    Screen.Numbers -> NumberPage(c, lexicon, layout, metrics, haptics)
                    Screen.Decimal -> DecimalPage(c, lexicon, haptics)
                    Screen.Search -> SearchPage(c, lexicon, haptics)
                }
            }
            if (c.screen != Screen.Search) ControlRow(c, haptics)
        }
    }
}

private val StripCell = 24.dp

/** The message being composed, wrapped exactly as it will be sent, plus the send button. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComposeStrip(c: KeyboardController, lexicon: Lexicon, haptics: (Boolean) -> Unit) {
    val lines = c.wrappedLines
    val scroll = rememberScrollState()
    LaunchedEffect(c.cells.size) { scroll.animateScrollTo(scroll.maxValue) }
    Row(
        Modifier
            .fillMaxWidth()
            .height(StripCell * 3 + 12.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(KeyShape)
                .background(Palette.key)
                .verticalScroll(scroll)
                .padding(4.dp)
                .semantics { contentDescription = "Message, ${c.cells.size} cells" },
        ) {
            if (c.cells.isEmpty()) {
                BasicText("…", Modifier.padding(4.dp), style = TextStyle(color = Palette.faint, fontSize = 16.sp))
            }
            Column {
                for (line in lines) {
                    Row {
                        for (cell in line) {
                            val mod = Modifier.size(StripCell)
                            when (cell) {
                                is DisplayCell.Glyph -> GlyphImage(lexicon[cell.wordId]?.glyph, mod, stroke = 1.3.dp, fill = 0.78f)
                                DisplayCell.Blank, DisplayCell.Continuation -> Box(
                                    mod.drawBehind {
                                        drawRoundRect(
                                            Palette.faint,
                                            topLeft = Offset(size.width * 0.15f, size.height * 0.15f),
                                            size = Size(size.width * 0.7f, size.height * 0.7f),
                                            cornerRadius = CornerRadius(3.dp.toPx()),
                                            style = Stroke(1.dp.toPx()),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        val enabled = c.cells.isNotEmpty()
        Box(
            Modifier
                .width(64.dp)
                .fillMaxHeight()
                .clip(KeyShape)
                .background(if (enabled) Palette.accent else Palette.keyControl)
                .combinedClickable(
                    onClick = { haptics(false); c.send() },
                    onLongClick = { haptics(true); c.sendAsText() },
                )
                .semantics { contentDescription = "Send as image. Long press: insert as Xingyu text" },
            contentAlignment = Alignment.Center,
        ) {
            BasicText("➤", style = TextStyle(color = if (enabled) Palette.background else Palette.faint, fontSize = 26.sp))
        }
    }
}

@Composable
private fun ControlRow(c: KeyboardController, haptics: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 2.dp, vertical = 2.dp)) {
        TextKey("🌐", "Switch keyboard", haptics, Modifier.weight(1f).fillMaxHeight(), fontSize = 16.sp,
            onLongClick = { c.showKeyboardPicker() }) { c.switchKeyboard() }
        val onMain = c.screen == Screen.Main
        TextKey(if (onMain) "123" else "◀", if (onMain) "Numbers" else "Back", haptics, Modifier.weight(1.2f).fillMaxHeight(), fontSize = 15.sp) {
            if (onMain) c.show(Screen.Numbers) else c.back()
        }
        if (c.config.spoiler.searchAvailable) {
            TextKey("🔍", "Search", haptics, Modifier.weight(1f).fillMaxHeight(), fontSize = 16.sp) { c.show(Screen.Search) }
        }
        TextKey("␣", "Blank cell", haptics, Modifier.weight(3.5f).fillMaxHeight()) { c.space() }
        TextKey("↵", "New line", haptics, Modifier.weight(1.2f).fillMaxHeight()) { c.enter() }
        RepeatKey("⌫", "Backspace", haptics, Modifier.weight(1.4f).fillMaxHeight()) { c.backspace() }
    }
}

/** Lays out [count] keys in rows of [columns] with fixed-size cells. */
@Composable
internal fun KeyGrid(count: Int, columns: Int, keyHeight: Dp, modifier: Modifier = Modifier, key: @Composable (Int, Modifier) -> Unit) {
    Column(modifier) {
        for (row in 0 until ceil(count / columns.toDouble()).toInt()) {
            Row(Modifier.fillMaxWidth().height(keyHeight)) {
                for (col in 0 until columns) {
                    val i = row * columns + col
                    val m = Modifier.weight(1f).fillMaxHeight()
                    if (i < count) key(i, m) else Spacer(m)
                }
            }
        }
    }
}

@Composable
private fun MainPage(c: KeyboardController, lexicon: Lexicon, layout: KeyboardLayout, m: Metrics, haptics: (Boolean) -> Unit) {
    val keys = layout.page(KeyboardLayout.MAIN)?.keys.orEmpty()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        KeyGrid(keys.size, m.columns, m.keyHeight) { i, mod ->
            val k = keys[i]
            val word = k.glyph?.let { lexicon[it] }
            val desc = word?.let { c.config.spoiler.describe(it, i, keys.size) } ?: ""
            GlyphKey(word?.glyph, desc, haptics, mod, onLongClick = { c.onKey(k.longPress) }) { c.onKey(k.tap) }
        }
    }
}
