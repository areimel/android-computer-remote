package com.areimel.couchremote.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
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

// --- Keys as data ----------------------------------------------------------------------------

/** One key in a row. With an [icon] and no [caption], [label] is only read out, not drawn. */
private class ClassicKeySpec(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val caption: Boolean = false,
    val style: KeyStyle = ClassicDarkKey,
    val weight: Float = 1f,
)

private fun RemoteScope.key(
    label: String,
    action: RemoteAction,
    icon: ImageVector? = null,
    caption: Boolean = false,
    style: KeyStyle = ClassicDarkKey,
) = ClassicKeySpec(label, { send(action) }, icon, caption, style)

@Composable
private fun KeyCap(key: ClassicKeySpec, modifier: Modifier) {
    when {
        key.icon == null -> RemoteButton(key.onClick, modifier, key.style) {
            Text(
                key.label,
                modifier = Modifier.padding(horizontal = 2.dp),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        key.caption -> RemoteLabeledButton(
            key.icon, key.label, key.onClick, modifier, key.style, iconSize = 17.dp,
        )
        else -> RemoteIconButton(key.icon, key.label, key.onClick, modifier, key.style)
    }
}

@Composable
private fun KeyRow(keys: List<ClassicKeySpec>, height: Dp, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.spacedBy(KeySpacing),
    ) {
        keys.forEach { KeyCap(it, Modifier.weight(it.weight).fillMaxHeight()) }
    }
}

// --- Layout ----------------------------------------------------------------------------------

private val KeySpacing = 6.dp
private val MaxBodyWidth = 380.dp
private val MaxBodyHeight = 800.dp
private val BodyMargin = 6.dp
private val PowerSize = 48.dp
private val PreferredDpad = 164.dp
private val SmallestDpad = 144.dp

/** Heights that depend on the screen: rows shrink first, then desktop rows drop away. */
private class ClassicMetrics(
    val keyHeight: Dp,
    val gap: Dp,
    val dpad: Dp,
    val rockerWidth: Dp,
    val deskRows: Int,
)

private fun measure(width: Dp, height: Dp, hasShortcuts: Boolean): ClassicMetrics {
    val key = (height * 0.07f).coerceIn(40.dp, 54.dp)
    val gap = (height * 0.012f).coerceIn(5.dp, 10.dp)
    val rocker = if (width < 330.dp) 48.dp else 56.dp
    // Power row, transport, colours, the keys under the D-pad, and shortcuts if any.
    val rows = if (hasShortcuts) 4 else 3
    val fixed = PowerSize + key * rows + gap * 2 // the last term: body padding
    fun dpadRoom(deskRows: Int): Dp {
        val sections = 4 + (if (hasShortcuts) 1 else 0) + (if (deskRows > 0) 1 else 0)
        val desk = key * deskRows + KeySpacing * (deskRows - 1).coerceAtLeast(0)
        // One gap between each pair of sections, plus one inside the D-pad block.
        return height - fixed - desk - gap * sections
    }
    val deskRows = (3 downTo 1).firstOrNull { dpadRoom(it) >= PreferredDpad } ?: 0
    val widest = width - rocker * 2 - KeySpacing * 2
    val dpad = min(dpadRoom(deskRows), widest).coerceAtLeast(SmallestDpad)
    return ClassicMetrics(key, gap, dpad, rocker, deskRows)
}

@Composable
internal fun ClassicRemote(scope: RemoteScope, modifier: Modifier) {
    val style = LocalSkinStyle.current
    var touchpad by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val bodyWidth = min(maxWidth * 0.94f, MaxBodyWidth)
        val bodyHeight = min(maxHeight - BodyMargin * 2, MaxBodyHeight)
        val side = 10.dp
        val shortcuts = scope.shortcuts.take(4)
        val m = measure(bodyWidth - side * 2, bodyHeight, shortcuts.isNotEmpty())

        Column(
            modifier = Modifier
                .width(bodyWidth)
                .heightIn(max = bodyHeight)
                .fillMaxHeight()
                .clip(style.bodyShape)
                .background(style.body)
                .then(style.bodyBorder?.let { Modifier.border(it, style.bodyShape) } ?: Modifier)
                .padding(horizontal = side, vertical = m.gap),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TopRow(scope, m.keyHeight, touchpad) { touchpad = !touchpad }
            if (shortcuts.isNotEmpty()) ShortcutRow(scope, shortcuts, m.keyHeight)
            MiddleBlock(scope, m, touchpad)
            KeyRow(transportKeys(scope), m.keyHeight)
            KeyRow(colourKeys(scope), m.keyHeight)
            if (m.deskRows > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(KeySpacing)) {
                    deskKeys(scope).take(m.deskRows).forEach { KeyRow(it, m.keyHeight) }
                }
            }
        }
    }
}

@Composable
private fun TopRow(scope: RemoteScope, height: Dp, touchpad: Boolean, onTouchpad: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(PowerSize),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteIconButton(
            icon = Icons.Rounded.PowerSettingsNew,
            contentDescription = "Power: put the PC to sleep",
            onClick = { scope.send(Press.Sleep) },
            modifier = Modifier.size(PowerSize),
            style = ClassicPowerKey,
        )
        Spacer(Modifier.weight(1f))
        val wide = Modifier.width(88.dp).height(height)
        KeyCap(
            ClassicKeySpec("KEYBOARD", scope::openKeyboard, Icons.Rounded.Keyboard, true, ClassicPillKey),
            wide,
        )
        Spacer(Modifier.width(KeySpacing * 2))
        val padStyle = if (touchpad) LocalSkinStyle.current.accentKey else ClassicPillKey
        KeyCap(ClassicKeySpec("TOUCHPAD", onTouchpad, Icons.Rounded.Mouse, true, padStyle), wide)
    }
}

