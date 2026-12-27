package com.areimel.couchremote.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.areimel.couchremote.connection.Computer
import com.areimel.couchremote.protocol.Pairing
import java.util.UUID

/** The add / edit sheet. [existing] is null when adding a new computer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComputerEditor(
    existing: Computer?,
    onSave: (Computer) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var host by rememberSaveable { mutableStateOf(existing?.host.orEmpty()) }
    var port by rememberSaveable {
        mutableStateOf((existing?.port ?: Computer.DEFAULT_PORT).toString())
    }
    var code by rememberSaveable { mutableStateOf(existing?.token.orEmpty()) }
    // Errors stay hidden until the first save attempt so an empty form doesn't shout.
    var submitted by rememberSaveable { mutableStateOf(false) }

    val form = ComputerForm(name, host, port, code)
    val save = {
        submitted = true
        form.toComputer(existing?.id ?: UUID.randomUUID().toString())?.let(onSave)
        Unit
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ConnectSpacing.screen)
                .padding(bottom = ConnectSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ConnectSpacing.item),
        ) {
            Text(
                text = if (existing == null) "Add computer" else "Edit computer",
                style = MaterialTheme.typography.headlineSmall,
            )
            FormField(
                value = name,
                onValueChange = { name = it },
                label = "Name",
                hint = "Living room",
                options = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            )
            FormField(
                value = host,
                onValueChange = { host = it },
                label = "Host",
                hint = "pop-os or 192.168.1.20",
                error = "Enter the PC's name or IP address".takeIf { submitted && !form.hostValid },
                options = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                ),
            )
            FormField(
                value = port,
                onValueChange = { typed -> port = typed.filter(Char::isDigit).take(5) },
                label = "Port",
                hint = Computer.DEFAULT_PORT.toString(),
                error = "Port must be from 1 to 65535".takeIf { submitted && !form.portValid },
                options = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            )
            FormField(
                value = code,
                onValueChange = { code = Pairing.canonicalToken(it).take(TOKEN_LENGTH) },
                label = "Pairing code",
                hint = "XXXX-XXXX-XXXX-XXXX",
                error = "The code has $TOKEN_LENGTH characters".takeIf { submitted && !form.codeValid },
                options = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                transformation = PairingCodeTransformation,
                onDone = save,
            )
            Button(
                onClick = save,
                modifier = Modifier.fillMaxWidth().height(ConnectSpacing.touchTarget),
            ) { Text("Save") }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(ConnectSpacing.touchTarget),
            ) { Text("Cancel") }
        }
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    hint: String,
    options: KeyboardOptions,
    error: String? = null,
    transformation: VisualTransformation = VisualTransformation.None,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(hint) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = options,
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        visualTransformation = transformation,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Shows the stored token in dash-separated groups without putting the dashes in the value. */
private val PairingCodeTransformation = VisualTransformation { text ->
    val length = text.text.length
    val shown = text.text.chunked(TOKEN_GROUP).joinToString("-")
    TransformedText(
        AnnotatedString(shown),
        object : OffsetMapping {
            // A dash sits before every full group except the first.
            override fun originalToTransformed(offset: Int): Int =
                offset + dashesBefore(offset, length)

            override fun transformedToOriginal(offset: Int): Int =
                (offset - offset / (TOKEN_GROUP + 1)).coerceIn(0, length)
        },
    )
}

private fun dashesBefore(offset: Int, length: Int): Int {
    if (offset <= 0) return 0
    val dashes = (offset - 1) / TOKEN_GROUP
    val maxDashes = if (length == 0) 0 else (length - 1) / TOKEN_GROUP
    return minOf(dashes, maxDashes)
}
