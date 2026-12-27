package com.areimel.couchremote.skin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.areimel.couchremote.connection.ShortcutInfo
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.remote.RemoteAction.Press
import com.areimel.couchremote.remote.RemoteScope
import com.areimel.couchremote.ui.controls.DPad
import com.areimel.couchremote.ui.controls.DpadDirection
import com.areimel.couchremote.ui.controls.DpadShape
import com.areimel.couchremote.ui.controls.RemoteButton
import com.areimel.couchremote.ui.controls.RemoteIconButton
import com.areimel.couchremote.ui.controls.RemoteLabeledButton
import com.areimel.couchremote.ui.controls.Rocker
import com.areimel.couchremote.ui.controls.Touchpad

// Palette and shapes.

private fun shade(top: Long, bottom: Long) = Brush.verticalGradient(listOf(Color(top), Color(bottom)))

private val White = Color(0xFFFFFFFF)
private val Lilac = Color(0xFFCDB8F5)
private val Grape = Color(0xFF8B5CF6)
private val GrapeBrush = shade(0xFF8B4FE6, 0xFF6F2DBD)
private val GrapePressed = shade(0xFFB692FA, 0xFF9A66EC)
private val PowerRed = Color(0xFFFF6B7A)

private val RoundedKey = RoundedCornerShape(20.dp)
private val BodyShape = RoundedCornerShape(42.dp)
private val TagShape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)

private val Rubber = KeyStyle(
    container = shade(0xFF48444F, 0xFF35323B),
    pressedContainer = shade(0xFF26242B, 0xFF302D36),
    content = White,
    shape = RoundedKey,
    border = BorderStroke(1.dp, shade(0x40FFFFFF, 0x00FFFFFF)),
    elevation = 4.dp,
)
private val RoundRubber = Rubber.copy(shape = CircleShape)
private val PowerKey = RoundRubber.copy(content = PowerRed)
private val PurpleKey = Rubber.copy(container = GrapeBrush, pressedContainer = GrapePressed)
private val ActiveRoundKey = PurpleKey.copy(shape = CircleShape)

private fun shortcutKey(top: Long, bottom: Long, pressed: Long) =
    Rubber.copy(container = shade(top, bottom), pressedContainer = SolidColor(Color(pressed)))

private val ShortcutKeys = listOf(
    shortcutKey(0xFFCF2D66, 0xFFA91B4E, 0xFFE55A8A), // berry
    shortcutKey(0xFFD15A0A, 0xFFAD4503, 0xFFEC7D30), // tangerine
    shortcutKey(0xFF0D8A83, 0xFF086B66, 0xFF24AAA2), // teal
    shortcutKey(0xFF345FE0, 0xFF2445B4, 0xFF5C83F2), // royal blue
)

private val Sans = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold)

private val GrapeStyle = SkinStyle(
    backdrop = shade(0xFF2A1238, 0xFF0D0612),
    body = shade(0xFF302E35, 0xFF18171B),
    bodyShape = BodyShape,
    bodyBorder = BorderStroke(1.5.dp, shade(0x55FFFFFF, 0x12FFFFFF)),
    onBody = White,
    key = Rubber,
    accentKey = PurpleKey,
    dpad = DpadStyle(
        ring = GrapeBrush,
        ringPressed = GrapePressed,
        arrows = White,
        center = KeyStyle(
            container = shade(0xFF9D6BF7, 0xFF7B3FD6),
            pressedContainer = GrapePressed,
            content = White,
            shape = CircleShape,
            border = BorderStroke(3.dp, Color(0xFF4A1D87)),
            elevation = 3.dp,
        ),
        border = BorderStroke(1.5.dp, shade(0x66FFFFFF, 0x14FFFFFF)),
    ),
    touchpad = TouchpadStyle(
        surface = shade(0xFF3A2554, 0xFF251737),
        shape = RoundedCornerShape(30.dp),
        hint = Lilac,
        border = BorderStroke(2.dp, Grape),
    ),
    keyLabel = Sans.copy(fontSize = 16.sp),
    caption = Sans.copy(fontSize = 10.sp),
    chrome = ChromeStyle(
        surface = Color(0xFF241932),
        onSurface = Color(0xFFF4EEFB),
        accent = Grape,
        onAccent = White,
        isDark = true,
    ),
)

