package com.areimel.couchremote.ui.controls

import com.areimel.couchremote.protocol.MouseButton
import com.areimel.couchremote.remote.RemoteAction
import kotlin.math.abs
import kotlin.math.hypot

/** Feel of the touchpad. Distances are dp, times are milliseconds, speeds are dp per millisecond. */
data class TouchpadGestureConfig(
    /** PC pointer pixels per dp of finger travel, before acceleration. */
    val sensitivity: Float = 1.6f,
    /** Travel a finger may wander and still count as a tap. */
    val slopDp: Float = 6f,
    val tapTimeoutMs: Long = 200,
    val twoFingerTapTimeoutMs: Long = 250,
    /** A press this soon after a tap, if it moves, drags. */
    val tapDragWindowMs: Long = 250,
    /** Shortest gap between two batches of movement or scrolling. */
    val flushIntervalMs: Long = 8,
    val accelStartSpeed: Float = 0.15f,
    val accelFullSpeed: Float = 1.5f,
    val maxGain: Float = 2.5f,
    /** Finger travel for one wheel notch. */
    val notchDp: Float = 18f,
)

/**
 * Turns finger events into pointer, click, drag and scroll [RemoteAction]s. Plain Kotlin, so it
 * is tested on the JVM; positions are in dp and timestamps come from the caller. Not thread safe.
 */
