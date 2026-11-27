package de.paulmiro.alienkeyboard.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.message.DisplayCell

/** Renders wrapped message lines to a bitmap in the game look. */
object MessageBitmap {
    private const val CELL = 112f
    private const val GLYPH_HALF = CELL * 0.36f
    private const val STROKE = 5f
    private const val MARGIN = 36f

    /** Upper bound for the image size; very long messages are drawn smaller to stay within it. */
    private const val MAX_PIXELS = 16_000_000f

    fun render(lines: List<List<DisplayCell>>, lexicon: Lexicon): Bitmap {
        val columns = (lines.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
        val rows = lines.size.coerceAtLeast(1)
        val fullW = MARGIN * 2 + columns * CELL
        val fullH = MARGIN * 2 + rows * CELL
        val scale = minOf(1f, kotlin.math.sqrt(MAX_PIXELS / (fullW * fullH)))
        val bmp = Bitmap.createBitmap((fullW * scale).toInt().coerceAtLeast(1), (fullH * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        canvas.drawColor(Palette.BACKGROUND_ARGB)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Palette.STROKE_ARGB
            style = Paint.Style.STROKE
            strokeWidth = STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path()
        lines.forEachIndexed { row, line ->
            line.forEachIndexed { col, cell ->
                if (cell !is DisplayCell.Glyph) return@forEachIndexed
                val glyph = lexicon[cell.wordId]?.glyph ?: return@forEachIndexed
                val cx = MARGIN + col * CELL + CELL / 2
                val cy = MARGIN + row * CELL + CELL / 2
                path.reset()
                for (s in glyph.strokes) {
                    if (s.size < 2) continue
                    path.moveTo(cx + s[0] * GLYPH_HALF, cy - s[1] * GLYPH_HALF)
                    if (s.size == 2) path.lineTo(cx + s[0] * GLYPH_HALF, cy - s[1] * GLYPH_HALF)
                    for (i in 1 until s.size / 2) path.lineTo(cx + s[2 * i] * GLYPH_HALF, cy - s[2 * i + 1] * GLYPH_HALF)
                }
                canvas.drawPath(path, paint)
            }
        }
        return bmp
    }
}
