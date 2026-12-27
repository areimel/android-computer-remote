package com.areimel.couchremote.skin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.areimel.couchremote.connection.ShortcutInfo
import com.areimel.couchremote.protocol.MouseButton
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.remote.RemoteScope
import com.areimel.couchremote.ui.controls.DPad
import com.areimel.couchremote.ui.controls.DpadDirection
import com.areimel.couchremote.ui.controls.RemoteButton
import com.areimel.couchremote.ui.controls.RemoteIconButton
import com.areimel.couchremote.ui.controls.RemoteTextButton
import com.areimel.couchremote.ui.controls.Rocker
import com.areimel.couchremote.ui.controls.Touchpad

// Palette: brushed silver, gloss black, and one cool silver-blue.
private val Ink = Color(0xFF141518)
private val Graphite = Color(0xFF1E2025)
private val White = Color(0xFFF4F5F7)
private val SilverBlue = Color(0xFFA9C4E2)
private val Engraved = Color(0xFF3C4047)

private val GlossBlack = Brush.verticalGradient(listOf(Color(0xFF34363C), Color(0xFF17181B), Color(0xFF0E0F11)))
private val PressedBlack = Brush.verticalGradient(listOf(Color(0xFF50535B), Color(0xFF34363D)))
private val EdgeLight = BorderStroke(1.dp, Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x0DFFFFFF))))

private val BlackKey = KeyStyle(GlossBlack, PressedBlack, White, CircleShape, EdgeLight, elevation = 3.dp)

/** A quiet key cut into the aluminium, for the two utility keys between the columns. */
private val SilverKey = KeyStyle(
    container = SolidColor(Color(0x14000000)),
    pressedContainer = SolidColor(Color(0x33000000)),
    content = Engraved,
    shape = CircleShape,
    border = BorderStroke(1.dp, Color(0x2E000000)),
)

private val ShortcutPill = SilverKey.copy(container = SolidColor(Color(0x1F000000)))

private val LargePad = TouchpadStyle(
    surface = Brush.verticalGradient(listOf(Color(0xFF1C1D21), Color(0xFF0F1012))),
    shape = RoundedCornerShape(28.dp),
    hint = Color(0xFF8D95A3),
    border = EdgeLight,
)

/** The disc in the middle of the clickpad: a touch lighter than the rim so it reads as its own surface. */
private val CenterPad = LargePad.copy(
    surface = Brush.verticalGradient(listOf(Color(0xFF232529), Color(0xFF2D3036))),
    shape = CircleShape,
    border = BorderStroke(1.dp, Color(0x40FFFFFF)),
)

private val SlateStyle = SkinStyle(
    backdrop = Brush.verticalGradient(listOf(Color(0xFF202329), Color(0xFF0B0C0E))),
    // Uneven bands across the width read as brushed metal.
    body = Brush.horizontalGradient(
        0.00f to Color(0xFFB4B7BD),
        0.12f to Color(0xFFD9DBDF),
        0.34f to Color(0xFFCDD0D4),
        0.55f to Color(0xFFE3E5E8),
        0.78f to Color(0xFFCBCED3),
        1.00f to Color(0xFFA9ADB3),
    ),
    bodyShape = RoundedCornerShape(36.dp),
    bodyBorder = BorderStroke(
        1.5.dp,
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFF9DA1A8), Color(0xFFE4E6E9))),
    ),
    onBody = Engraved,
    key = BlackKey,
    accentKey = BlackKey.copy(content = SilverBlue),
    dpad = DpadStyle(
        ring = GlossBlack,
        ringPressed = SolidColor(Color(0xFF3C3F46)),
        arrows = Color(0xFFB9BEC7),
        center = BlackKey,
        border = EdgeLight,
    ),
    touchpad = LargePad,
    keyLabel = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Light, fontSize = 17.sp),
    caption = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 11.sp),
    chrome = ChromeStyle(surface = Graphite, onSurface = White, accent = SilverBlue, onAccent = Ink, isDark = true),
)

private const val BODY_WIDTH_FRACTION = 0.68f
private val BodyMaxWidth = 300.dp
private val BodyMargin = 8.dp
private val BodyPadSide = 12.dp
private val BodyPadEnd = 16.dp
private val SectionGap = 12.dp
private val KeyGap = 8.dp
private val ColumnGap = 72.dp
private val UtilityKey = 48.dp
private val ShortcutHeight = 40.dp
private const val MAX_SHORTCUTS = 4
private const val CENTER_FRACTION = 0.48f

