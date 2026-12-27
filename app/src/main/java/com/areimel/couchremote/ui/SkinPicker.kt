package com.areimel.couchremote.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.skin.LocalSkinStyle
import com.areimel.couchremote.skin.RemoteSkin
import com.areimel.couchremote.skin.SkinRegistry
import com.areimel.couchremote.skin.SkinStyle

/** Bottom sheet listing every skin. The sheet itself wears the current skin's chrome. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkinPicker(currentId: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val chrome = LocalSkinStyle.current.chrome
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = chrome.surface,
        contentColor = chrome.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = chrome.onSurface.copy(alpha = 0.4f)) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Choose a remote", style = MaterialTheme.typography.titleMedium)
            SkinRegistry.all.forEach { skin ->
                SkinCard(skin, selected = skin.id == currentId, onClick = { onPick(skin.id) })
            }
        }
    }
}

@Composable
private fun SkinCard(skin: RemoteSkin, selected: Boolean, onClick: () -> Unit) {
    val chrome = LocalSkinStyle.current.chrome
    val shape = RoundedCornerShape(16.dp)
    val outline = if (selected) {
        BorderStroke(2.dp, chrome.accent)
    } else {
        BorderStroke(1.dp, chrome.onSurface.copy(alpha = 0.2f))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(outline, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Swatch(skin.style)
        Column(Modifier.weight(1f)) {
            Text(skin.name, style = MaterialTheme.typography.titleMedium)
            Text(
                skin.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = chrome.onSurface.copy(alpha = 0.7f),
            )
        }
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = chrome.accent)
    }
}

/** A thumbnail remote drawn only from [style]: body on backdrop, D-pad ring and accent key. */
@Composable
private fun Swatch(style: SkinStyle) {
    val body = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(width = 56.dp, height = 80.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(style.backdrop)
            .padding(6.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(body)
                .background(style.body)
                .then(style.bodyBorder?.let { Modifier.border(it, body) } ?: Modifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.size(28.dp).background(style.dpad.ring, CircleShape))
            Box(Modifier.size(14.dp).background(style.accentKey.container, CircleShape))
        }
    }
}
