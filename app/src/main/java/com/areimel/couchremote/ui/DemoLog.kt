package com.areimel.couchremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.protocol.PressAction
import com.areimel.couchremote.protocol.RemoteCommand
import com.areimel.couchremote.skin.LocalSkinStyle

private const val SHOWN = 3

/** A command in readable form. Typed text is only counted, never shown: it may be a password. */
internal fun describeCommand(command: RemoteCommand): String = when (command) {
    is RemoteCommand.KeyPress ->
        if (command.action == PressAction.TAP) "key ${command.key}"
        else "key ${command.key} ${command.action.wire}"
    is RemoteCommand.Combo -> "combo ${command.keys.joinToString("+")}"
    is RemoteCommand.Text ->
        "text (${command.value.length} ${if (command.value.length == 1) "char" else "chars"})"
    is RemoteCommand.Move -> "move ${command.dx},${command.dy}"
    is RemoteCommand.Button -> "button ${command.button.wire} ${command.action.wire}"
    is RemoteCommand.Scroll -> "scroll ${command.dx},${command.dy}"
    is RemoteCommand.Shortcut -> "shortcut ${command.name}"
    is RemoteCommand.Power -> "power ${command.action.wire}"
}

/** The last few commands, newest first so truncation only ever hides old ones. */
internal fun describeRecent(sent: List<RemoteCommand>): String =
    if (sent.isEmpty()) "Press a button to see what it sends"
    else sent.takeLast(SHOWN).asReversed().joinToString("   ·   ", transform = ::describeCommand)

@Composable
internal fun DemoLogStrip(sent: List<RemoteCommand>, modifier: Modifier = Modifier) {
    val style = LocalSkinStyle.current
    Text(
        describeRecent(sent),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .background(style.chrome.surface.copy(alpha = 0.88f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        style = style.caption,
        color = style.chrome.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
