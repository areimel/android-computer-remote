package com.areimel.couchremote.remote

import com.areimel.couchremote.connection.ShortcutInfo
import com.areimel.couchremote.protocol.MouseButton

/**
 * What the user did on the remote, in remote terms. Skins and controls emit these and
 * nothing else; [ActionMap] is the one place that turns them into protocol commands.
 */
sealed interface RemoteAction {
    /** A button with a fixed meaning. */
    enum class Press : RemoteAction {
        DpadUp, DpadDown, DpadLeft, DpadRight, Ok,
        Back, Home, Menu,
        PlayPause, Rewind, FastForward, PreviousTrack, NextTrack,
        VolumeUp, VolumeDown, Mute,
        PageUp, PageDown,
        Escape, Tab, Enter, Backspace, Delete, Space,
        Fullscreen, SwitchApp, Overview, CloseWindow,
        BrowserBack, BrowserForward, Reload, AddressBar, CloseTab,
        Sleep,
    }

    /** One of the shortcuts the connected PC offers (see [RemoteScope.shortcuts]). */
    data class Shortcut(val name: String) : RemoteAction

    data class PointerMove(val dx: Int, val dy: Int) : RemoteAction
    data class PointerClick(val button: MouseButton = MouseButton.LEFT) : RemoteAction

    /** Button held or released, for drag. */
    data class PointerHold(val button: MouseButton, val down: Boolean) : RemoteAction

    /** Wheel notches; positive [dy] scrolls the page down. */
    data class Scroll(val dx: Int, val dy: Int) : RemoteAction

    data class TypeText(val text: String) : RemoteAction

    /** A key from the keyboard sheet with held modifiers, e.g. Ctrl+C. Names come from Keys. */
    data class KeyStroke(val key: String, val modifiers: List<String> = emptyList()) : RemoteAction
}

/** What a skin can reach. Skins never see sockets, keys or settings. */
interface RemoteScope {
    /** Shortcuts offered by the connected PC; empty when there are none. */
    val shortcuts: List<ShortcutInfo>

    fun send(action: RemoteAction)

    /** Opens the shared keyboard sheet. */
    fun openKeyboard()
}
