package de.paulmiro.alienkeyboard.ime.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import de.paulmiro.alienkeyboard.util.guard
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

/** Click handling for all keys: haptics, and errors are recorded instead of crashing the keyboard. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.safeClickable(
    name: String,
    haptics: (Boolean) -> Unit,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
): Modifier = combinedClickable(
    onClick = { guard("key $name") { haptics(false); onClick() } },
    onLongClick = onLongClick?.let { { guard("long-press $name") { haptics(true); it() } } },
)

/** Haptic feedback that respects the user's setting. */
@Composable
internal fun rememberHaptics(enabled: Boolean): (Boolean) -> Unit {
    val h = LocalHapticFeedback.current
    return remember(enabled, h) {
        { long -> if (enabled) guard("haptics") { h.performHapticFeedback(if (long) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove) } }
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
            .safeClickable(description, haptics, onLongClick, onClick)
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
            .safeClickable(description, haptics, onLongClick, onClick)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = TextStyle(color = color, fontSize = fontSize, textAlign = TextAlign.Center))
    }
}

/** A key showing a Material Symbol. */
@Composable
internal fun IconKey(
    @DrawableRes icon: Int,
    description: String,
    haptics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Palette.keyControl,
    color: Color = Palette.stroke,
    iconSize: Dp = 22.dp,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .padding(2.dp)
            .clip(KeyShape)
            .background(background)
            .safeClickable(description, haptics, onLongClick, onClick)
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, color, Modifier.size(iconSize))
    }
}

/** A Material Symbols icon (vector drawable), tinted. */
@Composable
internal fun Symbol(@DrawableRes icon: Int, color: Color, modifier: Modifier = Modifier) {
    Image(painterResource(icon), contentDescription = null, modifier = modifier, colorFilter = ColorFilter.tint(color))
}

/** A key that fires once on press and then repeats while held (backspace). */
@Composable
internal fun RepeatKey(
    @DrawableRes icon: Int,
    description: String,
    haptics: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onAction: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val action by rememberUpdatedState(onAction)
    val haptic by rememberUpdatedState(haptics)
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
                    guard("key $description") { haptic(false); action() }
                    val job = scope.launch {
                        delay(450)
                        while (true) { guard("repeat $description") { action() }; delay(70) }
                    }
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        job.cancel()
                        pressed = false
                    }
                }
            }
            .semantics { contentDescription = description; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, Palette.stroke, Modifier.size(22.dp))
    }
}

