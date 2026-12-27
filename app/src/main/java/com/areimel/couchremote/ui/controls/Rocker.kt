package com.areimel.couchremote.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.areimel.couchremote.skin.KeyStyle
import com.areimel.couchremote.skin.LocalSkinStyle

/**
 * A pill with two keys, plus on top (or on the right when horizontal). Each half presses and
 * repeats on its own.
 */
@Composable
fun Rocker(
    onPlus: () -> Unit,
    onMinus: () -> Unit,
    modifier: Modifier = Modifier,
    style: KeyStyle = LocalSkinStyle.current.key,
    vertical: Boolean = true,
    label: String? = null,
    plusIcon: ImageVector = Icons.Rounded.Add,
    minusIcon: ImageVector = Icons.Rounded.Remove,
    plusDescription: String,
    minusDescription: String,
) {
    val elevation = style.elevation
    Box(
        modifier = modifier
            // The default size; a size set by the caller wins.
            .size(width = if (vertical) 56.dp else 144.dp, height = if (vertical) 144.dp else 52.dp)
            .then(
                if (elevation.isSpecified) Modifier.shadow(elevation, style.shape, clip = false)
                else Modifier,
            )
            .clip(style.shape)
            .background(style.container)
            .then(style.border?.let { Modifier.border(it, style.shape) } ?: Modifier),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        if (vertical) {
            Column {
                val half = Modifier.weight(1f).fillMaxWidth()
                RockerHalf(plusIcon, plusDescription, onPlus, style, half)
                RockerHalf(minusIcon, minusDescription, onMinus, style, half)
            }
        } else {
            Row {
                val half = Modifier.weight(1f).fillMaxHeight()
                RockerHalf(minusIcon, minusDescription, onMinus, style, half)
                RockerHalf(plusIcon, plusDescription, onPlus, style, half)
            }
        }
        if (label != null) {
            // Takes no touches, so the halves underneath still get them.
            Box(contentAlignment = Alignment.Center) {
                Text(label, style = LocalSkinStyle.current.caption.copy(color = style.content))
            }
        }
    }
}

@Composable
private fun RockerHalf(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    style: KeyStyle,
    modifier: Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale = pressScale(pressed)
    val haptic = rememberKeyHaptic()
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
            .then(if (pressed) Modifier.background(style.pressedContainer) else Modifier)
            .remoteKeyPress(
                repeat = true,
                onPressChange = {
                    pressed = it
                    if (it) haptic()
                },
                onFire = onClick,
            )
            .keySemantics(description, onActivate = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = style.content,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        )
    }
}
