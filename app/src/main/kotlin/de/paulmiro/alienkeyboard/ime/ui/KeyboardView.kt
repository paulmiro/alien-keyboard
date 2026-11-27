package de.paulmiro.alienkeyboard.ime.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import de.paulmiro.alienkeyboard.R
import de.paulmiro.alienkeyboard.core.message.Cell
import de.paulmiro.alienkeyboard.util.guard
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.layout.KeyboardLayout
import de.paulmiro.alienkeyboard.core.message.DisplayCell
import de.paulmiro.alienkeyboard.ime.KeyboardController
import de.paulmiro.alienkeyboard.ime.Screen
import de.paulmiro.alienkeyboard.render.GlyphImage
import de.paulmiro.alienkeyboard.render.Palette
import kotlin.math.ceil

/**
 * Keeps the keys clear of the navigation bar. With gesture navigation the system reports only the
 * height of the gesture handle, but draws its back and keyboard-switch buttons in a taller strip
 * (48dp) at the bottom of the keyboard, so the bottom padding is at least that tall.
 */
@Composable
private fun Modifier.navigationBarPadding(): Modifier {
    val insets = WindowInsets.navigationBars
    val bottom = with(LocalDensity.current) { insets.getBottom(this).toDp() }
    return windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal))
        .padding(bottom = if (bottom > 0.dp) maxOf(bottom, NavButtonsHeight) else 0.dp)
}

private val NavButtonsHeight = 48.dp

/** Sizes shared by all screens, so the keyboard height doesn't jump between them. */
internal data class Metrics(val keyWidth: Dp, val keyHeight: Dp, val areaHeight: Dp, val columns: Int)

@Composable
fun KeyboardView(c: KeyboardController) {
    val haptics = rememberHaptics(c.config.haptics)
    val lexicon = c.lexicon
    val layout = c.layout
    if (lexicon == null || layout == null) {
        if (c.loadError) LoadError(c, haptics)
        return
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .background(Palette.background)
            .navigationBarPadding(),
    ) {
        val columns = c.config.keysPerRow.coerceAtLeast(1)
        val keyWidth = maxWidth / columns
        val keyHeight = (keyWidth * 0.95f).coerceIn(30.dp, 48.dp)
        val mainKeys = layout.page(KeyboardLayout.MAIN)?.keys?.size ?: 0
        val mainRows = ceil(mainKeys / columns.toDouble()).toInt().coerceAtLeast(4)
        val metrics = Metrics(keyWidth, keyHeight, keyHeight * mainRows, columns)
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

/** Shown if the glyph data couldn't be loaded, so the user is never stuck on a blank keyboard. */
@Composable
private fun LoadError(c: KeyboardController, haptics: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Palette.background).navigationBarPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            "The glyph data couldn't be loaded. Details are in the app's error log.",
            style = TextStyle(color = Palette.stroke, fontSize = 14.sp, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(12.dp))
        IconKey(R.drawable.ms_keyboard, "Switch keyboard", haptics, Modifier.width(120.dp).height(48.dp)) { c.showKeyboardPicker() }
    }
}

/** Largest size of one glyph cell in the message preview. */
private val StripCellMax = 48.dp
private val SendWidth = 56.dp
private const val STRIP_MAX_LINES = 3

/**
 * The message being composed, wrapped exactly as it will be sent, plus the send button. It is one
 * line tall and grows with the message (scrolling from [STRIP_MAX_LINES] lines on).
 */
@Composable
private fun ComposeStrip(c: KeyboardController, lexicon: Lexicon, haptics: (Boolean) -> Unit) {
    val lines = c.wrappedLines
    val scroll = rememberScrollState()
    LaunchedEffect(c.cells.size) { guard("scroll preview") { scroll.animateScrollTo(scroll.maxValue) } }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp)) {
        val inner = 8.dp
        val perLine = c.config.lineWidth.coerceAtLeast(1)
        val cell = ((maxWidth - SendWidth - 4.dp - inner * 2) / perLine).coerceIn(12.dp, StripCellMax)
        val height = cell * lines.size.coerceIn(1, STRIP_MAX_LINES) + inner * 2 + 4.dp
        Row(Modifier.fillMaxWidth().height(height)) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp) // matches the send key's inset
                    .clip(KeyShape)
                    .background(Palette.key)
                    .verticalScroll(scroll)
                    .padding(inner)
                    .semantics { contentDescription = "Message, ${c.cells.size} cells" },
            ) {
                Column {
                    for (line in lines) {
                        Row {
                            for (cell0 in line) {
                                val mod = Modifier.size(cell)
                                when (cell0) {
                                    is DisplayCell.Glyph -> GlyphImage(lexicon[cell0.wordId]?.glyph, mod, stroke = 1.8.dp, fill = 0.78f)
                                    DisplayCell.Blank, DisplayCell.Continuation -> Box(
                                        mod.drawBehind {
                                            drawRoundRect(
                                                Palette.faint,
                                                topLeft = Offset(size.width * 0.15f, size.height * 0.15f),
                                                size = Size(size.width * 0.7f, size.height * 0.7f),
                                                cornerRadius = CornerRadius(4.dp.toPx()),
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
            Spacer(Modifier.width(4.dp))
            val enabled = c.cells.any { it is Cell.Glyph }
            IconKey(
                R.drawable.ms_send, "Send as image. Long press: insert as Xingyu text", haptics,
                Modifier.width(SendWidth).fillMaxHeight(),
                background = if (enabled) Palette.accent else Palette.keyControl,
                color = if (enabled) Palette.background else Palette.faint,
                iconSize = 26.dp,
                onLongClick = { c.sendAsText() },
            ) { c.send() }
        }
    }
}

@Composable
private fun ControlRow(c: KeyboardController, haptics: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 2.dp, vertical = 2.dp)) {
        val onMain = c.screen == Screen.Main
        IconKey(if (onMain) R.drawable.ms_numbers else R.drawable.ms_arrow_back, if (onMain) "Numbers" else "Back", haptics,
            Modifier.weight(1.4f).fillMaxHeight(), iconSize = if (onMain) 34.dp else 22.dp) {
            if (onMain) c.show(Screen.Numbers) else c.back()
        }
        if (c.config.spoiler.searchAvailable) {
            IconKey(R.drawable.ms_search, "Search", haptics, Modifier.weight(1.2f).fillMaxHeight()) { c.show(Screen.Search) }
        }
        // Like other keyboards: long-press the space bar to switch keyboards.
        Box(
            Modifier
                .weight(4.5f)
                .fillMaxHeight()
                .padding(2.dp)
                .clip(KeyShape)
                .background(Palette.keyControl)
                .safeClickable("space", haptics, onLongClick = { c.showKeyboardPicker() }) { c.space() }
                .semantics { contentDescription = "Blank cell. Long press: switch keyboard"; role = Role.Button },
        )
        IconKey(R.drawable.ms_keyboard_return, "New line", haptics, Modifier.weight(1.4f).fillMaxHeight()) { c.enter() }
        RepeatKey(R.drawable.ms_backspace, "Backspace", haptics, Modifier.weight(1.4f).fillMaxHeight()) { c.backspace() }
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        KeyGrid(keys.size, m.columns, m.keyHeight) { i, mod ->
            val k = keys[i]
            val word = k.glyph?.let { lexicon[it] }
            val desc = word?.let { c.config.spoiler.describe(it, i, keys.size) } ?: ""
            GlyphKey(word?.glyph, desc, haptics, mod, onLongClick = { c.onKey(k.longPress) }) { c.onKey(k.tap) }
        }
    }
}
