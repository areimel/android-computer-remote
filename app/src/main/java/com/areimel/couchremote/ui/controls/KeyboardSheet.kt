package com.areimel.couchremote.ui.controls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.areimel.couchremote.protocol.Keys
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.skin.ChromeStyle
import com.areimel.couchremote.skin.DpadStyle
import com.areimel.couchremote.skin.KeyStyle
import com.areimel.couchremote.skin.LocalSkinStyle
import com.areimel.couchremote.skin.SkinStyle
import com.areimel.couchremote.skin.TouchpadStyle
import kotlinx.coroutines.flow.first

/**
 * Types on the PC with the phone's own keyboard. The text field is only a scratch buffer:
 * each change to it is sent at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyboardSheet(
    onAction: (RemoteAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalSkinStyle.current.chrome
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = chrome.surface,
        contentColor = chrome.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = chrome.onSurface.copy(alpha = 0.4f)) },
        // The content pads for the keyboard and navigation bar itself, so neither is counted twice.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        KeyboardContent(
            onAction = onAction,
            modifier = Modifier.windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        )
    }
}

@Composable
private fun KeyboardContent(onAction: (RemoteAction) -> Unit, modifier: Modifier = Modifier) {
    val send by rememberUpdatedState(onAction)
    // Deliberately not saveable: what was typed may be a password.
    val field = remember { TextFieldState() }
    var modifiers by remember { mutableStateOf(emptyList<String>()) }
    var hidden by remember { mutableStateOf(false) }
    var showNotice by remember { mutableStateOf(false) }

    fun pressKey(key: String) {
        val plainBackspace = key == Keys.BACKSPACE && modifiers.isEmpty()
        send(specialKeyAction(key, modifiers))
        modifiers = emptyList()
        // Any other key can move the PC's cursor, after which the buffer no longer mirrors it.
        if (plainBackspace) {
            field.setTextAndPlaceCursorAtEnd(dropLastSent(field.text.toString()))
        } else {
            field.clearText()
        }
    }

    // Runs for edits from the phone keyboard only, never for the programmatic ones above.
    val typing = remember {
        InputTransformation {
            val old = originalText.toString()
            val new = asCharSequence().toString()
            if (old == new) return@InputTransformation
            val plan = planTyping(old, new, modifiers)
            if (addsUntypeable(old, new)) showNotice = true
            plan.actions.forEach { send(it) }
            if (plan.usedModifiers) modifiers = emptyList()
            if (plan.buffer != new) {
                revertAllChanges()
                replace(0, length, plan.buffer)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScratchField(
            field = field,
            typing = typing,
            hidden = hidden,
            onEnter = { pressKey(Keys.ENTER) },
            onBackspaceWhenEmpty = { pressKey(Keys.BACKSPACE) },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        if (showNotice) {
            Text(
                "Some characters can't be typed on the PC yet (US keyboard only).",
                modifier = Modifier.padding(horizontal = 16.dp),
                color = LocalSkinStyle.current.chrome.accent,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        KeyboardChip(
            label = "Hide text",
            selected = hidden,
            onClick = { hidden = !hidden },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        KeyboardKeyRow(
            activeModifiers = modifiers,
            onModifier = { modifiers = if (it in modifiers) modifiers - it else modifiers + it },
            onKey = ::pressKey,
        )
    }
}

@Composable
private fun ScratchField(
    field: TextFieldState,
    typing: InputTransformation,
    hidden: Boolean,
    onEnter: () -> Unit,
    onBackspaceWhenEmpty: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalSkinStyle.current.chrome
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val window = LocalWindowInfo.current
    val muted = chrome.onSurface.copy(alpha = 0.6f)

    // The sheet is its own window: asking for the keyboard before that window has focus is ignored.
    LaunchedEffect(window) {
        snapshotFlow { window.isWindowFocused }.first { it }
        withFrameNanos { }
        focus.requestFocus()
        keyboard?.show()
    }

    OutlinedTextField(
        state = field,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus)
            // A keyboard has nothing to delete in an empty field, but the PC may.
            .onPreviewKeyEvent {
                val deleting = it.type == KeyEventType.KeyDown && it.key == Key.Backspace
                if (deleting && field.text.isEmpty()) {
                    onBackspaceWhenEmpty()
                    true
                } else {
                    false
                }
            },
        inputTransformation = typing,
        outputTransformation = if (hidden) MaskText else null,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = if (hidden) KeyboardType.Password else KeyboardType.Text,
            imeAction = ImeAction.Send,
        ),
        onKeyboardAction = { onEnter() },
        supportingText = { Text("Typed on the PC as you type") },
        trailingIcon = {
            // Empties the scratch buffer only; nothing is deleted on the PC.
            TextButton(onClick = { field.clearText() }) { Text("Clear", color = chrome.accent) }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = chrome.onSurface,
            unfocusedTextColor = chrome.onSurface,
            cursorColor = chrome.accent,
            selectionColors = TextSelectionColors(chrome.accent, chrome.accent.copy(alpha = 0.4f)),
            focusedBorderColor = chrome.accent,
            unfocusedBorderColor = muted,
            focusedSupportingTextColor = muted,
            unfocusedSupportingTextColor = muted,
        ),
    )
}

private val MaskText = OutputTransformation { mask() }

/** One bullet per character, replaced one at a time so the cursor stays where it was. */
private fun TextFieldBuffer.mask() {
    for (index in 0 until length) replace(index, index + 1, "•")
}

@Preview
@Composable
private fun KeyboardSheetPreview() {
    val fill: Brush = Brush.verticalGradient(listOf(Color.DarkGray, Color.DarkGray))
    val key = KeyStyle(fill, fill, Color.White, RectangleShape)
    val style = SkinStyle(
        backdrop = fill,
        body = fill,
        bodyShape = RectangleShape,
        onBody = Color.White,
        key = key,
        accentKey = key,
        dpad = DpadStyle(fill, fill, Color.White, key),
        touchpad = TouchpadStyle(fill, RectangleShape, Color.Gray),
        keyLabel = TextStyle.Default,
        caption = TextStyle.Default,
        chrome = ChromeStyle(Color.Black, Color.White, Color.Cyan, Color.Black, isDark = true),
    )
    CompositionLocalProvider(LocalSkinStyle provides style) {
        KeyboardContent(onAction = {})
    }
}
