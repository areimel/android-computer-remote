package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.RemoteCommand
import com.areimel.couchremote.protocol.RemoteCommand.Move
import org.junit.Assert.assertEquals
import org.junit.Test

class OutboxTest {
    @Test
    fun sumsConsecutiveMovesAndKeepsOrder() {
        val key = RemoteCommand.KeyPress("KEY_UP")
        assertEquals(
            listOf(Move(3, -1), key, Move(5, 5)),
            coalesceMoves(listOf(Move(1, 1), Move(2, -2), key, Move(5, 5))),
        )
        assertEquals(emptyList<RemoteCommand>(), coalesceMoves(emptyList()))
    }

    @Test
    fun doesNotSumPastTheAgentClamp() {
        val moves = listOf(Move(1500, 0), Move(1500, 0), Move(10, 0))
        assertEquals(listOf(Move(1500, 0), Move(1510, 0)), coalesceMoves(moves))
    }

    @Test
    fun splitsLongTextWithoutBreakingSurrogates() {
        val text = "a".repeat(999) + "\uD83D\uDE00" + "b".repeat(1200)
        val parts = splitLongText(RemoteCommand.Text(text)).map { (it as RemoteCommand.Text).value }
        assertEquals(text, parts.joinToString(""))
        assertEquals(listOf(999, 1000, 202), parts.map { it.length })
    }
}
