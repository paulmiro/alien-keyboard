package de.paulmiro.alienkeyboard.render

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.paulmiro.alienkeyboard.core.glyph.Glyph
import java.util.WeakHashMap
import kotlin.math.min

private val pathCache = WeakHashMap<Glyph, Path>()

/** The glyph's strokes in normalized coordinates (y up), cached per glyph. */
private fun Glyph.path(): Path = synchronized(pathCache) {
    pathCache.getOrPut(this) {
        Path().apply {
            for (s in strokes) {
                if (s.size < 2) continue
                moveTo(s[0], s[1])
                if (s.size == 2) lineTo(s[0], s[1]) else for (i in 1 until s.size / 2) lineTo(s[2 * i], s[2 * i + 1])
            }
        }
    }
}

/**
 * Draws [glyph] centered at [center], fitted into a square of half-size [half] (px). The stroke
 * keeps [strokeWidth] (px) at every size, as in the game.
 */
fun DrawScope.drawGlyph(glyph: Glyph, center: Offset, half: Float, color: Color, strokeWidth: Float) {
    if (glyph.isEmpty || half <= 0f) return
    val path = glyph.path()
    withTransform({
        translate(center.x, center.y)
        scale(half, -half, pivot = Offset.Zero)
    }) {
        drawPath(path, color, style = Stroke(width = strokeWidth / half, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A glyph filling its box (with [fill] of the shorter side used for the glyph). */
@Composable
fun GlyphImage(
    glyph: Glyph?,
    modifier: Modifier = Modifier,
    color: Color = Palette.stroke,
    stroke: Dp = 1.6.dp,
    fill: Float = 0.72f,
) {
    Canvas(modifier) {
        if (glyph != null) {
            drawGlyph(glyph, center, min(size.width, size.height) * fill / 2f, color, stroke.toPx())
        }
    }
}