// Sizes.

private const val BODY_WIDTH_FRACTION = 0.85f
private const val CENTER_FRACTION = 0.4f
private val MaxBodyWidth = 340.dp
private val MaxBodyHeight = 720.dp
private val BodyMargin = 8.dp
private val PadH = 15.dp
private val PadV = 14.dp
private val MinGap = 8.dp
private val VolumeWidth = 58.dp
private val MuteHeight = 52.dp
private val MinDpad = 160.dp
private val ComfortableDpad = 172.dp
private val MaxDpad = 248.dp
private val TagWidth = 10.dp
private val TagHeight = 34.dp

val GrapeSkin: RemoteSkin = RemoteSkin(
    id = "grape",
    name = "Grape",
    tagline = "Chunky, friendly, big purple pad",
    style = GrapeStyle,
    content = { scope, modifier -> GrapeRemote(scope, modifier) },
)

@Composable
private fun GrapeRemote(scope: RemoteScope, modifier: Modifier) {
    var touchpadOn by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val bodyWidth = min(maxWidth * BODY_WIDTH_FRACTION, MaxBodyWidth)
        val bodyHeight = min(maxHeight - BodyMargin * 2, MaxBodyHeight)
        val inner = bodyHeight - PadV * 2
        val key = when {
            inner >= 620.dp -> 64.dp
            inner >= 540.dp -> 58.dp
            else -> 52.dp
        }
        val shortcuts = scope.shortcuts.take(ShortcutKeys.size)

        // What is left for the D-pad when the shortcuts take [rows] rows.
        fun dpadRoom(rows: Int) =
            inner - key * 3 - (key * rows + MinGap * (rows - 1).coerceAtLeast(0)) -
                MinGap * if (rows == 0) 3 else 4

        // Short screens: all shortcuts go into one row before the D-pad gets too small.
        val gridRows = (shortcuts.size + 1) / 2
        val singleRow = dpadRoom(gridRows) < ComfortableDpad
        val rows = if (singleRow) minOf(gridRows, 1) else gridRows
        val widthRoom = bodyWidth - PadH * 2 - VolumeWidth - MinGap
        val side = min(dpadRoom(rows), widthRoom).coerceIn(MinDpad, MaxDpad)

        Box(Modifier.size(bodyWidth, bodyHeight)) {
            FabricTag(Modifier.align(BiasAlignment(1f, 0.25f)).offset(x = TagWidth - 2.dp))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GrapeStyle.body, BodyShape)
                    .then(GrapeStyle.bodyBorder?.let { Modifier.border(it, BodyShape) } ?: Modifier)
                    .padding(horizontal = PadH, vertical = PadV),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                TopRow(scope, key)
                DpadArea(scope, side, touchpadOn)
                UtilityRow(scope, key, touchpadOn, onToggleTouchpad = { touchpadOn = !touchpadOn })
                TransportRow(scope, key)
                if (rows > 0) Shortcuts(scope, shortcuts, key, singleRow)
            }
        }
    }
}

/** The purely decorative loop of fabric poking out of the body's side. */
@Composable
private fun FabricTag(modifier: Modifier) {
    Box(modifier.size(TagWidth, TagHeight).background(GrapeBrush, TagShape))
}

@Composable
private fun TopRow(scope: RemoteScope, key: Dp) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        val wide = Modifier.weight(1f).height(key)
        RemoteIconButton(
            Icons.AutoMirrored.Rounded.ArrowBack, "Back", { scope.send(Press.Back) }, wide,
            iconSize = 28.dp,
        )
        RemoteIconButton(
            Icons.Rounded.PowerSettingsNew, "Sleep", { scope.send(Press.Sleep) },
            Modifier.size(key), style = PowerKey,
        )
        RemoteIconButton(Icons.Rounded.Home, "Home", { scope.send(Press.Home) }, wide, iconSize = 28.dp)
    }
}

