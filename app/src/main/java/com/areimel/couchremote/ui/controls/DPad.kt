package com.areimel.couchremote.ui.controls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.skin.DpadStyle
import com.areimel.couchremote.skin.LocalSkinStyle

/**
 * Four directions around a centre. Directions repeat while held. The caller sets the size;
 * the pad stays square. [center] replaces the OK button (and then [onOk] is not used).
 */
@Composable
fun DPad(
    onDirection: (DpadDirection) -> Unit,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
    shape: DpadShape = DpadShape.Ring,
    style: DpadStyle = LocalSkinStyle.current.dpad,
    centerFraction: Float = 0.42f,
    center: (@Composable BoxScope.() -> Unit)? = null,
) {
    var held by remember { mutableStateOf<DpadDirection?>(null) }
    val haptic = rememberKeyHaptic()

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = MinTouchTarget * 3, minHeight = MinTouchTarget * 3)
            .aspectRatio(1f)
            .drawWithCache {
                val side = size.minDimension
                val outline = dpadOutline(shape, side)
                val hole = Path().apply {
                    addOval(Rect(Offset(side / 2f, side / 2f), side * centerFraction / 2f))
                }
                onDrawBehind {
                    drawPath(outline, style.ring)
                    held?.let { drawWedge(it, outline, hole, style) }
                    style.border?.let {
                        drawPath(outline, it.brush, style = Stroke(it.width.toPx()))
                    }
                    drawArrows(side, centerFraction, style)
                }
            }
            .zonedKeyPress(
                repeat = true,
                enabled = true,
                zoneAt = { position, size ->
                    dpadDirectionAt(
                        position.x, position.y, size.width.toFloat(), centerFraction, shape,
                    )
                },
                stillOn = { direction, position, size, slop ->
                    dpadStillHeld(
                        direction, position.x, position.y, size.width.toFloat(),
                        centerFraction, shape, slop,
                    )
                },
                onPressChange = {
                    held = it
                    if (it != null) haptic()
                },
                onFire = onDirection,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Screen readers get one target per direction; these take no touches.
        DpadDirection.entries.forEach { direction ->
            Box(
                Modifier
                    .align(direction.alignment)
                    .fillMaxSize(0.26f)
                    .keySemantics(direction.name) { onDirection(direction) },
            )
        }
        Box(Modifier.fillMaxSize(centerFraction), contentAlignment = Alignment.Center) {
            if (center != null) {
                center()
            } else {
                RemoteButton(
                    onClick = onOk,
                    modifier = Modifier.fillMaxSize(),
                    style = style.center,
                    contentDescription = "OK",
                ) {
                    Text("OK")
                }
            }
        }
    }
}

private val DpadDirection.alignment: Alignment
    get() = when (this) {
        DpadDirection.Up -> Alignment.TopCenter
        DpadDirection.Down -> Alignment.BottomCenter
        DpadDirection.Left -> Alignment.CenterStart
        DpadDirection.Right -> Alignment.CenterEnd
    }

/** Clockwise from Up, in degrees. */
private val DpadDirection.angle: Float
    get() = when (this) {
        DpadDirection.Up -> 0f
        DpadDirection.Right -> 90f
        DpadDirection.Down -> 180f
        DpadDirection.Left -> 270f
    }

private fun dpadOutline(shape: DpadShape, side: Float): Path {
    if (shape == DpadShape.Ring) return Path().apply { addOval(Rect(0f, 0f, side, side)) }
    val arm = side * PLUS_ARM_FRACTION
    val start = (side - arm) / 2f
    val corner = CornerRadius(arm * 0.38f)
    val vertical = Path().apply { addRoundRect(RoundRect(Rect(start, 0f, start + arm, side), corner)) }
    val horizontal = Path().apply { addRoundRect(RoundRect(Rect(0f, start, side, start + arm), corner)) }
    return Path.combine(PathOperation.Union, vertical, horizontal)
}

/** Highlights one quarter of the pad: a wedge of the ring, or one arm of the plus. */
private fun DrawScope.drawWedge(direction: DpadDirection, outline: Path, hole: Path, style: DpadStyle) {
    val side = size.minDimension
    val middle = Offset(side / 2f, side / 2f)
    val wedge = Path().apply {
        // A triangle from the centre out past both diagonals, pointing up before rotation.
        moveTo(middle.x, middle.y)
        lineTo(middle.x - side, middle.y - side)
        lineTo(middle.x + side, middle.y - side)
        close()
    }
    clipPath(hole, clipOp = ClipOp.Difference) {
        clipPath(outline) {
            rotate(direction.angle, middle) {
                // Brush is rotated with the wedge, so a gradient follows the arm.
                drawPath(wedge, style.ringPressed)
            }
        }
    }
}

private fun DrawScope.drawArrows(side: Float, centerFraction: Float, style: DpadStyle) {
    val middle = Offset(side / 2f, side / 2f)
    // Halfway between the centre button and the rim.
    val tipY = middle.y - side * (1f + centerFraction) / 4f - side * 0.015f
    val chevron = Path().apply {
        moveTo(middle.x - side * 0.04f, tipY + side * 0.032f)
        lineTo(middle.x, tipY)
        lineTo(middle.x + side * 0.04f, tipY + side * 0.032f)
    }
    val stroke = Stroke(
        width = maxOf(side * 0.016f, 2.dp.toPx()),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
    DpadDirection.entries.forEach {
        rotate(it.angle, middle) { drawPath(chevron, style.arrows, style = stroke) }
    }
}