val SlateSkin: RemoteSkin = RemoteSkin(
    id = "slate",
    name = "Slate",
    tagline = "Brushed silver, one clickpad, nothing extra",
    style = SlateStyle,
    content = { scope, modifier -> SlateRemote(scope, modifier) },
)

@Composable
private fun SlateRemote(scope: RemoteScope, modifier: Modifier) {
    var bigPad by remember { mutableStateOf(false) }
    val style = LocalSkinStyle.current
    val shortcuts = scope.shortcuts.take(MAX_SHORTCUTS)

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val bodyWidth = min(maxWidth * BODY_WIDTH_FRACTION, BodyMaxWidth)
        val bodyHeight = maxHeight - BodyMargin * 2
        val keySize = (bodyHeight * 0.105f).coerceIn(52.dp, 64.dp)
        val shortcutSpace = if (shortcuts.isEmpty()) 0.dp else ShortcutHeight + SectionGap
        // The clickpad takes the body's width unless the four key rows need the height.
        val padSize = min(
            bodyWidth - BodyPadSide * 2,
            bodyHeight - BodyPadEnd * 2 - SectionGap - keySize * 4 - KeyGap * 3 - shortcutSpace,
        )

        Column(
            modifier = Modifier
                .size(bodyWidth, bodyHeight)
                .shadow(16.dp, style.bodyShape)
                .background(style.body, style.bodyShape)
                .then(style.bodyBorder?.let { Modifier.border(it, style.bodyShape) } ?: Modifier)
                .padding(horizontal = BodyPadSide, vertical = BodyPadEnd),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val toggle = @Composable { PadToggle(bigPad) { bigPad = !bigPad } }
            if (bigPad) {
                BigPadSection(scope, keySize, toggle)
            } else {
                Clickpad(scope, padSize)
                Spacer(Modifier.weight(0.3f))
                Spacer(Modifier.height(SectionGap))
                KeyColumns(scope, keySize, toggle)
                Spacer(Modifier.weight(0.7f))
            }
            if (shortcuts.isNotEmpty()) {
                Spacer(Modifier.height(SectionGap))
                Shortcuts(scope, shortcuts)
            }
        }
    }
}

private val DpadDirection.press: RemoteAction.Press
    get() = when (this) {
        DpadDirection.Up -> RemoteAction.Press.DpadUp
        DpadDirection.Down -> RemoteAction.Press.DpadDown
        DpadDirection.Left -> RemoteAction.Press.DpadLeft
        DpadDirection.Right -> RemoteAction.Press.DpadRight
    }

/** Rim is the D-pad; the disc in the middle is a small touchpad. */
@Composable
private fun Clickpad(scope: RemoteScope, diameter: Dp) {
    DPad(
        onDirection = { scope.send(it.press) },
        onOk = { scope.send(RemoteAction.Press.Ok) },
        modifier = Modifier.size(diameter).shadow(6.dp, CircleShape),
        centerFraction = CENTER_FRACTION,
        center = {
            Touchpad(onAction = scope::send, modifier = Modifier.fillMaxSize(), style = CenterPad, hint = null)
        },
    )
}

/** Two columns of round keys, with the volume pill spanning the middle two rows of the right one. */
@Composable
private fun KeyColumns(scope: RemoteScope, keySize: Dp, toggle: @Composable () -> Unit) {
    val key = Modifier.size(keySize)
    Column(
        modifier = Modifier.width(keySize * 2 + ColumnGap),
        verticalArrangement = Arrangement.spacedBy(KeyGap),
    ) {
        KeyRow(middle = toggle, left = { BackKey(scope, key) }, right = { OkKey(scope, key) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(KeyGap)) {
                RemoteButton(
                    onClick = { scope.send(RemoteAction.Press.PlayPause) },
                    modifier = key,
                    contentDescription = "Play or pause",
                ) {
                    Row {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, Modifier.size(20.dp))
                        Icon(Icons.Rounded.Pause, contentDescription = null, Modifier.size(20.dp))
                    }
                }
                PressKey(scope, RemoteAction.Press.Mute, Icons.AutoMirrored.Rounded.VolumeOff, "Mute", key)
            }
            Rocker(
                onPlus = { scope.send(RemoteAction.Press.VolumeUp) },
                onMinus = { scope.send(RemoteAction.Press.VolumeDown) },
                modifier = Modifier.size(keySize, keySize * 2 + KeyGap),
                plusDescription = "Volume up",
                minusDescription = "Volume down",
            )
        }
        KeyRow(
            left = { PressKey(scope, RemoteAction.Press.Home, Icons.Rounded.Home, "Home", key) },
            middle = {
                PressKey(
                    scope, RemoteAction.Press.Sleep, Icons.Rounded.PowerSettingsNew, "Sleep",
                    Modifier.size(UtilityKey), style = SilverKey, iconSize = 20.dp,
                )
            },
            right = { KeyboardKey(scope, key) },
        )
    }
}

