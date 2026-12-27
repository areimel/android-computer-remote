package com.areimel.couchremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.skin.LocalSkinStyle

/**
 * Close, connection status, skin picker and keyboard. It has its own chrome surface so it
 * stays readable on any skin's backdrop.
 */
@Composable
internal fun RemoteTopBar(
    status: ConnectionStatus,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPickSkin: () -> Unit,
    onOpenKeyboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalSkinStyle.current.chrome
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .height(48.dp)
            .background(chrome.surface.copy(alpha = 0.88f), CircleShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarButton(Icons.Filled.Close, "Disconnect", onBack)
        StatusLabel(status, onRetry, Modifier.weight(1f).fillMaxHeight())
        BarButton(Icons.Outlined.Palette, "Choose skin", onPickSkin)
        BarButton(Icons.Outlined.Keyboard, "Keyboard", onOpenKeyboard)
    }
}

@Composable
private fun BarButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    // The content colour also tints the ripple, so it shows on dark chrome.
    val colors = IconButtonDefaults.iconButtonColors(
        contentColor = LocalSkinStyle.current.chrome.onSurface,
    )
    IconButton(onClick = onClick, colors = colors) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun StatusLabel(status: ConnectionStatus, onRetry: () -> Unit, modifier: Modifier) {
    val chrome = LocalSkinStyle.current.chrome
    Row(
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = status.canRetry, role = Role.Button, onClick = onRetry),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Solid accent when connected, faded while busy, hollow when something is wrong.
        val dot = Modifier.size(8.dp)
        Box(
            when (status.tone) {
                ConnectionStatus.Tone.GOOD -> dot.background(chrome.accent, CircleShape)
                ConnectionStatus.Tone.BUSY ->
                    dot.background(chrome.onSurface.copy(alpha = 0.4f), CircleShape)
                ConnectionStatus.Tone.BAD -> dot.border(1.5.dp, chrome.onSurface, CircleShape)
            },
        )
        Text(
            status.text,
            color = chrome.onSurface,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
