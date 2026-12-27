package com.areimel.couchremote.remote

import com.areimel.couchremote.protocol.Keys
import com.areimel.couchremote.protocol.PowerAction
import com.areimel.couchremote.protocol.PressAction
import com.areimel.couchremote.protocol.RemoteCommand
import com.areimel.couchremote.protocol.RemoteCommand.Combo
import com.areimel.couchremote.protocol.RemoteCommand.KeyPress

/** The one place that decides what a [RemoteAction] sends to the PC. */
object ActionMap {

    /** The commands for [action], in the order to send them. Empty when there is nothing to send. */
    fun commandsFor(action: RemoteAction): List<RemoteCommand> = when (action) {
        is RemoteAction.Press -> listOf(commandFor(action))
        is RemoteAction.Shortcut -> listOf(RemoteCommand.Shortcut(action.name))
        is RemoteAction.PointerMove -> listOf(RemoteCommand.Move(action.dx, action.dy))
        is RemoteAction.PointerClick -> listOf(RemoteCommand.Button(action.button))
        is RemoteAction.PointerHold -> listOf(
            RemoteCommand.Button(action.button, if (action.down) PressAction.DOWN else PressAction.UP),
        )
        is RemoteAction.Scroll -> listOf(RemoteCommand.Scroll(action.dx, action.dy))
        is RemoteAction.TypeText ->
            if (action.text.isEmpty()) emptyList() else listOf(RemoteCommand.Text(action.text))
        is RemoteAction.KeyStroke -> listOf(
            if (action.modifiers.isEmpty()) {
                KeyPress(action.key)
            } else {
                Combo(action.modifiers + action.key)
            },
        )
    }

    // Exhaustive on purpose: a new Press value without a mapping must not compile.
    private fun commandFor(press: RemoteAction.Press): RemoteCommand = when (press) {
        RemoteAction.Press.DpadUp -> KeyPress(Keys.UP)
        RemoteAction.Press.DpadDown -> KeyPress(Keys.DOWN)
        RemoteAction.Press.DpadLeft -> KeyPress(Keys.LEFT)
        RemoteAction.Press.DpadRight -> KeyPress(Keys.RIGHT)
        RemoteAction.Press.Ok -> KeyPress(Keys.ENTER)
        RemoteAction.Press.Back -> KeyPress(Keys.ESC)
        // A lone Super tap opens the launcher / overview.
        RemoteAction.Press.Home -> KeyPress(Keys.SUPER)
        // Shift+F10 is the desktop-wide "context menu" key.
        RemoteAction.Press.Menu -> Combo(listOf(Keys.SHIFT, Keys.F10))

        RemoteAction.Press.PlayPause -> KeyPress(Keys.PLAY_PAUSE)
        RemoteAction.Press.Rewind -> KeyPress(Keys.REWIND)
        RemoteAction.Press.FastForward -> KeyPress(Keys.FAST_FORWARD)
        RemoteAction.Press.PreviousTrack -> KeyPress(Keys.PREVIOUS_TRACK)
        RemoteAction.Press.NextTrack -> KeyPress(Keys.NEXT_TRACK)
        RemoteAction.Press.VolumeUp -> KeyPress(Keys.VOLUME_UP)
        RemoteAction.Press.VolumeDown -> KeyPress(Keys.VOLUME_DOWN)
        RemoteAction.Press.Mute -> KeyPress(Keys.MUTE)

        RemoteAction.Press.PageUp -> KeyPress(Keys.PAGE_UP)
        RemoteAction.Press.PageDown -> KeyPress(Keys.PAGE_DOWN)
        RemoteAction.Press.Escape -> KeyPress(Keys.ESC)
        RemoteAction.Press.Tab -> KeyPress(Keys.TAB)
        RemoteAction.Press.Enter -> KeyPress(Keys.ENTER)
        RemoteAction.Press.Backspace -> KeyPress(Keys.BACKSPACE)
        RemoteAction.Press.Delete -> KeyPress(Keys.DELETE)
        RemoteAction.Press.Space -> KeyPress(Keys.SPACE)

        RemoteAction.Press.Fullscreen -> KeyPress(Keys.F11)
        RemoteAction.Press.SwitchApp -> Combo(listOf(Keys.ALT, Keys.TAB))
        RemoteAction.Press.Overview -> KeyPress(Keys.SUPER)
        RemoteAction.Press.CloseWindow -> Combo(listOf(Keys.ALT, Keys.F4))
        RemoteAction.Press.BrowserBack -> Combo(listOf(Keys.ALT, Keys.LEFT))
        RemoteAction.Press.BrowserForward -> Combo(listOf(Keys.ALT, Keys.RIGHT))
        RemoteAction.Press.Reload -> KeyPress(Keys.F5)
        RemoteAction.Press.AddressBar -> Combo(listOf(Keys.CTRL, Keys.L))
        RemoteAction.Press.CloseTab -> Combo(listOf(Keys.CTRL, Keys.W))

        RemoteAction.Press.Sleep -> RemoteCommand.Power(PowerAction.SUSPEND)
    }
}
