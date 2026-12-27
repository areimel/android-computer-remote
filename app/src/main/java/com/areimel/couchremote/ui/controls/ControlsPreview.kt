package com.areimel.couchremote.ui.controls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.areimel.couchremote.skin.ChromeStyle
import com.areimel.couchremote.skin.DpadStyle
import com.areimel.couchremote.skin.KeyStyle
import com.areimel.couchremote.skin.LocalSkinStyle
import com.areimel.couchremote.skin.SkinStyle
import com.areimel.couchremote.skin.TouchpadStyle

// Throwaway styles: they only prove that every look comes from SkinStyle.

private fun previewStyle(
    body: Brush,
    onBody: Color,
    key: KeyStyle,
    ring: Brush,
    ringPressed: Color,
    isDark: Boolean,
) = SkinStyle(
    backdrop = body,
    body = body,
    bodyShape = RoundedCornerShape(32.dp),
    onBody = onBody,
    key = key,
    accentKey = key,
    dpad = DpadStyle(ring, SolidColor(ringPressed), key.content, key, key.border),
    touchpad = TouchpadStyle(key.container, key.shape, key.content),
    keyLabel = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    caption = TextStyle(fontSize = 10.sp),
    chrome = ChromeStyle(Color.Gray, onBody, ringPressed, onBody, isDark),
)

private val Metal = previewStyle(
    body = Brush.verticalGradient(listOf(Color(0xFFE6E7EA), Color(0xFFB9BCC2))),
    onBody = Color(0xFF222326),
    key = KeyStyle(
        container = SolidColor(Color(0xFF1B1C1F)),
        pressedContainer = SolidColor(Color(0xFF3A3C42)),
        content = Color(0xFFF2F2F4),
        shape = CircleShape,
        elevation = 3.dp,
    ),
    ring = SolidColor(Color(0xFF121316)),
    ringPressed = Color(0xFF34363C),
    isDark = false,
)

private val Plum = previewStyle(
    body = SolidColor(Color(0xFF141217)),
    onBody = Color.White,
    key = KeyStyle(
        container = SolidColor(Color(0xFF2E2938)),
        pressedContainer = SolidColor(Color(0xFF4A4259)),
        content = Color.White,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
    ),
    ring = Brush.verticalGradient(listOf(Color(0xFF8A4FD0), Color(0xFF5B2A99))),
    ringPressed = Color(0xFFB583F0),
    isDark = true,
)

@Composable
private fun Sample(style: SkinStyle, shape: DpadShape) {
    CompositionLocalProvider(LocalSkinStyle provides style) {
        Column(
            modifier = Modifier.background(style.body).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DPad(onDirection = {}, onOk = {}, modifier = Modifier.size(220.dp), shape = shape)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RemoteIconButton(Icons.Rounded.Home, "Home", {}, Modifier.size(64.dp))
                RemoteTextButton("Esc", {}, Modifier.size(64.dp))
                RemoteLabeledButton(Icons.Rounded.Tab, "Tab", {}, Modifier.size(64.dp))
                RemoteIconButton(Icons.Rounded.PlayArrow, "Play", {}, enabled = false)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Rocker(
                    onPlus = {}, onMinus = {}, label = "VOL",
                    modifier = Modifier.width(64.dp).height(160.dp),
                    plusDescription = "Volume up", minusDescription = "Volume down",
                )
                Rocker(
                    onPlus = {}, onMinus = {}, vertical = false,
                    modifier = Modifier.width(160.dp).height(56.dp),
                    plusDescription = "Page up", minusDescription = "Page down",
                )
            }
        }
    }
}

@Preview
@Composable
private fun MetalRingPreview() = Sample(Metal, DpadShape.Ring)

@Preview
@Composable
private fun PlumPlusPreview() = Sample(Plum, DpadShape.Plus)
