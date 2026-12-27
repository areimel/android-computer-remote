package com.areimel.couchremote.ui.controls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DPadGeometryTest {
    private fun at(x: Float, y: Float, shape: DpadShape = DpadShape.Ring) =
        dpadDirectionAt(x, y, size = 100f, centerFraction = 0.42f, shape = shape)

    @Test
    fun compassPointsOnBothShapes() {
        DpadShape.entries.forEach { shape ->
            assertEquals(DpadDirection.Up, at(50f, 10f, shape))
            assertEquals(DpadDirection.Down, at(50f, 90f, shape))
            assertEquals(DpadDirection.Left, at(10f, 50f, shape))
            assertEquals(DpadDirection.Right, at(90f, 50f, shape))
        }
    }

    @Test
    fun centreBelongsToTheCentreControl() {
        assertNull(at(50f, 50f))
        assertNull(at(50f, 30f))
        assertEquals(DpadDirection.Up, at(50f, 28f))
    }

    @Test
    fun wedgesSplitOnTheDiagonals() {
        assertEquals(DpadDirection.Right, at(78f, 24f))
        assertEquals(DpadDirection.Up, at(76f, 22f))
    }

    @Test
    fun cornersAreOutside() {
        assertNull(at(5f, 5f))
        assertNull(at(95f, 95f))
        assertNull(at(50f, -1f))
    }

    @Test
    fun plusExcludesTheGapsBetweenArms() {
        assertEquals(DpadDirection.Right, at(78f, 24f, DpadShape.Ring))
        assertNull(at(78f, 24f, DpadShape.Plus))
    }

    @Test
    fun smallDriftKeepsTheKeyHeld() {
        fun held(x: Float, y: Float) =
            dpadStillHeld(DpadDirection.Up, x, y, 100f, 0.42f, DpadShape.Ring, slop = 6f)
        assertTrue(held(50f, -4f))
        assertTrue(held(76f, 25f))
        assertFalse(held(50f, -10f))
        assertFalse(held(90f, 50f))
    }
}
