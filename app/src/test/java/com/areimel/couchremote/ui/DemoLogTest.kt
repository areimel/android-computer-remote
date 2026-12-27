package com.areimel.couchremote.ui

import com.areimel.couchremote.protocol.Keys
import com.areimel.couchremote.protocol.MouseButton
import com.areimel.couchremote.protocol.PressAction
import com.areimel.couchremote.protocol.RemoteCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DemoLogTest {
    @Test
    fun describesCommands() {
        assertEquals("key KEY_UP", describeCommand(RemoteCommand.KeyPress(Keys.UP)))
        assertEquals(
            "combo KEY_LEFTALT+KEY_TAB",
            describeCommand(RemoteCommand.Combo(listOf(Keys.ALT, Keys.TAB))),
        )
        assertEquals("move 12,-4", describeCommand(RemoteCommand.Move(12, -4)))
        assertEquals(
            "button left down",
            describeCommand(RemoteCommand.Button(MouseButton.LEFT, PressAction.DOWN)),
        )
    }

    @Test
    fun neverShowsTypedText() {
        val described = describeCommand(RemoteCommand.Text("hunt2"))
        assertEquals("text (5 chars)", described)
        assertFalse(described.contains("hunt"))
    }

    @Test
    fun showsTheLastThreeNewestFirst() {
        val sent = (1..5).map { RemoteCommand.Move(it, 0) }
        assertEquals("move 5,0   ·   move 4,0   ·   move 3,0", describeRecent(sent))
    }
}
