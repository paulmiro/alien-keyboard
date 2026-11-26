package de.paulmiro.alienkeyboard.core.render

import de.paulmiro.alienkeyboard.core.glyph.Glyph

/** SVG output for previews and snapshot tests. Same geometry rules as the Android renderer. */
object Svg {
    /** Path data for [glyph] fitted into a square of [half] around (cx, cy); y is flipped. */
    fun pathData(glyph: Glyph, cx: Float, cy: Float, half: Float): String = buildString {
        for (s in glyph.strokes) {
            if (s.size < 2) continue
            for (i in 0 until s.size / 2) {
                append(if (i == 0) "M" else "L")
                append("%.2f %.2f ".format(cx + s[2 * i] * half, cy - s[2 * i + 1] * half))
            }
            if (s.size == 2) append("l0 0 ")
        }
    }

    fun grid(glyphs: List<Pair<String?, Glyph>>, columns: Int, cell: Float = 64f, stroke: Float = 2.5f): String {
        val rows = (glyphs.size + columns - 1) / columns
        val label = 14f
        val w = columns * cell
        val h = rows * (cell + label)
        return buildString {
            append("""<svg xmlns="http://www.w3.org/2000/svg" width="$w" height="$h" viewBox="0 0 $w $h">""")
            append("""<rect width="100%" height="100%" fill="#111"/>""")
            glyphs.forEachIndexed { i, (name, g) ->
                val x = (i % columns) * cell
                val y = (i / columns) * (cell + label)
                append("""<path d="${pathData(g, x + cell / 2, y + cell / 2, cell * 0.38f)}" fill="none" stroke="#EAD7B0" stroke-width="$stroke" stroke-linecap="round" stroke-linejoin="round"/>""")
                if (name != null) append("""<text x="${x + cell / 2}" y="${y + cell + 10}" font-size="9" fill="#888" text-anchor="middle" font-family="sans-serif">${name.escapeXml()}</text>""")
            }
            append("</svg>")
        }
    }

    private fun String.escapeXml() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
