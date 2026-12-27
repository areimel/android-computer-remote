package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.RemoteCommand
import kotlin.math.abs

/** Pure helpers that shape commands on their way to the wire. Limits are from docs/protocol.md. */

private const val MAX_MOVE = 2000
private const val MAX_TEXT = 1000

/**
 * Sums runs of consecutive moves so a slow network does not build a backlog. A run is split
 * where the sum would pass the agent's clamp, so no movement is lost. Order is preserved.
 */
internal fun coalesceMoves(commands: List<RemoteCommand>): List<RemoteCommand> {
    val result = ArrayList<RemoteCommand>(commands.size)
    for (command in commands) {
        val last = result.lastOrNull()
        if (command is RemoteCommand.Move && last is RemoteCommand.Move) {
            val dx = last.dx.toLong() + command.dx
            val dy = last.dy.toLong() + command.dy
            if (abs(dx) <= MAX_MOVE && abs(dy) <= MAX_MOVE) {
                result[result.lastIndex] = RemoteCommand.Move(dx.toInt(), dy.toInt())
                continue
            }
        }
        result.add(command)
    }
    return result
}

/** Splits text longer than the protocol allows, without cutting a surrogate pair in two. */
internal fun splitLongText(command: RemoteCommand): List<RemoteCommand> {
    if (command !is RemoteCommand.Text || command.value.length <= MAX_TEXT) return listOf(command)
    val text = command.value
    val parts = ArrayList<RemoteCommand>()
    var start = 0
    while (start < text.length) {
        var end = minOf(start + MAX_TEXT, text.length)
        if (end < text.length && text[end - 1].isHighSurrogate()) end--
        parts.add(RemoteCommand.Text(text.substring(start, end)))
        start = end
    }
    return parts
}