/** The D-pad (or the touchpad in its place) with volume and mute beside it. */
@Composable
private fun DpadArea(scope: RemoteScope, side: Dp, touchpadOn: Boolean) {
    Row(Modifier.fillMaxWidth().height(side), Arrangement.spacedBy(MinGap)) {
        Box(Modifier.weight(1f).height(side), contentAlignment = Alignment.Center) {
            if (touchpadOn) {
                Touchpad(
                    onAction = scope::send,
                    modifier = Modifier.fillMaxSize(),
                    hint = "Touchpad · tap to click",
                )
            } else {
                DPad(
                    onDirection = { scope.send(it.press) },
                    onOk = { scope.send(Press.Ok) },
                    modifier = Modifier.size(side),
                    shape = DpadShape.Plus,
                    centerFraction = CENTER_FRACTION,
                )
            }
        }
        Column(Modifier.width(VolumeWidth).height(side), Arrangement.spacedBy(MinGap)) {
            Rocker(
                onPlus = { scope.send(Press.VolumeUp) },
                onMinus = { scope.send(Press.VolumeDown) },
                modifier = Modifier.width(VolumeWidth).weight(1f),
                label = "VOL",
                plusDescription = "Volume up",
                minusDescription = "Volume down",
            )
            RemoteIconButton(
                Icons.AutoMirrored.Rounded.VolumeOff, "Mute", { scope.send(Press.Mute) },
                Modifier.width(VolumeWidth).height(MuteHeight),
            )
        }
    }
}

private val DpadDirection.press: Press
    get() = when (this) {
        DpadDirection.Up -> Press.DpadUp
        DpadDirection.Down -> Press.DpadDown
        DpadDirection.Left -> Press.DpadLeft
        DpadDirection.Right -> Press.DpadRight
    }

@Composable
private fun UtilityRow(scope: RemoteScope, key: Dp, touchpadOn: Boolean, onToggleTouchpad: () -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
        val round = Modifier.size(key)
        RemoteLabeledButton(
            icon = if (touchpadOn) Icons.Rounded.Gamepad else Icons.Rounded.TouchApp,
            label = if (touchpadOn) "Arrows" else "Mouse",
            onClick = onToggleTouchpad,
            modifier = round,
            style = if (touchpadOn) ActiveRoundKey else RoundRubber,
        )
        RemoteLabeledButton(Icons.Rounded.Keyboard, "Type", scope::openKeyboard, round, RoundRubber)
        RemoteLabeledButton(Icons.Rounded.Menu, "Menu", { scope.send(Press.Menu) }, round, RoundRubber)
        RemoteLabeledButton(
            Icons.Rounded.Fullscreen, "Full", { scope.send(Press.Fullscreen) }, round, RoundRubber,
        )
    }
}

@Composable
private fun TransportRow(scope: RemoteScope, key: Dp) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        val side = Modifier.weight(1f).height(key)
        RemoteIconButton(
            Icons.Rounded.FastRewind, "Rewind", { scope.send(Press.Rewind) }, side, iconSize = 30.dp,
        )
        RemoteButton(
            onClick = { scope.send(Press.PlayPause) },
            modifier = Modifier.weight(1.3f).height(key),
            style = PurpleKey,
            contentDescription = "Play or pause",
        ) {
            Row {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(30.dp))
                Icon(Icons.Rounded.Pause, null, Modifier.size(30.dp))
            }
        }
        RemoteIconButton(
            Icons.Rounded.FastForward, "Fast forward", { scope.send(Press.FastForward) }, side,
            iconSize = 30.dp,
        )
    }
}

/** A grid two wide, or one row on short screens. An odd one out takes a full row. */
@Composable
private fun Shortcuts(scope: RemoteScope, shortcuts: List<ShortcutInfo>, key: Dp, singleRow: Boolean) {
    val perRow = if (singleRow) shortcuts.size else 2
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(MinGap)) {
        shortcuts.withIndex().chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(MinGap)) {
                row.forEach { (index, shortcut) ->
                    RemoteButton(
                        onClick = { scope.send(RemoteAction.Shortcut(shortcut.name)) },
                        modifier = Modifier.weight(1f).height(key),
                        style = ShortcutKeys[index],
                    ) {
                        Text(
                            shortcut.label,
                            modifier = Modifier.padding(horizontal = 6.dp),
                            fontSize = if (singleRow && perRow > 2) 12.sp else 16.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun GrapeSmallPreview() = SkinPreview(GrapeSkin)

@Preview(widthDp = 412, heightDp = 915)
@Composable
private fun GrapeTallPreview() = SkinPreview(GrapeSkin)