class TouchpadGestureDetector(
    var config: TouchpadGestureConfig = TouchpadGestureConfig(),
    private val emit: (RemoteAction) -> Unit,
) {
    private enum class Phase {
        IDLE,
        /** One finger down that has not left the slop: may still be a tap. */
        PRESS,
        MOVE,
        /** Moving with the left button held. */
        DRAG,
        /** A second finger has landed; stays here until every finger is up. */
        TWO,
    }

    private enum class Axis { HORIZONTAL, VERTICAL }

    private class Finger(val downX: Float, val downY: Float, var timeMs: Long) {
        var x = downX
        var y = downY
    }

    /** Sums fractional deltas and hands out the whole part, keeping the remainder. */
    private class Accumulator {
        private var x = 0f
        private var y = 0f
        val hasWhole get() = abs(x) >= 1f || abs(y) >= 1f

        fun add(dx: Float, dy: Float) {
            x += dx
            y += dy
        }

        fun take(): Pair<Int, Int>? {
            if (!hasWhole) return null
            val whole = x.toInt() to y.toInt()
            x -= whole.first
            y -= whole.second
            return whole
        }

        fun clear() {
            x = 0f
            y = 0f
        }
    }

    /** At most two; further fingers (a resting palm) are never tracked. */
    private val fingers = HashMap<Long, Finger>(2)
    private var phase = Phase.IDLE
    private var startMs = 0L
    private var lastTapUpMs: Long? = null
    private var dragArmed = false
    private var twoFingerTap = false

    private val pointer = Accumulator()
    private val wheel = Accumulator()
    private var scrollAxis: Axis? = null
    private var scrollTravelX = 0f
    private var scrollTravelY = 0f
    private var lastFlushMs: Long? = null

    private val movesPointer get() = phase == Phase.MOVE || phase == Phase.DRAG

    /** True when a batch is waiting for [flush]. */
    val hasPending: Boolean get() = (movesPointer && pointer.hasWhole) || wheel.hasWhole

    fun onDown(pointerId: Long, x: Float, y: Float, timeMs: Long) {
        if (fingers.size >= 2 || pointerId in fingers) return
        if (phase == Phase.IDLE) {
            startMs = timeMs
            dragArmed = lastTapUpMs?.let { timeMs - it <= config.tapDragWindowMs } == true
            lastTapUpMs = null
            pointer.clear()
            wheel.clear()
            phase = Phase.PRESS
        } else {
            startTwoFingers(timeMs)
        }
        fingers[pointerId] = Finger(x, y, timeMs)
    }

    private fun startTwoFingers(timeMs: Long) {
        twoFingerTap = phase == Phase.PRESS && timeMs - startMs <= config.tapTimeoutMs
        // Movement already made is real; send it before leaving one-finger mode.
        flush(timeMs, force = true)
        if (phase == Phase.DRAG) release()
        pointer.clear()
        wheel.clear()
        scrollAxis = null
        scrollTravelX = 0f
        scrollTravelY = 0f
        phase = Phase.TWO
    }

    fun onMove(pointerId: Long, x: Float, y: Float, timeMs: Long) {
        val finger = fingers[pointerId] ?: return
        val dx = x - finger.x
        val dy = y - finger.y
        val elapsed = timeMs - finger.timeMs
        finger.x = x
        finger.y = y
        finger.timeMs = timeMs
        val leftSlop = hypot(x - finger.downX, y - finger.downY) > config.slopDp

        if (phase == Phase.TWO) {
            if (leftSlop) twoFingerTap = false
            // Half of each finger's travel is the travel of the point between them.
            if (fingers.size == 2) scrollBy(dx / 2, dy / 2)
        } else {
            // Buffered while still a possible tap, so nothing is lost if it turns into a move.
            val scale = config.sensitivity * gain(hypot(dx, dy), elapsed)
            pointer.add(dx * scale, dy * scale)
            if (phase == Phase.PRESS && leftSlop) {
                if (dragArmed) {
                    // Move first, then press: the press lands away from the tap's click, so
                    // the desktop does not read click + press as a double-click drag.
                    phase = Phase.MOVE
                    flush(timeMs, force = true)
                    phase = Phase.DRAG
                    emit(RemoteAction.PointerHold(MouseButton.LEFT, down = true))
                } else {
                    phase = Phase.MOVE
                }
            }
        }
        flush(timeMs)
    }

    fun onUp(pointerId: Long, x: Float, y: Float, timeMs: Long) {
        if (pointerId !in fingers) return
        onMove(pointerId, x, y, timeMs)
        fingers.remove(pointerId)
        if (fingers.isNotEmpty()) return

        flush(timeMs, force = true)
        val heldFor = timeMs - startMs
        when (phase) {
            Phase.PRESS -> if (heldFor <= config.tapTimeoutMs) {
                emit(RemoteAction.PointerClick(MouseButton.LEFT))
                lastTapUpMs = timeMs
            }
            Phase.DRAG -> release()
            Phase.TWO -> if (twoFingerTap && heldFor <= config.twoFingerTapTimeoutMs) {
                emit(RemoteAction.PointerClick(MouseButton.RIGHT))
            }
            Phase.MOVE, Phase.IDLE -> Unit
        }
        phase = Phase.IDLE
    }

    /** Drops the gesture without clicking, releasing a held button. Safe to call at any time. */
    fun onCancel() {
        if (phase == Phase.IDLE) return
        if (phase == Phase.DRAG) release()
        fingers.clear()
        pointer.clear()
        wheel.clear()
        phase = Phase.IDLE
    }

    /** Sends the batched movement and scrolling if the last batch is old enough. */
    fun flush(timeMs: Long, force: Boolean = false) {
        val last = lastFlushMs
        if (!force && last != null && timeMs - last < config.flushIntervalMs) return
        val move = if (movesPointer) pointer.take() else null
        val scroll = wheel.take()
        move?.let { (dx, dy) -> emit(RemoteAction.PointerMove(dx, dy)) }
        scroll?.let { (dx, dy) -> emit(RemoteAction.Scroll(dx, dy)) }
        if (move != null || scroll != null) lastFlushMs = timeMs
    }

    private fun release() = emit(RemoteAction.PointerHold(MouseButton.LEFT, down = false))

    /** 1 for slow, precise movement, rising smoothly to [TouchpadGestureConfig.maxGain]. */
    private fun gain(distance: Float, elapsedMs: Long): Float {
        val speed = distance / (if (elapsedMs > 0) elapsedMs else config.flushIntervalMs)
        val t = ((speed - config.accelStartSpeed) / (config.accelFullSpeed - config.accelStartSpeed))
            .coerceIn(0f, 1f)
        return 1f + (config.maxGain - 1f) * t * t * (3f - 2f * t)
    }

    /** Natural direction: fingers up scrolls the page down (+dy), fingers left scrolls right (+dx). */
    private fun scrollBy(dx: Float, dy: Float) {
        var x = dx
        var y = dy
        val axis = scrollAxis ?: run {
            scrollTravelX += dx
            scrollTravelY += dy
            if (hypot(scrollTravelX, scrollTravelY) <= config.slopDp) return
            x = scrollTravelX
            y = scrollTravelY
            val dominant = if (abs(y) >= abs(x)) Axis.VERTICAL else Axis.HORIZONTAL
            scrollAxis = dominant
            dominant
        }
        when (axis) {
            Axis.VERTICAL -> wheel.add(0f, -y / config.notchDp)
            Axis.HORIZONTAL -> wheel.add(-x / config.notchDp, 0f)
        }
    }
}
