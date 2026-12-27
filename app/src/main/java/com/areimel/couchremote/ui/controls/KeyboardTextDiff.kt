package com.areimel.couchremote.ui.controls

import com.areimel.couchremote.protocol.Keys
import com.areimel.couchremote.remote.RemoteAction

/*
 * The pure half of the keyboard sheet: what has to be sent to the PC when the scratch
 * buffer changes or a key is tapped.
 */

/** Well under the protocol's 1000 character limit for one `text` command. */
private const val MAX_TYPE_CHUNK = 500

/** Delete [backspaces] characters from the end, then type [insert]. */
data class TextEdit(val backspaces: Int, val insert: String)

/** The agent types printable US ASCII, newline and tab; everything else is skipped. */
fun isTypeable(char: Char): Boolean = char in ' '..'~' || char == '\n' || char == '\t'

private fun typeable(text: String): String = text.filter(::isTypeable)

/**
 * The smallest "backspace the tail, type the new tail" edit that turns [old] into [new].
 * Backspaces are counted in code points, and a surrogate pair is never split.
 */
fun diffText(old: String, new: String): TextEdit {
    var prefix = old.commonPrefixWith(new).length
    if (prefix > 0 && old[prefix - 1].isHighSurrogate()) prefix--
    return TextEdit(old.codePointCount(prefix, old.length), new.substring(prefix))
}

/** The key that a typed character stands for in a shortcut such as Ctrl+C, if it has one. */
fun chordKey(char: Char): String? =
    if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9') "KEY_${char.uppercaseChar()}" else null

/** A tap on a special key. Held [modifiers] always force a [RemoteAction.KeyStroke]. */
fun specialKeyAction(key: String, modifiers: List<String>): RemoteAction {
    val press = if (modifiers.isNotEmpty()) {
        null
    } else {
        when (key) {
            Keys.ESC -> RemoteAction.Press.Escape
            Keys.TAB -> RemoteAction.Press.Tab
            Keys.ENTER -> RemoteAction.Press.Enter
            Keys.BACKSPACE -> RemoteAction.Press.Backspace
            else -> null
        }
    }
    return press ?: RemoteAction.KeyStroke(key, modifiers)
}

/** The buffer after one Backspace on the PC. Characters that were never sent go with it. */
fun dropLastSent(buffer: String): String = buffer.dropLastWhile { !isTypeable(it) }.dropLast(1)

/**
 * @property buffer what the text field should now hold.
 * @property usedModifiers the sticky modifiers were spent and should switch off.
 */
data class TypingPlan(
    val actions: List<RemoteAction>,
    val buffer: String,
    val usedModifiers: Boolean = false,
)

/**
 * What to send when the field changes from [old] to [new]. Both are compared with the
 * untypeable characters removed, so Backspaces only count characters the PC really got.
 */
fun planTyping(old: String, new: String, modifiers: List<String>): TypingPlan {
    val edit = diffText(typeable(old), typeable(new))
    if (modifiers.isNotEmpty()) {
        if (edit.insert.isNotEmpty()) {
            val key = chordKey(edit.insert.first())
            if (key != null) {
                // The shortcut's character is not text; anything that came with it is.
                val rest = edit.insert.drop(1)
                return TypingPlan(
                    actions = listOf(RemoteAction.KeyStroke(key, modifiers)) + typeActions(rest),
                    buffer = old + rest,
                    usedModifiers = true,
                )
            }
        } else if (edit.backspaces > 0) {
            // Ctrl+Backspace and friends: how much the PC deleted is unknown, so start over.
            return TypingPlan(
                actions = listOf(RemoteAction.KeyStroke(Keys.BACKSPACE, modifiers)),
                buffer = "",
                usedModifiers = true,
            )
        }
    }
    return TypingPlan(
        actions = List(edit.backspaces) { RemoteAction.Press.Backspace } + typeActions(edit.insert),
        buffer = new,
        usedModifiers = modifiers.isNotEmpty() && edit.insert.isNotEmpty(),
    )
}

private fun typeActions(text: String): List<RemoteAction> =
    text.chunked(MAX_TYPE_CHUNK).map { RemoteAction.TypeText(it) }

/** True when this change added something the PC cannot type. */
fun addsUntypeable(old: String, new: String): Boolean = !diffText(old, new).insert.all(::isTypeable)