/** The PC's own shortcuts, as small "source" keys. */
@Composable
private fun ShortcutRow(scope: RemoteScope, shortcuts: List<ShortcutInfo>, height: Dp) {
    KeyRow(
        shortcuts.map { scope.key(it.label.uppercase(), RemoteAction.Shortcut(it.name)) },
        height,
    )
}

/** VOL rocker, D-pad or touchpad, PAGE rocker, with a line of keys underneath. */
@Composable
private fun MiddleBlock(scope: RemoteScope, m: ClassicMetrics, touchpad: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(m.dpad + m.gap + m.keyHeight),
        horizontalArrangement = Arrangement.spacedBy(KeySpacing),
    ) {
        RockerColumn(
            m,
            under = scope.key("Mute", Press.Mute, Icons.AutoMirrored.Rounded.VolumeOff),
        ) { rocker ->
            Rocker(
                onPlus = { scope.send(Press.VolumeUp) },
                onMinus = { scope.send(Press.VolumeDown) },
                modifier = rocker,
                style = ClassicPillKey,
                label = "VOL",
                plusDescription = "Volume up",
                minusDescription = "Volume down",
            )
        }

        Column(
            Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (touchpad) {
                Touchpad(
                    onAction = scope::send,
                    modifier = Modifier.fillMaxWidth().height(m.dpad),
                )
            } else {
                DPad(
                    onDirection = { scope.send(it.press) },
                    onOk = { scope.send(Press.Ok) },
                    modifier = Modifier.size(m.dpad),
                    shape = DpadShape.Ring,
                )
            }
            Row(Modifier.fillMaxWidth().height(m.keyHeight)) {
                val corner = Modifier.width(64.dp).fillMaxHeight()
                KeyCap(scope.key("BACK", Press.Back), corner)
                Spacer(Modifier.weight(1f))
                KeyCap(scope.key("MENU", Press.Menu), corner)
            }
        }

        RockerColumn(m, under = scope.key("Home", Press.Home, Icons.Rounded.Home)) { rocker ->
            Rocker(
                onPlus = { scope.send(Press.PageUp) },
                onMinus = { scope.send(Press.PageDown) },
                modifier = rocker,
                style = ClassicPillKey,
                label = "PAGE",
                plusIcon = Icons.Rounded.KeyboardArrowUp,
                minusIcon = Icons.Rounded.KeyboardArrowDown,
                plusDescription = "Page up",
                minusDescription = "Page down",
            )
        }
    }
}

@Composable
private fun RockerColumn(m: ClassicMetrics, under: ClassicKeySpec, rocker: @Composable (Modifier) -> Unit) {
    Column(
        Modifier.width(m.rockerWidth).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(m.gap),
    ) {
        rocker(Modifier.width(m.rockerWidth).weight(1f))
        KeyCap(under, Modifier.fillMaxWidth().height(m.keyHeight))
    }
}

private val DpadDirection.press: Press
    get() = when (this) {
        DpadDirection.Up -> Press.DpadUp
        DpadDirection.Down -> Press.DpadDown
        DpadDirection.Left -> Press.DpadLeft
        DpadDirection.Right -> Press.DpadRight
    }

private fun transportKeys(scope: RemoteScope) = listOf(
    scope.key("Previous", Press.PreviousTrack, Icons.Rounded.SkipPrevious),
    scope.key("Rewind", Press.Rewind, Icons.Rounded.FastRewind),
    scope.key("Play or pause", Press.PlayPause, Icons.Rounded.PlayArrow, style = ClassicLitKey),
    scope.key("Fast forward", Press.FastForward, Icons.Rounded.FastForward),
    scope.key("Next", Press.NextTrack, Icons.Rounded.SkipNext),
)

private fun colourKeys(scope: RemoteScope) = listOf(
    scope.key("CLOSE", Press.CloseWindow, style = ClassicRedKey),
    scope.key("FULL", Press.Fullscreen, style = ClassicGreenKey),
    scope.key("APPS", Press.SwitchApp, style = ClassicYellowKey),
    scope.key("VIEW", Press.Overview, style = ClassicBlueKey),
)

/** Desktop keys where a number pad would be, most useful row first: short screens drop the last. */
private fun deskKeys(scope: RemoteScope) = listOf(
    listOf(
        scope.key("Browser back", Press.BrowserBack, Icons.AutoMirrored.Rounded.ArrowBack),
        scope.key("Browser forward", Press.BrowserForward, Icons.AutoMirrored.Rounded.ArrowForward),
        scope.key("ESC", Press.Escape),
        scope.key("ENTER", Press.Enter),
    ),
    listOf(
        scope.key("TAB", Press.Tab),
        scope.key("SPACE", Press.Space),
        scope.key("BKSP", Press.Backspace),
        scope.key("DEL", Press.Delete),
    ),
    listOf(
        scope.key("RELOAD", Press.Reload),
        scope.key("URL", Press.AddressBar),
        scope.key("CLOSE TAB", Press.CloseTab),
    ),
)
