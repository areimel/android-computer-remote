package com.areimel.couchremote.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.connection.Computer
import com.areimel.couchremote.connection.LinkError
import com.areimel.couchremote.connection.LinkState

/** One saved computer. Tapping it connects; [linkState] is shown when it is about this computer. */
@Composable
internal fun ComputerCard(
    computer: Computer,
    linkState: LinkState,
    onConnect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val status = linkState.takeIf { it.computerId == computer.id }
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onConnect,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
        border = BorderStroke(1.dp, if (status != null) colors.primary else colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 88.dp)
                .padding(start = ConnectSpacing.card, end = 8.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = computer.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${computer.host}:${computer.port}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (status != null) LinkStatus(status)
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(ConnectSpacing.touchTarget)) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit ${computer.name}")
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(ConnectSpacing.touchTarget)) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${computer.name}")
            }
        }
    }
}

@Composable
private fun LinkStatus(state: LinkState) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium
    val modifier = Modifier.padding(top = 6.dp)
    when (state) {
        is LinkState.Connecting -> Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("Connecting…", style = style, color = colors.primary)
        }
        is LinkState.Connected ->
            Text("Connected to ${state.hostName}", modifier, color = colors.primary, style = style)
        is LinkState.Failed -> Text(
            text = linkErrorMessage(state.error, state.computer.host),
            modifier = modifier,
            color = colors.error,
            style = style,
        )
        LinkState.Disconnected -> Unit
    }
}

private val LinkState.computerId: String?
    get() = when (this) {
        is LinkState.Connecting -> computer.id
        is LinkState.Connected -> computer.id
        is LinkState.Failed -> computer.id
        LinkState.Disconnected -> null
    }

private fun linkErrorMessage(error: LinkError, host: String): String = when (error) {
    LinkError.UNREACHABLE -> "Can't reach $host. Is the PC on and the agent running?"
    LinkError.BAD_TOKEN -> "Pairing code didn't match. Check it on the PC with --show-token."
    LinkError.PROTOCOL ->
        "The PC answered in a way this app doesn't understand. Update the agent or the app."
    LinkError.LOST -> "Connection lost. Retrying…"
    LinkError.REPLACED -> "Another device took over this PC. Tap to take it back."
}
