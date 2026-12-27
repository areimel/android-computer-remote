package com.areimel.couchremote.ui.controls

import com.areimel.couchremote.protocol.MouseButton
import com.areimel.couchremote.remote.RemoteAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchpadGesturesTest {
    private val out = mutableListOf<RemoteAction>()
    private val pad = TouchpadGestureDetector { out += it }

    private val moves get() = out.filterIsInstance<RemoteAction.PointerMove>()
    private val scrolls get() = out.filterIsInstance<RemoteAction.Scroll>()

    private val leftClick = RemoteAction.PointerClick(MouseButton.LEFT)
    private val holdDown = RemoteAction.PointerHold(MouseButton.LEFT, true)
    private val holdUp = RemoteAction.PointerHold(MouseButton.LEFT, false)

    private fun tap(at: Long) {
        pad.onDown(1, 100f, 100f, at)
        pad.onUp(1, 100f, 100f, at + 60)
    }

    /** Moves one finger right in equal steps, 8 ms apart, from (0, 0); returns the lift time. */
    private fun drag(steps: Int, stepDp: Float, start: Long = 0): Long {
        pad.onDown(1, 0f, 0f, start)
        for (i in 1..steps) pad.onMove(1, i * stepDp, 0f, start + i * 8)
        val end = start + steps * 8 + 8
        pad.onUp(1, steps * stepDp, 0f, end)
        return end
    }

    private fun twoFingers(dx: Float, dy: Float, steps: Int = 20) {
        pad.onDown(1, 100f, 200f, 0)
        pad.onDown(2, 160f, 200f, 10)
        for (i in 1..steps) {
            val t = 10L + i * 8
            pad.onMove(1, 100f + dx * i / steps, 200f + dy * i / steps, t)
            pad.onMove(2, 160f + dx * i / steps, 200f + dy * i / steps, t)
        }
        val end = 10L + steps * 8 + 8
        pad.onUp(1, 100f + dx, 200f + dy, end)
        pad.onUp(2, 160f + dx, 200f + dy, end)
    }

    @Test
    fun tapClicksLeft() {
        tap(0)
        assertEquals(listOf<RemoteAction>(leftClick), out)
    }

    @Test
    fun twoTapsClickTwice() {
        tap(0)
        tap(150)
        assertEquals(listOf<RemoteAction>(leftClick, leftClick), out)
    }

    @Test
    fun jitterWithinSlopStillClicksWithoutMoving() {
        pad.onDown(1, 100f, 100f, 0)
        pad.onMove(1, 103f, 102f, 30)
        pad.onUp(1, 102f, 101f, 80)
        assertEquals(listOf<RemoteAction>(leftClick), out)
    }

    @Test
    fun longPressDoesNothing() {
        pad.onDown(1, 100f, 100f, 0)
        pad.onUp(1, 100f, 100f, 900)
        assertTrue(out.isEmpty())
    }

    @Test
    fun slowDragKeepsSubPixelMovement() {
        drag(steps = 1000, stepDp = 0.1f)
        assertTrue(moves.isNotEmpty())
        assertEquals(160f, moves.sumOf { it.dx }.toFloat(), 2f)
        assertTrue(moves.all { it.dx != 0 || it.dy != 0 })
        assertEquals(moves.size, out.size)
    }

    @Test
    fun fastSwipeMovesFurtherThanSlowOne() {
        drag(steps = 250, stepDp = 0.8f)
        val slow = moves.sumOf { it.dx }
        out.clear()
        drag(steps = 10, stepDp = 20f, start = 10_000)
        val fast = moves.sumOf { it.dx }
        assertEquals(320f, slow.toFloat(), 4f)
        assertEquals(800f, fast.toFloat(), 4f)
    }

    @Test
    fun movementIsBatched() {
        pad.onDown(1, 0f, 0f, 0)
        for (i in 1..80) pad.onMove(1, i * 2f, 0f, i.toLong())
        assertTrue("sent ${moves.size} batches in 80 ms", moves.size <= 11)
    }

    @Test
    fun flushSendsTheTrailingBatch() {
        pad.onDown(1, 0f, 0f, 0)
        pad.onMove(1, 10f, 0f, 20)
        pad.onMove(1, 20f, 0f, 22)
        assertEquals(1, moves.size)
        assertTrue(pad.hasPending)
        pad.flush(40)
        assertEquals(2, moves.size)
    }

    @Test
    fun twoFingerTapClicksRight() {
        pad.onDown(1, 100f, 100f, 0)
        pad.onDown(2, 160f, 100f, 20)
        pad.onUp(1, 100f, 100f, 90)
        pad.onUp(2, 160f, 100f, 110)
        assertEquals(listOf<RemoteAction>(RemoteAction.PointerClick(MouseButton.RIGHT)), out)
    }

    @Test
    fun fingersUpScrollsDownWithoutDrift() {
        twoFingers(dx = 25f, dy = -90f)
        assertEquals(out.size, scrolls.size)
        assertEquals(5f, scrolls.sumOf { it.dy }.toFloat(), 1f)
        assertTrue(scrolls.all { it.dx == 0 && it.dy >= 0 })
    }

    @Test
    fun fingersLeftScrollsRight() {
        twoFingers(dx = -90f, dy = 10f)
        assertEquals(out.size, scrolls.size)
        assertEquals(5f, scrolls.sumOf { it.dx }.toFloat(), 1f)
        assertTrue(scrolls.all { it.dy == 0 })
    }

    @Test
    fun tapThenDragHoldsTheButton() {
        tap(0)
        out.clear()
        drag(steps = 20, stepDp = 3f, start = 160)
        // The pointer moves off the tap's spot before the press, so it is not a double click.
        assertTrue(out.first() is RemoteAction.PointerMove)
        assertEquals(holdDown, out[1])
        assertEquals(holdUp, out.last())
        assertEquals(moves.size + 2, out.size)
    }

    @Test
    fun pressLongAfterATapOnlyMoves() {
        tap(0)
        out.clear()
        drag(steps = 20, stepDp = 3f, start = 1000)
        assertEquals(moves.size, out.size)
    }

    @Test
    fun cancelReleasesAHeldButton() {
        tap(0)
        pad.onDown(1, 0f, 0f, 160)
        pad.onMove(1, 30f, 0f, 190)
        out.clear()
        pad.onCancel()
        pad.onCancel()
        pad.onUp(1, 30f, 0f, 200)
        assertEquals(listOf<RemoteAction>(holdUp), out)
    }

    @Test
    fun cancelledPressDoesNotClick() {
        pad.onDown(1, 0f, 0f, 0)
        pad.onCancel()
        assertTrue(out.isEmpty())
    }

    @Test
    fun secondFingerDuringADragReleasesTheButton() {
        tap(0)
        pad.onDown(1, 0f, 0f, 160)
        pad.onMove(1, 30f, 0f, 190)
        out.clear()
        pad.onDown(2, 80f, 0f, 200)
        assertEquals(holdUp, out.last())
        pad.onUp(1, 30f, 0f, 500)
        pad.onUp(2, 80f, 0f, 500)
        assertEquals(1, out.count { it == holdUp })
    }

    @Test
    fun secondFingerMidMoveCausesNoJump() {
        pad.onDown(1, 0f, 0f, 0)
        pad.onMove(1, 40f, 0f, 100)
        out.clear()
        pad.onDown(2, 300f, 300f, 110)
        pad.onMove(1, 41f, 0f, 120)
        pad.onMove(2, 300f, 301f, 120)
        pad.onUp(2, 300f, 301f, 130)
        pad.onMove(1, 80f, 0f, 140)
        pad.onUp(1, 80f, 0f, 150)
        assertTrue(out.toString(), out.isEmpty())
    }

    @Test
    fun thirdFingerIsIgnored() {
        pad.onDown(1, 100f, 100f, 0)
        pad.onDown(2, 160f, 100f, 10)
        pad.onDown(3, 400f, 400f, 20)
        pad.onMove(3, 100f, 0f, 40)
        pad.onUp(1, 100f, 100f, 80)
        pad.onUp(2, 160f, 100f, 90)
        pad.onUp(3, 100f, 0f, 100)
        assertEquals(listOf<RemoteAction>(RemoteAction.PointerClick(MouseButton.RIGHT)), out)
    }
}
