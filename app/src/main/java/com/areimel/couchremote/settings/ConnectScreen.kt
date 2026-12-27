package com.areimel.couchremote.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.connection.Computer
import com.areimel.couchremote.connection.LinkError
import com.areimel.couchremote.connection.LinkState

/** Editor target meaning "a new computer"; saved ids are UUIDs, so never empty. */
private const val NEW_COMPUTER = ""

/** Where the user picks, adds, edits or removes a PC. Stateless apart from its own dialogs. */
@Composable
fun ConnectScreen(
    computers: List<Computer>,
    linkState: LinkState,
    onConnect: (Computer) -> Unit,
    onSave: (Computer) -> Unit,
    onDelete: (Computer) -> Unit,
    onTryDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    ConnectTheme {
        Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                contentPadding = PaddingValues(ConnectSpacing.screen),
                verticalArrangement = Arrangement.spacedBy(ConnectSpacing.item),
            ) {
                item { Header() }
                if (computers.isEmpty()) {
                    item { SetupHint() }
                } else {
                    items(computers, key = { it.id }) { computer ->
                        ComputerCard(
                            computer = computer,
                            linkState = linkState,
                            onConnect = { onConnect(computer) },
                            onEdit = { editingId = computer.id },
                            onDelete = { deletingId = computer.id },
                        )
                    }
                }
                item {
                    Actions(
                        hasComputers = computers.isNotEmpty(),
                        onAdd = { editingId = NEW_COMPUTER },
                        onTryDemo = onTryDemo,
                    )
                }
            }
        }

        editingId?.let { id ->
            ComputerEditor(
                existing = computers.firstOrNull { it.id == id },
                onSave = {
                    editingId = null
                    onSave(it)
                },
                onDismiss = { editingId = null },
            )
        }

        computers.firstOrNull { it.id == deletingId }?.let { computer ->
            DeleteDialog(
                name = computer.name,
                onConfirm = {
                    deletingId = null
                    onDelete(computer)
                },
                onDismiss = { deletingId = null },
            )
        }
    }
}

@Composable
private fun Header() {
    Column(Modifier.padding(top = ConnectSpacing.section, bottom = ConnectSpacing.item)) {
        Text(
            text = "Couch Remote",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Control your PC from the sofa, like a TV remote.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetupHint() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(ConnectSpacing.card),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Set up your PC", style = MaterialTheme.typography.titleMedium)
            SetupStep(1, "Run install.sh on the PC.")
            SetupStep(2, "Note the pairing code it prints.")
            SetupStep(3, "Add the PC here.")
        }
    }
}

@Composable
private fun SetupStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(32.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(number.toString(), style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Actions(hasComputers: Boolean, onAdd: () -> Unit, onTryDemo: () -> Unit) {
    val buttonModifier = Modifier.fillMaxWidth().height(ConnectSpacing.touchTarget)
    Column(
        modifier = Modifier.padding(top = ConnectSpacing.item),
        verticalArrangement = Arrangement.spacedBy(ConnectSpacing.item),
    ) {
        Button(onClick = onAdd, modifier = buttonModifier) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add computer")
        }
        if (hasComputers) {
            TextButton(onClick = onTryDemo, modifier = buttonModifier) { Text("Try without a PC") }
        } else {
            OutlinedButton(onClick = onTryDemo, modifier = buttonModifier) {
                Text("Try without a PC")
            }
        }
    }
}

@Composable
private fun DeleteDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete $name?") },
        text = { Text("You'll need the pairing code to add it again.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private val previewComputers = listOf(
    Computer(id = "1", name = "Living room", host = "pop-os", token = "K7QM2XPD"),
    Computer(id = "2", name = "Desk", host = "192.168.1.20", token = "ABCDEFGH"),
)

@Composable
private fun PreviewScreen(computers: List<Computer>, linkState: LinkState) {
    ConnectScreen(computers, linkState, {}, {}, {}, {})
}

@Preview
@Composable
private fun EmptyPreview() = PreviewScreen(emptyList(), LinkState.Disconnected)

@Preview
@Composable
private fun PopulatedPreview() =
    PreviewScreen(previewComputers, LinkState.Connecting(previewComputers[0]))

@Preview
@Composable
private fun FailedPreview() = PreviewScreen(
    previewComputers,
    LinkState.Failed(previewComputers[0], LinkError.UNREACHABLE),
)
