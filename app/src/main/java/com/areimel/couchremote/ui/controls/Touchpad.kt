package com.areimel.couchremote.ui.controls

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.skin.ChromeStyle
import com.areimel.couchremote.skin.DpadStyle
import com.areimel.couchremote.skin.KeyStyle
import com.areimel.couchremote.skin.LocalSkinStyle
import com.areimel.couchremote.skin.SkinStyle
import com.areimel.couchremote.skin.TouchpadStyle

/** How long a still finger waits before the last partial batch is sent. */
private const val TRAILING_FLUSH_MS = 16L
private val GlowRadius = 40.dp

/**
 * A surface that drives the PC's mouse pointer: drag to move, tap to click, two fingers to
 * right click or scroll, tap then drag to drag. Gesture rules live in [TouchpadGestureDetector].
 * The caller sizes it through [modifier].
 */
@Composable
fun Touchpad(
    onAction: (RemoteAction) -> Unit,
    modifier: Modifier = Modifier,
    style: TouchpadStyle = LocalSkinStyle.current.touchpad,
    hint: String? = "Touchpad",
    sensitivity: Float = 1.6f,
) {
    val currentOnAction by rememberUpdatedState(onAction)
    val haptic by rememberUpdatedState(rememberKeyHaptic())
    val detector = remember {
        TouchpadGestureDetector { action ->
            val pressed = action is RemoteAction.PointerClick ||
                (action is RemoteAction.PointerHold && action.down)
            if (pressed) haptic()
            currentOnAction(action)
        }
    }
    SideEffect { detector.config = detector.config.copy(sensitivity = sensitivity) }
    // A held button must never outlive the pad.
    DisposableEffect(detector) { onDispose { detector.onCancel() } }

    var touches by remember { mutableStateOf(emptyList<Offset>()) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(style.shape)
            .background(style.surface, style.shape)
            .then(style.border?.let { Modifier.border(it, style.shape) } ?: Modifier)
            .semantics { contentDescription = "Touchpad" }
            .drawBehind {
                val radius = GlowRadius.toPx()
                touches.forEach { centre ->
                    val glow = Brush.radialGradient(
                        listOf(style.hint.copy(alpha = 0.35f), style.hint.copy(alpha = 0f)),
                        center = centre,
                        radius = radius,
                    )
                    drawCircle(glow, radius, centre)
                }
            }
            // Edge swipes on the pad must move the pointer, not trigger the system Back gesture.
            .systemGestureExclusion()
            .pointerInput(detector) {
                awaitEachGesture {
                    try {
                        while (true) {
                            val event = if (detector.hasPending) {
                                withTimeoutOrNull(TRAILING_FLUSH_MS) { awaitPointerEvent() }
                            } else {
                                awaitPointerEvent()
                            }
                            if (event == null) {
                                detector.flush(SystemClock.uptimeMillis())
                                continue
                            }
                            // Nothing is below the pad to consume first, so a consumed release
                            // is Compose reporting that the system cancelled the touch.
                            if (event.changes.any { it.changedToUpIgnoreConsumed() && it.isConsumed }) {
                                detector.onCancel()
                                break
                            }
                            for (change in event.changes) {
                                val id = change.id.value
                                val x = change.position.x / density
                                val y = change.position.y / density
                                val time = change.uptimeMillis
                                when {
                                    change.changedToDownIgnoreConsumed() -> detector.onDown(id, x, y, time)
                                    change.changedToUpIgnoreConsumed() -> detector.onUp(id, x, y, time)
                                    change.pressed -> detector.onMove(id, x, y, time)
                                }
                                // Keeps a surrounding scroll or pager from taking the gesture.
                                change.consume()
                            }
                            touches = event.changes.filter { it.pressed }.take(2).map { it.position }
                            if (event.changes.none { it.pressed }) break
                        }
                    } finally {
                        // No-op after a normal finish; releases a drag if the input is torn down.
                        detector.onCancel()
                        touches = emptyList()
                    }
                }
            },
    ) {
        if (hint != null) {
            Text(hint, style = LocalSkinStyle.current.caption, color = style.hint)
        }
    }
}

private val PreviewKey = KeyStyle(
    container = SolidColor(Color.DarkGray),
    pressedContainer = SolidColor(Color.Gray),
    content = Color.White,
    shape = RoundedCornerShape(12.dp),
)

private val PreviewStyle = SkinStyle(
    backdrop = SolidColor(Color.Black),
    body = SolidColor(Color.Black),
    bodyShape = RoundedCornerShape(24.dp),
    onBody = Color.White,
    key = PreviewKey,
    accentKey = PreviewKey,
    dpad = DpadStyle(SolidColor(Color.DarkGray), SolidColor(Color.Gray), Color.White, PreviewKey),
    touchpad = TouchpadStyle(
        surface = SolidColor(Color(0xFF22252B)),
        shape = RoundedCornerShape(24.dp),
        hint = Color(0xFF8A93A3),
        border = BorderStroke(1.dp, Color(0xFF3A404B)),
    ),
    keyLabel = TextStyle.Default,
    caption = TextStyle.Default,
    chrome = ChromeStyle(Color.Black, Color.White, Color.Cyan, Color.Black, isDark = true),
)

@Preview
@Composable
private fun TouchpadPreview() {
    CompositionLocalProvider(LocalSkinStyle provides PreviewStyle) {
        Touchpad(onAction = {}, modifier = Modifier.size(280.dp, 200.dp))
    }
}