/** The pointer view: a tall touchpad, both mouse buttons, and the keys most needed while pointing. */
@Composable
private fun ColumnScope.BigPadSection(scope: RemoteScope, keySize: Dp, toggle: @Composable () -> Unit) {
    Touchpad(onAction = scope::send, modifier = Modifier.fillMaxWidth().weight(1f))
    Spacer(Modifier.height(KeyGap))
    Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
        val button = Modifier.weight(1f).height(UtilityKey)
        RemoteTextButton("Left", { scope.send(RemoteAction.PointerClick(MouseButton.LEFT)) }, button)
        RemoteTextButton("Right", { scope.send(RemoteAction.PointerClick(MouseButton.RIGHT)) }, button)
    }
    Spacer(Modifier.height(SectionGap))
    val key = Modifier.size(keySize)
    KeyRow(
        left = { BackKey(scope, key) },
        middle = { KeyboardKey(scope, key) },
        right = { OkKey(scope, key) },
    )
    Spacer(Modifier.height(KeyGap))
    toggle()
}

@Composable
private fun KeyRow(
    left: @Composable () -> Unit,
    middle: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        left()
        middle()
        right()
    }
}

/** A round black key that sends one fixed [press]. */
@Composable
private fun PressKey(
    scope: RemoteScope,
    press: RemoteAction.Press,
    icon: ImageVector,
    description: String,
    modifier: Modifier,
    style: KeyStyle = LocalSkinStyle.current.key,
    iconSize: Dp = 24.dp,
) {
    RemoteIconButton(icon, description, { scope.send(press) }, modifier, style, iconSize = iconSize)
}

@Composable
private fun BackKey(scope: RemoteScope, modifier: Modifier) =
    PressKey(scope, RemoteAction.Press.Back, Icons.Rounded.ArrowBackIosNew, "Back", modifier, iconSize = 20.dp)

@Composable
private fun OkKey(scope: RemoteScope, modifier: Modifier) =
    RemoteTextButton("OK", { scope.send(RemoteAction.Press.Ok) }, modifier)

@Composable
private fun KeyboardKey(scope: RemoteScope, modifier: Modifier) =
    RemoteIconButton(Icons.Rounded.Keyboard, "Keyboard", scope::openKeyboard, modifier)

@Composable
private fun PadToggle(bigPad: Boolean, onToggle: () -> Unit) {
    RemoteIconButton(
        icon = if (bigPad) Icons.Rounded.Adjust else Icons.Rounded.Mouse,
        contentDescription = if (bigPad) "Show clickpad" else "Show large touchpad",
        onClick = onToggle,
        modifier = Modifier.size(UtilityKey),
        style = if (bigPad) LocalSkinStyle.current.accentKey else SilverKey,
        iconSize = 20.dp,
    )
}

@Composable
private fun Shortcuts(scope: RemoteScope, shortcuts: List<ShortcutInfo>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shortcuts.forEach { shortcut ->
            RemoteButton(
                onClick = { scope.send(RemoteAction.Shortcut(shortcut.name)) },
                modifier = Modifier.weight(1f).height(ShortcutHeight),
                style = ShortcutPill,
                contentDescription = shortcut.label,
            ) {
                Text(
                    shortcut.label,
                    style = LocalSkinStyle.current.caption,
                    modifier = Modifier.padding(horizontal = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun SlateSmallPreview() = SkinPreview(SlateSkin)

@Preview(widthDp = 412, heightDp = 915)
@Composable
private fun SlateTallPreview() = SkinPreview(SlateSkin)
