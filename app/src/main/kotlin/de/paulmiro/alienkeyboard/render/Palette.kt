package de.paulmiro.alienkeyboard.render

import androidx.compose.ui.graphics.Color

/** The game's look: light beige strokes on near-black. */
object Palette {
    const val BACKGROUND_ARGB = 0xFF0E0E0E.toInt()
    const val STROKE_ARGB = 0xFFEAD7B0.toInt()

    val background = Color(BACKGROUND_ARGB)
    val stroke = Color(STROKE_ARGB)
    val key = Color(0xFF1C1C1C)
    val keyPressed = Color(0xFF34302A)
    val keyControl = Color(0xFF262626)
    val accent = Color(0xFFD9B26F)
    val dim = Color(0x99EAD7B0)
    val faint = Color(0x33EAD7B0)
}
