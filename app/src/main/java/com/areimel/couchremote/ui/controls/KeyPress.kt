package com.areimel.couchremote.ui.controls

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val REPEAT_DELAY_MS = 400L
internal const val REPEAT_INTERVAL_MS = 80L

/**
 * Press-and-repeat behaviour shared by every key. A normal key fires when released on the key;
 * sliding off cancels it. A [repeat] key fires on press-down, again after 400 ms and then every
 * 80 ms until the finger lifts or slides off. Each node tracks its own finger, so several keys
 * can be held at once.
 */
fun Modifier.remoteKeyPress(
    repeat: Boolean,
    onPressChange: (Boolean) -> Unit,
    onFire: () -> Unit,
    enabled: Boolean = true,
): Modifier = zonedKeyPress(
    repeat = repeat,
    enabled = enabled,
    zoneAt = { _, _ -> Unit },
    stillOn = { _, position, size, slop ->
        position.x >= -slop && position.y >= -slop &&
            position.x <= size.width + slop && position.y <= size.height + slop
    },
    onPressChange = { onPressChange(it != null) },
    onFire = { onFire() },
)

/**
 * [remoteKeyPress] for one surface holding several keys (the D-pad). [zoneAt] names the key
 * under a new finger, or null to ignore it; [stillOn] says whether the finger is still on it.
 */
internal fun <Z : Any> Modifier.zonedKeyPress(
    repeat: Boolean,
    enabled: Boolean,
    zoneAt: (position: Offset, size: IntSize) -> Z?,
    stillOn: (zone: Z, position: Offset, size: IntSize, slop: Float) -> Boolean,
    onPressChange: (Z?) -> Unit,
    onFire: (Z) -> Unit,
): Modifier = composed {
    val currentZoneAt by rememberUpdatedState(zoneAt)
    val currentStillOn by rememberUpdatedState(stillOn)
    val currentPressChange by rememberUpdatedState(onPressChange)
    val currentFire by rememberUpdatedState(onFire)

    pointerInput(repeat, enabled) {
        if (!enabled) return@pointerInput
        coroutineScope {
            val repeatScope = this
            awaitPointerEventScope {
                while (true) {
                    val (down, zone) = awaitKeyDown { currentZoneAt(it, size) }
                    down.consume()
                    var repeating: Job? = null
                    var released = false
                    try {
                        currentPressChange(zone)
                        if (repeat) {
                            currentFire(zone)
                            repeating = repeatScope.launch {
                                delay(REPEAT_DELAY_MS)
                                while (true) {
                                    currentFire(zone)
                                    delay(REPEAT_INTERVAL_MS)
                                }
                            }
                        }
                        released = awaitRelease(down.id) {
                            currentStillOn(zone, it, size, viewConfiguration.touchSlop)
                        }
                    } finally {
                        repeating?.cancel()
                        currentPressChange(null)
                    }
                    if (released && !repeat) currentFire(zone)
                }
            }
        }
    }
}

private suspend fun <Z : Any> AwaitPointerEventScope.awaitKeyDown(
    zoneAt: (Offset) -> Z?,
): Pair<PointerInputChange, Z> {
    while (true) {
        for (change in awaitPointerEvent().changes) {
            if (!change.changedToDown()) continue
            val zone = zoneAt(change.position) ?: continue
            return change to zone
        }
    }
}

/** True when the finger lifts on the key; false if it slides off or something else takes it. */
private suspend fun AwaitPointerEventScope.awaitRelease(
    id: PointerId,
    stillOn: (Offset) -> Boolean,
): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return false
        if (change.isConsumed || !stillOn(change.position)) return false
        if (change.changedToUpIgnoreConsumed()) {
            change.consume()
            return true
        }
        // A scrolling parent consumes after us, so look again once everyone has had the event.
        val after = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == id }
        if (after?.isConsumed == true) return false
    }
}

/** What a screen reader sees of a key; activating it fires once. */
internal fun Modifier.keySemantics(
    description: String?,
    enabled: Boolean = true,
    onActivate: () -> Unit,
): Modifier = semantics(mergeDescendants = true) {
    role = Role.Button
    if (description != null) contentDescription = description
    if (!enabled) disabled()
    onClick {
        if (enabled) onActivate()
        enabled
    }
}
