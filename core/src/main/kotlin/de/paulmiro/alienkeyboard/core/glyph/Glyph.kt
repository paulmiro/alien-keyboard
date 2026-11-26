package de.paulmiro.alienkeyboard.core.glyph

import kotlin.math.abs
import kotlin.math.max

/**
 * A glyph as straight-line polylines. Each stroke is a FloatArray of x,y pairs.
 *
 * Coordinates are normalized to [-1, 1] with y pointing **up** (as in the game data).
 * Renderers flip y and stroke the lines at a constant width, whatever the glyph's size.
 */
class Glyph(val strokes: List<FloatArray>) {
    val isEmpty: Boolean get() = strokes.all { it.isEmpty() }

    companion object {
        val EMPTY = Glyph(emptyList())

        /**
         * Fits raw game coordinates into [-1, 1] the way the Xingyu font does: scaled around the
         * origin by the largest absolute coordinate (at least 0.4, so tiny glyphs don't blow up).
         */
        fun normalize(raw: List<List<Pair<Double, Double>>>): Glyph {
            var m = 0.4
            for (s in raw) for ((x, y) in s) m = max(m, max(abs(x), abs(y)))
            return Glyph(raw.map { s ->
                FloatArray(s.size * 2).also { a ->
                    s.forEachIndexed { i, (x, y) -> a[2 * i] = (x / m).toFloat(); a[2 * i + 1] = (y / m).toFloat() }
                }
            })
        }
    }
}
