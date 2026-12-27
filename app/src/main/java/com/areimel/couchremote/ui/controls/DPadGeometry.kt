package com.areimel.couchremote.ui.controls

import kotlin.math.abs
import kotlin.math.hypot

enum class DpadDirection { Up, Down, Left, Right }

enum class DpadShape { Ring, Plus }

/** Width of each arm of the plus, as a fraction of the whole D-pad. */
internal const val PLUS_ARM_FRACTION = 0.44f

/**
 * The direction under ([x], [y]) in a square D-pad [size] across, or null on the centre or
 * outside the shape. The four wedges are split along the diagonals. [outerSlop] widens the
 * outside edge.
 */
internal fun dpadDirectionAt(
    x: Float,
    y: Float,
    size: Float,
    centerFraction: Float,
    shape: DpadShape,
    outerSlop: Float = 0f,
): DpadDirection? {
    val half = size / 2f
    val dx = x - half
    val dy = y - half
    val distance = hypot(dx, dy)
    if (distance <= half * centerFraction) return null

    val reach = half + outerSlop
    val inside = when (shape) {
        DpadShape.Ring -> distance <= reach
        DpadShape.Plus -> {
            val armHalf = size * PLUS_ARM_FRACTION / 2f + outerSlop
            (abs(dx) <= armHalf && abs(dy) <= reach) || (abs(dy) <= armHalf && abs(dx) <= reach)
        }
    }
    if (!inside) return null

    return if (abs(dx) > abs(dy)) {
        if (dx > 0) DpadDirection.Right else DpadDirection.Left
    } else {
        if (dy > 0) DpadDirection.Down else DpadDirection.Up
    }
}

/** Whether a finger now at ([x], [y]) still counts as holding [held], allowing [slop] of drift. */
internal fun dpadStillHeld(
    held: DpadDirection,
    x: Float,
    y: Float,
    size: Float,
    centerFraction: Float,
    shape: DpadShape,
    slop: Float,
): Boolean {
    fun isHeld(px: Float, py: Float, outerSlop: Float = 0f) =
        dpadDirectionAt(px, py, size, centerFraction, shape, outerSlop) == held
    // Past the outside edge, or just over the line into a neighbour or the centre.
    return isHeld(x, y, outerSlop = slop) ||
        isHeld(x + slop, y) || isHeld(x - slop, y) || isHeld(x, y + slop) || isHeld(x, y - slop)
}
