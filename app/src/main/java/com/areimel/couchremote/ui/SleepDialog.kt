package com.areimel.couchremote.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.areimel.couchremote.skin.LocalSkinStyle

/** Confirms putting the PC to sleep: the app can't wake it again. */
@Composable
internal fun SleepDialog(hostName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val chrome = LocalSkinStyle.current.chrome
    val buttons = ButtonDefaults.textButtonColors(contentColor = chrome.accent)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = chrome.surface,
        titleContentColor = chrome.onSurface,
        textContentColor = chrome.onSurface,
        title = { Text("Put $hostName to sleep?") },
        text = { Text("You can't wake it from this remote.") },
        confirmButton = { TextButton(onClick = onConfirm, colors = buttons) { Text("Sleep") } },
        dismissButton = { TextButton(onClick = onDismiss, colors = buttons) { Text("Cancel") } },
    )
}
