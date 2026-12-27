package com.areimel.couchremote.ui.controls

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.protocol.Keys
import com.areimel.couchremote.skin.LocalSkinStyle

private data class SheetKey(
    val label: String,
    val key: String,
    val description: String = label,
    val isModifier: Boolean = false,
)

private val SheetKeys = listOf(
    SheetKey("Esc", Keys.ESC, "Escape"),
    SheetKey("Tab", Keys.TAB),
    SheetKey("Ctrl", Keys.CTRL, "Control", isModifier = true),
    SheetKey("Alt", Keys.ALT, isModifier = true),
    SheetKey("Shift", Keys.SHIFT, isModifier = true),
    SheetKey("Super", Keys.SUPER, isModifier = true),
    SheetKey("←", Keys.LEFT, "Left arrow"),
    SheetKey("↑", Keys.UP, "Up arrow"),
    SheetKey("↓", Keys.DOWN, "Down arrow"),
    SheetKey("→", Keys.RIGHT, "Right arrow"),
    SheetKey("⌫", Keys.BACKSPACE, "Backspace"),
    SheetKey("Del", Keys.DELETE, "Delete"),
    SheetKey("Enter", Keys.ENTER),
)

/** The keys a phone keyboard lacks. Modifiers are sticky and shown highlighted while on. */
@Composable
internal fun KeyboardKeyRow(
    activeModifiers: List<String>,
    onModifier: (String) -> Unit,
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberKeyHaptic()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SheetKeys.forEach { sheetKey ->
            KeyboardChip(
                label = sheetKey.label,
                description = sheetKey.description,
                selected = sheetKey.key in activeModifiers,
                onClick = {
                    haptic()
                    if (sheetKey.isModifier) onModifier(sheetKey.key) else onKey(sheetKey.key)
                },
            )
        }
    }
}

/** A chip in the sheet's chrome colours. It never takes focus, so the phone keyboard stays up. */
@Composable
internal fun KeyboardChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = label,
) {
    val chrome = LocalSkinStyle.current.chrome
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) chrome.accent else chrome.onSurface.copy(alpha = 0.1f),
        contentColor = if (selected) chrome.onAccent else chrome.onSurface,
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
