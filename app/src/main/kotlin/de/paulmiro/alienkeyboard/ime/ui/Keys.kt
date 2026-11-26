package de.paulmiro.alienkeyboard.ime.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.paulmiro.alienkeyboard.core.glyph.Glyph
import de.paulmiro.alienkeyboard.render.GlyphImage
import de.paulmiro.alienkeyboard.render.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val KeyShape = RoundedCornerShape(6.dp)

/** Haptic feedback that respects the user's setting. */
@Composable
internal fun rememberHaptics(enabled: Boolean): (Boolean) -> Unit {
    val h = LocalHapticFeedback.current
    return remember(enabled, h) {
        { long -> if (enabled) h.performHapticFeedback(if (long) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GlyphKey(
    glyph: Glyph?,
    description: String,
    haptics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Palette.key,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .padding(2.dp)
            .clip(KeyShape)
            .background(background)
            .combinedClickable(
                onClick = { haptics(false); onClick() },
                onLongClick = onLongClick?.let { { haptics(true); it() } },
            )
            .semantics { contentDescription = description; role = Role.Button },
    ) {
        GlyphImage(glyph, Modifier.fillMaxSize())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TextKey(
    text: String,
    description: String,
    haptics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Palette.keyControl,
    fontSize: TextUnit = 18.sp,
    color: Color = Palette.stroke,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .padding(2.dp)
            .clip(KeyShape)
            .background(background)
            .combinedClickable(
                onClick = { haptics(false); onClick() },
                onLongClick = onLongClick?.let { { haptics(true); it() } },
            )
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = TextStyle(color = color, fontSize = fontSize, textAlign = TextAlign.Center))
    }
}

/** A key that fires once on press and then repeats while held (backspace). */
@Composable
internal fun RepeatKey(
    text: String,
    description: String,
    haptics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onAction: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val action by rememberUpdatedState(onAction)
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .padding(2.dp)
            .clip(KeyShape)
            .background(if (pressed) Palette.keyPressed else Palette.keyControl)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    pressed = true
                    haptics(false)
                    action()
                    val job = scope.launch {
                        delay(450)
                        while (true) { action(); delay(70) }
                    }
                    waitForUpOrCancellation()
                    job.cancel()
                    pressed = false
                }
            }
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = TextStyle(color = Palette.stroke, fontSize = 18.sp))
    }
}

