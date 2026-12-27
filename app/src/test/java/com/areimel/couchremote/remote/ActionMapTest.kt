package com.areimel.couchremote.remote

import com.areimel.couchremote.protocol.Keys
import com.areimel.couchremote.protocol.MouseButton
import com.areimel.couchremote.protocol.PowerAction
import com.areimel.couchremote.protocol.PressAction
import com.areimel.couchremote.protocol.RemoteCommand
import com.areimel.couchremote.remote.RemoteAction.Press
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionMapTest {

    private fun assertSends(action: RemoteAction, vararg commands: RemoteCommand) =
        assertEquals(commands.toList(), ActionMap.commandsFor(action))

    private fun key(name: String) = RemoteCommand.KeyPress(name)

    private fun combo(vararg names: String) = RemoteCommand.Combo(names.toList())

    @Test
    fun everyPressSendsSomething() {
        Press.entries.forEach {
            assertTrue("$it has no command", ActionMap.commandsFor(it).isNotEmpty())
        }
    }

    @Test
    fun navigation() {
        assertSends(Press.DpadUp, key(Keys.UP))
        assertSends(Press.DpadDown, key(Keys.DOWN))
        assertSends(Press.DpadLeft, key(Keys.LEFT))
        assertSends(Press.DpadRight, key(Keys.RIGHT))
        assertSends(Press.Ok, key(Keys.ENTER))
        assertSends(Press.Back, key(Keys.ESC))
        assertSends(Press.Home, key(Keys.SUPER))
        assertSends(Press.Menu, combo(Keys.SHIFT, Keys.F10))
    }

    @Test
    fun mediaAndDesktop() {
        assertSends(Press.PlayPause, key(Keys.PLAY_PAUSE))
        assertSends(Press.Rewind, key(Keys.REWIND))
        assertSends(Press.VolumeUp, key(Keys.VOLUME_UP))
        assertSends(Press.Fullscreen, key(Keys.F11))
        assertSends(Press.SwitchApp, combo(Keys.ALT, Keys.TAB))
        assertSends(Press.CloseWindow, combo(Keys.ALT, Keys.F4))
        assertSends(Press.BrowserBack, combo(Keys.ALT, Keys.LEFT))
        assertSends(Press.BrowserForward, combo(Keys.ALT, Keys.RIGHT))
        assertSends(Press.AddressBar, combo(Keys.CTRL, Keys.L))
        assertSends(Press.CloseTab, combo(Keys.CTRL, Keys.W))
        assertSends(Press.Sleep, RemoteCommand.Power(PowerAction.SUSPEND))
    }

    @Test
    fun pointerAndScroll() {
        assertSends(RemoteAction.PointerMove(3, -4), RemoteCommand.Move(3, -4))
        assertSends(RemoteAction.PointerClick(MouseButton.RIGHT), RemoteCommand.Button(MouseButton.RIGHT))
        assertSends(
            RemoteAction.PointerHold(MouseButton.LEFT, down = true),
            RemoteCommand.Button(MouseButton.LEFT, PressAction.DOWN),
        )
        assertSends(
            RemoteAction.PointerHold(MouseButton.LEFT, down = false),
            RemoteCommand.Button(MouseButton.LEFT, PressAction.UP),
        )
        assertSends(RemoteAction.Scroll(1, -2), RemoteCommand.Scroll(1, -2))
    }

    @Test
    fun shortcutsTextAndKeyStrokes() {
        assertSends(RemoteAction.Shortcut("browser"), RemoteCommand.Shortcut("browser"))
        assertSends(RemoteAction.TypeText("hi"), RemoteCommand.Text("hi"))
        assertSends(RemoteAction.TypeText(""))
        assertSends(RemoteAction.KeyStroke(Keys.TAB), key(Keys.TAB))
        assertSends(
            RemoteAction.KeyStroke(Keys.L, listOf(Keys.CTRL, Keys.SHIFT)),
            combo(Keys.CTRL, Keys.SHIFT, Keys.L),
        )
    }
}
