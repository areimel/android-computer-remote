package com.areimel.couchremote.ui.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.areimel.couchremote.skin.KeyStyle
import com.areimel.couchremote.skin.LocalSkinStyle

internal val MinTouchTarget = 48.dp

/** 1 at rest, slightly smaller while pressed. Shrinks at once and eases back. */
@Composable
internal fun pressScale(pressed: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (pressed) 0.96f else 1f,
    animationSpec = if (pressed) snap() else tween(durationMillis = 120),
    label = "keyPress",
)

/**
 * One key. Looks come entirely from [style]. With [repeat] it fires on press-down and keeps
 * firing while held; otherwise it fires on release.
 */
@Composable
fun RemoteButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: KeyStyle = LocalSkinStyle.current.key,
    repeat: Boolean = false,
    enabled: Boolean = true,
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale = pressScale(pressed)
    val haptic = rememberKeyHaptic()
    val elevation = style.elevation

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = MinTouchTarget, minHeight = MinTouchTarget)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = if (enabled) 1f else 0.38f
            }
            .then(
                if (elevation.isSpecified) Modifier.shadow(elevation, style.shape, clip = false)
                else Modifier,
            )
            // Clip comes before the press handler so touches outside the shape miss the key.
            .clip(style.shape)
            .background(if (pressed) style.pressedContainer else style.container)
            .then(style.border?.let { Modifier.border(it, style.shape) } ?: Modifier)
            .remoteKeyPress(
                repeat = repeat,
                enabled = enabled,
                onPressChange = {
                    pressed = it
                    if (it) haptic()
                },
                onFire = onClick,
            )
            .keySemantics(contentDescription, enabled, onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides style.content,
            // Colour is cleared so that the key's content colour wins.
            LocalTextStyle provides LocalSkinStyle.current.keyLabel.copy(color = Color.Unspecified),
        ) {
            content()
        }
    }
}

@Composable
fun RemoteIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: KeyStyle = LocalSkinStyle.current.key,
    repeat: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp = 24.dp,
) {
    RemoteButton(onClick, modifier, style, repeat, enabled, contentDescription) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun RemoteTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: KeyStyle = LocalSkinStyle.current.key,
    repeat: Boolean = false,
    enabled: Boolean = true,
) {
    RemoteButton(onClick, modifier, style, repeat, enabled) {
        Text(label, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** An icon with a small caption under it, both inside the key. */
@Composable
fun RemoteLabeledButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: KeyStyle = LocalSkinStyle.current.key,
    repeat: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp = 20.dp,
) {
    RemoteButton(onClick, modifier, style, repeat, enabled) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
            Text(
                label,
                style = LocalSkinStyle.current.caption.copy(color = Color.Unspecified),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
